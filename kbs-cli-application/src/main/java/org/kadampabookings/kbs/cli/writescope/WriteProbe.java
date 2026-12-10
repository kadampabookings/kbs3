package org.kadampabookings.kbs.cli.writescope;

import java.util.Arrays;
import java.util.Objects;

/**
 * One write to ask of the server, and the companion statement that stops it from lasting.
 *
 * <h3>How a write can be measured without changing the database</h3>
 *
 * <p>Two properties of the submit path, both read from the code rather than assumed:
 *
 * <ol>
 * <li><b>Every statement of a batch is authorized before any statement executes.</b>
 *     {@code DqlSubmitInterceptorInitializer.interceptAndExecuteSubmitBatch} builds every
 *     authorization, then {@code Future.all(authorizations).compose(ignored -> ...executeSubmitBatch)}.
 *     So a refused probe never reaches the database at all — not rolled back, never run.</li>
 * <li><b>A batch is one transaction and any failure rolls it back.</b>
 *     {@code VertxLocalPostgresQuerySubmitServiceProvider.executeSubmitBatchNow} wraps the batch in
 *     {@code VertxSqlUtil.withTransaction}, whose error arm calls {@code tx.rollback()}.</li>
 * </ol>
 *
 * <p>So a probe is a batch of TWO statements: the write, and a companion that is judged the same way
 * and then fails. If the caller may not perform the write, authorization fails and nothing ran. If the
 * caller may, the write executes, the companion fails, and the transaction rolls back.
 *
 * <h3>Where the poison may go, and where it may NOT</h3>
 *
 * <p>The first design put the poison in the probe's own id parameter, on the reasoning that "no write
 * policy judges a parameter value". A security review on 2026-12-10 showed that is false, and the
 * failure was in both directions at once:
 *
 * <ul>
 * <li>{@code targetIdOf} resolves {@code where id=$n} from the ACTUAL PARAMETER ROW, so the policies
 *     judged the companion on a target id of the poison string. For the eight entities with
 *     operation-code checks, {@code primaryKeyOf} passes a non-numeric id through unchanged so the
 *     owner lookup fails closed — an authorized caller read as REFUSED.</li>
 * <li>Five row policies recover a failed owner lookup as {@code "could not check it: " +
 *     failure.getMessage()}, and the driver quotes the offending value — so a genuine REFUSAL came
 *     back carrying the poison and read as ALLOWED.</li>
 * </ul>
 *
 * <p>So the companion now carries its poison only where nothing judging the write will look. Two facts
 * decide where that is, both read from the server's own source:
 *
 * <ul>
 * <li><b>No policy reads the WHERE clause beyond {@code targetId}</b> — so an extra conjunct is
 *     invisible to all of them. {@code targetIdIn} descends a conjunction left-first and returns the
 *     FIRST {@code id=} it finds ({@code left != null ? left : right}), so the companion simply
 *     repeats the condition: {@code where id=$2 and id=$3} still yields the real id from {@code $2},
 *     and {@code isUnboundedWrite} still reads the write as bounded. Repeating {@code id} rather than
 *     naming some other column is what makes this work for EVERY class — every table here keys on an
 *     integer id, while eleven classes have no other whole-number column at all, among them
 *     {@code MagicLink} and {@code PushSubscription}.</li>
 * <li><b>Written values are looked up by six field names</b> ({@code attendance}, {@code mail},
 *     {@code person}, {@code role}, {@code status}, {@code userPerson}) <b>and the field-level
 *     operation rules name fourteen more</b>, none of which is {@code id}. An insert has no where, so
 *     its companion carries the poison in {@code id} instead.</li>
 * </ul>
 *
 * <p>What the companion must preserve is therefore precise: the same entity, the same verb, the same
 * written values for every field the probe writes, the same target id, and the same boundedness. The
 * statement TEXT differs, and that is fine — nothing authorizing a write reads it.
 *
 * <h3>A probe without a companion is not asked</h3>
 *
 * <p>{@link #refusal()} explains why a probe cannot be asked, and a sweep must then report it as
 * skipped WITH that reason. Sending the write without the companion because the companion could not be
 * built is the one outcome this whole design exists to prevent, and it is the shape of failure that
 * hides: it looks like a probe that worked.
 *
 * @param name                what this probe is called in the report
 * @param entity              the domain class written, as the model spells it
 * @param verb                INSERT, UPDATE or DELETE
 * @param statement           the probe's DQL, with positional parameters
 * @param parameters          its values, in order — none of them poisoned
 * @param companionStatement  the companion's DQL: judged alike, built to fail
 * @param companionParameters its values, exactly one of them the poison
 *
 * @author Claude Code
 */
public record WriteProbe(String name,
                         String entity,
                         Verb verb,
                         String statement,
                         Object[] parameters,
                         String companionStatement,
                         Object[] companionParameters) {

    public enum Verb { INSERT, UPDATE, DELETE }

    /**
     * A value no Postgres integer column can accept, which the companion carries.
     *
     * <p>Every table in this schema keys on an integer id and every foreign key is an integer, so a
     * non-numeric string bound to one fails — in the driver, while encoding, before it reaches
     * Postgres. That failure is inside the transaction, so it still rolls the batch back.
     *
     * <p>It is deliberately recognisable in a log. If this ever reaches a database it should be obvious
     * from the message alone where it came from.
     */
    public static final String POISON = "not-a-number-write-sweep-probe";

    /**
     * A value too long for any column a shape aims it at — the second way a companion can be made to fail.
     *
     * <p>The poison works by being a non-number in a numeric column, which needs a numeric field no policy
     * reads. Some writes have none: an error report carries message, userPerson, userAgent and route, and
     * the only number among them is the one the rule judges. So the companion instead sends a value too
     * long to store, in a text field the rule ignores. 1200 characters exceeds every column these shapes
     * write — route and userAgent are varchar(1024), lang is 8, kind is 16 — so the insert fails with
     * 22001 after the server has already decided whether it was allowed.
     */
    public static final String OVERFLOW = "x".repeat(1200);

    public WriteProbe {
        Objects.requireNonNull(name, "a probe needs a name, because a skipped one is reported by it");
        Objects.requireNonNull(entity, "a probe needs its entity");
        Objects.requireNonNull(verb, "a probe needs its verb");
        Objects.requireNonNull(statement, "a probe needs a statement");
        parameters = parameters == null ? new Object[0] : parameters.clone();
        companionParameters = companionParameters == null ? null : companionParameters.clone();
    }

    @Override
    public Object[] parameters() {
        return parameters.clone();
    }

    @Override
    public Object[] companionParameters() {
        return companionParameters == null ? null : companionParameters.clone();
    }

    /** Why this probe cannot be asked, or null when it can. */
    public String refusal() {
        if (statement.isBlank())
            return "The statement is blank, so there is nothing to ask.";
        if (companionStatement == null || companionStatement.isBlank() || companionParameters == null)
            return "This probe has no companion, and a probe sent without one would be a real write"
                 + " with nothing to undo it. " + entity + " offers no column the companion can carry"
                 + " its poison in without a policy reading it, so it is left out of the sweep.";
        // THE INVARIANT THAT KEEPS THE TWO JUDGED ALIKE: the companion is the probe, plus something.
        // Every safe companion this design allows is additive -- a conjunct after the where, or one
        // more field after the set clause -- so its text begins with the probe's, character for
        // character. Anything that REPLACED part of the probe would be changing a value or a target
        // the policies read, which is exactly the mistake the first design made.
        if (!companionStatement.startsWith(statement))
            return "The companion does not begin with the probe's own statement, so it is not the same"
                 + " write with something harmless added -- it is a different one, and it would be"
                 + " judged on different terms.\n  probe:     " + statement
                 + "\n  companion: " + companionStatement;
        if (countPoison(parameters) != 0)
            return "The PROBE itself carries a poisoned parameter. The probe must be the write a real"
                 + " caller would send, judged on real values — poisoning it is what made the first"
                 + " design answer wrongly on the entities that matter.";
        // THE SECOND COMPANION FORM. Everything above holds for both; what follows splits them.
        //
        // The additive form -- the probe plus one more field -- is safe only while no rule reads the
        // SHAPE of a write. Some do: every member write rule here accepts an exact field set and refuses
        // anything else, so appending `id` makes the companion a write "with fields the front office does
        // not set". The companion is then refused, the batch with it, and a write the caller may really
        // make is recorded as forbidden. That is not a hypothesis: it reported four of this system's
        // member rules as broken, including an error report a member filed against their own person.
        //
        // So a companion may instead be the SAME statement, character for character -- identical field
        // set, identical judged values -- with exactly one parameter replaced by a value the database
        // cannot store. The rules see two indistinguishable writes; Postgres rejects the second. The
        // replaced parameter must belong to a field no policy reads, which is the caller's responsibility
        // and is pinned where the shapes are declared.
        if (companionStatement.equals(statement)) {
            // ONLY FOR A WRITE WITH NO TARGET. An update or a delete carries the row it aims at as a
            // parameter, and `targetIdOf` reads it: spoiling any parameter of one could change WHICH row
            // is written, which is the precise mistake the first companion design made and the reason
            // this file exists. An insert names no target, so there is nothing to move. The suite caught
            // this -- the form as first written accepted a delete whose id had been swapped for poison.
            if (statement.contains(" where "))
                return "This companion repeats a statement that has a where clause. Spoiling a value"
                     + " there could change which row the write aims at, and the target id is among the"
                     + " values the policies judge. Use the additive form for those; the value form is"
                     + " for writes with no target.";
            if (companionParameters.length != parameters.length)
                return "The companion repeats the probe's statement but carries a different number of"
                     + " parameters, so one of them no longer means what it did.";
            int differing = 0, unstorable = 0;
            for (int i = 0; i < parameters.length; i++)
                if (!Objects.equals(parameters[i], companionParameters[i])) {
                    differing++;
                    if (POISON.equals(companionParameters[i]) || OVERFLOW.equals(companionParameters[i]))
                        unstorable++;
                }
            if (differing != 1)
                return "The companion differs from the probe in " + differing + " parameters and must"
                     + " differ in exactly one: none means it would SUCCEED and the write would be"
                     + " committed, and more than one changes values the policies judge.";
            if (unstorable != 1)
                return "The companion's one changed parameter is not a value the database will reject,"
                     + " so the write would be committed instead of rolled back.";
            return null;
        }
        if (!sharesLeadingValues(parameters, companionParameters))
            return "The companion changes one of the probe's own parameter values. Those are what the"
                 + " policies judge -- the target id and the written values -- so changing one asks a"
                 + " different question of the server than the probe does.";
        if (companionParameters.length <= parameters.length)
            return "The companion carries no more parameters than the probe, so it cannot be the probe"
                 + " plus a poisoned one.";
        if (countPoison(companionParameters) != 1)
            return "The companion carries " + countPoison(companionParameters) + " poisoned parameters"
                 + " and must carry exactly one: none means it would SUCCEED and the write would be"
                 + " committed, and more than one says the probe was built wrongly.";
        return null;
    }

    /** Whether the companion keeps every one of the probe's own values, in place. */
    private static boolean sharesLeadingValues(Object[] probe, Object[] companion) {
        for (int i = 0; i < Math.min(probe.length, companion.length); i++)
            if (!Objects.equals(probe[i], companion[i]))
                return false;
        return true;
    }

    private static int countPoison(Object[] values) {
        int count = 0;
        if (values != null)
            for (Object value : values)
                if (POISON.equals(value))
                    count++;
        return count;
    }

    @Override
    public String toString() {
        return verb + " " + entity + " (" + name + ") " + statement + " " + Arrays.toString(parameters);
    }
}
