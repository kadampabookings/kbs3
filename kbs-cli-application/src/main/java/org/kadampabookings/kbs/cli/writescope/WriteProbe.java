package org.kadampabookings.kbs.cli.writescope;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * One write to ask of the server, and the companion statement that stops it from lasting.
 *
 * <h3>How a write can be measured without changing the database</h3>
 *
 * <p>Two properties of the submit path, both read from the code on 2026-12-10 rather than assumed:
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
 * <p>So a probe is a batch of TWO statements: the write, and a copy of it carrying one parameter that
 * Postgres cannot read. If the caller may not perform the write, authorization fails and nothing ran.
 * If the caller may, the write executes, the copy raises {@code 22P02}, and the transaction rolls back.
 * The two outcomes are told apart by WHICH layer refused, not by reading two messages for their wording —
 * see {@link WriteVerdict}.
 *
 * <h3>Why the companion is a copy of the probe</h3>
 *
 * <p>It has to be authorized identically, or it becomes the thing that gets refused and every probe
 * reads as "refused" for a reason belonging to the companion. Same entity, same verb, same target row,
 * same set clause: the only difference is a parameter value, which no write policy judges. Any other
 * statement — a write to some scratch table, a deliberate syntax error — would be judged on its own
 * terms and would answer a different question.
 *
 * <h3>A probe that cannot be poisoned is not run</h3>
 *
 * <p>{@link #poisoned()} returns null when no parameter can be made to fail, and a sweep must then
 * report the probe as skipped WITH that reason. The alternative — sending the write without a companion
 * because the companion could not be built — is the one outcome this whole design exists to prevent, and
 * it is exactly the shape of failure that hides: it looks like a probe that worked.
 *
 * @param name     what this probe is called in the report
 * @param entity   the domain class written, as the model spells it
 * @param verb     INSERT, UPDATE or DELETE
 * @param statement the DQL, with positional parameters
 * @param parameters the values, in order; one of them must be poisonable
 *
 * @author Claude Code
 */
public record WriteProbe(String name,
                         String entity,
                         Verb verb,
                         String statement,
                         Object[] parameters) {

    public enum Verb { INSERT, UPDATE, DELETE }

    /**
     * A value no Postgres integer column can accept, used to make the companion fail.
     *
     * <p>Every table in this schema keys on an integer {@code id}, so a non-numeric string bound where an
     * id is compared fails as {@code 22P02 invalid input syntax for type integer} whatever the entity —
     * which is what makes one companion shape work for all of them rather than one per table.
     *
     * <p>It is deliberately recognisable in a log. If this ever reaches a database it should be obvious
     * from the message alone where it came from.
     */
    public static final String POISON = "not-a-number-write-sweep-probe";

    public WriteProbe {
        Objects.requireNonNull(name, "a probe needs a name, because a skipped one is reported by it");
        Objects.requireNonNull(entity, "a probe needs its entity");
        Objects.requireNonNull(verb, "a probe needs its verb");
        Objects.requireNonNull(statement, "a probe needs a statement");
        parameters = parameters == null ? new Object[0] : parameters.clone();
    }

    @Override
    public Object[] parameters() {
        return parameters.clone();
    }

    /**
     * The index of the parameter the companion will poison, or -1 when there is none.
     *
     * <p>The LAST whole-number parameter, not the first. A write's trailing parameters are its where
     * clause and its leading ones are the values it sets; poisoning a set value can be refused by a
     * column rule or accepted by a text column, neither of which is the failure this needs. The id in
     * the where clause is an integer by construction.
     */
    public int poisonableIndex() {
        for (int i = parameters.length - 1; i >= 0; i--)
            if (isWholeNumber(parameters[i]))
                return i;
        return -1;
    }

    /** The companion's parameters, or null when this probe cannot be made to fail safely. */
    public Object[] poisoned() {
        int index = poisonableIndex();
        if (index < 0)
            return null;
        Object[] copy = parameters.clone();
        copy[index] = POISON;
        return copy;
    }

    /** Why this probe cannot be asked, or null when it can. */
    public String refusal() {
        if (statement.isBlank())
            return "The statement is blank, so there is nothing to ask.";
        if (poisonableIndex() < 0)
            return "No parameter of this probe is a whole number, so no companion can be built that"
                   + " Postgres is certain to refuse -- and a probe sent without one would be a real"
                   + " write with nothing to undo it. Give the probe an id parameter, or leave it out"
                   + " of the sweep.";
        return null;
    }

    /** The two statements to submit, probe first; empty when {@link #refusal()} says it cannot be asked. */
    public List<Object[]> batchParameters() {
        Object[] poisoned = poisoned();
        return poisoned == null ? List.of() : List.of(parameters(), poisoned);
    }

    private static boolean isWholeNumber(Object value) {
        if (value instanceof Integer || value instanceof Long || value instanceof Short)
            return true;
        if (!(value instanceof CharSequence text) || text.isEmpty())
            return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (i == 0 && c == '-' && text.length() > 1)
                continue;
            if (c < '0' || c > '9') // ASCII only: Character.isDigit accepts Devanagari and Arabic-Indic
                return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return verb + " " + entity + " (" + name + ") " + statement + " " + Arrays.toString(parameters);
    }
}
