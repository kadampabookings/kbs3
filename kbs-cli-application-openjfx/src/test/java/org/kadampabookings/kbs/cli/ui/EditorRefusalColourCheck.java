package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlColouring;
import jfx.incubator.scene.control.richtext.model.StyleAttributeMap;

import java.util.Set;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * A name the running caller cannot read is red in the statement pane, and which names those are.
 *
 * <h3>Two different refusals, and only one of them is red</h3>
 *
 * <p>A CLASS is red when the caller cannot read it. A FIELD is red when its own column rule refuses
 * it — bunnyApiKey on Organization, a denied column on a class the caller reads perfectly well.
 *
 * <p>A field of a class the caller cannot read at all is NOT red, and that is a decision rather than
 * an omission. Its class name is already red beside it, so the line says so once; painting every
 * field red as well would turn a refused select into a wall of red and bury the rarer signal —
 * a single denied column inside an otherwise readable statement — in the commoner one. Asserted
 * below, in the window, where that choice is actually made.
 *
 * <p>Both reds need the field RESOLVED to a class first: `name` alone names nothing, and belongs to
 * a dozen classes. A statement whose scope could not be told — an alias, a subquery — resolves no
 * fields, so none of them is red there either. That is the same timidity the colouring itself has.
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

        section("A field is red when its own column is denied, and knows whose field it is");
        decorator.setRefusedField((owner, field) ->
            "Organization".equals(owner) && "bunnyApiKey".equals(field));
        check("Organization.bunnyApiKey is drawn in the refusal red",
              Theme.badMark().equals(colourOf(decorator, DqlColouring.Kind.FIELD, "bunnyApiKey", "Organization")));
        check("while name, on the same readable class, is an ordinary field",
              Theme.syntax().field().equals(colourOf(decorator, DqlColouring.Kind.FIELD, "name", "Organization")));
        check("the same spelling on another class is a different question, and not refused",
              Theme.syntax().field().equals(colourOf(decorator, DqlColouring.Kind.FIELD, "bunnyApiKey", "Book")));

        section("A field the colourer could not resolve is never asked about");
        check("so an unscoped statement's fields keep the colour they always had",
              Theme.syntax().field().equals(colourOf(decorator, DqlColouring.Kind.FIELD, "bunnyApiKey")));

        section("Nothing else about the span changes");
        check("a refused class is still bold, like every other coloured span",
              styleOf(decorator, DqlColouring.Kind.CLASS, "AllocationRule").isBold());
        // A COMMENT IS THE ONE THAT IS NOT, and not in the way it used to not be. It was regular once,
        // which made it the one span Theme's contrast ratios did not describe; it was bold for a day;
        // it is SEMI-BOLD now, which the control can only express as a family rather than a weight. So
        // isBold() is false again, for the opposite reason, and the family is what says so.
        // BundledFontCheck owns that decision in full, both with the bundled font and without it.
        StyleAttributeMap comment = styleOf(decorator, DqlColouring.Kind.COMMENT, "// a comment");
        check("a comment is semi-bold, which is a family and not a weight: " + comment.getFontFamily(),
              comment.getFontFamily() != null && !comment.isBold());
        // BOTH THEMES, because the point of the change was that they disagreed: the light theme's note
        // has always said the comment is "grey here rather than a sixth hue", while the dark theme kept
        // a green. Asked of each in turn rather than of whichever one happens to be on.
        boolean wasDark = Theme.DARK.get();
        Theme.DARK.set(false);
        check("the light theme's comment carries no hue: " + Theme.syntax().comment(),
              hasNoHue(Theme.syntax().comment()));
        Theme.DARK.set(true);
        check("and neither does the dark theme's, which was a green until 2026-12-12: "
              + Theme.syntax().comment(), hasNoHue(Theme.syntax().comment()));
        Theme.DARK.set(wasDark);

        section("A decorator nobody has told anything to colours a class as a class");
        DqlSyntaxDecorator untold = new DqlSyntaxDecorator(
            new DqlColouring.Vocabulary(Set.of("AllocationRule"), Set.of()));
        check("which is what an editor built before the census arrives has to do",
              Theme.syntax().entity().equals(colourOf(untold, DqlColouring.Kind.CLASS, "AllocationRule")));
        untold.setRefusedClass(null);
        check("and handing it nothing at all does not break it either",
              Theme.syntax().entity().equals(colourOf(untold, DqlColouring.Kind.CLASS, "AllocationRule")));
    }

    /**
     * Whether a colour reads as grey rather than as a sixth hue beside the five that carry meaning.
     *
     * <p>Saturation, not channel equality: the light theme's #6A737D is GitHub's slightly blue grey at
     * 0.152, and an exact-grey test would call it a hue. The green it replaced in the dark theme sits
     * at 0.425, so a quarter separates them with room either side.
     */
    private static boolean hasNoHue(javafx.scene.paint.Color colour) {
        return colour.getSaturation() < 0.25;
    }

    private static javafx.scene.paint.Color colourOf(DqlSyntaxDecorator decorator,
                                                     DqlColouring.Kind kind, String text) throws Exception {
        return colourOf(decorator, kind, text, null);
    }

    private static javafx.scene.paint.Color colourOf(DqlSyntaxDecorator decorator, DqlColouring.Kind kind,
                                                     String text, String owner) throws Exception {
        return styleOf(decorator, kind, text, owner).getTextColor();
    }

    private static StyleAttributeMap styleOf(DqlSyntaxDecorator decorator,
                                             DqlColouring.Kind kind, String text) throws Exception {
        return styleOf(decorator, kind, text, null);
    }

    private static StyleAttributeMap styleOf(DqlSyntaxDecorator decorator, DqlColouring.Kind kind,
                                             String text, String owner) throws Exception {
        return (StyleAttributeMap) WindowCheckSupport.call(decorator, "styleOf", kind, text, owner);
    }
}
