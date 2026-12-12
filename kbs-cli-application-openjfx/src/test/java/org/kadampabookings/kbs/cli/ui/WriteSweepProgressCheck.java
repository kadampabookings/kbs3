package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The write sweep's progress bar, held to what the read sweep's bar had to learn.
 *
 * <h3>Why this is not the same check twice</h3>
 *
 * <p>The read sweep's bar is next door, with its own check. This one exists because the lessons are
 * in the OTHER panel's source, and a second bar written from memory is exactly how one of them gets
 * left out. Each assertion below is a thing that went wrong once:
 *
 * <ul>
 * <li><b>Laid out at zero height.</b> A VBox short of room shrinks its children towards their
 *     minimum, and a Control's minimum height is zero -- so the bar was present, visible, managed,
 *     and drawing nothing at 324 x 0. Every structural assertion passed; a screenshot caught it.
 *     Hence the MEASURED height below, not just the attribute.</li>
 * <li><b>Left full at the end.</b> A bar sitting at 100% cannot be told from a run still going that
 *     happens to be nearly done.</li>
 * <li><b>Hidden but managed</b>, holding a blank strip open under the button for the life of the
 *     window.</li>
 * </ul>
 *
 * @author Claude Code
 */
public class WriteSweepProgressCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("WriteSweepProgressCheck", WriteSweepProgressCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        ProgressBar bar = (ProgressBar) field(app, "writeSweepBar");
        Label progress = (Label) field(app, "writeSweepProgress");

        section("At rest the panel carries no bar at all");
        check("the window built one", bar != null);
        if (bar == null)
            return;
        check("it is not visible", !bar.isVisible());
        check("and UNMANAGED, so it holds no height open under the Run button",
              !bar.isManaged());

        section("Determinate, because the panel has already said how many steps");
        // The plan is arithmetic over the model and is on screen before anybody presses anything: "307
        // steps over 109 classes". An indeterminate bar (-1) would throw that number away.
        check("the bar reports a fraction rather than indeterminate: " + bar.getProgress(),
              bar.getProgress() >= 0);
        check("and it starts empty rather than part-way through", bar.getProgress() == 0);

        section("Where it sits: under the button that starts it, above the line that counts");
        Pane panel = (Pane) bar.getParent();
        check("the bar and the progress line share a parent", panel == progress.getParent());
        int barAt = panel.getChildren().indexOf(bar);
        int lineAt = panel.getChildren().indexOf(progress);
        check("the bar comes first: " + barAt + " before " + lineAt, barAt >= 0 && barAt < lineAt);
        check("and they are adjacent, so the sentence qualifies the picture",
              lineAt - barAt == 1);

        section("It is as wide as the panel, and taller than nothing");
        check("full width, since the proportion is the whole value of it",
              bar.getMaxWidth() == Double.MAX_VALUE);
        call(app, "showWriteSweepBar", true);
        panel.applyCss();
        panel.layout();
        // THE ASSERTION THAT WOULD HAVE CAUGHT IT. Measured after a layout pass, not read off a field:
        // minHeight is the fix, but height is the symptom, and a future change that drops the fix would
        // leave every attribute looking right.
        check("laid out, it has a real height: " + bar.getHeight() + "px",
              bar.getHeight() > 1);
        check("and a real width: " + bar.getWidth() + "px", bar.getWidth() > 50);

        section("Showing it, and taking it away");
        check("shown, it is visible and managed", bar.isVisible() && bar.isManaged());
        bar.setProgress(0.7);
        call(app, "showWriteSweepBar", false);
        check("taken away, it is invisible", !bar.isVisible());
        check("and unmanaged, so the panel closes up behind it", !bar.isManaged());
        // Deliberately NOT reset to zero here: the next run sets it to 0 before showing the bar, and a
        // reset in the hiding would be a second place that has to agree with the first.
        check("the run that follows is what resets it, not the hiding", bar.getProgress() == 0.7);
    }
}
