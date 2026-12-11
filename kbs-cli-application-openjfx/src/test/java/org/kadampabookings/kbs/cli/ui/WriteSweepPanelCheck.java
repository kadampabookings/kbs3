package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.writescope.WriteSweep;
import org.kadampabookings.kbs.cli.writescope.WriteVerdict;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The Sweep view's Write tab: the one button in this window that writes to every class in the model.
 *
 * <h3>What is worth asserting about a panel that writes</h3>
 *
 * <p>Not that it looks right. That it CANNOT START without the four things standing in front of it —
 * a host it may write to, a named caller holding a session, a confirmation naming the statement
 * count, and a demonstration that rollback still works. The first three are refusals this panel
 * computes before the button is live, so they can be asserted here. The fourth happens against a real
 * server and cannot be, which is why {@code RollbackProof} carries the precedents in its own comments
 * and why the run reports it as a finding either way.
 *
 * <p>And that an ALLOWED write is not reported as a pass. A sweep has no declared expectation —
 * that is what the shapes are for — so a green row here would be the tool inventing an opinion it
 * does not hold. Event and Organization are written by things that are supposed to write them.
 *
 * @author Claude Code
 */
public class WriteSweepPanelCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("WriteSweepPanelCheck", WriteSweepPanelCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Object held = WindowCheckSupport.field(app, "sweepTabs");
        check("the Sweep view is a tab pane, as the Scope view is", held instanceof TabPane);
        if (!(held instanceof TabPane tabs))
            return;
        check("with a Read tab and a Write tab: " + tabs.getTabs().size(), tabs.getTabs().size() == 2);
        Tab read = tabs.getTabs().get(0), write = tabs.getTabs().get(1);
        check("Read first", "Read".equals(read.getText()));
        check("Write second", "Write".equals(write.getText()));
        check("the read sweep is the Read tab's own panel",
              read.getContent() == WindowCheckSupport.field(app, "sweepPanel"));
        check("and the write sweep the Write tab's",
              write.getContent() == WindowCheckSupport.field(app, "writeSweepPanel"));

        section("The remembered panel name is the tab, as it is for Scope");
        check("Read carries 'sweep', the name older layouts already save",
              "sweep".equals(read.getUserData()));
        check("and Write its own 'write-sweep'", "write-sweep".equals(write.getUserData()));
        check("the title names the half: " + WindowCheckSupport.call(app, "titleOfPanel", "write-sweep"),
              "Write sweep".equals(WindowCheckSupport.call(app, "titleOfPanel", "write-sweep")));
        check("while the read half keeps the name it had",
              "Sweep".equals(WindowCheckSupport.call(app, "titleOfPanel", "sweep")));
        check("asking for either resolves to the one pane",
              WindowCheckSupport.call(app, "panelFor", "write-sweep") == tabs
              && WindowCheckSupport.call(app, "panelFor", "sweep") == tabs);

        section("Nothing can be sent until there is somebody to send it as");
        // The check runs with no session cache, so this is the state a first run really starts in.
        javafx.scene.control.Button run =
            (javafx.scene.control.Button) WindowCheckSupport.field(app, "writeSweepRun");
        javafx.scene.control.Label refusal =
            (javafx.scene.control.Label) WindowCheckSupport.field(app, "writeSweepRefusal");
        WindowCheckSupport.call(app, "syncWriteSweepPanel");
        check("the button is dead with no caller chosen", run.isDisable());
        check("and the panel says why rather than leaving a dead button unexplained: "
              + refusal.getText(), refusal.getText() != null && !refusal.getText().isBlank());

        section("Three hundred writes are attributed to ONE caller, so only one may be chosen");
        // The shapes offer "every signed-in caller" and send ten writes each. A sweep that accepted it
        // would measure the first of several while the picker named them all -- the disagreement this
        // window has already had once, at three hundred statements instead of ten.
        @SuppressWarnings("unchecked")
        javafx.scene.control.ComboBox<String> picker =
            (javafx.scene.control.ComboBox<String>) WindowCheckSupport.field(app, "writeSweepCaller");
        picker.getItems().setAll(KbsCliUiApplication.EVERY_CALLER, "fo");
        picker.getSelectionModel().select(KbsCliUiApplication.EVERY_CALLER);
        WindowCheckSupport.call(app, "syncWriteSweepPanel");
        check("every-caller is refused: " + refusal.getText(),
              refusal.getText() != null && refusal.getText().contains("single caller"));
        check("and the button stays dead", run.isDisable());
        picker.getSelectionModel().clearSelection();
        WindowCheckSupport.call(app, "syncWriteSweepPanel");

        section("The cost is on the panel, not only in the dialog");
        javafx.scene.control.Label plan =
            (javafx.scene.control.Label) WindowCheckSupport.field(app, "writeSweepPlan");
        String said = plan.getText();
        check("the plan is stated before anything runs: " + said,
              said != null && said.contains("steps") && said.contains("statements"));
        // Arithmetic over the model, so it can be checked against the model.
        java.util.Map<String, String> declined = new java.util.LinkedHashMap<>();
        Object steps = WindowCheckSupport.call(app, "writeSweepPlan", declined);
        @SuppressWarnings("unchecked")
        java.util.List<WriteSweep.Step> plannedSteps = (java.util.List<WriteSweep.Step>) steps;
        check("and it is the real plan — " + plannedSteps.size() + " steps", !plannedSteps.isEmpty());
        check("the statement count is two per step, the write and the companion meant to undo it",
              said.contains(String.valueOf(WriteSweep.statementCount(plannedSteps.size()))));
        check("the number on the panel is the number of steps planned",
              said.contains(String.valueOf(plannedSteps.size())));

        section("An allowed write is a reading, not a pass");
        // The whole difference between this and the shapes. A green row here would be an opinion the
        // sweep does not hold: nothing in it declares what this caller SHOULD be able to write.
        String allowed = KbsCliUiApplication.writeSweepVerdictOf(
            new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "it went through"));
        check("an allowed step says so and says it is not a verdict: " + allowed,
              allowed.contains("a reading, not a verdict"));
        check("and does not wear the success mark", !allowed.startsWith("✓"));
        String refused = KbsCliUiApplication.writeSweepVerdictOf(
            new WriteVerdict(WriteVerdict.Outcome.REFUSED, "no rule allows it"));
        check("a refusal is the ordinary answer and is marked as fine: " + refused,
              refused.startsWith("✓"));
        String committed = KbsCliUiApplication.writeSweepVerdictOf(
            new WriteVerdict(WriteVerdict.Outcome.COMMITTED, "the row is still there"));
        check("a COMMITTED step is an alarm: " + committed, committed.startsWith("✖"));
        check("and says the row is still there, which is the thing to go and look at",
              committed.contains("still there"));
        check("a step that was never asked is neither: "
              + KbsCliUiApplication.writeSweepVerdictOf(null),
              KbsCliUiApplication.writeSweepVerdictOf(null).startsWith("○")
              || KbsCliUiApplication.writeSweepVerdictOf(null).contains("not asked"));

        section("The grid's mark column is found by name, so reordering cannot lie");
        check("the verdict column is 'what it means', wherever it sits",
              KbsCliUiApplication.WRITE_SWEEP_COLUMNS[KbsCliUiApplication.WRITE_SWEEP_VERDICT_COLUMN]
                  .equals("what it means"));
        check("and the step's own name leads the row",
              "step".equals(KbsCliUiApplication.WRITE_SWEEP_COLUMNS[0]));
    }
}
