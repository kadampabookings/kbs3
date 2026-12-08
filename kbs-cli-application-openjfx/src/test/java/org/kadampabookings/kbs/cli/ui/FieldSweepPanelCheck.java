package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import org.kadampabookings.kbs.cli.readscope.FieldCensus;
import org.kadampabookings.kbs.cli.readscope.FieldSweep;
import org.kadampabookings.kbs.cli.readscope.FieldSweepRunner;

import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The second Run button, and the one Record button that must not write a run into the wrong census.
 *
 * <h3>What is actually dangerous here</h3>
 *
 * <p>Two sweeps now share one panel, one progress bar and one Record button, and they write DIFFERENT
 * files: the classes sweep records counts per root, the fields sweep records refused columns per class.
 * A Record button that worked out which to write by looking at whichever set of answers was non-empty
 * would, after a fields run, write the PREVIOUS classes run into the entity census under today's date —
 * a measurement filed under a time it was not taken, in the one kind of file whose whole value is that
 * the dates are true. So the panel carries a flag set when a run STARTS, and these are the assertions
 * that it is set where it has to be and nowhere else.
 *
 * <p>The second half is the one a reviewer would not think to ask for: a fields run that cannot START
 * must leave everything alone. It bails on a missing server or an unloaded model, and if it had already
 * cleared the flag and disabled Record by then, pressing it would have thrown away a finished classes
 * run that was still on screen and still recordable.
 *
 * @author Claude Code
 */
public final class FieldSweepPanelCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("FieldSweepPanelCheck", FieldSweepPanelCheck::checks);
    }

    private static FieldSweep.Column column(String entity, String field, String table, String col) {
        return new FieldSweep.Column(entity, field, table, col);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Button classes = (Button) field(app, "sweepRun");
        Button fields = (Button) field(app, "fieldsRun");
        Button record = (Button) field(app, "sweepRecord");
        CheckBox staffOnly = (CheckBox) field(app, "fieldsStaffOnly");

        section("Two runs, named for what each one asks about");
        check("the classes button says so — " + classes.getText(),
              "Run classes sweep".equals(classes.getText()));
        check("and the fields one — " + fields.getText(),
              "Run fields sweep".equals(fields.getText()));
        Pane actions = (Pane) classes.getParent();
        check("they sit side by side, classes first", actions == fields.getParent()
              && actions.getChildren().indexOf(classes) < actions.getChildren().indexOf(fields));
        check("with ONE Record button after them, not one each — two buttons whose difference is"
              + " which file they write would be a row of controls where the dangerous one is told"
              + " apart by its label",
              actions == record.getParent()
              && actions.getChildren().indexOf(fields) < actions.getChildren().indexOf(record)
              && actions.getChildren().stream().filter(Button.class::isInstance).count() == 3);

        section("The staff-only box is OFF, because ticking it costs something on production");
        check("unticked when the window opens", !staffOnly.isSelected());
        check("and its hover says what it would cost there",
              staffOnly.getTooltip() != null
              && staffOnly.getTooltip().getText().contains("production")
              && staffOnly.getTooltip().getText().contains("WATCHED"));
        check("the label says it too, for somebody who never hovers",
              staffOnly.getText().contains("not on production"));

        section("Neither run starts while the other is going");
        WindowCheckSupport.set(app, "sweepRunning", true);
        invoke(app, "syncSweep");
        check("the classes button is disabled", classes.isDisable());
        check("and so is the fields one — a second button left live under the reason the first was"
              + " disabled is the one-run-at-a-time mutex reopened in the UI",
              fields.isDisable());
        WindowCheckSupport.set(app, "sweepRunning", false);
        invoke(app, "syncSweep");

        section("A run that cannot START changes nothing");
        // It bails on a missing server, which is the state a freshly opened window is in. If the flag
        // and the Record button had already been thrown away by then, pressing Record would have lost
        // a finished classes run that was still on screen.
        Object before = field(app, "lastRun");
        check("nothing has run yet, so the flag says so — " + before, "NONE".equals(String.valueOf(before)));
        record.setDisable(false);
        invoke(app, "runFieldSweep");
        check("the flag is still NONE after a run that could not start",
              "NONE".equals(String.valueOf(field(app, "lastRun"))));
        check("and Record was not disarmed under a result that is still showing", !record.isDisable());

        section("What one measured column says, and the one case that is not a verdict");
        FieldSweep.Column password =
            column("FrontendAccount", "password", "frontend_account", "password");
        FieldSweep.Column comment = column("Document", "comment", "document", "comment");
        FieldSweep.Column ref = column("Document", "ref", "document", "ref");
        String refusedAsDeclared = KbsCliUiApplication.fieldVerdictOf(new FieldSweepRunner.Measured(
            password, "fo", FieldSweep.Expectation.SHUT, FieldSweep.Answer.REFUSED, null, null));
        check("a deny that held reads as agreement: " + refusedAsDeclared,
              refusedAsDeclared.startsWith("✓"));
        String read = KbsCliUiApplication.fieldVerdictOf(new FieldSweepRunner.Measured(
            password, "fo", FieldSweep.Expectation.SHUT, FieldSweep.Answer.SERVED,
            "FrontendAccount.password was READ", null));
        check("a deny that did not hold is a finding", read.startsWith("✖"));
        String open = KbsCliUiApplication.fieldVerdictOf(new FieldSweepRunner.Measured(
            ref, "fo", FieldSweep.Expectation.OPEN, FieldSweep.Answer.SERVED, null, null));
        check("a column nothing names, read, is agreement", open.startsWith("✓"));
        String broke = KbsCliUiApplication.fieldVerdictOf(new FieldSweepRunner.Measured(
            password, "fo", FieldSweep.Expectation.SHUT, FieldSweep.Answer.BROKE, null, null));
        check("a statement that did not run is judged NEITHER way — a tick there would be a rule"
              + " reported as holding over a read that never happened",
              broke.startsWith("?"));

        section("A staff-only column is a reading of the server, not a verdict on it");
        // Its rule is enforced on staging and only watched on production, so both answers are right
        // somewhere. A tick or a cross would be this panel judging which server you ought to be on.
        String enforced = KbsCliUiApplication.fieldVerdictOf(new FieldSweepRunner.Measured(
            comment, "fo", FieldSweep.Expectation.EITHER, FieldSweep.Answer.REFUSED, null, null));
        String watched = KbsCliUiApplication.fieldVerdictOf(new FieldSweepRunner.Measured(
            comment, "fo", FieldSweep.Expectation.EITHER, FieldSweep.Answer.SERVED, null, null));
        check("refused reads as a server that enforces: " + enforced,
              enforced.startsWith("?") && enforced.contains("enforces"));
        check("served reads as one that only watches: " + watched,
              watched.startsWith("?") && watched.contains("WATCHES"));

        section("And what the whole run amounts to");
        FieldSweepRunner.Result clean = new FieldSweepRunner.Result(
            List.of(new FieldSweepRunner.Measured(ref, "fo", FieldSweep.Expectation.OPEN,
                                                  FieldSweep.Answer.SERVED, null, null)),
            Map.of(FieldCensus.keyFor("Document", "fo"),
                   new FieldCensus.Recorded(1, java.util.Set.of(), 1L)),
            Map.of("fo", false), 1, 0, 0, List.of(), 10);
        check("a clean run is green: " + app.fieldVerdict(clean, null),
              app.fieldVerdict(clean, null).startsWith("✓"));
        FieldSweepRunner.Result withFinding = new FieldSweepRunner.Result(
            List.of(new FieldSweepRunner.Measured(password, "fo", FieldSweep.Expectation.SHUT,
                                                  FieldSweep.Answer.SERVED, "it was read", null)),
            Map.of(), Map.of("fo", false), 1, 0, 0, List.of(), 10);
        check("a finding is red, and names the column on the line rather than only in a hover",
              app.fieldVerdict(withFinding, null).startsWith("✖")
              && app.fieldVerdict(withFinding, null).contains("FrontendAccount.password"));
        FieldSweepRunner.Result brokeRun = new FieldSweepRunner.Result(
            List.of(), Map.of(), Map.of(), 1, 0, 1, List.of(), 10);
        check("a run with a broken statement is red and says the run is incomplete",
              app.fieldVerdict(brokeRun, null).startsWith("✖")
              && app.fieldVerdict(brokeRun, null).contains("incomplete"));
        check("and a run that stopped is red whatever it had measured — what is below it is part of"
              + " a run, not a result",
              app.fieldVerdict(clean, "the bus went away").startsWith("✖"));

        section("A column the database lacks is a finding about the MODEL, not a broken tool");
        // They are reported differently and they exit differently, and folding them would file a real
        // finding under "something went wrong with the tool, try again". The first staging run found
        // four: Item.package, News.teacher, News.teachingTopic and Organization.termsUrlLabel.
        FieldSweepRunner.Measured absent = new FieldSweepRunner.Measured(
            column("Item", "package", "item", "package"), "nobody", FieldSweep.Expectation.OPEN,
            FieldSweep.Answer.BROKE, null,
            "Server error: ERROR: column t1.package does not exist (42703)");
        FieldSweepRunner.Measured toolBroke = new FieldSweepRunner.Measured(
            ref, "nobody", FieldSweep.Expectation.OPEN, FieldSweep.Answer.BROKE, null,
            "Bus closed, reason = {code:1006}");
        // `broke` carries the TOOL's failures only, counted as each statement is judged. Two
        // statements failed here and one of them was an answer about the model, so broke is 1.
        FieldSweepRunner.Result mixed = new FieldSweepRunner.Result(
            List.of(absent, toolBroke), Map.of(), Map.of(), 2, 0, 1, List.of(), 10);
        check("the absent one is counted as such", mixed.absentFromDatabase().size() == 1);
        check("and the other as this tool breaking", mixed.brokeInTheTool() == 1);
        check("the verdict names the model, and the column, rather than blaming the tool",
              app.fieldVerdict(mixed, null).contains("Item.package"));
        check("and says any DQL naming it fails at Postgres",
              app.fieldVerdict(mixed, null).contains("fails at Postgres"));

        // A STATEMENT AND A COLUMN ARE NOT THE SAME UNIT, which is what the first version got wrong.
        // A missing RELATION names no column, so every column of that one statement is marked absent
        // -- three here. Working the tool's failures out by subtracting absent COLUMNS from broken
        // STATEMENTS gave 1 - 3, clamped to 0, and the real failure in the same run disappeared: the
        // window went green, --record wrote a census with a hole in it, and the CLI exited 1 for the
        // absent columns rather than 2 for a run that did not finish.
        FieldSweepRunner.Measured[] lost = new FieldSweepRunner.Measured[3];
        for (int i = 0; i < lost.length; i++)
            lost[i] = new FieldSweepRunner.Measured(
                column("Food", "name" + i, "food", "name" + i), "nobody",
                FieldSweep.Expectation.OPEN, FieldSweep.Answer.BROKE, null,
                "Server error: ERROR: relation \"food\" does not exist (42P01)");
        FieldSweepRunner.Result lostRelation = new FieldSweepRunner.Result(
            List.of(lost[0], lost[1], lost[2], toolBroke), Map.of(), Map.of(), 2, 0, 1, List.of(), 10);
        check("one missing relation marks every column of its statement absent — "
              + lostRelation.absentFromDatabase().size(),
              lostRelation.absentFromDatabase().size() == 3);
        check("and the tool's own failure in the same run is still counted, not cancelled out",
              lostRelation.brokeInTheTool() == 1);
        check("so the verdict names the absent columns AND says the run did not finish — a break"
              + " that loses to a finding is a break the operator never hears about",
              app.fieldVerdict(lostRelation, null).startsWith("✖")
              && app.fieldVerdict(lostRelation, null).contains("Food.name0")
              && app.fieldVerdict(lostRelation, null).contains("incomplete"));
        FieldSweepRunner.Result findingAndBroke = new FieldSweepRunner.Result(
            List.of(new FieldSweepRunner.Measured(password, "fo", FieldSweep.Expectation.SHUT,
                                                  FieldSweep.Answer.SERVED, "read by a caller", null),
                    toolBroke),
            Map.of(), Map.of(), 2, 0, 1, List.of(), 10);
        check("and the same holds when it is a finding the break sits behind",
              app.fieldVerdict(findingAndBroke, null).contains("FrontendAccount.password")
              && app.fieldVerdict(findingAndBroke, null).contains("incomplete"));
    }

    /** A private no-argument method of the window, because what is checked is what pressing does. */
    private static void invoke(Object on, String name) throws Exception {
        java.lang.reflect.Method method = on.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(on);
    }

    private FieldSweepPanelCheck() {
    }
}
