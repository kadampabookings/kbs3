package org.kadampabookings.kbs.cli.ui;

import jfx.incubator.scene.control.richtext.TextPos;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * That double-clicking a name in a dotted path selects THAT name, and not the path.
 *
 * <p>A dot in DQL is a hop from one class to another, so the names either side of it are two
 * different things — in {@code organization.bunnyApiKey} the first is a field of Event and the second
 * a field of Organization, which is the distinction the colouring draws a few lines away. A selection
 * gesture that cannot pick one of them cannot copy or replace one.
 *
 * <p>Driven through {@code selectWord()}, which is the method the control's own double-click branch
 * calls on itself. That was read out of the behaviour's bytecode rather than assumed: a skin that
 * routed around the public method would leave the override dead and this check green, so what the
 * check can prove is the selection rule, and what the bytecode proves is that a double click reaches
 * it. Both were needed.
 *
 * @author Claude Code
 */
public final class EditorWordSelectionCheck {

    private static final String LINE = "select organization.bunnyApiKey from Event where id=2000";

    public static void main(String[] args) {
        WindowCheckSupport.run("EditorWordSelectionCheck", EditorWordSelectionCheck::checks);
    }

    private static void checks() {
        DqlEditor editor = new DqlEditor(null, LINE);

        section("A dot ends a name");
        selects("double-clicking inside bunnyApiKey takes bunnyApiKey alone",
                editor, LINE.indexOf("bunnyApiKey") + 4, "bunnyApiKey");
        selects("and inside organization takes organization alone",
                editor, LINE.indexOf("organization") + 3, "organization");
        selects("its first character counts as inside it",
                editor, LINE.indexOf("bunnyApiKey"), "bunnyApiKey");

        section("Names with no dot behave as they always did");
        selects("a plain word", editor, LINE.indexOf("Event") + 2, "Event");
        selects("a keyword", editor, 2, "select");
        selects("a number is a name too, for this purpose", editor, LINE.indexOf("2000") + 1, "2000");

        section("A click just past a name takes that name, as every editor does");
        selects("the caret sitting after the final t of select",
                editor, "select".length(), "select");

        section("What is not a name is left to the control's own rule");
        // ON THE DOT ITSELF the control answers, and what it answers is its business -- the one thing
        // asserted is that this does not crash or select nothing, since the fallback path is the one
        // nobody exercises by hand.
        editor.select(TextPos.ofLeading(0, LINE.indexOf('.')));
        editor.selectWord();
        check("clicking the dot still selects something rather than throwing",
              selected(editor) != null && !selected(editor).isEmpty());
    }

    private static void selects(String what, DqlEditor editor, int caret, String expected) {
        editor.select(TextPos.ofLeading(0, caret));
        editor.selectWord();
        String got = selected(editor);
        check(what + ": [" + got + "]" + (expected.equals(got) ? "" : " — expected [" + expected + "]"),
              expected.equals(got));
    }

    private static String selected(DqlEditor editor) {
        TextPos anchor = editor.getAnchorPosition(), caret = editor.getCaretPosition();
        if (anchor == null || caret == null)
            return null;
        int from = Math.min(anchor.offset(), caret.offset());
        int to = Math.min(Math.max(anchor.offset(), caret.offset()), LINE.length());
        return from >= to ? "" : LINE.substring(from, to);
    }
}
