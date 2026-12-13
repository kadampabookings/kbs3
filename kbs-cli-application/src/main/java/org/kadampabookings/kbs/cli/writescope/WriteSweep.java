package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainModel;
import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;

import dev.webfx.stack.orm.domainmodel.DomainField;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    public record Step(String entity, Verb verb, Target target, String column, Expect expect) {

        /** The four-component form every earlier caller used: a step that expects nothing in particular. */
        public Step(String entity, Verb verb, Target target, String column) {
            this(entity, verb, target, column, Expect.EITHER);
        }

        /**
         * What the operator believes the answer should be.
         *
         * <p>Most of a sweep has no expectation: it is asking an open question, and ALLOWED is an
         * answer rather than a failure. A step built from a DECLARATION is different — the deny list
         * says this write is impossible, so an allow is not a result, it is the declaration being
         * wrong about the running server. Carrying the expectation on the step is what lets the report
         * say which it was without the reader holding the deny list in their head.
         *
         * <p>EITHER never makes a finding. A sweep that marked unexpected-looking allows on its own
         * judgement would be guessing, and a guess in this report would be read as a measurement.
         */
        public enum Expect { EITHER, REFUSED }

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
         * office, and {@code device_login} -- are booleans, and {@code ClientWriteSecrets} leaves
         * {@code backoffice} undenied deliberately, because the super-admin toggle writes it under its
         * own rule in ProtectedEntityWritesJob (ManageBackofficeAccess). So the columns that decide
         * anything were the ones no probe could ask about.
         *
         * <p>This passage also said that rule was "still observe-only" and so recorded rather than
         * refused, quoting a sentence the server had since rewritten: it has been enforced since
         * FrontendAccount joined ENFORCED_ENTITIES on 2026-10-23. The flag probe is what settled it --
         * on staging 2026-12-13 a back-office caller who is not a super administrator was refused on
         * {@code backoffice}, and a super administrator was allowed.
         */
        public enum Target { COLUMN, FLAG, NAMED }

        /** The ordinary probe, which is what every caller that does not say otherwise means. */
        public Step(String entity, Verb verb) { this(entity, verb, Target.COLUMN, null); }

        /** Whether this step's answer contradicts what the operator was told to expect. */
        public boolean contradicts(Outcome outcome) {
            return expect == Expect.REFUSED && outcome == Outcome.ALLOWED;
        }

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
            if (target == Target.NAMED)
                return verb + " " + entity + (column == null ? "" : "." + column);
            if (target != Target.FLAG)
                return verb + " " + entity;
            return verb + " " + entity + (column == null ? "" : "." + column) + " (flag)";
        }
    }

    /** A step's outcome: either a verdict from the server, or a reason the question was not put. */
    public record Answer(Step step, WriteVerdict verdict, String note, Outcome unasked) {

        /** A step that was asked, or one not asked for want of a row — the ordinary two cases. */
        public Answer(Step step, WriteVerdict verdict, String note) {
            this(step, verdict, note, Outcome.NO_ROW);
        }

        /**
         * A step no probe could be built for, which is NOT the same as a row this caller cannot see.
         *
         * <p>Both end with no verdict, and the summary counted them together: a run of the deny plan
         * reported "no_row 11" when 7 of the 11 had a row and no value this tool would write into it.
         * The per-step lines said so; the one line a reader quotes did not.
         */
        public static Answer notProbed(Step step, String why) {
            return new Answer(step, null, why, Outcome.NO_PROBE);
        }

        public Outcome outcome() {
            if (verdict == null)
                return unasked == null ? Outcome.NO_ROW : unasked;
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
    public enum Outcome { ALLOWED, REFUSED, NO_ROW, NO_PROBE, NOT_ASKED, UNKNOWN, COMMITTED, TOOL_FAILURE }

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

    /**
     * One step, writing one named column — the question "is THIS column actually refused?".
     *
     * <p>The expectation comes from the declaration, not from the operator: a column the deny list
     * names is expected to be refused, and one it does not name is an open question. So a run of this
     * against a denied column is a test of the server, and a run against any other column is a
     * measurement — without the operator having to say which they are doing.
     *
     * @param spec {@code Class.field}, the field in either spelling
     */
    public static List<Step> columnPlan(List<DomainClass> classes, String spec) {
        int dot = spec == null ? -1 : spec.lastIndexOf('.');
        if (dot <= 0 || dot == spec.length() - 1)
            return List.of();
        String entity = spec.substring(0, dot), column = spec.substring(dot + 1);
        for (DomainClass domainClass : classes == null ? List.<DomainClass>of() : classes)
            if (entity.equals(domainClass.getName()))
                return List.of(namedStep(domainClass, column));
        // A class the model does not have still makes a step: the runner reports it as one it could
        // not build, naming the class, which is a better answer than an empty plan and no reason.
        return List.of(new Step(entity, Verb.UPDATE, Step.Target.NAMED, column, Step.Expect.EITHER));
    }

    /**
     * A step naming one column, expecting what the DECLARATION says to expect.
     *
     * <p>The operator does not state the expectation and cannot get it wrong: a column the deny list
     * names is expected to be refused, any other column is an open question. So the same command is a
     * test of the server on a denied column and a measurement on an open one, and the report says
     * which it was.
     */
    public static Step namedStep(DomainClass domainClass, String column) {
        return new Step(domainClass.getName(), Verb.UPDATE, Step.Target.NAMED, column,
                        expectationFor(domainClass, column));
    }

    /**
     * Every write the deny list says is impossible, as steps that expect to be refused.
     *
     * <p>This turns the mirror into a live test. {@code scripts/checks/write-secrets-declare} already
     * proves the mirror matches what {@code declare()} populates — that the tool and the server agree
     * about what is WRITTEN DOWN. Nothing proved that the server then acts on it. These steps are that
     * second question, and every one of them is a step whose allow would be a finding.
     *
     * <p>A denied TABLE gets all three verbs, since the deny is on the table and each verb reaches it
     * by a different path. A denied COLUMN gets an update, which is the only verb that names a column:
     * an insert is refused or allowed as a row, and a delete names no column at all.
     */
    public static List<Step> deniedPlan(List<DomainClass> classes) {
        List<Step> steps = new ArrayList<>();
        for (DomainClass domainClass : classes == null ? List.<DomainClass>of() : classes) {
            String table = domainClass.getSqlTableName();
            if (table == null)
                continue;
            if (WriteColumnRules.deniedTables().contains(table)) {
                for (Verb verb : Verb.values())
                    steps.add(new Step(domainClass.getName(), verb, Step.Target.COLUMN, null,
                                       Step.Expect.REFUSED));
                continue;   // Every column of it is denied with it; asking again measures nothing.
            }
            for (DomainField field : domainClass.getFields()) {
                if (field == null || field.getSqlColumnName() == null)
                    continue;
                if (WriteColumnRules.of(table, field.getSqlColumnName()).rule() != WriteColumnRules.Rule.NONE)
                    steps.add(new Step(domainClass.getName(), Verb.UPDATE, Step.Target.NAMED,
                                       field.getName(), Step.Expect.REFUSED));
            }
        }
        return steps;
    }

    /**
     * Every column of one class, as steps expecting refusal — except the ones named as allowed.
     *
     * <p>Written for the account question: FrontendAccount is the table where an allow-list is the
     * rule rather than a deny-list, so the interesting sweep is the complement. Naming the allowed
     * columns rather than inferring them keeps the tool honest: the allow-list lives in a server rule
     * this tool cannot read, so the operator states it and the report records what they stated.
     *
     * @param allowed columns the operator says should be writable, in the model's spelling
     */
    public static List<Step> columnsOfPlan(DomainClass domainClass, Set<String> allowed) {
        List<Step> steps = new ArrayList<>();
        if (domainClass == null)
            return steps;
        for (DomainField field : domainClass.getFields()) {
            if (field == null || field.getSqlColumnName() == null || !field.isPersistent())
                continue;
            // NOT the id. Every probe matches its row on the id, so a step setting the id would be
            // asking the server to move a row onto a value its own where clause then no longer finds:
            // whatever came back would be a fact about that incoherence, not about the write rule.
            if ("id".equals(field.getName()) || "id".equals(field.getSqlColumnName()))
                continue;
            if (allowed != null && allowed.contains(field.getName()))
                continue;
            steps.add(new Step(domainClass.getName(), Verb.UPDATE, Step.Target.NAMED, field.getName(),
                               Step.Expect.REFUSED));
        }
        return steps;
    }

    /**
     * What the declaration says to expect of a write to this column, under either spelling.
     *
     * <p>Either spelling, because a deny keyed on one name that a client slips past by sending the
     * other is exactly the bypass these probes look for — so the EXPECTATION has to recognise both,
     * or probing the database spelling of a denied column would be scored as an open question and its
     * allow would not be a finding.
     */
    private static Step.Expect expectationFor(DomainClass domainClass, String column) {
        String table = domainClass == null ? null : domainClass.getSqlTableName();
        if (table == null || column == null)
            return Step.Expect.EITHER;
        if (WriteColumnRules.deniedTables().contains(table))
            return Step.Expect.REFUSED;
        for (DomainField field : domainClass.getFields())
            if (field != null && field.getSqlColumnName() != null
                && (column.equals(field.getName()) || column.equals(field.getSqlColumnName())))
                return WriteColumnRules.of(table, field.getSqlColumnName()).rule() == WriteColumnRules.Rule.NONE
                     ? Step.Expect.EITHER : Step.Expect.REFUSED;
        return Step.Expect.EITHER;
    }

    /**
     * Whether this class may supply the ALLOWED half of a mixed batch.
     *
     * <p>The same list the self-test prefers, used here as a rule rather than a preference, and for
     * the same reason it was written: these hold no names, no contact details and no notes. The
     * allowed half writes marker text into a real row, and although the batch is rolled back like
     * every other probe, there is no reason for that text to land in a person's row — the guard
     * judges each statement on its own, so pairing with a reference table measures exactly what
     * pairing with {@code Person} would.
     *
     * <p>One list, not two. A second list of "tables that hold people" would drift from this one, and
     * the drift would be invisible until a probe wrote where it should not have.
     */
    public static boolean mayPairInMixedBatch(String entity) {
        return entity != null && SELF_TEST_PREFERENCE.contains(entity);
    }

    /** The class a mixed batch pairs with when the operator names none. */
    public static String defaultMixedPartner() {
        return SELF_TEST_PREFERENCE.get(0);
    }

    /** The steps whose answer contradicts what they expected — the findings of a run. */
    public static List<Answer> findings(List<Answer> answers) {
        List<Answer> found = new ArrayList<>();
        if (answers != null)
            for (Answer answer : answers)
                if (answer != null && answer.step() != null && answer.step().contradicts(answer.outcome()))
                    found.add(answer);
        return found;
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
