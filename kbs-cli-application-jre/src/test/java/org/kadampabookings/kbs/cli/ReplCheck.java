package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.CliArgs;
import dev.webfx.stack.db.query.cli.DqlRunner;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import org.jline.reader.LineReader;
import org.jline.terminal.Terminal;
import org.jline.terminal.impl.DumbTerminal;
import org.kadampabookings.kbs.cli.readscope.Probes;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    public static void main(String[] args) throws Exception {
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
        // THE SERVER GOES TO ANONYMOUS LINES ONLY. A signed-in line connects with its own slot's server and
        // reads --server for nothing but the mismatch guard, so an injected one could only ever agree or
        // contradict -- and it contradicted: a repl started against the front-office host refused every
        // line of a slot signed in against the back-office one, naming a --server nobody had written.
        check("an anonymous probe gets the server, having no session to take one from",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", null, true))
                  .containsAll(Arrays.asList("--server", "wss://h")));
        check("an anonymous query gets it too",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"query", "-c", "x"}, "wss://h", null, true))
                  .contains("--server"));
        check("a SIGNED-IN probe does not: its slot carries the server",
              !Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", null, false))
                  .contains("--server"));
        check("nor a signed-in query",
              !Arrays.asList(KbsCli.withReplDefaults(new String[]{"query", "-c", "x"}, "wss://h", null, false))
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
        // And a signed-in line gets NEITHER, which is the same rule twice: the slot it will use records both
        // the arm and the host, so anything added here can only contradict the identity being asked as.
        check("a signed-in probe gets neither — its slot carries both",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", "back-office", false))
                  .stream().noneMatch(a -> a.equals("--server") || a.equals("--audience")));

        section("A statement that pages itself is run as written, not refused");
        // The default limit is a cap against printing 294,713 rows by accident. A statement ending in
        // 'limit 50' is already bounded, by a number the operator chose -- so appending a second clause
        // was rightly refused and the refusal then stood between somebody and a statement that was fine.
        // Its advice, "run it with -c as written", was impossible: the repl's shorthand IS -c.
        check("the tool can see a statement's own limit",
              "limit".equals(DqlRunner.existingPagingClause("select name from Organization limit 50")));
        check("and its own offset",
              DqlRunner.existingPagingClause("select id from Event limit 5 offset 5") != null);
        check("a statement with none is seen to have none",
              DqlRunner.existingPagingClause("select id from Event") == null);
        // The distinction the cap turns on: a subquery's limit is not the statement's own, so a statement
        // carrying only that one still gets the cap.
        check("a limit inside a subquery is not the statement's own",
              DqlRunner.existingPagingClause(
                  "select id from ChatMessage where conversation in"
                  + " (select id from Conversation order by id limit 5) and agent") == null);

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

        section("A sign-in line inherits the session's host and arm, because it cannot differ");
        // The opposite of the rule above, and for the opposite reason. A probe PRESENTS a session, whose
        // slot already records both, so anything added can only contradict it. A sign-in CREATES one:
        // there is nothing yet to contradict, and the server cannot be wrong either way, because a
        // sign-in inside a repl has to connect and ClientRuntime refuses a second endpoint. Retyping
        // --server on every signin was repeating the one answer never in doubt.
        check("signin gets the server",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"signin"}, "wss://h", null, false))
                  .containsAll(Arrays.asList("--server", "wss://h")));
        check("and the arm, when the repl named one",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"signin"}, "wss://h", "front-office", false))
                  .containsAll(Arrays.asList("--audience", "front-office")));
        check("device-login too",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"device-login"}, "wss://h", null, false))
                  .contains("--server"));
        check("and guest",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"guest"}, "wss://h", null, false))
                  .contains("--server"));
        check("what the line names is left alone",
              KbsCli.withReplDefaults(new String[]{"signin", "--server", "wss://mine"}, "wss://h", null, false)
                  .length == 3);
        check("and a repl with no server of its own adds nothing",
              KbsCli.withReplDefaults(new String[]{"signin"}, null, null, false).length == 1);

        section("The prompt says WHERE, not only who");
        // Everything else built here answered "who is asking?" and never "where?". The same cache holds a
        // staging session and a production one, and 'fo@kbs>' read identically for both -- which came to
        // light only because status prints the server per slot and somebody looked. The tool is pointed at
        // production deliberately and legitimately; what it must not do is look the same while doing it.
        check("a staging host is named staging",
              "staging".equals(KbsCli.hostLabel("wss://staging.kadampabookings.org")));
        check("so is a back-office staging host",
              "staging".equals(KbsCli.hostLabel("wss://backoffice.staging.kadampabookings.org")));
        check("a loopback is local", "local".equals(KbsCli.hostLabel("http://localhost:8080")));
        check("and so is 127.0.0.1", "local".equals(KbsCli.hostLabel("http://127.0.0.1:8080")));
        // NOT "production". This cannot know that a host is production, only that it is neither of the two
        // it recognises, and a label invented from that would be a guess printed as a fact. The host is
        // the honest version, and just as unmistakable beside 'staging'.
        check("anything else is named by its host, not guessed at",
              "kadampabookings.org".equals(KbsCli.hostLabel("wss://kadampabookings.org")));
        check("which is what makes it unmistakable",
              !KbsCli.hostLabel("wss://kadampabookings.org").equals(
                  KbsCli.hostLabel("wss://staging.kadampabookings.org")));
        check("nothing known is said to be nothing known", "?".equals(KbsCli.hostLabel(null)));
        check("staging and local are the recognised ones",
              KbsCli.isRecognisedEnvironment("wss://staging.kadampabookings.org")
              && KbsCli.isRecognisedEnvironment("http://localhost:8080"));
        check("and a bare domain is not, so a listing can mark it",
              !KbsCli.isRecognisedEnvironment("wss://kadampabookings.org"));

        section("The prompt says WHICH DRAWER and WHO is in it");
        // The slot alone was enough while every slot was called 'default'. Now that a slot claims an arm,
        // 'bo@staging>' reads as a fact about the session and says nothing about the person holding it --
        // and a 'bo' holding the wrong colleague is exactly the confusion this prompt exists to prevent.
        check("slot and caller, in that order", "bo:alice".equals(KbsCli.promptCaller("bo", "alice")));
        // Usernames here are email addresses. The whole one gives two '@' in a prompt whose format is
        // caller@where, and the one in the middle is the one that carries least.
        check("an email is cut to its local part",
              "bo:alice".equals(KbsCli.promptCaller("bo", "alice@kadampa.net")));
        check("so a prompt has exactly one '@' once the host is added",
              (KbsCli.promptCaller("bo", "alice@kadampa.net") + "@staging> ").indexOf('@')
              == (KbsCli.promptCaller("bo", "alice@kadampa.net") + "@staging> ").lastIndexOf('@'));
        check("a guest reads g:guest", "g:guest".equals(KbsCli.promptCaller("g", "guest")));
        // A device login's label is free text. The default one fits whole; something longer is clipped,
        // because a prompt is not where an operator should discover how long their label was.
        check("the default device-login label survives intact",
              "bo:(approved in a browser)".equals(KbsCli.promptCaller("bo", "(approved in a browser)")));
        check("a longer one is clipped",
              KbsCli.promptCaller("bo", "a label considerably longer than any prompt wants").endsWith("…"));
        check("and clipped SHORT, not merely marked",
              KbsCli.promptCaller("bo", "a label considerably longer than any prompt wants").length() < 30);
        check("nothing known is said to be nothing known, here too",
              "bo:?".equals(KbsCli.promptCaller("bo", null)));
        check("and a blank username is not printed as emptiness",
              "bo:?".equals(KbsCli.promptCaller("bo", "  ")));

        section("The session's table mode reaches the lines that take one");
        // The ONLY way a bare statement reaches it: the shorthand sends the whole line as the DQL, so
        // there is nowhere to put an option, and a trailing one is refused rather than swallowed. Which is
        // how the mode came to be unreachable for the line people type most, until somebody asked what the
        // command was and the answer turned out to be "there isn't one".
        check("a query line gets the mode",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"query", "-c", "x"}, null, null, false,
                                                    false, "entities"))
                  .containsAll(Arrays.asList("--table", "entities")));
        check("so does a probe line",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, null, null, false, false,
                                                    "entities")).contains("--table"));
        check("what the line names is left alone",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"query", "-c", "x", "--table", "raw"},
                                                    null, null, false, false, "entities"))
                  .stream().filter("--table"::equals).count() == 1);
        check("status takes none of it",
              KbsCli.withReplDefaults(new String[]{"status"}, null, null, false, false, "entities").length == 1);
        check("and no mode adds nothing",
              KbsCli.withReplDefaults(new String[]{"query", "-c", "x"}, null, null, false, false, null).length == 3);

        section("An option a bare statement would SWALLOW is refused, not sent");
        // The shorthand takes the whole line as the statement, so a trailing --count travels to the server
        // inside the DQL -- and the refusal that comes back advises using --count, which is what was just
        // typed. Seen while testing something else, which is how this kind of thing is always seen.
        check("a trailing --count is caught",
              KbsCli.optionSwallowedByStatement("select name from Organization --count") != null);
        check("and the message shows the long form",
              KbsCli.optionSwallowedByStatement("select 1 --count").contains("query -c"));
        check("an option with a value is caught, value and all",
              KbsCli.optionSwallowedByStatement("select 1 --limit 5").contains("--limit 5"));
        check("a plain statement is left alone", KbsCli.optionSwallowedByStatement("select 1") == null);
        // '--' with a space after it is a SQL comment, and a comment is part of the statement.
        check("a SQL comment is not an option",
              KbsCli.optionSwallowedByStatement("select 1 -- count the rows") == null);
        check("nor is an option-shaped word earlier in the line, which is the operator's business",
              KbsCli.optionSwallowedByStatement("select '--count' as literal from Event where id = 1") == null);

        section("A session-wide --anonymous reaches the lines that take it");
        check("probe gets it",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", null, true))
                  .contains("--anonymous"));
        check("and the audience is still withheld, as it is for an explicit one",
              !Arrays.asList(KbsCli.withReplDefaults(new String[]{"probe", "x"}, "wss://h", "back-office", true))
                  .contains("--audience"));
        // STATUS DOES get it, and alone among the commands that present nothing. It is the one that answers
        // "who is asking?", and answering from the cache alone contradicted the prompt in front of the
        // operator: '* bo' under an 'anonymous@kbs>' prompt, both true, about different things.
        check("status gets --anonymous, because it reports who is asking",
              Arrays.asList(KbsCli.withReplDefaults(new String[]{"status"}, "wss://h", null, true))
                  .contains("--anonymous"));
        check("and nothing else: it presents nothing, so it needs no server or arm",
              KbsCli.withReplDefaults(new String[]{"status"}, "wss://h", "back-office", true).length == 2);
        check("a signed-in repl leaves status alone",
              KbsCli.withReplDefaults(new String[]{"status"}, "wss://h", "back-office", false).length == 1);
        check("and it is not added twice",
              KbsCli.withReplDefaults(new String[]{"status", "--anonymous"}, "wss://h", null, true).length == 2);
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

        section("The promises made about slots are made IN THE HELP, where they can be checked");
        // Each of these is a decision somebody could reasonably have made the other way, so each has to be
        // findable by the person it will surprise.
        check("help describes 'as'", KbsCli.help().contains("as <slot>"));
        check("and --as", KbsCli.help().contains("--as <slot>"));
        // This used to read "'default' when not said". The default is derived now, which changes what an
        // operator has to be told: not which drawer, but that the tool picking one cannot cost them a
        // session. All three halves of that are pinned, because dropping any one of them would leave a
        // help text that describes a safer tool than the one shipped.
        check("it says the ARM names the slot when none is given", KbsCli.help().contains("the ARM names it"));
        check("and names the three it derives",
              KbsCli.help().contains("'fo', 'bo', or 'g' for a guest"));
        check("it still says never 'whichever is current'",
              KbsCli.help().contains("never 'whichever is current'"));
        check("it says an occupied slot REFUSES rather than being replaced",
              KbsCli.help().contains("REFUSES rather than replaces"));
        check("so the guarantee is still stated in the operator's words",
              KbsCli.help().contains("cannot overwrite an identity you did not name"));
        check("and that naming one is how you consent to replacing it",
              KbsCli.help().contains("Naming one is"));
        // 'super' is the only name in the convention the server does not derive, so the help has to say
        // both that the tool looks for it and that nothing is trusted because of it.
        check("it names the 'super' convention", KbsCli.help().contains("'super'"));
        check("and says the server never takes the name on trust",
              KbsCli.help().contains("never takes on trust"));
        check("it says signout ends EVERY session unless one is named",
              KbsCli.help().contains("ends EVERY cached session"));
        check("and that signing out leaves NOBODY current rather than promoting another slot",
              KbsCli.help().contains("leaves NOBODY current"));
        check("it says 'anonymous' is reserved", KbsCli.help().contains("'anonymous' is reserved"));
        // --as meant something else on device-login before slots existed: the free-text label for a login
        // with no username to record. One option carrying both meanings would have made `device-login --as
        // me` quietly do two things, and would have refused the free text the label exists for.
        check("device-login's label has an option of its own", KbsCli.help().contains("--label <text>"));
        check("and the rename is recorded where somebody looking for --as will find it",
              KbsCli.help().contains("--label was --as until slots took that word"));

        section("Tab offers the two closed sets, and nothing that could be a value");
        check("the first word offers the commands",
              KbsCli.replCompletions(List.of(), 0).contains("probe"));
        check("the second word of a probe line offers the probe names",
              KbsCli.replCompletions(List.of("probe"), 1).contains("my-conversations"));
        // Derived from the catalogue, so a probe added there is completed without a second edit here.
        check("and ALL of them, from the catalogue itself",
              KbsCli.replCompletions(List.of("probe"), 1).size() == Probes.all().size());
        check("the second word of anything else offers nothing",
              KbsCli.replCompletions(List.of("query"), 1).isEmpty());
        // The one that matters. --cartUuid takes the uuid that the `guest` command deliberately reads
        // through readPassword so it never reaches a command line; --param takes whatever somebody is
        // looking a person up by. A completion there would be a guess about what was meant, built from
        // somewhere, and the one place it could come from is data.
        check("a VALUE is never completed, whatever the flag before it",
              KbsCli.replCompletions(List.of("probe", "cart-lookup-without-session", "--cartUuid"), 3).isEmpty());
        check("nor the third word of anything", KbsCli.replCompletions(List.of("probe", "x"), 2).isEmpty());

        section("Tab offers the identities you can switch to, read when it is pressed");
        // The third set, and the only one that changes during a session: a slot signed into five minutes
        // ago has to complete, so the names are read at Tab rather than captured when the reader was built.
        check("the slots held are offered after 'as'",
              KbsCli.replCompletions(List.of("as"), 1, List.of("org-1", "booker")).containsAll(
                  List.of("org-1", "booker")));
        check("and 'anonymous' beside them, because it is a thing to become",
              KbsCli.replCompletions(List.of("as"), 1, List.of("org-1")).contains("anonymous"));
        check("with nothing held, only 'anonymous' is offered",
              KbsCli.replCompletions(List.of("as"), 1, List.of()).equals(List.of("anonymous")));
        check("the slot is not offered anywhere else",
              KbsCli.replCompletions(List.of("probe"), 1, List.of("org-1")).contains("org-1") == false);

        section("'anonymous' is a thing to BE and never a slot to name");
        // A cached session called 'anonymous' would be a session pretending to be the absence of one, and
        // 'as anonymous' would stop meaning "nobody" the moment somebody created it.
        check("--as anonymous is refused", refusesSlot("anonymous"));
        check("and so is a name the cache could not store unambiguously", refusesSlot("a.b"));
        check("while an ordinary slot name is taken", KbsCli.slotOf(asSlot("org-1")).equals("org-1"));
        check("and no --as means no slot named", KbsCli.slotOf(asSlot(null)) == null);

        section("What tab offers and what the dispatch takes are the SAME list");
        // Read out of the source rather than asserted against a copy, and in BOTH directions. A command
        // missing from the completion list is a small loss; a NAME IN IT THAT THE DISPATCH REFUSES is
        // worse, because tab then proposes something that cannot work and the refusal names the
        // operator's own typing. Nothing derives one list from the other -- the dispatch is a switch --
        // so this is the only thing standing between them.
        Path source = Path.of(args.length > 0 ? args[0] : ".").resolve(
            "kbs3/kbs-cli-application-jre/src/main/java/org/kadampabookings/kbs/cli/KbsCli.java");
        if (!Files.isReadable(source)) {
            check("SKIPPED: pass the repository root as the first argument to run this section", false);
        } else {
            Set<String> dispatched = new LinkedHashSet<>();
            Matcher matcher = Pattern.compile("case\\s+(\"[^\"]+\"(?:\\s*,\\s*\"[^\"]+\")*)\\s*->")
                                     .matcher(Files.readString(source));
            while (matcher.find())
                for (String label : matcher.group(1).split(","))
                    dispatched.add(label.trim().replace("\"", ""));
            check("the switch was found at all (" + dispatched.size() + " labels)", dispatched.size() > 5);
            // Not completed, and each for its own reason: the two alias spellings of help, and repl, which
            // refuses to open a second one. quit and exit go the other way -- they exist only at this
            // prompt, so the dispatch has never heard of them.
            Set<String> deliberatelyNotOffered = Set.of("--help", "-h", "repl");
            // 'table' joins quit and exit as prompt-only: it changes the loop's own reading of results, so
        // the dispatch has never heard of it either.
        Set<String> promptOnly = Set.of("quit", "exit", "table");
            for (String command : KbsCli.REPL_COMMANDS)
                if (!promptOnly.contains(command))
                    check("tab offers '" + command + "', and the dispatch takes it",
                          dispatched.contains(command));
            for (String command : dispatched)
                if (!deliberatelyNotOffered.contains(command))
                    check("the dispatch takes '" + command + "', and tab offers it",
                          KbsCli.REPL_COMMANDS.contains(command));
        }

        section("Every command that CACHES a session is known to be one");
        // A repl stops being anonymous when a sign-in succeeds, which means the loop needs a list of the
        // commands that end with a session current -- and a hand-written list of those is exactly the kind
        // that goes stale the day somebody adds a fourth way to sign in. So the list is counted against
        // the source: a command that caches a session calls slotToWrite(parsed, ...) to find out where,
        // and there must be one such call per name in the list. A new sign-in path fails this until it is
        // listed, which is the moment to remember that a repl in anonymous mode would otherwise stay
        // anonymous through it.
        //
        // IT USED TO COUNT store(slotFor(parsed), ...). slotToWrite is the better anchor: it is not merely
        // where the slot comes from but where the naming convention and its refusal live, so a sign-in path
        // that does not call it has skipped the guarantee as well as the list.
        if (Files.isReadable(source)) {
            long cachingCalls = Pattern.compile("slotToWrite\\(parsed")
                                       .matcher(Files.readString(source)).results().count();
            check("one sign-in command per command that caches a session (" + cachingCalls + ")",
                  cachingCalls == KbsCli.SIGN_IN_COMMANDS.size());
            for (String command : KbsCli.SIGN_IN_COMMANDS)
                check("'" + command + "' is a command the dispatch takes",
                      KbsCli.REPL_COMMANDS.contains(command));
        }

        section("The history is written down, and the lines that must not outlive the session are not");
        // This REVERSES a decision taken earlier the same day, at the owner's request. The reasoning for
        // keeping nothing was that a line can carry a cart uuid -- which mints a guest session, and which
        // the `guest` command deliberately reads through readPassword so it never reaches a command line
        // -- or a --param naming a person. That reasoning was not wrong; it was answered. The file is
        // treated as what it is (conf/, mode 600, named in the deny rules beside the session cache), the
        // two options whose VALUE is a secret or a person are withheld from it, and the cap bounds how
        // much of anything accumulates.
        //
        // Withheld from the FILE, not from the session: the up arrow still recalls those lines while the
        // repl is open. A line's usefulness is mostly within the session; its risk is mostly afterwards.
        try {
            Path directory = Files.createTempDirectory("kbs-history-check");
            directory.toFile().deleteOnExit();
            Path historyFile = directory.resolve(KbsCli.HISTORY_FILE_NAME);
            try (Terminal terminal = new DumbTerminal(new ByteArrayInputStream(new byte[0]),
                                                      new ByteArrayOutputStream())) {
                LineReader reader = KbsCli.buildReplReader(terminal, List::of, historyFile);
                check("the history file is the one named in the deny rules",
                      historyFile.equals(reader.getVariable(LineReader.HISTORY_FILE)));
                check("and it is capped", Integer.valueOf(KbsCli.HISTORY_LINES)
                          .equals(reader.getVariable(LineReader.HISTORY_FILE_SIZE)));
                check("at 100", KbsCli.HISTORY_LINES == 100);

                reader.getHistory().add("probe my-conversations");
                reader.getHistory().add("probe cart-lookup-without-session --cartUuid deadbeef");
                reader.getHistory().add("query -c \"select count(1) from Person\" --param somebody");
                check("every line is recallable in the session", reader.getHistory().size() == 3);
                reader.getHistory().write(historyFile, false);
                String written = Files.readString(historyFile);
                check("an ordinary line is written", written.contains("probe my-conversations"));
                check("a cart uuid is NOT \u2014 it mints a session", !written.contains("deadbeef"));
                check("nor the option that carried it", !written.contains("--cartUuid"));
                check("a --param is not either \u2014 it is usually a person",
                      !written.contains("--param") && !written.contains("somebody"));
            }
            check("the file is owner-only", "rw-------".equals(
                PosixFilePermissions.toString(Files.getPosixFilePermissions(historyFile))));
        } catch (IOException e) {
            check("a history could be written to check it: " + e, false);
        }

        section("One history file per host, so staging and production lines never mix");
        // The tool runs against both environments side by side. A statement typed against staging carries
        // anonymised values; the same statement against production carries somebody's actual address, and
        // a statement is written AS TYPED -- the withholding rule catches --cartUuid and --param, not a
        // literal in a WHERE clause. One file would mean clearing the production lines costs the staging
        // ones, and a reader could not tell which was which.
        Path conf = Path.of("conf");
        check("a staging host gets its own file",
              KbsCli.historyFileFor(conf, "wss://staging.kadampabookings.org").getFileName().toString()
                  .endsWith("-staging"));
        check("a production host gets a different one",
              !KbsCli.historyFileFor(conf, "wss://kadampabookings.org")
                  .equals(KbsCli.historyFileFor(conf, "wss://staging.kadampabookings.org")));
        check("and it is named for the host, since the label is",
              KbsCli.historyFileFor(conf, "wss://kadampabookings.org").getFileName().toString()
                  .endsWith("-kadampabookings.org"));
        check("local is its own too",
              KbsCli.historyFileFor(conf, "http://localhost:8080").getFileName().toString()
                  .endsWith("-local"));
        // Only in a repl with no --server and no current session: those lines predate the host.
        check("no host known falls back to the bare stem",
              KbsCli.HISTORY_FILE_NAME.equals(
                  KbsCli.historyFileFor(conf, null).getFileName().toString()));
        // Every one of them begins with the stem, which is what keeps ONE deny rule and ONE guard pattern
        // covering all of them however many hosts somebody uses.
        for (String server : new String[]{"wss://staging.kadampabookings.org", "wss://kadampabookings.org",
                                          "http://localhost:8080", null})
            check("the file for " + server + " is covered by the deny pattern",
                  KbsCli.historyFileFor(conf, server).getFileName().toString()
                      .startsWith(KbsCli.HISTORY_FILE_NAME));

        section("Which lines are withheld is a rule, not a list of accidents");
        check("a cart uuid line is withheld",
              KbsCli.carriesSomethingPrivate("probe cart-lookup-without-session --cartUuid abc"));
        check("a --param line is withheld", KbsCli.carriesSomethingPrivate("query -c \"select 1\" --param x"));
        check("an ordinary probe is not", !KbsCli.carriesSomethingPrivate("probe my-conversations"));
        check("nor a bare statement", !KbsCli.carriesSomethingPrivate("select count(1) from Event"));
        // Said plainly because it bounds what the rule claims: a statement typed in full can hold an
        // address in a WHERE clause, and no list of option names catches that. The mode and the deny
        // rules are what bound the file; this only narrows what reaches it.
        check("and a statement with a person in it IS written, which the mode is what bounds",
              !KbsCli.carriesSomethingPrivate("select id from Person where email = 'a@b.c'"));

        // A fixed parameter exists because a real value must not travel on a command line. The run is
        // refused -- but at dispatch, after JLine has recorded the line, so the refusal alone would have
        // left the mistake it stops sitting in the file. Asserted off the catalogue rather than against
        // the literal, so a second fixed parameter is covered by this check the day it is added.
        check("every FIXED probe parameter is withheld too",
              Probes.all().stream()
                    .flatMap(probe -> probe.parameters().stream().filter(probe::isFixed))
                    .allMatch(parameter ->
                        KbsCli.carriesSomethingPrivate("probe whatever --" + parameter + " abc")));
        check("and there is at least one, so that is not vacuously true",
              Probes.all().stream().anyMatch(probe ->
                  probe.parameters().stream().anyMatch(probe::isFixed)));
        check("a parameter the RUN supplies is not withheld — only the fixed ones are",
              !KbsCli.carriesSomethingPrivate("probe messages-for-event --eventId 1857"));

        section("Ending the session is safe even if nothing was ever connected");
        // The REPL closes in a finally, which runs after a line that failed before connecting anything.
        ClientRuntime.stopReusingConnections();
        check("stopping with nothing held does not throw", true);

        System.out.println();
        System.out.println("ReplCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
    private static CliArgs asSlot(String slot) {
        CliArgs.Spec spec = new CliArgs.Spec().option("as");
        return slot == null ? spec.parse(new String[0]) : spec.parse(new String[]{"--as", slot});
    }

    private static boolean refusesSlot(String slot) {
        try {
            KbsCli.slotOf(asSlot(slot));
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

}
