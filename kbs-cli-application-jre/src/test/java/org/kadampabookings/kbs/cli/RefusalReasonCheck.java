package org.kadampabookings.kbs.cli;

/**
 * The refusal reason a census prints, which is the only part of a server message that differs.
 *
 * <p>Written after this truncation produced a false finding: a real refusal reading "A booking's
 * history is only added to, and accounts are not deleted from a client" was printed as "A booking's
 * history is only...", and the half that was cut was the half that explained the row. It was reported
 * to the policy's author as a wording bug in their rule. The rule was fine; the display was not.
 *
 * @author Claude Code
 */
public class RefusalReasonCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        String reason = "A booking's history is only added to, and accounts are not deleted from a client";
        String asServerSendsIt = "The transaction of 2 statements was refused: Server error: "
                               + "[NotAuthorizedError] " + reason;

        System.out.println();
        System.out.println("The wrapper is dropped, the reason is kept");
        String shown = KbsCli.withoutWrapper(asServerSendsIt);
        check("the transport's own words are gone",
            !shown.startsWith("The transaction") && !shown.contains("Server error:"));
        check("the error type is kept, because it tells refused from broken",
            shown.startsWith("[NotAuthorizedError]"));
        // THE POINT: the whole reason must survive, including the clause after the comma. That clause
        // is what said the rule covers account deletion as well as history.
        check("the WHOLE reason survives, second clause included",
            shown.contains("accounts are not deleted from a client"));
        check("and it now fits the line budget", shown.length() <= 150);

        System.out.println();
        System.out.println("A broken probe's SQLSTATE survives too");
        // Here the wrapper sits in the MIDDLE: the verdict prepends its own explanation first. The
        // part that must survive is the SQLSTATE at the end -- it is what says the write executed.
        String broken = KbsCli.withoutWrapper(
            "Authorized, but the probe's own statement failed before the companion: "
            + "The transaction of 2 statements was refused: Server error: "
            + "ERROR: value too long for type character varying(45)");
        check("the verdict's own words are kept", broken.startsWith("Authorized, but"));
        check("the transport's words are dropped from the middle",
            !broken.contains("The transaction of") && !broken.contains("Server error:"));
        check("and the SQLSTATE detail survives the budget",
            broken.contains("value too long for type character varying(45)")
            && broken.length() <= 150);

        System.out.println();
        System.out.println("What it must not do");
        check("a message with no wrapper is left alone",
            KbsCli.withoutWrapper(reason).equals(reason));
        // Stripping must never empty a line: a reason is better truncated than vanished.
        check("a bare wrapper with nothing after it keeps the original",
            !KbsCli.withoutWrapper("The transaction of 2 statements was refused: ").isBlank());
        check("a different statement count is still matched",
            !KbsCli.withoutWrapper("The transaction of 17 statements was refused: x").contains("transaction"));
        check("one statement, singular, is matched too",
            !KbsCli.withoutWrapper("The transaction of 1 statement was refused: x").contains("transaction"));
        check("an unrelated message is untouched",
            KbsCli.withoutWrapper("Server said no").equals("Server said no"));

        System.out.println();
        System.out.println("RefusalReasonCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }
}
