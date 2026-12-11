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

        ToggleButton raw = (ToggleButton) field(app, "rawReading");
        Object view = call(app, "currentView");

        section("1. Before anything has been read");
        check("the control is there, and says the word the operator is looking for",
            raw != null && "Raw".equals(raw.getText()));
        check("it has a tooltip, because 'Raw' alone does not say no second query is made",
            raw.getTooltip() != null && raw.getTooltip().getText().contains("no second query"));
        check("nothing to swap yet, so it is disabled", raw.isDisabled());

        section("2. An answer with two readings");
        Object drawn = result("siteOrd", "1", "2 rows, as a client draws them",
            result("col1", "1", "2 rows, raw result set", null, true), false);
        field(view, "noteSuffix");   // exists, or the swap below could not restore it
        set(view, "noteSuffix", " · statement 3 of 4");
        call(app, "show", view, drawn);
        // As the query path does: show() draws the rows, describe() says what they are. Done here so
        // that section 3 is asserting a REWRITE rather than a bar that was empty to begin with.
        call(app, "describe", view, "2 rows, as a client draws them · statement 3 of 4");
        check("the toggle is now offered", !raw.isDisabled());
        check("and shows the DRAWN reading as the one on screen, not pressed", !raw.isSelected());
        check("the bar names that reading", message(view).contains("as a client draws them"));

        section("3. Swapping to what the server sent");
        call(app, "toggleRawReading");
        check("the raw reading is on screen", note(view).contains("raw result set"));
        check("the heading is the server's column, not the field's",
            headers(view).length == 1 && "col1".equals(headers(view)[0]));
        check("the button is pressed, so the bar and the button agree", raw.isSelected());
        check("the bar was rewritten with it — it does not still say 'as a client draws them'",
            message(view).contains("raw result set") && !message(view).contains("draws them"));
        check("and the bound values were NOT dropped from the bar",
            message(view).endsWith(" · statement 3 of 4"));

        section("4. Swapping back, as many times as asked");
        call(app, "toggleRawReading");
        check("the drawn reading is back", note(view).contains("as a client draws them"));
        check("under the field's own name", "siteOrd".equals(headers(view)[0]));
        check("the button is released again", !raw.isSelected());
        call(app, "toggleRawReading");
        call(app, "toggleRawReading");
        check("a third round trip lands where the first did — the pair is swapped, never rebuilt",
            note(view).contains("as a client draws them") && !raw.isSelected());

        section("5. An answer with only one reading");
        // An aggregate is not an entity: there is no client table to draw, so there is nothing to
        // offer. The button must say so rather than offer a swap that would do nothing.
        call(app, "show", view, result("count", "17", "1 rows, raw result set", null, true));
        check("the toggle is disabled", raw.isDisabled());
        check("and it does not claim the drawn reading is on screen", raw.isSelected());
        call(app, "toggleRawReading");
        check("pressing it anyway changes nothing", note(view).contains("raw result set"));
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
