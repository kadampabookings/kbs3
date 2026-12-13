package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The Raw toggle swaps between the two readings of one answer, and says which one is on screen.
 *
 * <h3>What is at stake</h3>
 *
 * <p>Two questions, not one: what the server SENT, and what a client MAKES of it. They differ whenever
 * the client maps the columns differently from the way they were produced, and on 2026-12-11 they
 * differed badly — the drawn table read a site code as an ordinal and a computed value as a foreign
 * key, because it rebuilt entities through a compilation that disagreed with the server's. Nothing on
 * screen could have shown that, because the raw reading was reachable only when the drawn one failed
 * outright.
 *
 * <p>So the toggle is not a convenience. The assertions below are about the two ways it could lie:
 * showing one reading while the bar names the other, and offering a swap where there is nothing to swap
 * to. Both put a number on screen that is not what it looks like, which is the failure this whole
 * window is arranged against.
 *
 * <p>It reaches into the real window with reflection rather than assembling a bar of its own, for the
 * reason StatusSpinnerCheck gives: a toolbar built by a check proves that a check can build one.
 *
 * @author Claude Code
 */
public final class RawReadingToggleCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("RawReadingToggleCheck", RawReadingToggleCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        javafx.scene.control.CheckMenuItem raw =
            (javafx.scene.control.CheckMenuItem) field(app, "rawReadingItem");
        ToggleButton drawnShape = (ToggleButton) field(app, "tableShape");
        ToggleButton treeShape = (ToggleButton) field(app, "treeShape");
        Object view = call(app, "currentView");

        section("1. Before anything has been read");
        check("the control is there, and says what it offers",
            raw != null && "Raw reading".equals(raw.getText()));
        // IT IS A STATE, NOT A COMMAND, so the tick carries which reading is on screen -- the job the
        // pressed segment does for shape. A plain MenuItem would make it a verb with no answer.
        check("and it is a tick rather than a verb", raw instanceof javafx.scene.control.CheckMenuItem);
        // A CONTROL NOBODY CAN FIND IS NOT A CONTROL. The bar lost Raw's tooltip when Raw left the
        // bar, so the segment that leads to it carries the direction now.
        check("the table segment says where the raw reading went",
            drawnShape.getTooltip() != null
            && drawnShape.getTooltip().getText().contains("Right-click"));
        // THE BUG THIS REPLACED, reported from a real window: with nothing run yet the control fell
        // through to the branch that describes an ANSWER, found no raw reading and no alternate, and
        // lit Table. So a window left in Tree came back saying Table, and then jumped to Tree the
        // moment anything was run -- the preference had been kept correctly the whole time, and the
        // control was describing a result that did not exist.
        check("there is a tab, with nothing in it yet", view != null);
        set(app, "preferExplorer", true);
        call(app, "syncShapes", view);
        check("a window left in Tree comes back saying Tree",
            treeShape.isSelected() && !drawnShape.isSelected() && !raw.isSelected());
        set(app, "preferExplorer", false);
        set(app, "preferRawReading", true);
        call(app, "syncShapes", view);
        check("one left in Raw says Raw", raw.isSelected() && !treeShape.isSelected());
        set(app, "preferRawReading", false);
        call(app, "syncShapes", view);
        check("and the ordinary one says Table", drawnShape.isSelected());
        // Live, not dead: with no answer to re-read, a press is about where the NEXT one opens.
        check("all of them are live", !raw.isDisable() && !drawnShape.isDisabled()
            && !treeShape.isDisabled());
        treeShape.fire();
        check("pressing one before any run records it", (boolean) field(app, "preferExplorer"));
        raw.fire();
        // INDEPENDENT, which is the whole reason Raw left the bar: as a third segment, choosing it
        // necessarily unchose the shape, because segments are one-of-three. A tick on the table is
        // about WHICH GRID and leaves graph-or-grid exactly where the operator put it.
        check("and the tick records the reading without touching the shape: reading="
            + field(app, "preferRawReading") + " shape=" + field(app, "preferExplorer")
            + " ticked=" + raw.isSelected(),
            (boolean) field(app, "preferRawReading") && (boolean) field(app, "preferExplorer"));
        set(app, "preferRawReading", false);
        set(app, "preferExplorer", false);
        call(app, "syncShapes", view);

        section("2. An answer with two readings");
        Object drawn = result("siteOrd", "1", "2 rows, as a client draws them",
            result("col1", "1", "2 rows, raw result set", null, true), false);
        field(view, "noteSuffix");   // exists, or the swap below could not restore it
        set(view, "noteSuffix", " · statement 3 of 4");
        call(app, "show", view, drawn);
        // As the query path does: show() draws the rows, describe() says what they are. Done here so
        // that section 3 is asserting a REWRITE rather than a bar that was empty to begin with.
        call(app, "describe", view, "2 rows, as a client draws them · statement 3 of 4");
        check("the raw reading is now offered", !raw.isDisable());
        check("and shows the DRAWN reading as the one on screen, not pressed", !raw.isSelected());
        check("the bar names that reading", message(view).contains("as a client draws them"));

        section("3. Swapping to what the server sent");
        raw.fire();
        check("the raw reading is on screen", note(view).contains("raw result set"));
        check("the heading is the server's column, not the field's",
            headers(view).length == 1 && "col1".equals(headers(view)[0]));
        check("the button is pressed, so the bar and the button agree", raw.isSelected());
        check("the bar was rewritten with it — it does not still say 'as a client draws them'",
            message(view).contains("raw result set") && !message(view).contains("draws them"));
        check("and the bound values were NOT dropped from the bar",
            message(view).endsWith(" · statement 3 of 4"));

        section("4. Swapping back, as many times as asked");
        raw.fire();
        check("the drawn reading is back", note(view).contains("as a client draws them"));
        check("under the field's own name", "siteOrd".equals(headers(view)[0]));
        check("the tick is clear again", !raw.isSelected());
        raw.fire();
        raw.fire();
        check("a third round trip lands where the first did — the pair is swapped, never rebuilt",
            note(view).contains("as a client draws them") && !raw.isSelected());

        section("5. An answer with only one reading");
        // An aggregate is not an entity: there is no client table to draw, so there is nothing to
        // offer. The button must say so rather than offer a swap that would do nothing.
        call(app, "show", view, result("count", "17", "1 rows, raw result set", null, true));
        check("the tick is on, because that is the reading on screen", raw.isSelected());
        check("and dead, because there is no other reading to go to", raw.isDisable());
        check("the grid itself is still a grid, so Table stays live", !drawnShape.isDisabled());
        check("while Tree is dead — an aggregate is not an entity", treeShape.isDisabled());
        raw.fire();
        check("ticking it anyway changes nothing", note(view).contains("raw result set"));

        section("6. Pressed and unpressed do not look alike");
        // The screenshot failure: three toggles side by side, all identical in dark mode, saying
        // nothing about which was on. Asserted on the real buttons rather than on the theme, because
        // what broke was not the colour -- it was that no colour was being stated at all.
        ToggleButton pin = (ToggleButton) field(app, "pin");
        String unpressed = pin.getStyle();
        pin.setSelected(true);
        String pressed = pin.getStyle();
        check("a pressed toggle states a background of its own", pressed.contains("-fx-background-color"));
        check("and an ink to read on it", pressed.contains("-fx-text-fill"));
        check("which is not what it says unpressed", !pressed.equals(unpressed));
        pin.setSelected(false);
        check("unpressed it keeps Modena's chrome, like Copy and Rerun beside it",
            !pin.getStyle().contains("-fx-background-color"));

        section("7. And pressing one does not move the bar");
        // Measured, because the first version of this was reasoned about and was wrong: the ring was
        // drawn as a 2px BORDER, a border takes part in layout, and clicking a toggle focuses it as
        // well as selecting it -- so every press grew the button by 4px and pushed the status bar
        // down. Heights are read off the real laid-out window rather than asserted about the style.
        double resting = laidOutHeight(stage, pin);
        double barHeight = laidOutHeight(stage, pin.getParent());
        pin.setSelected(true);
        double chosen = laidOutHeight(stage, pin);
        check("a pressed toggle is exactly as tall as an unpressed one: " + resting + " vs " + chosen,
            resting == chosen);
        pin.requestFocus();
        double focused = laidOutHeight(stage, pin);
        check("and keyboard focus does not change it either: " + focused, resting == focused);
        check("the bar itself therefore stays put: " + laidOutHeight(stage, pin.getParent()),
            laidOutHeight(stage, pin.getParent()) == barHeight);
        // THE SELF-TEST, for the same reason the SQL check's detector has one: three assertions that
        // a height did not change prove nothing until something is shown to change it. A 2px border is
        // what the first version of this drew the focus ring with.
        String painted = pin.getStyle();
        pin.setStyle(painted + " -fx-border-color: red; -fx-border-width: 2;");
        double bordered = laidOutHeight(stage, pin);
        check("a 2px border WOULD have grown it, which is what the ring used to be: " + resting
              + " → " + bordered, bordered > resting);
        pin.setStyle(painted);
        check("and taking it away puts it back", laidOutHeight(stage, pin) == resting);
        pin.setSelected(false);

        section("8. The choice outlives the answer that prompted it");
        // Sections 3 and 4 pressed the toggle an even number of times and section 5 pressed it where
        // there was nothing to swap, so the preference should be back to drawn -- which also asserts
        // that a press with nothing to swap does NOT write one.
        check("a swap that did nothing wrote no preference", !(boolean) field(app, "preferRawReading"));
        Object pair = result("siteOrd", "1", "2 rows, as a client draws them",
            result("col1", "1", "2 rows, raw result set", null, true), false);
        check("so a new answer opens drawn", call(app, "asPreferred", pair) == pair);

        set(app, "preferRawReading", true);
        Object opened = call(app, "asPreferred", pair);
        check("once raw is chosen, the next answer opens raw",
            String.valueOf(field(opened, "note")).contains("raw result set"));
        check("with the drawn one still one press away", field(opened, "alternate") == pair);

        // A preference cannot conjure a drawn table for an aggregate.
        Object aggregate = result("count", "17", "1 rows, raw result set", null, true);
        check("an answer with one reading is untouched by it",
            call(app, "asPreferred", aggregate) == aggregate);
        check("and one already raw is not swapped twice", call(app, "asPreferred", opened) == opened);

        set(app, "preferRawReading", false);
        call(app, "show", view, pair);
        raw.fire();
        check("ticking Raw writes the choice", (boolean) field(app, "preferRawReading"));
        raw.fire();
        check("and unticking it writes that too", !(boolean) field(app, "preferRawReading"));

        section("9. The other switch, which changes the question rather than the answer");
        ToggleButton runtime = (ToggleButton) field(app, "dqlRuntime");
        check("it is on the caller row, not the result bar — it changes what is ASKED",
            runtime.getParent() != pin.getParent());
        check("off to begin with, which is the truth about this tool",
            !runtime.isSelected() && !(boolean) field(app, "useDqlRuntime"));
        runtime.setSelected(true);
        runtime.getOnAction().handle(new javafx.event.ActionEvent());
        check("claiming one is readable by a run, which reads a field and not the button",
            (boolean) field(app, "useDqlRuntime"));
        check("and it paints like the others, so a mode nobody remembers choosing is visible",
            runtime.getStyle().contains("-fx-background-color"));
        runtime.setSelected(false);
        runtime.getOnAction().handle(new javafx.event.ActionEvent());
        check("giving it up is readable too", !(boolean) field(app, "useDqlRuntime"));
        check("the two switches are independent: this one did not touch the reading",
            !(boolean) field(app, "preferRawReading"));
    }

    /**
     * The node's LAYOUT height after the window has been laid out with its current styles.
     *
     * <p>Layout bounds and not {@code boundsInParent}, which was the first attempt and reported a
     * difference that does not exist: a Region's painted bounds grow to cover a background drawn
     * outside it, and Modena's button has one — its bottom layer sits at inset -1 for the shadow. So
     * an unpressed button painted 26px while laying out 25, and the check called that a bar that
     * moved. What moves a bar is what takes part in layout.
     */
    private static double laidOutHeight(Stage stage, javafx.scene.Node node) {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        return node.getLayoutBounds().getHeight();
    }

    /** One Result, built through the record's own constructor so this cannot drift from it. */
    private static Object result(String header, String value, String note, Object alternate,
                                 boolean rawReading) throws Exception {
        Class<?> type = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Constructor<?> c = type.getDeclaredConstructors()[0];
        for (Constructor<?> candidate : type.getDeclaredConstructors())
            if (candidate.getParameterCount() == 9)
                c = candidate;
        c.setAccessible(true);
        // List.<String[]>of, explicitly: List.of(new String[]{value}) is the varargs trap -- it spreads
        // the array and yields a List<String> of one string, which reaches the window as a row that is
        // not a row and fails inside preferredWidth rather than here.
        return c.newInstance(new String[]{header}, List.<String[]>of(new String[]{value}), note,
                             -1, -1, Map.of(), null, alternate, rawReading);
    }

    private static String note(Object view) throws Exception {
        return (String) field(field(view, "shown"), "note");
    }

    private static String[] headers(Object view) throws Exception {
        return (String[]) field(field(view, "shown"), "headers");
    }

    private static String message(Object view) throws Exception {
        return String.valueOf(field(view, "message"));
    }

    private static void set(Object on, String name, Object value) throws Exception {
        java.lang.reflect.Field f = on.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(on, value);
    }

    private static Object call(Object on, String name, Object... args) throws Exception {
        for (Method m : on.getClass().getDeclaredMethods())
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                m.setAccessible(true);
                try {
                    return m.invoke(on, args);
                } catch (java.lang.reflect.InvocationTargetException wrapped) {
                    // Unwrapped, or every failure inside the window reads as "InvocationTargetException"
                    // and the check names the reflection rather than the thing that broke.
                    Throwable cause = wrapped.getCause();
                    throw cause instanceof Exception e ? e : new RuntimeException(cause);
                }
            }
        throw new NoSuchMethodException(name + "/" + args.length);
    }
}
