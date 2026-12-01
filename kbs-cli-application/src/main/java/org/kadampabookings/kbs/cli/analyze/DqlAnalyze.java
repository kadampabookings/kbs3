package org.kadampabookings.kbs.cli.analyze;

import dev.webfx.stack.com.bus.call.BusCallService;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.querypush.SqlAnalyzeResultInfo;
import dev.webfx.stack.db.querypush.buscall.QueryPushServiceBusAddress;

/**
 * The two calls an analysis is made of: arm a DQL statement, then collect the plan it became.
 *
 * <h3>What the server does with these, and what it does not</h3>
 *
 * <p>Only the statement is sent. The run id the capture is keyed on is read by the server from this call's
 * own state — if a client could name one, it could aim a capture at somebody else's run. Both addresses are
 * reserved to a platform super administrator, so both of these calls must be made while the administrator's
 * session is the one presented, which is the first and third step of an analysis.
 *
 * <p>The second step is an ORDINARY READ by the caller under test, with no new permission of any kind: the
 * plan is captured because the server recognised the statement, and is delivered to the administrator who
 * armed it. The caller under test never receives it.
 *
 * <h3>Why the reply is handed on as a {@link Capture} rather than as the wire type</h3>
 *
 * <p>So that a front end never names {@code SqlAnalyzeResultInfo}. That type lives in the querypush
 * module, which declares {@code requires transitive webfx.stack.db.query} — and the terminal executable
 * has that one at TEST scope, because its own code never needed it. Naming the wire type in the terminal
 * therefore broke its build with "module not found: webfx.stack.db.query", a message about a module
 * nothing had asked for. This class is the boundary: it owns the dependency, and hands out plain strings.
 *
 * @author Claude Code
 */
public final class DqlAnalyze {

    private DqlAnalyze() {
    }

    /**
     * Arms {@code dql} so the next run of it by this process is captured.
     *
     * @return TRUE when armed; the call fails when the server refuses, which is a refusal to report
     */
    public static Boolean arm(String dql, long timeoutMillis) {
        return ClientRuntime.await(
            BusCallService.call(QueryPushServiceBusAddress.ARM_DQL_ANALYZE_METHOD_ADDRESS, dql),
            timeoutMillis, "Arming the analysis");
    }

    /**
     * Collects what was captured, <b>removing it from the server as it is read</b>.
     *
     * <p>Status is {@code ready} with a plan, {@code pending} while the capture is in flight, {@code armed}
     * while the run is still awaited, and {@code none} when nothing matches.
     */
    public static Capture read(String dql, long timeoutMillis) {
        SqlAnalyzeResultInfo info = ClientRuntime.await(
            BusCallService.call(QueryPushServiceBusAddress.GET_DQL_ANALYZE_RESULT_METHOD_ADDRESS, dql),
            timeoutMillis, "Collecting the analysis");
        return info == null ? null : new Capture(info.getStatus(), info.getStatement(), info.getPlan(),
                                                 info.getCaller(), info.getParameters());
    }

    /**
     * What came back, in plain strings.
     *
     * @param status "ready" with a plan, "pending" while the capture is in flight, "armed" while the run is
     *               still awaited, "none" when nothing matches
     * @param sql    THE POINT: the SQL the server produced for the caller under test, read scope included
     * @param caller who the server captured it for, in its own words — more trustworthy than the picker
     * @param parameters a COUNT of the bound values, never the values themselves
     */
    public record Capture(String status, String sql, String plan, String caller, String parameters) {
        public boolean ready() {
            return "ready".equals(status);
        }
    }

    /** Whether a result is worth waiting longer for, as opposed to being the answer. */
    public static boolean stillComing(Capture result) {
        if (result == null)
            return false;
        return "pending".equals(result.status()) || "armed".equals(result.status());
    }
}
