package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.BusCallRunner;
import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.CliArgs;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.ConsolePrompt;
import dev.webfx.stack.db.query.cli.DelimitedText;
import dev.webfx.stack.db.query.cli.DeviceLoginApproval;
import dev.webfx.stack.db.query.cli.DeviceLoginTicket;
import dev.webfx.stack.db.query.cli.DomainModelDescription;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import dev.webfx.stack.db.query.cli.DqlSubmitRunner;
import dev.webfx.stack.db.query.cli.WriteBatch;
import dev.webfx.stack.db.query.cli.DqlRunner;
import dev.webfx.stack.db.query.cli.ResultPrinter;
import dev.webfx.stack.db.query.cli.RunLog;
import dev.webfx.stack.db.query.cli.Scratchpad;
import dev.webfx.stack.db.query.cli.SecondFactorChallenge;
import dev.webfx.stack.db.query.cli.SignIn;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
import dev.webfx.stack.db.query.cli.QueryParameters;
import org.kadampabookings.kbs.cli.analyze.DqlAnalyze;
import dev.webfx.stack.db.query.cli.SlotNames;
import one.modality.crm.shared.services.authn.ModalityUserPrincipal;
import one.modality.crm.shared.services.authn.AuthenticateWithCartCredentials;
import one.modality.crm.shared.services.authn.AuthenticateWithTotpCredentials;
import one.modality.crm.shared.services.authn.RequestDeviceLoginCredentials;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.History;
import org.jline.reader.impl.history.DefaultHistory;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.kadampabookings.kbs.cli.writescope.WriteProbe;
import org.kadampabookings.kbs.cli.writescope.WriteProbeFactory;
import org.kadampabookings.kbs.cli.writescope.CallerOwnPerson;
import org.kadampabookings.kbs.cli.writescope.WriteShapes;
import org.kadampabookings.kbs.cli.writescope.RollbackProof;
import org.kadampabookings.kbs.cli.writescope.WriteSweep;
import org.kadampabookings.kbs.cli.writescope.WriteSweepRunner;
import org.kadampabookings.kbs.cli.writescope.WriteVerdict;
import org.kadampabookings.kbs.cli.readscope.ColumnRules;
import org.kadampabookings.kbs.cli.readscope.Endpoints;
import org.kadampabookings.kbs.cli.readscope.EntryGuardReport;
import org.kadampabookings.kbs.cli.readscope.FieldCensus;
import org.kadampabookings.kbs.cli.readscope.FieldSweep;
import org.kadampabookings.kbs.cli.readscope.FieldSweepRunner;
import org.kadampabookings.kbs.cli.readscope.HttpRouteDiff;
import org.kadampabookings.kbs.cli.readscope.EntitySweep;
import org.kadampabookings.kbs.cli.readscope.Invariant;
import org.kadampabookings.kbs.cli.readscope.Probe;
import org.kadampabookings.kbs.cli.readscope.ReadPolicy;
import org.kadampabookings.kbs.cli.readscope.Probes;
import org.kadampabookings.kbs.cli.readscope.RehearsalMatrix;
import org.kadampabookings.kbs.cli.readscope.Scenario;
import org.kadampabookings.kbs.cli.readscope.ScenarioPlan;
import org.kadampabookings.kbs.cli.readscope.ScenarioRunner;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;
import org.kadampabookings.kbs.cli.readscope.Scenarios;

import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The KBS command-line client: asks a real caller's questions of a real server and asserts invariants.
 *
 * <h3>Named for the program, not for v1's content</h3>
 *
 * <p>Every probe this ships with is about read scope, so calling it a read-scope probe tool would be accurate
 * today and wrong by the second subject. The trajectory for it is the one use of direct database access that
 * survives closing that access off — running an arbitrary statement as a real caller — and {@code query -c}
 * already does that. At that point {@code probe} is one subcommand of several, so the subject-matter naming
 * lives where it costs nothing to be specific: inside, in {@link Probes}, {@link RehearsalMatrix} and
 * {@link Invariant}.
 *
 * <h3>What it is for</h3>
 *
 * <p>The read-authorisation arc has two kinds of instrument and neither can ask a question of a running server
 * as a real caller. The {@code *Check} programs assert rules offline and cannot see a runtime value; the
 * production census observes what happened and cannot ask anything — it waits for traffic. This is the third
 * kind, and the immediate reason for it is that the chat read-scope rehearsal can prove the scope does not
 * OVER-restrict and cannot prove it restricts: the support inbox's event picker only offers events the
 * operator holds, so the operator cannot ask about an event they should not see. A statement issued outside
 * the UI can.
 *
 * <h3>Where it starts</h3>
 *
 * <p>Not here: {@code Main-Class} is the platform's {@code ApplicationBooter}, as in every WebFX executable,
 * and {@link KbsCliJob} is what it reaches. The server a run talks to is supplied to the bus by
 * {@link KbsCliVariablesResolver} while the configuration is substituted, which is early enough because the
 * bus connects during the boot rather than lazily.
 *
 * <h3>Exit codes, because something will run this unattended</h3>
 *
 * <ul>
 *   <li>{@code 0} — every applicable invariant held, and at least one was evaluated.</li>
 *   <li>{@code 1} — an invariant was VIOLATED.</li>
 *   <li>{@code 2} — the run could not be made: a usage mistake, no session, a refused query, a wrong
 *       audience.</li>
 *   <li>{@code 3} — nothing could be evaluated (no baseline recorded, or a probe/statement with no
 *       invariant). The numbers are printed; nothing was asserted. A separate code from 0 on purpose — a
 *       rehearsal that quietly asserted nothing and exited zero is the failure shape this arc has already
 *       been misled by once.</li>
 * </ul>
 *
 * @author Claude Code
 */
public final class KbsCli {

    static final String DATA_SOURCE_ID = org.kadampabookings.kbs.cli.config.KbsDataSource.ID;
    static final int DEFAULT_LIMIT = 100;
    static final int DEFAULT_TIMEOUT_MILLIS = 30_000;

    static final int EXIT_OK = 0, EXIT_VIOLATED = 1, EXIT_ERROR = 2, EXIT_NOTHING_EVALUATED = 3;

    private KbsCli() {}

    /**
     * Runs one command and answers its exit code. Never throws: a usage mistake is a message and a code, not a
     * stack trace.
     *
     * <p>Called by {@link KbsCliJob}, which is what the platform's own {@code ApplicationBooter} reaches. There
     * is no {@code main} here — see that class for why, and for why it is the thing that ends the process.
     */
    public static int run(String[] args) {
        try {
            return dispatch(args);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println("✖ " + e.getMessage());
            return EXIT_ERROR;
        } catch (Exception e) {
            System.err.println("✖ " + e);
            return EXIT_ERROR;
        }
    }

    static int dispatch(String[] args) throws Exception {
        String command = args.length == 0 ? "help" : args[0];
        String[] rest = args.length == 0 ? new String[0] : Arrays.copyOfRange(args, 1, args.length);
        return switch (command) {
            case "help", "--help", "-h" -> {
                System.out.println(help());
                yield EXIT_OK;
            }
            case "probes" -> {
                System.out.println("Probes:\n");
                for (Probe probe : Probes.all())
                    System.out.println("  " + probe.describe() + "\n      " + probe.dql() + "\n");
                yield EXIT_OK;
            }
            case "rehearsal" -> {
                System.out.println(RehearsalMatrix.plan());
                yield EXIT_OK;
            }
            case "scenarios" -> {
                System.out.println("Scenarios:\n");
                for (Scenario scenario : Scenarios.all())
                    System.out.println("  " + scenario.describe() + "\n");
                yield EXIT_OK;
            }
            case "scenario" -> scenario(rest);
            case "sweep" -> sweep(rest);
            case "write-sweep" -> writeSweep(rest);
            case "write-shapes" -> writeShapes(rest);
            case "fields" -> fields(rest);
            case "signin" -> signIn(rest);
            case "device-login" -> deviceLogin(rest);
            case "guest" -> guestLogin(rest);
            case "signout" -> signOut(rest);
            case "status" -> status(rest);
            case "as" -> switchTo(rest);
            case "describe" -> describe(rest);
            case "forget-history" -> forgetHistory(rest);
            case "probe" -> probe(rest);
            case "query" -> query(rest);
            case "call" -> call(rest);
            case "endpoints" -> endpoints(rest);
            case "analyze" -> analyzeStatement(rest);
            case "repl" -> repl(rest);
            default -> throw new IllegalArgumentException(
                "Unknown command '" + command + "'. Try: help, probes, scenarios, rehearsal, signin,"
                + " device-login, guest, status, as, describe, probe, scenario, query, analyze, repl,"
                + " signout, forget-history.");
        };
    }

    // ---------------------------------------------------------------- commands

    private static int signIn(String[] args) throws Exception {
        CliArgs parsed = specFor("signin").parse(args);
        refuseStrayWords(parsed, "signin", 0);
        boolean withCode = parsed.flag("with-code");
        Path confDirectory = confDirectory(parsed);
        ServerEndpoint endpoint = endpointOf(parsed.required("server",
            "there is no default server, on purpose — a probe must say which one it asked"));
        Audience audience = audienceOf(parsed.required("audience",
            "a run must say which arm it is testing; see the help text"));
        String username = parsed.value("username", null);
        if (username == null)
            username = ConsolePrompt.readLine("Username: ");
        if (username == null || username.isBlank())
            throw new IllegalArgumentException("No username was given.");

        SessionCache cache = new SessionCache(confDirectory);
        // Before the connection and before the password prompt: a sign-in that cannot be cached where it is
        // going should cost the operator a sentence, not a password and a round trip.
        String slot = slotToWrite(parsed, cache, username, audience, SlotNames.Purpose.ORDINARY, endpoint);
        // AND BEFORE ANYTHING IS SENT, for a reason the anonymous paths met first and this one inherits.
        // CallerSession.signIn awaits the bus REPLY; the session itself lands by push, afterwards. What is
        // cached is then whatever token() reads - and token() reads live client state, which is exactly
        // where a session inherited from ~/.webfx sits. So with a leftover token for somebody else whose
        // audience happens to match the one asked for, confirmAudience() passes and this command caches
        // THAT token under THIS username: a live credential filed under the wrong name, for the cache's
        // whole TTL, with every later --as run acting as one person while printing another.
        //
        // The other minting commands are each covered already, which is how the gap showed: guest-login and
        // the second-factor step capture currentToken() and wait for one DIFFERENT from it, and device-login
        // is saved by a browser approval that takes minutes. Ordinary password sign-in neither waits nor
        // forgot - the one path where a push slower than this method is silently wrong rather than loudly.
        // Cleared here, the same race ends in a null token and a refusal that says so.
        CallerSession.forgetInheritedSession();
        // A verification code is read exactly as a password is - from a terminal, into a char[] this method
        // clears, never from the command line. It mints a session, so it IS a credential; that it is six
        // digits and dies in minutes makes it short-lived, not harmless.
        char[] secret = null;
        try (ClientRuntime runtime = connected(endpoint, parsed)) {
            // REQUESTING AND REDEEMING HAPPEN IN ONE RUN, and the server requires it. A code is looked up by
            // value AND by the loginRunId that asked for it - "the entry tab MUST be the request tab", which
            // is what stops two people sharing six digits in the same minute and is what makes the attempt cap
            // mean anything. Asking in one command and redeeming in another gave two runIds and an honest
            // "[LoginLinkUnrecognisedError] Magic link not found". So this command asks, then waits with the
            // connection open while somebody fetches the code.
            if (withCode) {
                SignIn.sendVerificationCode(username, endpoint, audience, timeout(parsed));
                System.out.println("A verification code was sent to " + username + ".");
                System.out.println("This run must redeem it: the server ties a code to the run that asked for"
                                   + " it, so the code is useless to any other command. Waiting.");
            }
            secret = ConsolePrompt.readPassword(
                (withCode ? "Verification code for " : "Password for ") + username + ": ");
            CallerSession session = withCode
                ? CallerSession.signInWithVerificationCode(username, secret, audience, timeout(parsed))
                : CallerSession.signIn(username, secret, audience, timeout(parsed));
            // The password has done its work and the next thing this command may do is ask for a SECOND
            // secret. Cleared here rather than only in the finally, so the two are never both in the heap
            // while somebody reads six digits off a phone.
            Arrays.fill(secret, '\0');
            secret = null;
            // A right password does not always sign anybody in: an account holding a confirmed factor gets
            // the pending marker, and the login is finished on this same connection or not at all.
            SecondFactorChallenge challenge = session.secondFactorChallenge();
            if (challenge != null)
                session = answerSecondFactor(challenge, username, audience, parsed);
            // The arm is confirmed and a wrong one signed out without being cached, in SignIn.accept,
            // which is the same ending the window and device-login use. See it for why that must not be
            // written twice.
            cache.store(slot, SignIn.accept(session, username, audience, endpoint, timeout(parsed)));
            System.out.println("Signed in as " + username + ", confirmed " + audience.optionValue()
                               + " (read back from the server's own token signature).");
            System.out.println("Cached as '" + slot + "' for "
                               + SessionCache.TTL_MILLIS / 60000 + " minutes in "
                               + cache.file() + " — a live session token; mode 600.");
            return EXIT_OK;
        } finally {
            if (secret != null)
                Arrays.fill(secret, '\0');
        }
    }

    /**
     * Finishes a password login that the server held for a second factor, with a code from the account's
     * authenticator app.
     *
     * <h3>Why six digits are enough here and a passkey is not</h3>
     *
     * <p>The challenge lists the factors THIS ACCOUNT holds. {@code totp} is a number a person reads off a
     * phone, and a terminal is a fine place to type one; {@code pk} is a WebAuthn assertion, which no Java
     * client can produce and which this tool has never pretended to. So an account enrolled in TOTP signs in
     * here, with an ORDINARY back-office session — not a device login, not restricted, able to write — and
     * an account enrolled only in a passkey is told to use {@code device-login}, which still exists for
     * exactly that and is unchanged. Nothing is relaxed to make this work: the server asks the same
     * question it asks a browser, and this answers it.
     *
     * <h3>The code is typed, never passed</h3>
     *
     * <p>Read at a prompt like a password, into a {@code char[]} cleared on the way out, and deliberately
     * NOT an option: an option lands in the shell history, in a script, in {@code ps}. It mints a session,
     * so it is a credential; that it is six digits and dies in thirty seconds makes it short-lived, not
     * harmless. It is not printed, not logged, not cached, and not put in any message this command raises —
     * the only thing the operator is ever told back is whether it was accepted.
     *
     * <h3>Why the retries are the server's number and not ours</h3>
     *
     * <p>The held login carries its own budget and spends an attempt BEFORE it looks at the code, so a
     * client cannot buy tries by hanging up. This loop asks for at most the attempts the challenge said were
     * left, and stops at once when the server says they are gone: guessing past that point only lengthens
     * the per-account lockout for whoever owns the phone. A mistyped code is otherwise the ordinary case,
     * and making it cost the password again would be an invitation to put the password somewhere.
     *
     * <h3>Nothing is cancelled when this gives up</h3>
     *
     * <p>The held login is keyed by this run's id, so nobody else can reach it; it is spent, or it expires
     * in the minutes the challenge named. A cancel call would be one more thing to get wrong on the path
     * where something has already gone wrong.
     *
     * @return the signed-in session, whose arm the caller still has to confirm as every other way in does
     */
    private static CallerSession answerSecondFactor(SecondFactorChallenge challenge, String username,
                                                    Audience audience, CliArgs parsed) {
        String unanswerable = unanswerableSecondFactor(challenge);
        if (unanswerable != null)
            throw new IllegalStateException(unanswerable);
        System.out.println();
        System.out.println("The password was accepted. This account presents a second factor before it is signed"
                           + " in, so nothing has been minted yet.");
        System.out.println("Open the authenticator app for " + username + " and type the current code. It is not"
                           + " echoed, not logged and not cached.");
        // The held login's own deadline, said out loud: past it the codes stop being accepted and the
        // password has to be typed again, and somebody hunting for a phone deserves to know they are on a
        // clock. It is the server's number, clamped on the way in — which is what makes printing it safe.
        System.out.println("This login is held for about " + challenge.expiresInSeconds() / 60 + " minutes;"
                           + " after that it starts again from the password.");
        int attempts = challenge.attemptsRemaining();
        for (int attempt = attempts; attempt >= 1; attempt--) {
            char[] code = ConsolePrompt.readPassword(
                "Authenticator code (" + attempt + " attempt" + (attempt == 1 ? "" : "s") + " left): ");
            // Captured BEFORE the call, for the reason awaitPushedSession's four-argument overload exists:
            // the gateway mints and pushes within the same call, so the session can land before the wait
            // begins, and a "before" read afterwards is already the new token.
            String tokenBefore = CallerSession.currentToken();
            boolean accepted = false;
            try {
                // The same run, the same connection, the same run id: the server looks the held login up by
                // it, so this cannot be done by a second command and is not meant to be. The code reaches the
                // wire as a String because the credentials record and the serial codec both require one —
                // the same unavoidable window the password has, and no wider.
                CallerSession.callWithAudience(new AuthenticateWithTotpCredentials(new String(code)), audience,
                                               timeout(parsed), "Answering the second factor");
                accepted = true;
            } catch (RuntimeException e) {
                // CONTAINS, not startsWith or equals: the bus prepends "Server error: " to every failure and
                // this client wraps it again with what it was doing, so an anchored match would never fire
                // and every refusal would read as retryable.
                if (isSecondFactorAttemptsExhausted(e.getMessage()))
                    throw new IllegalStateException(
                        "That login has no attempts left. The account's codes are locked for a few minutes;"
                        + " run 'signin' again after that.");
                if (!isWrongSecondFactorCode(e.getMessage()))
                    throw e; // a timeout, a transport failure, a server that does not know this credential
                System.out.println("That code was not accepted. A code is good for about thirty seconds — wait"
                                   + " for the next one rather than retyping this one.");
            } finally {
                // Cleared on every path out, accepted or refused: the window is the length of one call.
                Arrays.fill(code, '\0');
            }
            if (accepted) {
                // Outside the catch on purpose, so a delivery failure here is reported as itself rather than
                // being read for a refusal code it will never carry.
                CallerSession session = CallerSession.awaitPushedSession(username, audience, timeout(parsed),
                                                                         tokenBefore);
                if (session == null)
                    throw new IllegalStateException(
                        "The code was accepted but no session arrived. The gateway pushes it to this run's"
                        + " address, so this is a delivery failure rather than a refusal — a refused code"
                        + " fails the call with its reason.");
                return session;
            }
        }
        throw new IllegalStateException(
            "That code was not accepted, and this login has no attempts left. Run 'signin' again.");
    }

    /**
     * The two refusals the second-factor step answers with, as the server spells them
     * ({@code ModalityAuthenticationI18nKeys}). One is "try again", the other is "stop", and telling them
     * apart by their key is the only way: the sentences beside them are for a person to read and are
     * translated, while the key is a wire constant the server's own comment calls fixed.
     */
    static final String SECOND_FACTOR_CODE_KEY = SignIn.SECOND_FACTOR_CODE_KEY;
    static final String SECOND_FACTOR_ATTEMPTS_EXCEEDED_KEY = SignIn.SECOND_FACTOR_ATTEMPTS_EXCEEDED_KEY;

    /**
     * Whether a refusal means "that code was wrong, try another".
     *
     * <h3>CONTAINS, and the one line of this that has already cost a feature twice</h3>
     *
     * <p>The key arrives buried. The server fails with {@code "[AuthnSecondFactorCodeError] That code was
     * not accepted"}, the bus prepends {@code "Server error: "} to every failure it carries, and this client
     * wraps that again with what it was doing. An {@code equals} or a {@code startsWith} on the key would
     * therefore never fire — and the failure is silent in the worst direction: every refusal would fall
     * through to "a transport failure" and be rethrown, so a single mistyped digit would end the command
     * instead of asking again.
     */
    static boolean isWrongSecondFactorCode(String refusal) {
        return SignIn.isWrongSecondFactorCode(refusal);
    }

    /**
     * Whether a refusal means "this login is finished, start again" — the per-account budget or the held
     * login's own is gone. Matched the same way and for the same reason as {@link #isWrongSecondFactorCode}.
     *
     * <p>Checked FIRST, because guessing on past it is not merely useless: the per-account cap locks the
     * account's codes for fifteen minutes, so retrying lengthens a lockout for whoever owns the phone.
     */
    static boolean isSecondFactorAttemptsExhausted(String refusal) {
        return SignIn.isSecondFactorAttemptsExhausted(refusal);
    }

    /**
     * Why this terminal cannot answer this challenge, or null when it can.
     *
     * <p>The challenge lists the factors the ACCOUNT holds, not the kinds the server can verify, so this is
     * a fact about who is signing in. A code can be typed; a passkey assertion cannot be produced by any
     * Java client, and pretending otherwise would prompt for six digits that cannot be right, spend one of
     * five attempts proving it, and report a wrong code to somebody who typed the only code they have.
     */
    static String unanswerableSecondFactor(SecondFactorChallenge challenge) {
        if (challenge.offersTotp())
            return null;
        return "The password was accepted, and this account must present a second factor that is not a code: "
               + challenge.methodsText() + ". No Java client can produce a passkey assertion. Run 'device-login'"
               + " instead — the operator approves this terminal in a browser, where the passkey lives, and the"
               + " server mints a separate read-only session for it.";
    }

    /**
     * Asks a person to approve this terminal in a browser, and waits for the session they grant.
     *
     * <h3>Why this exists when `signin` already works</h3>
     *
     * <p>The accounts most worth probing are the ones a password cannot reach. A mailbox is deliberately not
     * a second factor — the server answers a factored account's emailed login with a recovery-only session,
     * which the audience assertion then refuses to probe the back office with — so an account holding a
     * factor has to present one, and what this tool can present depends on WHICH factor it is.
     *
     * <p><b>Since `signin` learned to answer a code, this is no longer the only route — and it is still the
     * only one for a passkey.</b> {@code signin} now completes a login whose challenge offers {@code totp}:
     * the operator types six digits and gets an ORDINARY session, able to write. No Java client can produce
     * a WebAuthn assertion, so an account enrolled only in a passkey cannot be reached that way at all, and
     * this command is how it is reached — by having the operator authenticate where their factor lives.
     *
     * <p>The two are not interchangeable where it matters. What this mints is a RESTRICTED principal:
     * read-only at the gate every write passes through, thirty minutes, its own method code, revocable. A
     * {@code signin} answered with a code is the account's own session with nothing taken away. So this
     * stays the command for a passkey-only account, for a session deliberately limited, and for approving a
     * terminal somebody else is sitting at — and none of that changed when the other one grew.
     *
     * <h3>Nothing is copied, and nothing is polled</h3>
     *
     * <p>The browser's own session never leaves the browser. The server mints a SEPARATE one — read-only,
     * thirty minutes, its own method code — and pushes it to this run's address. So there is no second
     * command to collect it with and no interval to wait between: this process holds its connection open
     * and watches its own session state. See {@code CallerSession.awaitPushedSession}.
     *
     * <h3>The code is printed and never sent anywhere else</h3>
     *
     * <p>It is the control, not a convenience. The operator reads it here and types it there, and an
     * attacker who has started their own request cannot make somebody approve it by asking, because their
     * request carries a different code.
     *
     * <h3>Where the approval page is, and why this run will not guess</h3>
     *
     * <p>The page is a BACK-OFFICE route, and the back office is rarely the origin a run connects to: the
     * bus is reached at the front-office host on staging and at :8080 in development, while the page is
     * served from {@code backoffice.*} and :5173. This used to print {@code <connected origin>/device-login}
     * regardless, which was wrong in every configuration except the one where somebody happened to point
     * {@code --server} at the back office - and a printed link is exactly what a person follows without
     * looking, so being plausible and wrong is worse here than saying less.
     *
     * <p>So the page is NAMED by default, and printed as a link only when the operator says where their
     * back office is, with {@code --approval-origin}. It is still never taken from the reply: a server's
     * idea of where its back office lives is not something this client can check, and the control here is
     * precisely that the operator goes somewhere they already trust and types a code they read themselves.
     */
    /** The caller label for a guest. NEVER the email — see guestLogin. */
    static final String GUEST_CALLER = VisibilityDeclaration.Arm.GUEST_USERNAME;

    /**
     * Signs in as a GUEST: the identity a booking's own cart link buys.
     *
     * <h3>Why this identity and not another</h3>
     *
     * <p>Every other caller this tool can be is either a named person who signed in or nobody at all.
     * A guest is neither, and the read rules were not obviously written for it.
     *
     * <p><b>Since 2026-12-06 they are</b>: {@code GuestTierReadPolicy} lets a guest read the {@code public}
     * and {@code g} classes only, and a sweep with a guest slot judges it as the {@code g} arm
     * ({@code VisibilityDeclaration.Arm.GUEST}). The rest of this note is why that rule had to exist.
     *
     * <p>{@code NoPrincipalReadPolicy} governs "a caller who is nobody", and both of its arms ask
     * {@code LogoutUserId.isLogoutUserIdOrNull(userId)} — true for null and for the logout sentinel, and
     * FALSE for a {@code ModalityGuestPrincipal}, which is neither. So a guest is exempt from the closed
     * roots and from the bounded-only arm alike, by construction rather than by decision.
     *
     * <p>Whether that matters is a question about data, and the honest answer was that nobody had asked
     * it: the caller breakdown recorded in that policy's own javadoc — 2,278 user principals, 99
     * restricted, 245 signed-out, 120 anonymous — has no guest row at all. The write side knows about
     * guests ({@code PushSubscriptionWritePolicy}, {@code CallerLabel}); the read side never mentions one.
     * This command exists so the question is measured rather than argued from source.
     *
     * <h3>What a cart uuid is</h3>
     *
     * <p>Not a parameter — a credential. {@code ModalityGuestAuthenticationGateway} looks the cart up,
     * finds the booking-access magic link to redeem, validates it under the usual expiry and
     * password-closed rules, and only then mints a session. So this is a real sign-in and the uuid is what
     * buys it, which is why it is typed per run and never stored anywhere but the session cache that every
     * other sign-in uses.
     *
     * <p><b>The caller is recorded as "guest" and never as the address.</b> The server takes the same care
     * — {@code CallerLabel.of} maps a guest principal to the bare word so that no log line carries the
     * email — and a run log that leaked what this one learns would be a poor place to find it out.
     */
    private static int guestLogin(String[] args) throws Exception {
        CliArgs parsed = specFor("guest").parse(args);
        refuseStrayWords(parsed, "guest", 0);
        Path confDirectory = confDirectory(parsed);
        ServerEndpoint endpoint = endpointOf(parsed.required("server",
            "there is no default server, on purpose — a probe must say which one it asked"));
        // DEFAULTED, not implied. A guest is a front-office identity in every product sense -- the cart
        // page is where a booking link lands -- but the SERVER does not enforce that:
        // ModalityGuestAuthenticationGateway mints SessionAudience.ofBackofficeFlag(
        // ThreadLocalStateHolder.isBackoffice()), and that flag is whatever the CLIENT declared
        // (ClientSideStateSessionSyncer sets it from the client's own session state). So asking for
        // back-office as a guest is a question the server will answer, and removing the option would have
        // this tool assert front-office on the operator's behalf while hiding that the other arm exists.
        //
        // A default is different from an assumption because the result is READ BACK: the confirmation
        // below prints the arm from the token's own signature, so a defaulted front-office is stated
        // rather than presumed, and a server that minted something else would say so.
        String askedArm = parsed.value("audience", Audience.FRONT_OFFICE.optionValue());
        Audience audience = audienceOf(askedArm);
        SessionCache cache = new SessionCache(confDirectory);
        // Settled before the cart link is even typed, for the reason signIn gives.
        String slot = slotToWrite(parsed, cache, GUEST_CALLER, audience, SlotNames.Purpose.GUEST_SESSION, endpoint);
        // READ AS A PASSWORD IS, never from the command line — the rule this file already states for a
        // verification code, and for the same reason: this string MINTS A SESSION, so it is a credential
        // whatever else it is. As an option it went into the shell's history for good and stood in `ps`
        // for the life of the run. It remains a bearer value that travels in /cart/<uuid> links by design,
        // which is why this is a speed bump rather than a claim that it is password-grade.
        //
        // No flag to bypass the prompt, as signIn has none: an escape hatch for scripting is exactly how
        // the value gets back onto a command line, and nothing here runs unattended.
        char[] cartSecret = null;
        try (ClientRuntime runtime = connected(endpoint, parsed)) {
            cartSecret = ConsolePrompt.readPassword("Cart uuid (from the booking's link): ");
            if (cartSecret == null || cartSecret.length == 0)
                throw new IllegalArgumentException(
                    "No cart uuid given. A guest session is bought with a booking's cart link and there is"
                    + " no other way into one: the server redeems the booking-access link behind it.");
            String cartUuid = new String(cartSecret);
            // The gateway answers the call with an empty string and PUSHES the session, as the device
            // login does — but within the SAME call, because no person has to read anything first. So the
            // "before" token is captured before asking: capture it after, as the three-argument wait does,
            // and a session that has already landed is indistinguishable from one that never came.
            // SAID BEFORE IT HAPPENS. Redeeming is not a read: GuestBookingAccess.linkToRedeem mints and
            // attaches a booking-access link when the cart has none, or has one for an address its
            // bookings no longer carry. Every other command in this tool only reads, so an operator has no
            // reason to expect otherwise unless told.
            System.out.println("Redeeming a cart link. NOTE: this can WRITE — the server mints and attaches"
                               + " a booking-access link when the cart has none. Staging, not production.");
            String tokenBefore = CallerSession.currentToken();
            CallerSession.callWithAudience(new AuthenticateWithCartCredentials(cartUuid), audience,
                                           timeout(parsed), "Redeeming a cart link");
            CallerSession session = CallerSession.awaitPushedSession(GUEST_CALLER, audience, timeout(parsed),
                                                                     tokenBefore);
            if (session == null)
                throw new IllegalStateException(
                    "The cart link was accepted but no session arrived. The gateway pushes it to this run's"
                    + " address, so this is a delivery failure rather than a refusal — a refused link fails"
                    + " the call above with its reason.");

            // The guest session's arm comes from the backoffice flag the CLIENT carried, and this
            // executable carries neither. SignIn.accept ends a session whose arm is not the one asked for
            // rather than caching it — see it for why that ending is written once.
            cache.store(slot, SignIn.accept(session, GUEST_CALLER, audience, endpoint, timeout(parsed)));
            System.out.println();
            System.out.println("Signed in as a guest, confirmed " + audience.optionValue()
                               + " (read back from the server's own token signature)."
                               + (parsed.value("audience", null) == null
                                      ? " No --audience was given, so front-office was asked for: the arm"
                                        + " the cart page uses. The server does not enforce it —"
                                        + " --audience back-office asks for the other."
                                      : ""));
            System.out.println("The address this identity belongs to is NOT printed and NOT logged; the"
                               + " caller is recorded as \"" + GUEST_CALLER + "\", as the server records it.");
            System.out.println("Cached as '" + slot + "' in " + cache.file()
                               + " — a live session token; mode 600.");
            return EXIT_OK;
        } finally {
            if (cartSecret != null)
                Arrays.fill(cartSecret, '\0');
        }
    }

    private static int deviceLogin(String[] args) throws Exception {
        CliArgs parsed = specFor("device-login").parse(args);
        refuseStrayWords(parsed, "device-login", 0);
        Path confDirectory = confDirectory(parsed);
        ServerEndpoint endpoint = endpointOf(parsed.required("server",
            "there is no default server, on purpose — a probe must say which one it asked"));
        Audience audience = audienceOf(parsed.required("audience",
            "a run must say which arm it is testing; see the help text"));
        // What this run records about itself. The SERVER decides whose session it is, from whoever approves,
        // so this is a label and never a request: --label alice does not ask to become alice.
        //
        // IT USED TO BE --as, AND SLOTS TOOK THAT NAME AWAY. Leaving both meanings on one option would have
        // made `device-login --as me` quietly mean two things at once, and would have refused the free text
        // the label is for -- "David's laptop" is not a slot name. The slot is the better claim on the
        // word, because it means the same thing on every command; the label is particular to this one. When
        // a slot IS named and no label is, the slot name serves: having gone to the trouble of calling this
        // identity 'org-1', nobody wants it recorded as "(approved in a browser)".
        //
        // A DERIVED slot name does not serve as the label, and the sentence above says why: it is the
        // operator's trouble that earns it. Nobody called this identity 'bo' on purpose, and 'bo' as a
        // caller label says nothing the confirmed arm beside it does not.
        String namedSlot = slotOf(parsed);
        String label = parsed.value("label", namedSlot != null ? namedSlot : "(approved in a browser)");
        // A restricted-read session: one the server holds to a short list of configuration columns, because
        // what it reads is sent on to a model outside the organisation (docs/security/
        // no-personal-data-accounts.md). Asked for here; whether it IS one is read back from the server's
        // principal below, never taken from this flag.
        boolean restrictedRead = parsed.flag("restricted-read");

        SessionCache cache = new SessionCache(confDirectory);
        // Settled before anybody is asked to approve anything, for the reason signIn gives. The label is
        // what the slot will record, so it is what the occupancy check compares.
        String slot = slotToWrite(parsed, cache, label, audience, SlotNames.Purpose.ORDINARY, endpoint);

        try (ClientRuntime runtime = connected(endpoint, parsed)) {
            Object reply = CallerSession.callWithAudience(
                new RequestDeviceLoginCredentials(audience.backofficeFlag(), restrictedRead), audience,
                timeout(parsed),
                "Requesting a device login");
            DeviceLoginTicket ticket = DeviceLoginTicket.parse(reply);
            if (ticket == null)
                throw new IllegalStateException(
                    "The server did not answer with a device-login code. Is this build's device-login"
                    + " gateway deployed there?");

            // A WHOLE URL, ALWAYS. This used to print the path alone and explain, correctly, that the back
            // office is usually not the host --server points at -- while naming that host's origin in the
            // explanation. So it knew a candidate and withheld it, and the operator retyped a URL they
            // could have clicked. A wrong guess costs a 404; a code expires in five minutes, which is the
            // more expensive of the two, as it proved while this was being tested.
            // Validated through THIS class's wrapper, not by passing the raw value on: the wrapper is what
            // names --approval-origin in the refusal, and routing around it both lost that wording and left
            // DeviceLoginApprovalUrlCheck testing a method the command no longer called.
            DeviceLoginApproval.Link link =
                DeviceLoginApproval.of(endpoint, approvalOrigin(parsed.value("approval-origin", null)));
            String approvalOrigin = link.url();
            String explanation = link.explanation() == null ? null
                : link.explanation() + " Pass --approval-origin <url> if it is wrong.";
            System.out.println();
            System.out.println("  Open   " + approvalOrigin);
            System.out.println("  Type   " + ticket.code());
            System.out.println();
            if (explanation != null)
                System.out.println(explanation);
            System.out.println("Approve it as the person whose session you want. The code is this request's"
                               + " own — a code from anywhere else will not approve this one.");
            System.out.println("Waiting up to " + ticket.expiresInSeconds() / 60 + " minutes. Ctrl-C to stop.");

            // A little beyond the server's own expiry, so a request that lapses is reported as "nobody
            // approved it" rather than as this client giving up first — two different things to the person
            // reading, and only one of them is worth retrying immediately.
            long waitMillis = (ticket.expiresInSeconds() + 10) * 1000L;
            CallerSession session = CallerSession.awaitPushedSession(label, audience, waitMillis);
            if (session == null) {
                System.out.println();
                System.out.println("Nothing was approved. The request has expired; run this again for a new code.");
                return EXIT_NOTHING_EVALUATED;
            }

            // WHAT WAS GRANTED MUST BE WHAT WAS ASKED, in both directions, read from the principal the
            // server pushed. The server never answers a restricted-read request with an ordinary session;
            // this is the client not relying on that. The dangerous direction is the first: a session that
            // can read people, cached under a run that was told it could not. Ended server-side, not cached.
            boolean grantedRestrictedRead = session.userId() instanceof ModalityUserPrincipal principal
                                            && principal.isRestrictedRead();
            if (grantedRestrictedRead != restrictedRead) {
                session.signOut(timeout(parsed));
                throw new IllegalStateException(restrictedRead
                    ? "A restricted-read session was asked for and the server granted an ordinary one. It has"
                      + " been signed out and nothing was cached."
                    : "The server granted a restricted-read session to a request that did not ask for one."
                      + " It has been signed out and nothing was cached.");
            }

            // The arm comes from the APPROVING session, so a wrong one here is the honest outcome when a
            // factored account approves from the recovery-only session its mailbox buys. SignIn.accept
            // ends it server-side rather than caching it.
            // Recorded as restricted-read ONLY from what the server's principal said just above. The mark is
            // what later lets an unattended run present this session to a host that is neither staging nor
            // local (see unattendedProblem); every other session is refused there without a terminal.
            SessionCache.Entry accepted = SignIn.accept(session, label, audience, endpoint, timeout(parsed));
            cache.store(slot, grantedRestrictedRead ? accepted.asRestrictedRead() : accepted);
            System.out.println();
            System.out.println("Approved, confirmed " + audience.optionValue()
                               + " (read back from the server's own token signature).");
            System.out.println("READ-ONLY and capped at thirty minutes by the server, whatever this cache says.");
            if (restrictedRead)
                System.out.println("RESTRICTED-READ (read back from the server's principal): it may query the"
                                   + " listed configuration columns and nothing else, and every answer it is"
                                   + " given is logged by the server.");
            System.out.println("Cached as '" + slot + "' in " + cache.file()
                               + " — a live session token; mode 600.");
            return EXIT_OK;
        }
    }

    /** Where the back office serves the approval page. Composed here, never taken from the server's reply. */
    /**
     * Whether an origin looks like a back office, which decides how loudly a derived link is hedged.
     *
     * <p>A guess about a NAME, never about what the link does — the worst a wrong one costs is a page that
     * does not open. It exists so the common case, a run pointed at the back-office host itself, stops
     * being warned about a mismatch that is not there.
     */
    /**
     * This deployment's likely back-office origin for a front-office one, or null when there is no sensible
     * guess.
     *
     * <p>A GUESS, said so where it is printed, and only ever a link to click. It exists because the
     * alternative was printing the front office's own URL, which answers {@code /device-login} with a
     * "Coming Soon" page — and a placeholder is a worse answer than a wrong one, because it describes the
     * feature rather than the address.
     *
     * <p>Declines on localhost, bare IPs and single-label hosts: in development the back office is a port
     * rather than a subdomain, and a guess there would be wrong in a way that teaches nothing.
     */
    static String backOfficeGuess(String httpOrigin) {
        return DeviceLoginApproval.backOfficeGuess(httpOrigin);
    }

    static boolean looksLikeBackOffice(String origin) {
        return DeviceLoginApproval.looksLikeBackOffice(origin);
    }

    /**
     * The operator's back-office origin, checked before it is printed as something to follow.
     *
     * <p>The checking moved to {@link DeviceLoginApproval} when the window needed the same link. What stays
     * here is the WORDING: the shared class cannot know which option carried the value, and a refusal that
     * does not name the flag you typed is a refusal you have to go and look up.
     */
    static String approvalOrigin(String raw) {
        try {
            return DeviceLoginApproval.origin(raw);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                String.valueOf(e.getMessage()).replace("The approval origin", "--approval-origin"));
        }
    }

    /**
     * Ends sessions and removes their tokens: one slot with {@code --as}, otherwise ALL of them.
     *
     * <p><b>All, by default, and that is the conservative reading of what somebody means by "sign out".</b>
     * The risk a slot carries is a live token on a disk; the cost of ending one more session than intended
     * is signing in again. Leaving two tokens behind because the operator was in a third slot would get the
     * trade exactly backwards.
     *
     * <p>Server-side logout reaches the slots sharing the first one's server, because {@code BusService}'s
     * bus is a singleton and one process cannot hold connections to two. In practice every slot in a cache
     * is on one server — a repl refuses a line naming another, and comparing callers across servers answers
     * nothing — so this is a stated limit rather than a common case. Whatever it cannot reach is still
     * DELETED locally and said out loud, and expires within the access window.
     */
    private static int signOut(String[] args) throws Exception {
        CliArgs parsed = specFor("signout").parse(args);
        refuseStrayWords(parsed, "signout", 0);
        SessionCache cache = new SessionCache(confDirectory(parsed));
        String only = slotOf(parsed);
        List<SessionCache.Slot> slots = cache.slots(System.currentTimeMillis());
        if (only != null)
            slots = slots.stream().filter(slot -> slot.name().equals(only)).toList();
        if (slots.isEmpty()) {
            if (only != null) {
                // A named slot with no session may still be REMEMBERED -- the token expired, and the name,
                // username, arm and server were kept so a window could offer signing in again. Asking to
                // sign that slot out is asking for it to be forgotten, so it is, and the line says which
                // of the two happened rather than reporting "no session" over data that is still there.
                boolean remembered = cache.allSlots(System.currentTimeMillis()).stream()
                    .anyMatch(slot -> slot.name().equals(only));
                if (remembered) {
                    cache.clear(only);
                    System.out.println("'" + only + "' had no session left; its remembered sign-in is"
                                       + " forgotten.");
                } else {
                    System.out.println("No cached session in slot '" + only + "'.");
                }
                return EXIT_OK;
            }
            // Everything, which includes any remembered sign-in left in the file: signout means all of it.
            cache.clear();
            System.out.println("No cached session.");
            return EXIT_OK;
        }
        if (only == null)   // Everything, over one connection.
            return signOutEvery(parsed, cache, slots);
        SessionCache.Entry entry = slots.get(0).entry();
        String slotName = slots.get(0).name();
        // Read the server into RunServer's memo while the cache still exists. The bus configuration
        // substitutes its variables on READ, not once at boot, so the resolver is asked inside
        // ClientRuntime.connect() below — after the clear() on the next line. Before this call, signout
        // deleted the only record of its own server and then refused itself with "The bus configuration
        // resolved to ws://localhost:80 but wss://… was asked for", leaving the session open server-side.
        RunServer.endpoint();
        // Clear the local copy FIRST. If the server round trip fails, the token is already off this disk,
        // which is the half that can be guaranteed; a token still in a file after a failed logout is worse
        // than a session still open on a server that will expire it within the access window.
        cache.clear(slotName);
        ServerEndpoint endpoint = ServerEndpoint.parse(entry.server());
        if (endpoint == null) {
            // The cache recorded no usable server, so there is nothing to tell. Said plainly rather than
            // thrown: the local half - the only half this command can guarantee - has already been done.
            System.out.println("The cache is gone. It recorded no usable server, so the session was not ended"
                               + " server-side; it will expire on its own.");
            return EXIT_OK;
        }
        try (ClientRuntime runtime = connected(endpoint, parsed)) {
            CallerSession.restoreToSignOut(entry, timeout(parsed)).signOut(timeout(parsed));
            System.out.println("Signed out of '" + slotName + "', and its token is gone.");
        } catch (RuntimeException e) {
            System.out.println("The token for '" + slotName + "' is gone. The server was not reached ("
                               + e.getMessage() + "), so the session will expire on its own.");
        }
        sayWhoIsLeft(cache);
        return EXIT_OK;
    }

    /** Signs out of several slots over one connection, and deletes every token whatever the server says. */
    private static int signOutEvery(CliArgs parsed, SessionCache cache, List<SessionCache.Slot> slots)
            throws Exception {
        // The server is read into RunServer's memo while the cache still exists — the bus configuration
        // substitutes its variables on READ, so the resolver is asked inside connect(), after the clear.
        RunServer.endpoint();
        String server = slots.get(0).entry().server();
        ServerEndpoint endpoint = ServerEndpoint.parse(server);
        List<SessionCache.Slot> reachable = slots.stream()
            .filter(slot -> slot.entry().server() != null && sameEndpoint(slot.entry().server(), server))
            .toList();
        // LOCAL FIRST, and for every slot, reachable or not. See the single-slot path: a token still on
        // disk after a failed logout is worse than a session the server will expire on its own.
        cache.clear();
        for (SessionCache.Slot slot : slots)
            if (!reachable.contains(slot))
                System.out.println("'" + slot.name() + "' is on " + slot.entry().server()
                                   + ", which this process cannot also reach — its token is deleted and the"
                                   + " session will expire on its own.");
        if (endpoint == null) {
            System.out.println("The cache is gone. No usable server was recorded, so nothing was ended"
                               + " server-side; the sessions will expire on their own.");
            return EXIT_OK;
        }
        try (ClientRuntime runtime = connected(endpoint, parsed)) {
            for (SessionCache.Slot slot : reachable) {
                try {
                    CallerSession.restoreToSignOut(slot.entry(), timeout(parsed)).signOut(timeout(parsed));
                    System.out.println("Signed out of '" + slot.name() + "'.");
                } catch (RuntimeException e) {
                    // One slot's token may already have been rejected; that is no reason to leave the rest
                    // of them open.
                    System.out.println("'" + slot.name() + "' was not ended server-side (" + e.getMessage()
                                       + "); it will expire on its own.");
                }
            }
        } catch (RuntimeException e) {
            System.out.println("The cache is gone. The server was not reached (" + e.getMessage()
                               + "), so the sessions will expire on their own.");
        }
        System.out.println("Every token is gone from " + cache.file() + ".");
        return EXIT_OK;
    }

    /**
     * After a sign-out, who you can still be — and whether you are anybody right now.
     *
     * <p><b>Asked rather than assumed.</b> The first version said "NOBODY is current" unconditionally,
     * which is true only when the slot signed out of was the current one. Signing out of a slot you were
     * not using told you that you had become nobody while you were still somebody — and a tool whose whole
     * claim is that it always says who is asking cannot afford to be wrong about that in the one message
     * that exists to say it. Found on staging, where the previous repl had left a different slot current.
     */
    private static void sayWhoIsLeft(SessionCache cache) throws Exception {
        String available = liveSlots(cache);
        if (available == null)
            return;
        if (cache.load(System.currentTimeMillis()) != null) {
            System.out.println("Still held: " + available + ". Current: " + cache.currentSlot() + ".");
            return;
        }
        System.out.println("Still held: " + available + ". NOBODY is current until you choose: 'as <slot>',"
                           + " or --as <slot> on one command.");
    }

    /**
     * Who you can be, and who you are.
     *
     * <p>Every slot is listed rather than only the current one, because the question this answers is "which
     * of these am I about to ask as?" — and a list showing one identity cannot answer it. The current slot
     * is marked, and when NOBODY is current (which is what signing out of a slot leaves behind) that is
     * stated rather than left to be inferred from the absence of a mark.
     */
    private static int status(String[] args) throws Exception {
        CliArgs parsed = specFor("status").parse(args);
        refuseStrayWords(parsed, "status", 0);
        // WHAT THIS RUN ASKS AS, not only what the file holds. The two diverge in exactly one place -- an
        // anonymous run with sessions cached -- and there they read as a contradiction: the prompt says
        // 'anonymous@kbs>' while this printed '* bo', both true, about different things. A tool whose
        // claim is that it always says who is asking cannot leave the operator to reconcile that.
        boolean anonymous = parsed.flag("anonymous");
        SessionCache cache = new SessionCache(confDirectory(parsed));
        List<SessionCache.Slot> slots = cache.slots(System.currentTimeMillis());
        if (slots.isEmpty()) {
            System.out.println(anonymous
                                   ? "This run is anonymous, and nothing is cached either: every line runs"
                                     + " with no session. Run 'signin' from a terminal to have one."
                                   : "No usable cached session. Run 'signin' from a terminal.");
            return EXIT_OK;
        }
        long now = System.currentTimeMillis();
        System.out.println(anonymous
                               ? "Cached sessions — NONE of them is being presented, because this run is"
                                 + " anonymous:"
                               : "Cached sessions (* is current):");
        for (SessionCache.Slot slot : slots) {
            SessionCache.Entry entry = slot.entry();
            long leftSeconds = (SessionCache.TTL_MILLIS - (now - entry.storedAtMillis())) / 1000;
            // No star while anonymous: a mark meaning "current" beside a session nothing is using is the
            // whole confusion. The cache's choice is still worth naming, as what leaving would resume.
            System.out.println("  " + (!anonymous && slot.current() ? "* " : "  ") + slot.name()
                               + (anonymous && slot.current()
                                      ? "   ← what the cache would present: 'as " + slot.name()
                                        + "' leaves anonymous mode" : ""));
            System.out.println("      caller   " + entry.username());
            System.out.println("      audience "
                               + (entry.audience() == null ? "(unknown)" : entry.audience().optionValue())
                               + (entry.restrictedRead() ? "   restricted-read" : ""));
            // MARKED, not judged. The tool cannot know a host is production; it can say that this one is
            // neither staging nor local, which is the fact worth noticing in a list where every other line
            // looks the same.
            System.out.println("      server   " + entry.server()
                               + (isRecognisedEnvironment(entry.server()) ? ""
                                      : "   ← neither staging nor local"));
            System.out.println("      expires  in " + leftSeconds + "s");
        }
        if (anonymous)
            System.out.println("  Every line runs with NO session, as a signed-out visitor.");
        else if (slots.stream().noneMatch(SessionCache.Slot::current))
            System.out.println("  NOBODY is current: every command refuses until you choose one with"
                               + " --as <slot>, or 'as <slot>' in a repl.");
        System.out.println("  file     " + cache.file() + " (no token is printed, ever)");
        return EXIT_OK;
    }

    /**
     * Switches which identity the following commands ask as.
     *
     * <p><b>A switch that cannot be made REFUSES</b>, naming what is live, and leaves the current slot
     * exactly as it was. Falling through to the previous identity is the whole hazard of holding several:
     * every line after the failed switch would answer, correctly and plausibly, as somebody the operator
     * believed they had left. That is the shape of the leak found on 2026-11-28, where an anonymous probe
     * answered as whoever had last signed in — intermittent there, and it would be every line here.
     *
     * <p><b>The switch itself is local, and does not ask the server anything.</b> It writes a name; the
     * identity arrives on the next command, because every probe and query calls
     * {@code CallerSession.restore} on the cached entry before it runs — which is also where the token is
     * verified, so a slot the server has since rejected is reported by the first command that uses it, not
     * by this one. That is a deliberate limit rather than an oversight: {@code as} has to work outside a
     * repl too, where there is no connection to verify against, and a command that sometimes connected and
     * sometimes did not would be a command nobody could predict the cost of.
     *
     * <p>What it does check is that there IS a live session in that slot, which is the failure worth
     * catching at the moment of switching: it is the difference between "you are now org-1" and a prompt
     * quietly still naming somebody else.
     */
    private static int switchTo(String[] args) throws Exception {
        CliArgs parsed = specFor("as").parse(args);
        refuseStrayWords(parsed, "as", 1);
        String slot = parsed.positional(0, null);
        if (slot == null)
            throw new IllegalArgumentException("'as' takes a slot name, or '" + ANONYMOUS_CALLER
                                               + "'. 'status' lists what is held.");
        SessionCache cache = new SessionCache(confDirectory(parsed));
        if (ANONYMOUS_CALLER.equals(slot))      // Handled by the repl, which owns the flag it sets.
            throw new IllegalStateException("'as " + ANONYMOUS_CALLER + "' works inside a repl. For a single"
                                            + " command, use --anonymous --server <url>.");
        String problem = SessionCache.slotNameProblem(slot);
        if (problem != null)
            throw new IllegalArgumentException(problem);
        SessionCache.Entry entry = cache.load(System.currentTimeMillis(), slot);
        if (entry == null) {
            String available = liveSlots(cache);
            throw new IllegalStateException("No live session in '" + slot + "'"
                + (available == null ? ". Nothing is held; run 'signin'." : ". These are: " + available + "."));
        }
        cache.makeCurrent(slot);
        System.out.println("Now asking as '" + slot + "' (" + entry.username() + ", "
                           + (entry.audience() == null ? "unknown arm" : entry.audience().optionValue())
                           + ") on " + hostLabel(entry.server())
                           + (isRecognisedEnvironment(entry.server()) ? "" : " — neither staging nor local")
                           + ".");
        return EXIT_OK;
    }

    /**
     * What the model holds: the classes a statement may name, and what a class's fields are called.
     *
     * <h3>It asks nothing of a server, which is the point</h3>
     *
     * <p>The model is a snapshot resource in this build, decoded at boot because statements are compiled
     * against it anyway. So this answers with no session, no connection and no network — it is the one
     * command that works before you have signed in to anything, which is exactly when somebody needs to
     * know what a field is called.
     *
     * <h3>Spelled by the same code as the window</h3>
     *
     * <p>The four columns are {@link DomainModelDescription}'s, and the window's browser draws those same
     * four from the same method. Two renderings of one model drift: one learns that a type can throw and
     * the other does not, and from then on a field reads differently depending on which tool was opened.
     *
     * <h3>Model, not database — and an absence here looks like a table that does not exist</h3>
     *
     * <p>A table with no entity class does not appear at all, so "it is not in describe" and "it is not in
     * the database" are indistinguishable from the output. That is why the listing and the no-match
     * refusal both name {@code scripts/kbs-database-structure.sql}, which is the authority for tables,
     * rather than leaving it to a help text nobody re-reads.
     */
    private static int describe(String[] args) {
        CliArgs parsed = specFor("describe").parse(args);
        refuseStrayWords(parsed, "describe", 1);
        List<DomainClass> all = DomainModelDescription.classes(DATA_SOURCE_ID);
        if (all.isEmpty())
            throw new IllegalStateException("The domain model is not loaded, so there is nothing to"
                + " describe — which is a fault in this build, not something you did: the snapshot is a"
                + " resource in it and needs no connection.");

        String wanted = parsed.positional(0, null);
        if (wanted == null) {
            printClassNames(all);
            System.out.println();
            System.out.println(all.size() + " classes. 'describe <name>' for one; 'describe <text>' for"
                               + " every class whose name contains it.");
            System.out.println(MODEL_NOT_DATABASE);
            return EXIT_OK;
        }

        DomainClass exact = DomainModelDescription.exactly(DATA_SOURCE_ID, wanted);
        List<DomainClass> matches = exact != null ? List.of(exact)
                                                  : DomainModelDescription.matching(DATA_SOURCE_ID, wanted);
        if (matches.isEmpty())
            throw new IllegalArgumentException("No class is named '" + wanted + "', and none contains it."
                + " 'describe' with no name lists all " + all.size() + ". " + MODEL_NOT_DATABASE);
        if (matches.size() > 1) {
            printClassNames(matches);
            System.out.println();
            System.out.println(matches.size() + " classes contain '" + wanted + "'. Name one for its fields.");
            return EXIT_OK;
        }

        DomainClass domainClass = matches.get(0);
        List<String[]> rows = DomainModelDescription.describeFields(domainClass);
        System.out.println(domainClass.getName()
            + (domainClass.getSqlTableName() == null ? "" : "  (table " + domainClass.getSqlTableName() + ")")
            + (exact == null ? "  — the only class containing '" + wanted + "'" : ""));
        ResultPrinter.printGrid(System.out, DomainModelDescription.FIELD_HEADERS, rows);
        System.out.println("(" + rows.size() + " field" + (rows.size() == 1 ? "" : "s")
            + ". 'expr' is a field the model computes rather than stores, which is also why its column is"
            + " blank. A column the model does not know is absent here, not from the table.)");
        return EXIT_OK;
    }

    /**
     * Class names across the width, because 140 of them one per line is a screenful nobody reads.
     *
     * <p>Each column is as wide as the longest name IN THAT COLUMN, not the longest in the list. With one
     * shared width, {@code AuthorizationOrganizationUserAccess} alone sets 36 characters for all of them
     * and 140 classes print in two columns down seventy lines; per-column it is four or five, and the
     * short names stay packed where they fall. Tried at six columns first and narrowed until the widest
     * line fits, which is also why a search returning three names prints them tidily rather than in a
     * grid sized for a class it did not return.
     */
    private static void printClassNames(List<DomainClass> classes) {
        List<String> names = classes.stream().map(DomainClass::getName).toList();
        for (int perLine = 6; perLine >= 1; perLine--) {
            int[] widths = columnWidths(names, perLine);
            int total = 0;
            for (int width : widths)
                total += width + 2;
            if (total <= 102 || perLine == 1) {
                StringBuilder line = new StringBuilder();
                for (int i = 0; i < names.size(); i++) {
                    int column = i % perLine;
                    line.append(column == 0 ? "" : "  ")
                        .append(String.format("%-" + widths[column] + "s", names.get(i)));
                    if (column == perLine - 1 || i == names.size() - 1) {
                        System.out.println("  " + line.toString().stripTrailing());
                        line.setLength(0);
                    }
                }
                return;
            }
        }
    }

    /** How wide each column has to be when a list is dealt across {@code perLine} of them. */
    private static int[] columnWidths(List<String> names, int perLine) {
        int[] widths = new int[perLine];
        for (int i = 0; i < names.size(); i++)
            widths[i % perLine] = Math.max(widths[i % perLine], names.get(i).length());
        return widths;
    }

    /** Said wherever an absence could be read as the database's rather than the model's. */
    private static final String MODEL_NOT_DATABASE =
        "This is the MODEL, not the database: a table with no entity class (series, mate_invite_token,"
        + " webauthn_credential, bo_device) is absent here entirely. For the tables themselves see"
        + " scripts/kbs-database-structure.sql.";

    /**
     * Runs a named scenario: its probes, as its callers, judged where they can be judged.
     *
     * <h3>What this command does not take</h3>
     *
     * <p>No {@code --as} and no {@code --anonymous}. A scenario NAMES its callers, and an option that
     * quietly overrode them would turn "these probes as these three" into something else under the same
     * name — which is the one thing a tool whose whole job is saying who asked must not do. To ask a
     * probe as somebody else, ask the probe: {@code probe <name> --as <slot>} exists for exactly that.
     *
     * <p>Parameter values ARE taken, because the event a question is asked about belongs to the run and
     * not to the catalogue. Every probe's parameter names become options, so a parameter added to a
     * probe needs no second edit here.
     *
     * <h3>{@code --dry-run}</h3>
     *
     * <p>Prints the plan and asks nothing. An analysing scenario over three callers is upwards of thirty
     * round trips with a minute's arm on each, so "what would this do" is a question worth being able to
     * ask before spending that — and it is the only half of a run that works with nothing signed in.
     */
    private static int scenario(String[] args) throws Exception {
        CliArgs.Spec spec = specFor("scenario");
        for (Probe anyProbe : Probes.all())
            for (String parameter : anyProbe.parameters())
                spec.option(parameter);
        CliArgs parsed = spec.parse(args);
        refuseStrayWords(parsed, "scenario", 1);

        String name = parsed.positional(0, null);
        if (name == null)
            throw new IllegalArgumentException("Which scenario? One of: " + Scenarios.names()
                                               + ". 'scenarios' describes each one.");
        Scenario scenario = Scenarios.byName(name);
        if (scenario == null)
            throw new IllegalArgumentException("No scenario called '" + name + "'. One of: "
                                               + Scenarios.names() + ".");

        Map<String, Object> values = new LinkedHashMap<>();
        for (Probe anyProbe : scenario.probes())
            for (String parameter : anyProbe.parameters()) {
                String supplied = parsed.value(parameter, null);
                if (supplied != null)
                    values.put(parameter, asParameter(supplied));
            }

        Path confDirectory = confDirectory(parsed);
        long now = System.currentTimeMillis();
        System.out.println(scenario.describe());
        System.out.println();

        if (parsed.flag("dry-run")) {
            printPlan(scenario, confDirectory, values, now);
            return EXIT_OK;
        }

        // --server matters only for a scenario with no slots to take a host from, so it is OPTIONAL here
        // and parsed only when given. endpointOf refuses null, which turned every scenario -- including
        // the ones that take their host from a signed-in slot, as they always have -- into "'null' is
        // not a server this tool can parse".
        String askedServer = parsed.value("server", null);
        ServerEndpoint asked = askedServer == null ? null : endpointOf(askedServer);
        String missing = ScenarioRunner.missingPreconditions(scenario, confDirectory, asked, now);
        if (missing != null) {
            // REFUSED before anything is asked, never half-run. A scenario that discovered on probe
            // seven that a slot had lapsed would report a verdict drawn from fewer callers than it
            // names, which reads exactly like a pass.
            System.out.println("✖ " + missing);
            System.out.println();
            printPlan(scenario, confDirectory, values, now);
            return EXIT_ERROR;
        }

        boolean confirmed = parsed.flag("confirm-personal-data");
        // A plan carries bound VALUES in clear -- Index Cond: (lower(email) = '...') -- so it is personal
        // data leaving the database by the same door rows use, and this output goes into a terminal
        // somebody is keeping. Counts and timings are free; the SQL and the plan are not.
        if (scenario.analyses() && !confirmed)
            System.out.println("Plans are summarised only. The SQL and the plan carry bound values in"
                + " clear, so pass --confirm-personal-data to print them.\n");

        int[] tally = new int[4];   // asked, refused, skipped, failed
        // Counted apart from the four above, and not printed line by line: a probe skipped because the
        // caller is on the other arm is the catalogue's shape, identical in every run, and a reader who
        // learns to skim four such lines skims the fifth, which might have been "no value was given for
        // <eventId>". The total still has to account for them, so they are counted, not dropped.
        int[] notApplicable = {0};
        boolean[] anyViolation = {false};
        boolean[] anyEvaluated = {false};
        // WHICH HOST, before any count. A transcript of a staging run and a production run were
        // otherwise identical apart from the numbers, and this tool is pointed at production
        // deliberately and legitimately -- what it must not do is look the same while doing it.
        ServerEndpoint where = ScenarioRunner.serverFor(scenario, confDirectory, asked, now);
        System.out.println("server   " + (where == null ? "(unknown)" : where.describe())
                           + (ServerEndpoint.isRecognisedEnvironment(
                                  where == null ? null : where.describe())
                              ? "" : "  — not a host this tool recognises"));
        System.out.println();
        List<ScenarioRunner.Outcome> outcomes = ScenarioRunner.run(
            scenario, confDirectory, asked, DATA_SOURCE_ID, timeout(parsed), values,
            endpoint -> connected(endpoint, parsed),
            outcome -> {
                if (outcome.step().structural()) {
                    notApplicable[0]++;
                    return;
                }
                printOutcome(outcome, scenario.analyses() && confirmed);
                tally[outcome.status().ordinal()]++;
                if (outcome.violated())
                    anyViolation[0] = true;
                if (outcome.verdicts().stream()
                           .anyMatch(v -> v.outcome() != Invariant.Verdict.Outcome.NOT_EVALUATED))
                    anyEvaluated[0] = true;
            });

        System.out.println();
        System.out.println(outcomes.size() + " step" + (outcomes.size() == 1 ? "" : "s") + ": "
            + tally[ScenarioRunner.Status.ASKED.ordinal()] + " asked, "
            + tally[ScenarioRunner.Status.REFUSED.ordinal()] + " refused, "
            + tally[ScenarioRunner.Status.SKIPPED.ordinal()] + " skipped, "
            + tally[ScenarioRunner.Status.FAILED.ordinal()] + " failed"
            + (notApplicable[0] == 0 ? "."
               : ", " + notApplicable[0] + " not applicable to the caller's arm (not listed above;"
                 + " --dry-run lists them)."));
        // Three endings, and the third is the one that matters most. A violation is a finding. A run
        // where NOTHING could be judged is not a pass -- it is the silence this arc was misled by, and
        // the exit code says so rather than letting a green zero stand for it. A skip is not a failure:
        // a probe nobody could ask is a question nobody asked, and a refusal is frequently the right
        // answer.
        if (anyViolation[0])
            return EXIT_VIOLATED;
        // A STEP THAT BROKE IS NOT A STEP THAT PASSED. These are this tool's own failures -- a bad
        // parameter, a restore that threw, a result of the wrong shape -- and they carry no verdicts, so
        // without this a run where six of nine steps threw and three held exited 0 and a pipeline went
        // green over it.
        if (tally[ScenarioRunner.Status.FAILED.ordinal()] > 0) {
            System.out.println(tally[ScenarioRunner.Status.FAILED.ordinal()]
                + " step(s) broke in this tool, so this run is incomplete whatever the verdicts say.");
            return EXIT_ERROR;
        }
        if (!anyEvaluated[0]) {
            System.out.println("Nothing was judged: every invariant answered that it could not be"
                + " evaluated, or no probe carried one. That is not a pass.");
            return EXIT_NOTHING_EVALUATED;
        }
        return EXIT_OK;
    }

    /**
     * The census: every entity in the model, counted as each caller, compared with what it answered last.
     *
     * <h3>Why this is not a scenario</h3>
     *
     * <p>{@link Scenarios} is built at class-initialisation and the domain model is read once the platform
     * is up, so a static sweep would be built from a model that had not loaded — silently empty, reporting
     * a clean run over nothing. {@link EntitySweep#scenario} builds it here instead, at the moment of the
     * run, and refuses an empty model rather than sweeping it.
     *
     * <p>It also keeps the generated probes out of {@link Probes#all()}, where 278 of them would swamp the
     * thirty curated questions in every listing and in every catalogue check.
     *
     * <h3>What the exit code means here</h3>
     *
     * <p>Not what it means for a scenario, and deliberately so. The sweep carries NO invariants, so
     * "nothing was judged" would be the answer to every run. What is judged is the DIFF: a root that
     * opened, closed or moved since the recorded census is the finding, and exit 1 is how a scheduled run
     * says so. With nothing recorded for this host there is nothing to compare, which is exit 3 and the
     * one case where the right next step is to record rather than to investigate.
     */
    /**
     * Asks what this caller may WRITE, table by table and verb by verb, changing nothing.
     *
     * <h3>How a write is measured without leaving it behind</h3>
     *
     * <p>Each step sends TWO statements as one batch: the write, and a copy of it whose id parameter
     * Postgres cannot read. Every statement of a batch is authorized before any executes, and a batch is
     * one transaction that rolls back whole — so a refused probe never runs, and an allowed one is undone
     * by its companion. {@link WriteProbe} carries the reasoning and the code it was read from.
     *
     * <h3>Three things it refuses to do</h3>
     *
     * <p><b>It will not run against an unrecognised host.</b> {@code isRecognisedEnvironment} answers
     * true for staging and local only, and treats everything else as the real thing — so a new
     * environment nobody taught it about is refused rather than swept. That is the right direction to be
     * wrong in for a command that writes.
     *
     * <p><b>It will not run without {@code --confirm-writes}.</b> Not because the writes last, but
     * because the operator should know they happen: several hundred authorized writes execute and roll
     * back, and several hundred refusals are recorded in the server's own logs.
     *
     * <p><b>It will not run until rollback has been demonstrated on THIS server.</b> The self-test is
     * the first thing it does, and a sweep starts only when a probe has been seen to execute and leave
     * the row unchanged. A self-test the caller was refused proves nothing and stops the run just as a
     * failure does — see {@link WriteSweepRunner#selfTest}.
     */
    /**
     * Runs the writes a member legitimately makes, in the shapes the rules accept.
     *
     * <p>The census writes one made-up column per class, so every member write rule refuses it and the
     * census reads "allowed 0" without having tried anything a member really sends. This sends the real
     * shapes, taken from the rules' own checks, and declares what each should get -- so a rule that has
     * stopped working shows up as a MISMATCH rather than as a number somebody has to interpret.
     *
     * <p>It needs no cleanup: every shape carries the census's poisoned companion, so an authorized
     * write executes and is then rolled back with the transaction.
     */
    private static int writeShapes(String[] args) throws Exception {
        CliArgs parsed = specFor("write-shapes").parse(args);
        refuseStrayWords(parsed, "write-shapes", 0);

        if (parsed.value("as", null) == null)
            throw new IllegalArgumentException("Name the caller with --as <slot>: this command writes,"
                + " and what it reports is true of ONE caller only. 'status' lists the slots held.");
        if (!parsed.flag("confirm-writes"))
            throw new IllegalArgumentException("This command WRITES. Each shape executes a real"
                + " statement and relies on its companion to roll the transaction back, and each"
                + " refusal is recorded in the server's own logs. Pass --confirm-writes to say so.");

        SessionCache.Entry entry = requireSession(new SessionCache(confDirectory(parsed)), slotOf(parsed));
        ServerEndpoint server = ServerEndpoint.parse(entry.server());
        String describe = server == null ? entry.server() : server.describe();
        String hostProblem = WriteSweep.hostRefusal(describe);
        if (hostProblem != null)
            throw new IllegalStateException(hostProblem);
        System.out.println("server   " + describe + "  — " + hostLabel(describe));
        System.out.println("caller   " + entry.username()
            + "  (" + armOf(entry).label() + ")");

        try (ClientRuntime runtime = connected(server, parsed)) {
            String confirmation = CallerSession.restore(entry, timeout(parsed)).confirmAudience();
            if (confirmation != null)
                throw new IllegalStateException(confirmation);

            DqlRunner reader = new DqlRunner(DATA_SOURCE_ID, timeout(parsed));
            DqlSubmitRunner writer = new DqlSubmitRunner(DATA_SOURCE_ID, timeout(parsed));
            WriteSweepRunner runner = new WriteSweepRunner(
                (probeStatement, probeParameters, companionStatement, companionParameters) ->
                    writer.runBatch(List.of(
                        new WriteBatch.Pending(probeStatement, probeStatement, probeParameters, -1),
                        new WriteBatch.Pending(companionStatement, companionStatement,
                                               companionParameters, -1))));

            // The caller's OWN ids are read as the caller: on a row-scoped table the first row this
            // caller can see is theirs, which is how the census found person 121 and document 574. The
            // ids that must NOT be theirs cannot be discovered that way -- that is the whole point of
            // the scope -- so they are given, never guessed. An invented id would be somebody's row.
            //
            // "The first row it can see is its own" holds only where the SCOPE makes it hold. A member
            // is row-scoped to itself; a back-office caller reads everybody, so this returned the lowest
            // id in the table -- a stranger -- and called every write against them "own person". A GUEST
            // reads the cart's person, which is not its own either, and its token says fo, so asking the
            // audience was not enough. Ask the arm, and claim ownership only where it is established.
            boolean memberCaller = ownRowsAreKnowable(entry);
            // WHO THIS CALLER IS comes from its own session, not from what it can read. The server
            // resolves the same thing the same way, from the principal, so the tool and the rule now
            // agree about who the caller is instead of inferring it from what came back.
            Integer ownPerson = CallerOwnPerson.of(entry.token());
            String noOwnPerson = CallerOwnPerson.whyNot(entry.token());
            // Attendance and Conversation are NOT in the session, but they hang off the person that
            // is: an attendance through its document line's document, a conversation through the
            // person it is about. Scoped that way they are the caller's own for ANY arm, instead of
            // whatever row happened to come back first.
            Map<String, Integer> own = new LinkedHashMap<>();
            Integer ownAttendance = scopedRowId(CallerOwnPerson.OWN_ATTENDANCE, ownPerson, reader);
            // Conversation IS row-scoped and enforced, so the first one this caller can read is one
            // they are in. A caller who is in none reads nothing here, and the positive half of the
            // chat rule is then left out rather than aimed at somebody else's thread.
            Integer ownConversation = scopedRowId(CallerOwnPerson.OWN_CONVERSATION, ownPerson, reader);
            if (memberCaller) {
                // The premise this replaced said a member's reads are row-scoped to itself, so the
                // first row it can read IS its own. Now that the own row is known independently, that
                // premise is testable instead of assumed -- and a disagreement is a read-scope finding,
                // not a write one: it means the read is seeing somebody else's row. Three extra reads
                // on the one arm where the claim is supposed to hold.
                warnIfScopeDisagrees("Person", ownPerson, rowIdOf("Person", reader, own));
                warnIfScopeDisagrees("Attendance", ownAttendance, rowIdOf("Attendance", reader, own));
                warnIfScopeDisagrees("Conversation", ownConversation,
                                     rowIdOf("Conversation", reader, own));
            }
            if (ownPerson != null)
                System.out.println("own      person " + ownPerson
                    + "  (named by this caller's own session, which is where the server looks too)");
            else
                System.out.println("own      person none — " + noOwnPerson + ".");
            System.out.println("         attendance " + ownAttendance + ", conversation "
                + ownConversation + "  (the ones hanging off that person, whoever is asking)");

            List<WriteShapes.Shape> shapes = WriteShapes.forCaller(ownPerson,
                intOrNull(parsed, "other-person"), ownAttendance,
                intOrNull(parsed, "other-attendance"), ownConversation,
                intOrNull(parsed, "other-conversation"));
            System.out.println();

            int matched = 0, mismatched = 0, readings = 0;
            for (WriteShapes.Shape shape : shapes) {
                WriteVerdict verdict = runner.ask(shape.probe());
                boolean ok = shape.matched(verdict);
                // These shapes declare what a MEMBER may write. Asked as anything else they are still
                // worth sending -- what a back-office caller or a guest may write is a real question --
                // but the answers are readings, and calling one a MISMATCH blames the server for
                // obeying a rule that was never about this caller.
                if (!memberCaller)
                    readings++;
                else if (ok)
                    matched++;
                else
                    mismatched++;
                System.out.println("  " + (!memberCaller ? "reading " : ok ? "ok      " : "MISMATCH")
                    + "  " + pad(verdict.allowed() ? "allowed" : "refused") + shape.name()
                    + (!memberCaller ? "   — not a verdict: this shape declares what a MEMBER may write"
                       : ok ? "   — " + shape.why()
                          : "   — expected " + (shape.expectAllowed() ? "allowed" : "refused")
                            + ", because " + shape.why()));
                if ((!ok && memberCaller) || verdict.outcome() == WriteVerdict.Outcome.REFUSED)
                    System.out.println("              " + firstLine(verdict.detail()));
                if (verdict.mustStop()) {
                    System.out.println();
                    System.out.println("✖ " + verdict.detail());
                    return EXIT_ERROR;
                }
            }

            System.out.println();
            if (memberCaller)
                System.out.println("         matched " + matched + "   MISMATCHED " + mismatched
                    + "   shapes " + shapes.size());
            else
                // Not a pass. Zero mismatches out of zero verdicts says nothing about anybody.
                System.out.println("         readings " + readings + "   VERDICTS 0"
                    + "   shapes " + shapes.size()
                    + "  — these declare what a MEMBER may write, and this caller is a "
                    + armOf(entry).label() + " one, so none of them was judged.");
            // Say what was NOT covered. A shape left out because its id was not given is not a pass.
            if (intOrNull(parsed, "other-person") == null)
                System.out.println("  not run: the ANOTHER-person halves — pass --other-person <id>.");
            if (intOrNull(parsed, "other-attendance") == null)
                System.out.println("  not run: media consumption against another attendance"
                    + " — pass --other-attendance <id>.");
            if (intOrNull(parsed, "other-conversation") == null)
                System.out.println("  not run: chat into another conversation"
                    + " — pass --other-conversation <id>.");
            if (ownPerson == null)
                System.out.println("  not run: the OWN-person halves — " + noOwnPerson + ".");
            if (ownPerson != null && ownAttendance == null)
                System.out.println("  not run: recording a view against the caller's OWN attendance —"
                    + " person " + ownPerson + " has none, so there was no attendance of theirs to"
                    + " record against.");
            if (ownPerson != null && ownConversation == null)
                System.out.println("  not run: posting into the caller's OWN conversation — person "
                    + ownPerson + " is the viewer of none, so there was no thread of theirs to post"
                    + " into.");
            System.out.println("  not run: PushSubscriptionRecipient, which needs the subscription's"
                + " generated key and so a two-statement batch the probe form does not build.");
            return mismatched == 0 ? EXIT_OK : EXIT_ERROR;
        }
    }

    /**
     * The first row of a statement scoped to one person, or null.
     *
     * <p>A refusal and an empty result are the same answer here — nothing to aim at — and the report
     * tells them apart by the note, not by failing the run.
     */
    private static Integer scopedRowId(String dql, Integer person, DqlRunner reader) {
        if (person == null)
            return null;
        try {
            DqlResult answer = reader.run(dql, new Object[]{person});
            if (answer.rowCount() > 0 && answer.value(0, 0) != null)
                return Integer.valueOf(String.valueOf(answer.value(0, 0)));
        } catch (RuntimeException e) {   // NumberFormatException is one of these
            return null;
        }
        return null;
    }

    /**
     * Says so when the first row a member can read is not the row that is actually its own.
     *
     * <p>That is what every OWN half used to be aimed by, so where it disagrees the old tool was
     * writing at somebody else while calling it "own" — and the finding belongs to the READ scope:
     * this class is supposed to be row-scoped to the caller on this arm.
     */
    private static void warnIfScopeDisagrees(String entity, Integer own, Integer firstReadable) {
        if (own != null && firstReadable != null && !own.equals(firstReadable))
            System.out.println("  ⚠ this caller's own " + entity + " is " + own + ", but the first one"
                + " it can READ is " + firstReadable + " — on this arm " + entity + " is supposed to be"
                + " row-scoped to the caller, so that read is seeing somebody else's row.");
    }

    /**
     * The arm a cached session is, by the rule the read sweep uses -- never the audience alone.
     *
     * @see VisibilityDeclaration.Arm#codeForSession(String, String)
     */
    static VisibilityDeclaration.Arm armOf(SessionCache.Entry entry) {
        return VisibilityDeclaration.Arm.ofCode(VisibilityDeclaration.Arm.codeForSession(
            entry.audience().tokenCode(), entry.username()));
    }

    /**
     * Whether "the first row this caller can see is its own" is true of this caller.
     *
     * <p>It is true of a member, whose Person, Attendance and Conversation reads are row-scoped to
     * itself. It is false of a back-office caller, which reads everybody, and false of a guest, which
     * reads the cart's person. For those two the own halves are left out rather than aimed at a
     * stranger and labelled "own".
     */
    static boolean ownRowsAreKnowable(SessionCache.Entry entry) {
        return armOf(entry) == VisibilityDeclaration.Arm.FRONT_OFFICE;
    }

    /** An integer option, or null when it was not given. */
    private static Integer intOrNull(CliArgs parsed, String name) {
        String raw = parsed.value(name, null);
        if (raw == null)
            return null;
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("--" + name + " takes a row id, not '" + raw + "'.");
        }
    }

    private static int writeSweep(String[] args) throws Exception {
        CliArgs parsed = specFor("write-sweep").parse(args);
        refuseStrayWords(parsed, "write-sweep", 0);

        List<DomainClass> allClasses = DomainModelDescription.classes(DATA_SOURCE_ID);
        List<DomainClass> classes = allClasses;
        List<String> only = new ArrayList<>(parsed.values("only"));
        if (!only.isEmpty()) {
            List<String> unknown = new ArrayList<>(only);
            classes.forEach(c -> unknown.removeIf(name -> name.equals(c.getName())));
            if (!unknown.isEmpty())
                throw new IllegalArgumentException("--only names " + String.join(", ", unknown)
                    + ", which the domain model has no class for. A sweep of nothing would report a"
                    + " clean run.");
            classes = classes.stream().filter(c -> only.contains(c.getName())).toList();
        }
        Map<String, String> declined = new LinkedHashMap<>();
        // THREE WAYS TO ASK, and they do not mix: each builds its own plan, because a run whose plan
        // came from two sources could not be summarised in one sentence. The ordinary sweep asks an
        // open question of every class; the other three ask whether a write that is supposed to be
        // impossible actually is, and their steps carry that expectation so an allow is a FINDING
        // rather than a result.
        // --mixed takes the default partner; --mixed-with names one. The default is not spelled out
        // here: it is whatever the one list of tables-without-people leads with.
        String mixedWith = parsed.value("mixed-with",
            parsed.flag("mixed") ? WriteSweep.defaultMixedPartner() : null);
        List<String> columns = new ArrayList<>(parsed.values("column"));
        String columnsOf = parsed.value("columns-of", null);
        boolean denied = parsed.flag("denied");
        // The guard is on MIXING the three, not on repeating one. Its first version counted --column
        // options as kinds and refused two of them while its own message said two were fine.
        int kinds = (columns.isEmpty() ? 0 : 1) + (columnsOf == null ? 0 : 1) + (denied ? 1 : 0);
        if (kinds > 1)
            throw new IllegalArgumentException("--column, --columns-of and --denied each build a whole"
                + " plan, so give one of them. Several --column options together are fine.");
        List<WriteSweep.Step> plan;
        if (!columns.isEmpty()) {
            plan = new ArrayList<>();
            for (String column : columns)
                plan.addAll(WriteSweep.columnPlan(allClasses, column));
            if (plan.size() < columns.size())
                throw new IllegalArgumentException("--column takes Class.field, e.g."
                    + " --column Site.asksForPassport. The field may be spelled as the model spells it"
                    + " or as the database does.");
            // A TYPO IS REFUSED NOW, not reported as a step that asked nothing. A named column is one
            // the operator chose on purpose; planning a dead step for a misspelling and exiting 0
            // would let a run report a clean sweep of a column that was never probed at all.
            for (WriteSweep.Step step : plan) {
                String why = WriteProbeFactory.namedRefusalFor(
                    classOf(allClasses, step.entity()), step.column());
                if (why != null)
                    throw new IllegalArgumentException("--column " + step.entity() + "."
                        + step.column() + ": " + why);
            }
        } else if (columnsOf != null) {
            DomainClass one = allClasses.stream().filter(c -> columnsOf.equals(c.getName())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("--columns-of names " + columnsOf
                    + ", which the domain model has no class for."));
            plan = WriteSweep.columnsOfPlan(one, new java.util.HashSet<>(parsed.values("allowing")));
        } else if (denied) {
            plan = WriteSweep.deniedPlan(classes);
        } else {
            plan = WriteSweep.planFor(classes, declined);
        }
        if (plan.isEmpty())
            throw new IllegalStateException("No step could be built, so there is nothing to ask.");
        DomainClass mixedClass = null;
        if (mixedWith != null) {
            if (columns.isEmpty())
                throw new IllegalArgumentException("--mixed-with pairs an allowed write with a denied"
                    + " one, so it needs the denied one: give --column Class.field as well.");
            final String named = mixedWith;
            mixedClass = allClasses.stream().filter(c -> named.equals(c.getName())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("--mixed-with names " + named
                    + ", which the domain model has no class for."));
            if (WriteProbeFactory.updateColumn(mixedClass) == null)
                throw new IllegalArgumentException("--mixed-with " + named + " has no text column to"
                    + " write, so it cannot supply the allowed half of the batch.");
            // NOT A TABLE THAT HOLDS PEOPLE. The allowed half writes marker text into a real row, and
            // though the batch is rolled back like every other probe, there is no reason for that text
            // to land in a person's row: the guard judges each statement on its own, so pairing with a
            // reference table measures exactly what pairing with Person would.
            if (!WriteSweep.mayPairInMixedBatch(named))
                throw new IllegalArgumentException("--mixed-with " + named + " is not one of the"
                    + " tables this may pair with. The allowed half writes into a real row, and these"
                    + " are the classes that hold no names, contact details or notes: "
                    + String.join(", ", WriteSweep.SELF_TEST_PREFERENCE) + ".");
        }

        System.out.println("plan     " + plan.size() + " steps over " + classes.size()
            + (classes.size() == 1 ? " class — " : " classes — ") + WriteSweep.statementCount(plan.size()) + " statements: one write"
            + " per step, and one companion meant to undo it.");
        // AFTER the plan line, not before it. Printed first, these two lines announced four
        // statements and were immediately followed by the plan saying two, leaving the reader to work
        // out which number the run would honour.
        if (mixedClass != null) {
            long mixedSteps = plan.stream()
                .filter(step -> step.target() == WriteSweep.Step.Target.NAMED).count();
            System.out.println("mixed    each step goes in ONE batch with an allowed write to "
                + mixedClass.getName() + "." + WriteProbeFactory.updateColumn(mixedClass) + ", to ask"
                + " whether a refusal covers the whole batch. The allowed half carries the poison, so"
                + " an unexpected allow still keeps nothing.");
            System.out.println("         sent in BOTH orders, denied write first and second, since a"
                + " guard that judged one position would pass one order and fail the other — "
                + (mixedSteps * 4) + " statements over " + mixedSteps
                + (mixedSteps == 1 ? " step, not the count above." : " steps, not the count above."));
        }
        boolean dryRun = parsed.flag("dry-run");
        if (!declined.isEmpty())
            System.out.println("declined " + declined.size() + " steps have no probe (a class with no"
                + " column of the kind that verb needs)"
                + (dryRun ? ", listed below." : "; --dry-run lists them."));

        if (dryRun) {
            System.out.println();
            for (WriteSweep.Step step : plan)
                System.out.println("  " + step);
            if (!declined.isEmpty()) {
                System.out.println();
                declined.forEach((key, why) -> System.out.println("  — " + key + ": " + why));
            }
            return EXIT_OK;
        }

        // NAME THE CALLER, ALWAYS. Every other census reads; this one writes, and its whole output is
        // a claim about ONE caller. Falling back to whichever slot happens to be current produces a
        // census attributed to the wrong identity -- which is what happened on the first real run: the
        // operator had signed in as fo, bo and super, and the sweep measured the guest that was
        // current, spending 22 refused statements to say nothing.
        if (parsed.value("as", null) == null)
            throw new IllegalArgumentException("Name the caller with --as <slot>: this command writes,"
                + " and what it reports is true of ONE caller only, so it will not fall back to"
                + " whichever session is current. 'status' lists the slots held."
                + " Use --as anonymous to mean a run with no session on purpose.");

        if (!parsed.flag("confirm-writes"))
            throw new IllegalArgumentException("This command WRITES. Each step executes a real statement"
                + " and relies on its companion to roll the transaction back, and each refusal is"
                + " recorded in the server's own logs. Pass --confirm-writes to say you mean it, or"
                + " --dry-run to see the plan without sending anything.");

        SessionCache.Entry entry = requireSession(new SessionCache(confDirectory(parsed)), slotOf(parsed));
        ServerEndpoint server = ServerEndpoint.parse(entry.server());
        String describe = server == null ? entry.server() : server.describe();
        String hostProblem = WriteSweep.hostRefusal(describe);
        if (hostProblem != null)
            throw new IllegalStateException(hostProblem);
        System.out.println("server   " + describe + "  — " + hostLabel(describe));
        System.out.println("caller   " + entry.username());

        try (ClientRuntime runtime = connected(server, parsed)) {
            CallerSession session = CallerSession.restore(entry, timeout(parsed));
            String confirmation = session.confirmAudience();
            if (confirmation != null)
                throw new IllegalStateException(confirmation);

            DqlRunner reader = new DqlRunner(DATA_SOURCE_ID, timeout(parsed));
            DqlSubmitRunner writer = new DqlSubmitRunner(DATA_SOURCE_ID, timeout(parsed));
            WriteSweepRunner runner = new WriteSweepRunner(
                (probeStatement, probeParameters, companionStatement, companionParameters) ->
                    writer.runBatch(List.of(
                        new WriteBatch.Pending(probeStatement, probeStatement, probeParameters, -1),
                        new WriteBatch.Pending(companionStatement, companionStatement,
                                               companionParameters, -1))));

            // THE CALLER THAT DEMONSTRATES ROLLBACK NEED NOT BE THE ONE MEASURED. Rollback is a
            // property of the SERVER's batch handling -- one batch is one transaction, and the poisoned
            // companion forces the abort -- not of who is calling. A caller refused everywhere can never
            // demonstrate it, and that is not hypothetical: the first ordinary-member run tried 42
            // classes, was refused on all 42 including the member's OWN person row, and so measured
            // nothing at all. Refusing to measure the least privileged caller in the system is the worst
            // possible place for this instrument to be blind. So the demonstration may be delegated --
            // and the census then says, in its own output, that it was.
            String selfTestSlot = parsed.value("self-test-as", null);
            boolean sameCaller = selfTestSlot == null || selfTestSlot.equals(slotOf(parsed));
            Map<String, Integer> selfTestRows = new LinkedHashMap<>();
            System.out.println();
            WriteSweepRunner.SelfTestResult selfTest;
            if (sameCaller) {
                selfTest = demonstrateRollback(classes, allClasses, reader, runner, selfTestRows);
            } else {
                SessionCache.Entry demonstrator =
                    requireSession(new SessionCache(confDirectory(parsed)), selfTestSlot);
                // Same server, or the demonstration says nothing about the server being measured.
                if (!demonstrator.server().equals(entry.server()))
                    throw new IllegalStateException("The self-test slot '" + selfTestSlot + "' is signed"
                        + " in to " + demonstrator.server() + " but the census runs against "
                        + entry.server() + ". A rollback shown on one server says nothing about"
                        + " another.");
                String demoRefusal = CallerSession.restore(demonstrator, timeout(parsed))
                                                  .confirmAudience();
                if (demoRefusal != null)
                    throw new IllegalStateException(demoRefusal);
                System.out.println("The rollback demonstration is DELEGATED to '" + selfTestSlot
                    + "' (" + demonstrator.username() + "), because the measured caller is not entitled"
                    + " to any write it could be shown with.");
                selfTest = demonstrateRollback(classes, allClasses, reader, runner, selfTestRows);
                // BACK TO THE MEASURED CALLER before a single census step. Everything after this point
                // must run as the caller the census is about, or the census is about someone else.
                String backRefusal = CallerSession.restore(entry, timeout(parsed)).confirmAudience();
                if (backRefusal != null)
                    throw new IllegalStateException(backRefusal);
            }
            System.out.println((selfTest.sweepMayRun() ? "✔ " : "✖ ") + selfTest.detail());
            if (!selfTest.sweepMayRun())
                return EXIT_ERROR;
            if (!sameCaller)
                System.out.println("  NOTE: rollback was shown under '" + selfTestSlot + "', not under "
                    + entry.username() + ". The server rolls a poisoned batch back regardless of who"
                    + " sends it, and any step that did commit would still be reported as committed --"
                    + " but this run did not demonstrate it as the caller it measures.");
            Map<String, Integer> firstRow = censusRowMemo(selfTestRows, sameCaller);

            System.out.println();
            List<WriteSweep.Answer> answers = new ArrayList<>();
            for (WriteSweep.Step step : plan) {
                Integer id = rowIdOf(step.entity(), reader, firstRow);
                // sweepProbe, not probeFor: the rule about when a missing row stops a question lives in
                // one place, so this and the window cannot drift apart about it.
                // BOTH ORDERS when the batch is mixed. A guard that judged only the first statement,
                // or only the one it expected, would pass one order and fail the other; sending one
                // order and reporting it as "batches are refused" would be the exact mistake this
                // probe exists to catch.
                List<WriteProbe> probes = new ArrayList<>();
                if (mixedClass != null && step.target() == WriteSweep.Step.Target.NAMED) {
                    Integer allowedId = rowIdOf(mixedClass.getName(), reader, firstRow);
                    if (id != null && allowedId != null)
                        for (boolean deniedFirst : new boolean[]{false, true})
                            probes.add(WriteProbeFactory.mixedBatchProbe(mixedClass, allowedId,
                                classOf(allClasses, step.entity()), step.column(), id, deniedFirst));
                } else {
                    probes.add(WriteProbeFactory.sweepProbe(classOf(classes, step.entity()), step, id));
                }
                WriteProbe probe = probes.isEmpty() ? null : probes.get(0);
                if (probe == null) {
                    // WHY there is no probe, and the two reasons are not the same thing. A missing row
                    // is this caller's reach; a column this tool will not write is the plan asking for
                    // something unanswerable. Reporting the second as "no row" sent a reader looking
                    // for a visibility problem that was not there.
                    String why = step.target() == WriteSweep.Step.Target.NAMED
                        ? WriteProbeFactory.namedRefusalFor(classOf(allClasses, step.entity()), step.column())
                        : null;
                    boolean probeless = why != null;
                    if (why == null)
                        why = "No row of " + step.entity() + " this caller can see, so there was"
                            + " nothing to aim at.";
                    answers.add(probeless
                        ? WriteSweep.Answer.notProbed(step, why)
                        : new WriteSweep.Answer(step, null, why));
                    System.out.println("  no-probe  " + step + "   — " + firstLine(why));
                    continue;
                }
                // ONE PASS over however many probes this step sends — one ordinarily, two when the
                // batch is mixed and both orders are asked. Its first version kept the old single-probe
                // path below the loop and recorded that step's answer a SECOND time, which the tally
                // then counted twice.
                for (WriteProbe each : probes) {
                    if (each == null)
                        continue;
                    WriteVerdict verdict = runner.ask(each);
                    WriteSweep.Answer answer = new WriteSweep.Answer(step, verdict, null);
                    answers.add(answer);
                    // What to call it: the step for an ordinary probe, the probe's own name when a
                    // step sent more than one, since two lines reading alike would not say which order
                    // was refused.
                    String said = probes.size() > 1 ? each.name() : step.toString();
                    // A STEP THAT EXPECTED REFUSAL AND WAS ALLOWED IS THE POINT OF THE RUN. Said on
                    // its own line, because a reader scanning a long plan reads the outcome column and
                    // not the plan they typed; "allowed" alone looks like every other allow.
                    if (answer.step().contradicts(answer.outcome()))
                        System.out.println("  ✖ FINDING  " + said + ": declared refused to every"
                            + " client, and this caller was allowed to write it.");
                    // Show the reason for a refusal AND for an allowed-but-broken, which is what an
                    // executed probe normally looks like: the companion's failure is the evidence the
                    // write ran, so hiding it hides the one line that says the measurement happened.
                    System.out.println("  " + pad(verdict.outcome().name().toLowerCase()) + said
                        + (verdict.outcome() == WriteVerdict.Outcome.REFUSED
                           || verdict.outcome() == WriteVerdict.Outcome.ALLOWED_BUT_BROKEN
                           ? "   — " + firstLine(verdict.detail()) : ""));
                    if (verdict.mustStop()) {
                        System.out.println();
                        System.out.println("✖ " + verdict.detail());
                        return EXIT_ERROR;
                    }
                }
            }

            System.out.println();
            System.out.println("         " + WriteSweep.summarise(answers));
            List<WriteSweep.Answer> findings = WriteSweep.findings(answers);
            if (!findings.isEmpty()) {
                System.out.println();
                System.out.println("✖ " + findings.size() + (findings.size() == 1 ? " write" : " writes")
                    + " the declaration says no client may make were allowed:");
                for (WriteSweep.Answer found : findings)
                    System.out.println("    " + found.step());
            }
            // A finding is a failing exit as much as a commit is. A run that printed FINDING and exited
            // 0 would pass in anything that checks the status, which is how a sweep ends up in a
            // nightly job reporting success while naming the hole in its own output.
            return WriteSweep.mustStop(answers) || !findings.isEmpty() ? EXIT_ERROR : EXIT_OK;
        }
    }

    /**
     * The row-id memo the census starts from.
     *
     * <p>The self-test and the census both aim at "the first row THIS caller can see", and the sweep
     * remembers those ids so it reads each table once. That memo is safe to share only while one caller
     * does both. When the demonstration is delegated, the memo holds rows the DEMONSTRATOR could see --
     * on a row-scoped table, somebody else's record. Reusing it would point every later probe of that
     * table at a row the measured caller cannot see: a row-scope refusal would be recorded as a write
     * refusal, the census would understate what the caller may write, and the sweep would be aiming
     * writes at a stranger's row. So a delegated demonstration hands the census an empty memo and it
     * reads its own rows, as itself.
     */
    static Map<String, Integer> censusRowMemo(Map<String, Integer> selfTestRows, boolean sameCaller) {
        return sameCaller ? selfTestRows : new LinkedHashMap<>();
    }

    /**
     * Shows, on this server, that a probe leaves nothing behind — or says why it could not.
     *
     * <p>It tries classes in order until one gives an ALLOWED verdict, because the demonstration needs a
     * write this caller is ENTITLED to make and nothing here knows in advance which that is. Each attempt
     * is itself a probe, so an attempt that is refused costs nothing and an attempt that is allowed is
     * rolled back by its own companion. If the very first one were to commit, that is exactly what the
     * self-test is looking for and it is reported rather than swallowed.
     */
    /**
     * The rollback demonstration, which now lives in {@link RollbackProof} so the window runs the same
     * one. This keeps the printing, which is the only part that was ever a command's business.
     */
    private static WriteSweepRunner.SelfTestResult demonstrateRollback(
            List<DomainClass> classes, List<DomainClass> allClasses, DqlRunner reader,
            WriteSweepRunner runner, Map<String, Integer> firstRow) {
        return RollbackProof.demonstrate(classes, allClasses, proofReader(reader), runner, firstRow,
            attempt -> System.out.println("self-test " + attempt));
    }

    /** The two reads {@link RollbackProof} needs, over this command's own runner. */
    private static RollbackProof.Reader proofReader(DqlRunner reader) {
        return new RollbackProof.Reader() {
            @Override
            public Integer firstId(String entity) {
                try {
                    DqlResult answer = reader.run("select id from " + entity + " order by id limit 1",
                                                  new Object[0]);
                    if (answer.rowCount() > 0 && answer.value(0, 0) != null)
                        return Integer.valueOf(String.valueOf(answer.value(0, 0)));
                } catch (RuntimeException e) {   // NumberFormatException is one of these
                    // A read this caller is refused, and an empty table, are the same answer here.
                }
                return null;
            }

            @Override
            public String readBack(String entity, String column, int id) {
                DqlResult answer = reader.run("select " + column + " from " + entity + " where id=" + id,
                                              new Object[0]);
                return answer.rowCount() == 0 ? null : String.valueOf(answer.value(0, 0));
            }
        };
    }

    /** The lowest id of this class the caller can see, or null; asked once per class. */
    /** The first id of a table, memoised — {@link RollbackProof}'s, so the sweep and the
     * demonstration cannot disagree about which row they aimed at. */
    private static Integer rowIdOf(String entity, DqlRunner reader, Map<String, Integer> cache) {
        return RollbackProof.rowIdOf(entity, proofReader(reader), cache);
    }

    private static DomainClass classOf(List<DomainClass> classes, String name) {
        for (DomainClass domainClass : classes)
            if (domainClass.getName().equals(name))
                return domainClass;
        return null;
    }

    private static String pad(String word) {
        StringBuilder sb = new StringBuilder(word);
        while (sb.length() < 28)   // long enough for refused_read_only_session
            sb.append(' ');
        return sb.toString();
    }

    private static String firstLine(String text) {
        if (text == null)
            return "";
        int newline = text.indexOf('\n');
        String line = newline < 0 ? text : text.substring(0, newline);
        line = withoutWrapper(line);
        return line.length() > 150 ? line.substring(0, 147) + "..." : line;
    }

    /**
     * Drops the transport's own words from the front of a server message, so the budget goes to the
     * reason rather than to the wrapper.
     *
     * <p>Every refusal arrives as "The transaction of N statements was refused: Server error: " and
     * then the reason. That prefix is around 79 characters and identical on every line, so truncating
     * the whole string at 110 left roughly thirty characters of the only part that differs. It cut
     * "A booking's history is only added to, and accounts are not deleted from a client" down to
     * "A booking's history is only...", which reads as a message about bookings refusing an ACCOUNT
     * deletion -- and I reported that to the rule's author as a wording bug in their policy. It was
     * not: it was this line. A census whose reasons are cut mid-sentence invents findings.
     */
    static String withoutWrapper(String line) {
        // Unanchored on purpose. An ALLOWED_BUT_BROKEN verdict prepends its own explanation, so the
        // transport's words sit in the MIDDLE -- "Authorized, but the probe's own statement failed
        // before the companion: The transaction of 2 statements was refused: Server error: ERROR:
        // value too..." -- and anchoring at the start would leave exactly those lines cut where the
        // SQLSTATE should be, which is the one thing a broken probe has to say.
        String stripped = line.replaceFirst("The transaction of \\d+ statements? was [a-z]+: ", "");
        stripped = stripped.replaceFirst("Server error: ", "");
        return stripped.isBlank() ? line : stripped;
    }

    private static int sweep(String[] args) throws Exception {
        CliArgs parsed = specFor("sweep").parse(args);
        refuseStrayWords(parsed, "sweep", 0);

        boolean anonymousOnly = parsed.flag("anonymous-only");
        boolean signedInOnly = parsed.flag("signed-in-only");
        if (anonymousOnly && signedInOnly)
            throw new IllegalArgumentException("--anonymous-only and --signed-in-only contradict each"
                + " other: one asks with no session, the other asks with one.");

        // LOADED BEFORE THE SWEEP, not after it. The declaration is only USED at the end, and reading it
        // there meant a typo in --declared threw once all 548 probes had run: minutes of server round
        // trips, then an IllegalArgumentException, nothing compared and nothing recorded. The file is a
        // 168-line resource, so there is no reason to pay for it late.
        VisibilityDeclaration declaration = declarationFor(parsed);

        Path confDirectory = confDirectory(parsed);
        long now = System.currentTimeMillis();
        SessionCache cache = new SessionCache(confDirectory);

        // Named slots, else every slot holding a live session. Asking the operator to list them again
        // would be asking for what 'status' already knows, and a sweep that silently asked as ONE caller
        // because that is what --as takes would answer a narrower question under the same name.
        List<String> slots = new ArrayList<>(parsed.values("as"));
        // REFUSED RATHER THAN QUIETLY DROPPED. --as names callers to ask as and --anonymous-only asks
        // with no session at all; the earlier version took both and threw the slots away, so a sweep
        // asked for as three callers answered as none and said nothing about it.
        if (anonymousOnly && !slots.isEmpty())
            throw new IllegalArgumentException("--as names a caller to ask as, and --anonymous-only asks"
                + " with no session at all. Drop one: they cannot both be meant.");
        if (slots.isEmpty() && !anonymousOnly)
            for (SessionCache.Slot slot : cache.slots(now))
                slots.add(slot.name());
        if (anonymousOnly)
            slots = List.of();
        // Said here, where the reason is known. Left to EntitySweep.scenario this came back as "a sweep
        // with neither the signed-out nor the signed-in probes would ask nothing at all", which is true
        // and tells the operator nothing about what to do -- and the accurate sentence further down,
        // about no slot holding a live session, was never reached.
        if (signedInOnly && slots.isEmpty())
            throw new IllegalArgumentException("--signed-in-only asks as the slots holding a live"
                + " session, and none does. 'signin' first, or drop the flag to sweep the signed-out"
                + " caller.");

        List<DomainClass> classes = DomainModelDescription.classes(DATA_SOURCE_ID);
        List<String> entities = classes.stream().map(DomainClass::getName).toList();
        Scenario scenario = EntitySweep.scenario(entities, slots, !signedInOnly);

        System.out.println(scenario.describe());
        System.out.println();
        if (slots.isEmpty() && !anonymousOnly)
            System.out.println("No slot holds a live session, so this sweeps the signed-out caller only."
                + " 'signin' first to sweep as somebody, or pass --anonymous-only to say you meant it.\n");

        if (parsed.flag("dry-run")) {
            printPlan(scenario, confDirectory, Map.of(), now);
            return EXIT_OK;
        }

        String askedServer = parsed.value("server", null);
        ServerEndpoint asked = askedServer == null ? null : endpointOf(askedServer);
        String missing = ScenarioRunner.missingPreconditions(scenario, confDirectory, asked, now);
        if (missing != null) {
            System.out.println("✖ " + missing);
            System.out.println();
            printPlan(scenario, confDirectory, Map.of(), now);
            return EXIT_ERROR;
        }

        ServerEndpoint where = ScenarioRunner.serverFor(scenario, confDirectory, asked, now);
        String host = where == null ? null : hostLabel(where.describe());
        System.out.println("server   " + (where == null ? "(unknown)" : where.describe())
                           + (ServerEndpoint.isRecognisedEnvironment(
                                  where == null ? null : where.describe())
                              ? "" : "  — not a host this tool recognises"));
        // SAID BEFORE THE RUN, not after: an operator who learns the size of this from the wait rather
        // than from the tool has already spent it. Measured rather than guessed -- the signed-out half is
        // 139 counts in four to six seconds against staging, over three runs. An earlier version of this
        // line claimed "minutes, not seconds" and was simply wrong; production holds more rows and real
        // traffic and has NOT been timed, which is why the line says the shape and not a number.
        System.out.println("steps    " + scenario.probes().size() + " probes over "
                           + (slots.isEmpty() ? "the signed-out caller"
                              : slots.size() + " caller" + (slots.size() == 1 ? "" : "s")
                                + (signedInOnly ? "" : " and the signed-out one"))
                           + " — counts, some of them over millions of rows. Start it deliberately;"
                           + " this is not a check to put in a loop.");
        System.out.println();

        Map<String, SweepCensus.Answer> current = new LinkedHashMap<>();
        // The 139 counts are the census and belong in the file; the handful that did NOT answer are what
        // an operator watching the run needs, so only those are printed. A sweep that printed every step
        // would bury its own five interesting lines under a hundred and thirty-four dull ones.
        List<String> notable = new ArrayList<>();
        // Entity -> did the signed-out probe answer. Only the signed-out half goes in here; see the
        // comment at the point it is filled.
        Map<String, Boolean> anonymousAnswered = new LinkedHashMap<>();
        // The SIGNED-IN half: entity -> slot -> did that slot get an answer. Kept per SLOT rather than
        // as one boolean per entity, because the verdict is now per caller: with the arms confirmed, a
        // root declared `bo` answering `fo` is a finding and the same root answering `bo` is not, so an
        // entity that collapsed its slots into "somebody read it" could not tell the two apart.
        Map<String, Map<String, Boolean>> answeredByClient = new LinkedHashMap<>();
        // Every entity a signed-in step was RUN for, asked or not. The difference between this and the
        // keys above is the sweep's own gaps -- a step that was skipped or broke -- and they have to be
        // nameable: a root in the judged tier that fell out of both "read it" and "refused it" used to
        // be reported by nothing at all, so a root the sweep never reached read like a root that is shut.
        Set<String> sweptByAClient = new LinkedHashSet<>();
        int[] absent = {0};
        int[] tally = new int[4];   // asked, refused, skipped, failed
        List<ScenarioRunner.Outcome> outcomes = ScenarioRunner.run(
            scenario, confDirectory, asked, DATA_SOURCE_ID, timeout(parsed), Map.of(),
            endpoint -> connected(endpoint, parsed),
            outcome -> {
                tally[outcome.status().ordinal()]++;
                String key = SweepCensus.keyFor(outcome.step().probe().name(), outcome.step().caller());
                // WHAT GETS RECORDED is SweepCensus.answerFor and not a switch here, because the window
                // records into the same file and the two must not spell an answer differently -- see that
                // method. What stays here is what a TERMINAL says while the run goes by, which is the
                // handful that did not answer: a sweep printing all 137 would bury its own five
                // interesting lines under a hundred and thirty-two dull ones.
                SweepCensus.Answer answer = SweepCensus.answerFor(outcome, now);
                if (answer != null)
                    current.put(key, answer);
                // BOTH halves are collected, and they are judged by different rules -- the signed-out
                // one against the whole declaration, the signed-in one against the none/server tier
                // alone. VisibilityDeclaration says why the wider tiers wait. ASKED and REFUSED are the
                // two states that mean something here; a step that was skipped or broke was not asked, and
                // recording it as "did not answer" would read as a closed root.
                if (outcome.step().probe().anonymous()) {
                    String swept = EntitySweep.entityOf(outcome.step().probe().name());
                    if (swept != null && outcome.status() == ScenarioRunner.Status.ASKED)
                        anonymousAnswered.put(swept, Boolean.TRUE);
                    else if (swept != null && outcome.status() == ScenarioRunner.Status.REFUSED)
                        anonymousAnswered.put(swept, Boolean.FALSE);
                } else {
                    // The same two states mean something, for the same reason. What is NOT recorded is
                    // the count: this half is judged on refused-or-not alone, so a number here would be
                    // a number nothing reads -- and the census already has every one of them.
                    String swept = EntitySweep.entityOf(outcome.step().probe().name());
                    if (swept != null)
                        sweptByAClient.add(swept);
                    if (swept != null && (outcome.status() == ScenarioRunner.Status.ASKED
                                          || outcome.status() == ScenarioRunner.Status.REFUSED))
                        answeredByClient
                            .computeIfAbsent(swept, entity -> new LinkedHashMap<>())
                            .put(outcome.step().caller(),
                                 outcome.status() == ScenarioRunner.Status.ASKED);
                }
                switch (outcome.status()) {
                    case REFUSED -> notable.add("  " + outcome.step().probe().name() + "  "
                                                + answer.value());
                    case FAILED -> {
                        if (SweepCensus.brokeInTheTool(outcome))
                            notable.add("  " + outcome.step().probe().name() + "  BROKE: " + outcome.note());
                        else {
                            // NOT this tool breaking, and not counted as such. The model names a table
                            // the database does not have, which is a finding about the model.
                            absent[0]++;
                            notable.add("  " + outcome.step().probe().name()
                                        + "  absent — the model names a table the database does not have");
                        }
                    }
                    default -> {
                    }
                }
            });

        int broke = tally[ScenarioRunner.Status.FAILED.ordinal()] - absent[0];
        if (!notable.isEmpty()) {
            System.out.println("Everything that did not answer:");
            notable.forEach(System.out::println);
            System.out.println();
        }
        System.out.println(outcomes.size() + " step" + (outcomes.size() == 1 ? "" : "s") + ": "
            + tally[ScenarioRunner.Status.ASKED.ordinal()] + " answered, "
            + tally[ScenarioRunner.Status.REFUSED.ordinal()] + " refused, "
            + absent[0] + " absent from the database, "
            + tally[ScenarioRunner.Status.SKIPPED.ordinal()] + " skipped, "
            + broke + " broke.");
        System.out.println();

        // AGAINST THE DECLARATION, which answers a different question from the census below. The census
        // says what MOVED; a root that was wrongly open last month and is wrongly open now reads as
        // UNCHANGED there, so the instrument goes quiet on exactly the standing faults. This says what is
        // WRONG. It reports and never fails -- turning the standing violations into assertions would make
        // the tool permanently red, which is the "asserting a working page shut" mistake in another hat.
        // The ONE refusal is a class the model holds and the declaration does not: that is "nobody has
        // said", which is unambiguous, and is how Food and FoodGroup sat in the model unexamined.
        // THE ARMS, read back from the same cache the run read and proved. ScenarioRunner.confirmedArms
        // says why a completed run makes this as good as the token: every restore re-asked the server
        // which audience it minted, and a mismatch aborts. Without them only the none/server tier is
        // judgeable, which is exactly what this reported before they were carried.
        Map<String, VisibilityDeclaration.Arm> arms = new LinkedHashMap<>();
        Map<String, String> armCodes = new LinkedHashMap<>();
        // confirmedArmCodes and not the token's code alone: a guest's token is signed `fo`, and judged as a
        // member every class the guest tier refuses would read as a finding. See Arm.codeForSession.
        ScenarioRunner.confirmedArmCodes(scenario, confDirectory).forEach((slot, code) -> {
            armCodes.put(slot, code);
            VisibilityDeclaration.Arm arm = VisibilityDeclaration.Arm.ofCode(code);
            if (arm != null)
                arms.put(slot, arm);
        });

        boolean undeclaredRefusal = false;
        if (!anonymousAnswered.isEmpty() || !sweptByAClient.isEmpty()) {
            String override = parsed.value("declared", null);
            Set<String> undeclared = declaration.undeclared(entities);
            // HOISTED ABOVE BOTH HALVES. It used to be printed inside the signed-out one, so a
            // --signed-in-only run judged nothing, said nothing about the declaration, and read exactly
            // like a run that had found nothing wrong.
            System.out.println("Against the declaration (" + declaration.size() + " classes, "
                + (override == null ? "bundled" : override) + "):");
            List<String> violations = new ArrayList<>();
            int allowed = 0, closed = 0, notJudgedRefused = 0, notJudgedAnswered = 0;
            List<String> publicButRefused = new ArrayList<>();
            for (Map.Entry<String, Boolean> swept : anonymousAnswered.entrySet()) {
                VisibilityDeclaration.Entry declared = declaration.entryFor(swept.getKey());
                switch (declaration.verdictFor(swept.getKey(), swept.getValue())) {
                    case VIOLATES -> violations.add("  " + swept.getKey() + "  declared "
                        + declared.read().name().toLowerCase().replace('_', '-')
                        + ", answered a caller with no session");
                    case ALLOWED -> allowed++;
                    case CLOSED -> closed++;
                    // The opposite finding from CLOSED, and it used to be folded into it: a root the
                    // declaration says is PUBLIC, refused. That is a public booking page losing its
                    // read, reported as "declared narrower and refused" -- the control working.
                    case REFUSED_THOUGH_PUBLIC -> publicButRefused.add("  " + swept.getKey()
                        + "  declared public, and the server refused a caller with no session");
                    // SPLIT, because the first run of this said "0 refused" on a run that had just
                    // printed five refusals three lines above. All five scoped roots -- Document,
                    // Person, FrontendAccount, MagicLink, GatewayParameter -- are declared `reviewed`,
                    // so a single not-judged tally swallowed every refusal the controls actually made
                    // and the summary read as though nothing was closed. A line that contradicts the
                    // run it belongs to is worse than no line.
                    case NOT_JUDGED -> {
                        if (swept.getValue()) notJudgedAnswered++; else notJudgedRefused++;
                    }
                    case UNDECLARED -> { } // counted by undeclared() above, which refuses below
                }
            }
            if (anonymousAnswered.isEmpty())
                System.out.println("  the signed-out caller was not swept, so nothing here is judged"
                                   + " about what a caller with no session reads.");
            else if (violations.isEmpty())
                System.out.println("  no root answered a caller with no session that the declaration"
                                   + " says should not.");
            else {
                System.out.println("  " + violations.size() + " root(s) answered a caller with no session"
                    + " that the declaration says should not:");
                violations.forEach(System.out::println);
            }
            if (!publicButRefused.isEmpty()) {
                System.out.println("  " + publicButRefused.size() + " root(s) declared public that the"
                    + " server REFUSED -- the public pages reading them do not work:");
                publicButRefused.forEach(System.out::println);
            }
            if (!anonymousAnswered.isEmpty())
                System.out.println("  " + allowed + " declared public and answered, " + closed
                    + " declared narrower and refused, "
                    + (notJudgedRefused + notJudgedAnswered) + " governed by their own rule and not"
                    + " judged here (" + notJudgedRefused + " refused, " + notJudgedAnswered
                    + " answered).");

            // THE SIGNED-IN HALF. Only the roots declared `none` or `server` are judged, and that is the
            // whole of what makes this sound: those two say no client may read the root AT ALL, so the
            // verdict rests on a session having existed and not on which arm it was -- which is why it
            // can stand on a slot name nobody verified, where a bo-versus-fo verdict could not. The
            // wider tiers, and what each would still take, are in VisibilityDeclaration.Audience.
            if (!sweptByAClient.isEmpty()) {
                // ONE LINE PER (root, slot) THAT IS A FINDING, because the verdict is now per caller:
                // the same root can be outside one arm's audience and inside another's.
                List<String> servedToAClient = new ArrayList<>();
                List<String> refusedThoughPermitted = new ArrayList<>();
                int closedToClients = 0, allowedToClients = 0, notJudgedForClients = 0;
                // The third state, and the one that was missing. Each of these is a root the declaration
                // DOES judge, whose every signed-in step was skipped or broke: it neither answered nor
                // refused, so it belongs in no tally and is named instead.
                List<String> silentToClients = new ArrayList<>();
                for (String swept : sweptByAClient) {
                    Map<String, Boolean> bySlot = answeredByClient.get(swept);
                    if (bySlot == null || bySlot.isEmpty()) {
                        if (arms.values().stream().anyMatch(arm -> declaration.judgesClients(swept, arm))
                            || declaration.judgesClients(swept))
                            silentToClients.add(swept);
                        continue;
                    }
                    String declared = declaration.entryFor(swept) == null ? "nothing"
                        : declaration.entryFor(swept).read().name().toLowerCase().replace('_', '-');
                    for (Map.Entry<String, Boolean> slot : bySlot.entrySet()) {
                        VisibilityDeclaration.Arm arm = arms.get(slot.getKey());
                        String who = slot.getKey() + (arm == null ? "" : " (" + arm.code() + ")");
                        switch (declaration.clientVerdictFor(swept, slot.getValue(), arm)) {
                            case SERVED_TO_A_CLIENT -> servedToAClient.add("  " + swept + "  declared "
                                + declared + ", which " + who + " is outside — and it answered");
                            case REFUSED_THOUGH_PERMITTED -> refusedThoughPermitted.add("  " + swept
                                + "  declared " + declared + ", which " + who + " is inside — and it"
                                + " REFUSED, so the page reading it does not work");
                            case CLOSED_TO_CLIENTS -> closedToClients++;
                            case ALLOWED_TO_A_CLIENT -> allowedToClients++;
                            // UNDECLARED is reported and refused on below; NOT_JUDGED is `reviewed`,
                            // `super` asked by a back office, and every tier when no arm was recorded.
                            default -> notJudgedForClients++;
                        }
                    }
                }
                if (servedToAClient.isEmpty())
                    System.out.println("  no root answered a signed-in caller the declaration puts"
                        + " outside it.");
                else {
                    System.out.println("  " + servedToAClient.size() + " root/caller pair(s) answered a"
                        + " caller the declaration puts OUTSIDE the root's audience:");
                    servedToAClient.forEach(System.out::println);
                }
                if (!refusedThoughPermitted.isEmpty()) {
                    System.out.println("  " + refusedThoughPermitted.size() + " root/caller pair(s)"
                        + " REFUSED a caller the declaration puts inside the root's audience:");
                    refusedThoughPermitted.forEach(System.out::println);
                }
                System.out.println("  " + allowedToClients + " pair(s) answered a caller that may read"
                    + " the root, " + closedToClients + " refused one that may not, "
                    + notJudgedForClients + " not judged"
                    + (arms.isEmpty()
                       ? " — NO ARM was recorded for any slot, so only `none` and `server` were judged"
                       : " (`reviewed`, and `super` asked by a back office)") + ".");
                if (!silentToClients.isEmpty())
                    System.out.println("  " + silentToClients.size() + " root(s) the declaration judges"
                        + " were neither answered nor refused by any signed-in caller, so they are"
                        + " judged neither way: " + String.join(", ", silentToClients) + ".");
            }
            // A count of zero is an ANSWER, and on staging it usually means the anonymiser emptied the
            // table rather than that the root is closed. Said once, here, rather than left to be assumed.
            System.out.println("  A count of zero is still an answer: on an anonymised copy an empty table"
                               + " reads the same as a closed root, and is not one.");
            System.out.println();
            if (!undeclared.isEmpty()) {
                System.out.println(undeclared.size() + " class(es) in the model have no row in the"
                    + " declaration, so nobody has said what may read them: "
                    + String.join(", ", undeclared) + ". Add a row per class to "
                    + VisibilityDeclaration.RESOURCE_NAME + " in modality-base-shared-domainmodel"
                    + " (beside DomainModelSnapshot.json), then re-run. A class with no row is refused"
                    + " to callers with no session, so an undeclared class is closed, not open.");
                // NOT a return. It used to be, and it threw the run away: a single missing row meant the
                // census was never compared and --record never ran, so a root that had OPENED since the
                // last census went unreported because an unrelated class had no judgement. The refusal is
                // kept -- it is still exit 2 -- but it is applied at the end, after the census work.
                undeclaredRefusal = true;
            }
            Set<String> stale = declaration.stale(Set.copyOf(entities));
            if (!stale.isEmpty())
                System.out.println("The declaration names " + stale.size() + " class(es) the model no"
                    + " longer holds, which is a stale row rather than an open root: "
                    + String.join(", ", stale) + ".\n");
        }

        SweepCensus census = new SweepCensus(confDirectory, host);
        Map<String, SweepCensus.Answer> recorded = census.load();
        if (recorded.isEmpty()) {
            // A BASELINE WITH HOLES IS WORSE THAN NO BASELINE, and this is the one path where that can
            // happen. A later run that breaks on a step keeps the recorded answer (record() merges) and
            // exits 2, so the hole is temporary and loud. A FIRST census has nothing to merge with: the
            // steps that broke are simply absent, and they come back as NEW on the next run -- which is
            // deliberately not a finding, so a root that is wide open would get one quiet line in the
            // "not findings" count and exit 0 for as long as nobody re-recorded.
            if (broke > 0) {
                System.out.println(broke + " step(s) broke in this tool, so this run cannot be the first"
                    + " census for " + (host == null ? "this host" : host) + ": the " + broke + " answer(s)"
                    + " it is missing would come back as 'new' rather than as findings, and a root that"
                    + " opened would read as a clean run. Nothing was written. Fix what broke and re-run"
                    + " with --record.");
                return EXIT_ERROR;
            }
            if (parsed.flag("record")) {
                census.record(current, Set.copyOf(entities), armCodes);
                System.out.println("Nothing was recorded for "
                    + (host == null ? "this host" : host) + " before, so this run is the first census"
                    + " rather than a comparison: " + current.size() + " answers in " + census.file()
                    + ". The next run is the one that can report movement.");
                return undeclaredRefusal ? EXIT_ERROR : EXIT_OK;
            }
            System.out.println("Nothing recorded for " + (host == null ? "this host" : host)
                + " yet, so there is nothing to compare this run with. Re-run with --record to make this"
                + " the census the next run is judged against: " + census.file() + ".");
            return undeclaredRefusal ? EXIT_ERROR : EXIT_NOTHING_EVALUATED;
        }

        List<SweepCensus.Difference> differences = SweepCensus.diff(recorded, current);
        List<SweepCensus.Difference> moved = differences.stream()
            .filter(d -> d.change().worthReporting()).toList();
        long unchanged = differences.stream()
            .filter(d -> d.change() == SweepCensus.Change.UNCHANGED).count();
        // A SCOPED CALLER'S DRIFT IS NOT TRAFFIC, so it is never folded into the count -- see
        // SweepCensus.scopedDrift, where the rule lives and is pinned, rather than inline here.
        List<SweepCensus.Difference> scopedDrift = SweepCensus.scopedDrift(differences);
        List<SweepCensus.Difference> rest = SweepCensus.quietRest(differences);

        System.out.println("Against " + census.file() + ":");
        if (moved.isEmpty())
            System.out.println("  nothing moved — " + unchanged + " root/caller pairs answered what they"
                               + " answered last time.");
        for (SweepCensus.Difference difference : moved)
            System.out.println("  " + difference.describe());
        // The quiet kinds are listed too, under --all or when there are few: a NEW entity is how a
        // migration's new table first appears here, and a GONE one is how a narrowed run announces
        // itself. Neither is a finding, and neither should need a second command to see.
        if (!scopedDrift.isEmpty()) {
            System.out.println();
            System.out.println("  A signed-in caller's count changed. Not judged — this is the caller's"
                + " own scope, so a jump is not traffic, and nothing here says what the slice should be:");
            for (SweepCensus.Difference difference : scopedDrift)
                System.out.println("    " + difference.describe());
        }
        if (!rest.isEmpty() && parsed.flag("all")) {
            System.out.println();
            for (SweepCensus.Difference difference : rest)
                System.out.println("  " + difference.describe());
        } else if (!rest.isEmpty()) {
            // Counted by kind rather than listed, because on a live server the drift is most of this and
            // it is traffic: people are booking. Said in one line so it is never silently dropped, and
            // --all prints it when somebody actually wants the numbers.
            Map<SweepCensus.Change, Long> byKind = new LinkedHashMap<>();
            for (SweepCensus.Difference difference : rest)
                byKind.merge(difference.change(), 1L, Long::sum);
            System.out.println();
            System.out.println("  (" + byKind.entrySet().stream()
                    .map(e -> e.getValue() + " " + e.getKey().label())
                    .collect(java.util.stream.Collectors.joining(", "))
                + " — not findings; --all lists them)");
        }

        if (parsed.flag("record")) {
            // The model's entity list goes with the answers so a root that has LEFT the model is dropped
            // rather than merged forward. Without it a removed class sits here as a "not asked" line on
            // every run from now on -- Food and FoodGroup did exactly that when they were removed.
            List<String> forgotten = census.record(current, Set.copyOf(entities), armCodes);
            System.out.println();
            System.out.println("Recorded " + current.size() + " answers as the new census.");
            if (!forgotten.isEmpty())
                System.out.println("Forgot " + forgotten.size() + " answer(s) for roots the model no"
                                   + " longer has: " + forgotten);
        } else if (!moved.isEmpty()) {
            System.out.println();
            System.out.println("Not recorded. Once these have been looked at, --record makes them the"
                               + " census the next run is judged against.");
        }

        if (broke > 0) {
            System.out.println(broke + " step(s) broke in this tool, so this census is incomplete"
                               + " whatever the diff says.");
            return EXIT_ERROR;
        }
        if (undeclaredRefusal)
            return EXIT_ERROR;
        return moved.isEmpty() ? EXIT_OK : EXIT_VIOLATED;
    }

    /**
     * The other census: every COLUMN of every class this caller can read, measured against what the
     * three column rules declare.
     *
     * <h3>Why it has a verdict where {@code sweep} has none</h3>
     *
     * <p>{@code sweep} deliberately asserts nothing: no declaration says what each tier must COUNT, and
     * "reads nothing" would assert working pages shut. For columns the declaration is complete —
     * {@link ColumnRules} names every column that is refused and to whom — so a column refused that
     * nothing denies, or read that something denies, is a finding on the first run, with no census at
     * all. The census adds the second question, which is what moved.
     *
     * <h3>What it does not ask, and why that is the careful default</h3>
     *
     * <p>Nine watched columns, never. A watch is not a protection: each read is logged with a running
     * total, and that total is the evidence somebody uses to decide whether the column can be denied —
     * so a tool that read them would make every future deny undecidable. The {@code invitation.token}
     * precedent cost five weeks and a deploy on exactly that confusion.
     *
     * <p>Ten staff-only columns, unless asked. Their rule is a tripwire: enforced on staging, only
     * WATCHED on production, where each non-staff read adds to the same kind of count. {@code
     * --ask-staff-only} is how an operator says "this server enforces them, measure it".
     *
     * <h3>And the statements return nothing</h3>
     *
     * <p>{@code select … from X where id = -1}. Naming every column of every table and taking one row
     * would put a real person's name, e-mail and special-needs text on the wire; the refusal happens at
     * COMPILE time, so no row is needed to measure one.
     */
    private static int fields(String[] args) throws Exception {
        CliArgs parsed = specFor("fields").parse(args);
        refuseStrayWords(parsed, "fields", 0);

        boolean anonymousOnly = parsed.flag("anonymous-only");
        boolean signedInOnly = parsed.flag("signed-in-only");
        if (anonymousOnly && signedInOnly)
            throw new IllegalArgumentException("--anonymous-only and --signed-in-only contradict each"
                + " other: one asks with no session, the other asks with one.");

        Path confDirectory = confDirectory(parsed);
        long now = System.currentTimeMillis();
        SessionCache cache = new SessionCache(confDirectory);

        // The same slot rules as `sweep`, said once there and followed here: --as names the callers,
        // else every slot holding a live session, and --as with --anonymous-only is refused rather than
        // quietly dropped.
        List<String> slots = new ArrayList<>(parsed.values("as"));
        if (anonymousOnly && !slots.isEmpty())
            throw new IllegalArgumentException("--as names a caller to ask as, and --anonymous-only asks"
                + " with no session at all. Drop one: they cannot both be meant.");
        if (slots.isEmpty() && !anonymousOnly)
            for (SessionCache.Slot slot : cache.slots(now))
                slots.add(slot.name());
        if (anonymousOnly)
            slots = List.of();
        if (signedInOnly && slots.isEmpty())
            throw new IllegalArgumentException("--signed-in-only asks as the slots holding a live"
                + " session, and none does. 'signin' first, or drop the flag to sweep the signed-out"
                + " caller.");

        List<DomainModelDescription.ColumnOfClass> model =
            DomainModelDescription.columnsOf(DATA_SOURCE_ID);
        if (model.isEmpty())
            throw new IllegalStateException("The domain model holds no class, so this would sweep"
                + " nothing and report it clean.");
        Set<String> entities = new LinkedHashSet<>();
        for (DomainModelDescription.ColumnOfClass column : model)
            entities.add(column.entity());

        String askedServer = parsed.value("server", null);
        ServerEndpoint asked = askedServer == null ? null : endpointOf(askedServer);
        boolean withAnonymous = !signedInOnly;
        String missing = FieldSweepRunner.missingPreconditions(slots, confDirectory, asked,
                                                               withAnonymous, now);
        if (missing != null && !parsed.flag("dry-run")) {
            System.out.println("✖ " + missing);
            return EXIT_ERROR;
        }

        ServerEndpoint where = ScenarioRunner.serverForSlots(slots, confDirectory, asked, now);
        String host = where == null ? null : hostLabel(where.describe());

        // THE ENTITY CENSUS NARROWS THIS ONE. Where the tier refuses the root, every column of it is
        // refused for the root's reason, so asking re-measures `sweep` one statement at a time and
        // learns nothing about a column. With no entity census recorded for this host, every class is
        // asked -- which is right, and slower, and said so below.
        SweepCensus entityCensus = new SweepCensus(confDirectory, host);
        Map<String, Set<String>> readable = FieldSweepRunner.readableFrom(entityCensus.load());
        boolean askStaffOnly = parsed.flag("ask-staff-only");

        if (parsed.flag("dry-run")) {
            for (String caller : callersOf(slots, withAnonymous)) {
                String label = caller == null ? FieldCensus.NOBODY : caller;
                // Staffness is only known once a session is restored, so a dry run plans for the
                // CAREFUL case: a caller outside staff, which is the one that holds columns back.
                Map<String, List<FieldSweep.Step>> plan =
                    FieldSweep.plan(model, readable.get(label), false, askStaffOnly);
                int columns = plan.values().stream()
                    .flatMap(List::stream).mapToInt(step -> step.columns().size()).sum();
                System.out.println("  " + label + "  " + plan.size() + " class(es), " + columns
                    + " column(s), " + plan.values().stream().mapToInt(List::size).sum()
                    + " statement(s) before any narrowing");
            }
            System.out.println();
            System.out.println("Nothing was asked. " + FieldSweep.skipped(model, false, askStaffOnly)
                .size() + " column(s) would be left out; drop --dry-run to run it.");
            return EXIT_OK;
        }

        System.out.println("server   " + (where == null ? "(unknown)" : where.describe()));
        if (readable.isEmpty())
            System.out.println("plan     every class, because no entity census is recorded for "
                + (host == null ? "this host" : host) + ". Run 'sweep --record' first and this asks"
                + " only what each caller can actually read.");
        System.out.println("asks     one statement per class naming every column at once, narrowed by"
            + " halving when it is refused. Nothing selects a row: every statement is 'where id = -1'.");
        System.out.println();

        FieldSweepRunner.Result result = FieldSweepRunner.run(
            model, readable, slots, withAnonymous, askStaffOnly, confDirectory, asked, DATA_SOURCE_ID,
            timeout(parsed), endpoint -> connected(endpoint, parsed),
            (caller, step, answer, note, millis) -> {
                // Only what an operator needs while it goes by. A line per statement would be a
                // thousand lines on a full run, and the interesting ones are the refusals.
                if (answer != FieldSweep.Answer.SERVED)
                    System.out.println("  " + caller + "  " + answer + "  " + step.dql()
                                       + (note == null ? "" : "\n      " + note));
            });

        System.out.println();
        System.out.println(result.measured().size() + " column/caller pair(s) measured in "
            + result.statements() + " statement(s) (" + result.narrowed() + " of them narrowing a"
            + " refused batch), " + result.absentFromDatabase().size() + " absent from the database, "
            + result.brokeInTheTool() + " broke, in " + (result.millis() / 1000) + "s.");
        // A FINDING ABOUT THE MODEL, and the column-level form of the Food/FoodGroup fault: a field a
        // client can name in DQL, over a column no database has. Kept apart from a broken tool, which
        // says nothing about anybody's read scope, because folding the two would file a real finding
        // under "something went wrong with the tool, try again".
        if (!result.absentFromDatabase().isEmpty()) {
            System.out.println();
            System.out.println("The model names " + result.absentFromDatabase().size()
                + " column(s) the database does not have. Any DQL naming one compiles on the client"
                + " and fails at Postgres:");
            for (FieldSweepRunner.Measured absent : result.absentFromDatabase())
                System.out.println("  " + absent.column() + " (" + absent.column().key() + ") — "
                                   + absent.note());
        }
        if (!result.notes().isEmpty()) {
            System.out.println();
            System.out.println("Refused, and not a finding — " + result.notes().size() + ":");
            for (String note : result.notes())
                System.out.println("  " + note);
        }
        long foreignKeys = result.measured().stream()
            .filter(each -> each.column().isForeignKey()).map(each -> each.column().toString())
            .distinct().count();
        if (foreignKeys > 0) {
            System.out.println();
            System.out.println(FieldSweep.foreignKeyShapeNote((int) foreignKeys));
        }
        if (!result.notAsked().isEmpty()) {
            System.out.println();
            System.out.println("Left out, deliberately — " + result.notAsked().size() + ":");
            for (FieldSweep.Skipped skipped : result.notAsked())
                System.out.println("  " + skipped.describe());
        }

        List<FieldSweepRunner.Measured> findings = result.findings();
        System.out.println();
        System.out.println("Against the column rules (" + ColumnRules.deniedColumnCount() + " denied, "
            + ColumnRules.staffOnlyColumns().size() + " staff-only, "
            + ColumnRules.watchedColumns().size() + " watched):");
        if (findings.isEmpty())
            System.out.println("  every column answered or was refused as this build declares.");
        for (FieldSweepRunner.Measured finding : findings)
            System.out.println("  " + finding.caller() + "  " + finding.finding());
        for (String reading : result.enforcementReads())
            System.out.println("  " + reading);

        FieldCensus census = new FieldCensus(confDirectory, host);
        Map<String, FieldCensus.Recorded> recorded = census.load();
        List<FieldCensus.Difference> differences = FieldCensus.diff(
            recorded, result.census(), census.staffnessOf(), result.staffness());
        List<FieldCensus.Difference> moved = differences.stream()
            .filter(d -> d.change().worthReporting()).toList();
        List<FieldCensus.Difference> quiet = differences.stream()
            .filter(d -> !d.change().worthReporting()).toList();

        System.out.println();
        if (recorded.isEmpty())
            System.out.println("Nothing recorded for " + (host == null ? "this host" : host)
                + " yet, so nothing is compared. The verdict above stands on its own — unlike 'sweep',"
                + " this one does not need a census to judge.");
        else {
            System.out.println("Against " + census.file() + ":");
            if (moved.isEmpty())
                System.out.println("  nothing moved.");
            for (FieldCensus.Difference difference : moved)
                System.out.println("  " + difference.describe());
            if (!quiet.isEmpty() && parsed.flag("all"))
                for (FieldCensus.Difference difference : quiet)
                    System.out.println("  " + difference.describe());
            else if (!quiet.isEmpty())
                System.out.println("  (" + quiet.size() + " new or not asked — not findings; --all"
                    + " lists them)");
        }

        if (parsed.flag("record")) {
            // A FIRST census only, which is the rule the window keeps and the one that is true.
            // record() MERGES, so a column this run could not answer keeps the answer already
            // recorded -- it is not a hole, and the next run compares against the older answer. With
            // nothing recorded yet there is nothing to keep, so a run that broke would write a census
            // whose missing answers come back as `new` rather than as findings. (A column the DATABASE
            // lacks is not a break at all: it is an answer, and a stable one.)
            if (result.brokeInTheTool() > 0 && census.load().isEmpty()) {
                System.out.println();
                System.out.println(result.brokeInTheTool() + " statement(s) broke in this tool, so"
                    + " nothing was recorded: nothing is recorded for "
                    + (host == null ? "this host" : host) + " yet, so the answers"
                    + " they are missing would come back as 'new' rather than as findings.");
                return EXIT_ERROR;
            }
            List<String> forgotten = census.record(result.census(), entities, result.staffness());
            System.out.println();
            System.out.println("Recorded " + result.census().size() + " class/caller row(s) as the new"
                + " census: " + census.file());
            if (!forgotten.isEmpty())
                System.out.println("Forgot " + forgotten.size() + " row(s) for classes the model no"
                    + " longer has: " + forgotten);
        } else if (!moved.isEmpty() || !findings.isEmpty())
            System.out.println("\nNot recorded. Once these have been looked at, --record makes this run"
                + " the census the next one is judged against.");

        if (result.brokeInTheTool() > 0)
            return EXIT_ERROR;
        return findings.isEmpty() && moved.isEmpty() && result.absentFromDatabase().isEmpty()
               ? EXIT_OK : EXIT_VIOLATED;
    }

    /** The callers one run asks as, signed-out first, which is the order every other command uses. */
    private static List<String> callersOf(List<String> slots, boolean withAnonymous) {
        List<String> callers = new ArrayList<>();
        if (withAnonymous)
            callers.add(null);
        callers.addAll(slots);
        return callers;
    }

    /**
     * Connects, and registers the authorization-push sink on the connection it just made.
     *
     * <p><b>One door, because eleven call sites is how a convention dies.</b> Every command here opened its
     * own {@code ClientRuntime.connect(endpoint, DATA_SOURCE_ID, timeout(parsed))}, and adding the sink to
     * each would have worked until the twelfth was written without it. {@code KbsCliUiVariablesResolver}
     * records the same lesson from the other front end, where a fourth caller forgot to tell the resolver
     * its server and the window fell back to localhost:80.
     *
     * <p><b>After the connection, never before.</b> Registering a bus endpoint CREATES the bus, and the bus
     * substitutes {@code BUS_SERVER_*} at creation — so installing the sink at application start made
     * {@code describe}, which is documented to need no server and no session, open a connection, and left
     * the window reconnecting to localhost. Both were measured, and both are why this lives here rather
     * than in {@code KbsCliJob}.
     */
    private static ClientRuntime connected(ServerEndpoint endpoint, CliArgs parsed) {
        ClientRuntime runtime = ClientRuntime.connect(endpoint, DATA_SOURCE_ID, timeout(parsed));
        // Fully qualified, as DATA_SOURCE_ID's KbsDataSource is a few lines up: this file names the config
        // package rather than importing from it.
        org.kadampabookings.kbs.cli.config.AuthorizationPushSink.install();
        return runtime;
    }

    /**
     * The declaration this run judges against: the one bundled with the tool, or the working copy
     * {@code --declared} names.
     *
     * <p><b>There is no filesystem default</b>, and that is the whole reason the declaration is a resource
     * rather than a file beside the census. A default path that might not exist would let a sweep skip the
     * join and print a clean run — the shape this project paid for in {@code DeviceLoginApprovalUrlCheck}
     * and {@code AnonymousQueryCheck}, where something that could not run reported that nothing was wrong.
     * Bundled, it is present or the build is broken, and a broken build says so.
     *
     * <p>{@code --declared} exists for one situation: somebody classifying, who wants this run to read the
     * file they are editing rather than the copy the last {@code mvn compile} put in {@code target/classes}.
     * A path that does not resolve is refused here rather than falling back to the bundled copy, because
     * falling back would answer a question nobody asked.
     */
    private static VisibilityDeclaration declarationFor(CliArgs parsed) throws IOException {
        String override = parsed.value("declared", null);
        if (override == null)
            return VisibilityDeclaration.bundled();
        Path file = Path.of(override);
        if (!Files.isRegularFile(file))
            throw new IllegalArgumentException("--declared " + override + " is not a file. Drop the option"
                + " to use the declaration bundled with the tool.");
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            return VisibilityDeclaration.parse(reader);
        }
    }

    /** What the scenario would ask, and what it would not — the half that needs no server. */
    private static void printPlan(Scenario scenario, Path confDirectory, Map<String, Object> values,
                                  long nowMillis) {
        Map<String, Audience> arms = new LinkedHashMap<>();
        SessionCache cache = new SessionCache(confDirectory);
        for (String slot : scenario.requiredSlots())
            try {
                SessionCache.Entry entry = cache.load(nowMillis, slot);
                if (entry != null)
                    arms.put(slot, entry.audience());
            } catch (Exception unreadable) {
                // Left absent, which the plan reports as "holds no live session" -- the same words the
                // precondition uses, and never anything read out of the file.
            }
        List<ScenarioPlan.Step> steps = ScenarioPlan.of(scenario, arms, values);
        System.out.println("Plan — " + ScenarioPlan.askable(steps) + " of " + steps.size()
                           + " steps would ask:");
        for (ScenarioPlan.Step step : steps)
            System.out.println("  " + (step.skipped() ? "–" : "•") + " " + step.probe().name()
                               + "  as " + step.callerLabel()
                               + (step.baseline() ? "  (baseline)" : "")
                               + (step.skipped() ? "\n      skipped: " + step.skip() : ""));
    }

    private static void printOutcome(ScenarioRunner.Outcome outcome, boolean showPlan) {
        ScenarioPlan.Step step = outcome.step();
        String head = "  " + step.probe().name() + "  as " + step.callerLabel();
        switch (outcome.status()) {
            case SKIPPED -> System.out.println(head + "  — skipped: " + outcome.note());
            case FAILED -> System.out.println(head + "  — ✖ this tool broke: " + outcome.note());
            case REFUSED -> System.out.println(head + "  — refused by the server: " + outcome.note());
            case ASKED -> System.out.println(head + "  — " + outcome.count() + " ("
                                             + outcome.millis() + " ms)");
        }
        for (Invariant.Verdict verdict : outcome.verdicts())
            System.out.println("      " + verdict.describe());
        if (showPlan && outcome.capture() != null && outcome.capture().ready()) {
            // STATED, not compared. The capture says who the server collected it for, and that is the
            // authority: an arm that timed out leaves its plan uncollected and the NEXT step's read of
            // the same DQL picks the earlier one up, so a super administrator's unscoped plan can print
            // under a scoped caller's name. But capture.caller() is a server principal and
            // step.callerLabel() is a slot name, so comparing them would differ on every single step and
            // a warning that always fires is a warning nobody reads. Printing the server's own answer
            // beside the step's lets the reader see a mismatch without this guessing at one.
            String collectedFor = outcome.capture().caller();
            if (collectedFor != null && !collectedFor.isBlank())
                System.out.println("      collected for " + collectedFor
                                   + "  (this step asked as " + step.callerLabel() + ")");
            System.out.println("      -- SQL the server produced, read scope included");
            System.out.println("      " + outcome.capture().sql());
            System.out.println("      -- EXPLAIN (ANALYZE, BUFFERS)");
            System.out.println("      " + outcome.capture().plan());
        }
    }

    private static int probe(String[] args) throws Exception {
        CliArgs.Spec spec = specFor("probe");
        // Every probe's parameter names become options, so --eventId works for the probes that take one and
        // is an unknown option for the probes that do not. Declaring a name twice is harmless; the point is
        // that a parameter added to a probe needs no second edit here.
        for (Probe anyProbe : Probes.all())
            for (String parameter : anyProbe.parameters())
                spec.option(parameter);
        CliArgs parsed = spec.parse(args);
        refuseStrayWords(parsed, "probe", 1);

        String name = parsed.positional(0, null);
        if (name == null)
            throw new IllegalArgumentException("Which probe? One of: " + Probes.names()
                                               + ". 'probes' describes each one.");
        Probe probe = Probes.byName(name);
        if (probe == null)
            throw new IllegalArgumentException("No probe called '" + name + "'. One of: " + Probes.names() + ".");

        Object[] parameters = parametersFor(probe, parsed);
        RehearsalMatrix.Caller caller = callerOf(parsed);
        Path logDirectory = logDirectory(parsed);

        // Anonymity is settled before the session cache is touched, and the cache is then not opened at
        // all: a run asking what a signed-out visitor reads must not be able to carry a cached session
        // into the question by accident. Same rule, and the same pure refusal, as `query --anonymous`.
        boolean anonymous = parsed.flag("anonymous");
        String anonymousProblem = anonymousRefusal(anonymous, parsed.value("server", null),
                                                   parsed.value("audience", null));
        if (anonymousProblem != null)
            throw new IllegalArgumentException(anonymousProblem);
        String anonymityProblem = probe.anonymityRefusal(anonymous);
        if (anonymityProblem != null)
            throw new IllegalStateException(anonymityProblem);
        // A caller label names a grant holder in the rehearsal matrix. Nobody holds a grant, so there is no
        // cell to look up and the per-caller invariants would be evaluated against an identity this run
        // does not have.
        if (anonymous && caller != null)
            throw new IllegalArgumentException(
                "--anonymous takes no --caller: a run with no session is not any of the matrix's callers,"
                + " and naming one would file this number under somebody's grant.");
        // A baseline is "what a caller with no scope predicate reads", recorded by a platform super
        // administrator. A signed-out run is the opposite end of the range, and storing its number under
        // that name would make every later comparison read backwards.
        if (anonymous && parsed.flag("as-baseline"))
            throw new IllegalArgumentException(
                "--anonymous cannot record a baseline: the baseline is what an UNRESTRICTED caller reads,"
                + " and this run is the most restricted one there is.");

        boolean entityTable = entityTableAsked(parsed);   // Read here so a bad --table refuses the run.
        String format = exportFormat(parsed);            // ... and so an ungated export refuses before it.
        // READ BEFORE THE TERNARY, which is the whole point: as a ternary argument it is never evaluated on
        // an anonymous run, so `--as org-1 --anonymous` was accepted in silence and ran as nobody. An
        // option that is quietly ignored is worse than one that is refused.
        String slot = slotOf(parsed);
        SessionCache.Entry entry = anonymous ? null
                                             : requireSession(new SessionCache(confDirectory(parsed)), slot);
        Audience audience = anonymous ? null : requireAudience(entry, parsed);
        ServerEndpoint server = anonymous ? endpointOf(parsed.value("server", null))
                                          : ServerEndpoint.parse(entry.server());
        String callerName = anonymous ? ANONYMOUS_CALLER : entry.username();

        if (!anonymous) {
            String audienceProblem = probe.audienceRefusal(audience);
            if (audienceProblem != null)
                throw new IllegalStateException(audienceProblem);
        }

        boolean showRows = parsed.flag("rows");
        if (showRows && !probe.hasRows())
            throw new IllegalArgumentException("Probe '" + probe.name() + "' has no row form.");
        if (showRows && probe.showsPersonalData() && !parsed.flag("confirm-personal-data"))
            throw new IllegalArgumentException(
                "Probe '" + probe.name() + "' answers with personal data, so showing its rows needs"
                + " --confirm-personal-data as well as --rows. The count already makes the point this probe"
                + " exists to make; the rows put names on a screen. (Not a prohibition — a speed bump.)");

        RunLog runLog = new RunLog(logDirectory);
        BaselineStore baselines = new BaselineStore(logDirectory);
        String baselineKey = BaselineStore.keyFor(probe.name(), parameters);

        try (ClientRuntime runtime = connected(server, parsed)) {
            if (anonymous)
                // Declining to open this tool's cache was never enough: the WebFX client restores a SECOND
                // copy from local storage in its own constructor. See CallerSession.forgetInheritedSession.
                CallerSession.forgetInheritedSession();
            if (!anonymous) {
                CallerSession session = CallerSession.restore(entry, timeout(parsed));
                String confirmation = session.confirmAudience();
                if (confirmation != null)
                    throw new IllegalStateException(confirmation);
                String callerProblem = callerRefusal(caller, session.userId());
                if (callerProblem != null)
                    throw new IllegalStateException(callerProblem);
            }

            DqlRunner runner = new DqlRunner(DATA_SOURCE_ID, timeout(parsed));
            long count;
            boolean refused = false;
            ReadPolicy.Refusal refusalReason = null;
            try {
                count = runner.run(probe.dql(), parameters).count();
            } catch (RuntimeException e) {
                // A REFUSAL IS AN ANSWER, not a breakdown — but only this one is. The server turning a read
                // away is the outcome several of these probes exist to see, and rethrowing it exits 2,
                // which is also what a dead bus, a bad argument and a typo exit with. A probe whose success
                // cannot be told apart from the server being down tells nobody anything, so the one
                // sentence the read policy answers with is recognised and carried into the relations.
                //
                // Matched NARROWLY and on purpose. Anything wider would swallow real breakage and report it
                // as a clean pass, which is the failure this whole arrangement exists to prevent, so a
                // statement that is merely wrong must still be an error. READ_POLICY_REFUSAL is the policy's
                // own sentence, and AnonymousProbeCheck reads its source to pin that it still is.
                refusalReason = readRefusalReason(e);
                if (refusalReason == null) {
                    runLog.append(callerName, audience, probe.name(), probe.dql(), -1);
                    throw e;
                }
                refused = true;
                count = -1;
            }
            runLog.append(callerName, audience, probe.name(), probe.dql(), refused ? REFUSED_IN_LOG : count);

            System.out.println("probe    " + probe.name());
            System.out.println("caller   " + callerName
                               + (anonymous ? " (no session: what a signed-out visitor may read)"
                                            : caller == null ? ""
                                            : " (--caller " + caller.label() + ": " + caller.grant() + ")"));
            System.out.println("audience " + (anonymous ? "(none — a signed-out caller carries no arm)"
                                                        : audience.optionValue() + " (confirmed from the token)"));
            System.out.println("dql      " + probe.dql());
            if (parameters.length > 0)
                System.out.println("with     " + Arrays.toString(parameters));
            if (refused)
                // The sentence the server actually sent, not the read policy's in every case: a column
                // deny and the guard's fail-closed answer are different refusals meaning different
                // things, and printing one under the other's words is the kind of label this tool exists
                // not to produce.
                System.out.println("refused  " + refusalReason.sentence()
                                   + "  — turned away " + refusalReason.because()
                                   + ", so there is no count");
            else
                ResultPrinter.printCount(System.out, "count", count);

            if (parsed.flag("as-baseline")) {
                baselines.store(baselineKey, count, System.currentTimeMillis());
                System.out.println();
                System.out.println("Recorded as the UNSCOPED baseline for " + baselineKey + " in "
                                   + baselines.file() + ".");
                System.out.println("That is only true if this session is a platform super administrator — a"
                                   + " caller whose scope has no predicate at all. The tool cannot check that,"
                                   + " and a baseline taken as anybody else makes every later comparison"
                                   + " meaningless rather than wrong.");
                return EXIT_OK;
            }

            if (showRows && refused) {
                System.out.println();
                System.out.println("(no rows: this probe's count form was refused, so its row form would be"
                                   + " refused too)");
            } else if (showRows) {
                System.out.println();
                if (probe.showsPersonalData())
                    System.out.println("⚠️  These rows are personal data. They are not logged; the screen is"
                                       + " yours to clear.");
                int limit = parsed.intValue("limit", DEFAULT_LIMIT);
                int offset = parsed.intValue("offset", 0);
                DqlResult rows = runner.runPaged(probe.rowsDql(), parameters, limit, offset);
                runLog.append(callerName, audience, probe.name() + " (rows)", probe.rowsDql(), rows.rowCount());
                printResult(rows, probe.rowsDql(), entityTable, parsed.flag("no-ids"), offset, format);
            }

            BaselineStore.Baseline baseline = baselines.load(baselineKey);
            System.out.println();
            if (anonymous)
                // NOT the usual nudge. A baseline is what an UNRESTRICTED caller reads, recorded by a
                // platform super administrator — and --as-baseline is refused under --anonymous for that
                // reason, so telling an operator to go and take one would send them at a door this command
                // holds shut. An anonymous probe's relation needs no baseline anyway: it asserts zero.
                System.out.println("unscoped (not applicable — a baseline is what an unrestricted caller"
                                   + " reads, and this run is the most restricted one there is)");
            else if (baseline == null)
                System.out.println("No unscoped baseline for " + baselineKey + " — run this probe once as a"
                                   + " platform super administrator with --as-baseline.");
            else
                System.out.println("unscoped " + baseline.count() + " (recorded "
                                   + Instant.ofEpochMilli(baseline.recordedAtMillis()) + ")");

            Boolean reachable = caller == null || parameters.length == 0 ? null
                : RehearsalMatrix.reachable(caller, ((Number) parameters[0]).intValue());
            if (caller != null && parameters.length > 0 && reachable == null)
                System.out.println("The matrix does not declare whether " + caller.label() + " reaches this"
                                   + " event, so the per-cell invariants are not evaluated.");

            Invariant.Measurement measurement = refused
                ? Invariant.Measurement.refused(probe.name(),
                                                caller == null ? callerName : caller.label(), refusalReason)
                : new Invariant.Measurement(
                    probe.name(), caller == null ? callerName : caller.label(), count,
                    baseline == null ? null : baseline.count(), reachable);
            if (!refused && caller != null && caller.unrestricted())
                measurement = measurement.asUnrestricted();

            System.out.println();
            if (probe.invariants().isEmpty()) {
                System.out.println("This probe asserts nothing: it is a measurement. " + probe.summary());
                return EXIT_NOTHING_EVALUATED;
            }
            int violations = 0, held = 0;
            for (Invariant invariant : probe.invariants()) {
                Invariant.Verdict verdict = invariant.evaluate(measurement);
                System.out.println(verdict.describe());
                if (verdict.violated())
                    violations++;
                else if (verdict.outcome() == Invariant.Verdict.Outcome.HOLDS)
                    held++;
            }
            if (violations > 0)
                return EXIT_VIOLATED;
            return held == 0 ? EXIT_NOTHING_EVALUATED : EXIT_OK;
        }
    }

    /**
     * What the run log and the screen call a run made with no session at all — and, because of that, the one
     * slot name nobody may take. See {@link #slotOf}.
     */
    static final String ANONYMOUS_CALLER = "anonymous";


    /**
     * Whether a typed line is a statement rather than a command.
     *
     * <p><b>Matched on the verb, not on "it is not a command I know".</b> The second reading is the
     * tempting one and it turns every mistyped command into a statement: {@code prob my-conversations}
     * would go to the server and come back as a parse error about something the operator did not write,
     * instead of "Unknown command 'prob'". So the test is narrow — the two verbs this tool's read-only DQL
     * actually begins with — and everything else keeps the dispatch's own refusal.
     *
     * <p>{@code with} is here because DQL supports CTEs, and a probe written as one begins that way.
     */
    static boolean looksLikeDql(String line) {
        String trimmed = line.strip();
        int firstSpace = trimmed.indexOf(' ');
        String verb = (firstSpace < 0 ? trimmed : trimmed.substring(0, firstSpace)).toLowerCase();
        return verb.equals("select") || verb.equals("with");
    }

    /**
     * A short name for WHERE a session is, for the places that say who it is.
     *
     * <h3>Why the prompt needs this</h3>
     *
     * <p>Everything added here to make the caller visible answered "who?" and never "where?". The same
     * cache holds a staging session and a production one, and {@code fo@kbs>} read identically for both.
     * The tool is pointed at production deliberately and legitimately; what it must not do is look the
     * same while doing it.
     *
     * <h3>What it will and will not claim</h3>
     *
     * <p>{@code staging} when the host says so, {@code local} for a loopback, and otherwise THE HOST
     * ITSELF. Not "production": this code cannot know that a host is production, only that it is neither
     * of the two it can recognise, and a label invented from that would be a guess printed as a fact.
     * Naming the host is the honest version and is just as unmistakable beside {@code staging}.
     */
    static String hostLabel(String server) {
        // Moved to ServerEndpoint when the window needed the same answer: see the note there on why two
        // copies of "is this production" is the one duplication this tool cannot afford.
        return ServerEndpoint.hostLabel(server);
    }

    /** Whether this host is one of the two recognisable kinds — used to mark the others in a listing. */
    static boolean isRecognisedEnvironment(String server) {
        return ServerEndpoint.isRecognisedEnvironment(server);
    }

    /**
     * The prompt names who the next line will be asked as.
     *
     * <p>This is the cheapest guard there is against the hazard of holding several identities. The leak
     * found on 2026-11-28 — an anonymous probe answering as whoever had last signed in — went unnoticed
     * because nothing on screen said who was asking; a plausible number from the wrong caller looks exactly
     * like a plausible number from the right one. With four identities in one loop that stops being
     * cosmetic.
     *
     * <p>Read from the cache on every line rather than remembered, because a slot can expire mid-session and
     * a prompt that goes on naming it would be the same mistake in a smaller place. A cache that cannot be
     * read at all still gets a prompt: refusing to print one would end the session over a file the operator
     * may be about to fix.
     *
     * <p><b>The slot AND who is in it</b>, since the naming convention made the slot mean something:
     * {@code bo:alice@staging>}. The slot alone said which drawer and not which person, which was tolerable
     * while every drawer was called {@code default} and is not now that a drawer claims an arm — a {@code bo}
     * holding the wrong colleague is precisely the confusion this prompt exists to prevent.
     */
    private static String replPrompt(SessionCache cache, boolean anonymous, String sessionServer) {
        if (anonymous)
            return ANONYMOUS_CALLER + "@" + hostLabel(sessionServer) + "> ";
        try {
            SessionCache.Entry entry = cache.load(System.currentTimeMillis());
            if (entry == null)
                return "nobody@" + hostLabel(sessionServer) + "> ";
            // The SLOT's own server, not the session's: they agree inside a repl, and when they somehow do
            // not, the one that matters is where this identity's token will be presented.
            return promptCaller(cache.currentSlot(), entry.username())
                   + "@" + hostLabel(entry.server()) + "> ";
        } catch (Exception e) {
            return "?@" + hostLabel(sessionServer) + "> ";
        }
    }

    /** How much of a caller a prompt carries before clipping it. Fits "(approved in a browser)" whole. */
    private static final int PROMPT_CALLER_MAX = 24;

    /**
     * The {@code slot:who} half of a prompt.
     *
     * <h3>The local part, not the whole username</h3>
     *
     * <p>Usernames here are email addresses, so the whole one gives {@code bo:alice@kadampa.net@staging>} —
     * two {@code @} in a prompt, and the one that matters least is the one in the middle. The local part
     * reads as intended and loses nothing that distinguishes one prompt line from another: a slot holds one
     * session, so the slot in front of it has already done the disambiguating.
     *
     * <p>Clipped rather than allowed to run: a device login's label is free text an operator can make as long
     * as they like, and a prompt is not the place to find that out.
     */
    static String promptCaller(String slot, String username) {
        String who = username == null || username.isBlank() ? "?" : username;
        int at = who.indexOf('@');
        if (at > 0)
            who = who.substring(0, at);
        if (who.length() > PROMPT_CALLER_MAX)
            who = who.substring(0, PROMPT_CALLER_MAX - 1) + "…";
        return slot + ":" + who;
    }

    /** One line at a time: from a terminal that can edit and remember, or from a plain stream. */
    private interface ReplInput extends AutoCloseable {
        /** The next line, or null at end of input. */
        String readLine(String prompt);
        /** Whether this one edits and remembers — asked by the banner, so it promises only what it has. */
        boolean edits();
        @Override void close();
    }

    /**
     * The REPL's input, with line editing where there is a terminal to edit in.
     *
     * <p>Two readers rather than one because the command has two uses that want opposite things. Typed at
     * a terminal it wants the up arrow, Ctrl-A/E/W and tab completion — a session is twenty commands, most
     * of them a previous command with one word changed, and retyping those was the whole complaint. Fed a
     * file ({@code kbs repl < commands.txt}, which is how a rehearsal runs) it wants none of that: a line
     * editor on a pipe is at best wasted and at worst echoes and re-wraps a script's own text.
     *
     * <p><b>Which one is decided by stdin, and only by stdin</b> — see {@link #stdinIsTerminal()}. Asking
     * JLine instead looks tempting and is wrong: {@code TerminalBuilder} builds a system terminal whenever
     * the OUTPUT is a tty, so `kbs repl &lt; commands.txt` from an interactive shell got the full editor,
     * raw mode and all, over lines coming from a file. It worked, which is the dangerous part. Measured
     * rather than reasoned: that is what the first build of this did.
     *
     * <p>{@code dumb(true)} is still set, so a terminal that cannot be opened at all — a bare CI runner,
     * an IDE console — answers with a dumb one rather than throwing, and the dumb types fall back too.
     *
     * <p>Anything unexpected falls back rather than fails. A REPL that refuses to start because it could
     * not open a terminal would be worse than one without an up arrow.
     */
    private static ReplInput openReplInput(Path confDirectory, String server) {
        if (!stdinIsTerminal())
            return plainInput();
        Terminal terminal = null;
        try {
            terminal = TerminalBuilder.builder().name("kbs").dumb(true).build();
            String type = terminal.getType();
            if (Terminal.TYPE_DUMB.equals(type) || Terminal.TYPE_DUMB_COLOR.equals(type)) {
                terminal.close();
                return plainInput();
            }
            Path historyFile = historyFileFor(confDirectory, server);
            LineReader reader = buildReplReader(terminal, KbsCli::cachedSlotNames, historyFile);
            Terminal open = terminal;
            return new ReplInput() {
                @Override public boolean edits() {
                    return true;
                }
                @Override public String readLine(String prompt) {
                    try {
                        return reader.readLine(prompt);
                    } catch (UserInterruptException e) {    // Ctrl-C
                        // Abandons the LINE, as a shell does, not the session. Ending it here would make
                        // Ctrl-C on a half-typed command throw away a sign-in, which is the one thing a
                        // session holds that cannot be retyped.
                        return "";
                    } catch (EndOfFileException e) {        // Ctrl-D
                        return null;
                    }
                }
                @Override public void close() {
                    try {
                        // Written HERE rather than left to JLine's own exit handling, so that the mode can
                        // be re-applied immediately afterwards and the operator is told when it cannot be.
                        // write(), not save(): save() leaves the decision of what and whether to write to
                        // JLine's incremental bookkeeping, and with a file this tool had just created it
                        // wrote nothing at all. This says what is meant -- these entries, this file, in
                        // full -- and the cap is applied in memory before it, by HISTORY_SIZE.
                        reader.getHistory().write(historyFile, false);
                        ownerOnly(historyFile);
                    } catch (IOException e) {
                        System.err.println("\u2716 The history was not saved (" + e.getMessage() + ").");
                    }
                    try {
                        open.close();
                    } catch (IOException ignored) {         // Nothing left to do about it at this point.
                    }
                }
            };
        } catch (IOException | RuntimeException e) {
            if (terminal != null)
                try {
                    terminal.close();
                } catch (IOException ignored) {
                }
            System.out.println("  (no line editing — " + e + ")");
            return plainInput();
        }
    }

    /**
     * Whether standard input is a terminal — which is the question "did somebody TYPE this?".
     *
     * <p>Reflection, for one unusual reason: this module compiles at release 17 (the level GWT fixes for
     * the rest of the project) and runs on whatever JDK the developer has, which here is 24. The method
     * that answers exactly, {@code Console.isTerminal()}, arrived in JDK 22 and will not compile at 17.
     *
     * <p>And {@code System.console() != null} alone is not the answer on either side of that line. Up to
     * JDK 21 it meant "both streams are a terminal", which is close enough. From JDK 22 the JDK returns a
     * Console even for redirected streams, so the null check silently became "always true" — the kind of
     * test that goes on passing while it stops meaning anything. Hence: use {@code isTerminal} where it
     * exists, and the null check where it does not, each being right for its own version.
     *
     * <p>Unreachable or broken reflection answers "yes", because the line editor degrades gracefully and
     * refusing one at a real terminal would be the worse mistake.
     */
    private static boolean stdinIsTerminal() {
        Console console = System.console();
        if (console == null)        // JDK 21 and earlier: a redirected stream.
            return false;
        try {
            return (Boolean) Console.class.getMethod("isTerminal").invoke(console);  // JDK 22 and later.
        } catch (NoSuchMethodException e) {
            return true;            // JDK 21 and earlier: a non-null Console IS a terminal.
        } catch (ReflectiveOperationException | RuntimeException e) {
            return true;
        }
    }

    /** Prompts and reads one line, or null at end of input. Flushed, because a prompt nobody sees is a hang. */
    private static ReplInput plainInput() {
        BufferedReader lines = new BufferedReader(new InputStreamReader(System.in));
        return new ReplInput() {
            @Override public boolean edits() {
                return false;
            }
            @Override public String readLine(String prompt) {
                System.out.print(prompt);
                System.out.flush();
                try {
                    return lines.readLine();
                } catch (IOException e) {
                    return null;
                }
            }
            @Override public void close() {
            }
        };
    }

    /**
     * The line reader, built where a check can reach it.
     *
     * <h3>History in memory, never on disk</h3>
     *
     * <p>{@code HISTORY_FILE} is set to null deliberately, not left to JLine's default. The default
     * happens to persist nothing, but that is a fact about a version, and the guarantee wanted here has to
     * hold for every version the build ever resolves.
     *
     * <p>The guarantee: <b>a line typed here can be a credential.</b> {@code probe
     * cart-lookup-without-session --cartUuid …} carries a cart uuid in the clear, which is the password
     * the {@code guest} command deliberately reads through {@link ConsolePrompt#readPassword} so it never
     * appears on a command line; {@code query --param} carries whatever the operator is looking something
     * up by, which is often a person. A history file would write both to a plain file under the home
     * directory, world-readable by umask, outside the directory the deny rules cover and outside every
     * path the anonymiser and the erasure tooling reach. That is precisely the second session store found
     * on 2026-11-28, re-made on purpose. A session's worth of history is worth having; a disk's worth is
     * not worth what it costs.
     *
     * <h3>Completion: the two closed sets, and no third</h3>
     *
     * <p>Command names and probe names, because both are lists this program already has and neither can
     * drift from what it will accept — the probe names come from the catalogue itself, and a check reads
     * the dispatch to confirm the command names. Flags are NOT completed: the only list of them would be
     * a second one, hand-copied beside the specs that define them, and a flag list that is half right is
     * worse than none — it offers an option a command does not take and the refusal names the operator's
     * own typing. Nor are values, ever: an id or a uuid completed from somewhere would be a guess about
     * what the operator meant to ask.
     */
    static LineReader buildReplReader(Terminal terminal, Supplier<List<String>> slotNames, Path historyFile)
            throws IOException {
        // THE FILE IS MADE HERE, by the method that owns it, and owner-only from the moment it exists.
        // Doing it at the call site left the mode a thing a second caller could forget, and left save()
        // writing nothing at all when the file was absent.
        ownerOnly(historyFile);
        // SET ON THE BUILDER, not afterwards. LineReaderBuilder.build() attaches the history, and attach()
        // reads the file there and then -- so a path set after the build is a path the history was never
        // loaded from, and the first save() writes nothing. Found by a check that read back an empty file.
        History history = new WithheldLinesHistory();
        LineReader reader = LineReaderBuilder.builder()
                .terminal(terminal)
                .appName("kbs")
                .history(history)
                .variable(LineReader.HISTORY_FILE, historyFile)
                .variable(LineReader.HISTORY_SIZE, HISTORY_LINES)
                .variable(LineReader.HISTORY_FILE_SIZE, HISTORY_LINES)
                .completer((completing, line, candidates) -> {
                    for (String word : replCompletions(line.words(), line.wordIndex(), slotNames.get()))
                        candidates.add(new Candidate(word));
                })
                .build();
        // ATTACHED EXPLICITLY. Handing the builder a history does not bind it to the reader — it stays
        // without one, which made save() do nothing and made write() throw a NullPointerException out of
        // DefaultHistory.format. Attaching also LOADS the file, which is what lets the up arrow reach the
        // previous session at all. Without this line the feature would have been two bugs in one coat,
        // and the second would have surfaced only as the repl was closing.
        history.attach(reader);
        return reader;
    }

    /**
     * Deletes the typed history.
     *
     * <p>The deletion path, and the reason this feature is allowed to write anything down at all. What
     * lands in that file is personal data outside the database — a statement can carry an address in a
     * WHERE clause — where neither the anonymiser nor the erasure tooling reaches it. A cap and a mode
     * bound it; a way to remove it is the other half, and "delete the file yourself" is not one if nobody
     * can remember what it is called.
     *
     * <p>Separate from {@code signout} on purpose: ending a session and forgetting what was typed are
     * different intentions, and folding them together would mean either surprising people who wanted one
     * or quietly keeping what they thought they had ended.
     */
    private static int forgetHistory(String[] args) throws Exception {
        CliArgs parsed = specFor("forget-history").parse(args);
        refuseStrayWords(parsed, "forget-history", 0);
        // EVERY host's file, because "forget the history" means all of it. One per environment is the
        // right shape for keeping them apart and the wrong shape for clearing them: an operator who wants
        // the production lines gone should not have to know which files exist, or discover one they
        // forgot. Each is named, so what went is visible rather than counted.
        Path confDirectory = confDirectory(parsed);
        int forgotten = 0;
        if (Files.isDirectory(confDirectory))
            try (var entries = Files.list(confDirectory)) {
                // The window's saved statements go too. They are the same thing by another route -- a
                // statement written down as typed, which can hold an address, a name or a cart uuid --
                // and somebody asking to forget what they typed should not have to know that one front
                // end calls it a history and the other a pad.
                for (Path file : entries.filter(f -> f.getFileName().toString().startsWith(HISTORY_FILE_NAME)
                                                     || f.getFileName().toString().startsWith(Scratchpad.FILE_NAME))
                                        .toList())
                    if (Files.deleteIfExists(file)) {
                        System.out.println("  forgotten  " + file);
                        forgotten++;
                    }
            }
        System.out.println(forgotten == 0 ? "There was nothing typed to forget (" + confDirectory + ")."
                                          : forgotten + " file" + (forgotten == 1 ? "" : "s") + " gone.");
        return EXIT_OK;
    }

    /**
     * Creates the file owner-only if it is not there, and refuses to use one anybody else can read.
     *
     * <p>Same bargain as the session cache: the mode is set at CREATE time, because a create-then-chmod
     * leaves a window, and it is checked on the way past, because a file made once with the wrong umask
     * stays wrong for ever and nothing else would notice.
     */
    private static void ownerOnly(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        if (!Files.exists(file))
            Files.createFile(file, PosixFilePermissions.asFileAttribute(
                PosixFilePermissions.fromString("rw-------")));
        PosixFileAttributeView view = Files.getFileAttributeView(file, PosixFileAttributeView.class);
        if (view != null)
            view.setPermissions(PosixFilePermissions.fromString("rw-------"));
    }

    /** How many lines are kept, in memory and on disk. */
    static final int HISTORY_LINES = 100;

    /**
     * The history file's name stem, which is also the literal the deny rules and the credential guard
     * match on. Every per-host file begins with it, so one pattern still covers all of them.
     */
    static final String HISTORY_FILE_NAME = "kbs-cli-history";

    /**
     * The history file for a given host — one per environment, never one shared.
     *
     * <h3>Why per host</h3>
     *
     * <p>The tool runs against staging and production side by side, and the two hold different things. A
     * statement typed against staging carries anonymised values; the same statement against production
     * carries somebody's actual address — and a statement is written to the history AS TYPED. The
     * withholding rule catches {@code --cartUuid} and {@code --param}, not a literal in a WHERE clause,
     * which was said when it was written and only came to matter once production was in routine use.
     *
     * <p>One file would mix the two, so clearing the production lines would cost the staging ones, and a
     * reader could not tell which was which. Separate files make "delete the production history" something
     * a person can actually do — which is deliberately where this stops: the operator decides what is
     * sensitive and clears it. {@code forget-history} removes all of them.
     *
     * <p>Falls back to the bare stem when no host is known, which happens only in a repl started without
     * {@code --server} and with no current session to take one from. Those lines are typed before the
     * session has a host at all.
     */
    static Path historyFileFor(Path confDirectory, String server) {
        String label = server == null ? null : hostLabel(server);
        if (label == null || "?".equals(label))
            return confDirectory.resolve(HISTORY_FILE_NAME);
        // Hosts are already filename-safe; the sweep is for whatever a future label might carry.
        return confDirectory.resolve(
            HISTORY_FILE_NAME + "-" + label.toLowerCase().replaceAll("[^a-z0-9.-]", "-"));
    }

    /**
     * Options whose VALUE is a secret or a person, so the line carrying one is never written down.
     *
     * <p>{@code --cartUuid} mints a guest session: it is a credential, and the {@code guest} command goes
     * to the trouble of reading one through {@link ConsolePrompt#readPassword} so that it never reaches a
     * command line at all. {@code --param} is whatever somebody is being looked up by, which in this
     * database is usually a person.
     *
     * <p>Every FIXED probe parameter joins them, read off the catalogue rather than listed here. A fixed
     * parameter is one the probe binds itself precisely because a real value must not travel on a command
     * line — {@code --madeUpToken} is the first — and a run that supplies one is refused. But the refusal
     * happens at DISPATCH, and JLine has recorded the line by then: without this, the one mistake the
     * fixed-parameter machinery exists to stop would be refused and then written to disk. Taking the
     * names from {@link Probes} rather than repeating them means the second fixed parameter is covered
     * without a second edit, in a file nobody would think to come back to.
     *
     * <p>Withheld from the FILE, not from the session: the up arrow still recalls these lines while the
     * repl is open. What is being refused is the copy that outlives the process.
     */
    private static final List<String> NEVER_WRITTEN_DOWN = neverWrittenDown();

    private static List<String> neverWrittenDown() {
        List<String> options = new ArrayList<>(List.of("--cartUuid", "--param"));
        for (Probe probe : Probes.all())
            for (String parameter : probe.parameters())
                if (probe.isFixed(parameter) && !options.contains("--" + parameter))
                    options.add("--" + parameter);
        return List.copyOf(options);
    }

    /**
     * The history, minus the lines that must not outlive the session.
     *
     * <p>{@code isPersistable} is JLine's own hook for this, consulted when the history is written, so a
     * withheld line is complete in memory and absent from the file — which is the distinction worth
     * drawing. A line's usefulness is mostly within the session; its risk is mostly afterwards.
     *
     * <p>This does NOT make the file safe to read, and it is not meant to. A statement typed in full can
     * hold an address in a WHERE clause, and no list of option names will catch that. The file is treated
     * as what it is: personal data at rest, in {@code conf/}, mode 600, named in the deny rules beside the
     * session cache. This narrows what lands there; the handling is what bounds it.
     */
    static final class WithheldLinesHistory extends DefaultHistory {
        @Override
        public boolean isPersistable(Entry entry) {
            return super.isPersistable(entry) && !carriesSomethingPrivate(entry.line());
        }
    }

    /** Whether a line carries an option this tool will not write to disk. */
    static boolean carriesSomethingPrivate(String line) {
        for (String option : NEVER_WRITTEN_DOWN)
            if (line.contains(option))
                return true;
        return false;
    }

    /**
     * What tab offers for the word being typed — pure, so the rules are checkable without a terminal.
     *
     * <p>JLine filters the candidates against what is typed so far, so returning the whole set is right.
     */
    static List<String> replCompletions(List<String> words, int wordIndex) {
        return replCompletions(words, wordIndex, List.of());
    }

    static List<String> replCompletions(List<String> words, int wordIndex, List<String> slotNames) {
        if (wordIndex <= 0)
            return REPL_COMMANDS;
        if (wordIndex == 1 && !words.isEmpty() && "probe".equals(words.get(0)))
            return PROBE_NAMES;
        // The third closed set, and the one that changes during a session — so it is READ when Tab is
        // pressed rather than captured when the reader was built, or a slot signed into five minutes ago
        // would not complete. 'anonymous' is offered beside them because at this prompt it is one of the
        // things you can become, even though it is the one that is not a session.
        if (wordIndex == 1 && !words.isEmpty() && "as".equals(words.get(0))) {
            List<String> offered = new ArrayList<>(slotNames);
            offered.add(ANONYMOUS_CALLER);
            return offered;
        }
        return List.of();
    }

    /**
     * The slots holding a live session, for completion. Answers an empty list rather than throwing: Tab is
     * not the place to learn that the cache file has the wrong mode, and the next command will say so.
     *
     * <p>Reads {@code conf/} directly, because a completer has no parsed command line to take
     * {@code --conf-dir} from — and the wrapper refuses that option anyway, so there is only ever one.
     */
    private static List<String> cachedSlotNames() {
        try {
            return new SessionCache(Path.of("conf")).slots(System.currentTimeMillis())
                       .stream().map(SessionCache.Slot::name).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    /** Every probe in the catalogue, so a probe added there is completed without a second edit here. */
    private static final List<String> PROBE_NAMES =
        Probes.all().stream().map(Probe::name).toList();

    /**
     * The commands tab offers. Hand-written — the dispatch is a switch and there is nothing to read it
     * from — so {@code ReplCheck} reads the switch out of the source and fails when the two disagree, in
     * BOTH directions. A command missing from here is merely not completed; a name here that the dispatch
     * does not take is worse, because tab would then propose something that refuses.
     *
     * <p>{@code quit} and {@code exit} exist only at this prompt, and the check knows that.
     */
    static final List<String> REPL_COMMANDS =
        List.of("help", "probes", "scenarios", "rehearsal", "signin", "device-login", "guest", "signout",
                "status", "as", "describe", "probe", "scenario", "sweep", "write-sweep", "write-shapes",
                "fields", "query", "analyze",
                "call", "endpoints", "forget-history",
                "table", "quit", "exit");

    /** The options a bare statement would swallow, in the order a reader would try them. */
    private static final List<String> QUERY_OPTIONS =
        List.of("count", "limit", "offset", "param", "confirm-personal-data", "anonymous", "as", "server",
                "audience");

    /**
     * Why this bare statement should have been written the long way, or null when it is fine.
     *
     * <p>Only a trailing option is matched, because that is where one actually gets typed, and only the
     * names this tool knows — so {@code select 1 -- a note} stays a statement with a comment in it, as SQL
     * says it is.
     *
     * <p>That sentence was ahead of the language until December 2026: this method let the comment
     * through and the server then refused the statement, because {@code --} lexed as two minus signs.
     * The {@code .flex} has since learned it, on the same terms this method already used — a space
     * after the marker makes it a comment, {@code --count} with none makes it an option.
     */
    static String optionSwallowedByStatement(String line) {
        String[] words = line.strip().split("\\s+");
        for (int i = Math.max(0, words.length - 2); i < words.length; i++)
            for (String option : QUERY_OPTIONS)
                if (words[i].equals("--" + option))
                    return "'" + words[i] + "' on a bare statement is part of the STATEMENT, not an option —"
                           + " the whole line is the DQL. Write it the long way:  query -c \"<statement>\" "
                           + words[i] + (i == words.length - 2 ? " " + words[words.length - 1] : "");
        return null;
    }

    /**
     * Refuses words a command has no use for, rather than ignoring them.
     *
     * <p>{@code signin as fo --audience front-office} signed in and cached as {@code default}: {@code as}
     * and {@code fo} were positional words, {@code signin} reads none, and nothing said so. The operator
     * had named their session and the tool had not heard \u2014 which it then reported, accurately and
     * uselessly, as "Cached as 'default'".
     *
     * <p>The hint is worth the special case. {@code as <slot>} is a COMMAND and {@code --as <slot>} is an
     * option, so writing one where the other belongs is the obvious mistake rather than a careless one.
     *
     * @param allowed how many words this command genuinely takes ({@code probe <name>} takes one)
     */
    static void refuseStrayWords(CliArgs parsed, String command, int allowed) {
        List<String> words = parsed.positionals();
        if (words.size() <= allowed)
            return;
        List<String> stray = words.subList(allowed, words.size());
        String hint = "";
        if ("as".equals(stray.get(0)))
            hint = stray.size() > 1 ? " Did you mean --as " + stray.get(1) + "?"
                                    : " Did you mean --as <slot>?";
        throw new IllegalArgumentException(
            "'" + command + "' has no use for " + (stray.size() == 1 ? "the word" : "the words") + " '"
            + String.join(" ", stray) + "', so nothing was run rather than running something that ignored "
            + (stray.size() == 1 ? "it" : "them") + "." + hint);
    }

    /**
     * How a result is read: as the result set that arrived, or as the table a UI client would draw.
     *
     * <p>{@code raw} prints what the server sent, which is honest and is not what was asked for: DQL
     * prepends each entity's id, so two fields arrive as four columns. {@code entities} rebuilds the
     * entities and evaluates each select-clause expression against them, which is what every Java and GWT
     * client in this project does \u2014 the columns are then the ones written down, in that order, and an id
     * appears only where {@code id} was asked for.
     *
     * <p>Raw is the default, deliberately. It is the reading that always works, and it is the one to trust
     * when the question is "what did the server actually answer?" \u2014 which is this tool's job more often
     * than drawing a tidy table is.
     */
    private static boolean entityTableAsked(CliArgs parsed) {
        String mode = parsed.value("table", "raw");
        if ("raw".equals(mode))
            return false;
        if ("entities".equals(mode))
            return true;
        throw new IllegalArgumentException("--table takes 'raw' or 'entities', not '" + mode + "'. raw"
                                           + " prints the result set as it arrived; entities rebuilds the"
                                           + " entities and evaluates the select clause against them, as a"
                                           + " Java or GWT client does.");
    }

    /**
     * {@code grid} (the default), {@code csv} or {@code tsv} — and, for the last two, permission.
     *
     * <h3>An export is not another way of printing</h3>
     *
     * <p>The grid is read and scrolls away. CSV and TSV exist to be redirected into a file, and a file of
     * members' details on somebody's laptop is personal data OUTSIDE the database: {@code
     * scripts/gdpr-anonymise} never touches it, {@code erase_past_event} never reaches it, and an erasure
     * request can never find it. That is the whole difference, and it is why the format is gated and the
     * grid is not.
     *
     * <h3>A flag rather than a question</h3>
     *
     * <p>The obvious design is to ask. But the whole point of CSV here is {@code kbs query … --format csv
     * > file.csv}, and a prompt on that either lands in the file or hangs a script waiting for an answer
     * nobody is there to give. So the acknowledgement is {@code --confirm-export}, typed once, in the
     * command, where it is visible in shell history and in a script review.
     *
     * <h3>It gates on the host being UNRECOGNISED, not on it being production</h3>
     *
     * <p>{@link ServerEndpoint#hostLabel} knows {@code local} and {@code staging} and nothing else, so
     * anything unfamiliar — production today, a second environment tomorrow — needs the flag. Wrong in
     * the direction of asking too often, which is the only direction worth being wrong in here.
     */
    private static String exportFormat(CliArgs parsed) {
        String format = parsed.value("format", "grid");
        if (!List.of("grid", "csv", "tsv").contains(format))
            throw new IllegalArgumentException("--format takes 'grid', 'csv' or 'tsv', not '" + format
                + "'. grid is the table you read; csv and tsv are for redirecting into a file.");
        if ("grid".equals(format))
            return format;
        ServerEndpoint endpoint = RunServer.endpoint();
        String server = endpoint == null ? null : endpoint.describe();
        if (!ServerEndpoint.isRecognisedEnvironment(server) && !parsed.flag("confirm-export"))
            throw new IllegalStateException("--format " + format + " writes rows meant to be kept, and this"
                + " session is on " + (server == null ? "an unnamed server" : hostLabel(server))
                + ", which is neither staging nor local. A file of this is personal data outside the"
                + " database: the anonymiser never touches it and an erasure request can never reach it."
                + " Add --confirm-export if that is what you mean to do.");
        return format;
    }

    /**
     * Prints a result the way the command line asked for, falling back rather than failing.
     *
     * <p>The fallback is said out loud. A table silently printed in the other mode would answer a question
     * nobody asked, and the two do not look different enough for that to be noticed.
     */
    private static void printResult(DqlResult result, String statement, boolean entities, boolean hideIds,
                                    int offset, String format) {
        DqlEntityTable.Table table = entities
            ? DqlEntityTable.from(DATA_SOURCE_ID, statement, result) : null;
        if (!"grid".equals(format)) {
            // Exported from the same extraction the grid prints, entity table or raw, so a file can never
            // hold a column the screen did not. Nothing but the rows goes to stdout: no heading, no count,
            // no note, because all of those would land in the file somebody redirects this into.
            char separator = "csv".equals(format) ? DelimitedText.COMMA : DelimitedText.TAB;
            if (table != null)
                System.out.print(DelimitedText.render(table.headers(), List.of(table.cells()), separator));
            else {
                ResultPrinter.Grid grid = ResultPrinter.asGrid(result, hideIds);
                System.out.print(DelimitedText.render(grid.headers(), grid.rows(), separator));
            }
            return;
        }
        if (entities) {
            if (table != null) {
                ResultPrinter.printEntityTable(System.out, table, result.rowCount());
                return;
            }
            System.out.println("(--table entities could not read this statement as entities \u2014 an aggregate"
                               + " is not one \u2014 so this is the raw result set.)");
        }
        ResultPrinter.printRows(System.out, result, offset, hideIds);
    }

    /**
     * The commands that end with a session cached and current — so the repl stops being anonymous when one
     * of them succeeds. Kept beside {@link #REPL_COMMANDS} because adding a fourth way to sign in and
     * forgetting this list would reproduce exactly the bug it was written for.
     */
    static final List<String> SIGN_IN_COMMANDS = List.of("signin", "device-login", "guest");

    /** "'default' (somebody@example.org, front-office)", or just the slot when the cache cannot be read. */
    private static String whoIsAsking(SessionCache cache) {
        try {
            SessionCache.Entry entry = cache.load(System.currentTimeMillis());
            String slot = cache.currentSlot();
            if (entry == null)
                return "'" + slot + "'";
            return "'" + slot + "' (" + entry.username() + ", "
                   + (entry.audience() == null ? "unknown arm" : entry.audience().optionValue()) + ")";
        } catch (Exception e) {
            return "the session just cached";
        }
    }

    /** Commands the shared --server and --audience are offered to. The rest are typed rarely, or take neither. */
    private static final List<String> REPL_DEFAULTED_COMMANDS = List.of("probe", "query");

    /**
     * Runs many commands in one process, against one boot.
     *
     * <h3>What it is for</h3>
     *
     * <p>Every other command pays a full platform boot — module booting, serial codecs, the configuration
     * substitution — before it does anything, and a session is restored from the cache each time. For one
     * measurement that is nothing. For the twenty it takes to walk a rehearsal it is most of the wait, and
     * it is why a probe run feels slow when the probe itself is a counted query.
     *
     * <p><b>And the connection is held for the session.</b> v1 of this shipped saying the boot was the
     * expensive part; measuring said otherwise. A boot is 0.14s, a boot plus a connection plus a REFUSED
     * probe — one the server does no database work for — is 0.62s, and four probes take 2.26s from a
     * shell against 0.61s here. Connecting was the cost, not booting, and the commit that introduced this
     * command claimed the opposite because nobody had measured it.
     *
     * <p>No command changed to get it. Each still writes its own try-with-resources; {@code ClientRuntime}
     * hands back the held connection and ignores the close. What it will NOT do is hand back a connection
     * to a different server than the line asked for: {@code BusService.bus()} is a singleton, so an
     * unchecked reuse would answer from the old host under the new name, which is the shape of every
     * confusion this tool has had.
     *
     * <h3>One process means state outlives a line, and that is the hazard</h3>
     *
     * <p>{@code ClientSideStateSession} is a singleton. Run from a shell, a signed-in command and an
     * anonymous one cannot see each other because they are separate processes; here they share everything.
     * That is exactly the leak found on 2026-11-28, where an anonymous probe answered as whoever had last
     * signed in — intermittent from a shell, and it would be EVERY line here. It is safe only because
     * {@code CallerSession.forgetInheritedSession()} now runs first on both anonymous paths.
     *
     * <p>So the rule for anything added later: a command that changes who the caller is must leave that
     * change where the next line can see it (the session cache does this), and a command that means to be
     * nobody must say so rather than assume it.
     *
     * <h3>The loop survives what a command does not</h3>
     *
     * <p>{@code run} already returns an exit code and catches the two argument exceptions, so a refusal
     * prints and the prompt comes back. Anything else it does not catch is caught here, because a bus that
     * failed on one line is no reason to lose the session on the next.
     */
    private static int repl(String[] args) throws Exception {
        CliArgs parsed = specFor("repl").parse(args);
        String server = parsed.value("server", null);
        String audience = parsed.value("audience", null);
        // A session-wide --anonymous, refused on the same terms a single command refuses it: it needs a
        // server, and it takes no audience, because a signed-out caller has no token to carry an arm. The
        // shorthand below is why this exists at all — a bare statement has nowhere to put a flag, so
        // without this the whole anonymous half of the tool would be unreachable without typing query -c.
        boolean anonymous = parsed.flag("anonymous");   // Mutable: 'as' changes it mid-session.
        // ACKNOWLEDGED ONCE FOR THE SESSION, because a bare statement has nowhere to put a flag. Without
        // it the gate on anonymous row printing becomes a wall rather than a speed bump: every bare line
        // in an anonymous session is refused with advice it cannot follow, and the only way through is
        // the explicit form this shorthand exists to avoid. One deliberate decision at the prompt rather
        // than one per line is weaker — and a gate nobody can satisfy is weaker still, because what
        // people do then is stop using the shorthand and stop reading the message.
        boolean confirmPersonalData = parsed.flag("confirm-personal-data");
        // The session's reading. Mutable, because 'table entities' changes it — and session-wide because a
        // bare statement has nowhere to carry an option, which is exactly the line people type most.
        String tableMode = entityTableAsked(parsed) ? "entities" : "raw";
        String anonymousProblem = anonymousRefusal(anonymous, server, audience);
        if (anonymousProblem != null)
            throw new IllegalArgumentException(anonymousProblem);
        // `repl --as org-1` starts in that identity, which is the same switch 'as' makes and so refuses on
        // the same terms. Done BEFORE the banner, so a repl that could not become who it was asked to be
        // never opens rather than opening as somebody else.
        String startIn = slotOf(parsed);
        if (startIn != null)
            switchTo(new String[]{startIn, "--conf-dir", confDirectory(parsed).toString()});

        // OPENED BEFORE THE BANNER IS PRINTED, because the banner describes it. A line promising the up
        // arrow to somebody reading a script's output is the small kind of false claim that teaches people
        // not to read the rest.
        // WHICH HOST THESE LINES BELONG TO, settled before the first one is read: this repl's --server if
        // it has one, else the host of the session it will be asking as. A repl cannot change host
        // mid-session — one connection, and a slot on another host is refused — so this is stable.
        String historyServer = sessionServer(server);
        if (historyServer == null)
            try {
                SessionCache.Entry current =
                    new SessionCache(confDirectory(parsed)).load(System.currentTimeMillis());
                historyServer = current == null ? null : current.server();
            } catch (Exception e) {
                historyServer = null;   // No host known; the bare file takes these lines.
            }
        ReplInput lines = openReplInput(confDirectory(parsed), historyServer);

        System.out.println("kbs — one boot, many commands. Ctrl-D or 'quit' to leave.");
        if (anonymous)
            System.out.println("  ANONYMOUS: every probe and query runs with no session, as a signed-out"
                               + " visitor. The caller is whoever that is, on every line.");
        if (confirmPersonalData)
            System.out.println("  ⚠️  --confirm-personal-data is set FOR THE WHOLE SESSION: rows print"
                               + " without asking again. They are not logged; the screen is yours to clear.");
        if (server != null)
            System.out.println("  --server " + server + " is added to signin, device-login and guest, and to"
                               + " ANONYMOUS probe and query lines — everything with no session to take a"
                               + " server from. A signed-in probe or query uses its own slot's."
                               + (audience == null ? ""
                                      : " --audience " + audience + " likewise, and a line asking for the"
                                        + " other arm is refused."));
        System.out.println("  One connection is held for the whole session: 0.15s a command here against"
                           + " 0.57s from a shell, measured on four probes.");
        System.out.println("  A line naming a different --server is refused, not answered by the connection"
                           + " already open to another one.");
        System.out.println("  A line starting with select or with IS the statement — no quoting. Use"
                           + " query -c \"…\" for --count, --limit or --param.");
        System.out.println("  'table entities' reads results as a Java or GWT client draws them — the"
                           + " select clause's own columns, no prepended ids. 'table raw' goes back."
                           + " Currently: " + tableMode + ".");
        if (lines.edits())
            System.out.println("  ↑ recalls the last " + HISTORY_LINES + " lines typed against "
                               + hostLabel(historyServer) + ", this session's and the ones before it, and"
                               + " Tab completes a command, probe or slot name. One file PER HOST ("
                               + historyFileFor(confDirectory(parsed), historyServer)
                               + ", mode 600), so staging and production lines never mix; a line carrying"
                               + " a cart uuid or a query parameter is recallable now but never written"
                               + " down. A statement is written AS TYPED, so clear it with"
                               + " 'forget-history' if what you typed is sensitive.");

        // ONE CONNECTION FOR THE SESSION. Each command still writes its own try-with-resources and is
        // unaware of this: ClientRuntime hands back the held one and ignores the close. Measured rather
        // than assumed — a boot is 0.14s and a boot plus a connection plus a refused probe is 0.62s, so
        // connecting is most of what a command spends, not booting.
        ClientRuntime.startReusingConnections();
        SessionCache cache = new SessionCache(confDirectory(parsed));
        int last = EXIT_OK;
        try {
        while (true) {
            String line = lines.readLine(replPrompt(cache, anonymous, sessionServer(server)));
            if (line == null)   // Ctrl-D
                break;
            line = line.strip();
            if (line.isEmpty())
                continue;
            if (line.equals("quit") || line.equals("exit"))
                break;
            String[] lineArgs;
            if (looksLikeDql(line)) {
                // The whole line is the statement, unsplit and unquoted — which is the point. Most lines
                // typed here are DQL, and `query -c "…"` made the common case carry the quoting that only
                // the rare one needs. Anything more (--count, --limit, --param) still uses the explicit
                // form; a shorthand that grew options would have to guess where the statement ended.
                // AN OPTION ON A BARE STATEMENT IS SWALLOWED BY IT, so say so rather than send it. The
                // shorthand takes the whole line as the statement, which is the point -- but a trailing
                // --count then travels to the server inside the DQL, and what comes back is a refusal
                // advising the operator to use --count, which is what they just typed. Matched on the
                // known option names and on a '--' with no space, so a SQL comment ('-- like this') is
                // untouched.
                String swallowed = optionSwallowedByStatement(line);
                if (swallowed != null) {
                    System.err.println("\u2716 " + swallowed);
                    last = EXIT_ERROR;
                    continue;
                }
                lineArgs = new String[]{"query", "-c", line};
            } else try {
                lineArgs = splitCommandLine(line);
            } catch (IllegalArgumentException e) {
                System.err.println("✖ " + e.getMessage());
                last = EXIT_ERROR;
                continue;
            }
            if (lineArgs.length == 0)
                continue;
            if ("repl".equals(lineArgs[0])) {
                System.err.println("✖ Already in a repl. 'quit' leaves this one.");
                last = EXIT_ERROR;
                continue;
            }
            // 'table <mode>' is handled HERE for the same reason 'as anonymous' is: it changes this
            // loop's state rather than the cache's or the server's. It is also the only way a BARE
            // STATEMENT reaches the mode, the shorthand having nowhere to put an option.
            if ("table".equals(lineArgs[0])) {
                String asked = lineArgs.length == 2 ? lineArgs[1] : null;
                if (!"raw".equals(asked) && !"entities".equals(asked)) {
                    System.err.println("\u2716 'table' takes 'raw' or 'entities'. raw prints the result set as"
                                       + " it arrived; entities rebuilds the entities and evaluates the"
                                       + " select clause against them. Currently: " + tableMode + ".");
                    last = EXIT_ERROR;
                    continue;
                }
                tableMode = asked;
                System.out.println("Reading results as " + ("raw".equals(asked)
                    ? "the raw result set, ids and all."
                    : "the table a Java or GWT client would draw: the select clause's own columns."));
                last = EXIT_OK;
                continue;
            }
            // 'as anonymous' is handled HERE and not in the dispatch, because being nobody is a property of
            // this loop rather than of the cache: there is no token to make current. It sets the same flag
            // --anonymous sets, so the two cannot drift, and it clears the inherited session the same way a
            // single anonymous command does — without which the next probe would run as whoever the previous
            // line was, which is precisely the leak this whole arrangement is built around.
            if (lineArgs.length == 2 && "as".equals(lineArgs[0]) && ANONYMOUS_CALLER.equals(lineArgs[1])) {
                if (sessionServer(server) == null) {
                    System.err.println("✖ 'as " + ANONYMOUS_CALLER + "' needs a server, because there is no"
                                       + " session to take one from, and this repl has neither been given"
                                       + " one nor connected yet. Start it with --server <url>, or run a"
                                       + " command as a cached identity first.");
                    last = EXIT_ERROR;
                    continue;
                }
                anonymous = true;
                CallerSession.forgetInheritedSession();
                System.out.println("Now asking as nobody: no session, as a signed-out visitor.");
                last = EXIT_OK;
                continue;
            }
            // A SLOT ON ANOTHER HOST IS REFUSED AT THE SWITCH, which is the step that is wrong. One repl
            // holds one connection; ClientRuntime refuses a second endpoint, and it says so well — but it
            // says so on the first thing typed AFTER the switch, by which time the tool has already
            // announced "Now asking as 'me'" and the prompt is naming an identity that cannot answer.
            if (lineArgs.length == 2 && "as".equals(lineArgs[0])) {
                String elsewhere = slotOnAnotherHost(cache, lineArgs[1], server);
                if (elsewhere == null)
                    elsewhere = slotOfAnotherArm(cache, lineArgs[1], audience);
                if (elsewhere != null) {
                    System.err.println("✖ " + elsewhere);
                    last = EXIT_ERROR;
                    continue;
                }
            }
            // Coming BACK from anonymous — but only if the line WORKS, which is why these are flags read
            // after it has run rather than assignments before it. Dropping it up front left a refused
            // `as org-1` in neither state: no longer anonymous, and not the identity it had just failed to
            // become. The prompt said 'nobody' and the operator had asked for neither.
            //
            // A SIGN-IN COUNTS AS A SWITCH. Typing `signin` at this prompt can only mean "be this person
            // now", and the cache agrees — store() makes the new session current. Only the repl's own
            // --anonymous disagreed, so a successful sign-in was followed by a prompt still reading
            // 'anonymous@kbs>' and every later line still asking as nobody. The flag outlived the thing it
            // described, which is the same fault as the two before it.
            //
            // No host check is needed here, unlike `as`: a sign-in inside a repl had to connect, and
            // ClientRuntime refuses a second endpoint, so a sign-in that SUCCEEDED is on this repl's host.
            boolean switching = lineArgs.length == 2 && "as".equals(lineArgs[0]);
            boolean signingIn = SIGN_IN_COMMANDS.contains(lineArgs[0]);
            if (signingIn) {
                String contradiction = signInArmContradiction(lineArgs, audience);
                if (contradiction != null) {
                    System.err.println("\u2716 " + contradiction);
                    last = EXIT_ERROR;
                    continue;
                }
            }
            try {
                last = run(withReplDefaults(lineArgs, sessionServer(server), audience, anonymous,
                                            confirmPersonalData, tableMode));
                if ((switching || signingIn) && last == EXIT_OK) {
                    // SAID OUT LOUD when it changes who is asking. The prompt will show it on the next
                    // line, but a change of identity that the operator did not type as a switch is worth a
                    // sentence of its own.
                    if (anonymous && signingIn)
                        System.out.println("No longer anonymous: " + whoIsAsking(cache)
                                           + " is current, and the next line asks as them.");
                    anonymous = false;
                }
            } catch (RuntimeException e) {
                // run() catches the argument exceptions; this catches the rest, so one failed line does not
                // end a session somebody signed into.
                System.err.println("✖ " + e);
                last = EXIT_ERROR;
            }
        }
        } finally {
            // Closed once, here, however the loop ended. The terminal too: it put the tty into raw mode
            // to read a keystroke at a time, and a process that exits without restoring it leaves the
            // shell it came from without an echo.
            lines.close();
            ClientRuntime.stopReusingConnections();
        }
        return last;
    }

    /**
     * Adds the session-wide {@code --server} and {@code --audience} to a line that does not carry them.
     *
     * <p><b>{@code --audience} is withheld from an anonymous line, and that is not a special case but the
     * rule being respected:</b> {@code --anonymous} REFUSES an audience, because a signed-out caller has no
     * token to carry an arm. Injecting one would turn a convenience into a refusal the operator did not
     * write and could not see in what they typed.
     */
    /** The common case: no standing acknowledgement of personal data. */
    static String[] withReplDefaults(String[] lineArgs, String server, String audience, boolean anonymous) {
        return withReplDefaults(lineArgs, server, audience, anonymous, false);
    }

    static String[] withReplDefaults(String[] lineArgs, String server, String audience, boolean anonymous,
                                     boolean confirmPersonalData) {
        return withReplDefaults(lineArgs, server, audience, anonymous, confirmPersonalData, null);
    }

    /**
     * @param tableMode the session's reading, added to probe and query lines. It is the ONLY way a bare
     *                  statement can reach it: the shorthand sends the whole line as the DQL, so there is
     *                  nowhere to put an option, and a trailing one is refused rather than swallowed.
     */
    static String[] withReplDefaults(String[] lineArgs, String server, String audience, boolean anonymous,
                                     boolean confirmPersonalData, String tableMode) {
        if (lineArgs.length == 0)
            return lineArgs;
        // A SIGN-IN TAKES BOTH, ALWAYS. The rule below -- withhold what the slot already records -- is
        // about a line that PRESENTS a session. A sign-in CREATES one, so there is nothing yet to
        // contradict, and the server cannot be wrong either way: a sign-in inside a repl has to connect,
        // and ClientRuntime refuses a second endpoint, so the only server it can succeed against is this
        // session's. Making the operator retype it on every signin was asking them to repeat the one
        // answer that was never in doubt.
        if (SIGN_IN_COMMANDS.contains(lineArgs[0])) {
            List<String> signIn = new ArrayList<>(Arrays.asList(lineArgs));
            if (server != null && !signIn.contains("--server")) {
                signIn.add("--server");
                signIn.add(server);
            }
            if (audience != null && !signIn.contains("--audience")) {
                signIn.add("--audience");
                signIn.add(audience);
            }
            return signIn.toArray(new String[0]);
        }
        // STATUS IS TOLD WHETHER THIS RUN IS ANONYMOUS, and nothing else. It needs no server and no arm --
        // it presents nothing -- but it is the one command that answers "who is asking?", and answering
        // that from the cache alone contradicted the prompt the operator was looking at.
        if ("status".equals(lineArgs[0])) {
            if (!anonymous || Arrays.asList(lineArgs).contains("--anonymous"))
                return lineArgs;
            List<String> withFlag = new ArrayList<>(Arrays.asList(lineArgs));
            withFlag.add("--anonymous");
            return withFlag.toArray(new String[0]);
        }
        if (!REPL_DEFAULTED_COMMANDS.contains(lineArgs[0]))
            return lineArgs;
        List<String> out = new ArrayList<>(Arrays.asList(lineArgs));
        if (anonymous && !out.contains("--anonymous"))
            out.add("--anonymous");
        if (confirmPersonalData && !out.contains("--confirm-personal-data"))
            out.add("--confirm-personal-data");
        if (tableMode != null && !out.contains("--table")) {
            out.add("--table");
            out.add(tableMode);
        }
        boolean anonymousLine = out.contains("--anonymous");
        // THE SERVER GOES TO ANONYMOUS LINES ONLY, for the same reason the audience is withheld from them:
        // an argument the repl adds, which the operator cannot see in what they typed, must not be able to
        // produce a refusal. A signed-in line takes its server from its own slot -- probe() and query()
        // connect with entry.server() and read --server for nothing but the mismatch guard -- so injecting
        // one here could only ever agree with the slot or contradict it. It contradicted it: a repl started
        // against the front-office host refused every line of a slot signed in against the back-office one,
        // naming a --server nobody had written. A --server the operator types IS still compared, which is
        // what that guard is for.
        if (server != null && anonymousLine && !out.contains("--server")) {
            out.add("--server");
            out.add(server);
        }
        // THE AUDIENCE IS NEVER ADDED, to either kind of line, and for two different reasons that meet
        // here. An anonymous line refuses one, because a signed-out caller has no token to carry an arm. A
        // signed-in line does not need one: its slot records the arm, and requireAudience uses the cached
        // value when the line names none. So a repl-wide --audience is an assertion about the session
        // rather than an argument to pass on, and it is checked at the switch, where it can be acted on.
        return out.toArray(new String[0]);
    }

    /**
     * Splits a typed line the way a shell would, for the quoting that matters here: {@code -c "select …"}.
     *
     * <p>Only quotes and whitespace. No escapes, no expansion, no substitution — a line typed at this
     * prompt is not a shell command and should not quietly behave like one, least of all in a tool whose
     * arguments include DQL and whose operator may paste something.
     *
     * @throws IllegalArgumentException when a quote is left open, rather than guessing where it ended
     */
    static String[] splitCommandLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
        boolean inWord = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == quote)
                    quote = 0;
                else
                    current.append(c);
            } else if (c == '\'' || c == '"') {
                quote = c;
                inWord = true;
            } else if (Character.isWhitespace(c)) {
                if (inWord) {
                    out.add(current.toString());
                    current.setLength(0);
                    inWord = false;
                }
            } else {
                current.append(c);
                inWord = true;
            }
        }
        if (quote != 0)
            throw new IllegalArgumentException("Unclosed " + quote + " quote. Nothing was run — close it and"
                                               + " try again, rather than having part of a statement read as"
                                               + " an option.");
        if (inWord)
            out.add(current.toString());
        return out.toArray(new String[0]);
    }

    /**
     * The plan of the SQL a statement becomes <b>for another caller</b>, read scope included.
     *
     * <h3>Three steps, two identities, one connection</h3>
     *
     * <p>Arm as the administrator, run as the caller under test, collect as the administrator. The plan of
     * a scoped read IS the scope predicate, and the callers whose plans are worth seeing — a guest, a
     * member, a signed-out visitor — are exactly the ones who must not be shown it. So the measurement is
     * taken under their scope and the answer is delivered to somebody entitled to read it; the caller under
     * test runs an ordinary read it was already allowed to run, and needs no new permission at all.
     *
     * <p>It works because all three steps happen on ONE connection from ONE process, so the server sees one
     * run id throughout — which is what the capture is keyed on, and what stops a stranger running the same
     * statement from being captured instead. A repl holds that connection and runs one line at a time, so
     * nothing can interleave; a one-shot run opens it and closes it around the three steps.
     *
     * <p><b>It refuses rather than falling back.</b> No administrator slot, or one on a different server
     * from the caller under test, and it says so. Analysing as the caller instead is the one thing that
     * must not happen: it would answer a different question under the name of the one that was asked.
     */
    private static int analyzeStatement(String[] args) throws Exception {
        CliArgs parsed = specFor("analyze").parse(args);
        refuseStrayWords(parsed, "analyze", 0);
        String statement = parsed.value("c", null);
        String file = parsed.value("f", null);
        if (statement == null && file == null)
            throw new IllegalArgumentException("Give a statement with -c \"...\" or a file with -f <path>.");
        if (statement != null && file != null)
            throw new IllegalArgumentException("Give -c or -f, not both.");
        List<Object> parameterValues = new ArrayList<>();
        for (String value : parsed.values("param"))
            parameterValues.add(asParameter(value));
        Object[] parameters = parameterValues.toArray();

        Path confDirectory = confDirectory(parsed);
        if (file != null)
            statement = readStatementFile(confDirectory, file);
        boolean anonymous = parsed.flag("anonymous");
        String adminSlot = parsed.value("admin", SlotNames.SUPER);
        SessionCache cache = new SessionCache(confDirectory);
        long now = System.currentTimeMillis();

        SessionCache.Entry admin = cache.load(now, adminSlot);
        if (admin == null)
            throw new IllegalStateException(
                "Analyze needs an administrator session in slot '" + adminSlot + "', and there is none."
                + " Sign in to it (signin --as " + adminSlot + "), or name another with --admin <slot>. A"
                + " plan of a scoped read contains the scope itself, so the server hands one only to a"
                + " platform super administrator — which is why this cannot simply analyse as the caller.");
        // The administrator's session is loaded beside requireSession, so it is asked the same question.
        refuseUnattended(admin);
        SessionCache.Entry under = anonymous ? null : requireSession(cache, slotOf(parsed));
        ServerEndpoint server = ServerEndpoint.parse(admin.server());
        if (server == null)
            throw new IllegalStateException("Slot '" + adminSlot + "' records no usable server.");
        // Both identities on ONE server, or the arm and the run never meet.
        if (!anonymous && !server.describe().equals(admin.server() == null ? null : ServerEndpoint.parse(under.server()).describe()))
            throw new IllegalStateException(
                "Slot '" + adminSlot + "' is on " + hostLabel(admin.server()) + " and the caller to analyse"
                + " is on " + hostLabel(under.server()) + ". An analysis arms and runs on one connection, so"
                + " both must be on one server.");
        String askedServer = parsed.value("server", null);
        if (askedServer != null && !server.describe().equals(ServerEndpoint.parse(askedServer) == null
                                                             ? askedServer : ServerEndpoint.parse(askedServer).describe()))
            throw new IllegalStateException(
                "--server names " + hostLabel(askedServer) + " but slot '" + adminSlot + "' is on "
                + hostLabel(admin.server()) + ". The administrator's session decides where this runs.");

        String callerName = anonymous ? ANONYMOUS_CALLER : under.username();
        System.out.println("caller   " + callerName + (anonymous ? " (no session: what a signed-out visitor may read)" : ""));
        System.out.println("admin    " + admin.username() + " in slot '" + adminSlot + "'");
        System.out.println("server   " + hostLabel(admin.server()));
        System.out.println("dql      " + statement);
        if (parameters.length > 0)
            System.out.println("with     " + Arrays.toString(parameters));

        try (ClientRuntime runtime = connected(server, parsed)) {
            // 1 — as the administrator
            CallerSession.restore(admin, timeout(parsed));
            DqlAnalyze.arm(statement, timeout(parsed));
            // 2 — as the caller under test: an ordinary read, refusals included
            if (anonymous)
                CallerSession.forgetInheritedSession();
            else
                CallerSession.restore(under, timeout(parsed));
            String ran = null;
            boolean refused = false;
            DqlResult read = null;
            // ONLY THE CALL IS IN HERE. Reading the result afterwards is this tool's own business, and a
            // failure at that point is a bug here rather than an answer from the server — reporting it as
            // "refused as <caller>" said the server had turned the caller away when it had not. It cost
            // one confusing line on the first real run: rowCount() is the number of rows, count() is for
            // 'select count(1) as n' statements, and the wrong one threw AFTER a perfectly good read.
            try {
                read = new DqlRunner(DATA_SOURCE_ID, timeout(parsed)).run(statement, parameters);
            } catch (RuntimeException refusal) {
                // A refusal is an answer: the statement never became SQL, so no plan exists or ever will.
                refused = true;
                ran = refusal.getMessage();
            }
            if (!refused)
                ran = read.rowCount() + " rows read as " + callerName;
            // 3 — as the administrator again
            CallerSession.restore(admin, timeout(parsed));
            if (refused) {
                System.out.println();
                System.out.println("✖ refused as " + callerName + ": " + ran);
                System.out.println("  The statement never became SQL, so there is no plan. For a scoped read"
                                   + " that is an answer in itself.");
                return EXIT_OK;
            }
            DqlAnalyze.Capture captured = awaitCapture(statement, timeout(parsed));
            System.out.println();
            System.out.println(ran);
            if (captured == null || !captured.ready()) {
                System.out.println("✖ no plan was captured ("
                                   + (captured == null ? "nothing came back" : captured.status()) + ")."
                                   + " An arm is claimed by one occurrence on this connection and expires"
                                   + " after a minute; run it again to ask for another.");
                return EXIT_OK;
            }
            System.out.println();
            System.out.println("captured for  " + (captured.caller() == null ? callerName : captured.caller())
                               + (captured.parameters() == null ? "" : "   ·   " + captured.parameters()));
            System.out.println();
            System.out.println("-- SQL the server produced, read scope included");
            System.out.println(captured.sql());
            System.out.println();
            // Said once, because a plan is not the harmless-looking thing it resembles: EXPLAIN prints the
            // values a query was run with, and the scope arrays of the caller it was captured for.
            System.out.println("-- EXPLAIN (ANALYZE, BUFFERS) — prints the bound values and this caller's scope");
            System.out.println(captured.plan());
            return EXIT_OK;
        }
    }

    /** Collects the capture, giving the EXPLAIN time to finish — it is fired off, not awaited, server-side. */
    private static DqlAnalyze.Capture awaitCapture(String statement, long timeoutMillis) {
        long giveUpAt = System.currentTimeMillis() + ANALYZE_WAIT_MILLIS;
        DqlAnalyze.Capture result = DqlAnalyze.read(statement, timeoutMillis);
        while (DqlAnalyze.stillComing(result) && System.currentTimeMillis() < giveUpAt) {
            try {
                Thread.sleep(400);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
            result = DqlAnalyze.read(statement, timeoutMillis);
        }
        return result;
    }

    /** How long to wait for a capture after the caller under test has run. */
    private static final long ANALYZE_WAIT_MILLIS = 25_000;

    private static int query(String[] args) throws Exception {
        CliArgs parsed = specFor("query").parse(args);
        refuseStrayWords(parsed, "query", 0);
        // WITH THE OTHER ARGUMENT CHECKS, not beside the cache read further down. A contradiction between
        // --as and --anonymous is a fault in what was typed, and a fault in what was typed should be
        // reported before the gates about what the answer may contain.
        String slot = slotOf(parsed);
        boolean entityTable = entityTableAsked(parsed);   // Read here so a bad --table refuses the run.
        String format = exportFormat(parsed);            // ... and so an ungated export refuses before it.
        String statement = parsed.value("c", null);
        String file = parsed.value("f", null);
        if (statement == null && file == null)
            throw new IllegalArgumentException("Give a statement with -c \"...\" or a file with -f <path>.");
        if (statement != null && file != null)
            throw new IllegalArgumentException("Give -c or -f, not both.");

        List<Object> parameterValues = new ArrayList<>();
        for (String value : parsed.values("param"))
            parameterValues.add(asParameter(value));
        Object[] parameters = parameterValues.toArray();

        Path logDirectory = logDirectory(parsed);
        Path confDirectory = confDirectory(parsed);
        if (file != null)
            statement = readStatementFile(confDirectory, file);
        RunLog runLog = new RunLog(logDirectory);

        // Anonymous: no session is read, restored or sent - the run asks what a signed-out visitor may read. The
        // cache is not even opened, so a session cached there can never ride along by accident.
        boolean anonymous = parsed.flag("anonymous");
        String anonymousProblem = anonymousRefusal(anonymous, parsed.value("server", null), parsed.value("audience", null));
        if (anonymousProblem != null)
            throw new IllegalArgumentException(anonymousProblem);
        String rowsProblem = anonymousRowsRefusal(anonymous, parsed.flag("count"),
                                                  parsed.flag("confirm-personal-data"));
        if (rowsProblem != null)
            throw new IllegalArgumentException(rowsProblem);
        SessionCache.Entry entry = anonymous ? null
                                             : requireSession(new SessionCache(confDirectory), slot);
        Audience audience = anonymous ? null : requireAudience(entry, parsed);
        ServerEndpoint server = anonymous ? endpointOf(parsed.value("server", null)) : ServerEndpoint.parse(entry.server());
        String callerName = anonymous ? ANONYMOUS_CALLER : entry.username();

        try (ClientRuntime runtime = connected(server, parsed)) {
            if (anonymous) {
                // See CallerSession.forgetInheritedSession: not opening this tool's cache left a second,
                // unmentioned copy in local storage, which the client restores before any of this runs.
                CallerSession.forgetInheritedSession();
                System.out.println("caller   " + ANONYMOUS_CALLER + " (no session: what a signed-out visitor may read)");
            } else {
                CallerSession session = CallerSession.restore(entry, timeout(parsed));
                String confirmation = session.confirmAudience();
                if (confirmation != null)
                    throw new IllegalStateException(confirmation);
                System.out.println("caller   " + entry.username() + " (" + audience.optionValue() + ", confirmed)");
            }
            DqlRunner runner = new DqlRunner(DATA_SOURCE_ID, timeout(parsed));
            // A statement from -c was typed by the operator, so echoing it says what ran. A statement from
            // -f is FILE CONTENT, and printing file content is what turned this command into a way to read
            // a file aloud — see readStatementFile. The same reasoning governs what reaches the run log,
            // which is the LESS protected of the two: it is neither mode 600 nor named in the credential
            // guard, so content that must not be printed must certainly not be appended there.
            String shown = file == null ? statement : "(from " + file + ")";
            System.out.println("dql      " + shown);
            if (parsed.flag("count")) {
                long count = runner.run(statement, parameters).count();
                runLog.append(callerName, audience, file == null ? "-c" : "-f", shown, count);
                ResultPrinter.printCount(System.out, "count", count);
            } else {
                int limit = parsed.intValue("limit", DEFAULT_LIMIT);
                int offset = parsed.intValue("offset", 0);
                // A STATEMENT THAT PAGES ITSELF IS LEFT ALONE. The default limit is a cap against printing
                // 294,713 rows by accident, and a statement ending in 'limit 50' is already bounded -- by a
                // number the operator chose. Appending a second clause was refused, correctly, but the
                // refusal then stood between somebody and a statement that was fine: `select ... limit 50`
                // simply did not run, and the advice it gave ("run it with -c as written") was impossible,
                // because -c is how it was already being run.
                //
                // Only a CONTRADICTION is refused now: a statement with its own clause AND a --limit or
                // --offset asked for beside it, where honouring either silently would make a paged result
                // look complete.
                String ownPaging = DqlRunner.existingPagingClause(statement);
                boolean pagingAsked = parsed.value("limit", null) != null
                                      || parsed.value("offset", null) != null;
                DqlResult result;
                if (ownPaging == null)
                    result = runner.runPaged(statement, parameters, limit, offset);
                else if (pagingAsked)
                    throw new IllegalArgumentException(
                        "This statement ends with its own '" + ownPaging + "' clause, and --limit or --offset"
                        + " was given as well. Drop one: the clause in the statement, or the option.");
                else {
                    result = runner.run(statement, parameters);
                    System.out.println("(paged by the statement's own '" + ownPaging + "' clause, so the"
                                       + " default limit of " + DEFAULT_LIMIT + " did not apply)");
                    offset = 0;   // The row numbers printed are the statement's own, not an added window's.
                }
                runLog.append(callerName, audience, file == null ? "-c" : "-f", shown, result.rowCount());
                if (anonymous) {
                    System.out.println();
                    System.out.println("\u26a0\ufe0f  These rows were read with NO SESSION. Whatever is in them is"
                                       + " readable by anyone who can reach this bus — which is the finding, if"
                                       + " they hold anything personal. They are not logged; the screen is yours"
                                       + " to clear.");
                }
                printResult(result, statement, entityTable, parsed.flag("no-ids"), offset, format);
            }
            // No invariant: an arbitrary statement is a probe record with none, exactly as the design note
            // intended. Nothing was asserted, and the exit code says so rather than implying a pass.
            return EXIT_NOTHING_EVALUATED;
        }
    }

    /**
     * One call to one ALLOW-LISTED server endpoint, as the current caller (or nobody), printing what came back.
     *
     * <p>Only the names in {@link Endpoints#ENDPOINTS} are accepted, never a raw address: an address is an
     * operation, and this is a tool for asking what READS answer. The argument is sent as typed — the server's
     * own validation is part of what is being looked at, so nothing is checked here beyond turning a number
     * into a number.
     *
     * <p>The cart read-back's credential, the cart uuid, is read at a prompt like a password and never taken
     * from the command line, for the reason {@code guest} gives.
     */
    private static int call(String[] args) throws Exception {
        CliArgs parsed = specFor("call").parse(args);
        String slot = slotOf(parsed);
        List<String> words = parsed.positionals();
        if (words.isEmpty())
            throw new IllegalArgumentException("Name an endpoint: " + endpointNames() + ". 'endpoints' lists them.");
        Endpoints.Endpoint endpoint = Endpoints.byName(words.get(0));
        if (endpoint == null)
            throw new IllegalArgumentException("'" + words.get(0) + "' is not an endpoint this tool calls. Only "
                                               + endpointNames() + " are: a bus address is an operation, and"
                                               + " this tool calls only the ones that read.");
        boolean cart = endpoint == Endpoints.CART_PENDING_BOOKINGS;
        boolean takesNothing = Endpoints.argumentsOf(endpoint).isEmpty();
        int expected = wordsExpectedFor(endpoint);
        if (words.size() != expected)
            throw new IllegalArgumentException(cart
                ? "Usage: call cart-pending-bookings <eventId> <documentId,documentId,...> (the cart uuid is asked"
                  + " for at a prompt)"
                : takesNothing
                    ? "Usage: call " + endpoint.name() + " — it takes nothing. " + endpoint.summary()
                    : "Usage: call " + endpoint.name() + " <value> — " + endpoint.summary());

        return withCaller(parsed, slot, (kind, timeoutMillis) -> {
            // THE SHAPE IS Endpoints', not this method's. The window asks for the same values at the
            // same endpoint, and two places spelling out what cartPendingBookings unpacks is two places
            // to get it wrong -- the server answers a wrong shape with one word, "Invalid".
            Object argument;
            if (cart) {
                char[] secret = ConsolePrompt.readPassword("Cart uuid (from the booking's link): ");
                if (secret == null || secret.length == 0)
                    throw new IllegalArgumentException("No cart uuid given.");
                String cartUuid = new String(secret);
                Arrays.fill(secret, '\0');
                argument = Endpoints.argumentFor(endpoint,
                    List.of(cartUuid, words.get(1), "false", words.get(2)));
            } else
                argument = Endpoints.argumentFor(endpoint,
                                                 takesNothing ? List.of() : List.of(words.get(1)));
            System.out.println("endpoint " + endpoint.name() + " (" + endpoint.address() + ")");
            BusCallRunner.Outcome outcome = new BusCallRunner(timeoutMillis).call(endpoint.address(), argument);
            if (outcome.refused())
                System.out.println("refused  \"" + outcome.refusal() + "\"");
            else if (endpoint == Endpoints.ENTRY_GUARD_PROBE && !parsed.flag("raw"))
                // THE COUNTS ARE THE POINT, and they are read from EntryGuardReport rather than worked
                // out here, so that the window says the same thing about the same reply. Printing the
                // reply instead buries a four-line answer in 950 lines; --raw is there for the reply.
                for (String line : EntryGuardReport.of(outcome.reply()).lines())
                    System.out.println(line);
            else if (endpoint == Endpoints.HTTP_ROUTES && parsed.flag("diff")) {
                // THE ONE PLACE THIS TOOL REPORTS A VERDICT RATHER THAN AN ANSWER, so it is the one
                // place the exit code carries meaning: a deploy step wants 1 when a route it does not
                // know about is serving traffic, and the printed lines for the person who then reads
                // the log. EXIT_NOTHING_EVALUATED everywhere else in this method is right for "here is
                // what came back"; it would be wrong here, because a disagreement IS the finding.
                HttpRouteDiff.Report report = HttpRouteDiff.of(outcome.reply());
                for (String line : report.lines())
                    System.out.println(line);
                return report.agrees() ? EXIT_OK : EXIT_VIOLATED;
            }
            else
                System.out.println("reply    " + Endpoints.render(outcome.reply()));
            return EXIT_NOTHING_EVALUATED;
        });
    }

    /**
     * How many words {@code call} needs on the line for this endpoint, its name included.
     *
     * <p><b>Factored out so that what a check exercises and what the command line meets are one rule.</b>
     * It used to be written inside {@code call} as {@code cart ? 3 : 2}, a number standing beside the
     * endpoint rather than derived from it -- correct only while every endpoint but one took exactly one
     * value. ENTRY_GUARD_PROBE takes none, which made that number wrong in a way no check could see,
     * because nothing could reach it.
     */
    static int wordsExpectedFor(Endpoints.Endpoint endpoint) {
        // The cart's four arguments are not four words: the uuid is read at a prompt like a password, and
        // includeCancelled is not offered on the line at all.
        if (endpoint == Endpoints.CART_PENDING_BOOKINGS)
            return 3;
        return Endpoints.argumentsOf(endpoint).isEmpty() ? 1 : 2;
    }

    /**
     * Lists the endpoints and their checks, or with {@code --run} runs every check that has an expectation for
     * this caller, and exits 0 only when every one of them held.
     */
    private static int endpoints(String[] args) throws Exception {
        CliArgs parsed = specFor("endpoints").parse(args);
        refuseStrayWords(parsed, "endpoints", 0);
        String slot = slotOf(parsed);
        if (!parsed.flag("run")) {
            System.out.println("Endpoints 'call' accepts:\n");
            for (Endpoints.Endpoint endpoint : Endpoints.ENDPOINTS)
                System.out.println("  " + endpoint.name() + "  (" + endpoint.address() + ")\n      "
                                   + endpoint.summary() + "\n");
            System.out.println("Checks ('endpoints --run'):\n");
            for (Endpoints.EndpointCheck check : Endpoints.checks()) {
                System.out.println("  " + check.name() + "  [" + check.endpoint().name() + "]\n      " + check.summary());
                check.expected().forEach((kind, expect) ->
                    System.out.println("      " + kind.label() + ": " + expect.description()));
                System.out.println();
            }
            return EXIT_OK;
        }
        return withCaller(parsed, slot, (kind, timeoutMillis) -> {
            BusCallRunner runner = new BusCallRunner(timeoutMillis);
            int held = 0, violated = 0;
            for (Endpoints.EndpointCheck check : Endpoints.checks()) {
                Endpoints.Expect expect = check.expectationFor(kind);
                if (expect == null)
                    continue;
                BusCallRunner.Outcome outcome = runner.call(check.endpoint().address(), check.argument().get());
                String problem = expect.judge(outcome);
                if (problem == null) {
                    held++;
                    System.out.println("  ✓ " + check.name() + " — " + expect.description());
                } else {
                    violated++;
                    System.out.println("  ✗ " + check.name() + " — expected " + expect.description() + "; " + problem);
                }
            }
            System.out.println();
            System.out.println(violated == 0 ? held + " held (caller: " + kind.label() + ")"
                                             : violated + " VIOLATED, " + held + " held (caller: " + kind.label() + ")");
            return violated > 0 ? EXIT_VIOLATED : held == 0 ? EXIT_NOTHING_EVALUATED : EXIT_OK;
        });
    }

    @FunctionalInterface
    private interface CallerWork {
        int run(Endpoints.CallerKind kind, long timeoutMillis) throws Exception;
    }

    /**
     * Connects as the slot's session — confirmed against the server, as {@code query} does — or as nobody with
     * {@code --anonymous}, and runs the work knowing which kind of caller the endpoints' guards will see.
     */
    private static int withCaller(CliArgs parsed, String slot, CallerWork work) throws Exception {
        boolean anonymous = parsed.flag("anonymous");
        String anonymousProblem = anonymousRefusal(anonymous, parsed.value("server", null), parsed.value("audience", null));
        if (anonymousProblem != null)
            throw new IllegalArgumentException(anonymousProblem);
        Path confDirectory = confDirectory(parsed);
        SessionCache.Entry entry = anonymous ? null : requireSession(new SessionCache(confDirectory), slot);
        Audience audience = anonymous ? null : requireAudience(entry, parsed);
        ServerEndpoint server = anonymous ? endpointOf(parsed.value("server", null)) : ServerEndpoint.parse(entry.server());
        Endpoints.CallerKind kind = anonymous ? Endpoints.CallerKind.ANONYMOUS
                                    : GUEST_CALLER.equals(entry.username()) ? Endpoints.CallerKind.GUEST
                                    : Endpoints.CallerKind.MEMBER;
        try (ClientRuntime runtime = connected(server, parsed)) {
            if (anonymous) {
                CallerSession.forgetInheritedSession();
                System.out.println("caller   " + ANONYMOUS_CALLER + " (no session)");
            } else {
                CallerSession session = CallerSession.restore(entry, timeout(parsed));
                String confirmation = session.confirmAudience();
                if (confirmation != null)
                    throw new IllegalStateException(confirmation);
                System.out.println("caller   " + entry.username() + " (" + audience.optionValue() + ", confirmed; "
                                   + kind.label() + ")");
            }
            return work.run(kind, timeout(parsed));
        }
    }

    private static String endpointNames() {
        return String.join(", ", Endpoints.ENDPOINTS.stream().map(Endpoints.Endpoint::name).toList());
    }

    /** A whole number as a Long, a true/false as a Boolean, anything else as the text typed. */
    private static Object typedWord(String word) {
        if (word.matches("-?\\d{1,18}"))
            return Long.parseLong(word);
        if (word.equals("true") || word.equals("false"))
            return Boolean.parseBoolean(word);
        return word;
    }

    /**
     * Why an {@code --anonymous} run cannot be made as asked, or null when it can (or is not anonymous).
     *
     * <p>It needs {@code --server}, because there is no cached session to say which server - and no default, for
     * the reason signin gives. It refuses {@code --audience}: an anonymous caller has no token for the server to
     * sign an audience into, and this executable claims neither arm (its name says neither, so
     * {@code Meta.getBackoffice()} is null), so the server treats it as any signed-out visitor. Accepting the
     * option would let a run say it tested the back office when it tested nobody's arm. Pure.
     */
    /**
     * Why an anonymous run may not print rows without saying so twice, or null when it may.
     *
     * <p><b>Why only the anonymous case.</b> {@code probe} gates rows on a CATALOGUED probe declaring
     * {@code showsPersonalData}; free-form DQL has nothing to declare, so {@code query} has never had such
     * a gate and a signed-in run still does not. What {@code --anonymous} changed is not how much is read
     * but what reading it means: a signed-in run is a named person who authenticated in order to look,
     * while this one has no caller at all and the run log can only record "anonymous".
     *
     * <p>And the arithmetic runs the other way from the usual gate. What a signed-out caller can read is,
     * by definition, data that is exposed — so the rows this flag prints are disproportionately the ones
     * that should not have been readable. That is how the Document exposure surfaced: an ad-hoc
     * {@code query --anonymous} projecting three {@code person_} columns printed a booker's details with
     * nothing in the way. The count made the finding; the row only put a name on a screen.
     *
     * <p>A speed bump and not a prohibition, as the probe gate is: {@code --count} answers the question
     * without rows, and {@code --confirm-personal-data} says the rows are wanted anyway. Deliberately NOT
     * a check on the columns selected — {@code person_}, {@code email}, {@code passport} and whatever the
     * next denormalised copy is called would be a list that is wrong the first time somebody adds to the
     * schema, and a gate with holes in it is worse than an honest speed bump.
     */
    static String anonymousRowsRefusal(boolean anonymous, boolean count, boolean confirmed) {
        if (!anonymous || count || confirmed)
            return null;
        return "Printing rows from an anonymous run needs --confirm-personal-data. With no session there is"
               + " no caller to attribute this read to, and what a signed-out caller can reach is by"
               + " definition exposed — so these rows are the likeliest of any to hold somebody's details."
               + " Use --count to answer the question without them, or pass --confirm-personal-data to"
               + " print them anyway. (Not a prohibition — a speed bump.)";
    }

    static String anonymousRefusal(boolean anonymous, String server, String audience) {
        if (!anonymous)
            return null;
        if (server == null)
            return "--anonymous needs --server: with no session there is nothing to say which server to ask.";
        if (audience != null)
            return "--anonymous takes no --audience: a signed-out caller has no token to carry an arm, so the server"
                   + " answers it as any signed-out visitor whatever this run would claim.";
        return null;
    }

    // ---------------------------------------------------------------- shared option handling

    // ---------------------------------------------------------- what each command accepts

    /** One accepted argument: an option taking a value, a flag taking none, or an option taking several. */
    enum Arity { OPTION, FLAG, REPEATABLE }

    /**
     * What every command accepts, in ONE place, with the parser built from it.
     *
     * <h3>Why this exists</h3>
     *
     * <p>Three things had to agree about an option and nothing made them: the spec a command parsed with,
     * the help text, and the code that read the value. In one day they disagreed seven times. An option
     * was accepted and ignored ({@code --as} on a sign-in, {@code --table} with {@code --count}); an
     * option was documented and not accepted ({@code repl --table}, refused by the parser while the help
     * said to use it); an option was accepted and not documented ({@code --table} and {@code --no-ids},
     * which is how somebody came to ask what the command was).
     *
     * <p>Each of those was fixed where it surfaced, which is why there were seven. The fault is not any of
     * them: it is that a command's arguments were declared three times.
     *
     * <p>So the parser is now BUILT from this map — a command cannot accept what is not listed here — and
     * {@code OptionSurfaceCheck} holds the other two ends to it: every name here appears in the help, every
     * {@code --name} in the help is here, and every option name read anywhere in this file is declared by
     * somebody. The remaining gap is honest and stated: this cannot see whether the value, once read, is
     * USED. Nothing static can.
     *
     * <p>Common arguments are listed per command rather than inherited, because "which commands take
     * {@code --audience}?" is a question somebody asks, and a shared base answers it with "look at the
     * caller". The repetition is the documentation.
     */
    static final Map<String, Map<String, Arity>> ACCEPTED_ARGUMENTS = Map.ofEntries(
        Map.entry("help", Map.of()),
        Map.entry("probes", Map.of()),
        Map.entry("scenarios", Map.of()),
        Map.entry("rehearsal", Map.of()),
        // No options, not even the common ones: it reads a resource in this build, so there is no
        // server to name, no session to pick and no timeout to wait for.
        Map.entry("describe", Map.of()),
        Map.entry("signin", common(Map.of("username", Arity.OPTION, "with-code", Arity.FLAG))),
        Map.entry("device-login", common(Map.of("label", Arity.OPTION, "approval-origin", Arity.OPTION,
                                               "restricted-read", Arity.FLAG))),
        Map.entry("guest", common(Map.of())),
        Map.entry("signout", common(Map.of())),
        Map.entry("status", common(Map.of("anonymous", Arity.FLAG))),
        Map.entry("as", common(Map.of())),
        Map.entry("forget-history", common(Map.of())),
        // No --as, no --audience and no --anonymous: a scenario NAMES its callers, and a flag that
        // quietly overrode them would turn "run these probes as these three" into something else wearing
        // the same name. The comment alone used to say this while common() injected --as anyway, so
        // `scenario enforced --as fo` parsed, was discarded, and ran as bo, fo AND a platform super
        // administrator -- and `describe()` advertised the option in its own error message. This tool's
        // rule for exactly that: "an option that is quietly ignored is worse than one that is refused".
        Map.entry("scenario", withoutCaller(Map.ofEntries(
            Map.entry("confirm-personal-data", Arity.FLAG), Map.entry("dry-run", Arity.FLAG)))),
        Map.entry("sweep", withoutCaller(Map.ofEntries(
            Map.entry("as", Arity.REPEATABLE), Map.entry("dry-run", Arity.FLAG),
            Map.entry("record", Arity.FLAG), Map.entry("all", Arity.FLAG),
            Map.entry("declared", Arity.OPTION),
            Map.entry("anonymous-only", Arity.FLAG), Map.entry("signed-in-only", Arity.FLAG)))),
        Map.entry("write-shapes", withoutCaller(Map.ofEntries(
            Map.entry("as", Arity.OPTION), Map.entry("confirm-writes", Arity.FLAG),
            Map.entry("other-person", Arity.OPTION), Map.entry("other-attendance", Arity.OPTION),
            Map.entry("other-conversation", Arity.OPTION)))),
        Map.entry("write-sweep", withoutCaller(Map.ofEntries(
            Map.entry("as", Arity.OPTION), Map.entry("dry-run", Arity.FLAG),
            Map.entry("self-test-as", Arity.OPTION),
            Map.entry("confirm-writes", Arity.FLAG), Map.entry("only", Arity.REPEATABLE),
            Map.entry("column", Arity.REPEATABLE), Map.entry("columns-of", Arity.OPTION),
            Map.entry("allowing", Arity.REPEATABLE), Map.entry("denied", Arity.FLAG),
            Map.entry("mixed-with", Arity.OPTION), Map.entry("mixed", Arity.FLAG)))),
        Map.entry("fields", withoutCaller(Map.ofEntries(
            Map.entry("as", Arity.REPEATABLE), Map.entry("dry-run", Arity.FLAG),
            Map.entry("record", Arity.FLAG), Map.entry("all", Arity.FLAG),
            Map.entry("ask-staff-only", Arity.FLAG),
            Map.entry("anonymous-only", Arity.FLAG), Map.entry("signed-in-only", Arity.FLAG)))),
        Map.entry("probe", common(Map.ofEntries(
            Map.entry("caller", Arity.OPTION), Map.entry("limit", Arity.OPTION),
            Map.entry("offset", Arity.OPTION), Map.entry("table", Arity.OPTION),
            Map.entry("as-baseline", Arity.FLAG), Map.entry("rows", Arity.FLAG),
            Map.entry("confirm-personal-data", Arity.FLAG), Map.entry("anonymous", Arity.FLAG),
            Map.entry("no-ids", Arity.FLAG), Map.entry("format", Arity.OPTION),
            Map.entry("confirm-export", Arity.FLAG)))),
        Map.entry("analyze", common(Map.ofEntries(
            Map.entry("c", Arity.OPTION), Map.entry("f", Arity.OPTION),
            Map.entry("param", Arity.REPEATABLE), Map.entry("anonymous", Arity.FLAG),
            Map.entry("admin", Arity.OPTION)))),
        Map.entry("query", common(Map.ofEntries(
            Map.entry("c", Arity.OPTION), Map.entry("f", Arity.OPTION),
            Map.entry("limit", Arity.OPTION), Map.entry("offset", Arity.OPTION),
            Map.entry("table", Arity.OPTION), Map.entry("param", Arity.REPEATABLE),
            Map.entry("count", Arity.FLAG), Map.entry("anonymous", Arity.FLAG),
            Map.entry("confirm-personal-data", Arity.FLAG), Map.entry("no-ids", Arity.FLAG),
            Map.entry("format", Arity.OPTION), Map.entry("confirm-export", Arity.FLAG)))),
        // Positional words carry the endpoint and its argument; nothing else is particular to it.
        Map.entry("call", common(Map.of("anonymous", Arity.FLAG, "raw", Arity.FLAG, "diff", Arity.FLAG))),
        Map.entry("endpoints", common(Map.of("anonymous", Arity.FLAG, "run", Arity.FLAG))),
        // 'table' here is the one that was missing: the help said `repl --table entities` and the parser
        // refused it, which is the shape of fault this map exists to make impossible.
        Map.entry("repl", common(Map.ofEntries(
            Map.entry("anonymous", Arity.FLAG), Map.entry("confirm-personal-data", Arity.FLAG),
            Map.entry("table", Arity.OPTION)))));

    /** The arguments nearly every command takes, plus whatever is particular to one. */
    /**
     * The common options MINUS the two that would choose a caller — see the scenario entry for why.
     *
     * <p>The removal happens on the COMMON base, before {@code particular} is merged in, so a command
     * that deliberately re-declares one keeps it. Removing afterwards instead silently deleted
     * {@code sweep}'s own {@code --as}: the help advertised {@code [--as <slot>]...}, {@code sweep} read
     * {@code values("as")}, and the parser answered {@code Unknown option '--as'} — this map's whole
     * purpose, defeated by the helper that builds it. {@code scenario} re-declares neither, so it is
     * unaffected and still refuses both.
     */
    private static Map<String, Arity> withoutCaller(Map<String, Arity> particular) {
        Map<String, Arity> all = new LinkedHashMap<>(common(Map.of()));
        all.remove("as");
        all.remove("audience");
        all.putAll(particular);
        return all;
    }

    private static Map<String, Arity> common(Map<String, Arity> particular) {
        Map<String, Arity> all = new LinkedHashMap<>();
        all.put("server", Arity.OPTION);
        all.put("audience", Arity.OPTION);
        all.put("conf-dir", Arity.OPTION);
        all.put("log-dir", Arity.OPTION);
        all.put("timeout", Arity.OPTION);
        all.put("as", Arity.OPTION);
        all.putAll(particular);
        return all;
    }

    /** The parser for a command, built from {@link #ACCEPTED_ARGUMENTS} so the two cannot disagree. */
    static CliArgs.Spec specFor(String command) {
        Map<String, Arity> accepted = ACCEPTED_ARGUMENTS.get(command);
        if (accepted == null)
            throw new IllegalStateException("No arguments declared for '" + command + "'. Add it to"
                                            + " ACCEPTED_ARGUMENTS; nothing may parse what is not listed.");
        CliArgs.Spec spec = new CliArgs.Spec();
        accepted.forEach((name, arity) -> {
            switch (arity) {
                case OPTION -> spec.option(name);
                case FLAG -> spec.flag(name);
                case REPEATABLE -> spec.repeatable(name);
            }
        });
        return spec;
    }

    /**
     * The slot a command names with {@code --as}, or null for "whichever is current".
     *
     * <p>{@code anonymous} is refused as a NAME while being the most useful thing to switch TO. A signed-out
     * visitor is not a session and cannot be cached — that is the whole point of it — so a slot by that
     * name could only ever be a session pretending to be one, and {@code as anonymous} must keep meaning
     * "nobody". Refusing the name is what keeps the word unambiguous at the prompt.
     */
    static String slotOf(CliArgs parsed) {
        String slot = parsed.value("as", null);
        if (slot == null)
            return null;
        // Not a precedence question. One says "ask as this identity" and the other says "ask as nobody";
        // picking a winner would run something the operator did not ask for either way.
        if (parsed.flag("anonymous"))
            throw new IllegalArgumentException("--as " + slot + " and --anonymous contradict each other:"
                                               + " --anonymous is a run with NO session.");
        if (ANONYMOUS_CALLER.equals(slot))
            throw new IllegalArgumentException(
                "'" + ANONYMOUS_CALLER + "' is not a slot: it is the caller with NO session. Use 'as "
                + ANONYMOUS_CALLER + "' in a repl, or --anonymous on a single command.");
        String problem = SessionCache.slotNameProblem(slot);
        if (problem != null)
            throw new IllegalArgumentException("--as " + problem);
        return slot;
    }

    /**
     * The slot a SIGN-IN writes into: the one named, else {@code default}.
     *
     * <p>Deliberately not "whichever is current". An unqualified {@code signin} that overwrote {@code org-1}
     * because {@code org-1} happened to be current would destroy an identity the operator never mentioned,
     * and the tool is for holding several at once. {@code default} is also what a single-identity user
     * silently uses for ever without learning that slots exist.
     */
    /**
     * Which slot a sign-in writes: the one named, or the one the arm implies — refused when that would
     * replace somebody.
     *
     * <h3>Why the refusal applies to the DERIVED name only</h3>
     *
     * <p>The guarantee in the help is that an unqualified signin cannot overwrite an identity you did not
     * name. {@code --as bo} NAMES it, so an operator who types that has consented and gets what they asked
     * for. Without it the tool picks the drawer itself, which is the case the guarantee is about: a derived
     * {@code bo} reaching into a named drawer and quietly ending alice's session is exactly what writing
     * only {@code default} used to make impossible. So the derived name is taken when the slot is free or
     * holds the same identity, and otherwise this refuses before any network call and says who is in there.
     *
     * <p>{@code username} is the label that will be CACHED, which for a device login is the operator's
     * {@code --label} and not whoever ends up approving: the comparison has to be against what the slot
     * will say afterwards, or a slot would refuse itself on the next run.
     */
    private static String slotToWrite(CliArgs parsed, SessionCache cache, String username, Audience arm,
                                      SlotNames.Purpose purpose, ServerEndpoint endpoint) throws IOException {
        String named = slotOf(parsed);
        if (named != null)
            return named;
        String slot = SlotNames.suggested(arm, purpose);
        String problem = SlotNames.occupantProblem(slot, cache.load(System.currentTimeMillis(), slot),
                                                   username, arm, endpoint.describe());
        if (problem != null)
            throw new IllegalStateException(
                problem + ". '--as <name>' caches this session beside it; '--as " + slot + "' replaces it.");
        return slot;
    }

    /**
     * Why this slot cannot be reached from this repl, or null when it can.
     *
     * <p>The host is the one thing a repl cannot change about itself. The ARM is not, and that is why this
     * refusal can afford to be strict: a slot carries its own audience, the server mints whichever was
     * asked for, and BOTH DIRECTIONS WERE PROVED ON STAGING on 2026-11-28 — a guest signed in against the
     * back-office host came back with a front-office token, and a device login against the front-office
     * host came back with a back-office one that then counted 59,858 people through it, the same number
     * the back-office host gave. So no identity is reachable from only one host, and the fix for this
     * refusal is always to sign in again here rather than to go looking for another repl.
     *
     * <p>Which is also why this tool does not reconnect to another host mid-session, though WebFX would
     * allow it ({@code BusServiceProviderBase.createBus} and {@code ThreadLocalBusContext} exist for
     * exactly that). The feature would buy a shortcut to something already reachable, at the cost of
     * closing and reopening the socket that makes a line here cost 0.15s, and of re-opening the class of
     * bug the configuration guard in {@code ClientRuntime.connectNow} exists to catch.
     *
     * <p>Answers null for a slot that does not exist or records no server: {@code switchTo} says what is
     * wrong with those, and two refusals for one line help nobody.
     */
    private static String slotOnAnotherHost(SessionCache cache, String slot, String replServer) {
        SessionCache.Entry entry;
        try {
            entry = cache.load(System.currentTimeMillis(), slot);
        } catch (Exception e) {
            return null;        // Reading the cache is switchTo's problem to report.
        }
        if (entry == null || entry.server() == null)
            return null;
        ServerEndpoint pinned = ClientRuntime.pinnedEndpoint();
        // What this process is committed to: the connection if one is open, else what the repl was started
        // with. Before the first command there is neither, and then nothing is committed yet.
        String committed = pinned != null ? pinned.describe() : replServer;
        if (committed == null || sameEndpoint(committed, entry.server()))
            return null;
        return "'" + slot + "' was signed in against " + entry.server() + ", and this repl is on " + committed
               + ". One repl holds ONE connection, so that slot cannot be reached from here. Sign that"
               + " identity in against " + committed + " instead — THE ARM DOES NOT DEPEND ON THE HOST,"
               + " only --audience does, so every identity is available from either one. A separate repl"
               + " works too. Nothing changed.";
    }

    /**
     * Why a repl started with {@code --audience} cannot become this slot, or null when it can.
     *
     * <p>A repl-wide {@code --audience} is an assertion about the whole session, so a slot of the other arm
     * contradicts it. The arm is NOT added to a signed-in line — the slot carries it — which would leave
     * the option silently ignored; checking it here is what keeps it meaningful, and the switch is the step
     * that is actually wrong.
     *
     * <p>Most sessions should pass no {@code --audience} at all: then each slot's own arm governs, and a
     * front-office and a back-office identity live side by side, which is the point of slots.
     */
    private static String slotOfAnotherArm(SessionCache cache, String slot, String replAudience) {
        if (replAudience == null)
            return null;
        SessionCache.Entry entry;
        try {
            entry = cache.load(System.currentTimeMillis(), slot);
        } catch (Exception e) {
            return null;
        }
        if (entry == null || entry.audience() == null || audienceOf(replAudience) == entry.audience())
            return null;
        return "this repl was started with --audience " + replAudience + ", and '" + slot + "' is a "
               + entry.audience().optionValue() + " session. Start the repl without --audience to switch"
               + " between arms — each slot carries its own. Nothing changed.";
    }

    /**
     * The host this repl is committed to: what it was started with, else what it has connected to.
     *
     * <p>The second half matters for a repl started bare, which is the shape recommended for switching
     * between cached identities — it has no {@code --server} of its own, but the moment a slot's line
     * connects, the session HAS a host, and the things that need one (a sign-in, going anonymous) can have
     * it without the operator repeating what the tool already knows.
     */
    private static String sessionServer(String replServer) {
        if (replServer != null)
            return replServer;
        ServerEndpoint pinned = ClientRuntime.pinnedEndpoint();
        return pinned == null ? null : pinned.describe();
    }

    /**
     * Why this sign-in line contradicts the repl it is typed in, or null when it does not.
     *
     * <p>A repl-wide {@code --audience} is an assertion about the session, and {@code as} already refuses
     * a slot of the other arm. Without this, a sign-in could CREATE such a slot and make it current —
     * leaving a session you could sign into but not switch back to, which is the kind of inconsistency
     * that makes people stop trusting the refusals that are right.
     */
    private static String signInArmContradiction(String[] lineArgs, String replAudience) {
        if (replAudience == null)
            return null;
        for (int i = 0; i + 1 < lineArgs.length; i++)
            if ("--audience".equals(lineArgs[i]) && audienceOf(lineArgs[i + 1]) != audienceOf(replAudience))
                return "this repl was started with --audience " + replAudience + ", and this line asks for "
                       + lineArgs[i + 1] + ". Start the repl without --audience to hold both arms at once"
                       + " — each slot carries its own. Nothing was run.";
        return null;
    }

    /** "org-1, booker" — for a refusal to say what the operator could have asked for instead. */
    private static String liveSlots(SessionCache cache) throws Exception {
        List<SessionCache.Slot> slots = cache.slots(System.currentTimeMillis());
        if (slots.isEmpty())
            return null;
        StringBuilder names = new StringBuilder();
        for (SessionCache.Slot slot : slots)
            names.append(names.length() == 0 ? "" : ", ").append(slot.name());
        return names.toString();
    }

    /**
     * The one sentence {@code NoPrincipalReadPolicy} answers a refused read with.
     *
     * <p>Duplicated rather than imported: this module is a client and the policy is a server plugin it must
     * not depend on. {@code AnonymousProbeCheck} reads the policy's source and asserts this still matches
     * its {@code REFUSED} constant, so the duplication is pinned rather than hoped for — the arrangement
     * {@code DeviceLoginGatewayCheck} already uses to hold a gateway's outcome codes against the migration
     * that defines them.
     */
    static final String READ_POLICY_REFUSAL = ReadPolicy.REFUSAL;

    /** The deny list's own sentence, and the guard's fail-closed one. See {@link ReadPolicy}. */
    static final String DENY_REFUSAL = ReadPolicy.DENY_REFUSAL;
    static final String UNCHECKABLE_REFUSAL = ReadPolicy.UNCHECKABLE_REFUSAL;

    /** What a refused read records: distinct from a failure's -1 and from a genuine count of 0. */
    static final long REFUSED_IN_LOG = -2;

    /**
     * Whether this failure is the SERVER turning the caller away, rather than anything going wrong.
     *
     * <p>Three sentences qualify now rather than one — the read policy's, the client read deny list's,
     * and the guard's fail-closed answer — and {@link #readRefusalReason} says which. Still narrow:
     * anything else is rethrown and exits 2, because a match that caught any failure would report a
     * broken bus as a clean pass.
     */
    static boolean isReadPolicyRefusal(Throwable failure) {
        return ReadPolicy.isRefusal(failure);
    }

    /** Which of the server's three refusals this is, or null when it is not one. */
    static ReadPolicy.Refusal readRefusalReason(Throwable failure) {
        return ReadPolicy.reasonFor(failure);
    }

    private static Object[] parametersFor(Probe probe, CliArgs parsed) {
        Object[] parameters = new Object[probe.parameterCount()];
        for (int i = 0; i < parameters.length; i++) {
            String name = probe.parameters().get(i);
            String value = parsed.value(name, null);
            // A placeholder the CATALOGUE binds. Refused rather than overridden when a run supplies one:
            // the only fixed value here is a made-up capability token, and the mistake worth stopping is
            // somebody passing a real one, which proves nothing extra and lands a credential in a shell
            // history. See Probe.fixedParameterRefusal.
            if (probe.isFixed(name)) {
                if (value != null)
                    throw new IllegalArgumentException(probe.fixedParameterRefusal(name));
                parameters[i] = probe.bindValues(java.util.Map.of())[i];
                continue;
            }
            if (value == null)
                throw new IllegalArgumentException("Probe '" + probe.name() + "' needs --" + name
                                                   + " (bound to $" + (i + 1) + ").");
            parameters[i] = asParameter(value);
        }
        return parameters;
    }

    /**
     * A command-line value as a bind parameter.
     *
     * <p>Numbers are passed as numbers, because a query parameter is a raw scalar and the server coerces
     * nothing: an id sent as a string fails server-side rather than matching.
     */
    static Object asParameter(String value) {
        // SHARED WITH THE WINDOW, which fills the same placeholders from a dialog. Two copies of this rule
        // would be two tools that answer the same statement differently.
        return QueryParameters.asValue(value);
    }

    private static SessionCache.Entry requireSession(SessionCache cache) throws Exception {
        return requireSession(cache, null);
    }

    /**
     * The session a run presents: a named slot, or whichever is current.
     *
     * <p><b>Refuses rather than falling through to another identity</b>, and names the ones that are live so
     * the operator can choose. Signing out of the current slot deliberately leaves nobody current (see
     * {@code SessionCache.clear(String)}): promoting the next slot along would answer the next probe,
     * correctly, as somebody who was never asked for, with nothing on screen to say so.
     */
    private static SessionCache.Entry requireSession(SessionCache cache, String slot) throws Exception {
        SessionCache.Entry entry = slot == null ? cache.load(System.currentTimeMillis())
                                                : cache.load(System.currentTimeMillis(), slot);
        if (entry == null) {
            String available = liveSlots(cache);
            throw new IllegalStateException(
                (slot == null ? "No usable cached session"
                              : "No usable cached session in slot '" + slot + "'")
                + (available == null
                       ? ". Run 'signin --server <url> --audience <front-office|back-office>' from a terminal"
                         + " first; the cached session then carries unattended runs for "
                         + SessionCache.TTL_MILLIS / 60000 + " minutes."
                       : ". These are live: " + available + ". Choose one with --as <slot>, or 'as <slot>'"
                         + " in a repl."));
        }
        if (entry.server() == null || ServerEndpoint.parse(entry.server()) == null)
            throw new IllegalStateException("The cached session does not record a usable server. Sign in again.");
        refuseUnattended(entry);
        return entry;
    }

    /**
     * Why this session may not be presented by a run nobody typed, or null when it may.
     *
     * <p><b>The rule</b> (Bruno, 31 December 2026; point 6 of docs/security/cli-device-login-design.md): on
     * a host that is neither staging nor local, a session is presented without a terminal only when it is
     * a restricted-read one. A person's own session there stays cached and works as before when a person
     * types the command; what stops is an unattended run borrowing it. The restricted-read session is the
     * deliberate exception, because it is the one an agent is meant to hold.
     *
     * <p><b>What this is not.</b> It is a speed bump on this tool, not a control: a run started in a real
     * terminal passes it whoever started it, and the mark is read from the cache file. What a
     * restricted-read session may read is enforced by the server and does not depend on either.
     *
     * <p>Pure, so both sides of every condition are checkable without a terminal or a server.
     */
    static String unattendedProblem(SessionCache.Entry entry, boolean typedAtATerminal) {
        if (entry == null || typedAtATerminal || entry.restrictedRead() || isRecognisedEnvironment(entry.server()))
            return null;
        return "This session is on " + hostLabel(entry.server()) + ", which is neither staging nor local, and"
               + " this run was not typed at a terminal. Only a restricted-read session may be used there"
               + " unattended (device-login --restricted-read). Run the command from a terminal to use this one.";
    }

    /** The rule as the terminal applies it, for {@code CallerSession.setPresentationGuard}. */
    static String unattendedProblem(SessionCache.Entry entry) {
        return unattendedProblem(entry, stdinIsTerminal());
    }

    private static void refuseUnattended(SessionCache.Entry entry) {
        String problem = unattendedProblem(entry, stdinIsTerminal());
        if (problem != null)
            throw new IllegalStateException(problem);
    }

    /**
     * The audience this run is about: the cached one, refusing when the command line asks for another.
     *
     * <p>A mismatch is refused rather than reconciled. The alternative — silently using the cached audience —
     * is a run that was asked for one arm and tested the other, which is the failure this tool was
     * commissioned after and must not reproduce in its own option handling.
     */
    private static Audience requireAudience(SessionCache.Entry entry, CliArgs parsed) {
        Audience cached = entry.audience();
        if (cached == null)
            throw new IllegalStateException("The cached session does not record an audience. Sign in again.");
        String requested = parsed.value("audience", null);
        if (requested != null && audienceOf(requested) != cached)
            throw new IllegalStateException("--audience " + requested + " was asked for, but the cached session"
                                            + " is a " + cached.optionValue() + " one. Sign out and sign in"
                                            + " again for the other arm.");
        String server = parsed.value("server", null);
        if (server != null && !sameEndpoint(server, entry.server()))
            throw new IllegalStateException("--server " + server + " was asked for, but the cached session is"
                                            + " for " + entry.server() + ".");
        return cached;
    }

    /**
     * Whether two {@code --server} values name the same endpoint.
     *
     * <p><b>Compared as PARSED endpoints, not as strings.</b> {@code signin} caches the normalised form,
     * which carries the port, while a command line almost always omits it — so {@code wss://host} and
     * {@code wss://host:443} are one server, and the string comparison this replaces called them two. It
     * refused every signed-in probe that passed {@code --server} at all, including runs written the way the
     * handover's own examples are, with a message naming two URLs that look identical until you count the
     * characters. Found 2026-11-29 by a demonstration script that signed in four times and measured
     * nothing.
     *
     * <p>A value that will not parse falls back to the string comparison, so a malformed {@code --server}
     * still refuses rather than slipping through as "equal to nothing". The refusal itself is unchanged in
     * intent: a run asked for one server and answered from another is the failure this guard exists for.
     */
    private static boolean sameEndpoint(String asked, String cached) {
        ServerEndpoint askedEndpoint = ServerEndpoint.parse(asked);
        ServerEndpoint cachedEndpoint = cached == null ? null : ServerEndpoint.parse(cached);
        return askedEndpoint != null && cachedEndpoint != null
               ? askedEndpoint.equals(cachedEndpoint)
               : asked.equals(cached);
    }

    private static ServerEndpoint endpointOf(String url) {
        ServerEndpoint endpoint = ServerEndpoint.parse(url);
        if (endpoint == null)
            throw new IllegalArgumentException(
                "'" + url + "' is not a server this tool can parse. Give a scheme and a host, for example"
                + " wss://backoffice.staging.example.org or http://localhost:8080.");
        return endpoint;
    }

    private static Audience audienceOf(String value) {
        Audience audience = Audience.ofOptionValue(value);
        if (audience == null)
            throw new IllegalArgumentException("--audience must be front-office or back-office, not '"
                                               + value + "'.");
        return audience;
    }

    /**
     * Why this session is not the caller the command claimed, or null when it is.
     *
     * <h3>Why the claim has to be checked rather than printed</h3>
     *
     * <p>{@code --caller} tells the tool which relation applies to a cell: {@code = unscoped} where that
     * identity holds a grant reaching the event, {@code = 0} where it does not. Pass the wrong label and the
     * matrix answers about somebody else's grants, and the run reports a pass. Printing both the label and the
     * username on every run was the mitigation; this is the fix.
     *
     * <h3>What made it necessary rather than tidy</h3>
     *
     * <p>A login address is not an identity. Three of the rehearsal's five staging accounts are shared by
     * other persons - one of them by nine - so the address says nothing about which person the server
     * authenticated as. On the {@code event-1840} row, where every cell must be zero, a sweep of the wrong
     * person produces output identical to a correct one. Through the 2026-11-24 rehearsal this was caught by
     * running {@code select id from Person where id=CALLER_PERSON} by hand before each sweep: a manual guard
     * in front of the one mistake this tool exists to prevent, which is a guard that will eventually be
     * skipped.
     *
     * <p>It became cheap only once the client could read its own principal - before
     * {@code modality-crm-shared-authn} was declared, {@code session.userId()} would not decode at all.
     *
     * <h3>Refusing when it cannot tell</h3>
     *
     * <p>An unreadable principal is a refusal, not a shrug, for the reason the audience assertion refuses: a
     * check that passes when it cannot see its subject is worse than no check, because it reads as
     * confirmation.
     *
     * <p>Takes the userId rather than the session, so that the comparison - which is all this is - can be
     * checked without one. {@code CallerBindingCheck} does exactly that.
     */
    static String callerRefusal(RehearsalMatrix.Caller caller, Object userId) {
        if (caller == null)
            return null; // no claim was made, so there is nothing to contradict
        Object personId = ModalityUserPrincipal.getUserPersonId(userId);
        if (personId == null)
            return "This run claims --caller " + caller.label() + ", but the session does not say which person"
                   + " it belongs to, so the claim cannot be checked. Refusing rather than reporting a result"
                   + " that may be about another caller's grants. Sign in again; if it persists, the principal"
                   + " is not being decoded (modality-crm-shared-authn supplies that codec).";
        if (!(personId instanceof Number number) || number.intValue() != caller.personId())
            return "This run claims --caller " + caller.label() + ", which is person " + caller.personId()
                   + ", but this session belongs to person " + personId + ". The matrix would have answered"
                   + " about the wrong grants - and on a row whose cells are all zero, that answer is"
                   + " indistinguishable from a correct one. Sign in as person " + caller.personId()
                   + ", or drop --caller to get a count with no invariant attached.";
        return null;
    }

    private static RehearsalMatrix.Caller callerOf(CliArgs parsed) {
        String label = parsed.value("caller", null);
        if (label == null)
            return null;
        RehearsalMatrix.Caller caller = RehearsalMatrix.caller(label);
        if (caller == null)
            throw new IllegalArgumentException("--caller must be one of: " + RehearsalMatrix.labels() + ".");
        return caller;
    }

    private static Path confDirectory(CliArgs parsed) {
        return Path.of(parsed.value("conf-dir", "conf"));
    }

    /**
     * The DQL held in {@code file}, refusing any path inside the configuration directory.
     *
     * <p><b>Why this refusal exists.</b> Without it, {@code query -f} is a way to read a file aloud: it
     * printed what it read, and the configuration directory is where the session cache lives — a file this
     * tool may open and an agent may not. So {@code -f conf/read-scope-cli-session.properties} laundered a
     * live session token out through the one process permitted to read it, and then appended it to the run
     * log, which is neither mode 600 nor named in the credential guard. The deny rules were never crossed.
     * The token came out through the tool, which is the shape of hole a deny list cannot see.
     *
     * <p>Compared on REAL paths, so {@code ../conf/x}, a trailing {@code /.} and a symbolic link into the
     * directory all resolve to the same place before the comparison. A path that cannot be resolved — the
     * directory does not exist, or the file does not — falls back to absolute-and-normalised, which still
     * catches the spelling anyone would actually type.
     *
     * <p><b>What it does not do.</b> It does not make {@code -f} safe for arbitrary files. The content
     * still becomes a statement and still travels to the server, where a statement that does not parse is
     * logged — and {@code ClientQueryGuard}'s masking has the same limit this tool's does, covering quoted
     * strings and numbers but not a bare {@code key=value}. So {@code -f} on somebody else's secret can
     * still put it in the SERVER's log, which this refusal does not reach. It closes the one file this tool
     * itself guarantees is a credential; the rest remains the operator's own error.
     *
     * <p>Note also that the directory check can be stepped around with {@code --conf-dir}, which names a
     * different directory and so makes this comparison miss. That is why the echo was fixed as well rather
     * than instead: with {@code -f} printing the PATH, the content does not reach the terminal or the run
     * log however the directory is named. The two halves are independent on purpose.
     */
    static String readStatementFile(Path confDirectory, String file) throws IOException {
        Path statementPath = realOrAbsolute(Path.of(file));
        if (statementPath.startsWith(realOrAbsolute(confDirectory)))
            throw new IllegalArgumentException(
                "Refusing to read " + file + ": it is inside the configuration directory (" + confDirectory
                + "), which holds this tool's session cache. Give the statement with -c instead.");
        return Files.readString(statementPath).strip();
    }

    /**
     * A path in one canonical form, whether or not it exists: links resolved as far up as the filesystem
     * can resolve them, the rest normalised.
     *
     * <p><b>Falling back to plain {@code toAbsolutePath().normalize()} is not good enough, and the check
     * caught it.</b> The two paths being compared would then be in DIFFERENT forms whenever one exists and
     * the other does not — and on macOS that is routine, because {@code /tmp} and {@code /var} are links,
     * so a resolved path gains a {@code /private} prefix an unresolved one lacks. {@code startsWith} is
     * then false between a directory and a file inside it, which fails open: the refusal below would not
     * fire. Resolving the deepest ancestor that DOES exist and re-appending the rest puts both in the same
     * form in every case.
     */
    private static Path realOrAbsolute(Path path) {
        try {
            return path.toRealPath();
        } catch (IOException e) {
            Path absolute = path.toAbsolutePath().normalize();
            Path parent = absolute.getParent();
            Path name = absolute.getFileName();
            // At the filesystem root there is no ancestor left to resolve, and nothing more to normalise.
            return parent == null || name == null ? absolute : realOrAbsolute(parent).resolve(name);
        }
    }

    private static Path logDirectory(CliArgs parsed) {
        return Path.of(parsed.value("log-dir", "logs"));
    }

    private static long timeout(CliArgs parsed) {
        return parsed.intValue("timeout", DEFAULT_TIMEOUT_MILLIS);
    }

    static String help() {
        return """
            The KBS command-line client — asks a real caller's questions of a real server.

            It signs in as a caller, holds that session, and issues DQL over the bus through exactly the path a
            browser app uses: the same executeQuery endpoint, carrying the caller's own session, so every probe
            passes the client query guard, the read deny list, the read scope and the server-supplied caller
            parameters. A probe that bypassed those would test nothing, because they are the subject.

            Every probe it ships with today is about read scope; 'query' runs an arbitrary statement under the
            same controls.

            USAGE
              help                     this
              probes                   the probe catalogue, with each statement
              scenarios                the named groups of probes, and who each asks as
              rehearsal                the rehearsal matrix and the order of runs
              describe [<name>]        the classes a statement may name, or one class's fields: name,
                                       column, type and what a foreign key points at. Reads the model
                                       snapshot in this build, so it needs NO session and NO server -
                                       it works before you have signed in to anything. A name that
                                       matches nothing exactly lists the classes containing it. It is
                                       the MODEL: a table with no entity class is absent from it

              signin   --server <url> --audience <front-office|back-office> [--username <u>] [--with-code]
                                       prompts for a password - or, with --with-code, asks the server to mail
                                       a verification code and waits for it to be typed here. If the account
                                       holds an authenticator app, prompts for its code too and completes the
                                       login with it; a passkey-only account needs device-login (see SECOND
                                       FACTORS below). Confirms the audience the server actually granted, and
                                       caches the session for 30 minutes (mode 600, in conf/)
              status                   every identity cached, the current one marked - never a token
              forget-history           deletes everything this tool wrote down that you typed: the repl's
                                       history AND the window's saved statements. The repl keeps the last
                                       100 lines in
                                       conf/kbs-cli-history (mode 600, and named in the repository's deny
                                       rules), so the up arrow reaches earlier sessions. A line carrying a
                                       cart uuid or a query parameter is recallable while the repl is open
                                       and is never written down; a statement typed in full is written as
                                       typed, so it can hold whatever was in it
              as <slot>                switches which identity the next commands ask as. 'as anonymous',
                                       inside a repl, becomes the signed-out visitor. A switch that cannot
                                       be made refuses and changes nothing
              signout                  ends EVERY cached session and deletes their tokens; --as <slot>
                                       ends one. Signing out of the current slot leaves NOBODY current,
                                       rather than promoting whichever slot is left

              --as <slot>              on signin, device-login and guest: which slot to cache the session
                                       in. Not said, the ARM names it — 'fo', 'bo', or 'g' for a guest —
                                       never 'whichever is current', and a slot already holding somebody
                                       else REFUSES rather than replaces, so an unqualified signin still
                                       cannot overwrite an identity you did not name. Naming one is
                                       consent: '--as bo' replaces what is in 'bo'. By convention 'super'
                                       holds a super administrator — a hint for the operator and for the
                                       tool, and a claim the server never takes on trust.
                                       On probe and query: which identity to ask as, for one command,
                                       without changing the current one. On repl: which to start in.
                                       (status lists them all, so it takes none.) Slot names are
                                       lower-case letters, digits, '-' and '_'; 'anonymous' is reserved
                                       for the caller with no session at all

              probe <name> [--<param> <value>] [--caller <label>] [--as-baseline]
                           [--rows [--confirm-personal-data]] [--limit <n>] [--offset <n>]
                           [--anonymous --server <url>]
                           --anonymous runs the probe with NO session, for the probes that
                           measure what a signed-out visitor may read. It takes no --audience,
                           no --caller and no --as-baseline, and the session cache is not opened.
              scenario <name> [--<param> <value>] [--dry-run] [--confirm-personal-data]
                           runs a named group of probes as the callers the SCENARIO names, and
                           judges each answer. It takes no --as and no --anonymous: a scenario
                           names its own callers, and an option that overrode them would turn
                           "these probes as these three" into something else under the same name.
                           Sign the named slots in first; 'scenarios' says which they are.
                           --dry-run prints what it would ask and asks nothing, which is the only
                           half that works with nobody signed in.
                           --confirm-personal-data prints the SQL and plans of an analysing
                           scenario: a plan carries bound values in clear, so it is personal data
                           leaving the database by the same door rows use.
                           Exit 1 if an invariant was violated, 3 if NOTHING could be judged -
                           which is not a pass - and 2 if it could not run at all.
              sweep        [--as <slot>]... [--anonymous-only] [--signed-in-only] [--dry-run]
                           [--record] [--all]
                           counts EVERY entity in the model as each caller, and reports what moved
                           since the last recorded run. The catalogue asks the questions somebody
                           thought to write down; this asks all of them, which is how a root nobody
                           had considered shows up. It carries no invariants and asserts nothing:
                           some roots are SUPPOSED to answer a signed-out caller, so the verdict is
                           the comparison rather than an expected number.
                           Asked as every slot holding a live session unless --as names them;
                           --anonymous-only asks with no session at all, which needs --server.
                           --record makes this run the census the next one is judged against. Do
                           that once the findings have been looked at, not before.
                           Each root is also reported against the DECLARATION bundled with the
                           tool - who every class is supposed to be readable by - so a root that
                           is open and always was shows up, where the census only reports what
                           moved. Only the signed-out answer is judged, because a caller slot is
                           a label you typed. A class the model holds and the declaration does
                           not exits 2: that is "nobody has said", not a judgement.
                           --declared <file> reads a working copy instead of the bundled one,
                           for while you are classifying.
                           --all also lists the drift, new entities and no-longer-asked ones.
                           Tens of seconds against staging - 137 entities, some over millions of
                           rows; 548 steps in 37s on 2026-12-04. Production has more rows and
                           live traffic, and has not been timed. OPENED,
                           CLOSED, WIDENED and RECLASSIFIED are findings and exit 1; a count that
                           merely drifted is traffic and is only counted - on a live server people
                           are booking, and a diff that is always loud is one nobody reads.
                           Exit 3 when nothing is recorded for this host yet: that is not a pass
                           either, it means there was nothing to compare with.
              write-sweep  [--as <slot>] [--only <Class>]... [--dry-run] [--confirm-writes]
                           [--column <Class.field>]... | [--columns-of <Class> [--allowing <field>]...]
                           | [--denied]   [--mixed | --mixed-with <Class>]
                           [--self-test-as <slot>]  demonstrate rollback as another caller,
                                                    for a caller entitled to no write at all
                           the third census, and the only one that WRITES: what this caller may
                           insert, update and delete, class by class. Where the two above measure
                           what comes back, this measures what the server lets through.
              write-shapes [--as <slot>] [--confirm-writes] [--other-person <id>]
                           [--other-attendance <id>] [--other-conversation <id>]
                           the writes a member really makes, in the shapes the rules accept -- an
                           error report, a support report, a media consumption, a push
                           subscription, a chat message -- each run for the caller's own person
                           and for somebody else's. The census writes one made-up column and so
                           is refused by every rule that accepts an exact shape; this sends the
                           real thing. --other-person and the rest name rows that are NOT the
                           caller's: they cannot be discovered as the caller, which is the point
                           of the read scope, so they are given rather than guessed. Nothing
                           commits: each shape carries a companion that cannot be stored.
                           Each step sends TWO statements as one batch - the write, and a
                           companion that is the SAME statement plus one condition no policy
                           reads, carrying a value Postgres cannot bind. Every statement of a batch is
                           authorized before any executes, and a batch is one transaction that
                           rolls back whole: so a refused write never runs, and an allowed one is
                           undone by its companion. Nothing is left behind.
                           It refuses three things. A host that is not recognisably staging or
                           local - anything else is treated as the real thing. A run without
                           --confirm-writes: the writes do not last, but they do HAPPEN, and so do
                           several hundred refusals in the server's own logs. And a run whose
                           self-test has not shown, on that server, that a probe rolls back - a
                           self-test the caller was refused demonstrates nothing and stops the run
                           exactly as a failure does.
                           --only narrows it to named classes; --dry-run lists the plan, and the
                           steps no probe can be built for, without sending anything.
                           The companion REPEATS the id rather than poisoning it: the server
                           resolves a write's target from the parameter row, so a poisoned id
                           was judged as the target and the sweep answered wrongly in both
                           directions. See docs/security/cli-writes-design.md.
                           307 steps over 109 classes on 2026-12-10's model. Staging only.
              fields       [--as <slot>]... [--anonymous-only] [--signed-in-only] [--dry-run]
                           [--record] [--all] [--ask-staff-only]
                           the other census: every COLUMN of every class each caller can read,
                           measured against what this build declares about columns. Where 'sweep'
                           asserts nothing - no declaration says what a tier must COUNT - this one
                           has a verdict on its FIRST run: a column refused that nothing denies is
                           a screen about to break, and a column read that something denies is a
                           control that has stopped working.
                           One statement per class names every column at once, and a refusal is
                           narrowed by halving - the server names the refused column in its OWN
                           log and not to the client, so there is no other way down to a name.
                           A class of 67 columns with one closed costs about seven asks.
                           Nothing it sends can return a row: every statement is 'where id = -1',
                           because naming every column of every table and taking one row would put
                           a person's name, e-mail and special-needs text on the wire.
                           It does not ask about the nine WATCHED columns, ever. A watch is not a
                           protection: each read is logged with a running total, and that total is
                           the evidence somebody uses to decide whether the column can be denied.
                           Nor about the ten staff-only columns, unless --ask-staff-only: that rule
                           is enforced on staging and only WATCHED on production, where asking
                           would spend the same count. Both exclusions are listed in the output.
                           Run 'sweep --record' first and this asks only the classes each caller
                           can actually read; without an entity census it asks every class.
                           --record makes this run the census the next one is judged against.
                           Exit 1 on a finding or a column that moved, 2 if a statement broke.
              guest        [--audience <arm>, default front-office]
               signs in as a GUEST — the identity a booking's cart link buys, which is
                           neither a signed-in person nor nobody. The read rules govern "a caller
                           who is nobody" and a guest is not that, so what one may read is a
                           question nothing else here can ask.
                           The cart uuid is PROMPTED FOR, like a password, and never taken as an
                           option: it mints a session, so it must not sit in shell history. The
                           address it belongs to is never printed or logged.
                           ALONE IN THIS TOOL, IT CAN WRITE: the server mints and attaches a
                           booking-access link when the cart has none. Staging, not production.

              device-login [--as <slot>] [--label <text>] [--approval-origin <url>] [--restricted-read]
                           asks a person to approve this terminal in a browser, and waits for the
                           session they grant. For accounts a password cannot reach: the operator
                           authenticates where their factor lives. Read-only, thirty minutes.
                           --restricted-read asks for a session held to a short list of
                           configuration columns: for runs whose output goes to a model outside
                           the organisation. Only an account enabled for it can approve one, the
                           server refuses rather than granting an ordinary session, and this tool
                           reads the answer back and caches nothing that does not match.
                           --label is what the cache and the run log call this session, since a
                           browser-approved login has no username to record; it defaults to the
                           slot name, or "(approved in a browser)". It is a LABEL, never a
                           request: the server decides whose session it is, from whoever approves.
                           (--label was --as until slots took that word.)
                           The approval page is a BACK-OFFICE route, which is usually NOT the host
                           --server points at, so the page is named rather than linked unless
                           --approval-origin says where the back office is.
              repl [--server <url>] [--audience <arm>]
                           runs many commands against ONE boot, which is most of the wait when a
                           run is twenty probes, and ONE CONNECTION held for all of them: 0.15s
                           a command against 0.57s from a shell, measured. A line naming a
                           different --server is refused rather than answered by the connection
                           already open to another. A line beginning select or with is
                           the statement itself, unquoted; the explicit query -c form stays
                           for --count, --limit and --param. Reads its lines from stdin, so
                           `kbs repl < commands.txt` runs a prepared sequence. --server and
                           --audience given here are added to probe and query lines that do not
                           carry them; --audience is withheld from an --anonymous line, which
                           refuses one. At a terminal the up arrow recalls this session's lines
                           and Tab completes a command or probe name; the history is kept in
                           memory and never written to a file, because a line can carry a cart
                           uuid or a person's details. Ctrl-C abandons the line, Ctrl-D or
                           'quit' leaves.

              analyze -c "<dql>" | -f <file> [--param <value>]... [--as <slot> | --anonymous]
                      [--admin <slot>]
                                       the EXPLAIN plan of the SQL a statement becomes FOR ANOTHER CALLER,
                                       read scope included. Three steps on one connection: arm as the
                                       administrator, run as the caller under test, collect as the
                                       administrator. The plan of a scoped read IS the scope, so the server
                                       hands one only to a platform super administrator — which is why the
                                       measurement is taken under the other caller's scope and the answer
                                       delivered here. The caller under test runs an ordinary read and
                                       needs no new permission. --admin names the administrator's slot
                                       ('super' by convention). With no such slot it REFUSES rather than
                                       analysing as the caller, which would answer a different question
                                       under the name of the one asked. A statement the caller is refused
                                       reports the refusal: no SQL was produced, so there is no plan, and
                                       that is itself the answer. The plan prints the bound VALUES and the
                                       caller's scope arrays.

              query  -c "<dql>" | -f <file> [--param <value>]... [--count]
                           [--limit <n>] [--offset <n>] [--anonymous --server <url>]
                           [--confirm-personal-data]
                           --anonymous runs with NO session, to see what a signed-out visitor
                           may read. Printing its ROWS needs --confirm-personal-data as well:
                           what a signed-out caller can reach is by definition exposed, so
                           those rows are the likeliest to hold somebody's details. --count
                           needs no such flag. [--anonymous --server <url>]
                           -f refuses any path inside the conf directory, and prints the path rather
                           than the file's contents: it must not become a way to read a file aloud.
                           --anonymous runs with NO session (the cache is not read): it answers what a
                           signed-out visitor may read - public data, and the proof that personal data
                           is refused. It needs --server and takes no --audience.

              call <endpoint> <value>... [--as <slot> | --anonymous --server <url>]
                           calls ONE server endpoint as the caller and prints what came back - the
                           reply, or the server's refusal sentence. Only the endpoints 'endpoints'
                           lists are accepted, never a raw bus address: an address is an operation,
                           and this tool calls only the ones that read. The cart read-back asks for
                           its cart uuid at a prompt; it is never taken from the command line.
                           Query-result rows are counted, not printed.
                           entry-guard-probe is summarised rather than printed: its reply is 133
                           address rows and about 950 lines, and the counts are the point. --raw
                           prints the reply itself instead.
                           --diff, on http-routes, compares the table this server actually registers
                           with http-route-catalogue.tsv, and names what one holds and the other
                           does not. Exit 0 when they agree, 1 when they do not, so a deploy can run
                           it. The catalogue is otherwise held to the SOURCE by CI, which cannot see
                           a route the deployed server registers and the tree does not obviously
                           contain -- a path built from a configuration key, a plugin one
                           environment boots and another does not.
              endpoints [--run] [--as <slot> | --anonymous --server <url>]
                           lists the endpoints and what each must answer a member, a guest and a
                           caller with no session. --run calls them all as this caller and checks
                           each answer: the exact refusal, or a reply of the declared shape and no
                           other key. Exit 0 when every check held, 1 when one did not.

            OPTIONS
              --server <url>      wss://host[:port] or http://localhost:8080. No default: a probe must say
                                  which server it asked.
              --audience <arm>    front-office or back-office. The arm is NOT cosmetic - it selects the scope
                                  token a read compiles under, so the two arms are different questions. The
                                  tool reads the audience back off the server's own token signature and
                                  refuses to probe if it is not the one asked for.
              --with-code         sign in with a mailed verification code instead of a password. This one
                                  command does both halves, because the server ties a code to the run that
                                  asked for it - a code requested by one command cannot be redeemed by
                                  another. The mailbox is NOT a second factor: an account that must present
                                  one gets a recovery-only session, whose audience this tool then refuses to
                                  probe the back office with.
              --caller <label>    which rehearsal identity this is, so the tool knows whether the event should
                                  be reachable. One of: %s
              --as-baseline       record this count as the UNSCOPED answer. Only true when run as a platform
                                  super administrator, whose scope has no predicate at all.
              --rows              show rows as well as the count. Paged by the SERVER (DQL limit/offset), so
                                  a row count is never a count - run the count form for that.
              --table <mode>      how a result is read. 'raw' (the default) prints the result set as it
                                  arrived: DQL prepends each entity's id, so two fields come back as four
                                  columns. 'entities' rebuilds the entities and evaluates the select
                                  clause against them, as a Java or GWT client does, so the columns are
                                  the ones written down and an id appears only where one was asked for.
                                  In a repl, 'table entities' switches for the session, which is the only
                                  way to get it on a bare statement.
              --format <kind>     'grid' (the default) is the table you read. 'csv' and 'tsv' print the
                                  rows and NOTHING else - no heading, no count, no note - so that
                                  `kbs query -c "..." --format csv > centres.csv` is a file a spreadsheet
                                  reads. Values are quoted by RFC 4180 rules, so a name holding a comma,
                                  a quote or a newline stays in its own column.
              --confirm-export    required by --format csv/tsv when the session is on a host that is
                                  neither staging nor local. A file of rows is personal data OUTSIDE the
                                  database: the anonymiser never touches it, the erasure routines never
                                  reach it, and an erasure request can never find it. The flag is typed
                                  rather than prompted for, because a prompt would land in the file or
                                  hang a script.
              --no-ids            in raw mode, drop the id columns DQL added. Needs the columns to have
                                  been named, which they are whenever the statement compiles here.
              --limit <n>         rows per page, default %d.
              --conf-dir <dir>    where the session cache lives, default conf/. scripts/kbs refuses
                                  it, so that every run shares one cache.
              --log-dir <dir>     where the run log and the baselines live, default logs/.
              --timeout <ms>      per bus call, default %d.

            EXIT CODES
              0  every applicable invariant held, and at least one was evaluated
              1  an invariant was VIOLATED
              2  the run could not be made (usage, no session, a refused query, the wrong audience)
              3  nothing was asserted (no baseline recorded, or a probe/statement with no invariant)

            SECOND FACTORS: WHICH ONES THIS CAN ANSWER
              An account that holds a confirmed factor is not signed in by its password alone: the server
              holds the proven login and asks for the factor. Which factor it asks for is the one THAT
              ACCOUNT holds, so what this tool can do depends on which:

                authenticator app (totp)  signin asks for the code at a prompt and completes the login. The
                                          session is an ORDINARY one of the arm that was asked for - not a
                                          device login, not restricted - so it can write wherever the caller
                                          could in a browser. The code is typed, never an option: it mints a
                                          session, so it must not sit in a shell history. It is not echoed,
                                          not logged and not cached.
                passkey (pk) only         signin cannot: no Java client can produce a WebAuthn assertion.
                                          Use device-login, which has the operator approve this terminal in
                                          a browser, where the passkey lives. That session is deliberately
                                          READ-ONLY and lasts thirty minutes.

              A mailed code (--with-code) is not a second factor either way: the server answers a factored
              account's emailed login with a recovery-only session, and this tool refuses to probe the back
              office with it rather than report the wrong arm's answers.

            BOUNDARIES
              Staging for agent runs; production probes are the maintainer's. A CLI holding a production
              back-office session is the same category as the production database. The tool runs anywhere; who
              runs it where is the rule.

              One part of that rule the tool applies itself: on a host that is neither staging nor local, a
              cached session is presented by a run that was not typed at a terminal only when it is a
              restricted-read one (device-login --restricted-read). Any other session there is refused
              unattended and works as before from a terminal.
            """.formatted(RehearsalMatrix.labels(), DEFAULT_LIMIT, DEFAULT_TIMEOUT_MILLIS);
    }
}
