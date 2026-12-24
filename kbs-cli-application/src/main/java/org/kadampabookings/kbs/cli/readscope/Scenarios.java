package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.SlotNames;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The scenarios this tool knows how to run.
 *
 * <h3>Most of them are the catalogue sliced by coverage, and that is the point</h3>
 *
 * <p>The question that asked for this was "run the enforced ones, and only those". A scenario written
 * out by hand would answer it once and then drift: a probe whose control lands moves from
 * {@link Probe.Coverage#IN_PROGRESS} to {@link Probe.Coverage#ENFORCED} and somebody has to remember to
 * move its name here too. Derived, the slice is right the moment the probe is reclassified, and the
 * reclassification is the thing a reviewer was looking at anyway.
 *
 * <p>The slots are the conventional ones — {@code bo}, {@code fo}, {@code super} — which are not strings
 * invented here: {@code bo} and {@code fo} are {@link Audience#tokenCode()}, and {@link SlotNames#SUPER}
 * is what the sign-in offers by default. A scenario names every arm it might need and lets
 * {@link Probe#audienceRefusal} decide which probes each one may be asked; a probe skipped for a caller
 * is reported as skipped, not passed over.
 *
 * @author Claude Code
 */
public final class Scenarios {

    private static final String BACK_OFFICE_SLOT = Audience.BACK_OFFICE.tokenCode();
    private static final String FRONT_OFFICE_SLOT = Audience.FRONT_OFFICE.tokenCode();

    /** Both arms, for a scenario whose probes span them. Anonymous probes ignore these entirely. */
    private static final List<String> BOTH_ARMS = List.of(BACK_OFFICE_SLOT, FRONT_OFFICE_SLOT);

    /**
     * Both arms and the administrator, for the scenarios that want a baseline to compare against.
     *
     * <p>A platform super administrator is the only unscoped caller these probes have: every
     * front-office session resolves to MEMBER, and the back-office arm scopes a grant holder. So the
     * baseline is {@code super} or there is none — which is why {@code persons-visible} and
     * {@code my-bookings} carry no comparison at all, and say so in their own comments.
     */
    private static final List<String> BOTH_ARMS_AND_ADMIN =
        List.of(BACK_OFFICE_SLOT, FRONT_OFFICE_SLOT, SlotNames.SUPER);

    /**
     * Everything whose control is supposed to be in place — the regression suite of the whole arc.
     *
     * <p>The one to run after any change to a read scope, and the one whose failure is a story: an
     * enforced root that stops being enforced is the 11 November signature, where an inbox emptied and
     * nobody could tell a refusal from "nothing to show".
     */
    public static final Scenario ENFORCED = fromCoverage(
        "enforced",
        "Every probe whose control is in place. The regression suite: all of these are supposed to pass,"
        + " so one that does not is a control that has slipped.",
        Probe.Coverage.ENFORCED);

    /** What is being secured now — measured to watch it land, not expected to pass yet. */
    public static final Scenario IN_PROGRESS = fromCoverage(
        "in-progress",
        "Every probe whose control is being built. These are measurements to watch, not assertions to"
        + " keep green — a failure here is the work not being finished.",
        Probe.Coverage.IN_PROGRESS);

    /** The open ones, so a number can be put on them whenever somebody asks how bad it is. */
    public static final Scenario KNOWN_GAPS = fromCoverage(
        "known-gaps",
        "Every probe over a gap that is open and known to be. Run to put a current number on it rather"
        + " than quoting the one in the comment.",
        Probe.Coverage.KNOWN_GAP);

    /**
     * The answers that are already correct, and the alarm for them changing.
     *
     * <p>The one whose failure means somebody fixed too much: a root enforced that nobody reviewed, or a
     * bounded anonymous read closed along with the unbounded ones, which is how a remedy stops people
     * paying.
     */
    public static final Scenario BY_DESIGN = fromCoverage(
        "by-design",
        "Every probe whose current answer is deliberate. A failure here is over-correction — enforcement"
        + " reaching a root nobody reviewed, or a bounded read closed with the unbounded ones.",
        Probe.Coverage.BY_DESIGN);

    /**
     * What a signed-out caller reaches, which needs no slot at all.
     *
     * <p>Kept apart from the coverage slices because it is the one group defined by WHO asks rather than
     * by how far its controls have got — and because it is the only scenario that can be run with nobody
     * signed in, which makes it the first thing to try on a machine that has never used this tool.
     */
    public static final Scenario NO_SESSION = new Scenario(
        "no-session",
        "Everything a caller with no session can reach. Needs nobody signed in, which makes it the one to"
        + " start with — and the one whose answers are the likeliest to hold somebody's details.",
        Scenario.Kind.RUN,
        Probes.all().stream().filter(Probe::anonymous).toList(),
        List.of(),
        null,
        null);

    /**
     * The SQL behind the scopes, read rather than counted.
     *
     * <p>Deliberately small. An analysis is three steps on one connection with an arm that expires in a
     * minute, so this names the probes whose GENERATED SQL is worth reading — the two whose rule is a
     * subquery per row, and the one whose rule is a plain foreign-key test — rather than everything.
     * {@code messages-for-event} is here because its own comment says it is the probe whose timing
     * matters and not only whose count does, and {@code persons-in-my-centres} because it was measured
     * at 997 ms against 49 ms for its bookings counterpart over the same grant.
     */
    public static final Scenario SCOPE_SQL = new Scenario(
        "scope-sql",
        "The SQL and the plan behind the scoped reads whose rules are subqueries — what the scope"
        + " actually became, and what it costs. Slow: every probe here is three steps on one connection.",
        Scenario.Kind.ANALYZE,
        List.of(Probes.MESSAGES_FOR_EVENT, Probes.PERSONS_IN_MY_CENTRES, Probes.BOOKINGS_IN_MY_CENTRES),
        BOTH_ARMS_AND_ADMIN,
        SlotNames.SUPER,
        SlotNames.SUPER);

    /**
     * Everything about the client read deny list, in one run that needs one sign-in and no parameters.
     *
     * <h3>Why it exists beside the coverage slices, which already hold every one of these probes</h3>
     *
     * <p>Because the question it answers is asked on its own. "Is the deny list reaching real clients" is
     * a question about one mechanism, and the answer has to be a single command an operator runs and
     * reads — not thirteen probes scattered through {@code enforced} behind an {@code --eventId} the chat
     * probes need and these do not. The slices still hold them, which is right: a denied column IS an
     * enforced control, and the four that must answer ARE deliberate.
     *
     * <h3>Derived from the invariants, so a new declaration joins by itself</h3>
     *
     * <p>Same reason the coverage slices are derived. A hand-written list would answer today and drift on
     * the first column added to {@code ClientReadSecrets} — and the drift is silent, because a scenario
     * that asks twelve questions where thirteen exist reports a clean run. Membership is instead the
     * thing a probe already says about itself: it carries one of the two relations that only this
     * mechanism produces.
     *
     * <h3>One caller, and it is the privileged one</h3>
     *
     * <p>A column deny binds every caller — there is no session that lifts it — so asking as an
     * administrator settles it for everybody, and asking as three callers would spend three round trips
     * per probe to learn the same thing. What a run must not be is signed OUT: {@code frontend_account}
     * is a closed root for a caller with no session, so {@code account-table-still-readable} would be
     * refused by the wrong rule. The verdicts say which refusal it was rather than only that there was
     * one, so a run made with nobody signed in announces itself instead of reading as a pass.
     */
    public static final Scenario CLIENT_READ_DENY = new Scenario(
        "client-read-deny",
        "Every column and table the server denies to clients — ClientReadSecrets for the secrets,"
        + " ClientReadUnusedTables for the tables no KBS3 client reads — asked over a real bus by a real"
        + " signed-in client, plus the four reads no rule forbids, which must still answer. The only live"
        + " check there is that the deny list reaches clients at all.",
        Scenario.Kind.RUN,
        Probes.all().stream().filter(Scenarios::aboutTheDenyList).toList(),
        List.of(BACK_OFFICE_SLOT),
        null,   // nothing here is judged by comparison: a refusal carries no count to compare
        null);

    /**
     * The query-shape probes, asked as a member AND as a guest.
     *
     * <p>Added 2026-12-07. A guest's token is front-office, so the planner accepts these probes for the guest
     * slot; their complement counts the guest's cart as what it owns (see the section note in {@link Probes}),
     * so a guest is held to its cart exactly as a member is held to its account. Not part of the enforced
     * slice's callers, whose slots are bo, fo and super: those are the coverage scenarios, this is one arm
     * question asked of the two kinds of front-office caller. No baseline -- nothing here compares counts.
     */
    public static final Scenario QUERY_SHAPES = new Scenario(
        "query-shapes",
        "Every query-shape probe, asked as a member and as a guest: the row rule holds however the statement"
        + " is phrased -- subquery, union, CTE body, a CTE shadowing a table, a captured alias, a crossed"
        + " parameter, a path from a CTE column -- and the carts each may read. Sign in 'fo' and a 'guest' first.",
        Scenario.Kind.RUN,
        // The cart probe rides along: it is the one row rule whose two arms (account, cart) both need asking.
        Probes.all().stream().filter(p -> p.name().startsWith("shape-") || p == Probes.CARTS_OUTSIDE_WHAT_I_OWN).toList(),
        List.of(FRONT_OFFICE_SLOT, VisibilityDeclaration.Arm.GUEST.code()),
        null,
        null);

    /** Staff whose access comes from holding an organisation. */
    private static final String BACK_OFFICE_BY_ORGANIZATION = BACK_OFFICE_SLOT + "-org";

    /** Staff whose access comes from holding one event. */
    private static final String BACK_OFFICE_BY_EVENT = BACK_OFFICE_SLOT + "-event";

    /**
     * The back-office row scope, asked of both kinds of grant at once.
     *
     * <p>The rule admits an event held directly OR through its organisation, and one member of staff proves
     * one half. So it has a slot for each, beside the {@code super} baseline, instead of the single {@code bo}
     * of the coverage slices. The slots are named for the KIND of grant and the identity is declared beside
     * them, because the accounts behind them may change.
     *
     * <p>{@code event-1901} and not {@code event-1857}: 1857 belongs to organisation 1, so {@code org-1} reaches it
     * as well. With 1901 each caller reaches events the other does not, and swapped sessions cannot pass.
     *
     * <p><b>One event per run, so it takes two runs</b>: {@code --eventId 1901} is granted to {@code bo-event}
     * and not to {@code bo-org}, and {@code --eventId 1898} the other way round.
     */
    public static final Scenario BACKOFFICE_SCOPE = new Scenario(
        "backoffice-scope",
        "What staff restricted to one organisation, or to one event, read of booking lines, attendance, recordings"
        + " played, duplicate-booking groups and carts: everything for an event they hold, nothing for the others."
        + " Staging only. Run it twice, with --eventId 1901 and --eventId 1898, so each caller is asked about an"
        + " event it holds and one it does not.",
        Scenario.Kind.RUN,
        BackofficeScopeProbes.all(),
        List.of(SlotNames.SUPER, BACK_OFFICE_BY_ORGANIZATION, BACK_OFFICE_BY_EVENT),
        SlotNames.SUPER,
        null,
        expecting(SlotNames.SUPER, "unrestricted", BACK_OFFICE_BY_ORGANIZATION, "org-1",
                  BACK_OFFICE_BY_EVENT, "event-1901"));

    /** Slot then identity, in pairs, keeping the order they are written in. */
    private static Map<String, String> expecting(String... slotsAndCallers) {
        Map<String, String> expected = new LinkedHashMap<>();
        for (int i = 0; i < slotsAndCallers.length; i += 2)
            expected.put(slotsAndCallers[i], slotsAndCallers[i + 1]);
        return expected;
    }

    /** Whether this probe measures the deny list, which is a thing only its relations can say. */
    private static boolean aboutTheDenyList(Probe probe) {
        return probe.invariants().contains(Invariant.REFUSED_FOR_EVERY_CALLER)
               || probe.invariants().contains(Invariant.SERVED_WHERE_NO_RULE_FORBIDS);
    }

    private static final Map<String, Scenario> BY_NAME = new LinkedHashMap<>();

    static {
        for (Scenario scenario : List.of(ENFORCED, IN_PROGRESS, KNOWN_GAPS, BY_DESIGN, NO_SESSION,
                                         CLIENT_READ_DENY, SCOPE_SQL, QUERY_SHAPES,
                                         BACKOFFICE_SCOPE))
            BY_NAME.put(scenario.name(), scenario);
    }

    private Scenarios() {
    }

    /**
     * One scenario per coverage, built from whatever carries it today.
     *
     * <p>Anonymous probes are included where their coverage puts them: they simply ignore the slots, and
     * leaving them out would mean the enforced slice quietly omitted {@code persons-without-session},
     * which is one of the few things in this catalogue that passes.
     */
    private static Scenario fromCoverage(String name, String summary, Probe.Coverage coverage) {
        // The back-office scope probes are asked by their own scenario, which knows who each slot must be: in a
        // slice, nobody's grants are known, so their per-event relations cannot be judged, and a leak count is
        // asked of a caller who may hold a large event (attendances of 1898 outlast the read timeout).
        List<Probe> probes = Probes.all().stream().filter(p -> p.coverage() == coverage)
            .filter(p -> !BackofficeScopeProbes.all().contains(p)).toList();
        boolean everyProbeAnonymous = !probes.isEmpty() && probes.stream().allMatch(Probe::anonymous);
        return everyProbeAnonymous
            ? new Scenario(name, summary, Scenario.Kind.RUN, probes, List.of(), null, null)
            : new Scenario(name, summary, Scenario.Kind.RUN, probes,
                           BOTH_ARMS_AND_ADMIN, SlotNames.SUPER, null);
    }

    public static List<Scenario> all() {
        return List.copyOf(BY_NAME.values());
    }

    /** The scenario with this name, or null. */
    public static Scenario byName(String name) {
        return name == null ? null : BY_NAME.get(name.trim());
    }

    /** Every name, for a refusal that lists what it would have accepted. */
    public static List<String> names() {
        return List.copyOf(BY_NAME.keySet());
    }
}
