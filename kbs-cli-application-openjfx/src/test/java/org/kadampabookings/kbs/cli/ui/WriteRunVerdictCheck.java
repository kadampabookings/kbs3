package org.kadampabookings.kbs.cli.ui;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * What a finished WRITE run says, and so what colour the bar is.
 *
 * <p>Both traps here are real runs, not hypotheticals. The member census measured 137 steps and left
 * 170 unmeasured, and a bar that called that clean would have been the most misleading thing this tool
 * has produced: "no member can write anything" was already the wrong conclusion once. The back-office
 * census had 205 allowed, every one of them legitimate, so allowed-is-red would have made the bar
 * useless on the caller that writes most.
 *
 * @author Claude Code
 */
public final class WriteRunVerdictCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("WriteRunVerdictCheck", WriteRunVerdictCheck::checks);
    }

    private static void checks() {
        section("A write that LANDED outranks everything else");
        // The one outcome the whole instrument exists to prevent: the companion did not fail.
        String committed = WriteRunVerdict.census("bo", 205, 65, 37, 1, 0, false);
        check("a single commit is a problem: " + committed, problem(committed));
        check("and it says so in the first words, where the bar is not yet clipped",
            committed.contains("COMMITTED"));
        check("and tells the reader to go and look", committed.toLowerCase().contains("find it"));
        // Even with everything else perfect, a commit still dominates.
        check("a commit beats an otherwise flawless run",
            problem(WriteRunVerdict.census("bo", 270, 37, 0, 1, 0, false)));
        check("and beats a flawless shape run too",
            problem(WriteRunVerdict.shapes("fo", 10, 0, 0, 1)));

        section("Unmeasured steps keep the bar OUT of green");
        // THE MEMBER CENSUS, exactly as it ran: 0 allowed, 137 refused, 170 never aimed at anything.
        String member = WriteRunVerdict.census("fo", 0, 137, 170, 0, 0, false);
        check("the real member census is not green: " + member, !success(member));
        check("nor red, because nothing is wrong — it is just not finished", !problem(member));
        check("and the unmeasured count leads, because that is the part a reader would assume away",
            member.startsWith("170 of 307"));
        check("while still carrying what WAS measured",
            member.contains("0 allowed") && member.contains("137 refused"));
        check("one unmeasured step is enough to hold green back",
            !success(WriteRunVerdict.census("bo", 270, 36, 1, 0, 0, false)));
        check("a shape left out for want of an id is not a shape that passed",
            !success(WriteRunVerdict.shapes("fo", 9, 0, 1, 0)));
        check("and it says the run is silent about it, not that it is fine",
            WriteRunVerdict.shapes("fo", 9, 0, 1, 0).contains("says nothing about it"));

        section("Allowed writes are NOT a fault");
        // 205 of the back office's 307 steps are allowed. That is the back office working.
        String backOffice = WriteRunVerdict.census("bo", 270, 37, 0, 0, 0, false);
        check("a complete back-office census with 270 allowed is green: " + backOffice,
            success(backOffice));
        check("and reports both halves rather than only the refusals",
            backOffice.contains("270 allowed") && backOffice.contains("37 refused"));
        check("and states that nothing committed, which is the claim worth making",
            backOffice.contains("nothing committed"));

        section("A shape that disagrees with its rule is red, and says which way to look");
        String mismatch = WriteRunVerdict.shapes("fo", 9, 1, 0, 0);
        check("a mismatch is a problem: " + mismatch, problem(mismatch));
        check("it counts them against the total", mismatch.contains("1 of 10"));
        // Twice now the probe was wrong and the rule was right. The sentence must not presume.
        check("and it does not presume the rule is the broken one",
            mismatch.contains("a rule has changed, or the probe is wrong"));
        check("ten of ten with nothing left out is green",
            success(WriteRunVerdict.shapes("fo", 10, 0, 0, 0)));

        section("A run that could not finish is never green");
        check("a stopped census is a problem", problem(WriteRunVerdict.census("bo", 9, 9, 0, 0, 0, true)));
        check("and says what it did not reach is unknown",
            WriteRunVerdict.census("bo", 9, 9, 0, 0, 0, true).contains("unknown"));
        check("a step that could not be asked is a problem, not a refusal",
            problem(WriteRunVerdict.census("bo", 9, 9, 0, 0, 2, false)));
        check("a census that measured nothing at all is plain, and says so",
            !success(WriteRunVerdict.census("fo", 0, 0, 307, 0, 0, false))
            && !problem(WriteRunVerdict.census("fo", 0, 0, 307, 0, 0, false)));
        check("and names the caller it measured nothing for",
            WriteRunVerdict.census("fo", 0, 0, 307, 0, 0, false).contains("fo"));

        section("The marks are the ones the window styles on");
        check("the success mark is the window's", WriteRunVerdict.SUCCESS.equals("✓"));
        check("the problem mark is the window's", WriteRunVerdict.PROBLEM.equals("✖"));
        // styleStatus reads the FIRST character and nothing else, so a leading space loses the colour.
        check("a green sentence starts with the mark, not a space",
            backOffice.startsWith(WriteRunVerdict.SUCCESS));
        check("a red sentence starts with the mark, not a space",
            mismatch.startsWith(WriteRunVerdict.PROBLEM));
        check("a plain sentence starts with neither",
            !member.startsWith(WriteRunVerdict.SUCCESS) && !member.startsWith(WriteRunVerdict.PROBLEM));
    }

    private static boolean problem(String message) {
        return message.startsWith(WriteRunVerdict.PROBLEM);
    }

    private static boolean success(String message) {
        return message.startsWith(WriteRunVerdict.SUCCESS);
    }
}
