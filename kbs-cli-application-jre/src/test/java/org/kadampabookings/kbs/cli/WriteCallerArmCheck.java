package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.SessionCache;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

/**
 * Who {@code write-shapes} is willing to judge, and whose "own" rows it is willing to name.
 *
 * <h3>What this is here for</h3>
 *
 * <p>The shapes declare what a MEMBER legitimately writes. Asked as anybody else they are still worth
 * sending, but the answers are readings: a back-office caller refused a member's write is the rule
 * working, not a finding. Two real runs reported exactly that as a failure, so the check pins the
 * decision rather than the sentence it prints.
 *
 * <p>And "the first row this caller can see is its own" is a claim about the SCOPE, not about reading.
 * It holds for a member. A back-office caller reads everybody, so it named the lowest id in the table
 * as the caller's own; a guest reads the cart's person. Both were labelled "own person" and the id
 * typed as not-this-caller's was then announced as a collision with an ownership never established.
 *
 * @author Claude Code
 */
public final class WriteCallerArmCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("— " + title);
    }

    private static SessionCache.Entry entry(String username, Audience audience) {
        return new SessionCache.Entry("a-token-shaped-string", username, audience,
                                      "wss://check.invalid:443", System.currentTimeMillis());
    }

    public static void main(String[] args) {
        SessionCache.Entry member = entry("member@kbs-check.invalid", Audience.FRONT_OFFICE);
        SessionCache.Entry guest = entry(VisibilityDeclaration.Arm.GUEST_USERNAME, Audience.FRONT_OFFICE);
        SessionCache.Entry staff = entry("staff@kbs-check.invalid", Audience.BACK_OFFICE);

        section("Which arm a cached session is — the token alone cannot say");
        check("a named front-office caller is the member arm",
            KbsCli.armOf(member) == VisibilityDeclaration.Arm.FRONT_OFFICE);
        check("a front-office token cached as the guest username is the GUEST arm",
            KbsCli.armOf(guest) == VisibilityDeclaration.Arm.GUEST);
        check("a back-office caller is its own arm",
            KbsCli.armOf(staff) == VisibilityDeclaration.Arm.BACK_OFFICE);
        // The whole trap in one assertion: these two are the same audience and different arms.
        check("the guest and the member share an audience and do NOT share an arm",
            guest.audience() == member.audience() && KbsCli.armOf(guest) != KbsCli.armOf(member));

        section("Whose 'own' rows may be named");
        check("a member's own rows are knowable by reading as it",
            KbsCli.ownRowsAreKnowable(member));
        check("a back-office caller's are NOT — it reads everybody, so the first row is a stranger's",
            !KbsCli.ownRowsAreKnowable(staff));
        check("a guest's are NOT either — it reads the cart's person, not its own",
            !KbsCli.ownRowsAreKnowable(guest));

        section("The words the run prints come from the arm, not from this file");
        check("a guest is called a guest: " + VisibilityDeclaration.Arm.GUEST.label(),
            "guest".equals(VisibilityDeclaration.Arm.GUEST.label()));
        check("a back-office caller keeps its own name",
            "back-office".equals(VisibilityDeclaration.Arm.BACK_OFFICE.label()));
        check("and a member is not called 'front-office', which is what a guest's token also says",
            !"front-office".equals(VisibilityDeclaration.Arm.FRONT_OFFICE.label()));
        // One vocabulary for the terminal sweep and the window: Arm owns the names, nobody copies them.
        for (VisibilityDeclaration.Arm arm : VisibilityDeclaration.Arm.values())
            check("every arm has a label to print: " + arm.code(),
                arm.label() != null && !arm.label().isBlank());

        System.out.println();
        System.out.println("WriteCallerArmCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }
}
