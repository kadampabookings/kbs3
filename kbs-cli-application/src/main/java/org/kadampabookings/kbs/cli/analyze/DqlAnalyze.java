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
 * <p><b>Here rather than in the shared CLI library</b>, which would have been the natural home: the
 * querypush buscall module is what carries the reply's codec, and putting it on the shared library put it
 * on the TERMINAL executable too, where `webfx update` cascaded a whole Modality client stack into a tool
 * that reads rows and prints them — and then failed to build. Confined to the window, it reaches only the
 * executable that has a button for it. If the terminal ever wants this, the cheaper answer is to have the
 * server reply with something every client already decodes, rather than to spread the dependency.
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
    public static SqlAnalyzeResultInfo read(String dql, long timeoutMillis) {
        return ClientRuntime.await(
            BusCallService.call(QueryPushServiceBusAddress.GET_DQL_ANALYZE_RESULT_METHOD_ADDRESS, dql),
            timeoutMillis, "Collecting the analysis");
    }

    /** Whether a result is worth waiting longer for, as opposed to being the answer. */
    public static boolean stillComing(SqlAnalyzeResultInfo result) {
        if (result == null)
            return false;
        String status = result.getStatus();
        return "pending".equals(status) || "armed".equals(status);
    }
}
