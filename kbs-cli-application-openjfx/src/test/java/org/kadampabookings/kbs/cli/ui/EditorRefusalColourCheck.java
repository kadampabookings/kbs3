package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlColouring;
import jfx.incubator.scene.control.richtext.model.StyleAttributeMap;

import java.util.Set;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * A class the running caller cannot read is red in the statement pane too, and a field never is.
 *
 * <h3>The second half is the point</h3>
 *
 * <p>The first is easy to believe and easy to check. The second is a LIMIT, and limits are what get
 * quietly removed by somebody who thinks they are an oversight.
 *
 * <p>It was first written because the colourer could not know: it held one flat set of every field in
 * the model, `name` belongs to a dozen classes, and a red field would have been a guess. That reason
 * EXPIRED when the colourer learnt to resolve a field against its statement's class — inside
 * DqlColouring the owner of a resolved field is now known, which is what makes `name` on
 * AllocationRule draw plain.
 *
 * <p>What keeps it true today is narrower and worth stating exactly, so nobody takes this check for a
 * stale one: the decision made here is handed a Kind and the span's text, and not the class the span
 * resolved against. Red fields are now a short piece of work rather than an impossible one — but they
 * are work, not an oversight, and until it is done a field is never red.
 *
 * <h3>Why it reaches for a private method</h3>
 *
 * <p>The public way in is {@code createRichParagraph}, which wants a text model and a started
 * toolkit to build segments that are then not publicly readable. The thing being checked is the one
 * decision — which colour, for which kind, for which name — so it is asked directly.
 *
 * @author Claude Code
 */
public final class EditorRefusalColourCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("EditorRefusalColourCheck", EditorRefusalColourCheck::checks);
    }

    private static void checks() throws Exception {
        // A vocabulary of two classes and one field, so the check owns every name it asks about.
        DqlSyntaxDecorator decorator = new DqlSyntaxDecorator(
            new DqlColouring.Vocabulary(Set.of("AllocationRule", "Book"), Set.of("name")));
        decorator.setRefusedClass("AllocationRule"::equals);

        section("A class the caller may not read is red, in the padlock's own ink");
        check("AllocationRule is drawn in the refusal red",
              Theme.badMark().equals(colourOf(decorator, DqlColouring.Kind.CLASS, "AllocationRule")));
        check("and Book, which it may read, still says it is a class",
              Theme.syntax().entity().equals(colourOf(decorator, DqlColouring.Kind.CLASS, "Book")));

        section("A field is never red, because nothing here knows whose field it is");
        check("name keeps the field colour even while a class beside it is refused",
              Theme.syntax().field().equals(colourOf(decorator, DqlColouring.Kind.FIELD, "name")));

        section("Nothing else about the span changes");
        check("a refused class is still bold, like every other coloured span",
              styleOf(decorator, DqlColouring.Kind.CLASS, "AllocationRule").isBold());
        check("and a comment is still not",
              !styleOf(decorator, DqlColouring.Kind.COMMENT, "// a comment").isBold());

        section("A decorator nobody has told anything to colours a class as a class");
        DqlSyntaxDecorator untold = new DqlSyntaxDecorator(
            new DqlColouring.Vocabulary(Set.of("AllocationRule"), Set.of()));
        check("which is what an editor built before the census arrives has to do",
              Theme.syntax().entity().equals(colourOf(untold, DqlColouring.Kind.CLASS, "AllocationRule")));
        untold.setRefusedClass(null);
        check("and handing it nothing at all does not break it either",
              Theme.syntax().entity().equals(colourOf(untold, DqlColouring.Kind.CLASS, "AllocationRule")));
    }

    private static javafx.scene.paint.Color colourOf(DqlSyntaxDecorator decorator,
                                                     DqlColouring.Kind kind, String text) throws Exception {
        return styleOf(decorator, kind, text).getTextColor();
    }

    private static StyleAttributeMap styleOf(DqlSyntaxDecorator decorator,
                                             DqlColouring.Kind kind, String text) throws Exception {
        return (StyleAttributeMap) WindowCheckSupport.call(decorator, "styleOf", kind, text);
    }
}
