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
        Throwable throwThis;
        boolean commit; // return normally, i.e. the batch committed

        @Override
        public void send(String statement, Object[] probeParameters, Object[] poisoned) throws Exception {
            sent.add(probeParameters);
            sent.add(poisoned);
            if (commit)
                return;
            if (throwThis instanceof Exception e)
                throw e;
            throw new RuntimeException(throwThis);
        }
    }

    public static void main(String[] args) {
        WriteProbe probe = new WriteProbe("update an event", "Event", Verb.UPDATE,
            "update Event set state=$1 where id=$2", new Object[]{"TESTING", 2044});

        section("Asking a probe");
        Spy spy = new Spy();
        spy.throwThis = new RuntimeException("invalid input syntax: \"" + WriteProbe.POISON + "\"");
        WriteVerdict allowed = new WriteSweepRunner(spy).ask(probe);
        check("a poison message reads as ALLOWED", allowed.outcome() == Outcome.ALLOWED);
        check("the probe's own parameters went first",
            Arrays.equals((Object[]) spy.sent.get(0), new Object[]{"TESTING", 2044}));
        // If the companion were sent with the probe's parameters it would SUCCEED, the batch would
        // commit, and the probe's write would last. This is the assertion that the undo is real.
        check("and the companion's were POISONED, not a copy of the probe's",
            WriteProbe.POISON.equals(((Object[]) spy.sent.get(1))[1])
            && "TESTING".equals(((Object[]) spy.sent.get(1))[0]));

        Spy committing = new Spy();
        committing.commit = true;
        check("a batch that succeeds is COMMITTED, not ALLOWED",
            new WriteSweepRunner(committing).ask(probe).outcome() == Outcome.COMMITTED);
        check("and it stops the sweep", new WriteSweepRunner(committing).ask(probe).mustStop());

        section("A probe that cannot be poisoned is never sent");
        Spy never = new Spy();
        WriteProbe unpoisonable = new WriteProbe("no id", "Person", Verb.UPDATE,
            "update Person set firstName=$1 where email=$2", new Object[]{"x", "a@b.c"});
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

        section("A read that fails answers nothing");
        Spy unread = new Spy();
        SelfTestResult beforeFailed = new WriteSweepRunner(unread)
            .selfTest(probe, () -> { throw new RuntimeException("no connection"); });
        check("a failed read BEFORE the probe is NOT_READ", beforeFailed.conclusion() == SelfTest.NOT_READ);
        check("and the probe was never sent", unread.sent.isEmpty());
        check("and the sweep may not run", !beforeFailed.sweepMayRun());

        Spy afterSpy = new Spy();
        afterSpy.throwThis = new RuntimeException("22P02: \"" + WriteProbe.POISON + "\"");
        boolean[] first = { true };
        SelfTestResult afterFailed = new WriteSweepRunner(afterSpy).selfTest(probe, () -> {
            if (first[0]) { first[0] = false; return "OPEN"; }
            throw new RuntimeException("connection lost");
        });
        check("a failed read AFTER the probe is NOT_READ too", afterFailed.conclusion() == SelfTest.NOT_READ);
        check("and it says the probe DID execute", afterFailed.detail().contains("probe executed"));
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
