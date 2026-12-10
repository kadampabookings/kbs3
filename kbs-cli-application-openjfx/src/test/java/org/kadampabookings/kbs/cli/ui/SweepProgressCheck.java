package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The sweep panel's progress bar: that it is there while a run is, and gone the moment it is not.
 *
 * <h3>Why the ending is where the assertions are</h3>
 *
 * <p>A progress bar has one state it cannot describe, and it is the state it ends in. A bar sitting full
 * looks exactly like a run that is nearly done, so a bar left behind says "still going" over a result
 * that landed — and this window's whole subject is a thing on screen that is not what it looks like. The
 * three endings a sweep has (refused before any row, stopped part way, finished) all come through
 * {@code finishSweep}, so each of them is asked here rather than trusting that they share a line.
 *
 * <p>The counting itself is not driven from here: a step needs a server, and a check that stood up a fake
 * one would be checking the fake. What can be pinned without one is everything about the bar's presence,
 * its shape, where it sits, and the line beside it — which is where every way it could lie lives.
 *
 * @author Claude Code
 */
public final class SweepProgressCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("SweepProgressCheck", SweepProgressCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        ProgressBar bar = (ProgressBar) field(app, "sweepBar");
        Label counting = (Label) field(app, "sweepProgress");

        section("A panel with nothing running carries no bar at all");
        check("the window built one", bar != null);
        if (bar == null)
            return;
        check("it is not visible", !bar.isVisible());
        check("and it is UNMANAGED, so it holds no height open — a blank strip under the buttons for"
              + " the life of the window would be the panel saying nothing, loudly",
              !bar.isManaged());

        section("It is determinate, because the panel already knows the denominator");
        // An indeterminate bar is -1. The sweep says "548 counts" before anybody presses anything, so a
        // barber's pole here would be throwing away a number the panel has already worked out and shown.
        check("the bar reports a fraction rather than indeterminate: " + bar.getProgress(),
              bar.getProgress() >= 0);

        section("Where it sits: under the button that starts it, above the line that counts it");
        Pane panel = (Pane) bar.getParent();
        check("the bar and the counting line share a parent", panel == counting.getParent());
        int barAt = panel.getChildren().indexOf(bar);
        int lineAt = panel.getChildren().indexOf(counting);
        check("the bar comes first: " + barAt + " before " + lineAt, barAt >= 0 && barAt < lineAt);
        check("and they are adjacent, so the sentence qualifies the picture rather than arriving"
              + " somewhere else in the panel", lineAt - barAt == 1);

        section("Showing it, and taking it away");
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        check("shown, it is visible", bar.isVisible());
        check("and managed, so it takes its space back", bar.isManaged());
        bar.setProgress(0.7);
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, false);
        check("taken away, it is invisible again", !bar.isVisible());
        check("unmanaged again", !bar.isManaged());
        check("and back at zero rather than left at the last fraction it drew: " + bar.getProgress(),
              bar.getProgress() == 0);

        section("And it is actually DRAWN — the assertion that was missing");
        // Everything above is about values, and every one of them passed over a bar that laid out at
        // 324 x 0: a VBox short of room shrinks its children towards their minimum, a Control's minimum
        // height is zero, and this panel is routinely short of room because two lists below it grow.
        // Present, visible, managed, drawing nothing — found by a screenshot, not by a check. So the
        // check now asks the one question a value cannot answer.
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
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        stage.getScene().getRoot().snapshot(null, null);   // forces CSS and a layout pass
        check("the sweep panel is on screen, so there is a layout to measure",
              bar.getScene() != null && bar.getWidth() > 0);
        check("and the bar has a height once laid out in the real panel: " + bar.getHeight(),
              bar.getHeight() > 0);
        check("a height that is the control's own, not a stray pixel: " + bar.getHeight(),
              bar.getHeight() >= 10);
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, false);

        section("The fraction and the sentence are the same statement");
        // The one part of the bar that MOVES, and the only part a check cannot reach through a real run:
        // a step needs a server. Called directly, it pins the denominator — 548 and not the root count,
        // which is the mistake available here, since a sweep asks more steps than there are roots the
        // moment a second caller is named.
        call(app, "sweepCounted", new Class<?>[]{int.class, int.class, int[].class},
             300, 548, new int[]{290, 10, 0});
        check("the bar is at 300/548 and not at some other denominator: " + bar.getProgress(),
              Math.abs(bar.getProgress() - 300 / 548.0) < 1e-9);
        check("and the line beside it says the same two numbers: " + counting.getText(),
              counting.getText().startsWith("300 of 548 counted"));
        call(app, "sweepCounted", new Class<?>[]{int.class, int.class, int[].class},
             548, 548, new int[]{537, 11, 0});
        check("a run at its last step is full, not nearly full: " + bar.getProgress(),
              bar.getProgress() == 1.0);
        // A sweep cannot plan zero steps -- EntitySweep refuses an empty model and refuses a run with
        // neither caller -- but the division is here and a bar at NaN draws as a full one, which is the
        // worst thing it could draw.
        call(app, "sweepCounted", new Class<?>[]{int.class, int.class, int[].class},
             0, 0, new int[]{0, 0, 0});
        check("and a run of no steps is zero rather than NaN: " + bar.getProgress(),
              bar.getProgress() == 0);

        section("A fields run can outgrow its denominator, and then the bar stops claiming one");
        // The fields sweep plans a FLOOR, not a total: a refused batch is re-asked in halves, so a
        // guest -- who is refused most of what it asks -- turns 235 planned statements into 337. The
        // bar used to clamp to full and sit there for the other 102, which is the one state a progress
        // bar cannot draw: full-and-still-going and finished are the same picture.
        call(app, "fieldCounted", new Class<?>[]{int.class, int.class}, 100, 235);
        check("inside the plan it is an ordinary fraction: " + bar.getProgress(),
              Math.abs(bar.getProgress() - 100 / 235.0) < 1e-9);
        check("and it is determinate while the denominator still holds",
              !bar.isIndeterminate());
        call(app, "fieldCounted", new Class<?>[]{int.class, int.class}, 235, 235);
        check("landing exactly on the plan is full and DETERMINATE -- a run that ended there has"
              + " genuinely finished, and a flicker would be the same lie reversed: " + bar.getProgress(),
              bar.getProgress() == 1.0 && !bar.isIndeterminate());
        call(app, "fieldCounted", new Class<?>[]{int.class, int.class}, 236, 235);
        check("one statement past it, the bar goes indeterminate rather than sitting at full",
              bar.isIndeterminate());
        check("and the sentence says why, so the bar is not the only thing explaining itself: "
              + counting.getText(),
              counting.getText().equals("236 of 235 statements — the extra ones are narrowing a refused batch"));
        call(app, "fieldCounted", new Class<?>[]{int.class, int.class}, 337, 235);
        check("still indeterminate a hundred statements later, not re-based onto a guessed total",
              bar.isIndeterminate());
        // This control's own recorded failure is laying out at 324 x 0 -- present, visible, managed,
        // drawing nothing, with every assertion about it passing. An indeterminate bar is a different
        // skin of the same control, so it gets the same question asked of it rather than assumed.
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        call(app, "fieldCounted", new Class<?>[]{int.class, int.class}, 337, 235);
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        check("and an indeterminate bar still has a height to draw in, which is how this control"
              + " failed before: " + bar.getHeight(),
              bar.getHeight() >= 10);
        // The bar is SHARED with the classes sweep, whose denominator is exact. Nothing puts it back
        // explicitly: every ending calls showSweepBar(false), which sets the fraction to zero, and a
        // fraction is determinate. If that ever stopped being true, a classes sweep run after a
        // narrowed fields run would draw an indeterminate bar over a total it knows exactly.
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, false);
        check("and taking the bar away makes it determinate again for the sweep that knows its total",
              !bar.isIndeterminate() && bar.getProgress() == 0);

        section("Every ending a sweep has takes the bar with it");
        // finishSweep is the sweep's settled(): the refusal, the run that stopped part way and the run
        // that finished all arrive through it.
        Object view = call(app, "targetView", new Class<?>[]{boolean.class}, false);
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, new ArrayList<>(), "the server refused");
        check("a sweep refused before a single row leaves no bar behind", !bar.isVisible());

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Event", "a caller with no session", "5,210", "", "12"});
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, rows, "it stopped after one step");
        check("a run that stopped part way leaves none either — the half it reached is shown, and the"
              + " bar would say the other half was still coming", !bar.isVisible());

        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, rows, null);
        check("and a run that finished leaves none: a full bar is indistinguishable from a run that"
              + " is nearly done", !bar.isVisible());
        check("with the fraction reset, so the next run starts from nothing: " + bar.getProgress(),
              bar.getProgress() == 0);

        section("And the tab says which of the two sweeps it is");
        // The fields run's tab said "fields" and this one said "sweep", so the panel's own word for it
        // -- CLASSES, which is what its button and its first paragraph both say -- appeared nowhere on
        // the result. With two tabs open side by side, one of them was named after the pair.
        javafx.scene.control.Tab tab = (javafx.scene.control.Tab) field(view, "tab");
        check("a finished classes run is titled for the classes, not for sweeps in general: "
              + tab.getText(),
              tab.getText().startsWith("classes"));
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, new ArrayList<>(), "the server refused");
        check("and a refused one is named the same way, since a tab nobody can identify is worst"
              + " when it is the one that went wrong: " + tab.getText(),
              tab.getText().startsWith("classes"));

        section("And it says how long it took, which is the only way a slow run is visible");
        // THE QUESTION THAT PROMPTED THIS could not be answered from the window: a Run both felt much
        // slower than usual, and the tool had measured every step of it and reported none of the total.
        // The classes rows carried a per-step ms column with no sum; the fields runner computed a total
        // and finishFieldSweep dropped it. "Slower than usual" needs two numbers to be a statement.
        check("under a second is milliseconds, where a decimal would be noise: " + label(app, 834),
              "834 ms".equals(label(app, 834)));
        check("a second is the smallest span a decimal says anything about: " + label(app, 1000),
              "1.0 s".equals(label(app, 1000)));
        check("and it keeps exactly one: " + label(app, 48_240),
              "48.2 s".equals(label(app, 48_240)));
        check("the minute band is entered on the ROUNDED second, so nothing ever prints 60.0 s — a"
              + " boundary that shows the next band's number is the full-bar mistake again: "
              + label(app, 59_950),
              "1 min 0 s".equals(label(app, 59_950)));
        check("past a minute it is minutes and seconds, not a figure the reader has to divide: "
              + label(app, 252_000),
              "4 min 12 s".equals(label(app, 252_000)));
        check("and a clock that moved backwards is said, not printed as if it were a measurement: "
              + label(app, -3),
              "?".equals(label(app, -3)));

        // SEEDED WITH THE WINDOW'S OWN SPELLING of the line rather than a copy of it, so what is
        // pinned here is the ENDING against askedOn. That the START agrees is structural — it calls
        // the same function — and is NOT probed: runSweep refuses before it writes a statement when
        // there is no server, so the line the start writes cannot be produced here at all. Said
        // rather than left to look like coverage; if the two are ever spelled separately, nothing
        // below fails and the block quietly stops reporting a time.
        WindowCheckSupport.set(app, "sweptHost", "staging");
        WindowCheckSupport.set(view, "statement",
                               "sweep — 545 counts over 109 roots\n\n" + askedOn(app, "staging"));
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, rows, null);
        check("a finished classes run writes the time into the line that already says where it ran: "
              + statement(view),
              statement(view).contains("asked on staging — 4 min 12 s"));
        check("rewriting that line rather than adding one — a block with two `asked on` lines would"
              + " be the ending contradicting the start: " + statement(view),
              statement(view).split("asked on", -1).length == 2);
        check("and the tab is left to say which result it is, which is the job a tab has and the"
              + " reason the time is not on it: " + tab.getText(),
              !tab.getText().contains("4 min 12 s"));

        WindowCheckSupport.set(view, "statement",
                               "sweep — 545 counts over 109 roots\n\n" + askedOn(app, "staging"));
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, new ArrayList<>(), "the server refused");
        check("a run that REFUSED says how long it spent finding that out — four minutes before a"
              + " refusal is a timeout and 200 ms is a closed door, and the tab says the same word"
              + " for both: " + statement(view),
              statement(view).contains("asked on staging — 4 min 12 s"));

        // THE FIELDS LEG'S OWN ENDING, which is reachable here for exactly one of its two paths: a
        // refusal needs no Result, and a run that finished needs a server to have produced one.
        WindowCheckSupport.set(app, "fieldHost", "staging");
        WindowCheckSupport.set(view, "statement",
                               "fields — every column of every class\n\n" + askedOn(app, "staging")
                               + "\n\nEvery statement is `where id = -1`.");
        Method finishFields = KbsCliUiApplication.class.getDeclaredMethod("finishFieldSweep",
            Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView"),
            List.class,
            Class.forName("org.kadampabookings.kbs.cli.readscope.FieldSweepRunner$Result"),
            String.class, long.class);
        finishFields.setAccessible(true);
        finishFields.invoke(app, view, new ArrayList<String[]>(), null, "the server refused", TOOK);
        check("the fields leg writes it in the same line in the same words, so the two results of a"
              + " Run both are read against each other rather than each in its own units: "
              + statement(view),
              statement(view).contains("asked on staging — 4 min 12 s"));
        check("and the rest of the block is untouched around it: " + statement(view),
              statement(view).endsWith("Every statement is `where id = -1`."));
        WindowCheckSupport.set(app, "sweepRunning", false);

        section("The second leg follows the first, and only a first leg that finished");
        // A HEADLESS CHECK CAN SEE THE CHAIN FIRE, which is the part worth probing rather than the
        // bookkeeping around it. runFieldSweep with no server refuses itself and says so in this very
        // line, so the sentence is the evidence that the second leg was STARTED, even though it cannot
        // run to an answer without a server.
        //
        // Not against a sentinel, which was the first attempt and a wrong one: every ending reaches
        // syncSweep, which rewrites this line with why a run cannot START ("Name a server above"), so a
        // sentinel is gone either way and the check passed for the wrong reason. The ✖ is the signal —
        // syncSweep's reasons do not carry one, and every one of runFieldSweep's refusals does.
        WindowCheckSupport.set(app, "bothQueued", true);
        counting.setText("untouched");
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, new ArrayList<>(), "the server refused");
        check("a classes leg that was REFUSED starts no fields leg — the line is left saying why a run"
              + " cannot start, not why one just refused: " + counting.getText(),
              !counting.getText().startsWith("✖"));
        check("and the queue is cleared all the same, so it cannot fire over some later run that"
              + " nobody pressed Run both for",
              Boolean.FALSE.equals(field(app, "bothQueued")));

        WindowCheckSupport.set(app, "bothQueued", true);
        counting.setText("untouched");
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, rows, null);
        check("a classes leg that FINISHED does start it — here the second leg gets as far as"
              + " refusing itself for want of a server, which is how this is visible with no server"
              + " at all: " + counting.getText(),
              counting.getText().startsWith("✖"));
        check("and the queue is cleared, so one press is one pair of runs",
              Boolean.FALSE.equals(field(app, "bothQueued")));

        // WHAT THE PIN IS FOR, asked of this window rather than assumed from the rule it calls. The
        // classes result is pinned so the fields leg opens a tab of ITS own instead of landing on top
        // of it; the mechanism is targetView, which reuses the tab in front unless it is pinned.
        javafx.scene.control.ToggleButton pin =
            (javafx.scene.control.ToggleButton) field(app, "pin");
        javafx.scene.control.TabPane results = (javafx.scene.control.TabPane) field(app, "results");
        WindowCheckSupport.set(view, "pinned", false);
        check("an UNpinned tab is where the next run lands — which is the behaviour being worked"
              + " around, and why one press was showing one result",
              call(app, "targetView", new Class<?>[]{boolean.class}, false) == view);
        WindowCheckSupport.set(view, "pinned", true);
        check("and a pinned one sends it to a tab of its own",
              call(app, "targetView", new Class<?>[]{boolean.class}, false) != view);
        WindowCheckSupport.set(view, "pinned", false);
        results.getSelectionModel().select((javafx.scene.control.Tab) field(view, "tab"));

        // THE END-TO-END IS NOT PROBED, and saying so is better than an assertion that looks like it
        // is: the pin is set just before runFieldSweep and undone when that leg does not start, and
        // without a server it never does. What is reachable is the undoing — and the case worth
        // guarding there is the user's own pin.
        WindowCheckSupport.set(app, "bothQueued", true);
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, rows, null);
        check("a second leg that never started leaves the tab unpinned, as it found it — a pin nobody"
              + " asked for is one the next ordinary run would trip over: pinned="
              + field(view, "pinned") + ", button=" + pin.getText()
              + ", second leg running=" + field(app, "sweepRunning"),
              Boolean.FALSE.equals(field(view, "pinned")) && "Pin".equals(pin.getText()));

        WindowCheckSupport.set(view, "pinned", true);
        WindowCheckSupport.set(app, "bothQueued", true);
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, rows, null);
        check("and a tab the USER pinned stays pinned through the same path, rather than being"
              + " unpinned by a leg that was never going to take it",
              Boolean.TRUE.equals(field(view, "pinned")) && "Pinned".equals(pin.getText()));
        WindowCheckSupport.set(view, "pinned", false);

        counting.setText("untouched");
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        finish(app, view, rows, null);
        check("while an ordinary classes run, which nobody queued a leg for, is followed by nothing —"
              + " the same ending, one flag apart: " + counting.getText(),
              !counting.getText().startsWith("✖"));

        section("Nothing talks over a run in flight");
        // The bar made this worth fixing rather than merely untidy. syncSweep runs on every keystroke in
        // the server box; clearing the box mid-run used to replace the countdown with "Name a server
        // above", over a run that was still going against the host it froze when it started. With a bar
        // underneath, the two would contradict each other on screen.
        WindowCheckSupport.set(app, "sweepRunning", true);
        call(app, "showSweepBar", new Class<?>[]{boolean.class}, true);
        call(app, "sweepCounted", new Class<?>[]{int.class, int.class, int[].class},
             300, 548, new int[]{290, 10, 0});
        javafx.scene.control.ComboBox<?> callers = WindowCheckSupport.callerCombo(stage.getScene().getRoot());
        javafx.scene.control.ComboBox<?> server =
            WindowCheckSupport.serverCombo(stage.getScene().getRoot(), callers);
        check("the check can reach the server box", server != null);
        if (server != null) {
            server.getEditor().setText("");
            setValue(server, null);
            call(app, "syncSweep", new Class<?>[0]);
            check("clearing the server mid-run does not replace the countdown: " + counting.getText(),
                  counting.getText().startsWith("300 of 548 counted"));
            check("and the bar is still there, because the run is", bar.isVisible());
        }
        WindowCheckSupport.set(app, "sweepRunning", false);
    }

    /** Four minutes twelve, in every assertion that names a time. */
    private static final long TOOK = 252_000L;

    /** The line the window writes before a run, in the window's own words. */
    private static String askedOn(Object app, String host) throws Exception {
        return (String) call(app, "askedOn", new Class<?>[]{String.class, String.class}, host, null);
    }

    /** The statement block a tab is carrying. */
    private static String statement(Object view) throws Exception {
        return String.valueOf(field(view, "statement"));
    }

    /** What the window would print for a span, asked of the window's own rule. */
    private static String label(Object app, long millis) throws Exception {
        return (String) call(app, "elapsedLabel", new Class<?>[]{long.class}, millis);
    }

    /** The sweep's own ending, with rows a check can make and no server to ask. */
    private static void finish(Object app, Object view, List<String[]> rows, String refusal)
            throws Exception {
        Map<String[], Object> marks = new IdentityHashMap<>();
        Method finish = KbsCliUiApplication.class.getDeclaredMethod("finishSweep",
            Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView"),
            List.class, Map.class, String.class, int[].class, long.class);
        finish.setAccessible(true);
        // A FIXED elapsed, so the assertions can name the string and not a shape. Measuring a real one
        // here would make the check's own speed part of what it asserts.
        finish.invoke(app, view, rows, marks, refusal, new int[]{rows.size(), 0, 0}, TOOK);
    }

    @SuppressWarnings("unchecked")
    private static void setValue(javafx.scene.control.ComboBox<?> box, Object value) {
        ((javafx.scene.control.ComboBox<Object>) box).setValue(value);
    }

    private static Object call(Object on, String name, Class<?>[] types, Object... args)
            throws Exception {
        Method method = on.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(on, args);
    }
}
