package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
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
        Button both = (Button) field(app, "sweepBoth");
        Button record = (Button) field(app, "sweepRecord");
        CheckBox staffOnly = (CheckBox) field(app, "fieldsStaffOnly");

        section("Two sweeps, named for what each asks about, and a button for both");
        check("the classes button says so — " + classes.getText(),
              "Run classes sweep".equals(classes.getText()));
        check("and the fields one — " + fields.getText(),
              "Run fields sweep".equals(fields.getText()));
        check("and the third does not name a third sweep, because there is not one — " + both.getText(),
              "Run both".equals(both.getText()));
        check("whose hover says it runs them one after the other, which is the mutex and not a"
              + " preference: two legs on one connection could answer a count as the other's caller",
              both.getTooltip() != null
              && both.getTooltip().getText().contains("one after the")
              && both.getTooltip().getText().contains("never at once"));
        Pane actions = (Pane) classes.getParent();
        check("they sit side by side, classes first", actions == fields.getParent()
              && actions.getChildren().indexOf(classes) < actions.getChildren().indexOf(fields));
        check("with ONE Record button LAST, not one each — two buttons whose difference is"
              + " which file they write would be a row of controls where the dangerous one is told"
              + " apart by its label",
              actions == record.getParent()
              && actions == both.getParent()
              && actions.getChildren().indexOf(fields) < actions.getChildren().indexOf(both)
              && actions.getChildren().indexOf(both) < actions.getChildren().indexOf(record)
              && actions.getChildren().stream().filter(Button.class::isInstance).count() == 4);
        // AND THEY FIT, which is a separate question from whether they are there — the row held three
        // and now holds four, in a panel that is one pane of a split. A fourth button that pushed
        // Record off the end, or made the row wrap, would move the one control that writes a file to
        // somewhere the eye has not learned yet, and every assertion above would still pass.
        // The panel has to be ON SCREEN to have a layout at all: unselected it measures 0 x 0, and an
        // assertion about a row 0 wide passes whatever is in it. That is the same failure the bar had.
        stage.setWidth(1200);
        stage.setHeight(730);
        // SELECTED, NOT FIRED. The fourteen checks share ONE working directory (run.sh makes a single
        // mktemp), and the window persists which tool was open into conf/kbs-cli-window.properties — so
        // whether this panel is already open when a check starts depends on the checks that ran before
        // it, alphabetically. fire() means TOGGLE: on a run where an earlier check left the sweep panel
        // open, firing it CLOSES it, and every measurement after that is taken on a panel with no
        // layout — zero width, zero height, and assertions about pixels passing over nothing.
        javafx.scene.control.ToggleButton sweepTool =
            (javafx.scene.control.ToggleButton) field(app, "sweepTool");
        if (!sweepTool.isSelected())
            sweepTool.fire();
        stage.getScene().getRoot().snapshot(null, null);   // forces CSS and a layout pass
        check("the sweep panel is on screen, so there is a row to measure", actions.getWidth() > 0);
        check("and none of them hangs off the end of the panel — the row flows onto a second line"
              + " rather than overflowing: Record ends at "
              + Math.round(record.getBoundsInParent().getMaxX()) + " in a panel "
              + Math.round(actions.getWidth()) + " wide",
              actions.getWidth() > 0 && record.getBoundsInParent().getMaxX() <= actions.getWidth() + 0.5);
        // NOT MERELY INSIDE THE ROW — an HBox short of space shrinks its children towards their
        // minimum, and a Button's minimum is its text with an ellipsis. "Run classes sweep" would
        // become "Run c…" and still satisfy every assertion above.
        for (Button button : List.of(classes, fields, both, record))
            check("and " + button.getText() + " is drawn at its full width, not shrunk to an ellipsis:"
                  + " " + Math.round(button.getWidth()) + " of " + Math.round(button.prefWidth(-1)),
                  button.getWidth() >= button.prefWidth(-1) - 0.5);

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
        check("and so is Run both, which is two runs and not an exception to one at a time",
              both.isDisable());
        WindowCheckSupport.set(app, "sweepRunning", false);
        invoke(app, "syncSweep");

        section("A sweep in flight holds the Run button too, not only the sweep's own");
        // WHAT THIS IS ABOUT is a connection, not a disabled look. A statement pressed during a sweep
        // goes down the same connection the sweep is switching callers on, and both call
        // CallerSession.restore -- so a count can be answered as the statement's caller and written
        // into the census as somebody else's. The run that found it reported "1 step broke in this
        // tool" and left the sweep's own result tab carrying the statement's description, which is the
        // visible half of a hazard whose other half makes no sound at all.
        Button run = (Button) field(app, "run");
        javafx.scene.control.ComboBox<?> callers =
            WindowCheckSupport.callerCombo(stage.getScene().getRoot());
        javafx.scene.control.ComboBox<?> serverBox =
            WindowCheckSupport.serverCombo(stage.getScene().getRoot(), callers);
        check("the check can reach the server box", serverBox != null);
        // THE FIXTURE HAS TO BE ABLE TO EXHIBIT IT, and the first version of this section could not:
        // with no server named and no session in this check's conf, EVERY exit of showCaller refuses
        // Run for its own reasons, so all four mutations of the fix passed. A server plus the
        // signed-out caller is the one state reachable here where showCaller would OFFER Run.
        boolean anonymousWas = Boolean.TRUE.equals(field(app, "anonymousCaller"));
        serverBox.getEditor().setText(HOST);
        setValue(serverBox, HOST);
        WindowCheckSupport.set(app, "anonymousCaller", true);
        invoke(app, "showCaller");
        check("the fixture exhibits it: with a server named and the signed-out caller selected,"
              + " showCaller offers Run", !run.isDisable());

        call(app, "setBusy", new Class<?>[]{boolean.class}, true);
        check("taking the session-wide hold refuses Run", run.isDisable());
        invoke(app, "showCaller");
        check("and showCaller leaves it refused — setBusy calls showCaller LAST, and showCaller used"
              + " to decide Run from the caller alone, so the hold was taken and handed straight back"
              + " inside one call and every sweep ran with Run live", run.isDisable());
        call(app, "setBusy", new Class<?>[]{boolean.class}, false);
        check("and releasing the hold gives Run back, rather than leaving it stuck shut",
              !run.isDisable());

        // THE COMPOSITION ITSELF, asked of the one place it lives. Only the SIGNED-OUT exit of
        // showCaller is reachable here: no check seeds a session cache, and one that did would leave
        // it behind for every later check in this suite's shared conf. So a regression putting
        // run.setDisable(false) back at the signed-in exit alone would not be caught above, and these
        // two ask offerRun directly instead, which is where the rule actually is.
        WindowCheckSupport.set(app, "sessionBusy", true);
        call(app, "offerRun", new Class<?>[]{boolean.class}, false);
        check("offerRun refuses Run while the hold is taken, whatever the caller's own reasons say",
              run.isDisable());
        WindowCheckSupport.set(app, "sessionBusy", false);
        call(app, "offerRun", new Class<?>[]{boolean.class}, false);
        check("and offers it once the hold is released", !run.isDisable());
        call(app, "offerRun", new Class<?>[]{boolean.class}, true);
        check("while a reason of the caller's own refuses it with no hold taken at all",
              run.isDisable());

        // PUT BACK, because the section below asks what a run that CANNOT START does, and a server in
        // the box is most of what stops one.
        serverBox.getEditor().setText("");
        setValue(serverBox, null);
        WindowCheckSupport.set(app, "anonymousCaller", anonymousWas);
        invoke(app, "showCaller");
        check("and the fixture is put back, so the section below still has a run that cannot start",
              call(app, "windowServer", new Class<?>[0]) == null);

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
        // THE SECOND LEG IS QUEUED, so a Run both that never started must un-queue it. Left set, the
        // flag outlives the press: the next classes run to finish -- started days later from the
        // classes button, by somebody who asked for one sweep -- would be followed by a fields run
        // nobody pressed, against whatever caller was selected by then.
        invoke(app, "runBothSweeps");
        check("a Run both that could not start queues no second leg",
              Boolean.FALSE.equals(field(app, "bothQueued")));
        check("and it leaves the flag where a classes run that could not start leaves it",
              "NONE".equals(String.valueOf(field(app, "lastRun"))));

        section("Run both owes BOTH censuses, and Record is what knows it");
        // The flag names the PRESS, not the file: one press made two runs, each the newest of its own
        // kind. Recording half of it under today's date, silently, is the failure the button's own
        // comment is about -- it just could not happen until one press could start both.
        Label against = (Label) field(app, "sweepAgainst");
        Object lastRun = field(app, "lastRun");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object both2 = Enum.valueOf((Class<Enum>) lastRun.getClass(), "BOTH");
        against.setText("a sentence from before");
        WindowCheckSupport.set(app, "lastRun", both2);
        invoke(app, "recordSweep");
        check("Record after Run both goes through the pair — with nothing to write, it says nothing,"
              + " where recording one census would have left the other's line standing: "
              + "\"" + against.getText() + "\"",
              against.getText().isEmpty());
        against.setText("a sentence from before");
        WindowCheckSupport.set(app, "lastRun", lastRun);
        invoke(app, "recordSweep");
        check("and a single-sweep press does not take that path", 
              "a sentence from before".equals(against.getText()));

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

    /** A server this window could be pointed at, never connected to. */
    private static final String HOST = "wss://staging.kadampabookings.org:443";

    @SuppressWarnings("unchecked")
    private static void setValue(javafx.scene.control.ComboBox<?> box, Object value) {
        ((javafx.scene.control.ComboBox<Object>) box).setValue(value);
    }

    /** The same, for a method that takes arguments. */
    private static Object call(Object on, String name, Class<?>[] types, Object... args)
            throws Exception {
        java.lang.reflect.Method method = on.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(on, args);
    }

    private FieldSweepPanelCheck() {
    }
}
