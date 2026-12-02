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

    private static final Map<String, Scenario> BY_NAME = new LinkedHashMap<>();

    static {
        for (Scenario scenario : List.of(ENFORCED, IN_PROGRESS, KNOWN_GAPS, BY_DESIGN, NO_SESSION, SCOPE_SQL))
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
        List<Probe> probes = Probes.all().stream().filter(p -> p.coverage() == coverage).toList();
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
