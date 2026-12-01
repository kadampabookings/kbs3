package org.kadampabookings.kbs.server.securitywatch;

import dev.webfx.platform.async.Future;
import one.modality.crm.server.authn.gateway.shared.PlatformSuperAdminAccess;

import java.util.function.Function;

/**
 * Who may read the security watch or start a check, asked again on EVERY call of every endpoint.
 *
 * <p>The report is a list of what is unpatched — an attacker's to-do list — so the audience is the narrowest the
 * system has: a <b>platform</b> super administrator (one whose super-administrator row names no organisation), on a
 * back-office session, which has presented a second factor for everything but the home screen's summary.
 *
 * <p><b>The checks themselves moved to {@link PlatformSuperAdminAccess} (2026-12-01)</b>, in modality, where
 * {@code SuperAdminMembership}, {@code RouteAccessGuard} and {@code SecondFactorAccess} already live. They were
 * written out here because the gateway's own version was private; the /monitor addresses then needed the same four
 * checks, and a third copy of a security check is three behaviours the day one of them is amended. Read that class
 * for what the four checks are, why each refusal says nothing about which fence stopped the caller, and why the
 * caller's state has to be read before the first asynchronous step.
 *
 * <p>What stays here is this plugin's own vocabulary: the log prefix its lines are grepped under, and a
 * {@link Caller} its endpoints already take.
 *
 * @author Claude Code
 */
final class SecurityWatchAccess {

    private SecurityWatchAccess() {
    }

    /** The refusal a super administrator on a session without a second factor gets — a key the client can explain. */
    static final String NO_SECOND_FACTOR_REFUSAL = PlatformSuperAdminAccess.NO_SECOND_FACTOR_REFUSAL;

    /** The staff member a call was allowed for: their person id, normalised to an Integer. */
    record Caller(Integer personId) {
    }

    /**
     * Runs {@code work} for a platform super administrator on a back-office session that presented a second factor
     * (or the bootstrap standing), and refuses everybody else. MUST be called on the caller's thread.
     *
     * @param operation which endpoint is asking, for the log line of a refusal
     * @param work      what to do once allowed — not started otherwise
     */
    static <T> Future<T> whenPlatformSuperAdminWithFactor(String operation, Function<Caller, Future<T>> work) {
        return PlatformSuperAdminAccess.whenPlatformSuperAdminWithFactor(
            SecurityWatchLog.PREFIX, operation, caller -> work.apply(new Caller(caller.personId())));
    }

    /**
     * {@link #whenPlatformSuperAdminWithFactor} without the second-factor check — for the home screen's summary only,
     * which carries three fields per action (severity, due date, known exploited) and nothing that says what is
     * affected, so the count shows on any back-office session of a platform super administrator. MUST be called on the
     * caller's thread.
     */
    static <T> Future<T> whenPlatformSuperAdmin(String operation, Function<Caller, Future<T>> work) {
        return PlatformSuperAdminAccess.whenPlatformSuperAdmin(
            SecurityWatchLog.PREFIX, operation, caller -> work.apply(new Caller(caller.personId())));
    }
}
