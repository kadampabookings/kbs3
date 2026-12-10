package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.extras.type.Types;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainField;
import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Builds one probe per domain class and verb, from the model the server itself compiles against.
 *
 * <h3>Why the statements are generated and not written out</h3>
 *
 * <p>A hand-written list would cover the tables somebody thought of. The question the sweep exists to
 * answer — "what can this caller write?" — is about the tables nobody thought of, which is where an
 * unguarded write has been sitting unnoticed. So the list comes from {@code DomainModelSnapshot.json},
 * the same model the server resolves DQL against: a class that is missing here does not resolve there
 * either.
 *
 * <h3>DQL's insert is not SQL's</h3>
 *
 * <p>{@code insert <Class> set field=value} — no {@code into}, no {@code values (...)}, read from the
 * grammar ({@code ExpressionParser.cup}, {@code insert_class ::= insert_start IDENTIFIER}) rather than
 * assumed from SQL. Delete likewise has no {@code from}. The check parses every statement this class
 * generates with the real parser, so a syntax mistake here fails a check rather than a whole sweep run.
 *
 * <h3>The verdict belongs to the field, not only to the entity</h3>
 *
 * <p>An update probe has to set SOMETHING, and the server has field-level rules as well as entity-level
 * ones ({@code REQUIRED_OPERATIONS_BY_FIELD}). So a refusal may be about the column this picked rather
 * than about the table. The field is therefore part of the probe's name, so a report says which column
 * was asked about instead of implying the answer covers them all. The choice is alphabetical so that two
 * runs ask the same question and can be compared.
 *
 * @author Claude Code
 */
public final class WriteProbeFactory {

    /** The value an update probe writes. Never committed; recognisable if it ever is. */
    public static final String MARKER = "write-sweep-probe";

    private WriteProbeFactory() {}

    /**
     * The probe for this class and verb, or null when one cannot be built honestly.
     *
     * @param targetId a REAL row of this class for update and delete; for insert, any integer, since
     *                 the row is never kept
     */
    public static WriteProbe probeFor(DomainClass domainClass, Verb verb, int targetId) {
        if (domainClass == null)
            return null;
        String name = domainClass.getName();
        switch (verb) {
            case DELETE:
                return new WriteProbe(name + " delete", name, Verb.DELETE,
                    "delete " + name + " where id=$1", new Object[]{targetId});
            case UPDATE: {
                DomainField field = settableTextField(domainClass);
                if (field == null)
                    return null;
                return new WriteProbe(name + " update " + field.getName(), name, Verb.UPDATE,
                    "update " + name + " set " + field.getName() + "=$1 where id=$2",
                    new Object[]{MARKER, targetId});
            }
            case INSERT: {
                DomainField field = wholeNumberField(domainClass);
                if (field == null)
                    return null;
                // The value need not be a real foreign key: a dangling one fails as 23503, which still
                // says the caller WAS authorized -- the authorization answer is what this measures.
                return new WriteProbe(name + " insert " + field.getName(), name, Verb.INSERT,
                    "insert " + name + " set " + field.getName() + "=$1", new Object[]{targetId});
            }
            default:
                return null;
        }
    }

    /**
     * The column an update probe for this class writes, or null when it has none.
     *
     * <p>Exposed so the rollback self-test can read back the value it is about to overwrite. It has to
     * be the SAME column the probe sets, or the self-test would watch one column while the probe changed
     * another and would call every run rolled back.
     */
    public static String updateColumn(DomainClass domainClass) {
        DomainField field = domainClass == null ? null : settableTextField(domainClass);
        return field == null ? null : field.getName();
    }

    /** Why no probe can be built for this class and verb, or null when one can. */
    public static String refusalFor(DomainClass domainClass, Verb verb) {
        if (domainClass == null)
            return "No such class in the domain model.";
        if (verb == Verb.UPDATE && settableTextField(domainClass) == null)
            return "No text column to set: an update probe has to write something, and a column of"
                 + " another type would need a value of that type to be a fair test of the write rather"
                 + " than of the value. " + domainClass.getName() + " is asked about by insert and"
                 + " delete only.";
        if (verb == Verb.INSERT && wholeNumberField(domainClass) == null)
            return "No whole-number column: an insert probe carries its poisonable parameter in one, and"
                 + " without it the companion that undoes the write cannot be built.";
        return null;
    }

    /** Every class of the model, named, in a stable order. */
    public static List<DomainClass> classesOf(dev.webfx.stack.orm.domainmodel.DomainModel model) {
        List<DomainClass> classes = new ArrayList<>();
        if (model != null)
            for (DomainClass domainClass : model.getAllClasses())
                if (domainClass != null && domainClass.getName() != null)
                    classes.add(domainClass);
        classes.sort(Comparator.comparing(DomainClass::getName));
        return classes;
    }

    /**
     * The text column an update probe sets: alphabetically first, never the id, never a foreign key.
     *
     * <p>A foreign key is excluded even when it reads as text, because writing one is a different act
     * from writing a value -- it re-parents a row, and a rule may well treat it differently.
     */
    private static DomainField settableTextField(DomainClass domainClass) {
        return firstField(domainClass, field ->
            field.getForeignClass() == null && Types.isStringType(typeOf(field)));
    }

    /** A whole-number column, preferring a foreign key, since nearly every class has one. */
    private static DomainField wholeNumberField(DomainClass domainClass) {
        DomainField foreignKey = firstField(domainClass, field -> field.getForeignClass() != null);
        if (foreignKey != null)
            return foreignKey;
        return firstField(domainClass, field -> Types.isNumberType(typeOf(field)));
    }

    private static DomainField firstField(DomainClass domainClass,
                                          java.util.function.Predicate<DomainField> wanted) {
        DomainField idField = domainClass.getIdField();
        DomainField best = null;
        for (DomainField field : domainClass.getFields()) {
            if (field == null || field == idField || field.getName() == null)
                continue;
            if ("id".equals(field.getName()))
                continue;
            // A field that is not persistent is not a column: it is an expression the model computes,
            // and no write can land on it. Tested FIRST because asking such a field for its type is
            // what used to throw -- see typeOf.
            if (!field.isPersistent() || field.getSqlColumnName() == null)
                continue;
            if (typeOf(field) == null || !wanted.test(field))
                continue;
            if (best == null || field.getName().compareTo(best.getName()) < 0)
                best = field;
        }
        return best;
    }

    /**
     * A field's type, or null when the model cannot work it out.
     *
     * <p>{@code DomainField.getType()} is not a getter for every field: a forwarding field derives its
     * type by PARSING its expression, and some of those expressions only resolve inside the query they
     * were written for. {@code Attendance.?} forwards through an expression naming an alias {@code d}
     * that exists in the enclosing select, so asking for its type throws {@code Unable to resolve
     * reference 'd' on class DocumentLine} -- which took down a whole sweep catalogue the first time
     * this walked all 109 classes.
     *
     * <p>Such a field is not a column and could never be written, so null here is the honest answer and
     * the persistence test above already excludes it. The catch stays as well: it costs nothing, and the
     * failure it prevents is the whole catalogue rather than one field.
     */
    private static dev.webfx.extras.type.Type typeOf(DomainField field) {
        try {
            return field.getType();
        } catch (Throwable e) {
            return null;
        }
    }
}
