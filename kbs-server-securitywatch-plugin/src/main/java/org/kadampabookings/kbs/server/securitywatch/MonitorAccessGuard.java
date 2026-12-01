package org.kadampabookings.kbs.server.securitywatch;

import dev.webfx.platform.async.Future;
import dev.webfx.platform.console.Console;
import dev.webfx.stack.db.querypush.MonitorAccess;
import dev.webfx.stack.session.state.RestrictedPrincipalRegistry;

import java.util.function.Supplier;

/**
 * Who may reach the /monitor addresses on this server: the same narrow audience as the security watch.
 *
 * <h3>Why the same audience, and not a wider one</h3>
 *
 * <p>Because the monitor hands out the same KIND of thing the watch report does. A captured query plan
 * prints its bound parameters in clear — an e-mail address, a person id — together with the read-scope
 * arrays that say which organisations a caller may see; the in-flight list carries statement text; and
 * {@code cancelSqlQuery} reaches submits as well as reads, so it can stop a write in progress. The gate it
 * had until now asked only whether a caller had SOME logged-in user id, which every session this server
 * mints satisfies, a guest holding a booking link included.
 *
 * <p>So: a <b>platform</b> super administrator (not one scoped to an organisation — a plan shows counts and
 * scope values from every organisation), on a back-office session, having presented a second factor, and
 * not a support view. {@link SecurityWatchAccess} already decides exactly that, re-asked on every call,
 * refusing without saying which fence stopped the caller and logging the reason by person id alone.
 *
 * <h3>Why it is registered from this plugin</h3>
 *
 * <p>Because this is where that decision already lives, and a new plugin would have to be wired into the
 * executable's generated files by {@code webfx update} — which CI does not run, and which this repository
 * has three recorded precedents of shipping inert. Registering from a job that already boots trades a tidy
 * home for a gate that is certainly there. The registration is deliberately NOT conditional on the security
 * watch being enabled: switching the watch off must not reopen the monitor.
 *
 * <p>If this plugin were ever dropped, {@link MonitorAccess} refuses everybody rather than admitting them —
 * a visible failure instead of a silent exposure, which is the direction a door should fail in.
 *
 * @author Claude Code
 */
final class MonitorAccessGuard implements MonitorAccess.Guard {

    private MonitorAccessGuard() {
    }

    /** Installs the guard. Called once at boot, before any client can reach a bus address. */
    static void install() {
        MonitorAccess.setGuard(new MonitorAccessGuard());
        Console.log(SecurityWatchLog.PREFIX
                    + "The /monitor addresses are reserved to a platform super administrator with a second factor");
    }

    /**
     * {@inheritDoc}
     *
     * <p>The operation is prefixed so a refusal in the log says which door it was: these lines land beside
     * the security watch's own, and "refused — person 6 is not a platform super administrator" is a
     * different event depending on what was asked.
     */
    @Override
    public <T> Future<T> when(String operation, Supplier<Future<T>> work) {
        // READ-ONLY SESSIONS FIRST, and synchronously, because this is the last moment it can be asked.
        // A support member borrowing another user's view, or any other restricted principal, must not
        // cancel a query, arm an EXPLAIN ANALYZE or reset the counters: those are state changes that
        // never pass the SQL submit layer where read-only is otherwise enforced. The provider used to
        // ask this itself; it cannot any more, because the check below is asynchronous and the caller's
        // thread-local state does not survive it. So it is asked here, on the caller's thread, before
        // anything else.
        if (RestrictedPrincipalRegistry.isCurrentUserRestricted()) {
            Console.log(SecurityWatchLog.PREFIX + "monitor:" + operation + " refused — read-only session");
            return Future.failedFuture(MonitorAccess.REFUSAL);
        }
        return SecurityWatchAccess.whenPlatformSuperAdminWithFactor("monitor:" + operation,
                                                                    caller -> work.get());
    }
}
