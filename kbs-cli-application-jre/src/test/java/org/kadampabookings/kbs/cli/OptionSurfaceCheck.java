package org.kadampabookings.kbs.cli;

import org.kadampabookings.kbs.cli.readscope.Endpoints;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * That a command's arguments are declared once, and that the help and the code agree with the declaration.
 *
 * <h3>The fault this exists for</h3>
 *
 * <p>Three things had to agree about an option and nothing made them: the spec a command parsed with, the
 * help text, and the code reading the value. In a single day they disagreed seven times, in all three
 * directions:
 *
 * <ul>
 *   <li><b>Accepted and ignored.</b> {@code --as} on a sign-in line was parsed and dropped, so a session
 *       the operator had named was cached as {@code default}. {@code --table} with {@code --count} was
 *       accepted and never read, because the mode was read inside the rows branch.</li>
 *   <li><b>Documented and not accepted.</b> The help said {@code repl --table entities}; the parser
 *       refused it as an unknown option. Written and committed within minutes of each other.</li>
 *   <li><b>Accepted and not documented.</b> {@code --table} and {@code --no-ids} shipped in no help text
 *       at all, which is how somebody came to ask what the command was.</li>
 * </ul>
 *
 * <p>Every one was fixed where it surfaced, which is why there were seven of them. The fault was never any
 * single option: it was that a command's arguments were declared in three places.
 *
 * <h3>What is enforced, and what cannot be</h3>
 *
 * <p>{@code ACCEPTED_ARGUMENTS} is now the one declaration and the parser is built from it, so
 * "accepted but undeclared" cannot happen. This check holds the other two ends to it. What it cannot see
 * is whether a value, once read, is USED — {@code --table} was read into a local and then consulted in
 * one branch only, and no static reading of this file would have caught that. That one is still on the
 * person writing the command, and saying so here is better than implying cover that is not there.
 *
 * @author Claude Code
 */
public final class OptionSurfaceCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    /**
     * Spellings that appear in the help as prose or as a short form, and are not catalogue entries.
     *
     * <p>Kept deliberately tiny. Every name waived here is a name this check stops guarding, so the list
     * is the measure of how much of the help is unchecked.
     */
    private static final Set<String> NOT_CATALOGUE_ENTRIES = Set.of(
        "help",     // --help, the alias of the command
        "c", "f");  // -c and -f are written with one dash; the catalogue holds them under those names

    public static void main(String[] args) throws Exception {
        Path source = Path.of(args.length > 0 ? args[0] : ".").resolve(
            "kbs3/kbs-cli-application-jre/src/main/java/org/kadampabookings/kbs/cli/KbsCli.java");
        String help = KbsCli.help();

        section("Every command the dispatch takes has its arguments declared");
        for (String command : KbsCli.REPL_COMMANDS)
            if (!Set.of("quit", "exit", "table").contains(command))   // prompt-only; see ReplCheck
                check("'" + command + "' is declared",
                      KbsCli.ACCEPTED_ARGUMENTS.containsKey(command));
        check("and so is repl, which the prompt refuses but a shell takes",
              KbsCli.ACCEPTED_ARGUMENTS.containsKey("repl"));

        section("The parser accepts exactly what is declared, and nothing is declared twice");
        for (Map.Entry<String, Map<String, KbsCli.Arity>> entry : KbsCli.ACCEPTED_ARGUMENTS.entrySet()) {
            String command = entry.getKey();
            // Built from the same map, so this is a statement about specFor rather than about the data:
            // a command that declares nothing must still parse, and one that declares names must take them.
            boolean builds = true;
            try {
                KbsCli.specFor(command).parse(new String[0]);
            } catch (RuntimeException e) {
                builds = false;
            }
            check("'" + command + "' parses an empty command line", builds);
        }
        check("a command nobody declared cannot be parsed for", refusesUndeclared());

        section("Every declared argument appears in the help");
        // The direction that was missed: --table and --no-ids were accepted by two commands and mentioned
        // nowhere, so the only way to learn them was to read the source or be told.
        Set<String> declared = new TreeSet<>();
        KbsCli.ACCEPTED_ARGUMENTS.values().forEach(m -> declared.addAll(m.keySet()));
        for (String name : declared)
            check("--" + name + " is documented",
                  help.contains("--" + name) || help.contains("-" + name + " "));

        section("The one pairing worth naming, because the help cannot be read per command");
        // THE LIMIT OF THE TWO SWEEPS ABOVE: they ask whether an option is documented and declared
        // SOMEWHERE, not whether the command that documents it is the command that takes it. Reading the
        // help per command would mean parsing prose, which is worse than the fault. So the one pairing
        // that actually broke gets pinned by name -- and a second one like it should be pinned here too
        // rather than trusted to the sweeps.
        check("repl accepts --table: the session mode is the only way a BARE STATEMENT reaches it,"
              + " the shorthand having nowhere to put an option",
              KbsCli.ACCEPTED_ARGUMENTS.get("repl").containsKey("table"));
        check("probe and query accept it too, for a single command",
              KbsCli.ACCEPTED_ARGUMENTS.get("probe").containsKey("table")
              && KbsCli.ACCEPTED_ARGUMENTS.get("query").containsKey("table"));
        check("and --no-ids is on the two that print rows",
              KbsCli.ACCEPTED_ARGUMENTS.get("probe").containsKey("no-ids")
              && KbsCli.ACCEPTED_ARGUMENTS.get("query").containsKey("no-ids"));

        section("Every option the help mentions is one a command accepts");
        // The opposite direction, and the one that let the help promise `repl --table entities` while the
        // parser refused it. An option named in the help and declared by nobody is a promise to nobody.
        Matcher mentioned = Pattern.compile("--([a-z][a-z-]*)").matcher(help);
        while (mentioned.find()) {
            String name = mentioned.group(1);
            if (NOT_CATALOGUE_ENTRIES.contains(name))
                continue;
            check("--" + name + " in the help is accepted by some command", declared.contains(name));
        }

        section("Every option name read in the code is declared by somebody");
        // Catches a name invented at the point of use -- parsed.value("colour", ...) against a catalogue
        // that never heard of it, which parses to the default for ever and looks like a setting that does
        // nothing.
        if (!Files.isReadable(source)) {
            check("SKIPPED: pass the repository root as the first argument", false);
        } else {
            String code = Files.readString(source);
            Matcher read = Pattern.compile("parsed\\.(?:value|flag|values|intValue|required)\\(\"([a-z][a-z-]*)\"")
                                  .matcher(code);
            Set<String> namesRead = new TreeSet<>();
            while (read.find())
                namesRead.add(read.group(1));
            check("the scan found names at all (" + namesRead.size() + ")", namesRead.size() > 5);
            for (String name : namesRead)
                check("'" + name + "' is read and declared", declared.contains(name));
        }

        System.out.println();
        System.out.println();
        System.out.println("A scenario names its own callers, so it must REFUSE the options that choose one");
        // The declaration's comment said this while common() injected --as anyway, so
        // `scenario enforced --as fo` parsed, was discarded, and ran as bo, fo AND a platform super
        // administrator -- and the "Accepted here:" error message advertised the option. Pinned here so
        // the comment and the map cannot drift apart a second time.
        Map<String, KbsCli.Arity> scenario = KbsCli.ACCEPTED_ARGUMENTS.get("scenario");
        check("scenario is declared at all", scenario != null);
        check("it refuses --as — the callers come from the catalogue, not the command line",
              !scenario.containsKey("as"));
        check("and --audience, for the same reason", !scenario.containsKey("audience"));
        check("and --anonymous, which it never declared", !scenario.containsKey("anonymous"));
        check("while the options it genuinely needs are still there",
              scenario.containsKey("server") && scenario.containsKey("conf-dir")
              && scenario.containsKey("timeout") && scenario.containsKey("dry-run")
              && scenario.containsKey("confirm-personal-data"));
        check("--as is still offered where a caller IS chosen on the command line",
              KbsCli.ACCEPTED_ARGUMENTS.get("probe").containsKey("as")
              && KbsCli.ACCEPTED_ARGUMENTS.get("query").containsKey("as"));

        System.out.println();
        System.out.println();
        System.out.println("A sweep names its callers on the command line, so it must ACCEPT --as");
        // The same fault as the scenario one above, from the opposite direction and from the helper
        // written to prevent it: withoutCaller built common(particular) -- where particular's own
        // as -> REPEATABLE had already won -- and then removed "as" unconditionally, deleting the
        // option the command re-declared. The help advertised [--as <slot>]..., sweep read
        // values("as"), and the parser answered Unknown option '--as'.
        //
        // The two sweeps above cannot see this: `declared` is the union over ALL commands and probe
        // declares --as, so the "every documented option is declared somewhere" check passes while the
        // one command that needs it has none. Only a per-command pin catches it, which is why the
        // scenario case was pinned by name and why this one is now too.
        Map<String, KbsCli.Arity> sweep = KbsCli.ACCEPTED_ARGUMENTS.get("sweep");
        check("sweep is declared at all", sweep != null);
        check("it accepts --as, which its help advertises and its code reads",
              sweep.containsKey("as"));
        check("and repeatably, because a sweep asks as EVERY caller named",
              sweep.get("as") == KbsCli.Arity.REPEATABLE);
        check("it still refuses --audience, which it has no use for",
              !sweep.containsKey("audience"));
        check("and keeps its own flags",
              sweep.containsKey("record") && sweep.containsKey("all")
              && sweep.containsKey("dry-run") && sweep.containsKey("anonymous-only")
              && sweep.containsKey("signed-in-only"));
        check("while scenario, which re-declares neither, still has neither",
              !scenario.containsKey("as") && !scenario.containsKey("audience"));

        System.out.println();
        System.out.println();
        System.out.println("And a combination that cannot be meant is REFUSED, not silently resolved");
        // Declaring an option is half of it. sweep took --as together with --anonymous-only and then
        // threw the slots away: the run asked as nobody, said nothing about it, and recorded a census
        // under a question the operator had not asked. --signed-in-only with no live session was the
        // same shape from the other side -- it reached EntitySweep and came back as "a sweep with
        // neither ... would ask nothing at all", which is true and useless. Both are pinned by RUNNING
        // the command, because a refusal nobody triggers is a sentence, not a guard.
        check("--as together with --anonymous-only is refused",
              sweepRefuses("--anonymous-only", "--as", "bo").contains("Drop one"));
        check("and the message names both options",
              sweepRefuses("--anonymous-only", "--as", "bo").contains("--anonymous-only")
              && sweepRefuses("--anonymous-only", "--as", "bo").contains("--as"));
        check("--signed-in-only with no live session is refused where the reason is known",
              sweepRefuses("--signed-in-only").contains("none does"));
        check("and it says what to do about it",
              sweepRefuses("--signed-in-only").contains("signin"));
        // NOT pinned here: that the refusal arrives before EntitySweep's own "would ask nothing at
        // all". This process has no domain model -- codecs register at boot level 2 -- so removing the
        // guard above gets the empty-model refusal instead, and the check would pass either way. It
        // would read like a guard and catch nothing.
        check("the two caller flags still contradict each other",
              sweepRefuses("--anonymous-only", "--signed-in-only").contains("contradict"));

        section("The words 'call' needs come from the endpoint, not a number written beside it");
        // THE FAULT THIS CLASS EXISTS FOR, in the positional words rather than the options: the usage
        // message, the arity and Endpoints' argument list all had to agree and nothing made them. The
        // arity read `cart ? 3 : 2`, right only while every endpoint but one took exactly one value.
        check("an endpoint that takes nothing needs its name and nothing else",
              KbsCli.wordsExpectedFor(Endpoints.ENTRY_GUARD_PROBE) == 1);
        check("one that takes a value needs the value too",
              KbsCli.wordsExpectedFor(Endpoints.CLAIMABLE_BOOKINGS) == 2
              && KbsCli.wordsExpectedFor(Endpoints.PUSH_SUBSCRIPTION_ID) == 2
              && KbsCli.wordsExpectedFor(Endpoints.LIVESTREAM_COUNTS) == 2);
        check("the cart asks for three, because its uuid is prompted and its flag is not offered",
              KbsCli.wordsExpectedFor(Endpoints.CART_PENDING_BOOKINGS) == 3);
        // Being DERIVED is the property, not the three numbers above: this fails if anyone writes the
        // count beside the endpoint again, whatever number they choose.
        boolean derived = true;
        for (Endpoints.Endpoint endpoint : Endpoints.ENDPOINTS)
            if (endpoint != Endpoints.CART_PENDING_BOOKINGS
                && KbsCli.wordsExpectedFor(endpoint) != 1 + Endpoints.argumentsOf(endpoint).size())
                derived = false;
        check("and every other endpoint's count is its argument list's, plus the name", derived);

        System.out.println("OptionSurfaceCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    /**
     * What `sweep` says when it refuses these arguments, or "" when it did not refuse them.
     *
     * <p>Reflection rather than a visibility change: the command methods are private and stay private,
     * and a check that needed production code opened up to be checkable would be buying the pin with
     * the thing it is pinning. The conf directory is a throwaway, so no slot holds a session in it --
     * which is the state the --signed-in-only case is about.
     */
    private static String sweepRefuses(String... args) {
        try {
            Path throwaway = Files.createTempDirectory("sweep-args-check");
            List<String> all = new ArrayList<>(List.of(args));
            all.add("--conf-dir");
            all.add(throwaway.toString());
            java.lang.reflect.Method sweep = KbsCli.class.getDeclaredMethod("sweep", String[].class);
            sweep.setAccessible(true);
            sweep.invoke(null, (Object) all.toArray(new String[0]));
            return "";
        } catch (java.lang.reflect.InvocationTargetException refused) {
            return String.valueOf(refused.getCause() == null ? "" : refused.getCause().getMessage());
        } catch (Exception other) {
            return "";
        }
    }

    /** A command with no declaration must be refused loudly rather than parsed as taking nothing. */
    private static boolean refusesUndeclared() {
        try {
            KbsCli.specFor("no-such-command");
            return false;
        } catch (IllegalStateException e) {
            return e.getMessage().contains("ACCEPTED_ARGUMENTS");
        }
    }
}
