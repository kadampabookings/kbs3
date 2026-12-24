package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SlotNames;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * That a scenario says enough about itself to be run, and that the derived ones stay derived.
 *
 * <h3>What is worth checking here</h3>
 *
 * <p>Most of a scenario's correctness is enforced by its own constructor, so these checks mostly prove
 * that the refusals refuse — a record that accepted a scenario with no caller, or with an administrator
 * it would never use, would be one whose declarations meant nothing.
 *
 * <p>The one that is not about refusals is the PARTITION: the four coverage slices between them hold
 * every probe exactly once. That is what keeps "run the enforced ones, and only those" true as probes
 * are reclassified, and it is the check that would catch a fifth coverage value added without a slice
 * to put it in — a probe that silently belonged to no scenario at all.
 *
 * @author Claude Code
 */
public class ScenarioCatalogueCheck {

    static int pass, fail;

    public static void main(String[] args) {

        section("Every scenario is askable");
        for (Scenario scenario : Scenarios.all()) {
            check(scenario.name() + " has a summary somebody can read",
                  scenario.summary() != null && scenario.summary().length() > 40);
            check(scenario.name() + " says whether it runs or analyses", scenario.kind() != null);
            check(scenario.name() + " lists no probe twice",
                  scenario.probes().size()
                  == scenario.probes().stream().map(Probe::name).distinct().count());
            check(scenario.name() + " names an administrator exactly when it analyses",
                  scenario.analyses() == (scenario.adminSlot() != null));
        }
        check("names are unique",
              Scenarios.all().size() == Scenarios.names().stream().distinct().count());

        section("The coverage slices partition the catalogue");
        // Every probe in exactly one slice, and every slice holding only its own. A fifth Coverage value
        // added without a scenario would leave its probes in no scenario at all -- which looks like a
        // clean run rather than like a question nobody asked.
        List<Scenario> slices = List.of(Scenarios.ENFORCED, Scenarios.IN_PROGRESS,
                                        Scenarios.KNOWN_GAPS, Scenarios.BY_DESIGN);
        // UNREVIEWED has a home, and it is not a slice. It is the value the SWEEP carries -- generated
        // probes, outside Probes.all(), judged by the recorded census rather than by an invariant -- so a
        // slice for it would be permanently empty and would read as "no unreviewed roots", which is the
        // opposite of true. The guard the original comment asked for is kept by counting the exception
        // rather than dropping it: a SIXTH value still fails here.
        check("there is a slice for every coverage value a curated probe may carry",
              slices.size() == Probe.Coverage.values().length - 1);
        check("and the one without a slice is UNREVIEWED, which belongs to the sweep",
              Probes.all().stream().noneMatch(p -> p.coverage() == Probe.Coverage.UNREVIEWED));
        check("which every generated probe does carry",
              EntitySweep.probes(List.of("Person", "Event"), true, true).stream()
                         .allMatch(p -> p.coverage() == Probe.Coverage.UNREVIEWED));
        // The back-office scope probes are the one exception, and they have a home of their own: they are judged
        // against who each slot must be, which only backoffice-scope declares. Counted, so a probe dropped from
        // both still fails here.
        List<Scenario> homes = new java.util.ArrayList<>(slices);
        homes.add(Scenarios.BACKOFFICE_SCOPE);
        Set<String> sliced = homes.stream()
            .flatMap(s -> s.probes().stream()).map(Probe::name).collect(Collectors.toSet());
        check("together with backoffice-scope they hold every probe",
              sliced.equals(Probes.all().stream().map(Probe::name).collect(Collectors.toSet())));
        check("and no probe twice",
              homes.stream().mapToInt(s -> s.probes().size()).sum() == Probes.all().size());
        for (Scenario slice : slices)
            check(slice.name() + " holds only probes of its own coverage",
                  slice.probes().stream().map(Probe::coverage).distinct().count() <= 1);

        section("The three hand-written ones say what they are for");
        check("no-session asks exactly the probes that need no session",
              Scenarios.NO_SESSION.probes().stream().allMatch(Probe::anonymous)
              && Scenarios.NO_SESSION.probes().size()
                 == Probes.all().stream().filter(Probe::anonymous).count());
        check("and needs nobody signed in, which is what makes it the first one to try",
              Scenarios.NO_SESSION.callerSlots().isEmpty()
              && Scenarios.NO_SESSION.requiredSlots().isEmpty());
        check("scope-sql analyses", Scenarios.SCOPE_SQL.analyses());
        check("client-read-deny is derived from the relations, so a new declaration joins by itself",
              Scenarios.CLIENT_READ_DENY.probes().equals(
                  Probes.all().stream()
                      .filter(p2 -> p2.invariants().contains(Invariant.REFUSED_FOR_EVERY_CALLER)
                                    || p2.invariants().contains(Invariant.SERVED_WHERE_NO_RULE_FORBIDS))
                      .toList()));
        check("and asks as one signed-in back-office caller — a column deny binds every caller, so an"
              + " administrator settles it for all of them",
              Scenarios.CLIENT_READ_DENY.callerSlots().equals(List.of(Audience.BACK_OFFICE.tokenCode())));
        check("and needs nothing from the run, which is what makes it one command",
              Scenarios.CLIENT_READ_DENY.probes().stream()
                  .allMatch(p2 -> p2.runSuppliedParameters().isEmpty()));
        // "with callers" was the rule until a scenario arrived with callers and NOTHING to compare: a
        // refusal carries no count, and neither relation client-read-deny uses ever looks at a baseline.
        // Under the old rule it would have had to name a super administrator to record a number nothing
        // reads -- a sign-in demanded by a check rather than by a question. The precise rule is the one
        // the old one was always standing in for.
        check("every scenario judged by comparison names a baseline to compare against",
              Scenarios.all().stream()
                  .filter(Scenario::needsUnscopedBaseline)
                  .allMatch(Scenario::hasBaseline));
        check("and a scenario that compares nothing does not name one it would never read",
              !Scenarios.CLIENT_READ_DENY.needsUnscopedBaseline()
              && !Scenarios.CLIENT_READ_DENY.hasBaseline());
        check("the rule still bites where it was written for: the coverage slices all name one",
              Scenarios.ENFORCED.needsUnscopedBaseline() && Scenarios.ENFORCED.hasBaseline());
        check("and every baseline is one of the callers it is a baseline for",
              Scenarios.all().stream().filter(Scenario::hasBaseline)
                  .allMatch(s2 -> s2.callerSlots().contains(s2.baselineSlot())));
        // NOT callers + 1. The administrator is usually also the BASELINE caller -- a platform super
        // administrator is the only unscoped caller these probes have -- so requiredSlots must hold it
        // once, not twice. This assertion was written before the baseline existed and counted it twice.
        check("and needs the administrator signed in, alongside every caller and without repeating one",
              Scenarios.SCOPE_SQL.requiredSlots().contains(SlotNames.SUPER)
              && Scenarios.SCOPE_SQL.requiredSlots().containsAll(Scenarios.SCOPE_SQL.callerSlots())
              && Scenarios.SCOPE_SQL.requiredSlots().size()
                 == Scenarios.SCOPE_SQL.requiredSlots().stream().distinct().count());
        check("a scenario whose administrator is NOT one of its callers needs one slot more",
              new Scenario("x", longEnoughSummary(), Scenario.Kind.ANALYZE,
                  List.of(Probes.MY_BOOKINGS), List.of("bo"), null, SlotNames.SUPER)
                  .requiredSlots().size() == 2);

        section("The slots are the arm codes, not strings invented here");
        check("the back office slot is the audience's own token code",
              Scenarios.ENFORCED.callerSlots().contains(Audience.BACK_OFFICE.tokenCode()));
        check("and so is the front office's",
              Scenarios.ENFORCED.callerSlots().contains(Audience.FRONT_OFFICE.tokenCode()));

        section("A scenario that could not be run is refused when it is written");
        check("no kind", refused(() -> new Scenario("x", longEnoughSummary(), null,
              List.of(Probes.MY_BOOKINGS), List.of("bo"), null, null)));
        check("a probe listed twice", refused(() -> new Scenario("x", longEnoughSummary(),
              Scenario.Kind.RUN, List.of(Probes.MY_BOOKINGS, Probes.MY_BOOKINGS), List.of("bo"), null, null)));
        check("nobody to ask, when not every probe is anonymous",
              refused(() -> new Scenario("x", longEnoughSummary(), Scenario.Kind.RUN,
              List.of(Probes.MY_BOOKINGS), List.of(), null, null)));
        check("an administrator on a scenario that only counts",
              refused(() -> new Scenario("x", longEnoughSummary(), Scenario.Kind.RUN,
              List.of(Probes.MY_BOOKINGS), List.of("bo"), null, SlotNames.SUPER)));
        check("no administrator on one that analyses — the plan carries the scope",
              refused(() -> new Scenario("x", longEnoughSummary(), Scenario.Kind.ANALYZE,
              List.of(Probes.MY_BOOKINGS), List.of("bo"), null, null)));
        check("a slot name the cache could never hold",
              refused(() -> new Scenario("x", longEnoughSummary(), Scenario.Kind.RUN,
              List.of(Probes.MY_BOOKINGS), List.of("Not A Slot"), null, null)));
        check("a baseline that is never asked — it would compare every count against nothing",
              refused(() -> new Scenario("x", longEnoughSummary(), Scenario.Kind.RUN,
              List.of(Probes.MY_BOOKINGS), List.of("bo"), SlotNames.SUPER, null)));
        check("and a summary too short to tell anybody anything",
              refused(() -> new Scenario("x", "", Scenario.Kind.RUN,
              List.of(Probes.MY_BOOKINGS), List.of("bo"), null, null)));

        section("An EMPTY scenario is allowed, because the empty one is the good news");
        // The first draft refused it, which would have broken the catalogue on the day the last known
        // gap was closed -- the outcome this whole arc exists to reach.
        check("a slice with nothing in it still constructs",
              new Scenario("none", longEnoughSummary(), Scenario.Kind.RUN, List.of(), List.of(), null, null)
                  .probes().isEmpty());

        System.out.println();
        System.out.println();
        System.out.println("A scenario with no slots must still say which host it asked");
        // no-session and known-gaps need nobody signed in, which is their whole point -- and which left
        // them with no slot to take a server from. serverFor returned null, run() threw "No slot records
        // a server this tool can parse", and neither scenario could ever be run at all.
        java.nio.file.Path noSessions = java.nio.file.Path.of("target", "no-such-conf-dir");
        long now = System.currentTimeMillis();
        check("a session-less scenario with no server says so, before any connection",
              ScenarioRunner.missingPreconditions(Scenarios.NO_SESSION, noSessions, null, now) != null);
        check("and the refusal asks for the server rather than for a sign-in",
              ScenarioRunner.missingPreconditions(Scenarios.NO_SESSION, noSessions, null, now)
                            .contains("--server"));
        ServerEndpoint somewhere = ServerEndpoint.parse("wss://example.invalid:443");
        check("given one, it is ready — nobody has to sign in",
              somewhere != null
              && ScenarioRunner.missingPreconditions(Scenarios.NO_SESSION, noSessions, somewhere, now)
                 == null);
        check("and that is the server it would ask",
              somewhere.equals(ScenarioRunner.serverFor(Scenarios.NO_SESSION, noSessions, somewhere, now)));
        check("a scenario that DOES name slots still asks for the sign-in first",
              ScenarioRunner.missingPreconditions(Scenarios.ENFORCED, noSessions, somewhere, now) != null
              && ScenarioRunner.missingPreconditions(Scenarios.ENFORCED, noSessions, somewhere, now)
                               .contains("sign in first"));

        System.out.println("ScenarioCatalogueCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static String longEnoughSummary() {
        return "A summary long enough to satisfy the readability check in this file.";
    }

    private static boolean refused(Runnable construction) {
        try {
            construction.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }
}
