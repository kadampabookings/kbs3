package org.kadampabookings.kbs.cli.ui;

import javafx.animation.Animation;
import javafx.animation.RotateTransition;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.lang.reflect.Method;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.svgOf;

/**
 * The status bar turns while a run is in flight, and stops when it is not.
 *
 * <h3>What is actually at stake</h3>
 *
 * <p>A spinner is the one piece of chrome whose whole content is "something is happening". It has two
 * ways to lie and they are not symmetric. One that never stops says a finished answer is still arriving,
 * which is the same reading error this window is arranged against everywhere else — a number on screen
 * that is not what it looks like. One that never starts costs only patience. So the assertions below
 * spend most of their time on the STOPPING, and on the states where there is nothing to wait for.
 *
 * <p>Every one of them is about the real window: the application builds its own bar, its own tabs and
 * its own transition, and this reaches in with reflection rather than rebuilding any of it. A spinner
 * assembled by a check would prove that a check can assemble one.
 *
 * @author Claude Code
 */
public final class StatusSpinnerCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("StatusSpinnerCheck", StatusSpinnerCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Label status = (Label) field(app, "status");
        Node spinner = (Node) field(app, "statusSpinner");
        RotateTransition spin = (RotateTransition) field(app, "statusSpin");
        TabPane results = (TabPane) field(app, "results");

        section("The shape, and that it is not one of the window's other icons");
        check("the spinner is lucide's loader-circle, path for path",
              svgOf(spinner).equals(svgOf(Icons.spinner(13))));
        check("and it is ONE open arc — a closed ring cannot be seen to turn: " + svgOf(spinner),
              svgOf(spinner).size() == 1);
        check("it is not the Rerun arrow: two controls in the same bar must not wear one picture for"
              + " 'press me' and 'wait'",
              !svgOf(spinner).equals(svgOf(Icons.rerun(15))));
        check("the turn is linear — an eased spinner hesitates at the top of every revolution",
              spin.getInterpolator() == javafx.animation.Interpolator.LINEAR);
        check("and it repeats rather than running once",
              spin.getCycleCount() == Animation.INDEFINITE);

        section("A window with nothing running does not claim to be busy");
        check("the bar starts with no spinner at all", status.getGraphic() == null);
        check("and the transition is not playing", spin.getStatus() != Animation.Status.RUNNING);
        // The negation that matters most. A fresh tab has answered nothing, so a spinner driven off
        // "has this tab answered?" would turn forever over "Nothing run yet." -- which is why the
        // window carries a separate `running` flag rather than negating `answered`.
        Object fresh = call(app, "targetView", new Class<?>[]{boolean.class}, false);
        call(app, "showCurrentView", new Class<?>[0]);
        check("a tab that has never been run says 'Nothing run yet' and stands still: "
              + status.getText(), status.getGraphic() == null);

        section("A run in flight turns it");
        running(app, fresh, "super", "running…", "Counting every root in the model…");
        check("the bar now carries a graphic", status.getGraphic() != null);
        check("and it is the spinner itself, not some other icon", status.getGraphic() == spinner);
        check("the words are still there beside it, not replaced by the picture: " + status.getText(),
              "Counting every root in the model…".equals(status.getText()));
        check("and the animation is actually running, not merely shown",
              spin.getStatus() == Animation.Status.RUNNING);

        section("A progress line does not jerk it back to the top");
        // What this pins is the choice of play() over playFromStart(), and it is the one assertion here
        // whose subject is a JavaFX API rather than a line of this window's: every statement in a batch
        // re-describes the tab it is filling, so the spinner is asked to start again once per statement.
        // play() on a running animation does nothing, playFromStart() restarts it, and the second spelling
        // is the one somebody reaches for when they mean "make sure it is going". Nine statements would
        // then read as nine stalls. Probed: swapping the two fails this and nothing else.
        spin.jumpTo(Duration.millis(400));
        double wasAt = spin.getCurrentTime().toMillis();
        running(app, fresh, "super", "running…", "Running 2 of 9…");
        check("the turn carried on from where it was rather than restarting: " + wasAt + "ms -> "
              + spin.getCurrentTime().toMillis() + "ms",
              spin.getCurrentTime().toMillis() == wasAt);
        check("and it is still running", spin.getStatus() == Animation.Status.RUNNING);

        section("An ending stops it — the half that would otherwise lie");
        settled(app, fresh, "super", "20 rows");
        describe(app, fresh, "20 rows · as super");
        check("the graphic is gone from the bar", status.getGraphic() == null);
        check("the animation is stopped, not just hidden — an indefinite transition goes on being"
              + " interpolated every pulse for as long as it plays",
              spin.getStatus() != Animation.Status.RUNNING);
        check("and the node is back at zero, so the next run does not start from wherever this one"
              + " happened to end: " + spinner.getRotate(), spinner.getRotate() == 0);
        check("the answer is on screen underneath it: " + status.getText(),
              "20 rows · as super".equals(status.getText()));

        section("And the TAB says it too, where the result is going to land");
        // "Nothing run yet." sat in the middle of the window for the whole of a sweep, with five
        // hundred counts going past in the bar two inches below it. A tab that is WAITING and a tab
        // nobody has used are not the same state, and they were drawn identically -- which is the same
        // complaint as a full progress bar over a run that is still going, in the other direction.
        javafx.scene.control.TableView<?> table =
            (javafx.scene.control.TableView<?>) field(fresh, "table");
        Node waiting = (Node) field(fresh, "waiting");
        RotateTransition waitingSpin = (RotateTransition) field(fresh, "waitingSpin");
        check("a settled tab draws the words, because nothing is coming: "
              + (table.getPlaceholder() instanceof Label said ? said.getText() : "a spinner"),
              table.getPlaceholder() == field(fresh, "nothingYet"));
        check("and its own turn is stopped", waitingSpin.getStatus() != Animation.Status.RUNNING);

        running(app, fresh, "super", "running…", "Counting every root in the model…");
        check("a run in flight puts the spinner there instead of the words",
              table.getPlaceholder() == waiting);
        check("which is the same glyph the bar turns, at the size a placeholder wants — two pictures"
              + " for one fact would be two opinions about whether anything is happening",
              svgOf(waiting).equals(svgOf(Icons.spinner(22))));
        check("and its own transition is running: a spinner that is drawn and does not move says"
              + " stuck, which is worse than saying nothing",
              waitingSpin.getStatus() == Animation.Status.RUNNING);
        // A SPINNER MUST TURN ABOUT ITS CIRCLE'S CENTRE, or it orbits instead of spinning — reported
        // from the window, where the placeholder's arc moved up and down as it went round and the
        // bar's did not. `rotate` pivots on the centre of the node's own bounds, so the two coincide
        // only where the glyph sits exactly in the middle of its box. Every lucide glyph here is 21
        // units across once its 2-unit stroke is counted, and 21 is ODD: centring it in an EVEN box
        // needs a half-pixel offset, which pixel snapping rounds away. Measured over sizes 12 to 28,
        // snapped: every even size out by (0.5, 0.5), every odd size exact. The bar's is 13 and the
        // placeholder's is 22, which is the whole of why one wobbled and the other did not.
        //
        // LAID OUT FIRST. localToScene on a node that has never been through a layout pass returns its
        // own local coordinates, and the first version of these two measured nothing and said 16.97 —
        // which is hypot(12, 12), the answer you get when the box has no bounds at all.
        stage.setWidth(1200);
        stage.setHeight(730);
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        stage.getScene().getRoot().snapshot(null, null);
        check("the measurement has something to measure: both spinners are on screen with a box",
              boxOf(spinner).getWidth() > 0 && boxOf(waiting).getWidth() > 0);
        check("the bar's spinner is centred on its own box, so it turns in place: " + offsetOf(spinner),
              offsetOf(spinner) < 0.01);
        check("and so is the tab's, which is the even size and the one that orbited: "
              + offsetOf(waiting), offsetOf(waiting) < 0.01);

        check("the tab owns BOTH of them rather than borrowing the bar's — a JavaFX node has one"
              + " parent and a placeholder lives inside its table's skin, so one shared spinner would"
              + " be taken away by whichever tab asked for it last",
              waiting != spinner && waitingSpin != spin);

        // TURNED BY HAND FIRST, to where a run of some length leaves it. Headless the transition is
        // never pulsed between play() and stop(), so the node sits at zero throughout and "it was put
        // back to zero" would hold with that line deleted — the assertion would be reading its own
        // fixture rather than the window. Probed: it is, and with this it is not.
        waiting.setRotate(123);
        settled(app, fresh, "super", "20 rows");
        check("the ending puts the words back", table.getPlaceholder() == field(fresh, "nothingYet"));
        check("and stops the turn rather than leaving it interpolating every pulse behind a result"
              + " that has landed", waitingSpin.getStatus() != Animation.Status.RUNNING);
        check("and puts the node back to zero, so the next run does not start from wherever this one"
              + " happened to end: " + waiting.getRotate(), waiting.getRotate() == 0);
        // PUT THE BAR BACK where the section above left it: settled() does not write a description, so
        // without this the next section reads the sentence this one's run left behind.
        describe(app, fresh, "20 rows · as super");

        section("It follows the TAB, because the bar does");
        Object second = call(app, "addView", new Class<?>[0]);
        running(app, second, "super", "running…", "Running 2 of 2…");
        check("the tab being filled is spinning", status.getGraphic() != null);
        results.getSelectionModel().select((javafx.scene.control.Tab) field(fresh, "tab"));
        check("clicking back to the answer that already landed stops it — a spinner over a finished"
              + " row count would say that count is still arriving",
              status.getGraphic() == null);
        check("and the bar is describing that tab, not the one still running: " + status.getText(),
              "20 rows · as super".equals(status.getText()));
        results.getSelectionModel().select((javafx.scene.control.Tab) field(second, "tab"));
        check("clicking back to the one still running starts it again",
              status.getGraphic() != null && spin.getStatus() == Animation.Status.RUNNING);

        section("A refusal stops it as surely as an answer does");
        // The ending that matters: a run that broke still goes through settled(), so the window cannot
        // be left turning under a red badge saying it failed.
        settled(app, second, "super", "refused");
        describe(app, second, "✖ the server refused");
        check("a refused run leaves nothing turning", status.getGraphic() == null);
        check("and the transition is stopped", spin.getStatus() != Animation.Status.RUNNING);

        section("A window operation with no tab of its own still says it is working");
        // Signing out writes to the bar directly, over whatever tab is in front. Without its own flag it
        // would be the one visible wait in the window with no spinner.
        set(app, "windowOperationRunning", true);
        call(app, "syncStatusSpinner", new Class<?>[0]);
        check("a sign-out turns it even though the tab in front finished long ago",
              status.getGraphic() != null);
        set(app, "windowOperationRunning", false);
        call(app, "syncStatusSpinner", new Class<?>[0]);
        check("and finishing it stops the turn", status.getGraphic() == null);
        check("with the animation stopped too", spin.getStatus() != Animation.Status.RUNNING);
    }

    // ------------------------------------------------------------------ driving the real window

    private static void running(Object app, Object view, String caller, String what, String message)
            throws Exception {
        call(app, "running", new Class<?>[]{viewClass(), String.class, String.class, String.class},
             view, caller, what, message);
    }

    private static void settled(Object app, Object view, String caller, String what) throws Exception {
        call(app, "settled", new Class<?>[]{viewClass(), String.class, String.class},
             view, caller, what);
    }

    /**
     * How far an icon's drawn circle sits from the centre of its own box, in pixels.
     *
     * <p>(12, 12) is the centre of lucide's 24-unit viewBox and so of the loader-circle's arc. The node
     * is {@code Icons}' holder: a fixed-size StackPane around a scaled Group of SVGPaths.
     */
    private static javafx.geometry.Bounds boxOf(Node icon) {
        return icon.getLayoutBounds();
    }

    private static double offsetOf(Node icon) {
        javafx.scene.layout.StackPane holder = (javafx.scene.layout.StackPane) icon;
        javafx.scene.Group group = (javafx.scene.Group) holder.getChildren().get(0);
        javafx.scene.shape.SVGPath path = (javafx.scene.shape.SVGPath) group.getChildren().get(0);
        javafx.geometry.Point2D centre = holder.sceneToLocal(path.localToScene(12, 12));
        javafx.geometry.Bounds box = holder.getLayoutBounds();
        return Math.hypot(centre.getX() - (box.getMinX() + box.getWidth() / 2),
                          centre.getY() - (box.getMinY() + box.getHeight() / 2));
    }

    private static void describe(Object app, Object view, String message) throws Exception {
        call(app, "describe", new Class<?>[]{viewClass(), String.class}, view, message);
    }

    private static Class<?> viewClass() throws Exception {
        return Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView");
    }

    private static void set(Object on, String name, Object value) throws Exception {
        java.lang.reflect.Field f = on.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(on, value);
    }

    private static Object call(Object on, String name, Class<?>[] types, Object... args)
            throws Exception {
        Method method = on.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(on, args);
    }
}
