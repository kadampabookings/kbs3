package org.kadampabookings.kbs.cli.writescope;

import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;
import org.kadampabookings.kbs.cli.writescope.WriteVerdict.Outcome;

/**
 * The two halves of a write probe: the companion that stops it lasting, and reading what came back.
 *
 * <h3>What is worth asserting here, and what is not</h3>
 *
 * <p>Nothing in this file talks to a server, so none of it proves the sweep is SAFE — that rests on two
 * properties of the submit path which only a real run can demonstrate, and which the sweep re-checks on
 * every run through its own self-test. What is provable offline is the part that would silently break
 * the design: a probe built with no companion, and a message read as the wrong answer.
 *
 * <p>Both are failures that LOOK like success. A probe sent without a companion is an ordinary write
 * with nothing to undo it, and it reports whatever the server says just as a safe probe would. A
 * refusal misread as ALLOWED produces a confident sweep report that is wrong in the one direction that
 * matters — it says a caller may do something it may not.
 *
 * @author Claude Code
 */
public class WriteProbeCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        section("A probe is poisonable, or it is not asked");
        WriteProbe update = new WriteProbe("update an event", "Event", Verb.UPDATE,
            "update Event set state=$1 where id=$2", new Object[]{"TESTING", 2044});
        check("a probe with an id parameter can be asked", update.refusal() == null);
        check("the poisoned copy differs only at the id",
            update.poisoned()[0].equals("TESTING") && WriteProbe.POISON.equals(update.poisoned()[1]));
        check("and the probe itself is untouched by building the copy",
            update.parameters()[1].equals(2044));

        // THE SET CLAUSE MUST NOT BE THE ONE POISONED. Its value can be a text column that accepts any
        // string, so the companion would succeed, the batch would commit, and the probe's write would
        // last -- the exact outcome WriteVerdict.COMMITTED exists to shout about.
        WriteProbe twoNumbers = new WriteProbe("set a number", "Rate", Verb.UPDATE,
            "update Rate set price=$1 where id=$2", new Object[]{500, 77});
        check("with two whole numbers, the LAST is poisoned, not the first",
            twoNumbers.poisoned()[0].equals(500) && WriteProbe.POISON.equals(twoNumbers.poisoned()[1]));

        WriteProbe noNumber = new WriteProbe("no id", "Person", Verb.UPDATE,
            "update Person set firstName=$1 where email=$2", new Object[]{"x", "a@b.c"});
        check("a probe with no whole-number parameter is refused", noNumber.refusal() != null);
        check("and the refusal says what the danger is, not just that it declined",
            noNumber.refusal().contains("nothing to undo it"));
        check("a probe that cannot be poisoned yields NO batch, so it cannot be sent anyway",
            noNumber.batchParameters().isEmpty());
        check("a blank statement is refused too",
            new WriteProbe("blank", "Event", Verb.UPDATE, "  ", new Object[]{1}).refusal() != null);

        section("What counts as a whole number");
        check("a negative id is one",
            new WriteProbe("neg", "E", Verb.DELETE, "delete E where id=$1", new Object[]{"-5"})
                .refusal() == null);
        // Character.isDigit accepts Devanagari and Arabic-Indic digits, which Postgres will not read as
        // an integer -- so treating them as poisonable would build a companion that fails for a reason
        // this sweep did not choose, or does not fail at all.
        check("a Devanagari digit string is NOT",
            new WriteProbe("deva", "E", Verb.DELETE, "delete E where id=$1", new Object[]{"१२"})
                .refusal() != null);
        check("an empty string is NOT",
            new WriteProbe("empty", "E", Verb.DELETE, "delete E where id=$1", new Object[]{""})
                .refusal() != null);
        check("a bare minus is NOT",
            new WriteProbe("minus", "E", Verb.DELETE, "delete E where id=$1", new Object[]{"-"})
                .refusal() != null);
        check("a long is",
            new WriteProbe("long", "E", Verb.DELETE, "delete E where id=$1", new Object[]{9_000_000_000L})
                .refusal() == null);

        section("Reading what came back");
        check("the poison in the message means the probe was ALLOWED",
            WriteVerdict.of("invalid input syntax for type integer: \"" + WriteProbe.POISON + "\"")
                .outcome() == Outcome.ALLOWED);
        // ORDER MATTERS: the companion's own error IS a 22P02, so if the SQLSTATE arm were tested first
        // every allowed probe would read as ALLOWED_BUT_BROKEN and the sweep would report that every
        // statement it sent was malformed.
        check("the poison wins over the SQLSTATE in the same message",
            WriteVerdict.of("ERROR 22P02 invalid input syntax: \"" + WriteProbe.POISON + "\"")
                .outcome() == Outcome.ALLOWED);
        check("the read-only session marker is its own outcome",
            WriteVerdict.of(WriteVerdict.READ_ONLY_MARKER + " This session is not allowed to modify data")
                .outcome() == Outcome.REFUSED_READ_ONLY_SESSION);
        check("a policy refusal, which carries no SQLSTATE, is REFUSED",
            WriteVerdict.of("Document names no row it can be judged on").outcome() == Outcome.REFUSED);
        check("a foreign-key violation means it was authorized, then broke",
            WriteVerdict.of("ERROR: 23503 foreign key violation").outcome() == Outcome.ALLOWED_BUT_BROKEN);
        // The marker is 17 characters and plenty of columns here are shorter, so without 22001 an
        // authorized update would have come back REFUSED across the sweep.
        check("a truncated string means it was authorized, then broke",
            WriteVerdict.of("ERROR: 22001 value too long for type character varying(10)").outcome()
                == Outcome.ALLOWED_BUT_BROKEN);
        check("and the marker really is longer than a short column",
            WriteProbeFactory.MARKER.length() > 10);
        check("a trigger speaking (P0001) likewise",
            WriteVerdict.of("P0001 'x' money account is closed").outcome() == Outcome.ALLOWED_BUT_BROKEN);

        section("What is never guessed");
        check("a null message is INCONCLUSIVE, not REFUSED",
            WriteVerdict.of(null).outcome() == Outcome.INCONCLUSIVE);
        check("a blank one likewise", WriteVerdict.of("   ").outcome() == Outcome.INCONCLUSIVE);
        check("and INCONCLUSIVE does not read as allowed",
            !WriteVerdict.of(null).allowed());
        check("nor does REFUSED", !WriteVerdict.of("nope").allowed());
        check("both ALLOWED kinds do read as allowed",
            WriteVerdict.of("x \"" + WriteProbe.POISON + "\"").allowed()
            && WriteVerdict.of("23505 unique violation").allowed());

        section("A committed probe stops the sweep");
        WriteVerdict committed = WriteVerdict.committed(update);
        check("its outcome is COMMITTED", committed.outcome() == Outcome.COMMITTED);
        check("it says the sweep must stop", committed.mustStop());
        check("no other outcome does",
            !WriteVerdict.of("nope").mustStop() && !WriteVerdict.of(null).mustStop()
            && !WriteVerdict.of("x \"" + WriteProbe.POISON + "\"").mustStop());
        check("it names the probe whose write is now permanent",
            committed.detail().contains("update an event") && committed.detail().contains("Event"));
        check("and says plainly that nothing undid it",
            committed.detail().contains("permanent") && committed.detail().contains("nothing here undid it"));
        check("a skipped probe carries its reason",
            WriteVerdict.skipped("no id").outcome() == Outcome.SKIPPED
            && WriteVerdict.skipped("no id").detail().equals("no id"));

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
