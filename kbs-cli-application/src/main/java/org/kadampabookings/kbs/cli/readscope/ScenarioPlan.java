package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What a scenario would do, worked out before anything is asked of a server.
 *
 * <h3>Why this is separate from running it</h3>
 *
 * <p>Everything here is a decision — which probe is asked as which caller, and which are not asked at
 * all — and none of it needs a connection. Separating it buys two things that matter more than the
 * tidiness: it can be shown to somebody BEFORE a run that will take minutes against a real database,
 * and it can be CHECKED, which the running half cannot be without a server to run against.
 *
 * <h3>A step that is not taken is still a step</h3>
 *
 * <p>Every skip carries its reason and appears in the plan. A probe quietly missing because no slot
 * holds its arm would make a scenario report a clean run over a question it never asked — which is the
 * failure {@link Invariant} is built against, where a verdict that was not evaluated is marked rather
 * than left blank. The same rule, one level up: a probe that was not asked says so.
 *
 * @author Claude Code
 */
public final class ScenarioPlan {

    /**
     * Why a step is not being taken — a KIND, not only a sentence.
     *
     * <h3>Why the distinction is in the model</h3>
     *
     * <p>Because the two are different news and a report should treat them differently. A probe skipped
     * for {@link #WRONG_ARM} is the catalogue's own shape — a front-office probe will be skipped for
     * every back-office caller in every run for ever — so printing it each time is noise that teaches
     * people to skim the skips. {@link #NO_VALUE} is the opposite: those are probes somebody MEANT to
     * ask and did not, and hiding them would let a scenario report on half of itself.
     *
     * <p>A kind rather than a sentence because a reader deciding what to show must not have to match on
     * the wording of a message somebody will one day rephrase.
     */
    public enum Reason {

        /** Not skipped. */
        ASKED,

        /** This caller's session is on the other arm, so the probe refuses it. Permanent and expected. */
        WRONG_ARM,

        /** The run supplied no value for a parameter the probe takes. Worth saying every time. */
        NO_VALUE,

        /** The slot holds no live session. A run refuses before this can reach a result. */
        NO_SESSION,

        /**
         * A leak question about an event whose whole organisation the caller holds: only another organisation's
         * bookings could leak there, and on a large event the count outlasts the read timeout (attendances of
         * 1898, 2026-12-17).
         */
        HOLDS_THE_EVENT
    }

    /**
     * One probe, asked as one caller — or not asked, and why.
     *
     * @param caller   the slot to ask as, or null for a probe that must be asked with NO session
     * @param baseline whether this step's count is the unscoped baseline the others compare against
     * @param reason   {@link Reason#ASKED} when it will be asked
     * @param skip     why this will not be asked, in words, or null when it will
     */
    public record Step(Probe probe, String caller, boolean baseline, Reason reason, String skip) {

        public boolean skipped() {
            return reason != Reason.ASKED;
        }

        /**
         * Whether this is the catalogue's own shape rather than anything about this run.
         *
         * <p>A skipped BASELINE is never that, however structural the reason. The baseline is what every
         * other caller's count is judged against, so a baseline step that does not run means the probe
         * cannot be judged AT ALL — and the derived scenarios take one back-office slot as the baseline
         * for both arms, so every front-office probe in them loses its baseline to an arm mismatch. Hidden
         * as noise, that turned "the regression suite: all of these are supposed to pass" into a report
         * that silently asserted nothing about the front-office arm and still exited zero.
         */
        public boolean structural() {
            return reason == Reason.WRONG_ARM && !baseline;
        }

        /** How this step names its caller in a report, where "nobody" is a real answer. */
        public String callerLabel() {
            return caller == null ? "no session" : caller;
        }
    }

    private ScenarioPlan() {
    }

    /**
     * The steps a scenario would take, in the order it would take them.
     *
     * <p>The baseline comes FIRST for each probe, because the other callers' verdicts compare against
     * its count and a comparison cannot be made against a measurement that has not happened yet.
     *
     * @param armBySlot what each signed-in slot's session actually holds — the arm comes from the
     *                  token, not from the slot's name, so a slot called {@code fo} holding a
     *                  back-office session is caught here rather than producing a refusal mid-run
     * @param parameters the values supplied for this run, by parameter name
     */
    public static List<Step> of(Scenario scenario, Map<String, Audience> armBySlot,
                                Map<String, Object> parameters) {
        List<Step> steps = new ArrayList<>();
        if (scenario == null)
            return steps;
        Map<String, Audience> arms = armBySlot == null ? Map.of() : armBySlot;
        Map<String, Object> values = parameters == null ? Map.of() : parameters;
        for (Probe probe : scenario.probes()) {
            String missing = missingParameter(probe, values);
            if (probe.anonymous()) {
                // Asked with no session whatever slots the scenario names, so it takes exactly one step
                // and the baseline does not apply: there is no scoped/unscoped pair to compare.
                steps.add(new Step(probe, null, false,
                                   missing == null ? Reason.ASKED : Reason.NO_VALUE, missing));
                continue;
            }
            for (String slot : orderedCallers(scenario)) {
                boolean baseline = slot.equals(scenario.baselineSlot());
                if (missing != null) {
                    steps.add(new Step(probe, slot, baseline, Reason.NO_VALUE, missing));
                    continue;
                }
                Audience arm = arms.get(slot);
                if (arm == null) {
                    steps.add(new Step(probe, slot, baseline, Reason.NO_SESSION,
                        "slot '" + slot + "' holds no live session"));
                    continue;
                }
                if (!baseline && asksOnlyForALeak(probe) && holdsTheWholeOrganisation(scenario, slot)
                    && Boolean.TRUE.equals(ScenarioRunner.reachable(scenario, probe, slot, values))) {
                    steps.add(new Step(probe, slot, false, Reason.HOLDS_THE_EVENT,
                        "this caller holds the event's whole organisation, so the only rows it could leak under the"
                        + " event's sessions are another organisation's bookings (1 attendance in 298,968 since"
                        + " 2025 on staging): the callers that do not hold it answer this one"));
                    continue;
                }
                String wrongArm = probe.audienceRefusal(arm);
                steps.add(new Step(probe, slot, baseline,
                                   wrongArm == null ? Reason.ASKED : Reason.WRONG_ARM, wrongArm));
            }
        }
        return steps;
    }

    /**
     * An organisation grant, not an event grant. A session of event X can carry a booking of another event (32,886
     * of 298,968 attendances since 2025 on staging, 2026-12-20): for a caller granted X alone those are the leak
     * to count, so the step is asked. For a caller granted X's organisation they are its own, all but one.
     */
    private static boolean holdsTheWholeOrganisation(Scenario scenario, String slot) {
        RehearsalMatrix.Caller caller = scenario.expectedCaller(slot);
        return caller != null && !caller.unrestricted() && caller.grant().startsWith("organisation grant");
    }

    private static boolean asksOnlyForALeak(Probe probe) {
        return probe.invariants().equals(List.of(Invariant.NOTHING_OUTSIDE_MY_GRANTS));
    }

    /** The scenario's callers with the baseline moved to the front — see {@link #of}. */
    private static List<String> orderedCallers(Scenario scenario) {
        String baseline = scenario.baselineSlot();
        if (baseline == null || scenario.callerSlots().isEmpty())
            return scenario.callerSlots();
        List<String> ordered = new ArrayList<>();
        ordered.add(baseline);
        for (String slot : scenario.callerSlots())
            if (!slot.equals(baseline))
                ordered.add(slot);
        return ordered;
    }

    /**
     * Why this probe cannot be asked for want of a value, or null when it can.
     *
     * <p>A probe is a question, and the event it is asked about belongs to the run — so a scenario over
     * the chat roots is three skips rather than three failures when nobody said which event.
     */
    private static String missingParameter(Probe probe, Map<String, Object> values) {
        for (String parameter : probe.parameters()) {
            // A parameter the CATALOGUE binds is not the run's to supply -- and supplying one is refused
            // rather than ignored, because the one fixed value in the catalogue is a made-up capability
            // token and the mistake worth stopping is somebody helpfully passing a real one.
            if (probe.isFixed(parameter)) {
                if (values.containsKey(parameter))
                    return probe.fixedParameterRefusal(parameter);
                continue;
            }
            if (!values.containsKey(parameter))
                return "no value was given for <" + parameter + ">";
        }
        return null;
    }

    /** How many steps will actually ask something. */
    public static long askable(List<Step> steps) {
        return steps.stream().filter(step -> !step.skipped()).count();
    }

    /** How many are skipped because the catalogue says so, rather than because of this run. */
    public static long structural(List<Step> steps) {
        return steps.stream().filter(Step::structural).count();
    }
}
