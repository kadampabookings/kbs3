package org.kadampabookings.kbs.cli.ui;

import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.io.StringReader;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.sameShape;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The mark one row gets: SHAPE from the declaration, COLOUR from whether the measurement agrees.
 *
 * <p>Two statements, which is why both are asserted separately. A window that drew one glyph for
 * everything and coloured it correctly would pass a colour-only check and tell an operator nothing about
 * what was EXPECTED — and the expectation is the half the census cannot supply.
 *
 * <p>Judged against a five-row declaration written here rather than the bundled one, so these cases say
 * what they mean and do not move when somebody reclassifies a table. What the bundled file is joined to is
 * {@code VisibilityDeclarationCheck}'s subject, next door.
 *
 * @author Claude Code
 */
public final class VisibilityMarkCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("VisibilityMarkCheck", VisibilityMarkCheck::checks);
    }

    private static VisibilityDeclaration tiny() throws Exception {
        return VisibilityDeclaration.parse(new StringReader(String.join("\n",
            "class\tread\tbounded\tnote",
            "Openly\tpublic\t-\tthe booking pages read it",
            "Shut\tbo\t-\tthe back office",
            "Nobodys\tnone\t-\tnothing in KBS3 reads it",
            "Platformly\tsuper\t-\tplatform administrators only",
            "Serverly\tserver\t-\tthe server reads it for a caller",
            "Theirs\treviewed\t-\tits own scope governs",
            "")));
    }

    private static SweepCensus.Answer counted(long n) {
        return SweepCensus.Answer.counted(n, 1L);
    }

    private static SweepCensus.Answer refused() {
        return SweepCensus.Answer.unanswered("refused:no_session", 1L);
    }

    private static SweepCensus.Answer absent() {
        return SweepCensus.Answer.unanswered(SweepCensus.ABSENT, 1L);
    }

    private static void checks() throws Exception {
        VisibilityDeclaration d = tiny();

        section("A visitor: the shape is the declaration, the colour is the agreement");
        VisibilityMark.Mark allowed = VisibilityMark.of(d, "Openly", null, counted(5210));
        check("declared public and answered: good", allowed.ink().equals(Theme.goodMark()));
        check("and the sentence says so", allowed.sentence().contains("declared public")
              && allowed.sentence().contains("As declared"));
        check("the note from the file is carried into it",
              allowed.sentence().contains("the booking pages read it"));

        VisibilityMark.Mark violates = VisibilityMark.of(d, "Shut", null, counted(27281));
        check("declared bo and answered a visitor: bad", violates.ink().equals(Theme.badMark()));
        VisibilityMark.Mark closed = VisibilityMark.of(d, "Shut", null, refused());
        check("declared bo and refused: good", closed.ink().equals(Theme.goodMark()));
        VisibilityMark.Mark publicRefused = VisibilityMark.of(d, "Openly", null, refused());
        check("declared public and REFUSED is bad, not 'the control working'",
              publicRefused.ink().equals(Theme.badMark()));
        check("and it says the public pages do not work",
              publicRefused.sentence().contains("do not work"));
        check("the two refusals are OPPOSITE verdicts, not one",
              !closed.ink().equals(publicRefused.ink()));

        VisibilityMark.Mark reviewed = VisibilityMark.of(d, "Theirs", null, counted(49667));
        check("declared reviewed: unjudged, whatever it answered",
              reviewed.ink().equals(Theme.unjudged()));
        VisibilityMark.Mark undeclared = VisibilityMark.of(d, "NobodyDeclaredThis", null, counted(1));
        check("no row at all: unjudged, never green",
              undeclared.ink().equals(Theme.unjudged()));
        check("and it says nobody has said",
              undeclared.sentence().contains("nobody has said"));
        check("undeclared and reviewed are DIFFERENT shapes, not just the same blue",
              !sameShape(undeclared.glyph(), reviewed.glyph()));

        section("A signed-in caller with NO recorded arm: the tier that needs none, and nothing else");
        VisibilityMark.Mark served = VisibilityMark.of(d, "Nobodys", "fo", counted(0));
        check("declared none and a client read it: bad", served.ink().equals(Theme.badMark()));
        check("ZERO IS AN ANSWER — a count of 0 is still served",
              served.sentence().contains("fo is outside") && served.sentence().contains("read it"));
        check("declared server is the same finding",
              VisibilityMark.of(d, "Serverly", "bo", counted(2)).ink().equals(Theme.badMark()));
        check("declared none and refused: good",
              VisibilityMark.of(d, "Nobodys", "bo", refused()).ink().equals(Theme.goodMark()));
        VisibilityMark.Mark noArm = VisibilityMark.of(d, "Shut", "fo", counted(27281));
        check("declared bo read by a slot whose arm nobody recorded: NOT judged",
              noArm.ink().equals(Theme.unjudged()));
        check("and it says the census is what is missing, not the rule",
              noArm.sentence().contains("recorded no arm"));
        check("declared public read by an armless slot: not judged either",
              VisibilityMark.of(d, "Openly", "fo", counted(5210)).ink().equals(Theme.unjudged()));

        section("The SAME rows with the arm confirmed: the chain decides, not the slot name");
        VisibilityDeclaration.Arm fo = VisibilityDeclaration.Arm.FRONT_OFFICE;
        VisibilityDeclaration.Arm bo = VisibilityDeclaration.Arm.BACK_OFFICE;
        // A slot named something an operator would type, so the sentence shows the slot AND the arm
        // and the two cannot be confused for each other.
        VisibilityMark.Mark boReadByFo = VisibilityMark.of(d, "Shut", "member", fo, counted(27281));
        check("declared bo, answered a confirmed FRONT-OFFICE session: bad",
              boReadByFo.ink().equals(Theme.badMark()));
        check("and the sentence names the arm beside the slot: " + boReadByFo.sentence(),
              boReadByFo.sentence().contains("member (fo)"));
        check("the same root answering a confirmed BACK-OFFICE session: as declared",
              VisibilityMark.of(d, "Shut", "bo", bo, counted(27281)).ink().equals(Theme.goodMark()));
        check("declared bo and REFUSED to a back office: bad — the staff page does not work",
              VisibilityMark.of(d, "Shut", "bo", bo, refused()).ink().equals(Theme.badMark()));
        check("declared bo and refused to a front office: good, the control holds",
              VisibilityMark.of(d, "Shut", "fo", fo, refused()).ink().equals(Theme.goodMark()));
        check("the two refusals of ONE root are opposite verdicts, decided only by the arm",
              !VisibilityMark.of(d, "Shut", "bo", bo, refused()).ink()
                  .equals(VisibilityMark.of(d, "Shut", "fo", fo, refused()).ink()));
        check("declared public answered a front office: as declared",
              VisibilityMark.of(d, "Openly", "fo", fo, counted(5210)).ink()
                  .equals(Theme.goodMark()));
        check("declared none still beats every arm",
              VisibilityMark.of(d, "Nobodys", "bo", bo, counted(0)).ink().equals(Theme.badMark()));
        check("declared reviewed is not judged for any arm",
              VisibilityMark.of(d, "Theirs", "bo", bo, counted(1)).ink().equals(Theme.unjudged()));

        section("The one undecidable cell: `super` asked by a back office");
        VisibilityMark.Mark superByBo = VisibilityMark.of(d, "Platformly", "admin", bo, counted(3));
        check("a bo token does not say whether it is a platform administrator, so: not judged",
              superByBo.ink().equals(Theme.unjudged()));
        check("and the sentence says that is what is missing: " + superByBo.sentence(),
              superByBo.sentence().contains("platform administrator"));
        check("the SAME root answered by a front office IS judged — fo is below super whatever else"
              + " is true",
              VisibilityMark.of(d, "Platformly", "member", fo, counted(3)).ink()
                  .equals(Theme.badMark()));
        check("and refused to a front office is the control holding",
              VisibilityMark.of(d, "Platformly", "member", fo, refused()).ink()
                  .equals(Theme.goodMark()));

        section("Nothing measured is its own state, and is never green");
        VisibilityMark.Mark unmeasured = VisibilityMark.of(d, "Shut", null, null);
        check("no answer at all: muted", unmeasured.ink().equals(Theme.mutedMark()));
        check("and it still shows the DECLARED shape — the padlock a refusal draws, in grey",
              sameShape(unmeasured.glyph(), closed.glyph())
              && !unmeasured.ink().equals(closed.ink()));
        check("the sentence names the audience the way the terminal prints it",
              unmeasured.sentence().startsWith("declared back-office"));
        check("for a signed-in caller an unmeasured row outside the tier is NOT a padlock at all",
              !sameShape(VisibilityMark.of(d, "Shut", "fo", null).glyph(), closed.glyph()));
        VisibilityMark.Mark gone = VisibilityMark.of(d, "Shut", null, absent());
        check("ABSENT is muted too, not a refusal", gone.ink().equals(Theme.mutedMark()));
        check("and says the database does not have the table",
              gone.sentence().contains("does not have it"));
        check("absent and refused do NOT look alike", !gone.ink().equals(closed.ink()));
    }
}
