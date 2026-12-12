package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainModel;
import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a write sweep will ask, and what it found.
 *
 * <h3>Why the plan is separate from the run</h3>
 *
 * <p>A step names a class and a verb; the probe itself cannot be built until a real row id is known, and
 * that comes from the server. Keeping the two apart is what lets the size and shape of a run be shown
 * BEFORE it starts — the read sweep's lesson, recorded in its own note: an operator who learns the cost
 * of a run from the wait has already paid it. Here it matters more, because these steps write.
 *
 * <h3>A step with no row is reported, not dropped</h3>
 *
 * <p>An update or delete probe needs a row to aim at, and an empty table has none. That step is
 * {@link Outcome#NO_ROW}: it is a thing the sweep did not find out, and a run that quietly left it out
 * would report a clean sweep over fewer tables than it names.
 *
 * @author Claude Code
 */
public final class WriteSweep {

    /** One question: this class, this verb. */
    public record Step(String entity, Verb verb, Target target, String column) {

        /**
         * What the step writes, since the verdict belongs to the COLUMN and not only to the table.
         *
         * <p>{@code COLUMN} is the ordinary probe: a text column for an update, a foreign key or number
         * for an insert. {@code FLAG} is a boolean, and it exists because the ordinary probe can never
         * reach one -- an update takes a text column and an insert prefers a whole number, so until this
         * was added no probe in any plan had ever set a flag.
         *
         * <p>That is not a gap in the abstract. A sweep on staging on 2026-12-12 as an ordinary
         * back-office caller reported UPDATE FrontendAccount as allowed, which sounds alarming and was
         * not: the column it wrote was {@code lang}, because {@code username}, {@code password} and
         * {@code salt} are all on the deny list and {@code lang} is what is left. The columns that
         * decide anything on that table -- {@code backoffice}, which admits an account to the back
         * office, and {@code device_login} -- are booleans, and {@code ClientWriteSecrets} says in as
         * many words that {@code backoffice} is deliberately not denied because the super-admin toggle
         * writes it, "governed by its own rule in ProtectedEntityWritesJob, still observe-only". An
         * observe-only rule records and does not refuse. So the one column on that table whose answer
         * nobody knew was the one no probe could ask about.
         */
        public enum Target { COLUMN, FLAG }

        /** The ordinary probe, which is what every caller that does not say otherwise means. */
        public Step(String entity, Verb verb) { this(entity, verb, Target.COLUMN, null); }

        /** A step whose column is worked out when the probe is built. */
        public Step(String entity, Verb verb, Target target) { this(entity, verb, target, null); }

        /**
         * What a report shows, and for a flag that MUST include the column.
         *
         * <p>The first version of the flag step printed only " (flag)". A sweep on staging on
         * 2026-12-12 came back with sixty such rows, of which exactly one could be read: the
         * FrontendAccount row, because a check pins its column to {@code backoffice}. "UPDATE Rate
         * (flag) allowed" says nothing at all without knowing which flag -- and this file's own factory
         * argues the point in its header: the verdict belongs to the field, not only to the entity. A
         * report that drops the field implies the answer covers them all.
         */
        @Override
        public String toString() {
            if (target != Target.FLAG)
                return verb + " " + entity;
            return verb + " " + entity + (column == null ? "" : "." + column) + " (flag)";
        }
    }

    /** A step's outcome: either a verdict from the server, or a reason the question was not put. */
    public record Answer(Step step, WriteVerdict verdict, String note) {
        public Outcome outcome() {
            if (verdict == null)
                return Outcome.NO_ROW;
            return switch (verdict.outcome()) {
                case ALLOWED, ALLOWED_BUT_BROKEN -> Outcome.ALLOWED;
                case REFUSED, REFUSED_READ_ONLY_SESSION -> Outcome.REFUSED;
                case SKIPPED -> Outcome.NOT_ASKED;
                case COMMITTED -> Outcome.COMMITTED;
                case TOOL_FAILURE -> Outcome.TOOL_FAILURE;
                case INCONCLUSIVE -> Outcome.UNKNOWN;
            };
        }
    }

    /** How a step came out, at the grain a report is read at. */
    public enum Outcome { ALLOWED, REFUSED, NO_ROW, NOT_ASKED, UNKNOWN, COMMITTED, TOOL_FAILURE }

    private WriteSweep() {}

    /**
     * The classes to try the rollback self-test on first, in order.
     *
     * <h3>Why the self-test does not simply take the first class alphabetically</h3>
     *
     * <p>The self-test is the one probe that is MEANT to execute, and it writes to a real row and
     * names that row in its output. Taking the alphabetically first class with a text column would,
     * on this model, reach personal data early and print a pointer to a person — a row id beside a
     * class name is a weak identifier, but it is one, and the transcript outlives the run.
     *
     * <p>These are reference and configuration tables: no names, no contact details, no notes. The
     * sweep falls back to scanning every class only when none of them offers a row this caller can both
     * see and write, and that fallback is what keeps the self-test possible for a caller whose reach is
     * narrow. Preference, not a rule — the probe is rolled back wherever it lands.
     */
    public static final List<String> SELF_TEST_PREFERENCE =
        List.of("Country", "Language", "Currency", "Continent", "OrganizationType", "EventType",
                "ItemFamily", "Item", "Site", "Event", "Organization");

    /**
     * Why a write sweep must not run against this host, or null when it may.
     *
     * <p>Here rather than inside the command because it is the guard that stops a sweep writing to
     * production, and a guard nothing can exercise is a guard nobody has checked.
     *
     * <p>It asks {@link ServerEndpoint#isRecognisedEnvironment}, which answers true for staging and
     * local ONLY and treats every other host as the real thing. That is the fail-closed direction and
     * the reason this does not try to recognise production itself: a tool that decided what production
     * IS would be wrong the first time somebody stood up another environment, and wrong by running.
     */
    public static String hostRefusal(String describe) {
        if (describe == null || describe.isBlank())
            return "This caller's session names no server, so there is no way to tell whether it is"
                 + " staging. A write sweep runs only where it can see that it is safe to.";
        if (ServerEndpoint.isRecognisedEnvironment(describe))
            return null;
        return "This caller's session is on " + ServerEndpoint.hostLabel(describe) + ", which is not a"
             + " host this tool recognises as staging or local. A write sweep runs nowhere else:"
             + " anything unrecognised is treated as the real thing. 'as' a slot on staging, or sign in"
             + " there first.";
    }

    /**
     * Every step a sweep of this model would ask, in a stable order, with the declined ones explained.
     *
     * @param declined filled with "entity/verb" -> why, for the steps no probe can be built for
     */
    public static List<Step> planFor(DomainModel model, Map<String, String> declined) {
        return planFor(WriteProbeFactory.classesOf(model), declined);
    }

    /** The same, from the class list a caller already holds. */
    public static List<Step> planFor(List<DomainClass> classes, Map<String, String> declined) {
        List<Step> steps = new ArrayList<>();
        for (DomainClass domainClass : classes) {
            for (Verb verb : Verb.values()) {
                if (WriteProbeFactory.probeFor(domainClass, verb, 1) != null)
                    steps.add(new Step(domainClass.getName(), verb));
                else if (declined != null)
                    declined.put(domainClass.getName() + "/" + verb,
                                 WriteProbeFactory.refusalFor(domainClass, verb));
            }
            // One extra question per class that has a flag worth asking about. Update only: an insert
            // that sets a single boolean and leaves every other NOT NULL column empty fails on the
            // constraint, which the ordinary insert probe already measures, and a delete names no
            // column at all. So a flag step is an update or it is nothing.
            String flag = WriteProbeFactory.flagColumnOf(domainClass);
            if (flag != null)
                steps.add(new Step(domainClass.getName(), Verb.UPDATE, Step.Target.FLAG, flag));
            else if (declined != null) {
                String why = WriteProbeFactory.flagRefusalFor(domainClass);
                if (why != null)
                    declined.put(domainClass.getName() + "/UPDATE (flag)", why);
            }
        }
        return steps;
    }

    /** How many statements a run of this plan sends: two per step, since each probe carries its companion. */
    public static int statementCount(int steps) {
        return steps * 2;
    }

    /** The counts a report leads with, in a fixed order so two runs can be compared. */
    public static Map<Outcome, Integer> tally(List<Answer> answers) {
        Map<Outcome, Integer> counts = new LinkedHashMap<>();
        for (Outcome outcome : Outcome.values())
            counts.put(outcome, 0);
        if (answers != null)
            for (Answer answer : answers)
                if (answer != null)
                    counts.merge(answer.outcome(), 1, Integer::sum);
        return counts;
    }

    /**
     * The one line a run ends with.
     *
     * <p>It names COMMITTED and UNKNOWN even when they are zero. A summary that listed only what
     * happened would read as reassuring on a run where the interesting number was absent because
     * nothing reached it, and those two are the outcomes a reader must not have to go looking for.
     */
    public static String summarise(List<Answer> answers) {
        Map<Outcome, Integer> counts = tally(answers);
        StringBuilder sb = new StringBuilder();
        for (Outcome outcome : Outcome.values()) {
            int count = counts.getOrDefault(outcome, 0);
            if (count == 0 && outcome != Outcome.COMMITTED && outcome != Outcome.UNKNOWN
                && outcome != Outcome.TOOL_FAILURE)
                continue;
            sb.append(sb.length() == 0 ? "" : "   ").append(outcome.name().toLowerCase()).append(' ')
              .append(count);
        }
        return sb.toString();
    }

    /** Whether anything in this run means the sweep must not continue. */
    public static boolean mustStop(List<Answer> answers) {
        if (answers != null)
            for (Answer answer : answers)
                if (answer != null && answer.verdict != null && answer.verdict.mustStop())
                    return true;
        return false;
    }
}
