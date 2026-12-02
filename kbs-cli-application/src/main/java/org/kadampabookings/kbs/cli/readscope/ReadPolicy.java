package org.kadampabookings.kbs.cli.readscope;

/**
 * What the server's read policy says when it turns a caller away, and how to recognise it.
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
 * <p>The literal is duplicated from the server plugin rather than imported, because this module is a
 * client and must not depend on a server plugin. {@code ReadPolicyRefusalCheck} reads the policy's own
 * source and asserts this still matches its {@code REFUSED} constant, so the duplication is pinned
 * rather than hoped for.
 *
 * @author Claude Code
 */
public final class ReadPolicy {

    /** The policy's own words. Pinned against the plugin's source by {@code ReadPolicyRefusalCheck}. */
    public static final String REFUSAL = "This query needs a signed-in caller";

    /**
     * Whether this failure is the policy turning the caller away, rather than anything going wrong.
     *
     * <p>Walks the causes, because the refusal arrives wrapped by the bus and by the query service. Matches
     * on the message and nothing else: there is no exception type to key on across that boundary.
     */
    public static boolean isRefusal(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause())
            if (t.getMessage() != null && t.getMessage().contains(REFUSAL))
                return true;
        return false;
    }

    private ReadPolicy() {
    }
}
