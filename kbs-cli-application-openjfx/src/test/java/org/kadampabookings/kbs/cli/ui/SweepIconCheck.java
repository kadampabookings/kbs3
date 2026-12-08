package org.kadampabookings.kbs.cli.ui;

import org.kadampabookings.kbs.cli.readscope.EntitySweep;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.staticField;

/**
 * The sweep's answer column carries the class list's icon — and it must never contradict the sentence
 * in the column beside it.
 *
 * <h3>The property, and why it is worth a suite</h3>
 *
 * <p>One swept row now states the same thing twice: a GLYPH beside the number, drawn by
 * {@code VisibilityMark}, and a SENTENCE in the next column, written by
 * {@code KbsCliUiApplication.sweepVerdictOf}. Both ask {@code VisibilityDeclaration} and neither
 * decides anything — but they ask it through different methods, and each picks its branch from a flag
 * of its own. A green padlock beside a cell reading "✖ … answered a caller with no session" is worse
 * than either half alone: it is a window disagreeing with itself about a finding, and the eye lands on
 * the colour first.
 *
 * <p>So every case below is asserted as a PAIR. What is checked is not what either half says — their
 * own suites do that — but that they cannot say opposite things:
 *
 * <ul>
 *   <li>the sentence is marked ✖ exactly when the glyph is red;</li>
 *   <li>the sentence is marked ✓ exactly when the glyph is green;</li>
 *   <li>and an unjudged sentence is drawn in neither — muted or blue, which are the two ways this
 *       window says "no verdict", and never in a colour that would read as one.</li>
 * </ul>
 *
 * <p>Both halves are built through the production path: {@code SweptMark.of} is what {@code runSweep}
 * calls, so a check that passes proves the mapping that call site makes — the anonymous probe becoming
 * the caller with no session, and its arm going with it — and not a mirror of it written here.
 *
 * <p>Judged against a declaration written in this file, for {@code VisibilityMarkCheck}'s reason: these
 * cases say what they mean and do not move when somebody reclassifies a real table.
 *
 * @author Claude Code
 */
public final class SweepIconCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("SweepIconCheck", SweepIconCheck::checks);
    }

    private static VisibilityDeclaration tiny() throws Exception {
        return VisibilityDeclaration.parse(new StringReader(String.join("\n",
            "class\tread\tbounded\tnote",
            "Openly\tpublic\t-\tthe booking pages read it",
            "Widely\tg\t-\tany signed-in caller",
            "Shut\tbo\t-\tthe back office",
            "Nobodys\tnone\t-\tnothing in KBS3 reads it",
            "Platformly\tsuper\t-\tplatform administrators only",
            "Serverly\tserver\t-\tthe server reads it for a caller",
            "Theirs\treviewed\t-\tits own scope governs",
            "")));
    }

    /** Every root in the declaration, plus one that is not in it at all. */
    private static final List<String> ROOTS = List.of(
        "Openly", "Widely", "Shut", "Nobodys", "Platformly", "Serverly", "Theirs", "NeverHeardOfIt");

    private static SweepCensus.Answer counted(long n) {
        return SweepCensus.Answer.counted(n, 1L);
    }

    private static void checks() throws Exception {
        VisibilityDeclaration d = tiny();
        String problem = String.valueOf(staticField(KbsCliUiApplication.class, "PROBLEM_MARK"));
        String success = String.valueOf(staticField(KbsCliUiApplication.class, "SUCCESS_MARK"));
        String unjudged = String.valueOf(staticField(KbsCliUiApplication.class, "UNJUDGED_MARK"));

        section("The icon sits with the number, which is the column it has to be in");
        check("the icon column is the ANSWER column, found by name",
              KbsCliUiApplication.SWEEP_COLUMNS[KbsCliUiApplication.SWEEP_ICON_COLUMN]
                  .equals("answer"));
        check("and it is not the verdict column — the sentence keeps its own",
              KbsCliUiApplication.SWEEP_ICON_COLUMN != KbsCliUiApplication.SWEEP_VERDICT_COLUMN);
        check("the glyph is the class list's size, so the two columns of marks line up",
              VisibilityMark.SIZE == 13);

        section("Glyph and sentence agree, over every root × caller × answer");
        // THE WHOLE MATRIX, because the disagreement this guards against is a single wrong branch and a
        // single branch is one cell. Four kinds of answer: a count, a refusal, a table the database does
        // not have, and a step that measured nothing at all.
        List<SweepCensus.Answer> answers = new ArrayList<>();
        answers.add(counted(5210));
        answers.add(counted(0));
        answers.add(SweepCensus.Answer.unanswered("refused:client_read_denied", 1L));
        answers.add(SweepCensus.Answer.unanswered("refused:no_session", 1L));
        answers.add(SweepCensus.Answer.unanswered(SweepCensus.ABSENT, 1L));
        answers.add(null);

        int pairs = 0, red = 0, green = 0, neither = 0;
        List<String> disagreed = new ArrayList<>();
        for (String root : ROOTS)
            for (SweepCensus.Answer answer : answers)
                for (Object[] caller : new Object[][]{
                        // anonymous: the slot is still named, and must be ignored by both halves
                        {"nobody", true, null},
                        {"bo", false, VisibilityDeclaration.Arm.BACK_OFFICE},
                        {"fo", false, VisibilityDeclaration.Arm.FRONT_OFFICE},
                        // a slot whose arm this census never recorded, which is the narrower judgement
                        {"super", false, null}}) {
                    String slot = (String) caller[0];
                    boolean anonymous = (Boolean) caller[1];
                    VisibilityDeclaration.Arm arm = (VisibilityDeclaration.Arm) caller[2];
                    // BOTH THROUGH THE PRODUCTION PATH: SweptMark.of is the call runSweep makes, and
                    // sweepVerdictOf is what fills the column beside it.
                    VisibilityMark.Mark mark =
                        KbsCliUiApplication.SweptMark.of(root, slot, anonymous, arm, answer).draw(d);
                    String said = KbsCliUiApplication.sweepVerdictOf(d, root, anonymous, arm, answer);
                    // THE STANDING, not the ink. Since 2026-12-08 the colour says open or shut and
                    // the standing says whether that is what was declared, so a check that compared
                    // inks would now pair "the control holds" with a violation and call them equal.
                    boolean isRed = mark.standing() == VisibilityMark.Standing.NOT_AS_DECLARED;
                    boolean isGreen = mark.standing() == VisibilityMark.Standing.AS_DECLARED;
                    boolean saysProblem = said.contains(problem);
                    boolean saysSuccess = said.contains(success);
                    pairs++;
                    if (saysProblem)
                        red++;
                    else if (saysSuccess)
                        green++;
                    else
                        neither++;
                    String where = root + " as " + slot + (anonymous ? " (anonymous)" : "")
                                   + (arm == null ? "" : " arm " + arm.code())
                                   + " answering " + (answer == null ? "nothing" : answer.value());
                    if (saysProblem != isRed || saysSuccess != isGreen
                        || (!saysProblem && !saysSuccess && (isRed || isGreen)))
                        disagreed.add(where + " — said \"" + said + "\", drew "
                                      + (isRed ? "red" : isGreen ? "green" : "neither"));
                }
        check("the matrix is the size it should be: " + pairs,
              pairs == ROOTS.size() * answers.size() * 4);
        check("the glyph and the sentence never disagree" + (disagreed.isEmpty() ? ""
                  : " — " + disagreed.size() + ": " + disagreed.get(0)),
              disagreed.isEmpty());
        // ASSERTED, so the case above cannot pass by finding nothing. A matrix with no red in it would
        // satisfy "never disagree" while proving nothing about the colour that matters most.
        check("and it found all three outcomes: " + red + " red, " + green + " green, "
              + neither + " neither",
              red > 0 && green > 0 && neither > 0);

        section("The two halves pick the same branch of the declaration");
        // THE ONE MAPPING THE CALL SITE MAKES. The anonymous probe is labelled with a slot -- `nobody`
        // in the scenario, but any string would do -- and both halves must read it as the caller with
        // no session. A glyph that took the slot at its word would judge a signed-out answer as a
        // back-office one, which is the quietest wrong verdict this window could draw.
        KbsCliUiApplication.SweptMark anonymous = KbsCliUiApplication.SweptMark.of(
            "Shut", "bo", true, VisibilityDeclaration.Arm.BACK_OFFICE, counted(27281));
        check("the anonymous probe's slot is dropped, whatever it was called",
              anonymous.caller() == null);
        check("and its arm goes with it — an arm without a caller would judge the wrong tier",
              anonymous.arm() == null);
        check("so the sentence it draws is the VISITOR's",
              anonymous.draw(d).sentence().contains("caller with no session"));
        KbsCliUiApplication.SweptMark signedIn = KbsCliUiApplication.SweptMark.of(
            "Shut", "bo", false, VisibilityDeclaration.Arm.BACK_OFFICE, counted(27281));
        check("a signed-in step keeps both", "bo".equals(signedIn.caller())
              && signedIn.arm() == VisibilityDeclaration.Arm.BACK_OFFICE);
        check("and is judged INSIDE a root declared bo, so the same count is as declared",
              signedIn.draw(d).standing() == VisibilityMark.Standing.AS_DECLARED);
        check("which is the opposite verdict from the anonymous one on the same number",
              anonymous.draw(d).disagrees());
        check("and both are drawn with the SAME open padlock, because both read it — the verdict is"
              + " not in the colour any more",
              signedIn.draw(d).ink().equals(anonymous.draw(d).ink()));

        section("A step the declaration cannot speak about gets no icon at all");
        // The runSweep guard is `entity != null`, and EntitySweep is what decides. A probe that is not a
        // sweep probe has no root, so there is nothing to have an expectation about -- and the sentence
        // is empty for the same reason. An icon there would be an opinion the declaration does not hold.
        check("a name that is not a sweep probe has no entity",
              EntitySweep.entityOf("read-as-nobody") == null);
        check("and the verdict column is empty for it, not marked unjudged",
              KbsCliUiApplication.sweepVerdictOf(d, null, false, null, counted(1)).isEmpty());
        check("a sweep probe's name does yield one, so the guard is not simply always true",
              "Openly".equals(EntitySweep.entityOf("sweep:Openly")));

        section("An unjudged row is drawn in neither colour, and says why");
        for (Object[] c : new Object[][]{{"Theirs", false, VisibilityDeclaration.Arm.BACK_OFFICE},
                                         {"Platformly", false, VisibilityDeclaration.Arm.BACK_OFFICE},
                                         {"Shut", false, null}}) {
            String root = (String) c[0];
            VisibilityDeclaration.Arm arm = (VisibilityDeclaration.Arm) c[2];
            VisibilityMark.Mark mark =
                KbsCliUiApplication.SweptMark.of(root, "bo", false, arm, counted(7)).draw(d);
            String said = KbsCliUiApplication.sweepVerdictOf(d, root, false, arm, counted(7));
            check(root + (arm == null ? " with no arm" : " asked by a " + arm.code())
                  + " is unjudged in both: " + said,
                  said.startsWith(unjudged)
                  && mark.standing() == VisibilityMark.Standing.NOT_JUDGED);
        }
    }
}
