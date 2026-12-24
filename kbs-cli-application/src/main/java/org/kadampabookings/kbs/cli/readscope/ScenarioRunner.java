package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.DqlResult;
import dev.webfx.stack.db.query.cli.DqlRunner;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
import org.kadampabookings.kbs.cli.config.AuthorizationPushSink;
import org.kadampabookings.kbs.cli.analyze.DqlAnalyze;
import org.kadampabookings.kbs.cli.writescope.CallerOwnPerson;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Asks a scenario's probes as its callers, and judges the answers.
 *
 * <h3>Several callers, one connection</h3>
 *
 * <p>The bus is one per process, so a run cannot hold two connections — but it does not need to. A
 * session is a token that is RESTORED into client state, so one connection serves every caller in turn,
 * which is what {@code analyze} already does three times over for a single statement. That is the whole
 * trick, and it is why measuring the same probe as two callers costs a round trip rather than a redesign.
 *
 * <h3>The run stops when a precondition fails, and never half-runs</h3>
 *
 * <p>Checked before anything is asked: every slot the scenario names holds a live session, and all of
 * them are on one server. A run that discovered on probe seven that the front-office slot had lapsed
 * would have produced six measurements and a verdict drawn from fewer callers than the scenario names —
 * which reads exactly like a pass. Both refusals name the slot.
 *
 * <h3>What it cannot judge, it says it cannot judge</h3>
 *
 * <p>Two of the seven relations need to know whether a caller's grants reach the event being asked
 * about, and that mapping lives in {@link RehearsalMatrix} keyed by GRANT SHAPE, not by cache slot —
 * nothing here can derive which grant a signed-in slot holds. A scenario that declares who each slot must
 * hold ({@link Scenario#expectedCallers}) supplies it, and the runner checks the person first. For the others
 * {@code reachable} is left unknown and those two answer "reachability was not recorded", which is a true
 * statement and visibly not a pass.
 * Four more need an unscoped baseline, which is why {@link Scenario#baselineSlot} exists.
 *
 * @author Claude Code
 */
public final class ScenarioRunner {

    /** How a step ended. */
    public enum Status {

        /** The server answered, and the count is the answer. */
        ASKED,

        /** The server turned the caller away. An ANSWER, and for a closed root the right one. */
        REFUSED,

        /** Never asked — see {@link ScenarioPlan.Step#skip}. */
        SKIPPED,

        /** This tool broke. Not the server refusing, which is why it is a status of its own. */
        FAILED
    }

    /**
     * What one step produced.
     *
     * @param count    rows counted, or null when nothing was counted
     * @param millis   how long the ask took, wall clock — a plan's own timing is better, and is in the capture
     * @param capture  the SQL and plan, for an analysing scenario, or null
     * @param verdicts one per invariant the probe carries, including the ones that could not be judged
     */
    public record Outcome(ScenarioPlan.Step step, Status status, Long count, long millis, String note,
                          DqlAnalyze.Capture capture, List<Invariant.Verdict> verdicts) {

        public Outcome {
            verdicts = verdicts == null ? List.of() : List.copyOf(verdicts);
        }

        /** Whether any invariant this step carries was violated. */
        public boolean violated() {
            return verdicts.stream()
                           .anyMatch(v -> v.outcome() == Invariant.Verdict.Outcome.VIOLATED);
        }
    }

    /** Opens a connection to the one server a scenario's slots agree on. Supplied by each front end. */
    @FunctionalInterface
    public interface Connector {
        ClientRuntime connect(ServerEndpoint endpoint) throws Exception;
    }

    /** Told as each step finishes, so a run of thirty can be watched rather than waited on. */
    @FunctionalInterface
    public interface Reporter {
        void finished(Outcome outcome);
    }

    private ScenarioRunner() {
    }

    /**
     * Why this scenario cannot be run yet, or null when it can.
     *
     * <p>Separate and first, so the answer to "what do I need to sign into" is available without a
     * connection and before a run that may take minutes.
     */
    public static String missingPreconditions(Scenario scenario, Path confDirectory,
                                              ServerEndpoint explicitEndpoint, long nowMillis) {
        Map<String, SessionCache.Entry> sessions = sessionsFor(scenario, confDirectory, nowMillis);
        // A scenario that asks with NO session has no slot to take a server from, so one has to be given.
        // Without this it reached the connection attempt and threw "No slot records a server this tool
        // can parse" -- which meant no-session and known-gaps, the two scenarios whose whole point is
        // that they need nobody signed in, could never run at all.
        if (scenario.requiredSlots().isEmpty() && explicitEndpoint == null && !scenario.probes().isEmpty())
            return "this scenario asks with no session, so it cannot take a server from one — say which"
                   + " server to ask with --server. There is no default, on purpose: a measurement must"
                   + " say which host it was taken on.";
        List<String> absent = new ArrayList<>();
        for (String slot : scenario.requiredSlots())
            if (sessions.get(slot) == null)
                absent.add(slot);
        if (!absent.isEmpty())
            return "sign in first — " + String.join(", ", absent)
                   + (absent.size() == 1 ? " holds no live session" : " hold no live session");
        // ONE SERVER. A scenario comparing a count taken on staging with one taken on production would
        // produce a verdict about nothing, and the comparison relations would not notice.
        String server = null;
        for (Map.Entry<String, SessionCache.Entry> each : sessions.entrySet()) {
            String itsServer = each.getValue().server();
            if (server == null)
                server = itsServer;
            else if (!server.equals(itsServer))
                return "the slots are on different servers (" + server + " and " + itsServer
                       + "). A scenario measures one server, or it compares nothing.";
        }
        return wrongPeople(scenario, sessions);
    }

    /**
     * Which slots hold somebody other than the person the scenario expects, or null when all agree.
     *
     * <p>The person is read from the session's own token, the thing the server resolves the caller from, and not
     * from the cached username: staging's anonymiser gave several people one address, which is how a platform
     * super administrator once answered as "one organisation". Every wrong slot is named at once, so putting
     * them right is one round of sign-ins. Person ids only, never a name or an address.
     */
    private static String wrongPeople(Scenario scenario, Map<String, SessionCache.Entry> sessions) {
        List<String> wrong = new ArrayList<>();
        for (String slot : scenario.expectedCallers().keySet()) {
            RehearsalMatrix.Caller expected = scenario.expectedCaller(slot);
            String token = sessions.get(slot).token();
            Integer actual = CallerOwnPerson.of(token);
            if (actual == null)
                wrong.add("'" + slot + "' must hold person " + expected.personId() + ", and "
                          + CallerOwnPerson.whyNot(token));
            else if (actual != expected.personId())
                wrong.add("'" + slot + "' holds person " + actual + ", not person " + expected.personId() + " ("
                          + expected.grant() + ")");
        }
        return wrong.isEmpty() ? null
               : "the wrong person is signed in — " + String.join("; ", wrong)
                 + ". Sign in again as the person expected: what each caller must read is judged from their grants.";
    }

    /**
     * Whether the grants of the person in this slot reach the event being asked about, or null when nothing
     * says: the scenario declares nobody for the slot, the probe takes no event, or the event is outside the
     * matrix. Null leaves the relations that need it unevaluated, and they say so.
     */
    private static boolean unrestricted(Scenario scenario, String slot) {
        RehearsalMatrix.Caller caller = slot == null ? null : scenario.expectedCaller(slot);
        return caller != null && caller.unrestricted();
    }

    static Boolean reachable(Scenario scenario, Probe probe, String slot, Map<String, Object> parameters) {
        RehearsalMatrix.Caller caller = scenario.expectedCaller(slot);
        if (caller == null || !probe.parameters().contains(Probes.EVENT)
            || !(parameters.get(Probes.EVENT) instanceof Number event))
            return null;
        return RehearsalMatrix.reachable(caller, event.intValue());
    }

    /**
     * The server every slot agrees on, or the one supplied when there are no slots to agree.
     *
     * <p>The slots win when there are any: a session is minted for one host and asking it on another is
     * the comparison-about-nothing {@link #missingPreconditions} refuses. The supplied endpoint is for
     * the session-less case, where nothing else can say.
     */
    public static ServerEndpoint serverFor(Scenario scenario, Path confDirectory,
                                           ServerEndpoint explicitEndpoint, long nowMillis) {
        return serverForSlots(scenario.requiredSlots(), confDirectory, explicitEndpoint, nowMillis);
    }

    /**
     * The same answer for a run that has not been built yet, from the slots it would name.
     *
     * <p>Here because a front end has to be able to say which host a run will ask BEFORE it starts —
     * the window names the census a record would go into while the operator is still choosing. Working
     * that out from the server box instead is the mistake this exists to stop: the box is what the
     * operator typed, and {@link #run} asks whatever the slots say. A window that labelled its census
     * from the box could record a staging measurement into production's file, and every later
     * comparison would be against a census taken somewhere else.
     */
    public static ServerEndpoint serverForSlots(List<String> slots, Path confDirectory,
                                                ServerEndpoint explicitEndpoint, long nowMillis) {
        SessionCache cache = new SessionCache(confDirectory);
        for (String slot : slots) {
            try {
                SessionCache.Entry entry = cache.load(nowMillis, slot);
                if (entry != null)
                    return ServerEndpoint.parse(entry.server());
            } catch (Exception unreadable) {
                // Unreadable means unavailable, as in sessionsFor -- the precondition is what reports it.
            }
        }
        return explicitEndpoint;
    }

    /**
     * Runs the scenario, reporting each step as it finishes.
     *
     * @param parameters the values this run supplies, by parameter name
     * @throws IllegalStateException when a precondition fails — nothing is asked
     */
    public static List<Outcome> run(Scenario scenario, Path confDirectory,
                                    ServerEndpoint explicitEndpoint, Object dataSourceId,
                                    long timeoutMillis, Map<String, Object> parameters,
                                    Connector connector, Reporter reporter) throws Exception {
        long now = System.currentTimeMillis();
        String problem = missingPreconditions(scenario, confDirectory, explicitEndpoint, now);
        if (problem != null)
            throw new IllegalStateException(problem);
        Map<String, SessionCache.Entry> sessions = sessionsFor(scenario, confDirectory, now);
        Map<String, Audience> arms = new LinkedHashMap<>();
        sessions.forEach((slot, entry) -> arms.put(slot, entry.audience()));
        List<ScenarioPlan.Step> steps = ScenarioPlan.of(scenario, arms, parameters);
        List<Outcome> outcomes = new ArrayList<>();
        // Counted per probe, because an unscoped baseline is a baseline for THAT question and no other.
        Map<String, Long> baselines = new HashMap<>();
        ServerEndpoint endpoint = serverFor(scenario, confDirectory, explicitEndpoint, now);
        if (endpoint == null && !steps.isEmpty())
            throw new IllegalStateException("No slot records a server this tool can parse.");
        try (ClientRuntime runtime = connector.connect(endpoint)) {
            // REDUNDANT TODAY, AND KEPT. Both front ends already install the sink at their own single
            // connect door -- KbsCli.connected and KbsCliUiVariablesResolver.connect -- so this adds
            // nothing to either. It is here because it is the only FRONT-END-AGNOSTIC point: Connector is
            // "supplied by each front end", and a third one would arrive through this line before anybody
            // thought about grants pushes. A scenario is also where the push actually floods, since every
            // step changes caller and the server pushes on each change, so if exactly one place were to
            // have it, this is the one. install() is idempotent, so the overlap costs a boolean read.
            // INSIDE the try, after the connection: registering earlier CREATES the bus, which is what
            // broke `describe` and sent the window to localhost:80. See AuthorizationPushSink.
            AuthorizationPushSink.install();
            for (ScenarioPlan.Step step : steps) {
                Outcome outcome = execute(scenario, step, sessions, baselines, dataSourceId,
                                          timeoutMillis, parameters);
                if (step.baseline() && outcome.count() != null)
                    baselines.put(step.probe().name(), outcome.count());
                outcomes.add(outcome);
                if (reporter != null)
                    reporter.finished(outcome);
            }
        }
        return outcomes;
    }

    private static Outcome execute(Scenario scenario, ScenarioPlan.Step step,
                                   Map<String, SessionCache.Entry> sessions, Map<String, Long> baselines,
                                   Object dataSourceId, long timeoutMillis,
                                   Map<String, Object> parameters) {
        Probe probe = step.probe();
        if (step.skipped())
            return new Outcome(step, Status.SKIPPED, null, 0, step.skip(), null, List.of());
        // Through the probe, not straight off the run's map: one parameter in this catalogue is bound by
        // the catalogue itself (see Probe.fixedParameters), and a run neither supplies nor overrides it.
        Object[] values = probe.bindValues(parameters);
        String[] names = null;   // the catalogue writes $1-style placeholders, so names are not sent
        long started = System.currentTimeMillis();
        try {
            DqlAnalyze.Capture capture = null;
            long count;
            boolean refused = false;
            String refusal = null;
            ReadPolicy.Refusal refusalReason = null;
            if (scenario.analyses()) {
                // Arm as the administrator, ask as the caller, collect as the administrator -- the three
                // steps the window's Analyze takes, for the same reason: the plan of a scoped read IS
                // the scope, so it is only ever handed to somebody entitled to read it.
                confirmed(CallerSession.restore(sessions.get(scenario.adminSlot()), timeoutMillis));
                DqlAnalyze.arm(probe.dql(), timeoutMillis);
            }
            becomeCaller(step, sessions, timeoutMillis);
            DqlResult result = null;
            try {
                result = new DqlRunner(dataSourceId, timeoutMillis).run(probe.dql(), values, names);
            } catch (Exception refusedBy) {
                // A refusal is an ANSWER. ONLY THE CALL IS GUARDED, and the count below is deliberately
                // outside it: a result of the wrong shape is this tool's bug, and reporting it as a
                // refusal would say the server turned the caller away when it did not. The first draft
                // had the count inside this try, which is exactly that mistake.
                //
                // AND ONLY THE POLICY'S OWN REFUSAL COUNTS. The second draft caught every exception here,
                // so a timeout, a dropped bus or a bug in this tool became "the caller was turned away" --
                // and the two no-session invariants, which read exactly that, reported the closed roots
                // HELD over reads that never ran. A green instrument over silence is the failure this
                // arc was misled by once already; KbsCli.probe has always narrowed it, and so does this.
                // WHICH refusal, carried as far as the relation. Three things refuse a client read and
                // they mean different things -- the policy closing a root, the deny list refusing a
                // column, and the guard refusing a statement it could not check -- so a relation that
                // wants "the deny list refused this" can say so, and one handed the wrong refusal
                // answers "not proven" instead of going green on evidence about something else.
                refusalReason = ReadPolicy.reasonFor(refusedBy);
                if (refusalReason == null)
                    throw refusedBy;   // the outer catch records it as FAILED, which is what it is
                refused = true;
                refusal = refusedBy.getMessage();
            }
            // DqlResult.count(), not a value read off the result here. The count column is the LAST one
            // -- a count statement comes back with two -- and it throws rather than guessing when the
            // shape is wrong, because every invariant in this tool compares numbers and it must not be
            // able to compare the wrong ones. Reading value(0, 0) answered 1 for every probe in the
            // first real run, which looks like a measurement and is not one.
            count = refused ? 0 : result.count();
            if (scenario.analyses() && !refused) {
                confirmed(CallerSession.restore(sessions.get(scenario.adminSlot()), timeoutMillis));
                capture = awaitCapture(probe.dql(), timeoutMillis);
            }
            long millis = System.currentTimeMillis() - started;
            // A REFUSAL IS NOT A COUNT OF ZERO. Measurement.refused() exists for this and says why: zero
            // means the read ran and found nothing, a refusal means it never ran. Passing 0 with the
            // baseline attached let the comparison relations judge a read that did not happen -- and
            // only three of the seven look at refused(), so NEVER_WIDER answered "0 <= 1204, holds" and
            // UNCHANGED_FOR_EVERY_CALLER answered "this caller read 0 where an unrestricted caller reads
            // 1204. Enforcement has reached an entity outside ENFORCED_ROOTS", a security alarm raised by
            // a refusal. The factory leaves the baseline null, so those relations answer NOT_EVALUATED --
            // which the window paints blue and the exit code treats as "nothing was judged, not a pass".
            Invariant.Measurement measurement = refused
                ? Invariant.Measurement.refused(probe.name(), step.callerLabel(), refusalReason)
                : new Invariant.Measurement(probe.name(), step.callerLabel(), count,
                                            baselines.get(probe.name()),
                                            reachable(scenario, probe, step.caller(), parameters), false);
            // The baseline step's count is the figure itself, and so is a slot the scenario declares unrestricted.
            if (!refused && (step.baseline() || unrestricted(scenario, step.caller())))
                measurement = measurement.asUnrestricted();
            List<Invariant.Verdict> verdicts = new ArrayList<>();
            for (Invariant invariant : probe.invariants())
                verdicts.add(invariant.evaluate(measurement));
            return new Outcome(step, refused ? Status.REFUSED : Status.ASKED,
                               refused ? null : count, millis,
                               refused ? refusal : null, capture, verdicts);
        } catch (Exception broke) {
            return new Outcome(step, Status.FAILED, null, System.currentTimeMillis() - started,
                               String.valueOf(broke.getMessage()), null, List.of());
        }
    }

    /**
     * Waits for the plan the caller's read should have produced.
     *
     * <p>An arm is claimed by one occurrence on this connection and the capture arrives behind the read
     * that triggered it, so the first look is usually too early. Bounded by the step's own timeout
     * rather than by a figure of its own: a scenario that waits longer for a plan than it would wait
     * for the answer is one whose timeout means two different things.
     */
    private static DqlAnalyze.Capture awaitCapture(String dql, long timeoutMillis) {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        DqlAnalyze.Capture capture = DqlAnalyze.read(dql, timeoutMillis);
        while (DqlAnalyze.stillComing(capture) && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(250);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return capture;
            }
            capture = DqlAnalyze.read(dql, timeoutMillis);
        }
        return capture;
    }

    /**
     * Becomes the caller this step names.
     *
     * <p>Forgetting is the whole thing for an anonymous step, and it is not optional: a process that has
     * already asked as somebody holds that session in client state, and a read issued without clearing
     * it is answered AS THAT PERSON while the report says "no session". That is not hypothetical — it
     * is the leak found on 2026-11-28, and it went unnoticed because a plausible number from the wrong
     * caller looks exactly like a plausible number from the right one.
     */
    private static void becomeCaller(ScenarioPlan.Step step, Map<String, SessionCache.Entry> sessions,
                                     long timeoutMillis) {
        if (step.caller() == null)
            CallerSession.forgetInheritedSession();
        else
            confirmed(CallerSession.restore(sessions.get(step.caller()), timeoutMillis));
    }

    /**
     * Holds the presented token to the arm the plan assumed, the way every other caller path does.
     *
     * <p>{@link ScenarioPlan} decides which probes a slot may be asked from {@code Entry.audience()} —
     * the CACHE FILE's record — and labels the result with the slot's name. Its own javadoc says the arm
     * comes from the session rather than from the name, and that is true of how the cache is written
     * (sign-in confirms the arm before anything is stored), but the runner was taking the file's word
     * for it at read time while {@code KbsCli.probe}, the REPL and sign-in all re-ask the token. A
     * divergence needs a hand-edited mode-600 file, so this is depth rather than a hole — but a tool
     * whose entire output is "which caller could read what" should not be the one path that assumes.
     */
    private static CallerSession confirmed(CallerSession session) {
        String problem = session.confirmAudience();
        if (problem != null)
            throw new IllegalStateException(problem);
        return session;
    }

    /**
     * Every slot this scenario needs, with the arm its session is signed in as.
     *
     * <h3>Why this is the CONFIRMED arm and not a guess</h3>
     *
     * <p>Because a run that got this far proved it. {@link #confirmed} calls
     * {@code CallerSession.confirmAudience} on every session restore — which reads the audience back off
     * the token the server minted — and throws when it is not the one {@link ScenarioPlan} assumed from
     * the cache. So for a run that completed, the cache's record and the server's token agree about every
     * slot, and this map is as good as the token.
     *
     * <p>Read AFTER a run, from the same cache the run read, rather than returned by {@link #run}:
     * changing that signature would reach every front end for a value only the sweep records. The window
     * between the two is this process, and a sign-in in that window would be a different run.
     *
     * @return slot name to arm, in the scenario's own slot order; slots with no session are absent
     */
    public static Map<String, Audience> confirmedArms(Scenario scenario, Path confDirectory) {
        Map<String, Audience> arms = new LinkedHashMap<>();
        sessionsFor(scenario, confDirectory, System.currentTimeMillis())
            .forEach((slot, entry) -> arms.put(slot, entry.audience()));
        return arms;
    }

    /**
     * The same, as the ARM CODE each slot is judged and recorded by — {@code fo}, {@code bo}, or {@code g}
     * for a session bought with a cart link (see {@link VisibilityDeclaration.Arm#codeForSession}).
     */
    public static Map<String, String> confirmedArmCodes(Scenario scenario, Path confDirectory) {
        Map<String, String> codes = new LinkedHashMap<>();
        sessionsFor(scenario, confDirectory, System.currentTimeMillis()).forEach((slot, entry) ->
            codes.put(slot, VisibilityDeclaration.Arm.codeForSession(
                entry.audience() == null ? null : entry.audience().tokenCode(), entry.username())));
        return codes;
    }

    /** Every slot the scenario needs, with what the cache holds for it — absent ones simply missing. */
    private static Map<String, SessionCache.Entry> sessionsFor(Scenario scenario, Path confDirectory,
                                                               long nowMillis) {
        Map<String, SessionCache.Entry> sessions = new LinkedHashMap<>();
        SessionCache cache = new SessionCache(confDirectory);
        for (String slot : scenario.requiredSlots()) {
            try {
                SessionCache.Entry entry = cache.load(nowMillis, slot);
                if (entry != null)
                    sessions.put(slot, entry);
            } catch (Exception unreadable) {
                // Unreadable means unavailable, which the precondition reports as "sign in first" --
                // the operator's next move either way, and this never prints what it could not read.
            }
        }
        return sessions;
    }
}
