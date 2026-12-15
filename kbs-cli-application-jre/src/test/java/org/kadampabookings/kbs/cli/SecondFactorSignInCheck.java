package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.SecondFactorChallenge;
import one.modality.crm.shared.services.authn.AuthenticateWithTotpCredentials;
import one.modality.crm.shared.services.authn.ModalityAuthenticationI18nKeys;

import java.util.List;

/**
 * That {@code signin} can finish a login the server held for an authenticator app — and that the three
 * things which decide whether it finishes CORRECTLY still hold.
 *
 * <h3>What this is here to stop</h3>
 *
 * <p>Until this existed the tool could not be pointed at an account with a factor at all: the password
 * step's reply was dropped, so a right password ended in "the token does not say which audience it was
 * minted for" — a sentence about a server that had done exactly the right thing. Answering the challenge
 * needs nothing relaxed on the server; it needs three decisions made right in this client, and each one
 * fails quietly when it is wrong:
 *
 * <ul>
 *   <li><b>Which refusals are retried.</b> The key arrives buried under the bus's {@code "Server error: "}
 *       and this client's own wrapping, so an anchored match never fires and EVERY refusal reads as a
 *       transport failure — one mistyped digit would end the command. Matched with {@code contains}, and
 *       pinned here against the server's own constants rather than against a string typed twice.</li>
 *   <li><b>When to stop.</b> Past the budget, guessing is not merely useless: the per-account cap locks the
 *       account's codes for fifteen minutes, so a client that keeps trying lengthens a lockout for whoever
 *       owns the phone.</li>
 *   <li><b>Whether a code can answer at all.</b> The challenge lists what the ACCOUNT holds. A passkey-only
 *       account must be refused with a sentence naming {@code device-login}, not prompted for six digits
 *       that cannot be right and charged an attempt for them.</li>
 * </ul>
 *
 * <p>And the code itself: never an option, never echoed, never written down. The spec is checked rather
 * than described, because "we would never add that" is how it gets added.
 *
 * <h3>What this cannot cover, said rather than implied</h3>
 *
 * <p>Every decision above is tested; the WIRING between them is not. That the password step's reply
 * reaches {@code SecondFactorChallenge.parse}, that a non-null challenge is acted on instead of dropped,
 * and that the session pushed after a correct code is the one cached — none of it can be reached without a
 * server, because minting a {@code CallerSession} needs a bus and a held login needs a password that
 * matched. Deliberately not worked around with a test-only constructor: a seam opened for a check is a seam
 * in the sign-in path.
 *
 * <p>So this check is NOT evidence that the flow works. Only a completed challenge against a real account
 * is, and a login path that compiles but has never completed one is exactly the failure this repository has
 * already paid for twice — the device login that minted sessions with no audit row, and the commit path
 * that compiled and threw on its first real call. The first real run is part of the work, not a follow-up
 * to it.
 *
 * @author Claude Code
 */
public final class SecondFactorSignInCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    /** A refusal shaped exactly as one reaches this client: server key, bus prefix, and this tool's wrapping. */
    private static String asItArrives(Object key, String sentence) {
        return "Answering the second factor was refused: Server error: [" + key + "] " + sentence;
    }

    private static SecondFactorChallenge challengeOf(String... methods) {
        return new SecondFactorChallenge(List.of(methods), 300, 5);
    }

    public static void main(String[] args) {
        section("The refusal keys are the SERVER's, not two strings that happen to match today");
        // Read off the shared module the server fails with, so a rename there breaks this build rather than
        // this behaviour. ModalityAuthenticationI18nKeys calls these fixed; this is what holds it to that.
        check("the wrong-code key is the one the TOTP gateway sends",
              KbsCli.SECOND_FACTOR_CODE_KEY.equals(
                  String.valueOf((Object) ModalityAuthenticationI18nKeys.AuthnSecondFactorCodeError)));
        check("the attempts-exceeded key is the one the TOTP gateway sends",
              KbsCli.SECOND_FACTOR_ATTEMPTS_EXCEEDED_KEY.equals(
                  String.valueOf((Object) ModalityAuthenticationI18nKeys.AuthnSecondFactorAttemptsExceededError)));
        check("and they are two different keys — one means try again, the other means stop",
              !KbsCli.SECOND_FACTOR_CODE_KEY.equals(KbsCli.SECOND_FACTOR_ATTEMPTS_EXCEEDED_KEY));

        section("A refusal is recognised where it actually sits, under two layers of wrapping");
        String wrongCode = asItArrives(ModalityAuthenticationI18nKeys.AuthnSecondFactorCodeError,
                                       "That code was not accepted");
        String exhausted = asItArrives(ModalityAuthenticationI18nKeys.AuthnSecondFactorAttemptsExceededError,
                                       "Too many attempts — sign in again");
        check("a wrong code is read as a wrong code", KbsCli.isWrongSecondFactorCode(wrongCode));
        check("...and is NOT read as the end of the login", !KbsCli.isSecondFactorAttemptsExhausted(wrongCode));
        check("an exhausted budget is read as the end of the login",
              KbsCli.isSecondFactorAttemptsExhausted(exhausted));
        check("...and is not read as a wrong code to try again after",
              !KbsCli.isWrongSecondFactorCode(exhausted));
        // The line that has already cost two features in this repository: the prefix is what an anchored
        // match trips over, and the whole retry loop turns off silently when it does.
        check("THE REASON IT IS 'contains': the key does not start the message",
              !wrongCode.startsWith("[" + ModalityAuthenticationI18nKeys.AuthnSecondFactorCodeError + "]")
              && !wrongCode.equals("[" + ModalityAuthenticationI18nKeys.AuthnSecondFactorCodeError + "]"));

        section("Everything else is a transport failure and is rethrown, not retried");
        for (String other : new String[]{
            null, "",
            "Answering the second factor did not answer within 20000ms.",
            "Answering the second factor was refused: Server error: [AuthnWrongUserOrPasswordError] Wrong user or password",
            "Answering the second factor was refused: Server error: [AuthnSecondFactorUnavailableError] temporarily unavailable",
            "Answering the second factor was refused: (no reason given)",
        }) {
            check("not a wrong code: " + (other == null ? "null" : "\"" + other + "\""),
                  !KbsCli.isWrongSecondFactorCode(other));
            check("not an exhausted budget: " + (other == null ? "null" : "\"" + other + "\""),
                  !KbsCli.isSecondFactorAttemptsExhausted(other));
        }

        section("A code is offered only when the ACCOUNT's own factors include one");
        check("an authenticator app: answerable here",
              KbsCli.unanswerableSecondFactor(challengeOf("totp")) == null);
        check("an authenticator app and a passkey: answerable here",
              KbsCli.unanswerableSecondFactor(challengeOf("totp", "pk")) == null);
        String passkeyOnly = KbsCli.unanswerableSecondFactor(challengeOf("pk"));
        check("a passkey alone: refused rather than prompted for", passkeyOnly != null);
        check("...and the refusal names the command that CAN sign this account in",
              passkeyOnly != null && passkeyOnly.contains("device-login"));
        check("...and says what the account holds, so the operator knows why",
              passkeyOnly != null && passkeyOnly.contains("pk"));
        String unknownOnly = KbsCli.unanswerableSecondFactor(challengeOf("sms"));
        check("a factor this build has never heard of: refused, not guessed at", unknownOnly != null);

        section("The code is typed, and there is nowhere else it could come from");
        // An option would put it in the shell history, in a script, in ps. It mints a session, so it is a
        // credential; six digits and thirty seconds make it short-lived, not harmless.
        for (String name : new String[]{"code", "totp", "otp", "second-factor", "factor", "token", "password"})
            check("signin accepts no --" + name, refusesOption("signin", name));
        check("signin still accepts the options it is meant to",
              !refusesOption("signin", "username") && !refusesOption("signin", "server")
              && !refusesOption("signin", "audience"));

        section("The credential sent is the server's own type, carrying the code and nothing else");
        // One field: no username, no account, no audience. The held login names the account the password
        // proved, and the client is not allowed an opinion about whose session it is completing.
        check("AuthenticateWithTotpCredentials has exactly one field",
              AuthenticateWithTotpCredentials.class.getRecordComponents().length == 1);
        check("...and it is the code", "code".equals(
              AuthenticateWithTotpCredentials.class.getRecordComponents()[0].getName()));

        section("The help says which factor goes which way — the part that went stale before");
        String help = KbsCli.help();
        check("it tells an operator that signin asks for the authenticator code",
              help.contains("SECOND FACTORS") && help.toLowerCase().contains("authenticator"));
        check("it sends a passkey-only account to device-login",
              help.contains("device-login") && help.contains("passkey"));
        check("it says the code is never an option",
              help.contains("never an option") || help.contains("typed, never an option"));
        // The sentence this change made false. It survived the whole of device-login being built, which is
        // how a limitation written down once becomes a limitation nobody has.
        check("and the claim that no account with a factor can be reached is GONE",
              !help.contains("CANNOT be pointed at an account with a factor enrolled"));

        System.out.println();
        System.out.println("SecondFactorSignInCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    /** Whether {@code signin} refuses {@code --name} as an unknown option. */
    private static boolean refusesOption(String command, String name) {
        try {
            KbsCli.specFor(command).parse(new String[]{"--" + name, "123456"});
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }
}
