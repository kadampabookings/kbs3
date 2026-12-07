package org.kadampabookings.kbs.cli.readscope;

/**
 * What the server says when it turns a client read away, and how to tell its answers apart.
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

    /**
     * The visibility tiers' words (domain-class-visibility.tsv), one per tier policy on the server.
     *
     * <p>Added 2026-12-07. The tiers began enforcing on 5-6 December, and until this tool knew their
     * sentences every tier refusal was rethrown as the tool having broken: a sweep recorded before then
     * reported 112 of its 218 steps that way. A tier refusal is a rule about this DATA — the declaration
     * keeps this kind of caller from the whole class — which is what tells it apart from {@link
     * #UNCHECKABLE_REFUSAL}. Each is pinned against its policy's {@code REFUSED} constant by {@code
     * ReadPolicyRefusalCheck}.
     */
    public static final String GUEST_TIER_REFUSAL = "This query needs a full account";

    /** {@code FrontOfficeTierReadPolicy}: a class a signed-in member may not read at all. */
    public static final String FRONT_OFFICE_TIER_REFUSAL = "This data is not available to the front office";

    /** {@code BackofficeTierReadPolicy}: a class no client reads, back office included. */
    public static final String BACK_OFFICE_TIER_REFUSAL = "This data is not available to the back office";

    /** {@code BackofficeTierReadPolicy}: a {@code super} class, asked by a back-office user who is not one. */
    public static final String SUPER_ONLY_REFUSAL = "This data is only available to a platform administrator";

    /** {@code TokenBoundReadPolicy}: a token-bound class, read without binding its token. */
    public static final String TOKEN_BOUND_REFUSAL = "This data is only available through its link";

    /**
     * The DQL compiler's words, for a dot path that starts from a column of a client CTE's row which the CTE's
     * body did not select from the table as it stands (webfx-stack 93b43d55, H-16 in DQL-COMPILER-HISTORY.md).
     *
     * <p>Added 2026-12-07. Not a read policy's sentence but the compiler's, raised for every SCOPED caller: a
     * join is admitted on the strength of the row it starts from, and {@code with a as (select id, 5 as cart_id
     * from Document) select cart.uuid from a} would otherwise join whichever cart the caller chose. Only the
     * fixed head of the message is matched -- the column and the target table follow it. Pinned against
     * {@code SqlBuild} by {@code ReadPolicyRefusalCheck}.
     */
    public static final String CTE_PATH_REFUSAL = "A path cannot start from the column '";

    /** Which of them turned the caller away. */
    public enum Refusal {

        /** {@code NoPrincipalReadPolicy}: this root is closed to a caller with no session. */
        NO_SESSION(REFUSAL, "by the policy that needs a signed-in caller"),

        /** {@code ClientReadDenyList}: the statement reached a table or column no client may read. */
        CLIENT_READ_DENIED(DENY_REFUSAL, "by the client read deny list"),

        /** The guard could not check the statement, so it refused rather than run it. */
        UNCHECKABLE(UNCHECKABLE_REFUSAL, "because the server could not check the statement at all"),

        /** {@code GuestTierReadPolicy}: a guest reads only {@code public} and {@code g} classes. */
        GUEST_TIER(GUEST_TIER_REFUSAL, "by the guest tier, which keeps a guest from this class"),

        /** {@code FrontOfficeTierReadPolicy}: a member reads only {@code public}, {@code g} and {@code fo}. */
        FRONT_OFFICE_TIER(FRONT_OFFICE_TIER_REFUSAL, "by the front-office tier, which keeps a member from this class"),

        /** {@code BackofficeTierReadPolicy}: a {@code server} or {@code none} class. */
        BACK_OFFICE_TIER(BACK_OFFICE_TIER_REFUSAL, "by the back-office tier, which keeps every client from this class"),

        /** {@code BackofficeTierReadPolicy}: a {@code super} class. */
        SUPER_ONLY(SUPER_ONLY_REFUSAL, "by the back-office tier, which keeps this class for platform administrators"),

        /** {@code TokenBoundReadPolicy}: a read of a token-bound class that does not bind its token. */
        TOKEN_BOUND(TOKEN_BOUND_REFUSAL, "by the token rule, which answers this class only to its link"),

        /** The compiler: a path from a client CTE's column that its body did not take from the table itself. */
        CTE_PATH(CTE_PATH_REFUSAL, "by the compiler, which follows no path from a CTE column the body made up");

        /** Whether this is one of the visibility tiers' refusals: the declaration keeping a caller from a class. */
        public boolean isTier() {
            return this == GUEST_TIER || this == FRONT_OFFICE_TIER || this == BACK_OFFICE_TIER
                   || this == SUPER_ONLY || this == TOKEN_BOUND;
        }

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
