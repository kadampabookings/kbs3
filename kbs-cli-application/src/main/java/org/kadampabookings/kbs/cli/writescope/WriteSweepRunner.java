package org.kadampabookings.kbs.cli.writescope;

import java.util.function.Supplier;

/**
 * Asks write probes and reads the answers, and refuses to start until rollback has been demonstrated.
 *
 * <h3>The sending is a seam, not a dependency</h3>
 *
 * <p>{@link ProbeSender} is named in terms of statements and parameters rather than WebFX's submit types
 * so that everything here can be exercised without a server. The production wiring is one lambda over
 * {@code DqlSubmitRunner.runBatch}; what is worth checking offline is the reading of the answer, and that
 * is where the damage would be.
 *
 * <h3>Why a sweep demonstrates rollback before it measures anything</h3>
 *
 * <p>The design rests on a transaction rolling back, which is a property of a running server and not of
 * this code — so it is checked against that server, on every run, before any other probe is asked. A
 * sweep that assumed it would be fine and was not would leave its changes spread across every table it
 * touched, and would look exactly like a sweep that worked.
 *
 * <p>{@link #selfTest} therefore demands THREE things, and a sweep may start only when it has all of
 * them: the probe came back ALLOWED, the read-back shows the old value, and the caller it ran as was
 * entitled to the write. The third is the one that is easy to lose: a self-test run as a caller who is
 * refused proves nothing at all, because the write never executed and the rollback was never exercised.
 * That outcome is {@link SelfTest#NOT_DEMONSTRATED}, and it stops the sweep just as a failure does.
 *
 * @author Claude Code
 */
public final class WriteSweepRunner {

    /**
     * Sends a probe and its companion as ONE batch.
     *
     * <p>The two statements differ in text — the companion carries an extra bound condition, or an
     * extra set field — but are judged alike by everything that authorizes a write. See
     * {@link WriteProbe} for why that is what matters and the id is not where the poison may go.
     *
     * <p>Returns normally ONLY if the batch committed — which must not happen, and is why this returns
     * void rather than row counts. Everything else arrives as the exception, whose message is the
     * verdict.
     */
    @FunctionalInterface
    public interface ProbeSender {
        void send(String probeStatement, Object[] probeParameters,
                  String companionStatement, Object[] companionParameters) throws Exception;
    }

    /** What the rollback self-test concluded, and whether the sweep may run. */
    public enum SelfTest {
        /** The write executed and the row came back unchanged. A sweep may run. */
        ROLLED_BACK(true),
        /** The write executed and the row came back CHANGED. The rollback does not work. */
        NOT_ROLLED_BACK(false),
        /** The probe never executed, so nothing was demonstrated either way. */
        NOT_DEMONSTRATED(false),
        /** The row could not be read back, so the question was not answered. */
        NOT_READ(false);

        private final boolean sweepMayRun;

        SelfTest(boolean sweepMayRun) { this.sweepMayRun = sweepMayRun; }

        public boolean sweepMayRun() { return sweepMayRun; }
    }

    /** The self-test's conclusion and what to tell whoever asked for the sweep. */
    public record SelfTestResult(SelfTest conclusion, WriteVerdict verdict, String detail) {
        public boolean sweepMayRun() { return conclusion.sweepMayRun(); }
    }

    private final ProbeSender sender;

    public WriteSweepRunner(ProbeSender sender) {
        this.sender = sender;
    }

    /**
     * Asks one probe and reads what came back.
     *
     * <p>A probe that cannot be poisoned is SKIPPED rather than sent — see {@link WriteProbe#refusal()}.
     * The alternative would be an ordinary write with nothing to undo it, reported as if it were a
     * measurement.
     */
    public WriteVerdict ask(WriteProbe probe) {
        String refusal = probe.refusal();
        if (refusal != null)
            return WriteVerdict.skipped(refusal);
        try {
            sender.send(probe.statement(), probe.parameters(),
                        probe.companionStatement(), probe.companionParameters());
        } catch (Throwable e) {
            return WriteVerdict.of(messageOf(e));
        }
        // The batch SUCCEEDED, so the companion did not fail and the transaction committed.
        return WriteVerdict.committed(probe);
    }

    /**
     * Demonstrates, against the server this run will sweep, that a probe leaves nothing behind.
     *
     * @param probe    a write the running caller is entitled to make, aimed at a real row
     * @param readBack reads the value the probe would change, as it stands now
     * @return what was concluded; a sweep may start only when {@link SelfTestResult#sweepMayRun()}
     */
    public SelfTestResult selfTest(WriteProbe probe, Supplier<String> readBack) {
        String before;
        try {
            before = readBack.get();
        } catch (Throwable e) {
            return new SelfTestResult(SelfTest.NOT_READ, null,
                "The row could not be read before the probe, so there is nothing to compare against: "
                + messageOf(e));
        }
        WriteVerdict verdict = ask(probe);
        // ONLY A PLAIN ALLOWED PROVES ANYTHING HERE, and the distinction is the whole self-test.
        // ALLOWED_BUT_BROKEN means the PROBE's own statement failed before the companion ran: nothing
        // was written, so nothing was undone, and the row coming back unchanged says only that it was
        // never touched. Accepting it made the self-test pass while demonstrating nothing -- measured
        // against staging on 2026-12-10, where Country.fipsCode is two characters wide and the
        // seventeen-character marker overflowed it, so the gate licensing ~600 real writes was green
        // without a single write having happened. A plain ALLOWED is the companion's failure quoting
        // the poison, which can only happen once the probe's own statement has succeeded.
        if (verdict.outcome() == WriteVerdict.Outcome.ALLOWED_BUT_BROKEN)
            return new SelfTestResult(SelfTest.NOT_DEMONSTRATED, verdict,
                "The probe was authorized but its own statement failed before the companion ran, so"
                + " nothing was written and nothing was rolled back. The row is unchanged because it"
                + " was never touched. Trying another class."
                + (verdict.detail() == null ? "" : " The server said: " + verdict.detail()));
        if (!verdict.allowed())
            // Nothing executed, so nothing was rolled back and nothing was shown. Running the sweep on
            // the strength of this would be running it on an assumption that was never tested.
            return new SelfTestResult(SelfTest.NOT_DEMONSTRATED, verdict,
                "The self-test probe did not execute (" + verdict.outcome() + "), so this run has NOT"
                + " shown that a probe rolls back. Run the self-test as a caller entitled to the write"
                + " it makes -- as it stands, every later probe would rest on an untested assumption."
                + (verdict.detail() == null ? "" : " The server said: " + verdict.detail()));
        String after;
        try {
            after = readBack.get();
        } catch (Throwable e) {
            return new SelfTestResult(SelfTest.NOT_READ, verdict,
                "The probe executed, but the row could not be read back afterwards, so whether it rolled"
                + " back is unknown: " + messageOf(e));
        }
        if (!equal(before, after))
            return new SelfTestResult(SelfTest.NOT_ROLLED_BACK, verdict,
                "The probe executed and the row CHANGED, so the transaction did not roll back. The write"
                + " this self-test made is still there and nothing here undid it. Every assumption the"
                + " sweep rests on has just been shown false, so it will not run.");
        return new SelfTestResult(SelfTest.ROLLED_BACK, verdict,
            "The probe's write EXECUTED -- the companion failed on the value Postgres could not bind,"
            + " which only happens after the write itself succeeded -- and the row came back unchanged:"
            + " a probe leaves nothing behind on this server.");
    }

    private static boolean equal(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    /**
     * The message to read a verdict from, walking to the cause when the top frame has nothing to say.
     *
     * <p>The submit path wraps failures, and a wrapper whose own message is null would otherwise be read
     * as INCONCLUSIVE when the cause below it names the policy perfectly well.
     *
     * <p>Bounded rather than guarded against self-causation. {@code Throwable.initCause} refuses to make
     * a throwable its own cause, so the obvious guard defends against the one cycle the JVM already
     * prevents -- while a two-step cycle (a caused by b, b caused by a) IS constructible and would walk
     * forever. A depth cap covers every cycle and needs no bookkeeping; nothing legitimate is wrapped
     * twenty deep.
     */
    private static String messageOf(Throwable e) {
        Throwable t = e;
        for (int depth = 0; t != null && depth < 20; t = t.getCause(), depth++) {
            String message = t.getMessage();
            if (message != null && !message.isBlank())
                return message;
        }
        return null;
    }
}
