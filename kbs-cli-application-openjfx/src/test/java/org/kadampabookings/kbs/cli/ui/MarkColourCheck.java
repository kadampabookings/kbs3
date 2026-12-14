package org.kadampabookings.kbs.cli.ui;

import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.Endpoints;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * What colour a tick actually comes out, asked of the control rather than of the code.
 *
 * <h3>The bug this is here to keep away</h3>
 *
 * <p>Modena does not store a colour in {@code -fx-mark-color}; it stores {@code ladder(-fx-color, …)},
 * and a ladder is climbed where it is USED. Hovering substitutes {@code -fx-hover-base} for
 * {@code -fx-color}, so the ladder is re-climbed under the pointer — and on the dark theme it crossed
 * its own threshold and painted the tick black on a dark box, at the one moment somebody is looking
 * hardest at it.
 *
 * <p>The first fix pinned the colour on four of the window's twelve boxes, in a style string built from
 * {@code Theme.plain()} as each box was made. That traded one bug for a worse one: the ink was whichever
 * theme the window had STARTED in, so a flip to dark left a black tick on a dark box and nothing
 * redrew it — which is how it was found, on the Endpoints panel's own box. The pin now lives in
 * {@code Theme.BASE_CSS}, which every scene wears.
 *
 * <h3>Why it is asked of a rendered control</h3>
 *
 * <p>Because every version of this bug passed a check on the SOURCE. The style string was right, the
 * colour was right, the method that chose it was right; what was wrong was the moment it was read. So
 * this reads the fill of the {@code .mark} region after CSS has been applied, in both themes, hovered
 * and not — the four states the bug lived in — and it reads it from a box in the window and from a box
 * in a dialog, because a dialog's scene is dressed by a different method.
 *
 * @author Claude Code
 */
public class MarkColourCheck {

    private static final PseudoClass HOVER = PseudoClass.getPseudoClass("hover");

    public static void main(String[] args) {
        WindowCheckSupport.run("MarkColourCheck", MarkColourCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();
        boolean wasDark = Theme.DARK.get();
        Theme.DARK.set(false);
        settle(stage);

        CheckBox all = (CheckBox) field(app, "endpointsAll");
        CheckBox readable = (CheckBox) field(app, "onlyReadable");

        section("No box pins its own ink any more");
        // THE INLINE STYLE IS THE BUG, not the colour in it: it is read once, when the box is built,
        // and nothing re-reads it. A box that carries one again is a box that will go black on the
        // next theme flip, whatever colour the author meant.
        check("the Endpoints tick carries no style of its own: \"" + all.getStyle() + "\"",
              all.getStyle() == null || all.getStyle().isBlank());
        check("nor does the domain browser's: \"" + readable.getStyle() + "\"",
              readable.getStyle() == null || readable.getStyle().isBlank());

        // A PANEL THAT IS NOT OPEN IS NOT IN THE SCENE, and a control outside a scene has no skin, no
        // .mark node and no CSS applied to read -- it answers null to everything asked here, which
        // looks exactly like a colour that is wrong. So each box is asked with its own panel open.
        section("A tick is the theme's plain ink, in the light theme, hovered or not");
        ((ToggleButton) field(app, "endpointsTool")).fire();
        settle(stage);
        askBoth(stage, all, "the Endpoints tick");
        ((ToggleButton) field(app, "domainTool")).fire();
        settle(stage);
        askBoth(stage, readable, "the domain browser's tick");

        section("And in the dark theme, where the ladder used to cross its threshold");
        Theme.DARK.set(true);
        call(app, "restyleChrome");
        settle(stage);
        askBoth(stage, readable, "the domain browser's tick");
        ((ToggleButton) field(app, "endpointsTool")).fire();
        settle(stage);
        askBoth(stage, all, "the Endpoints tick");

        section("A dialog's box too — its scene is dressed by applyOnce, not by apply");
        // THE CART ENDPOINT because it is the one with a FLAG among its arguments, which is drawn as a
        // check box. A dialog scene gets the stylesheet from a different method with no theme listener
        // on it, so "the window is right" says nothing about this one.
        Alert dialog = (Alert) call(app, "callDialog", Endpoints.CART_PENDING_BOOKINGS,
                                    Endpoints.CallerKind.GUEST);
        dialog.show();
        dialog.getDialogPane().applyCss();
        dialog.getDialogPane().layout();
        Node found = dialog.getDialogPane().lookup(".check-box");
        if (found instanceof CheckBox box) {
            box.setSelected(true);
            check("the dialog's flag is the dark theme's plain ink: " + named(markOf(box)),
                  same(markOf(box), Theme.plain()));
        } else {
            check("the dialog's flag is the dark theme's plain ink — NOT ASKED, no box was found", false);
        }
        dialog.close();

        Theme.DARK.set(wasDark);
        call(app, "restyleChrome");
        // AND PUT THE RAIL BACK. Opening a tool writes it into the remembered layout, which outlives
        // this process: the next check in the suite would open on Endpoints and find no class list.
        ((ToggleButton) field(app, "domainTool")).fire();
        settle(stage);
        check("the panel is left as it was found, on Domain",
              "domain".equals(field(app, "openPanel")));
    }

    /** The same box, pointed at and not: the pair the ladder used to disagree about. */
    private static void askBoth(Stage stage, CheckBox box, String what) {
        box.setSelected(true);
        settle(stage);
        check(what + " is " + named(Theme.plain()) + ": " + named(markOf(box)),
              same(markOf(box), Theme.plain()));
        box.pseudoClassStateChanged(HOVER, true);
        settle(stage);
        check("  and stays it under the pointer: " + named(markOf(box)),
              same(markOf(box), Theme.plain()));
        box.pseudoClassStateChanged(HOVER, false);
        settle(stage);
    }

    /**
     * What the mark region is actually filled with, after CSS.
     *
     * <h3>The LAST fill, and that is not a detail</h3>
     *
     * <p>A selected box in Modena paints its mark with TWO backgrounds:
     * {@code -fx-background-color: -fx-mark-highlight-color, -fx-mark-color}. The highlight is first
     * and is the pale shadow laid under the tick to lift it off a light box — which this window sets
     * to transparent. Reading fill zero therefore reports {@code 0x00000000} however right the tick is,
     * and a check written that way fails on a working window and passes on a broken one as soon as
     * somebody "fixes" it by comparing against transparent.
     */
    private static Paint markOf(CheckBox box) {
        box.applyCss();
        box.layout();
        Node mark = box.lookup(".mark");
        if (!(mark instanceof Region region) || region.getBackground() == null
            || region.getBackground().getFills().isEmpty())
            return null;
        java.util.List<javafx.scene.layout.BackgroundFill> fills = region.getBackground().getFills();
        return fills.get(fills.size() - 1).getFill();
    }

    /**
     * Whether two paints are the same colour.
     *
     * <p>By VALUE and not by identity: the stylesheet's colour is parsed from a hex string and the
     * one here comes from {@code Theme}, so they are different objects whenever they agree.
     */
    private static boolean same(Paint drawn, Color wanted) {
        return drawn instanceof Color colour && Theme.css(colour).equals(Theme.css(wanted));
    }

    private static String named(Paint paint) {
        return paint instanceof Color colour ? Theme.css(colour) : String.valueOf(paint);
    }

    private static void settle(Stage stage) {
        for (int i = 0; i < 4; i++)
            stage.getScene().getRoot().snapshot(null, null);
    }
}
