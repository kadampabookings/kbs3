package org.kadampabookings.kbs.cli.writescope;

import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;
import org.kadampabookings.kbs.cli.writescope.WriteSweep.Answer;
import org.kadampabookings.kbs.cli.writescope.WriteSweep.Outcome;
import org.kadampabookings.kbs.cli.writescope.WriteSweep.Step;

import java.util.ArrayList;
import java.util.List;

/**
 * The guard that keeps a write sweep off production, and the summary a run ends with.
 *
 * <h3>Why the host guard is asserted here and not left to the command</h3>
 *
 * <p>It is the one that matters: everything else about this sweep is designed so the writes do not
 * last, and this is what stops them being attempted on the real database at all. Inside the command it
 * would need a session and a server to reach, which is to say nothing would ever exercise it.
 *
 * @author Claude Code
 */
public class WriteSweepPlanCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        section("Only staging and local");
        check("a staging host is allowed",
            WriteSweep.hostRefusal("wss://kbs-staging.kadampa.net") == null);
        check("localhost is allowed", WriteSweep.hostRefusal("ws://localhost:8080") == null);
        check("127.0.0.1 is allowed", WriteSweep.hostRefusal("ws://127.0.0.1:8080") == null);
        // The fail-closed half: anything NOT recognisable is refused, rather than production being
        // recognised by name. A host nobody taught this about is treated as the real thing.
        check("the production host is refused",
            WriteSweep.hostRefusal("wss://booking.kadampa.net") != null);
        check("an unknown host is refused too",
            WriteSweep.hostRefusal("wss://some-new-environment.example.com") != null);
        check("and the refusal says it treats the unrecognised as the real thing",
            WriteSweep.hostRefusal("wss://booking.kadampa.net").contains("treated as the real thing"));
        // The fallback arm would refuse a null host anyway (an unparseable server is not recognised),
        // so asserting "refused" alone passes even with the explicit branch removed -- which is how a
        // mutation showed this assertion was weaker than it read. The branch exists for its MESSAGE:
        // "names no server" tells an operator what to fix, where "is on ?" tells them nothing. So the
        // message is what is pinned.
        check("no server at all is refused", WriteSweep.hostRefusal(null) != null);
        check("and says the session names no server, rather than naming a host of '?'",
            WriteSweep.hostRefusal(null).contains("names no server"));
        check("a blank one too", WriteSweep.hostRefusal("  ").contains("names no server"));

        section("Where the self-test is allowed to land first");
        // The self-test is the one probe MEANT to execute: it writes a real row and prints that row's
        // id. Preferring reference tables keeps it off personal data when it has any choice.
        check("the preference is not empty", !WriteSweep.SELF_TEST_PREFERENCE.isEmpty());
        check("and names no table that holds people",
            WriteSweep.SELF_TEST_PREFERENCE.stream().noneMatch(name ->
                name.equals("Person") || name.equals("Document") || name.equals("Mail")
                || name.equals("FrontendAccount") || name.equals("History")
                || name.contains("Chat") || name.contains("Support")));
        check("Country comes before Event, which is configuration but organisation-shaped",
            WriteSweep.SELF_TEST_PREFERENCE.indexOf("Country")
                < WriteSweep.SELF_TEST_PREFERENCE.indexOf("Event"));
        check("no duplicates, so the order is a real order",
            WriteSweep.SELF_TEST_PREFERENCE.size()
                == new java.util.LinkedHashSet<>(WriteSweep.SELF_TEST_PREFERENCE).size());

        section("Nothing the policies read is poisoned");
        // The gate that stopped this command running is gone, because its cause is fixed: the poison
        // no longer lands on the target id. What replaces it is this invariant, enforced by
        // WriteProbe.refusal() -- the companion is the probe PLUS something, so every value the
        // policies judge is identical in both. A probe that breaks it is never sent.
        WriteProbe additive = new WriteProbe("p", "Event", Verb.UPDATE,
            "update Event set a=$1 where id=$2", new Object[]{"x", 1},
            "update Event set a=$1 where id=$2 and b=$3", new Object[]{"x", 1, WriteProbe.POISON});
        check("a probe whose companion only adds is asked", additive.refusal() == null);
        WriteProbe altered = new WriteProbe("p", "Event", Verb.UPDATE,
            "update Event set a=$1 where id=$2", new Object[]{"x", 1},
            "update Event set a=$1 where id=$2", new Object[]{"x", WriteProbe.POISON});
        check("one that changes the target id is not", altered.refusal() != null);
        check("and the sweep reports that as SKIPPED, never as a verdict",
            WriteVerdict.skipped(altered.refusal()).outcome() == WriteVerdict.Outcome.SKIPPED);

        section("Statements per step");
        // Two per step is not an implementation detail: it is the companion that undoes the write, and
        // a plan that reported one per step would be telling the operator half the cost.
        check("a step is two statements", WriteSweep.statementCount(1) == 2);
        check("and a plan scales with it", WriteSweep.statementCount(296) == 592);

        section("How an answer is classified");
        Step step = new Step("Event", Verb.UPDATE);
        check("a poisoned failure is allowed",
            new Answer(step, WriteVerdict.of("x \"" + WriteProbe.POISON + "\""), null).outcome()
                == Outcome.ALLOWED);
        check("an authorized-but-broken one is allowed too — it is the authorization being measured",
            new Answer(step, WriteVerdict.of("23503 fk"), null).outcome() == Outcome.ALLOWED);
        check("a policy refusal is refused",
            new Answer(step, WriteVerdict.of("nope"), null).outcome() == Outcome.REFUSED);
        check("a read-only session is refused",
            new Answer(step, WriteVerdict.of(WriteVerdict.READ_ONLY_MARKER + " no"), null).outcome()
                == Outcome.REFUSED);
        check("no verdict at all means no row was found, not a pass",
            new Answer(step, null, "nothing to aim at").outcome() == Outcome.NO_ROW);
        check("a tool failure is its own outcome, never a refusal",
            new Answer(step, WriteVerdict.of("The transaction of 2 statements did not answer within 30000ms."),
                       null).outcome() == Outcome.TOOL_FAILURE);
        check("an interrupt likewise",
            new Answer(step, WriteVerdict.of("The transaction was interrupted."), null).outcome()
                == Outcome.TOOL_FAILURE);
        check("and a tool failure stops the run — a timed-out batch is still executing",
            WriteVerdict.of("x did not answer within 30000ms.").mustStop());
        check("an unclassifiable failure is UNKNOWN",
            new Answer(step, WriteVerdict.of(null), null).outcome() == Outcome.UNKNOWN);
        check("a committed one keeps its own name",
            new Answer(step, WriteVerdict.committed(
                new WriteProbe("p", "Event", Verb.UPDATE, "update Event set a=$1 where id=$2",
                               new Object[]{"x", 1}, "update Event set a=$1 where id=$2 and b=$3",
                               new Object[]{"x", 1, WriteProbe.POISON})), null).outcome() == Outcome.COMMITTED);

        section("The summary names what did not happen");
        List<Answer> clean = new ArrayList<>();
        clean.add(new Answer(step, WriteVerdict.of("x \"" + WriteProbe.POISON + "\""), null));
        clean.add(new Answer(step, WriteVerdict.of("nope"), null));
        String summary = WriteSweep.summarise(clean);
        check("it counts what happened", summary.contains("allowed 1") && summary.contains("refused 1"));
        // A summary listing only non-zero outcomes would read as reassuring on exactly the run where
        // the number that matters is absent because nothing reached it.
        check("and still names committed, at zero", summary.contains("committed 0"));
        check("and unknown, at zero", summary.contains("unknown 0"));
        check("and tool_failure, at zero", summary.contains("tool_failure 0"));
        check("but not the ordinary zeroes", !summary.contains("no_row"));
        check("an empty run still names them",
            WriteSweep.summarise(List.of()).contains("committed 0"));
        check("a null list does not throw", WriteSweep.summarise(null) != null);

        section("Stopping");
        check("a clean run does not stop", !WriteSweep.mustStop(clean));
        List<Answer> committed = new ArrayList<>(clean);
        committed.add(new Answer(step, WriteVerdict.committed(
            new WriteProbe("p", "Event", Verb.UPDATE, "update Event set a=$1 where id=$2",
                           new Object[]{"x", 1}, "update Event set a=$1 where id=$2 and b=$3",
                           new Object[]{"x", 1, WriteProbe.POISON})), null));
        check("one committed step stops the run", WriteSweep.mustStop(committed));
        check("a null list does not", !WriteSweep.mustStop(null));

        System.out.println();
        System.out.println("WriteSweepPlanCheck: " + pass + " passed, " + fail + " failed");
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
