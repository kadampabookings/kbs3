package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.DqlRunner;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
import dev.webfx.stack.db.query.cli.DomainModelDescription.ColumnOfClass;
import org.kadampabookings.kbs.cli.config.AuthorizationPushSink;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Asks a {@link FieldSweep} plan of a server, narrowing every refusal to the column that caused it.
 *
 * <h3>Its own runner, and the reason is one line of {@code ScenarioRunner}</h3>
 *
 * <p>That one reads {@code result.count()} off every answer, which throws when the shape is wrong — and
 * rightly: every invariant in this tool compares numbers and must not be able to compare the wrong ones.
 * A field sweep's statements return no rows and no count at all, so they would fail there as a bug in
 * the tool rather than as the measurement they are. The session handling is shared instead:
 * {@link ScenarioRunner#serverForSlots}, {@link CallerSession} and {@link ReadPolicy#reasonFor} are the
 * same ones every other caller path uses.
 *
 * <h3>Forgetting is not optional</h3>
 *
 * <p>A process that has asked as somebody holds that session in client state, so an anonymous step
 * issued without clearing it is answered AS THAT PERSON while the report says "no session". That is the
 * leak found on 2026-11-28, and it went unnoticed because a plausible answer from the wrong caller looks
 * exactly like one from the right caller.
 *
 * @author Claude Code
 */
public final class FieldSweepRunner {

    /** Told as each statement finishes, so a run of a hundred can be watched rather than waited on. */
    @FunctionalInterface
    public interface Reporter {
        /**
         * @param note what the server or the tool said, when the answer was not a plain yes or no.
         *             Null for a served statement and for a refusal, whose sentence is a constant —
         *             carried only where it is the whole of what the operator needs, which is a
         *             statement that BROKE. A run reporting "3 broke" and nothing else is a run that
         *             tells you to go and reproduce it by hand.
         */
        void finished(String caller, FieldSweep.Step step, FieldSweep.Answer answer, String note,
                      long millis);
    }

    /** Opens a connection to the server the run asks. Supplied by each front end. */
    @FunctionalInterface
    public interface Connector {
        ClientRuntime connect(ServerEndpoint endpoint) throws Exception;
    }

    /** What one column did, for one caller, and whether that is what the declaration says. */
    public record Measured(FieldSweep.Column column, String caller, FieldSweep.Expectation expected,
                           FieldSweep.Answer actual, String finding, String note) {

        public boolean isFinding() {
            return finding != null;
        }
    }

    /**
     * What a whole run produced.
     *
     * @param measured    every column asked about, in plan order
     * @param census      what to record: one entry per class and caller
     * @param staffness   which slots were a verified back office for this run
     * @param statements  how many statements were sent, which is the cost of the run
     * @param narrowed    how many of those were extra asks to narrow a refused batch
     * @param broke       how many failed in a way that says nothing about anybody's read scope.
     *                    COUNTED, not derived: a statement that named a column the database lacks is
     *                    an answer about the MODEL and is left out of this, and it has to be left out
     *                    at the point the statement is judged. Subtracting the absent COLUMNS from the
     *                    broken STATEMENTS afterwards mixes two units -- one missing relation breaks
     *                    one statement and marks all of its columns absent, so the subtraction went
     *                    negative and hid every real failure in the same run behind a clamp at zero.
     * @param notAsked    the columns the plan deliberately left out, each with its reason
     */
    public record Result(List<Measured> measured, Map<String, FieldCensus.Recorded> census,
                         Map<String, Boolean> staffness, int statements, int narrowed, int broke,
                         List<FieldSweep.Skipped> notAsked, long millis) {

        public List<Measured> findings() {
            return measured.stream().filter(Measured::isFinding).toList();
        }

        /**
         * The columns the model names and the database does not have — a finding about the MODEL, and
         * not this tool breaking. A statement that hit one took every column in it down with it, so
         * these are counted per column and the class is named once in the output.
         */
        public List<Measured> absentFromDatabase() {
            return measured.stream()
                .filter(each -> each.actual() == FieldSweep.Answer.BROKE
                                && FieldSweep.namesSomethingTheDatabaseLacks(each.note()))
                .toList();
        }

        /**
         * The statements that broke in a way that says nothing about anybody's read scope.
         *
         * <p>See {@code broke}: this is counted as the statements are judged rather than worked out
         * afterwards, because a statement and a column are not the same unit.
         */
        public int brokeInTheTool() {
            return broke;
        }

        /** Every note a measured column carries that is not a finding — why a refusal was not one. */
        public List<String> notes() {
            return measured.stream()
                .filter(each -> each.note() != null && !each.isFinding()
                                && each.actual() != FieldSweep.Answer.BROKE)
                .map(Measured::note).distinct().toList();
        }

        /**
         * What the staff-only columns said about this server, which is a reading rather than a verdict:
         * their rule is enforced on staging and only watched on production, so both answers are correct
         * somewhere. Empty unless the run asked for them.
         */
        public List<String> enforcementReads() {
            return measured.stream()
                .map(each -> FieldSweep.enforcementRead(each.column(), each.expected(), each.actual()))
                .filter(java.util.Objects::nonNull).distinct().toList();
        }
    }

    private FieldSweepRunner() {
    }

    /**
     * Why this run cannot start, or null when it can.
     *
     * <p>Separate and first, like {@code ScenarioRunner.missingPreconditions}: the answer to "what do I
     * need to sign into" should not cost a connection.
     */
    public static String missingPreconditions(List<String> slots, Path confDirectory,
                                              ServerEndpoint explicitEndpoint, boolean withAnonymous,
                                              long nowMillis) {
        List<String> wanted = slots == null ? List.of() : slots;
        if (wanted.isEmpty() && !withAnonymous)
            return "a field sweep with neither the signed-out caller nor a slot would ask nothing at all";
        if (wanted.isEmpty() && explicitEndpoint == null)
            return "this run asks with no session, so it cannot take a server from one — say which"
                   + " server to ask. There is no default, on purpose: a measurement must say which"
                   + " host it was taken on.";
        SessionCache cache = new SessionCache(confDirectory);
        List<String> absent = new ArrayList<>();
        String server = null;
        for (String slot : wanted) {
            SessionCache.Entry entry = null;
            try {
                entry = cache.load(nowMillis, slot);
            } catch (Exception unreadable) {
                // Unreadable means unavailable, as everywhere else: the message below is the next move.
            }
            if (entry == null) {
                absent.add(slot);
                continue;
            }
            if (server == null)
                server = entry.server();
            else if (!server.equals(entry.server()))
                return "the slots are on different servers (" + server + " and " + entry.server()
                       + "). A sweep measures one server, or it compares nothing.";
        }
        if (!absent.isEmpty())
            return "sign in first — " + String.join(", ", absent)
                   + (absent.size() == 1 ? " holds no live session" : " hold no live session");
        return null;
    }

    /**
     * Runs the plan for each caller in turn.
     *
     * @param model         the model's fields, flattened, in the order to ask them
     * @param readable      per caller, the classes that caller can read at all — the entity sweep's
     *                      answer. A caller absent from the map, or an empty set, asks every class
     * @param slots         the signed-in callers to ask as
     * @param withAnonymous whether to ask with no session as well
     * @param askStaffOnly  whether to ask a non-staff caller about the staff-only columns. Off by
     *                      default, and the default is the careful one: where that rule is only
     *                      watched — production — each such read adds to the count somebody is
     *                      waiting to see stay at zero before enforcing it
     */
    public static Result run(List<ColumnOfClass> model, Map<String, Set<String>> readable,
                             List<String> slots, boolean withAnonymous, boolean askStaffOnly,
                             Path confDirectory, ServerEndpoint explicitEndpoint, Object dataSourceId,
                             long timeoutMillis, Connector connector, Reporter reporter)
        throws Exception {
        long now = System.currentTimeMillis();
        List<String> wanted = slots == null ? List.of() : List.copyOf(slots);
        String problem = missingPreconditions(wanted, confDirectory, explicitEndpoint,
                                              withAnonymous, now);
        if (problem != null)
            throw new IllegalStateException(problem);
        SessionCache cache = new SessionCache(confDirectory);
        Map<String, SessionCache.Entry> sessions = new LinkedHashMap<>();
        for (String slot : wanted) {
            SessionCache.Entry entry = cache.load(now, slot);
            if (entry != null)
                sessions.put(slot, entry);
        }
        ServerEndpoint endpoint =
            ScenarioRunner.serverForSlots(wanted, confDirectory, explicitEndpoint, now);
        if (endpoint == null)
            throw new IllegalStateException("No slot records a server this tool can parse.");

        List<String> callers = new ArrayList<>();
        if (withAnonymous)
            callers.add(null);
        callers.addAll(wanted);

        List<Measured> measured = new ArrayList<>();
        Map<String, FieldCensus.Recorded> census = new LinkedHashMap<>();
        Map<String, Boolean> staffness = new LinkedHashMap<>();
        // One entry per column left out, whichever caller left it out: watched for everybody, staff-only
        // for the callers who are not staff. Keyed so a column skipped for two callers is said once.
        Map<String, FieldSweep.Skipped> notAsked = new LinkedHashMap<>();
        int statements = 0;
        int narrowed = 0;
        int broke = 0;
        long started = System.currentTimeMillis();
        try (ClientRuntime runtime = connector.connect(endpoint)) {
            AuthorizationPushSink.install();
            DqlRunner dql = new DqlRunner(dataSourceId, timeoutMillis);
            for (String caller : callers) {
                boolean staff = becomeCaller(caller, sessions, timeoutMillis);
                String label = caller == null ? FieldCensus.NOBODY : caller;
                staffness.put(label, staff);
                Set<String> canRead = readable == null ? null : readable.get(label);
                for (FieldSweep.Skipped skipped : FieldSweep.skipped(model, staff, askStaffOnly))
                    notAsked.putIfAbsent(skipped.column().toString(), skipped);
                Map<String, List<FieldSweep.Step>> plan =
                    FieldSweep.plan(model, canRead, staff, askStaffOnly);
                for (Map.Entry<String, List<FieldSweep.Step>> each : plan.entrySet()) {
                    Set<String> refused = new TreeSet<>();
                    int asked = 0;
                    for (FieldSweep.Step step : each.getValue()) {
                        asked += step.columns().size();
                        // ONE STEP CAN BECOME SEVERAL. A refused batch says only that something in it
                        // was refused -- the server names the column in ITS log and not to us -- so the
                        // only way down to the column is to ask again, halving.
                        Deque<FieldSweep.Step> pending = new ArrayDeque<>();
                        pending.add(step);
                        boolean first = true;
                        while (!pending.isEmpty()) {
                            FieldSweep.Step asking = pending.poll();
                            long at = System.currentTimeMillis();
                            Asked outcome = ask(dql, asking);
                            FieldSweep.Answer answer = outcome.answer();
                            long millis = System.currentTimeMillis() - at;
                            statements++;
                            if (!first)
                                narrowed++;
                            first = false;
                            if (reporter != null)
                                reporter.finished(label, asking, answer, outcome.note(), millis);
                            if (answer == FieldSweep.Answer.BROKE) {
                                // Counted here and not worked out from the measured columns later: a
                                // 42P01 names no column, so every column of the statement is marked
                                // absent and one broken statement would have cancelled out several.
                                if (!FieldSweep.namesSomethingTheDatabaseLacks(outcome.note()))
                                    broke++;
                                // NOT narrowed by halving: a statement that could not run says nothing
                                // about any column in it, and halving it would ask the same broken
                                // thing twice. But where Postgres NAMED the column it does not have,
                                // that one is the answer and the rest were simply never asked -- so
                                // the rest are asked again without it. The first staging run reported
                                // 68 columns absent where three were, which is a tool reporting its
                                // own blind spot as a finding about the model.
                                String lacked = FieldSweep.columnTheDatabaseLacks(outcome.note());
                                FieldSweep.Column absent = null;
                                for (FieldSweep.Column column : asking.columns())
                                    if (column.column().equals(lacked))
                                        absent = column;
                                if (absent != null) {
                                    measured.add(measure(absent, label, asking.expectation(), answer,
                                                         staff, outcome.note()));
                                    FieldSweep.Step rest = FieldSweep.without(asking, absent);
                                    if (rest != null)
                                        pending.add(rest);
                                    continue;
                                }
                                for (FieldSweep.Column column : asking.columns())
                                    measured.add(measure(column, label, asking.expectation(),
                                                         answer, staff, outcome.note()));
                                continue;
                            }
                            if (answer == FieldSweep.Answer.SERVED) {
                                for (FieldSweep.Column column : asking.columns())
                                    measured.add(measure(column, label, asking.expectation(),
                                                         answer, staff, outcome.note()));
                                continue;
                            }
                            if (!asking.narrowable()) {
                                // One column, or several under ONE declaration — a table denied whole,
                                // where the refusal belongs to the table and so to every column of it.
                                // Narrowing either would send statements to learn nothing, and each
                                // refused statement writes a line into the server's own refusal census.
                                // NO FOLLOW-UP ANY MORE, and its absence is the point. A foreign key
                                // used to be asked bare, which the compiler expands into the target
                                // class's identifier fields, so a refusal could belong to a column
                                // that was never in the statement -- Conversation.document on the
                                // first real run. The answer then was one extra statement naming the
                                // key alone. The answer now is that EVERY statement names a key that
                                // way (FieldSweep.statementFor), because the expansion does not only
                                // move a refusal: it reaches WATCHED and staff-only columns this tool
                                // promises never to read, and on a server that merely watches them
                                // there is no refusal to notice. So a refused key is refused for
                                // itself, and asking twice would only write a second line into the
                                // server's refusal log.
                                for (FieldSweep.Column column : asking.columns()) {
                                    refused.add(column.field());
                                    measured.add(measure(column, label, asking.expectation(), answer,
                                                         staff, outcome.note()));
                                }
                                continue;
                            }
                            pending.addAll(FieldSweep.halve(asking));
                        }
                    }
                    census.put(FieldCensus.keyFor(each.getKey(), label),
                               new FieldCensus.Recorded(asked, refused, started));
                }
            }
        }
        return new Result(List.copyOf(measured), Map.copyOf(census), Map.copyOf(staffness),
                          statements, narrowed, broke, List.copyOf(notAsked.values()),
                          System.currentTimeMillis() - started);
    }

    private static Measured measure(FieldSweep.Column column, String caller,
                                    FieldSweep.Expectation expected, FieldSweep.Answer actual,
                                    boolean staff, String note) {
        return new Measured(column, caller, expected, actual,
                            FieldSweep.findingFor(column, expected, actual, staff), note);
    }

    /** What one statement did, and what was said about it when that was not a plain yes or no. */
    private record Asked(FieldSweep.Answer answer, String note) {
    }

    private static Asked ask(DqlRunner dql, FieldSweep.Step step) {
        return ask(dql, step.dql());
    }

    /** One statement, with a refusal counted as an ANSWER and anything else counted as neither. */
    private static Asked ask(DqlRunner dql, String dql_) {
        try {
            dql.run(dql_, null, null);
            return new Asked(FieldSweep.Answer.SERVED, null);
        } catch (Exception failed) {
            // ONLY A POLICY'S OWN REFUSAL COUNTS, for the reason ScenarioRunner gives at length: a
            // timeout, a dropped bus or a column the database does not have is not the server turning
            // this caller away, and reporting it as one would say a rule held over a read that never ran.
            if (ReadPolicy.reasonFor(failed) != null)
                return new Asked(FieldSweep.Answer.REFUSED, null);
            // AND IT CARRIES WHAT WENT WRONG. A run that says "3 broke" and nothing else sends the
            // operator off to reproduce by hand what the tool was holding in its hand -- which is what
            // the first staging run of this did, over three statements whose cause turned out to be
            // worth knowing.
            return new Asked(FieldSweep.Answer.BROKE, String.valueOf(failed.getMessage()));
        }
    }

    /**
     * Becomes the caller, and says whether it is staff — which decides what the declaration expects.
     *
     * <p>Staff is the VERIFIED back-office arm and nothing else, which is the server's own rule:
     * {@code isEffectivelyBackoffice} falls back to the client's own claim when no token verified, so a
     * caller with no session sending {@code backoffice: true} would be staff.
     */
    private static boolean becomeCaller(String caller, Map<String, SessionCache.Entry> sessions,
                                        long timeoutMillis) {
        if (caller == null) {
            CallerSession.forgetInheritedSession();
            return false;
        }
        SessionCache.Entry entry = sessions.get(caller);
        CallerSession session = CallerSession.restore(entry, timeoutMillis);
        String problem = session.confirmAudience();
        if (problem != null)
            throw new IllegalStateException(problem);
        String arm = VisibilityDeclaration.Arm.codeForSession(
            entry.audience() == null ? null : entry.audience().tokenCode(), entry.username());
        return VisibilityDeclaration.Arm.BACK_OFFICE.code().equals(arm);
    }

    /** The classes a run should ask about for each caller, read off a recorded entity census. */
    public static Map<String, Set<String>> readableFrom(Map<String, SweepCensus.Answer> census) {
        Map<String, Set<String>> readable = new LinkedHashMap<>();
        if (census == null)
            return readable;
        census.forEach((key, answer) -> {
            String probe = key.substring(0, Math.max(key.lastIndexOf('|'), 0));
            String entity = EntitySweep.entityOf(probe);
            if (entity == null || !answer.answered())
                return;
            readable.computeIfAbsent(SweepCensus.callerOf(key), who -> new LinkedHashSet<>())
                    .add(entity);
        });
        return readable;
    }
}
