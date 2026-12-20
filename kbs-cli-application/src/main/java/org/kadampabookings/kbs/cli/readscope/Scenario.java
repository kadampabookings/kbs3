package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.SessionCache;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A named set of probes, the callers to ask them as, and whether the answers are counted or explained.
 *
 * <h3>Why the kind belongs to the scenario and not to the run</h3>
 *
 * <p>A flag on the command line was the obvious shape and is the wrong one. The COUNTS are identical
 * either way — an analysis runs the statement as its second step, so {@code NEVER_WIDER},
 * {@code OWN_ROWS_ONLY} and the rest evaluate the same however it was invoked. What an analysis adds is a
 * second class of assertion: that the SQL carries the scope predicate, that the plan holds no sequential
 * scan over a 300,000-row table, that the database's own execution time is inside a budget, that the
 * server saw the caller this run intended.
 *
 * <p>Those cannot be evaluated from a count. So a scenario holding them, run without plans, would check
 * less than it claims — and silently, which is the failure {@link Invariant} already names: a verdict
 * that was not evaluated is MARKED, never blank, because "silence is the failure this arc was misled by".
 * A switch would manufacture exactly that silence by design, on every run. Declaring the kind means a
 * scenario's assertions are always evaluable, and the runner's preconditions are known before it starts.
 *
 * <h3>The two kinds are not symmetric</h3>
 *
 * <p>{@link Kind#ANALYZE} is a SUPERSET: it performs the read, so it may carry count assertions as well.
 * It is not "counts here, plans there" — it is "this one also needs the SQL". The administrator slot
 * falls out of the kind rather than being declared beside it, which is one fewer pair to drift: the plan
 * of a scoped read contains the scope, so it is only ever handed to somebody entitled to read it.
 *
 * <h3>Which caller runs which probe</h3>
 *
 * <p>Every probe is asked as every slot whose arm accepts it — {@link Probe#audienceRefusal} decides,
 * and a probe skipped for a caller is REPORTED as skipped rather than passed over. An anonymous probe is
 * asked with no session at all, whatever slots are named, which is why a scenario made only of them
 * needs no slots.
 *
 * @param probes      in the order they should be asked; a probe may not appear twice
 * @param callerSlots the cache slots to ask as, empty only when every probe is anonymous
 * @param baselineSlot the caller whose count is the UNSCOPED baseline, or null when this scenario has
 *                     none. Four of the seven relations compare against one — {@code NEVER_WIDER},
 *                     {@code EQUAL_WHERE_GRANTED}, {@code OWN_ROWS_ONLY},
 *                     {@code UNCHANGED_FOR_EVERY_CALLER} — and without it each answers "no unscoped
 *                     baseline has been recorded", which is a true statement and not a pass. Named
 *                     rather than guessed: the runner cannot tell which of several callers is the
 *                     unscoped one, and taking the largest count would assume the very thing the
 *                     comparison exists to test.
 * @param adminSlot   who arms and collects a plan — required by {@link Kind#ANALYZE}, refused otherwise
 * @param expectedCallers which {@link RehearsalMatrix} identity each slot must hold, by slot name, or empty when
 *                     the scenario does not care who is in them. A slot's name is whatever somebody typed at
 *                     sign-in; once a run named "one organisation" was a platform super administrator, and every
 *                     relation agreed with it. Naming the identity lets the runner refuse the wrong person before
 *                     asking anything, and tells it which events that person's grants reach.
 *
 * @author Claude Code
 */
public record Scenario(String name,
                       String summary,
                       Kind kind,
                       List<Probe> probes,
                       List<String> callerSlots,
                       String baselineSlot,
                       String adminSlot,
                       Map<String, String> expectedCallers) {

    /** A scenario that does not say who its slots must hold, which is all of them but one. */
    public Scenario(String name, String summary, Kind kind, List<Probe> probes, List<String> callerSlots,
                    String baselineSlot, String adminSlot) {
        this(name, summary, kind, probes, callerSlots, baselineSlot, adminSlot, Map.of());
    }

    /** Whether a scenario measures answers, or explains how the server produced them. */
    public enum Kind {

        /** Ask each probe and judge the counts. Cheap enough to run on every change. */
        RUN("run", "counts the answers"),

        /**
         * Ask each probe through the analyser: the same read, plus the SQL it became, the plan and the
         * time it took.
         *
         * <p>Three steps on one connection per probe, with an arm that expires in a minute — so a
         * thirteen-probe scenario over three callers is upwards of thirty analyses. Worth it for what it
         * shows, and not something to run on every change.
         */
        ANALYZE("analyze", "counts them, and explains how the server answered");

        private final String label;
        private final String meaning;

        Kind(String label, String meaning) {
            this.label = label;
            this.meaning = meaning;
        }

        public String label() {
            return label;
        }

        public String meaning() {
            return meaning;
        }
    }

    public Scenario {
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("A scenario needs a name");
        if (summary == null || summary.isBlank())
            throw new IllegalArgumentException("Scenario '" + name + "' needs a summary somebody can read");
        if (kind == null)
            throw new IllegalArgumentException("Scenario '" + name + "' must say whether it runs or analyses");
        probes = probes == null ? List.of() : List.copyOf(probes);
        callerSlots = callerSlots == null ? List.of() : List.copyOf(callerSlots);
        // NOT refused when empty, which the first draft did and which would have broken on the best day
        // this project ever has: the coverage slices are DERIVED, so "known-gaps" empties the moment the
        // last gap is closed, and a catalogue that refused to load then would be punishing the outcome
        // the whole arc is for. An empty scenario is a true statement -- nothing carries that coverage --
        // and the runner says so rather than reporting a pass over nothing.
        // A probe listed twice is measured twice and reported twice, which is a copy-paste rather than an
        // intention -- and the second verdict would silently agree with the first, so nothing would show.
        if (probes.size() != probes.stream().map(Probe::name).distinct().count())
            throw new IllegalArgumentException("Scenario '" + name + "' lists a probe twice");
        // An anonymous probe is asked with NO session, so a scenario made only of them needs no slots.
        // One that asks anything else and names nobody would measure nothing and say it passed.
        boolean everyProbeAnonymous = probes.stream().allMatch(Probe::anonymous);
        if (callerSlots.isEmpty() && !everyProbeAnonymous)
            throw new IllegalArgumentException("Scenario '" + name + "' names no caller, and not every"
                                               + " probe in it is anonymous");
        for (String slot : callerSlots)
            requireUsableSlot(name, slot, "caller");
        if (baselineSlot != null) {
            requireUsableSlot(name, baselineSlot, "baseline");
            // The baseline is measured like any other caller and compared against, so it has to be one
            // of them. A baseline nobody asks would compare every count against nothing.
            if (!callerSlots.contains(baselineSlot))
                throw new IllegalArgumentException("Scenario '" + name + "' names '" + baselineSlot
                    + "' as its baseline but never asks as it");
        }
        // The administrator is REQUIRED by one kind and REFUSED by the other, rather than being optional
        // in both: an unused admin slot on a counting scenario is a reader's question with no answer, and
        // a missing one on an analysing scenario is a failure on the first probe instead of before any.
        if (kind == Kind.ANALYZE) {
            if (adminSlot == null || adminSlot.isBlank())
                throw new IllegalArgumentException("Scenario '" + name + "' analyses, so it needs an"
                    + " administrator slot: the plan of a scoped read contains the scope.");
            requireUsableSlot(name, adminSlot, "administrator");
        } else if (adminSlot != null) {
            throw new IllegalArgumentException("Scenario '" + name + "' only counts, so an administrator"
                + " slot would never be used. Remove it, or make the scenario analyse.");
        }
        // Copied into a map that keeps its order, because it is printed.
        expectedCallers = expectedCallers == null ? Map.of()
                          : Collections.unmodifiableMap(new LinkedHashMap<>(expectedCallers));
        for (Map.Entry<String, String> expected : expectedCallers.entrySet()) {
            if (!callerSlots.contains(expected.getKey()))
                throw new IllegalArgumentException("Scenario '" + name + "' says who '" + expected.getKey()
                    + "' must be but never asks as it");
            if (RehearsalMatrix.caller(expected.getValue()) == null)
                throw new IllegalArgumentException("Scenario '" + name + "' expects '" + expected.getValue()
                    + "' in '" + expected.getKey() + "', which is not one of: " + RehearsalMatrix.labels());
        }
    }

    /** Who this slot must hold, or null when the scenario does not say. */
    public RehearsalMatrix.Caller expectedCaller(String slot) {
        return slot == null ? null : RehearsalMatrix.caller(expectedCallers.get(slot));
    }

    private static void requireUsableSlot(String scenario, String slot, String role) {
        String problem = SessionCache.slotNameProblem(slot);
        if (problem != null)
            throw new IllegalArgumentException("Scenario '" + scenario + "' names a " + role
                                               + " slot that cannot exist: " + problem);
    }

    /** Whether this scenario needs the analyser, and therefore an administrator and a great deal longer. */
    public boolean analyses() {
        return kind == Kind.ANALYZE;
    }

    /** Whether comparisons can be judged at all, or will every one of them answer "no baseline". */
    public boolean hasBaseline() {
        return baselineSlot != null;
    }

    /**
     * Whether anything this scenario asks is judged by comparison with an unrestricted caller's answer.
     *
     * <p>Asked so that "a scenario with callers names a baseline" can be the rule it was meant to be
     * rather than a blanket one. It was written when every relation here compared counts, and the
     * deny-list scenario is the first with callers and nothing to compare: a refusal carries no count, and
     * neither of its two relations ever looks at a baseline. Naming one anyway would mean requiring a
     * super-administrator sign-in to record a number nothing reads.
     */
    public boolean needsUnscopedBaseline() {
        return probes.stream().flatMap(probe -> probe.invariants().stream())
                     .anyMatch(Invariant::needsUnscopedBaseline);
    }

    /**
     * Every slot this scenario needs signed in before it can start — callers and administrator alike.
     *
     * <p>Empty for a scenario asked with no session, which is why {@link ScenarioRunner} cannot take a
     * server from it and has to be given one.
     */
    public List<String> requiredSlots() {
        if (adminSlot == null)
            return callerSlots;
        List<String> all = new java.util.ArrayList<>(callerSlots);
        if (!all.contains(adminSlot))
            all.add(adminSlot);
        return List.copyOf(all);
    }

    /** One line for a listing. */
    public String describe() {
        return name + "  [" + kind.label() + "]"
               + (callerSlots.isEmpty() ? "  (no session)" : "  as " + String.join(", ", callerSlots))
               + (baselineSlot == null ? "" : "  (baseline " + baselineSlot + ")")
               + (adminSlot == null ? "" : "  (arming as " + adminSlot + ")")
               + expectedCallers.keySet().stream()
                     .map(slot -> "\n    " + slot + " must be person " + expectedCaller(slot).personId()
                                  + " (" + expectedCaller(slot).grant() + ")")
                     .collect(Collectors.joining())
               + "\n    " + summary
               + "\n    " + probes.size() + " probe" + (probes.size() == 1 ? "" : "s") + ": "
               + namedProbes();
    }

    /**
     * The probe names, or the first few and a count.
     *
     * <p>A curated scenario holds up to seventeen and listing them all is the point — a reader checks that
     * the slice holds what they expect. A generated one holds 139, and a single line of them is a wall
     * nobody reads that pushes the rest of the output off the screen. The plan below it names every step
     * anyway, so nothing is hidden by the cap.
     */
    private String namedProbes() {
        List<String> names = probes.stream().map(Probe::name).toList();
        if (names.size() <= NAMED_IN_FULL)
            return String.join(", ", names);
        return String.join(", ", names.subList(0, NAMED_IN_FULL))
               + " … and " + (names.size() - NAMED_IN_FULL) + " more";
    }

    /** Above this many, a scenario is summarised rather than listed. */
    private static final int NAMED_IN_FULL = 20;
}
