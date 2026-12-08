package org.kadampabookings.kbs.cli.ui;

import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.io.StringReader;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.sameShape;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The mark one row gets: the PICTURE says what the caller can read, the STANDING says whether that is
 * what was declared.
 *
 * <p>Two statements, which is why both are asserted separately — and why this file changed shape on
 * 2026-12-08, when the colour stopped carrying the agreement and the row's background took it over.
 * Every case below therefore asserts the pair: a shut padlock that is the control working and a shut
 * padlock that is a page that cannot read are now the SAME red, and only the standing tells them apart.
 * A check that still compared inks would have passed both ways round.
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

        section("A visitor: the picture is open or shut, the standing is the agreement");
        VisibilityMark.Mark allowed = VisibilityMark.of(d, "Openly", null, counted(5210));
        check("declared public and answered: an OPEN padlock, as declared",
              allowed.ink().equals(Theme.openMark()) && !allowed.disagrees());
        check("and the sentence says so", allowed.sentence().contains("declared public")
              && allowed.sentence().contains("As declared"));
        check("the note from the file is carried into it",
              allowed.sentence().contains("the booking pages read it"));

        VisibilityMark.Mark violates = VisibilityMark.of(d, "Shut", null, counted(27281));
        check("declared bo and answered a visitor: open, and NOT as declared",
              violates.ink().equals(Theme.openMark()) && violates.disagrees());
        check("so the colour says the same thing for both — it is the standing that differs",
              violates.ink().equals(allowed.ink()) && violates.disagrees() != allowed.disagrees());
        VisibilityMark.Mark closed = VisibilityMark.of(d, "Shut", null, refused());
        check("declared bo and refused: a SHUT padlock, as declared",
              closed.ink().equals(Theme.shutMark()) && !closed.disagrees());
        VisibilityMark.Mark publicRefused = VisibilityMark.of(d, "Openly", null, refused());
        check("declared public and REFUSED is a finding, not 'the control working'",
              publicRefused.disagrees());
        check("and it says the public pages do not work",
              publicRefused.sentence().contains("do not work"));
        check("the two refusals are OPPOSITE verdicts, and now wear the same red: only the standing"
              + " tells them apart, which is what the row's background draws",
              closed.ink().equals(publicRefused.ink())
              && closed.disagrees() != publicRefused.disagrees());
        check("open and shut are different colours AND different shapes, so neither is carried by"
              + " colour alone",
              !allowed.ink().equals(closed.ink())
              && !sameShape(allowed.glyph(), closed.glyph()));

        VisibilityMark.Mark reviewed = VisibilityMark.of(d, "Theirs", null, counted(49667));
        check("declared reviewed: unjudged, whatever it answered",
              reviewed.ink().equals(Theme.unjudged())
              && reviewed.standing() == VisibilityMark.Standing.NOT_JUDGED);
        VisibilityMark.Mark undeclared = VisibilityMark.of(d, "NobodyDeclaredThis", null, counted(1));
        check("no row at all: unjudged, never green",
              undeclared.ink().equals(Theme.unjudged()) && !undeclared.disagrees());
        check("and it says nobody has said",
              undeclared.sentence().contains("nobody has said"));
        check("undeclared and reviewed are DIFFERENT shapes, not just the same blue",
              !sameShape(undeclared.glyph(), reviewed.glyph()));

        section("A signed-in caller with NO recorded arm: the tier that needs none, and nothing else");
        VisibilityMark.Mark served = VisibilityMark.of(d, "Nobodys", "fo", counted(0));
        check("declared none and a client read it: open, and a finding",
              served.ink().equals(Theme.openMark()) && served.disagrees());
        check("ZERO IS AN ANSWER — a count of 0 is still served",
              served.sentence().contains("fo is outside") && served.sentence().contains("read it"));
        check("declared server is the same finding",
              VisibilityMark.of(d, "Serverly", "bo", counted(2)).disagrees());
        check("declared none and refused: shut, as declared",
              VisibilityMark.of(d, "Nobodys", "bo", refused()).ink().equals(Theme.shutMark())
              && !VisibilityMark.of(d, "Nobodys", "bo", refused()).disagrees());
        VisibilityMark.Mark noArm = VisibilityMark.of(d, "Shut", "fo", counted(27281));
        check("declared bo read by a slot whose arm nobody recorded: NOT judged",
              noArm.ink().equals(Theme.unjudged())
              && noArm.standing() == VisibilityMark.Standing.NOT_JUDGED);
        check("and it says the census is what is missing, not the rule",
              noArm.sentence().contains("recorded no arm"));
        check("declared public read by an armless slot: not judged either, so no red row",
              VisibilityMark.of(d, "Openly", "fo", counted(5210)).ink().equals(Theme.unjudged())
              && !VisibilityMark.of(d, "Openly", "fo", counted(5210)).disagrees());

        section("The SAME rows with the arm confirmed: the chain decides, not the slot name");
        VisibilityDeclaration.Arm fo = VisibilityDeclaration.Arm.FRONT_OFFICE;
        VisibilityDeclaration.Arm bo = VisibilityDeclaration.Arm.BACK_OFFICE;
        // A slot named something an operator would type, so the sentence shows the slot AND the arm
        // and the two cannot be confused for each other.
        VisibilityMark.Mark boReadByFo = VisibilityMark.of(d, "Shut", "member", fo, counted(27281));
        check("declared bo, answered a confirmed FRONT-OFFICE session: a finding",
              boReadByFo.disagrees() && boReadByFo.ink().equals(Theme.openMark()));
        check("and the sentence names the arm beside the slot: " + boReadByFo.sentence(),
              boReadByFo.sentence().contains("member (fo)"));
        check("the same root answering a confirmed BACK-OFFICE session: open, as declared",
              VisibilityMark.of(d, "Shut", "bo", bo, counted(27281)).ink().equals(Theme.openMark())
              && !VisibilityMark.of(d, "Shut", "bo", bo, counted(27281)).disagrees());
        check("declared bo and REFUSED to a back office: a finding — the staff page does not work",
              VisibilityMark.of(d, "Shut", "bo", bo, refused()).disagrees());
        check("declared bo and refused to a front office: as declared, the control holds",
              !VisibilityMark.of(d, "Shut", "fo", fo, refused()).disagrees());
        check("the two refusals of ONE root are opposite verdicts, decided only by the arm",
              VisibilityMark.of(d, "Shut", "bo", bo, refused()).disagrees()
              != VisibilityMark.of(d, "Shut", "fo", fo, refused()).disagrees());
        check("and both are drawn SHUT, because both were refused — which is what the padlock is"
              + " about now",
              VisibilityMark.of(d, "Shut", "bo", bo, refused()).ink().equals(Theme.shutMark())
              && VisibilityMark.of(d, "Shut", "fo", fo, refused()).ink().equals(Theme.shutMark()));
        check("declared public answered a front office: as declared",
              !VisibilityMark.of(d, "Openly", "fo", fo, counted(5210)).disagrees());
        check("declared none still beats every arm",
              VisibilityMark.of(d, "Nobodys", "bo", bo, counted(0)).disagrees());
        check("declared reviewed is not judged for any arm",
              VisibilityMark.of(d, "Theirs", "bo", bo, counted(1)).ink().equals(Theme.unjudged()));

        section("The one undecidable cell: `super` asked by a back office");
        VisibilityMark.Mark superByBo = VisibilityMark.of(d, "Platformly", "admin", bo, counted(3));
        check("a bo token does not say whether it is a platform administrator, so: not judged",
              superByBo.ink().equals(Theme.unjudged()) && !superByBo.disagrees());
        check("and the sentence says that is what is missing: " + superByBo.sentence(),
              superByBo.sentence().contains("platform administrator"));
        check("the SAME root answered by a front office IS judged — fo is below super whatever else"
              + " is true",
              VisibilityMark.of(d, "Platformly", "member", fo, counted(3)).disagrees());
        check("and refused to a front office is the control holding",
              !VisibilityMark.of(d, "Platformly", "member", fo, refused()).disagrees());

        section("Nothing measured is its own state, and is never green");
        VisibilityMark.Mark unmeasured = VisibilityMark.of(d, "Shut", null, null);
        check("no answer at all: muted, and nothing to disagree with",
              unmeasured.ink().equals(Theme.mutedMark()) && !unmeasured.disagrees());
        check("and it still shows the DECLARED shape — the padlock a refusal draws, in grey",
              sameShape(unmeasured.glyph(), closed.glyph())
              && !unmeasured.ink().equals(closed.ink()));
        check("the sentence names the audience the way the terminal prints it",
              unmeasured.sentence().startsWith("declared back-office"));
        check("for a signed-in caller an unmeasured row outside the tier is NOT a padlock at all",
              !sameShape(VisibilityMark.of(d, "Shut", "fo", null).glyph(), closed.glyph()));
        VisibilityMark.Mark gone = VisibilityMark.of(d, "Shut", null, absent());
        check("ABSENT is muted too, not a refusal",
              gone.ink().equals(Theme.mutedMark()) && !gone.disagrees());
        check("and says the database does not have the table",
              gone.sentence().contains("does not have it"));
        check("absent and refused do NOT look alike", !gone.ink().equals(closed.ink()));
        check("and a grey padlock is never red: a root nobody has swept is not a refusal, however"
              + " shut the declaration expects it to be",
              !unmeasured.ink().equals(Theme.shutMark()));
    }
}
