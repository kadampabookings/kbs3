package org.kadampabookings.kbs.cli.ui;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The gate between a click and real statements on a real server.
 *
 * <p>The command line makes the operator type {@code --confirm-writes} every single time. A button has
 * none of that friction, so these checks exist to make sure the window puts it back — and puts it back
 * as facts the reader can act on, not as "are you sure?".
 *
 * @author Claude Code
 */
public final class WriteRunConfirmationCheck {

    private static final String STAGING = "wss://staging.kadampabookings.org:443";

    public static void main(String[] args) {
        WindowCheckSupport.run("WriteRunConfirmationCheck", WriteRunConfirmationCheck::checks);
    }

    private static void checks() {
        section("A run that cannot be allowed is never offered");
        check("no caller chosen is refused",
            WriteRunConfirmation.refusal(null, "someone@example.invalid", STAGING) != null);
        // The first census ever run measured the guest that was current while the operator believed
        // they were measuring the back office. The panel must not be able to repeat that.
        check("and says the census is true of ONE caller",
            WriteRunConfirmation.refusal(null, "someone@example.invalid", STAGING)
                .contains("true of ONE caller"));
        check("a slot holding no session is refused",
            WriteRunConfirmation.refusal("bo", null, STAGING) != null);
        check("and names the slot, so the reader knows which to sign in",
            WriteRunConfirmation.refusal("bo", null, STAGING).contains("'bo'"));
        check("no server is refused", WriteRunConfirmation.refusal("bo", "x@y.invalid", "") != null);
        check("a complete, staging-bound run is allowed",
            WriteRunConfirmation.refusal("bo", "x@y.invalid", STAGING) == null);

        section("Production is refused by the command line's own guard, not a copy of it");
        // A second copy of that rule is a second place for it to be wrong.
        String prod = WriteRunConfirmation.refusal("bo", "x@y.invalid",
            "wss://kadampabookings.org:443");
        check("a production host is refused: " + prod, prod != null);
        check("and no confirmation is offered for it",
            WriteRunConfirmation.question("bo", "x@y.invalid", "wss://kadampabookings.org:443",
                "the census", 307) == null);

        section("What the reader is told before agreeing");
        String question = WriteRunConfirmation.question("bo", "jonas@kbs-staging.invalid", STAGING,
            "the census, every class and verb", 614);
        check("the count of REAL statements is in it", question.contains("614 real statements"));
        check("the server is named", question.contains(STAGING));
        // Who it runs as is the fact most easily assumed, and the one that was got wrong first.
        check("the caller is named by username", question.contains("jonas@kbs-staging.invalid"));
        check("and by slot, since the username alone does not say which session",
            question.contains("'bo' slot"));
        check("what is about to run is named", question.contains("the census, every class and verb"));
        check("it says the statements are rolled back", question.contains("rolled back"));
        // The refusal log is shared. A run that floods it costs somebody else their signal.
        check("and that the refusals land in a log somebody else is watching",
            question.contains("server's own log"));
        check("it is a question, not a shrug", question.contains("?") && !question.contains("sure?"));

        section("Singular and plural read properly, because a one-statement run is a real case");
        check("one statement is singular",
            WriteRunConfirmation.question("fo", "a@b.invalid", STAGING, "one shape", 1)
                .contains("1 real statement to"));
        check("two are plural",
            WriteRunConfirmation.question("fo", "a@b.invalid", STAGING, "two shapes", 2)
                .contains("2 real statements"));

        section("The button says what will happen");
        check("the label names the run", WriteRunConfirmation.runLabel("the census").contains("census"));
        check("and ends in an ellipsis, the convention for 'this will ask first'",
            WriteRunConfirmation.runLabel("the census").endsWith("…"));
    }
}
