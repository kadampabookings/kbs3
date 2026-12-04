package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.util.List;
import java.util.Set;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * What a finished sweep says, and therefore what colour the status bar is.
 *
 * <h3>Three states, and the two that are easy to get wrong</h3>
 *
 * <p>Red and green are both traps here, in opposite directions, and each has a case of its own below:
 *
 * <ul>
 *   <li><b>Red must not mean "there are findings."</b> There are 82 standing ones and they will still
 *       be there next week; a badge red on every run is a badge nobody reads, which is the failure
 *       {@code showSweepDeclaration}'s javadoc already names for the terminal.</li>
 *   <li><b>Green must not mean "no findings."</b> {@code Theme.successBackground} states it: the
 *       absence of red is also what a run that measured nothing looks like. A half nobody swept, a
 *       slot with no confirmed arm, a step that broke — each must keep the bar out of green.</li>
 * </ul>
 *
 * <p>The messages are built by the window's own {@code sweepVerdict} and then PUT ON THE REAL STATUS
 * LABEL, because the colour is chosen by {@code styleStatus} from the text's first character. A check
 * that only read the sentence would pass on a window whose badge never changed.
 *
 * @author Claude Code
 */
public final class SweepVerdictCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("SweepVerdictCheck", SweepVerdictCheck::checks);
    }

    private static KbsCliUiApplication app;
    private static Label status;

    private static final String TALLY = "137 answered, 0 refused, 0 absent from the database, 0 broke";

    /** A clean comparison: a census existed, nothing moved. */
    private static KbsCliUiApplication.DiffTally still() {
        return new KbsCliUiApplication.DiffTally(Set.of(), 0, true);
    }

    /** A complete run that judged everything and found nothing. */
    private static KbsCliUiApplication.DeclarationTally clean() {
        return new KbsCliUiApplication.DeclarationTally(Set.of(), 0, 0, List.of());
    }

    private static String say(KbsCliUiApplication.DiffTally moved,
                              KbsCliUiApplication.DeclarationTally judged, String refusal)
            throws Exception {
        String message = app.sweepVerdict(moved, judged, refusal, 137, TALLY);
        status.setText(message);
        return message;
    }

    private static boolean red() {
        return status.getStyle().contains(Theme.problemBackground());
    }

    private static boolean green() {
        return status.getStyle().contains(Theme.successBackground());
    }

    private static boolean plain() {
        return status.getStyle().isEmpty();
    }

    private static void checks() throws Exception {
        app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        status = (Label) WindowCheckSupport.field(app, "status");
        check("the window has a status label", status != null);
        if (status == null)
            return;

        section("Green: the run looked everywhere and found nothing");
        String said = say(still(), clean(), null);
        check("a complete, clean, compared run is green: " + said, green());
        check("and it says both halves of what it checked",
              said.contains("Nothing outside its audience") && said.contains("nothing moved"));
        check("and still carries the tally, which is what was measured",
              said.contains(TALLY));

        section("Green is refused to a run that did not look");
        // EACH OF THESE FOUND NOTHING. That is the point: the finding count is identical to the green
        // case above and the answer must not be.
        for (String why : List.of("the signed-out caller was not swept",
                                  "no arm was recorded for bo",
                                  "2 steps broke in this tool",
                                  "3 root(s) the declaration judges were neither answered nor refused")) {
            String message = say(still(),
                new KbsCliUiApplication.DeclarationTally(Set.of(), 0, 0, List.of(why)), null);
            check("no finding, but \"" + why + "\" keeps it out of green", !green());
            check("and the bar says so rather than going quiet: " + message,
                  message.contains("Not a clean run") && message.contains(why));
        }
        String first = say(new KbsCliUiApplication.DiffTally(Set.of(), 0, false), clean(), null);
        check("a FIRST census is not green either — nothing moved because nothing could have",
              !green());
        check("and it says which of the two it is: " + first,
              first.contains("first census") && !first.contains("nothing moved"));

        section("Plain: standing findings, unchanged — the state almost every run is in");
        String standing = say(still(),
            new KbsCliUiApplication.DeclarationTally(Set.of("sweep:Tag|bo"), 82, 0, List.of()), null);
        check("82 standing findings do NOT make the bar red: " + standing, !red());
        check("nor green, which would be the other way of hiding them", !green());
        check("so it is plain", plain());
        check("and the number is in the words, where it cannot be mistaken for an alarm",
              standing.contains("82 standing findings")
              && standing.contains("unchanged by this run"));

        section("Red: something to look at now");
        // A PAIR THAT BOTH OPENED AND IS A FINDING. Either alone is not it: a root that opened and is
        // declared public is a page starting to work, and a standing finding that did not move is the
        // plain case above.
        String opened = say(
            new KbsCliUiApplication.DiffTally(Set.of("sweep:Tag|bo"), 1, true),
            new KbsCliUiApplication.DeclarationTally(Set.of("sweep:Tag|bo"), 82, 0, List.of()), null);
        check("a finding that was refused last time and answers now is red: " + opened, red());
        // NAMED FIRST, not just named. The bar is one line and ellipsises; a message that reaches the
        // root's name only after a clause about what the declaration says is a message whose
        // actionable half is the half that gets cut.
        check("and the bar names the pair, so it can be looked at",
              opened.contains("sweep:Tag|bo"));
        check("and names it before anything else, because the line is clipped from the right",
              opened.indexOf("sweep:Tag|bo") < 20);

        String two = say(
            new KbsCliUiApplication.DiffTally(Set.of("sweep:Tag|bo", "sweep:Driver|fo"), 2, true),
            new KbsCliUiApplication.DeclarationTally(Set.of("sweep:Tag|bo", "sweep:Driver|fo"), 82, 0,
                                                     List.of()), null);
        check("two of them lead with the count and still list both: " + two,
              red() && two.contains("2 pairs are open to a caller outside their audience")
              && two.contains("sweep:Tag|bo") && two.contains("sweep:Driver|fo"));

        String openedButFine = say(
            new KbsCliUiApplication.DiffTally(Set.of("sweep:Book@nobody|nobody"), 1, true),
            new KbsCliUiApplication.DeclarationTally(Set.of("sweep:Tag|bo"), 82, 0, List.of()), null);
        check("a root that opened and is NOT a finding is not red — a public page that started"
              + " working is not a fault: " + openedButFine, !red());
        check("and the movement is still reported, in the singular it is",
              openedButFine.contains("1 pair moved — not into a finding."));

        String closed = say(new KbsCliUiApplication.DiffTally(Set.of(), 1, true), clean(), null);
        check("a root that CLOSED is reported and not red — the CLI exits 1 on it and the badge"
              + " deliberately does not: " + closed,
              !red() && closed.contains("1 pair moved — not into a finding."));

        String undeclared = say(still(),
            new KbsCliUiApplication.DeclarationTally(Set.of(), 0, 3, List.of()), null);
        check("a class with no row in the declaration is red, as `kbs sweep` exits 2 on it: "
              + undeclared, red());
        check("and it says what is missing rather than that something is wrong",
              undeclared.contains("NO ROW in the declaration"));

        WindowCheckSupport.set(app, "sweptBroke", 2);
        String broke = say(still(), clean(), null);
        check("a step that broke is red: the result cannot be trusted, whatever it found: " + broke,
              red());
        check("and it says the run is incomplete", broke.contains("incomplete"));
        WindowCheckSupport.set(app, "sweptBroke", 0);

        String stopped = say(still(), clean(), "the bus closed");
        check("a run that STOPPED is red", red());
        check("and says what is below is part of a run, not a result",
              stopped.contains("part of a run, not a result"));

        section("The order the reasons are tried in, when more than one is true");
        // A STOPPED RUN OUTRANKS EVERYTHING, because every other number below it was measured by a run
        // that did not finish. Checked explicitly: the obvious implementation tests the cheapest
        // condition first and would report "3 classes have no row" about a run that never got to them.
        String both = say(new KbsCliUiApplication.DiffTally(Set.of("sweep:Tag|bo"), 1, true),
            new KbsCliUiApplication.DeclarationTally(Set.of("sweep:Tag|bo"), 82, 3, List.of()),
            "the bus closed");
        check("a stopped run says it stopped, not what it half-found: " + both,
              both.contains("The run stopped"));
    }
}
