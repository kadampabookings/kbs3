package org.kadampabookings.kbs.cli.writescope;

import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;
import org.kadampabookings.kbs.cli.writescope.WriteSweepRunner.ProbeSender;
import org.kadampabookings.kbs.cli.writescope.WriteSweepRunner.SelfTest;
import org.kadampabookings.kbs.cli.writescope.WriteSweepRunner.SelfTestResult;
import org.kadampabookings.kbs.cli.writescope.WriteVerdict.Outcome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Asking a probe, and the self-test that has to pass before any probe is asked.
 *
 * <h3>The assertions that matter most are about what was NOT sent</h3>
 *
 * <p>Several of these check that the sender was never called. That is the shape of every failure this
 * design can have: a write that went out when it should not have, or went out without the companion that
 * undoes it. A verdict read wrongly is a wrong report; a write sent wrongly is a changed database.
 *
 * @author Claude Code
 */
public class WriteSweepRunnerCheck {

    private static int pass, fail;

    /** Records what it was asked to send, and fails however the test says to. */
    private static final class Spy implements ProbeSender {
        final List<Object[]> sent = new ArrayList<>();
        final List<String> statements = new ArrayList<>();
        Throwable throwThis;
        boolean commit; // return normally, i.e. the batch committed

        @Override
        public void send(String probeStatement, Object[] probeParameters,
                         String companionStatement, Object[] companionParameters) throws Exception {
            sent.add(probeParameters);
            sent.add(companionParameters);
            statements.add(probeStatement);
            statements.add(companionStatement);
            if (commit)
                return;
            if (throwThis instanceof Exception e)
                throw e;
            throw new RuntimeException(throwThis);
        }
    }

    public static void main(String[] args) {
        WriteProbe probe = new WriteProbe("update an event", "Event", Verb.UPDATE,
            "update Event set state=$1 where id=$2", new Object[]{"TESTING", 2044},
            "update Event set state=$1 where id=$2 and organization=$3",
            new Object[]{"TESTING", 2044, WriteProbe.POISON});

        section("Asking a probe");
        Spy spy = new Spy();
        spy.throwThis = new RuntimeException("invalid input syntax: \"" + WriteProbe.POISON + "\"");
        WriteVerdict allowed = new WriteSweepRunner(spy).ask(probe);
        check("a poison message reads as ALLOWED", allowed.outcome() == Outcome.ALLOWED);
        check("the probe's own parameters went first",
            Arrays.equals((Object[]) spy.sent.get(0), new Object[]{"TESTING", 2044}));
        // If the companion were sent with the probe's parameters it would SUCCEED, the batch would
        // commit, and the probe's write would last. This is the assertion that the undo is real.
        // The companion must keep the probe's OWN values -- the target id and the written values are
        // what the policies judge, and changing one asks the server a different question. The poison
        // rides in the extra parameter only.
        check("the companion kept the probe's values and added the poison",
            "TESTING".equals(((Object[]) spy.sent.get(1))[0])
            && Integer.valueOf(2044).equals(((Object[]) spy.sent.get(1))[1])
            && WriteProbe.POISON.equals(((Object[]) spy.sent.get(1))[2]));
        check("and the companion's statement is the probe's plus a conjunct",
            spy.statements.get(1).startsWith(spy.statements.get(0)));

        Spy committing = new Spy();
        committing.commit = true;
        check("a batch that succeeds is COMMITTED, not ALLOWED",
            new WriteSweepRunner(committing).ask(probe).outcome() == Outcome.COMMITTED);
        check("and it stops the sweep", new WriteSweepRunner(committing).ask(probe).mustStop());

        section("A probe that cannot be poisoned is never sent");
        Spy never = new Spy();
        WriteProbe unpoisonable = new WriteProbe("no companion", "Person", Verb.UPDATE,
            "update Person set firstName=$1 where id=$2", new Object[]{"x", 7}, null, null);
        WriteVerdict skipped = new WriteSweepRunner(never).ask(unpoisonable);
        check("its verdict is SKIPPED", skipped.outcome() == Outcome.SKIPPED);
        check("and NOTHING was sent", never.sent.isEmpty());

        section("Reading a message out of a wrapped failure");
        Spy wrapped = new Spy();
        wrapped.throwThis = new RuntimeException((String) null,
            new IllegalStateException("Document names no row it can be judged on"));
        check("a null top-level message does not hide the cause",
            new WriteSweepRunner(wrapped).ask(probe).outcome() == Outcome.REFUSED);
        // Throwable.initCause refuses to make a throwable its OWN cause, so the only cycle worth
        // asserting on is the two-step one it does permit -- which is exactly the one a guard written
        // as "stop when the cause is itself" would miss, and would walk forever on.
        Spy cycle = new Spy();
        RuntimeException a = new RuntimeException((String) null);
        RuntimeException b = new RuntimeException((String) null, a);
        a.initCause(b);
        cycle.throwThis = a;
        check("a two-step cause cycle does not hang, and is INCONCLUSIVE",
            new WriteSweepRunner(cycle).ask(probe).outcome() == Outcome.INCONCLUSIVE);

        section("The self-test decides whether a sweep may run at all");
        Spy ok = new Spy();
        ok.throwThis = new RuntimeException("22P02: \"" + WriteProbe.POISON + "\"");
        SelfTestResult rolledBack = new WriteSweepRunner(ok).selfTest(probe, () -> "OPEN");
        check("executed and unchanged is ROLLED_BACK", rolledBack.conclusion() == SelfTest.ROLLED_BACK);
        check("and the sweep may run", rolledBack.sweepMayRun());

        // THE DEFECT THE FIRST REAL RUN FOUND, PINNED. A probe whose OWN statement fails never wrote
        // anything, so the row coming back unchanged says only that it was never touched. Accepting
        // that as proof made the gate green on staging (2026-12-10) without a single write having
        // happened: Country.fipsCode is two characters wide and the marker is seventeen, so the probe
        // died on 22001 and the self-test called it a demonstrated rollback.
        Spy probeBroke = new Spy();
        probeBroke.throwThis = new RuntimeException("ERROR: 22001 value too long for character varying(2)");
        SelfTestResult vacuous = new WriteSweepRunner(probeBroke).selfTest(probe, () -> "OPEN");
        check("a probe that failed on its own does NOT demonstrate rollback",
            vacuous.conclusion() == SelfTest.NOT_DEMONSTRATED);
        check("and the sweep may not run on it", !vacuous.sweepMayRun());
        check("and it says the row was never touched",
            vacuous.detail().contains("never touched"));
        // The companion's failure is the evidence, and it can only come after the write succeeded.
        check("only the companion's failure counts as a demonstration",
            rolledBack.verdict().outcome() == WriteVerdict.Outcome.ALLOWED
            && vacuous.verdict().outcome() == WriteVerdict.Outcome.ALLOWED_BUT_BROKEN);

        Spy changed = new Spy();
        changed.throwThis = new RuntimeException("22P02: \"" + WriteProbe.POISON + "\"");
        String[] value = { "OPEN" };
        SelfTestResult notRolledBack = new WriteSweepRunner(changed).selfTest(probe, () -> {
            String current = value[0];
            value[0] = "TESTING"; // the probe's write survived
            return current;
        });
        check("executed and CHANGED is NOT_ROLLED_BACK",
            notRolledBack.conclusion() == SelfTest.NOT_ROLLED_BACK);
        check("and the sweep may NOT run", !notRolledBack.sweepMayRun());
        check("and it says the write is still there",
            notRolledBack.detail().contains("still there"));

        // A self-test run as a caller who is refused exercises nothing: the write never executed, so the
        // rollback was never demonstrated. Reading that as a pass is how a sweep would start on an
        // assumption nobody tested.
        Spy refused = new Spy();
        refused.throwThis = new RuntimeException("Event may not be written by this caller");
        SelfTestResult notShown = new WriteSweepRunner(refused).selfTest(probe, () -> "OPEN");
        check("a REFUSED self-test is NOT_DEMONSTRATED, not a pass",
            notShown.conclusion() == SelfTest.NOT_DEMONSTRATED);
        check("and the sweep may NOT run", !notShown.sweepMayRun());
        check("and it says to run it as a caller entitled to the write",
            notShown.detail().contains("entitled to the write"));
        check("and it passes the server's own words through",
            notShown.detail().contains("may not be written by this caller"));

        // THE PROPERTY THE SWEEP'S SELF-TEST LOOP RELIES ON to tell those two apart: a read that
        // failed BEFORE the probe carries no verdict (nothing ran, so another class may be tried),
        // while one that failed AFTER carries the verdict of a probe that already executed (so
        // whether it rolled back is unknown and the run must stop). Confusing them either aborts a
        // sweep that could have run, or continues one that has left a write behind.
        section("A read that fails answers nothing");
        Spy unread = new Spy();
        SelfTestResult beforeFailed = new WriteSweepRunner(unread)
            .selfTest(probe, () -> { throw new RuntimeException("no connection"); });
        check("a failed read BEFORE the probe is NOT_READ", beforeFailed.conclusion() == SelfTest.NOT_READ);
        check("and the probe was never sent", unread.sent.isEmpty());
        check("and the sweep may not run", !beforeFailed.sweepMayRun());
        // No verdict: nothing was sent, so the sweep's loop is free to try another class rather than
        // report a read refusal as the run's result.
        check("and it carries NO verdict, so another class may be tried",
            beforeFailed.verdict() == null);

        Spy afterSpy = new Spy();
        afterSpy.throwThis = new RuntimeException("22P02: \"" + WriteProbe.POISON + "\"");
        boolean[] first = { true };
        SelfTestResult afterFailed = new WriteSweepRunner(afterSpy).selfTest(probe, () -> {
            if (first[0]) { first[0] = false; return "OPEN"; }
            throw new RuntimeException("connection lost");
        });
        check("a failed read AFTER the probe is NOT_READ too", afterFailed.conclusion() == SelfTest.NOT_READ);
        check("and it says the probe DID execute", afterFailed.detail().contains("probe executed"));
        // A verdict IS attached: the probe ran, so moving on to another class would leave a write
        // whose fate nobody established. This is what stops the loop.
        check("and it CARRIES a verdict, so the run must stop",
            afterFailed.verdict() != null && afterFailed.verdict().allowed());
        check("and the sweep may not run", !afterFailed.sweepMayRun());

        section("Only one conclusion lets a sweep run");
        int mayRun = 0;
        for (SelfTest conclusion : SelfTest.values())
            if (conclusion.sweepMayRun())
                mayRun++;
        check("exactly one of the four", mayRun == 1);
        check("and it is ROLLED_BACK", SelfTest.ROLLED_BACK.sweepMayRun());

        System.out.println();
        System.out.println("WriteSweepRunnerCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }
}
