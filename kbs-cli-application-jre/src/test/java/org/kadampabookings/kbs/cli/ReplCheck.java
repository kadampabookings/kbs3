package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.ClientRuntime;

import java.util.Arrays;

/**
 * The two pure decisions the REPL makes before anything runs: how a typed line becomes arguments, and
 * which of them the session-wide defaults may be added to.
 *
 * <p>Both are places where being helpful quietly produces a different command from the one typed. A line
 * split on whitespace alone turns {@code -c "select count(1) from Person"} into six arguments and a
 * refusal about an unknown option. And an audience added to an {@code --anonymous} line produces a
 * refusal the operator did not write and cannot see in what they typed, because {@code --anonymous} takes
 * no audience by design — a signed-out caller has no token to carry an arm.
 *
 * @author Claude Code
 */
public final class ReplCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static boolean splitsTo(String line, String... expected) {
        return Arrays.equals(KbsCli.splitCommandLine(line), expected);
    }

    public static void main(String[] args) {
        section("A line becomes arguments the way a shell would, for the quoting that matters");
        check("plain words", splitsTo("probe my-conversations", "probe", "my-conversations"));
        check("runs of whitespace collapse", splitsTo("  probe   my-conversations  ",
                                                      "probe", "my-conversations"));
        // The case the whole splitter exists for: DQL is one argument and it has spaces in it.
        check("a double-quoted statement stays ONE argument",
              splitsTo("query -c \"select count(1) as n from Person\" --count",
                       "query", "-c", "select count(1) as n from Person", "--count"));
        check("single quotes do the same", splitsTo("query -c 'select 1' --count",
                                                    "query", "-c", "select 1", "--count"));
        check("a quote inside a word closes that word's quoting, not the word",
              splitsTo("a\"b c\"d", "ab cd"));
        check("an empty line yields nothing", splitsTo(""));
        check("whitespace only yields nothing", splitsTo("   "));

        section("An unclosed quote runs NOTHING, rather than guessing where it ended");
        try {
            KbsCli.splitCommandLine("query -c \"select count(1) from Person");
            check("an unclosed quote is refused", false);
        } catch (IllegalArgumentException e) {
            check("an unclosed quote is refused", true);
            check("and says nothing was run", e.getMessage().contains("Nothing was run"));
        }

        section("The session-wide defaults reach the commands typed often, and no others");
        check("probe gets the server",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", null, false))
                  .containsAll(Arrays.asList("--server", "wss://h")));
        check("query gets it too",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"query", "-c", "x"}, "wss://h", null, false))
                  .contains("--server"));
        check("status does not — it takes neither and is typed rarely",
              KbsCli.withReplDefaults(new String[]{"status"}, "wss://h", "back-office", false).length == 1);
        check("help does not", KbsCli.withReplDefaults(new String[]{"help"}, "wss://h", "x", false).length == 1);
        check("an explicit --server is left alone",
              Arrays.asList(KbsCli.withReplDefaults(
                  new String[]{"probe", "x", "--server", "wss://mine"}, "wss://default", null, false))
                  .indexOf("--server") == 2);

        section("--audience is WITHHELD from an anonymous line, which refuses one");
        // Adding it would manufacture a refusal the operator did not write and cannot see in their line.
        check("an anonymous probe gets the server but no audience",
              !Arrays.asList(KbsCli.withReplDefaults(
                  new String[]{"probe", "x", "--anonymous"}, "wss://h", "back-office", false)).contains("--audience"));
        check("and it does still get the server, which --anonymous requires",
              Arrays.asList(KbsCli.withReplDefaults(
                  new String[]{"probe", "x", "--anonymous"}, "wss://h", "back-office", false)).contains("--server"));
        check("a signed-in probe gets both",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", "back-office", false))
                  .containsAll(Arrays.asList("--server", "--audience")));

        section("A line that IS a statement goes to the server; a mistyped command does not");
        // Matched on the verb, not on "not a command I know" — that reading turns every typo into a
        // statement and answers it with a parse error about something nobody wrote.
        check("select is a statement", KbsCli.looksLikeDql("select count(1) as n from Event"));
        check("case does not matter", KbsCli.looksLikeDql("SELECT 1"));
        check("leading space does not matter", KbsCli.looksLikeDql("   select 1"));
        check("with is one too, because DQL has CTEs", KbsCli.looksLikeDql("with x as (select 1) select 1"));
        check("a mistyped command is NOT a statement", !KbsCli.looksLikeDql("prob my-conversations"));
        check("nor is a real one", !KbsCli.looksLikeDql("status"));
        check("nor a word merely starting with select", !KbsCli.looksLikeDql("selected"));
        check("nor an empty line", !KbsCli.looksLikeDql(""));

        section("A session-wide --anonymous reaches the lines that take it");
        check("probe gets it",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", null, true))
                  .contains("--anonymous"));
        check("and the audience is still withheld, as it is for an explicit one",
              !Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", "back-office", true))
                  .contains("--audience"));
        check("status does not get it", KbsCli.withReplDefaults(new String[]{"status"}, "wss://h", null, true).length == 1);
        check("and it is not added twice when the line already says it",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x", "--anonymous"}, "wss://h", null, true))
                  .stream().filter("--anonymous"::equals).count() == 1);

        section("The command is listed where a reader looks for it");
        check("help describes the repl", KbsCli.help().contains("repl"));
        check("and says the connection is held for the session",
              KbsCli.help().contains("ONE CONNECTION"));
        // The claim this replaces said each command opened its own connection, which was true of v1 and
        // false an hour later. A number in the help is a promise; this one is measured and reproducible.
        check("and carries the measurement rather than an adjective", KbsCli.help().contains("0.15s"));
        check("and warns that a different --server is refused", KbsCli.help().contains("refused"));

        section("Ending the session is safe even if nothing was ever connected");
        // The REPL closes in a finally, which runs after a line that failed before connecting anything.
        ClientRuntime.stopReusingConnections();
        check("stopping with nothing held does not throw", true);

        System.out.println();
        System.out.println("ReplCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
