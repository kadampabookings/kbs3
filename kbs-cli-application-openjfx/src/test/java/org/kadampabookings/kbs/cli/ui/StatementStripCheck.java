package org.kadampabookings.kbs.cli.ui;

import javafx.stage.Stage;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The statement above a result, now in the editor's colours.
 *
 * <h3>The three ways this goes wrong quietly</h3>
 *
 * <p><b>The identity line gets lexed.</b> "anonymous — a signed-out visitor · wss://host" is prose,
 * and prose handed to a DQL decorator becomes a path of identifiers in field amber. It is also the
 * line this whole window is arranged around, so it is kept out of the coloured control entirely
 * rather than trusted to lex harmlessly.
 *
 * <p><b>Prose statements get lexed.</b> A write run puts a sentence where a query usually goes. There
 * is no syntax in it to colour, and colouring it anyway produces a line of arbitrary words in the
 * palette that means "field".
 *
 * <p><b>Red arrives where there is an answer.</b> The editor's red predicts a refusal; a result tab
 * has the rows underneath. Red over a statement that returned rows contradicts them, so the
 * decorator's refusal predicates are left at their default here — and "left at the default" is
 * exactly the kind of thing that is true until somebody wires them up for consistency.
 *
 * @author Claude Code
 */
public class StatementStripCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("StatementStripCheck", StatementStripCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Object view = WindowCheckSupport.call(app, "targetView", false);
        check("the window has a result view to put a statement in", view != null);
        if (view == null)
            return;
        DqlEditor code = (DqlEditor) WindowCheckSupport.field(view, "statementCode");
        javafx.scene.control.Label who =
            (javafx.scene.control.Label) WindowCheckSupport.field(view, "statementWho");
        javafx.scene.control.TextArea prose =
            (javafx.scene.control.TextArea) WindowCheckSupport.field(view, "statementView");

        section("A statement is shown in the same control as the pad");
        check("it is a DqlEditor, not a text area", code != null);
        check("read-only, so the strip cannot be typed into", !code.isEditable());
        check("and it does not take focus from the grid", !code.isFocusTraversable());
        check("nor is it wrapped — a statement's lines are its own", !code.isWrapText());

        section("A DQL statement is coloured; the identity line above it is not");
        WindowCheckSupport.set(view, "statement", "select name from Organization where id=1");
        WindowCheckSupport.set(view, "statementIsExecutable", true);
        WindowCheckSupport.call(view, "showStatement", true);
        check("the statement went to the editor: " + code.getText(),
              code.getText().contains("select name from Organization"));
        check("and NOT into the prose box", !prose.getText().contains("Organization"));
        java.util.List<javafx.scene.paint.Color> inks = inksOf(code);
        check("it really is painted in more than one colour: " + inks.size() + " inks",
              inks.size() > 1);
        check("one of them is the keyword colour", inks.contains(Theme.syntax().keyword()));
        check("and one the entity colour, which is the point — the class names are the thing read",
              inks.contains(Theme.syntax().entity()));

        section("No refusal red, because the answer is underneath");
        // Organization.bunnyApiKey is refused to every caller by its own column rule, and the editor
        // paints it red. Here it must not: this statement ran, and the rows are below it.
        WindowCheckSupport.set(view, "statement", "select bunnyApiKey from Organization");
        WindowCheckSupport.call(view, "showStatement", true);
        check("a refused column is NOT red in a result's statement",
              !inksOf(code).contains(Theme.badMark()));
        check("while the editor beside it still paints that same column red, so this is a choice"
              + " about the strip and not a decorator that stopped working",
              paintsRed(app, "select bunnyApiKey from Organization"));

        section("Prose stays prose");
        WindowCheckSupport.set(view, "statement",
            "write-sweep — every class in the model asked what fo may write");
        WindowCheckSupport.set(view, "statementIsExecutable", false);
        WindowCheckSupport.call(view, "showStatement", true);
        check("a write run's sentence goes to the wrapped text area: " + prose.getText(),
              prose.getText().startsWith("write-sweep"));
        check("and it wraps, which a statement never does", prose.isWrapText());

        section("The identity line is its own control, and never lexed");
        check("the identity is a Label beside the statement, not a line inside it", who != null);
        check("it wraps, being prose", who.isWrapText());
        check("and the editor holds no part of it: " + code.getText(),
              !code.getText().contains("visitor") && !code.getText().contains("wss://"));
    }

    /** Every ink the decorator painted, by asking it for the line it would paint. */
    private static java.util.List<javafx.scene.paint.Color> inksOf(DqlEditor editor) {
        java.util.List<javafx.scene.paint.Color> inks = new java.util.ArrayList<>();
        String line = editor.getText().split("\n", -1)[0];
        for (DqlColouringSpan span : spansOf(editor, line))
            if (!inks.contains(span.ink()))
                inks.add(span.ink());
        return inks;
    }

    /** One painted run of the line: what it says and the colour it says it in. */
    private record DqlColouringSpan(String text, javafx.scene.paint.Color ink) {
    }

    private static java.util.List<DqlColouringSpan> spansOf(DqlEditor editor, String line) {
        java.util.List<DqlColouringSpan> spans = new java.util.ArrayList<>();
        try {
            // Directly, not reflectively: getSyntaxDecorator is inherited from CodeArea, and the
            // helper matches only methods DECLARED on the class it is given.
            Object decorator = editor.getSyntaxDecorator();
            dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary words =
                (dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary)
                    WindowCheckSupport.call(decorator, "vocabulary");
            // THE ROOT CLASS, resolved as the decorator resolves it. Passing null here asks for the
            // old flat colouring, where no field carries an owner -- and a field with no owner is
            // never asked about, so "no red" would have passed on a decorator painting everything red.
            String root = dev.webfx.stack.db.query.cli.DqlColouring.rootClassOf(line, words);
            for (dev.webfx.stack.db.query.cli.DqlColouring.Span span
                 : dev.webfx.stack.db.query.cli.DqlColouring.spans(line, words, false, root)) {
                Object style = WindowCheckSupport.call(decorator, "styleOf", span.kind(),
                    line.substring(span.start(), span.end()), span.owner());
                spans.add(new DqlColouringSpan(line.substring(span.start(), span.end()),
                    inkOf(style)));
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return spans;
    }

    private static javafx.scene.paint.Color inkOf(Object style) throws Exception {
        return (javafx.scene.paint.Color) style.getClass()
            .getMethod("getTextColor").invoke(style);
    }

    /** Whether the window's own editor would paint that statement with the refusal red in it. */
    private static boolean paintsRed(KbsCliUiApplication app, String statement) throws Exception {
        DqlEditor pad = (DqlEditor) WindowCheckSupport.field(app, "statementBox");
        pad.setText(statement);
        return inksOf(pad).contains(Theme.badMark());
    }
}
