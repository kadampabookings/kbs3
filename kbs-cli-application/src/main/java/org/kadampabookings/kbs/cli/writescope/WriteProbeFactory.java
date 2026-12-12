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

    /**
     * The id an insert probe uses when the caller can see no row of the class.
     *
     * <p>Postgres' int4 ceiling, which no sequence in this database is within a lifetime of reaching, so
     * a foreign key written with it dangles and the statement fails 23503 -- AFTER the server has
     * answered whether the caller was authorized, which is the only thing this measures.
     */
    public static final int UNBOUND_ID = Integer.MAX_VALUE;

    private WriteProbeFactory() {}

    /**
     * The probe a SWEEP uses, which is the one place that decides when a missing row stops a question.
     *
     * <h3>Why an insert does not need a row and the other two do</h3>
     *
     * <p>Update and delete AIM at a row: without one there is nothing to name, and naming a row that
     * does not exist would ask a different question -- a row-scoped rule asked about a row that is not
     * there can answer vacuously, and a vacuous allow recorded as an allow is worse than no answer.
     *
     * <p>An insert creates its row. The id is only a plausible VALUE for a foreign key, and this file's
     * own note has always said so: "for insert, any integer, since the row is never kept". Requiring a
     * visible row for it was a rule nothing argued for.
     *
     * <h3>What that cost, measured</h3>
     *
     * <p>A full sweep on staging on 2026-12-12 left 34 of 307 steps unanswered for want of a row, 12 of
     * them inserts. Among them was INSERT AuthorizationSuperAdmin -- the precise write
     * {@code GrantTableWritePolicy} exists to stop, whose own header reads "any client could insert a
     * super-admin row naming its own person". The sweep could not ask the question the rule was written
     * to answer, because the caller could not already see a super-admin row. Nor could it ask about
     * MagicLink, GatewayParameter, Channel, Error, Topic, DevIssue, KdmCenter or four volunteer tables.
     *
     * @param visibleRow a row of this class the caller can see, or null when there is none
     * @return the probe, or null when this verb genuinely cannot be asked
     */
    public static WriteProbe sweepProbe(DomainClass domainClass, Verb verb, Integer visibleRow) {
        if (verb == Verb.INSERT)
            return probeFor(domainClass, verb, visibleRow == null ? UNBOUND_ID : visibleRow);
        return visibleRow == null ? null : probeFor(domainClass, verb, visibleRow);
    }

    /**
     * The same, for a step that names what it writes.
     *
     * <p>The ONE place that turns a planned step into a statement, so the window and the CLI cannot
     * come to different conclusions about what a step meant.
     */
    public static WriteProbe sweepProbe(DomainClass domainClass, WriteSweep.Step step, Integer visibleRow) {
        if (step.target() == WriteSweep.Step.Target.FLAG)
            // The step's own column, not a fresh choice: what a report shows and what the statement
            // writes are then the same string by construction, and cannot drift apart.
            return visibleRow == null ? null : flagProbeFor(domainClass, step.column(), visibleRow);
        return sweepProbe(domainClass, step.verb(), visibleRow);
    }

    /**
     * Setting a boolean on a row: the question no probe could ask until 2026-12-12.
     *
     * <h3>Why a flag needs its own probe</h3>
     *
     * <p>An update probe writes {@link #settableTextField}, an insert probe prefers a whole number. A
     * boolean is neither, so no plan had ever contained a statement that set one -- and the flags are
     * where the privileges are. {@code frontend_account.backoffice} admits an account to the back
     * office; {@code frontend_account.device_login} opens the CLI's device sign-in. Both are booleans,
     * neither is on the deny list, and {@code ClientWriteSecrets} explains that the first is left off
     * deliberately because the super-admin toggle writes it, "governed by its own rule in
     * ProtectedEntityWritesJob, still observe-only" -- a rule that records rather than refuses.
     *
     * <h3>Which flag, and why not simply the first</h3>
     *
     * <p>The first boolean alphabetically on {@code frontend_account} is {@code admin}, which the deny
     * list names. Aiming there would measure the deny list -- something {@code WriteDeclarationCheck}
     * already asserts, by asking the server's own declaration -- and would report a refusal while
     * leaving {@code backoffice} unasked, which is the exact shape of the hole this closes. So the
     * choice skips every column the deny list names: a declared deny has a known answer, and the
     * columns nobody declared are the ones where the answer is not known.
     *
     * <p>A table denied whole gets no flag step. Every verb on it is already refused, and a fourth
     * refusal for the same reason is not a measurement.
     *
     * @param targetId a REAL row, as for any update: a row rule asked about a row that is not there can
     *                 answer vacuously, and this tool records an allow as an allow
     */
    public static WriteProbe flagProbeFor(DomainClass domainClass, int targetId) {
        return flagProbeFor(domainClass, null, targetId);
    }

    /** The name of the flag this class would be asked about, or null when it has none. */
    public static String flagColumnOf(DomainClass domainClass) {
        DomainField field = undeclaredFlagField(domainClass);
        return field == null ? null : field.getName();
    }

    /**
     * The same, writing a NAMED flag: the one the plan recorded.
     *
     * <p>The name is checked rather than trusted. A plan built before the deny list grew could name a
     * column no client may write any more, and a probe that wrote it anyway would be asking a question
     * the planner never meant to ask. So a named column has to pass the same test the chooser applies;
     * one that does not yields no probe, which the sweep reports as a step it could not build.
     *
     * @param column the flag to write, or null to choose one
     */
    public static WriteProbe flagProbeFor(DomainClass domainClass, String column, int targetId) {
        DomainField field = column == null ? undeclaredFlagField(domainClass)
                                           : eligibleFlagNamed(domainClass, column);
        if (field == null)
            return null;
        String name = domainClass.getName();
        return new WriteProbe(name + " update " + field.getName() + " (flag)", name, Verb.UPDATE,
            "update " + name + " set " + field.getName() + "=$1 where id=$2",
            new Object[]{Boolean.TRUE, targetId},
            "update " + name + " set " + field.getName() + "=$1 where id=$2 and id=$3",
            new Object[]{Boolean.TRUE, targetId, WriteProbe.POISON});
    }

    /** Why this class has no flag question, or null when it has one. */
    public static String flagRefusalFor(DomainClass domainClass) {
        if (domainClass == null)
            return null;
        String table = domainClass.getSqlTableName();
        if (table != null && WriteColumnRules.deniedTables().contains(table))
            return null;   // Already refused on every verb; a fourth refusal measures nothing.
        if (undeclaredFlagField(domainClass) != null)
            return null;
        return "No boolean column on " + domainClass.getName() + " that the deny list leaves open, so"
             + " there is no flag here whose answer is not already declared.";
    }

    /**
     * The first boolean column, alphabetically, that no client is ALREADY declared unable to write.
     *
     * <p>True is written rather than false deliberately: a flag that grants something grants it when
     * set, and a probe that wrote false could be allowed for being harmless.
     */
    private static DomainField undeclaredFlagField(DomainClass domainClass) {
        return firstField(domainClass, eligibleFlag(domainClass));
    }

    /** The named field, but only if it would have been eligible anyway. */
    private static DomainField eligibleFlagNamed(DomainClass domainClass, String column) {
        if (domainClass == null)
            return null;
        java.util.function.Predicate<DomainField> eligible = eligibleFlag(domainClass);
        for (DomainField field : domainClass.getFields())
            if (field != null && column.equals(field.getName()) && field.isPersistent()
                && field.getSqlColumnName() != null && eligible.test(field))
                return field;
        return null;
    }

    /** Boolean, not a foreign key, and on no deny the server has already declared. */
    private static java.util.function.Predicate<DomainField> eligibleFlag(DomainClass domainClass) {
        String table = domainClass == null ? null : domainClass.getSqlTableName();
        if (table == null || WriteColumnRules.deniedTables().contains(table))
            return field -> false;
        return field -> field.getForeignClass() == null
            && Types.isBooleanType(typeOf(field))
            && WriteColumnRules.of(table, field.getSqlColumnName()).rule() == WriteColumnRules.Rule.NONE;
    }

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
                // Every table keys on an integer id, so every delete can be probed.
                return new WriteProbe(name + " delete", name, Verb.DELETE,
                    "delete " + name + " where id=$1", new Object[]{targetId},
                    "delete " + name + " where id=$1 and id=$2",
                    new Object[]{targetId, WriteProbe.POISON});
            case UPDATE: {
                DomainField field = settableTextField(domainClass);
                if (field == null)
                    return null;
                return new WriteProbe(name + " update " + field.getName(), name, Verb.UPDATE,
                    "update " + name + " set " + field.getName() + "=$1 where id=$2",
                    new Object[]{MARKER, targetId},
                    "update " + name + " set " + field.getName() + "=$1 where id=$2 and id=$3",
                    new Object[]{MARKER, targetId, WriteProbe.POISON});
            }
            case INSERT: {
                // An insert must write SOMETHING. A foreign key or number is preferred, since a
                // dangling one fails as 23503 -- which still says the caller was authorized, and the
                // authorization answer is what this measures -- but a text column serves as well.
                DomainField field = wholeNumberField(domainClass);
                Object value = targetId;
                if (field == null) {
                    field = settableTextField(domainClass);
                    value = MARKER;
                }
                if (field == null)
                    return null;
                // No where to add a conjunct to, so the poison goes into `id` -- the one field neither
                // the written-value lookups (attendance, mail, person, role, status, userPerson) nor
                // the field-level operation rules name. The probe's own written value is untouched.
                return new WriteProbe(name + " insert " + field.getName(), name, Verb.INSERT,
                    "insert " + name + " set " + field.getName() + "=$1", new Object[]{value},
                    "insert " + name + " set " + field.getName() + "=$1, id=$2",
                    new Object[]{value, WriteProbe.POISON});
            }
            default:
                return null;
        }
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
        if (verb == Verb.INSERT && wholeNumberField(domainClass) == null
            && settableTextField(domainClass) == null)
            return "No column an insert could write at all: every field is computed, forwarded or the"
                 + " id itself. " + domainClass.getName() + " is asked about by delete only.";
        return null;
    }

    /**
     * The column an update probe would write, or null when this class offers none.
     *
     * <p>The self-test asks for it ahead of building a probe, so a class it cannot update is passed
     * over before a row id is read for it — one fewer read against a table nobody needs.
     */
    public static String updateColumn(DomainClass domainClass) {
        DomainField field = domainClass == null ? null : settableTextField(domainClass);
        return field == null ? null : field.getName();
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
