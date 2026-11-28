package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.CliArgs;

/**
 * That a word this tool has no use for stops the command, rather than being dropped on the floor.
 *
 * <h3>Why this is a check and not a convention</h3>
 *
 * <p>It is the fourth appearance in one day of a single fault: an argument accepted and then quietly
 * ignored. The repl injected a {@code --server} that could only contradict the slot being asked as; a
 * refused switch left {@code --anonymous} describing a state the session was no longer in; a sign-in left
 * it describing a state it had just stopped being in; and then
 *
 * <pre>signin as fo --audience front-office</pre>
 *
 * signed in and cached the session as {@code default}, because {@code signin} reads no positional words and
 * nothing said so. Each time the tool did something defensible and said something true, and each time the
 * operator had asked for one thing and got another with no sign of it.
 *
 * <p>What makes this the last of them is that it is the general case: every command now states how many
 * words it takes, and anything past that count stops the run before it starts. The {@code --as} hint is
 * here because {@code as <slot>} is a command and {@code --as <slot>} is an option, so writing one for the
 * other is the mistake a person makes on purpose, having learnt both.
 *
 * @author Claude Code
 */
public final class StrayWordsCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static CliArgs parsed(String... args) {
        return new CliArgs.Spec().option("as").option("audience").option("server").parse(args);
    }

    /** The refusal's message, or null when the words were accepted. */
    private static String refusal(int allowed, String... args) {
        try {
            KbsCli.refuseStrayWords(parsed(args), "signin", allowed);
            return null;
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    public static void main(String[] args) {
        section("A command that takes no words refuses any");
        check("the exact line that caused this", refusal(0, "as", "fo", "--audience", "front-office") != null);
        check("and it names them", refusal(0, "as", "fo").contains("'as fo'"));
        check("and says nothing was run, because a half-done sign-in is the worst outcome",
              refusal(0, "as", "fo").contains("nothing was run"));
        check("one stray word reads as one", refusal(0, "fo").contains("the word 'fo'"));
        check("two read as two", refusal(0, "as", "fo").contains("the words 'as fo'"));
        check("no words at all is fine", refusal(0) == null);
        check("options alone are fine", refusal(0, "--as", "fo", "--audience", "front-office") == null);

        section("The hint points at the option, since the command and the option share a name");
        check("'as fo' suggests --as fo", refusal(0, "as", "fo").contains("Did you mean --as fo?"));
        check("a lone 'as' suggests the shape", refusal(0, "as").contains("Did you mean --as <slot>?"));
        check("an unrelated stray word gets no guess",
              !refusal(0, "wobble").contains("Did you mean"));

        section("A command that takes one word takes exactly one");
        check("one is accepted", refusal(1, "my-bookings") == null);
        check("one plus options is accepted", refusal(1, "my-bookings", "--as", "fo") == null);
        check("two are refused", refusal(1, "my-bookings", "extra") != null);
        check("and only the surplus is named",
              refusal(1, "my-bookings", "extra").contains("'extra'")
              && !refusal(1, "my-bookings", "extra").contains("my-bookings"));

        System.out.println();
        System.out.println("StrayWordsCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
