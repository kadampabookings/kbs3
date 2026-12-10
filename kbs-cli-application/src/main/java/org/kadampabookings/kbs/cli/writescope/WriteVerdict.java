package org.kadampabookings.kbs.cli.writescope;

/**
 * What the server answered to one {@link WriteProbe}, and which layer answered it.
 *
 * <h3>The discriminator is the poison, not the wording</h3>
 *
 * <p>Both outcomes come back as a failed future carrying a message, so something has to tell "you may
 * not do this" from "you may, and the companion then stopped it". Matching refusal wording would couple
 * this sweep to every policy's phrasing, and would quietly start reading every refusal as ALLOWED the
 * day one of them was reworded.
 *
 * <p>So the mark is {@link WriteProbe#POISON} itself. Postgres quotes the offending value in
 * {@code 22P02 invalid input syntax for type integer: "..."}, and that string exists nowhere else in
 * the system because this sweep is the only thing that sends it. A message carrying it can only be the
 * companion's execution error, which can only have happened after authorization passed.
 *
 * <h3>Why {@link Outcome#COMMITTED} is an alarm and not a result</h3>
 *
 * <p>A probe batch must never succeed. Success means the companion did not fail, which means the
 * transaction committed, which means the probe's write is now permanent in the database. It is reported
 * as its own outcome rather than folded into ALLOWED precisely because the sweep must STOP: every
 * assumption this design rests on has just been shown false, and the next probe would do it again.
 *
 * <h3>Why an unclassifiable failure is not ALLOWED</h3>
 *
 * <p>{@link Outcome#INCONCLUSIVE} exists so that "we could not tell" is never recorded as either answer.
 * A sweep whose unknowns read as REFUSED understates what callers can do, which is the comfortable
 * direction and the dishonest one.
 *
 * @author Claude Code
 */
public record WriteVerdict(Outcome outcome, String detail) {

    public enum Outcome {
        /** Authorization refused it. Nothing reached the database: the refusal happens before execution. */
        REFUSED,
        /** The session itself may not write at all, whatever the statement — a device-login session. */
        REFUSED_READ_ONLY_SESSION,
        /** Authorized; the companion then failed and the transaction rolled back. Nothing persisted. */
        ALLOWED,
        /** Authorized, but the probe's own statement failed before the companion. Also rolled back. */
        ALLOWED_BUT_BROKEN,
        /** The batch SUCCEEDED, so the write committed. The sweep must stop. */
        COMMITTED,
        /** A failure that could not be attributed to a layer. Never read as either answer. */
        INCONCLUSIVE,
        /** The tool itself failed before or instead of getting an answer. Never read as a refusal. */
        TOOL_FAILURE,
        /** Not asked, and why. */
        SKIPPED
    }

    /** The marker the submit provider puts on a refusal aimed at the whole session rather than a statement. */
    public static final String READ_ONLY_MARKER = "[ReadOnlySessionError]";

    /**
     * Phrases that mean THIS TOOL failed, not that the server refused.
     *
     * <p>{@code ClientRuntime.await} raises an {@code IllegalStateException} for a timeout and for an
     * interrupt, and {@code DqlSubmitRunner} raises one before sending if the write-door guard trips.
     * None of those carries a SQLSTATE, so without this they would land in the REFUSED arm -- and a run
     * whose bus had died, or whose write door had closed, would print "refused" for every step and read
     * as a clean sweep of a thoroughly locked-down caller. That is the most flattering way for this
     * instrument to be broken, which is why it is named rather than left to the default.
     *
     * <p>A timeout is worse than it looks: the batch is still executing on the server while the sweep
     * moves on, so the run must stop rather than interleave with it.
     */
    private static final String[] TOOL_FAILURE_MARKERS = {
        "did not answer within", "was interrupted.", "The write door"
    };

    /** Whether this verdict says the caller may perform the write. */
    public boolean allowed() {
        return outcome == Outcome.ALLOWED || outcome == Outcome.ALLOWED_BUT_BROKEN;
    }

    /**
     * Whether the sweep must stop rather than ask anything else.
     *
     * <p>COMMITTED because a write has landed; TOOL_FAILURE because a timed-out batch is still running
     * on the server, and because every later answer would be the tool's silence rather than the
     * server's word.
     */
    public boolean mustStop() {
        return outcome == Outcome.COMMITTED || outcome == Outcome.TOOL_FAILURE;
    }

    /** The verdict for a probe that was never asked. */
    public static WriteVerdict skipped(String why) {
        return new WriteVerdict(Outcome.SKIPPED, why);
    }

    /** The verdict for a probe batch that came back successful, which must not happen. */
    public static WriteVerdict committed(WriteProbe probe) {
        return new WriteVerdict(Outcome.COMMITTED,
            "The probe batch SUCCEEDED, so its companion did not fail and the transaction committed."
            + " The write performed by " + probe.name() + " (" + probe.verb() + " " + probe.entity()
            + ") is now permanent and nothing here undid it. Every later probe would do the same, so the"
            + " sweep stops. Check the companion reached the server with its poisoned parameter before"
            + " running this again.");
    }

    /**
     * The verdict for a failed probe batch, read from the server's message.
     *
     * @param message the failure's message, which may be null
     */
    public static WriteVerdict of(String message) {
        String text = message == null ? "" : message;
        if (text.contains(WriteProbe.POISON))
            // Only this sweep sends that string, so only the companion's execution error can carry it --
            // and the companion runs only once authorization has passed for every statement of the batch.
            return new WriteVerdict(Outcome.ALLOWED,
                "Authorized; the companion then failed in Postgres and the transaction rolled back.");
        if (text.contains(READ_ONLY_MARKER))
            return new WriteVerdict(Outcome.REFUSED_READ_ONLY_SESSION, text);
        for (String marker : TOOL_FAILURE_MARKERS)
            if (text.contains(marker))
                return new WriteVerdict(Outcome.TOOL_FAILURE, text);
        if (looksLikeExecution(text))
            // Authorization passed -- an authorization refusal never reaches Postgres -- but the probe's
            // own statement failed before the companion could run. Still inside the transaction, so still
            // rolled back; the caller may do this, and the statement needs fixing.
            return new WriteVerdict(Outcome.ALLOWED_BUT_BROKEN,
                "Authorized, but the probe's own statement failed before the companion: " + text);
        if (text.isBlank())
            return new WriteVerdict(Outcome.INCONCLUSIVE,
                "The batch failed with no message, so which layer refused it cannot be told.");
        return new WriteVerdict(Outcome.REFUSED, text);
    }

    /**
     * Whether a message is Postgres answering rather than a policy.
     *
     * <p>SQLSTATEs rather than wording, and only those that mean "the database tried and could not":
     * a policy refusal carries no SQLSTATE at all, so the absence of one is what makes the default arm
     * REFUSED. Deliberately short — a code not listed here lands in REFUSED, which understates what the
     * caller can do and is the direction to be wrong in.
     */
    private static boolean looksLikeExecution(String text) {
        return text.contains("22P02")   // invalid text representation
            || text.contains("22001")   // string data right truncation -- the marker is 17 characters,
                                        // and plenty of columns here are shorter than that, so without
                                        // this an authorized update would read as REFUSED
            || text.contains("22003")   // numeric value out of range
            || text.contains("22007")   // invalid datetime format
            || text.contains("23P01")   // exclusion violation
            || text.contains("23502")   // not null violation
            || text.contains("23503")   // foreign key violation
            || text.contains("23505")   // unique violation
            || text.contains("23514")   // check violation
            || text.contains("42804")   // datatype mismatch
            || text.contains("P0001");  // raise_exception, i.e. a trigger spoke
    }
}
