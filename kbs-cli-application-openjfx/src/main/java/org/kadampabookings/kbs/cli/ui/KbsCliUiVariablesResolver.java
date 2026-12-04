package org.kadampabookings.kbs.cli.ui;

import dev.webfx.platform.substitution.var.spi.impl.VariablesResolverBase;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.ServerHistory;

import java.nio.file.Path;
import org.kadampabookings.kbs.cli.config.AuthorizationPushSink;
import org.kadampabookings.kbs.cli.config.KbsDataSource;

import java.util.Optional;

/**
 * Answers the bus's server variables from the slot this WINDOW has chosen.
 *
 * <h3>Why the window has its own rather than the terminal's</h3>
 *
 * <p>Without one, nothing resolves {@code BUS_SERVER_HOST} and its two companions, the configuration falls
 * back to {@code localhost:80}, and the first query refuses itself with "the bus configuration resolved to
 * ws://localhost:80 but wss://… was asked for". That refusal is correct — it is the guard working — but the
 * cause was simply that the provider was declared in the terminal's executable and not in this one.
 *
 * <p>Sharing the terminal's {@code RunServer} was the obvious fix and is the wrong one twice over. It reads
 * {@code --server} from the main arguments and otherwise the CURRENT slot's cached session, and a window
 * has no arguments and deliberately does not follow the current slot — it asks as whichever slot the
 * picker holds, which may not be that one. And it memoises, correctly, because a one-shot command is about
 * exactly one server; a window is a different kind of thing. Moving it into the shared module was the other
 * obvious fix: that module states it touches no file, console or clock, and {@code RunServer} reads both
 * the arguments and the session cache, so it would not have been true any more.
 *
 * <p>So: two resolvers, three variable names each, because the two front ends genuinely answer "which
 * server is this about" differently. What they share — the variable NAMES — they share through
 * {@link ServerEndpoint}, so neither can drift onto a name the other does not use.
 *
 * <h3>Asked once, in practice</h3>
 *
 * <p>The configuration substitutes on read and the bus is created once per process, so this is asked when
 * the window first connects and effectively never again. That is why {@link KbsCliUiApplication} refuses a
 * slot on another host at the moment it is picked rather than letting a later query be answered by the
 * connection already open to somewhere else.
 *
 * @author Claude Code
 */
public final class KbsCliUiVariablesResolver extends VariablesResolverBase {

    /** Volatile: set on the UI thread, read on the query thread that creates the bus. */
    private static volatile ServerEndpoint endpoint;

    /** Told by the window immediately before it connects. Null until then, which resolves to nothing. */
    static void use(ServerEndpoint chosen) {
        endpoint = chosen;
    }

    /**
     * THE ONLY WAY THIS WINDOW CONNECTS. Sets the server this resolver answers with, then connects to it.
     *
     * <h3>Why a door rather than a convention</h3>
     *
     * <p>Telling the resolver and connecting are two calls that must always happen together, in that
     * order, because the configuration substitutes {@code BUS_SERVER_*} when the bus is created inside the
     * second one. A convention held for three call sites and broke on the fourth: the sign-in dialog
     * connected without telling the resolver, the configuration fell back to {@code localhost:80}, and the
     * first sign-in refused itself with a message about a substitution plugin — the same failure this
     * resolver was written to fix, reintroduced a few hours later by new code that could not see the
     * coupling.
     *
     * <p>So the two are one call, and {@code ClientRuntime.connect} is not called directly anywhere in
     * this module. A fifth site cannot forget what it cannot reach past.
     */
    static ClientRuntime connect(ServerEndpoint chosen, long timeoutMillis) {
        use(chosen);
        ClientRuntime runtime = ClientRuntime.connect(chosen, KbsDataSource.ID, timeoutMillis);
        // AFTER the connection, never before it. Registering a bus endpoint CREATES the bus, and the bus
        // substitutes BUS_SERVER_* when it is created -- so doing this at window start resolved the server
        // to nothing, fell back to localhost:80, and left the window in a reconnect loop. That is this
        // class's own documented failure reached by a new route: not a fifth caller of ClientRuntime.connect,
        // but something that made the bus before `use(chosen)` had been told anything.
        AuthorizationPushSink.install();
        // Remembered HERE, after it answered, because this is the one place that knows a server worked.
        // A list that also kept every typo would need pruning by hand.
        new ServerHistory(Path.of("conf")).remember(chosen.describe());
        return runtime;
    }

    @Override
    public Optional<String> resolveVariable(String variableName) {
        if (!ServerEndpoint.HOST_VARIABLE.equals(variableName)
            && !ServerEndpoint.PORT_VARIABLE.equals(variableName)
            && !ServerEndpoint.SSL_VARIABLE.equals(variableName))
            return Optional.empty();
        ServerEndpoint chosen = endpoint;
        if (chosen == null)
            // Nothing has been run yet. Unresolved rather than guessed: the configuration falls back, and
            // the first connection reports the mismatch against what was actually asked for.
            return Optional.empty();
        String value = ServerEndpoint.HOST_VARIABLE.equals(variableName) ? chosen.host()
            : ServerEndpoint.PORT_VARIABLE.equals(variableName) ? String.valueOf(chosen.port())
            : String.valueOf(chosen.ssl());
        return passVariableSearchResult(variableName, value, "the window's chosen slot");
    }
}
