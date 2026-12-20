package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.SessionCache;
import org.kadampabookings.kbs.cli.readscope.Invariant.Measurement;
import org.kadampabookings.kbs.cli.readscope.Invariant.Verdict;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The back-office scope scenario: that it asks both kinds of grant, refuses the wrong person before asking
 * anything, and cannot report a zero that proves nothing as a pass.
 *
 * <p>The sessions here are made up, in a temporary directory, with tokens no server would accept: the person
 * check reads the payload and never presents it.
 *
 * @author Claude Code
 */
public class BackofficeScopeCheck {

    private static final String STAGING = "wss://staging.example.invalid:443";
    private static int pass, fail;

    public static void main(String[] args) throws Exception {
        Scenario scenario = Scenarios.BACKOFFICE_SCOPE;

        section("The scenario asks both kinds of grant, against an unrestricted baseline");
        check("its slots are super, bo-org and bo-event",
              scenario.callerSlots().equals(List.of("super", "bo-org", "bo-event")));
        check("super is the baseline, and is the unrestricted identity",
              "super".equals(scenario.baselineSlot()) && scenario.expectedCaller("super").unrestricted());
        check("every slot says who it must hold",
              scenario.expectedCallers().keySet().containsAll(scenario.callerSlots()));
        check("bo-org is an organisation grant and bo-event an event grant",
              scenario.expectedCaller("bo-org").grant().startsWith("organisation grant")
              && scenario.expectedCaller("bo-event").grant().startsWith("event grant"));
        check("it is found by name, so both front ends list it", Scenarios.byName("backoffice-scope") == scenario);
        check("a listing names the people to sign in as", scenario.describe().contains("bo-org must be person 3826"));

        section("The two runs its summary asks for give each caller one event it holds and one it does not");
        check("1901 is bo-event's and not bo-org's", reachable("bo-event", 1901, true) && reachable("bo-org", 1901, false));
        check("1898 is bo-org's and not bo-event's", reachable("bo-org", 1898, true) && reachable("bo-event", 1898, false));
        check("super reaches both", reachable("super", 1901, true) && reachable("super", 1898, true));
        check("an event outside the matrix is not declared, rather than unreachable",
              reach(scenario, BackofficeScopeProbes.MULTIPLE_BOOKINGS_FOR_EVENT, "bo-org", 9999) == null);
        check("a probe that takes no event is not judged by one",
              reach(scenario, BackofficeScopeProbes.CARTS_OUTSIDE_MY_GRANTS, "bo-org", 1901) == null);
        check("a scenario that declares nobody still leaves it unknown",
              reach(Scenarios.IN_PROGRESS, BackofficeScopeProbes.MULTIPLE_BOOKINGS_FOR_EVENT, "bo", 1901) == null);

        section("The wrong person is refused before anything is asked");
        check("the right three are ready", missing(scenario, 6, 3826, 39593) == null);
        String superAsOrg = missing(scenario, 6, 6, 39593);
        check("a super administrator in bo-org is refused — the mistake this exists for",
              superAsOrg != null && superAsOrg.contains("'bo-org' holds person 6, not person 3826"));
        String swapped = missing(scenario, 6, 39593, 3826);
        check("swapped sessions are refused, naming both", swapped != null && swapped.contains("'bo-org' holds person 39593")
              && swapped.contains("'bo-event' holds person 3826"));
        check("the refusal carries no username", !swapped.contains("somebody@example.invalid"));
        check("the baseline is checked too", missing(scenario, 3826, 3826, 39593) != null);
        String guest = missingWith(scenario, token(6), token(3826), token("{\"$codec\":\"ModalityGuestPrincipal\"}"));
        check("a session naming no person is refused, with the reason",
              guest != null && guest.contains("'bo-event' must hold person 39593") && guest.contains("guest"));

        section("A scenario cannot declare somebody who does not exist");
        check("an unknown identity", refused(Map.of("bo", "nobody")));
        check("a slot it never asks as", refused(Map.of("bo-org", "org-1")));

        section("Every root of the rule has a probe for rows lost and a probe for rows leaked");
        for (String root : List.of("DocumentLine", "Attendance", "Cart", "MediaConsumption", "MultipleBooking")) {
            check(root + " — lost", asks(root, Invariant.EQUAL_WHERE_GRANTED));
            check(root + " — leaked", asks(root, Invariant.EMPTY_WHERE_NOT_GRANTED)
                                      || asks(root, Invariant.NOTHING_OUTSIDE_MY_GRANTS));
        }
        for (Probe probe : BackofficeScopeProbes.all()) {
            boolean throughTheBooking = probe.dql().contains("ocument.event=$1") || probe.dql().contains("d.event=$1");
            check(probe.name() + " does not read a zero through the booking as a pass",
                  !(throughTheBooking && probe.invariants().contains(Invariant.EMPTY_WHERE_NOT_GRANTED)));
            check(probe.name() + " is a signed-in back-office question",
                  probe.audience() == Audience.BACK_OFFICE && !probe.anonymous());
            check(probe.name() + " shows ids only, and never a cart's uuid",
                  !probe.showsPersonalData() && !probe.rowsDql().contains("uuid")
                  && probe.rowsDql().matches("select ([a-z]\\.)?id from .*"));
            check(probe.name() + " is in the one catalogue", Probes.byName(probe.name()) == probe);
            check(probe.name() + " never tests a list it would have to rescan", !probe.dql().contains("!(")
                  && !probe.dql().contains("not in"));
        }

        section("A zero is a pass only when there was something to read");
        Invariant outside = Invariant.NOTHING_OUTSIDE_MY_GRANTS;
        check("0 of many holds", outcome(outside, 0, 500L, null) == Verdict.Outcome.HOLDS);
        check("one row is a violation", outcome(outside, 1, 500L, null) == Verdict.Outcome.VIOLATED);
        check("0 of 0 proves nothing", outcome(outside, 0, 0L, null) == Verdict.Outcome.NOT_EVALUATED);
        check("rows where the unrestricted caller reads none is still a violation",
              outcome(outside, 1, 0L, null) == Verdict.Outcome.VIOLATED);
        check("the unrestricted caller's own step is not judged",
              outside.evaluate(new Measurement("p", "c", 500, null, null).asUnrestricted()).outcome()
              == Verdict.Outcome.NOT_EVALUATED);
        check("nor is it with a baseline recorded",
              outside.evaluate(new Measurement("p", "c", 500, 500L, null).asUnrestricted()).outcome()
              == Verdict.Outcome.NOT_EVALUATED);
        check("a leak is a violation when the baseline is missing", outcome(outside, 120, null, null) == Verdict.Outcome.VIOLATED);
        check("a zero with no baseline proves nothing", outcome(outside, 0, null, null) == Verdict.Outcome.NOT_EVALUATED);
        check("a refusal is not a pass",
              outside.evaluate(Measurement.refused("p", "c")).outcome() == Verdict.Outcome.NOT_EVALUATED);
        check("it needs a baseline, so a scenario without one is caught", outside.needsUnscopedBaseline());
        Invariant empty = Invariant.EMPTY_WHERE_NOT_GRANTED;
        check("an event that holds nothing proves nothing about a caller not granted it",
              outcome(empty, 0, 0L, false) == Verdict.Outcome.NOT_EVALUATED);
        check("and one that holds something still does", outcome(empty, 0, 3L, false) == Verdict.Outcome.HOLDS);

        section("A leak is not asked about an event the caller holds");
        check("1898: not asked of bo-org, which holds it", leakStep(1898, "bo-org") == ScenarioPlan.Reason.HOLDS_THE_EVENT);
        check("1898: asked of bo-event, which does not", leakStep(1898, "bo-event") == ScenarioPlan.Reason.ASKED);
        check("1901: asked of bo-org, which does not", leakStep(1901, "bo-org") == ScenarioPlan.Reason.ASKED);
        check("1901: asked of bo-event, which holds the event but not its organisation",
              leakStep(1901, "bo-event") == ScenarioPlan.Reason.ASKED);
        for (Scenario slice : Scenarios.all())
            if (slice != Scenarios.BACKOFFICE_SCOPE)
                check(slice.name() + " does not carry the back-office scope probes",
                      slice.probes().stream().noneMatch(BackofficeScopeProbes.all()::contains));
        for (int eventId : new int[]{1898, 1901}) {
            check(eventId + ": the baseline is always asked", leakStep(eventId, "super") == ScenarioPlan.Reason.ASKED);
            check(eventId + ": nothing else is skipped", plan(eventId).stream().filter(ScenarioPlan.Step::skipped)
                .allMatch(step -> step.probe() == BackofficeScopeProbes.ATTENDANCES_OUTSIDE_MY_GRANTS));
            check(eventId + ": and the skip is shown, not hidden as structural",
                  plan(eventId).stream().noneMatch(ScenarioPlan.Step::structural));
        }

        System.out.println();
        System.out.println("BackofficeScopeCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static java.util.List<ScenarioPlan.Step> plan(int eventId) {
        Map<String, Audience> arms = new LinkedHashMap<>();
        for (String slot : Scenarios.BACKOFFICE_SCOPE.callerSlots())
            arms.put(slot, Audience.BACK_OFFICE);
        return ScenarioPlan.of(Scenarios.BACKOFFICE_SCOPE, arms, Map.of(Probes.EVENT, eventId));
    }

    private static ScenarioPlan.Reason leakStep(int eventId, String slot) {
        return plan(eventId).stream()
            .filter(step -> step.probe() == BackofficeScopeProbes.ATTENDANCES_OUTSIDE_MY_GRANTS && slot.equals(step.caller()))
            .findFirst().orElseThrow().reason();
    }

    private static Boolean reach(Scenario scenario, Probe probe, String slot, int eventId) {
        return ScenarioRunner.reachable(scenario, probe, slot, Map.of(Probes.EVENT, eventId));
    }

    private static boolean reachable(String slot, int eventId, boolean expected) {
        return Boolean.valueOf(expected).equals(
            reach(Scenarios.BACKOFFICE_SCOPE, BackofficeScopeProbes.MULTIPLE_BOOKINGS_FOR_EVENT, slot, eventId));
    }

    private static boolean asks(String root, Invariant relation) {
        return BackofficeScopeProbes.all().stream().anyMatch(probe -> probe.invariants().contains(relation)
            && probe.dql().startsWith("select count(1) as n from " + root + " "));
    }

    private static Verdict.Outcome outcome(Invariant relation, long scoped, Long unscoped, Boolean reachable) {
        return relation.evaluate(new Measurement("p", "c", scoped, unscoped, reachable)).outcome();
    }

    private static String missing(Scenario scenario, int superPerson, int orgPerson, int eventPerson) throws Exception {
        return missingWith(scenario, token(superPerson), token(orgPerson), token(eventPerson));
    }

    private static String missingWith(Scenario scenario, String... tokens) throws Exception {
        Path directory = Files.createTempDirectory("backoffice-scope-check");
        long now = System.currentTimeMillis();
        SessionCache cache = new SessionCache(directory);
        for (int i = 0; i < tokens.length; i++)
            cache.store(scenario.callerSlots().get(i),
                new SessionCache.Entry(tokens[i], "somebody@example.invalid", Audience.BACK_OFFICE, STAGING, now));
        return ScenarioRunner.missingPreconditions(scenario, directory, null, now);
    }

    private static String token(int personId) {
        return token("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":" + personId + "}");
    }

    private static String token(String payload) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8))
               + ".not-a-real-signature";
    }

    private static boolean refused(Map<String, String> expected) {
        try {
            new Scenario("x", "A summary", Scenario.Kind.RUN, List.of(Probes.BOOKINGS_IN_MY_CENTRES), List.of("bo"),
                         null, null, new LinkedHashMap<>(expected));
            return false;
        } catch (IllegalArgumentException refusal) {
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
