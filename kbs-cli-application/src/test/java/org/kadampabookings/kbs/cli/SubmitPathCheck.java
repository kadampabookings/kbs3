package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.ClientPath;
import dev.webfx.stack.db.submit.spi.SubmitServiceProvider;

/**
 * That a write from this tool would really go out through the client submit endpoint.
 *
 * <h3>Why this cannot be asserted where the guard lives</h3>
 *
 * <p>{@code ClientPathCheck} covers every branch of the decision, but it cannot name the real provider:
 * the class lives in {@code webfx-stack-db-submit-remote}, which {@code webfx-stack-db-query-cli} does not
 * depend on, so a check there can neither build one nor import one. What it injects instead is the
 * expected class NAME — which leaves exactly one thing unproven, and it is the thing most likely to rot:
 * whether {@code ClientPath.REMOTE_SUBMIT_PROVIDER} still names a class this build registers.
 *
 * <p>Here it does. The executables require {@code webfx.stack.db.submit.remote}, so the service loader
 * answers, and this asks the real decision about the real provider.
 *
 * <h3>What the first run of it found</h3>
 *
 * <p>That the registered provider is {@code RemoteSubmitServiceProvider}, a SUBCLASS of the class named —
 * so the first spelling of the guard, a plain equality on the name, refused every write. The decision
 * walks the superclass chain now, and the assertion below is what would catch the equality coming back.
 *
 * <p>Nothing here contacts a server: a declared provider is a class on the classpath, not a connection.
 *
 * @author Claude Code
 */
public final class SubmitPathCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        SubmitServiceProvider declared = ClientPath.declaredSubmitServiceProvider();
        check("a submit service provider is declared in this build, so a write has somewhere to go",
              declared != null);
        if (declared == null) {
            finish();
            return;
        }
        System.out.println("         registered: " + declared.getClass().getName());
        System.out.println("         named     : " + ClientPath.REMOTE_SUBMIT_PROVIDER);
        check("and it IS the remote one, so the write enters the client submit endpoint",
              ClientPath.isOrExtends(declared.getClass(), ClientPath.REMOTE_SUBMIT_PROVIDER));
        // Through the PUBLIC decision rather than the predicate alone, so what is pinned is the thing the
        // tool actually calls. With no bus there is one refusal left to give, and which one it is says
        // the provider test was passed: a provider it did not recognise would have been named first.
        String noBus = ClientPath.submitRefusal("MDS", null, declared);
        check("and the real decision gets past the provider on it", noBus != null
              && noBus.contains("No bus is available"));
        // The run that found the equality bug. Stated separately from the line above because "the guard
        // accepts it" and "it is not the class itself" are two facts, and only the second explains why
        // the guard has to walk a chain at all.
        check("by descent rather than by being that class — which is what the equality got wrong",
              !ClientPath.REMOTE_SUBMIT_PROVIDER.equals(declared.getClass().getName()));
        check("a provider by another name would not match, so the line above is not vacuous",
              !ClientPath.isOrExtends(declared.getClass(), "no.such.Provider"));
        finish();
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }

    private static void finish() {
        System.out.println();
        System.out.println("SubmitPathCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
