package org.kadampabookings.kbs.cli.writescope;

import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;
import org.kadampabookings.kbs.cli.writescope.WriteVerdict.Outcome;

/**
 * The companion that undoes a write, and reading what came back.
 *
 * <h3>What these assertions are really guarding</h3>
 *
 * <p>The first design poisoned the probe's own id, and a security review showed the server reads that
 * id — so the companion was judged on the poison and the instrument answered wrongly in both
 * directions at once. Everything in the first two sections exists so that cannot come back: the
 * companion must be the probe PLUS something, keeping every value the probe sends, and the probe
 * itself must carry no poison at all.
 *
 * <p>The rest guards the other failure that looks like success: a message read as the wrong answer, or
 * a probe sent with nothing to undo it.
 *
 * @author Claude Code
 */
public class WriteProbeCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        WriteProbe update = new WriteProbe("update an event", "Event", Verb.UPDATE,
            "update Event set state=$1 where id=$2", new Object[]{"TESTING", 2044},
            "update Event set state=$1 where id=$2 and organization=$3",
            new Object[]{"TESTING", 2044, WriteProbe.POISON});

        section("The companion is the probe, plus something");
        check("a well-formed probe can be asked", update.refusal() == null);
        check("its companion begins with the probe's own statement",
            update.companionStatement().startsWith(update.statement()));
        check("and keeps every value the probe sends, in place",
            update.companionParameters()[0].equals("TESTING")
            && update.companionParameters()[1].equals(2044));
        check("and adds exactly one more", update.companionParameters().length == 3);

        // THE REVIEW'S FINDING, PINNED. targetIdOf resolves `where id=$n` from the actual parameter
        // row, so a companion that changed the id would be judged on the poison: refused on the eight
        // enforced entities, and read as ALLOWED on the five whose policies quote the driver back.
        WriteProbe poisonedId = new WriteProbe("bad", "Event", Verb.UPDATE,
            "update Event set state=$1 where id=$2", new Object[]{"TESTING", 2044},
            "update Event set state=$1 where id=$2", new Object[]{"TESTING", WriteProbe.POISON});
        check("a companion that REPLACES the probe's id is refused", poisonedId.refusal() != null);
        check("and says the values are what the policies judge",
            poisonedId.refusal().contains("policies judge"));

        WriteProbe replaced = new WriteProbe("bad", "Event", Verb.UPDATE,
            "update Event set state=$1 where id=$2", new Object[]{"TESTING", 2044},
            "delete Event where id=$1 and organization=$2",
            new Object[]{"TESTING", 2044, WriteProbe.POISON});
        check("a companion that is a different statement is refused", replaced.refusal() != null);
        check("and shows both so the difference can be seen",
            replaced.refusal().contains("probe:") && replaced.refusal().contains("companion:"));

        WriteProbe poisonedProbe = new WriteProbe("bad", "Event", Verb.UPDATE,
            "update Event set state=$1 where id=$2", new Object[]{WriteProbe.POISON, 2044},
            "update Event set state=$1 where id=$2 and organization=$3",
            new Object[]{WriteProbe.POISON, 2044, WriteProbe.POISON});
        check("a probe poisoned in its OWN parameters is refused", poisonedProbe.refusal() != null);
        check("and says why that was the first design's mistake",
            poisonedProbe.refusal().contains("judged on real values"));

        section("A probe without a usable companion is not asked");
        check("no companion statement at all is refused",
            new WriteProbe("x", "Event", Verb.UPDATE, "update Event set a=$1 where id=$2",
                new Object[]{"v", 1}, null, null).refusal() != null);
        WriteProbe unpoisoned = new WriteProbe("x", "Event", Verb.UPDATE,
            "update Event set a=$1 where id=$2", new Object[]{"v", 1},
            "update Event set a=$1 where id=$2 and organization=$3", new Object[]{"v", 1, 7});
        // A companion with no poison would SUCCEED, the batch would commit, and the probe's write
        // would last -- the outcome WriteVerdict.COMMITTED exists to shout about.
        check("a companion carrying no poison is refused", unpoisoned.refusal() != null);
        check("and says it would commit", unpoisoned.refusal().contains("committed"));
        check("two poisoned parameters is refused too",
            new WriteProbe("x", "Event", Verb.UPDATE, "update Event set a=$1 where id=$2",
                new Object[]{"v", 1},
                "update Event set a=$1 where id=$2 and organization=$3 and type=$4",
                new Object[]{"v", 1, WriteProbe.POISON, WriteProbe.POISON}).refusal() != null);
        check("a blank statement is refused",
            new WriteProbe("blank", "Event", Verb.UPDATE, "  ", new Object[]{1}, "  x",
                new Object[]{1, WriteProbe.POISON}).refusal() != null);
        check("the probe's own parameters are copied, not shared",
            update.parameters() != update.parameters());

        section("Reading what came back");
        check("the poison in the message means the probe was ALLOWED",
            WriteVerdict.of("can not be coerced: \"" + WriteProbe.POISON + "\"").outcome()
                == Outcome.ALLOWED);
        // ORDER MATTERS: the companion's own failure may carry a SQLSTATE too, so if that arm were
        // tested first every allowed probe would read as ALLOWED_BUT_BROKEN and the sweep would report
        // that every statement it sent was malformed.
        check("the poison wins over a SQLSTATE in the same message",
            WriteVerdict.of("ERROR 22P02 invalid input: \"" + WriteProbe.POISON + "\"").outcome()
                == Outcome.ALLOWED);
        check("the read-only session marker is its own outcome",
            WriteVerdict.of(WriteVerdict.READ_ONLY_MARKER + " not allowed to modify data").outcome()
                == Outcome.REFUSED_READ_ONLY_SESSION);
        check("a policy refusal, which carries no SQLSTATE, is REFUSED",
            WriteVerdict.of("Not authorized to UPDATE Document").outcome() == Outcome.REFUSED);
        check("a foreign-key violation means it was authorized, then broke",
            WriteVerdict.of("ERROR: 23503 foreign key violation").outcome() == Outcome.ALLOWED_BUT_BROKEN);
        // The marker is 17 characters and plenty of columns here are shorter, so without 22001 an
        // authorized update would have come back REFUSED across the sweep.
        check("a truncated string likewise",
            WriteVerdict.of("ERROR: 22001 value too long for type character varying(10)").outcome()
                == Outcome.ALLOWED_BUT_BROKEN);
        check("and the marker really is longer than a short column",
            WriteProbeFactory.MARKER.length() > 10);
        check("a trigger speaking (P0001) likewise",
            WriteVerdict.of("P0001 money account is closed").outcome() == Outcome.ALLOWED_BUT_BROKEN);

        section("What is never guessed");
        check("a null message is INCONCLUSIVE, not REFUSED",
            WriteVerdict.of(null).outcome() == Outcome.INCONCLUSIVE);
        check("a blank one likewise", WriteVerdict.of("   ").outcome() == Outcome.INCONCLUSIVE);
        check("and INCONCLUSIVE does not read as allowed", !WriteVerdict.of(null).allowed());
        check("nor does REFUSED", !WriteVerdict.of("nope").allowed());
        check("both ALLOWED kinds do",
            WriteVerdict.of("x \"" + WriteProbe.POISON + "\"").allowed()
            && WriteVerdict.of("23505 unique violation").allowed());
        check("a tool failure never reads as a refusal",
            WriteVerdict.of("The transaction did not answer within 30000ms.").outcome()
                == Outcome.TOOL_FAILURE);

        section("A committed probe stops the sweep");
        WriteVerdict committed = WriteVerdict.committed(update);
        check("its outcome is COMMITTED", committed.outcome() == Outcome.COMMITTED);
        check("it says the sweep must stop", committed.mustStop());
        check("an ordinary refusal does not",
            !WriteVerdict.of("nope").mustStop() && !WriteVerdict.of(null).mustStop());
        check("it names the probe whose write is now permanent",
            committed.detail().contains("update an event") && committed.detail().contains("Event"));
        check("and says plainly that nothing undid it",
            committed.detail().contains("permanent") && committed.detail().contains("nothing here undid it"));
        check("a skipped probe carries its reason",
            WriteVerdict.skipped("no companion").outcome() == Outcome.SKIPPED
            && WriteVerdict.skipped("no companion").detail().equals("no companion"));

        System.out.println();
        System.out.println("WriteProbeCheck: " + pass + " passed, " + fail + " failed");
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
