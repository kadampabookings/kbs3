package org.kadampabookings.kbs.cli.readscope;

/**
 * What the server says when it turns a client read away, and how to tell the three answers apart.
 *
 * <h3>Why a class of its own</h3>
 *
 * <p>Because two callers need the same answer and getting it wrong is silent in opposite directions.
 * {@code KbsCli.probe} has always matched this narrowly and rethrown everything else, with the note that
 * "anything wider would swallow real breakage and report it as a clean pass, which is the failure this
 * whole arrangement exists to prevent". {@link ScenarioRunner} was written later and caught every
 * exception as a refusal, so a timeout or a dropped bus made the closed-root probes report that the
 * caller had been correctly turned away — a green run over reads that never happened.
 *
 * <h3>Why the REASON, and not merely "refused"</h3>
 *
 * <p>Three different things refuse a client read, and a probe that accepts the wrong one is green on
 * evidence about something else entirely. The deny-list probes make that concrete:
 * {@code select count(1) as n from FrontendAccount} must ANSWER — it proves the password deny is
 * column-scoped — and a caller whose session has lapsed gets {@link Refusal#NO_SESSION} for it, because
 * {@code FrontendAccount} is a closed root. Without the reason, a run made with nobody signed in would
 * show the table-deny probes passing (the deny fires with or without a principal) and only that one
 * failing, which reads as one odd result rather than as a run that asked as nobody.
 *
 * <p>The same inversion the other way round: {@link Refusal#UNCHECKABLE} is the guard's fail-closed
 * answer, given when something IS declared secret and nothing is able to check for it. The secret stays
 * unread, so it looks like the deny working; it is the opposite — the enforcement path is absent and
 * every client query on that server is being refused. A probe that counted it as a pass would report the
 * healthiest possible result for a server that is answering nothing.
 *
 * <p>The literals are duplicated from the server rather than imported, because this module is a client
 * and must not depend on a server plugin or on the query interceptor. {@code ReadPolicyRefusalCheck}
 * reads each source and asserts the sentence still matches, so the duplication is pinned rather than
 * hoped for.
 *
 * @author Claude Code
 */
public final class ReadPolicy {

    /**
     * The read policy's own words, for a caller with no session.
     *
     * <p>Pinned against {@code NoPrincipalReadPolicy.REFUSED} by {@code ReadPolicyRefusalCheck}.
     */
    public static final String REFUSAL = "This query needs a signed-in caller";

    /**
     * The client read deny list's words, for a statement that reached a table or column no client may.
     *
     * <p>Pinned against {@code DqlClientQueryInspector.DENIED_REFUSAL}. The server names the column in
     * its own log and never in this message — "the operator needs to know what was reached for, the
     * client does not" — so a probe learns THAT it was refused and has to carry which column it reached
     * in its own name.
     */
    public static final String DENY_REFUSAL = "This query reads data a client may not";

    /**
     * The guard's fail-closed words, for a statement it could not check.
     *
     * <p>Pinned against {@code ClientQueryGuard.UNCHECKABLE_REFUSED}. Given when something is declared
     * secret and the inspector is missing, when the data source is not up, or when a statement cannot be
     * shaped for a registered read policy. Never evidence that a rule works.
     */
    public static final String UNCHECKABLE_REFUSAL = "This query cannot be checked, so it was not run";

    /** Which of the three turned the caller away. */
    public enum Refusal {

        /** {@code NoPrincipalReadPolicy}: this root is closed to a caller with no session. */
        NO_SESSION(REFUSAL, "by the policy that needs a signed-in caller"),

        /** {@code ClientReadDenyList}: the statement reached a table or column no client may read. */
        CLIENT_READ_DENIED(DENY_REFUSAL, "by the client read deny list"),

        /** The guard could not check the statement, so it refused rather than run it. */
        UNCHECKABLE(UNCHECKABLE_REFUSAL, "because the server could not check the statement at all");

        private final String sentence;
        private final String because;

        Refusal(String sentence, String because) {
            this.sentence = sentence;
            this.because = because;
        }

        /** The server's own sentence, which is all there is to match on. */
        public String sentence() {
            return sentence;
        }

        /** How a verdict says which refusal this was, mid-sentence. */
        public String because() {
            return because;
        }
    }

    /**
     * Which refusal this failure is, or null when it is not one of them.
     *
     * <p>Walks the causes, because the refusal arrives wrapped by the bus and by the query service.
     * Matches on the message and nothing else: there is no exception type to key on across that boundary.
     *
     * <p>Null for everything else, and that is the half worth guarding. A match that caught any failure
     * would report a broken bus as a clean pass — so a sentence this does not know is rethrown, recorded
     * as this tool having broken, and never counted as the server having answered.
     */
    public static Refusal reasonFor(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            Refusal refusal = reasonIn(t.getMessage());
            if (refusal != null)
                return refusal;
        }
        return null;
    }

    /**
     * Which refusal this MESSAGE is, or null when it is not one of them.
     *
     * <p>The same match, against text rather than a cause chain, for the one caller that has lost the
     * exception: a recorded census holds what a run reported, not what it caught. Extracted rather than
     * copied, because a second spelling of "which refusal is this" is how the two come to disagree — and
     * {@code ReadPolicyRefusalCheck} pins these sentences against the server's own sources, which is
     * worth nothing if something else matches them its own way.
     */
    public static Refusal reasonIn(String message) {
        if (message == null)
            return null;
        for (Refusal refusal : Refusal.values())
            if (message.contains(refusal.sentence()))
                return refusal;
        return null;
    }

    /** Whether this failure is the server turning the caller away, rather than anything going wrong. */
    public static boolean isRefusal(Throwable failure) {
        return reasonFor(failure) != null;
    }

    private ReadPolicy() {
    }
}
