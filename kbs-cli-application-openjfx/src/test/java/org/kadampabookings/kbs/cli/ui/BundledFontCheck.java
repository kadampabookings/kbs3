package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlColouring;
import jfx.incubator.scene.control.richtext.model.StyleAttributeMap;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The bundled typeface, and the one thing it buys that the platform could not give.
 *
 * <h3>What would otherwise go wrong silently</h3>
 *
 * <p><b>The font stops being bundled.</b> A resource is a file in a folder, and nothing in a build
 * fails when one goes missing: {@code getResourceAsStream} returns null, {@code Fonts} falls back to
 * "Monospaced" without a word, and the window still opens looking almost right. The semi-bold would
 * be gone and the editor would be drawing in whatever the machine has.
 *
 * <p><b>The semi-bold stops resolving.</b> It is reached by NAMING A FAMILY, and the name is JavaFX's
 * to choose -- "JetBrains Mono SemiBold", not the file's "JetBrainsMono-SemiBold". A name that stops
 * resolving does not throw: it falls back to System Regular, a proportional font, in an editor whose
 * whole case for monospace is that columns line up.
 *
 * <p><b>The fallback draws comments at regular weight.</b> That is the one outcome worse than no
 * semi-bold, because Theme's contrast ratios are measured on bold spans and do not describe a thin
 * one. The decision is asked here both ways, with the family and without.
 *
 * @author Claude Code
 */
public class BundledFontCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("BundledFontCheck", BundledFontCheck::checks);
    }

    private static void checks() {
        section("The three faces are bundled, and they loaded");
        check("the bundle loaded, so the window is not quietly on the platform's monospace",
              Fonts.bundled());
        check("the editors draw in JetBrains Mono: " + Fonts.mono(),
              "JetBrains Mono".equals(Fonts.mono()));
        check("and a semi-bold family exists to name: " + Fonts.semiBold(),
              Fonts.semiBold() != null);

        section("The semi-bold family resolves to a semi-bold face");
        javafx.scene.text.Font semi = javafx.scene.text.Font.font(Fonts.semiBold(), 13);
        check("named, it gives back a real face and not a fallback: " + semi.getName(),
              semi.getName().toLowerCase().replace(" ", "").contains("semibold"));
        check("and it is NOT the proportional System font, which is what a failed name gives",
              !semi.getName().startsWith("System"));

        section("One family, so the columns line up");
        // Two monospaced faces from different families do not share an advance width. Measured rather
        // than asserted from the family name: this is the property that matters, not the label.
        double regular = widthOf(javafx.scene.text.Font.font(Fonts.mono(), 13));
        double semiBold = widthOf(semi);
        double bold = widthOf(javafx.scene.text.Font.font(Fonts.mono(),
                               javafx.scene.text.FontWeight.BOLD, 13));
        check("regular and semi-bold advance alike: " + regular + " vs " + semiBold,
              Math.abs(regular - semiBold) < 0.01);
        check("and so does bold, so a coloured span does not shift the line: " + bold,
              Math.abs(regular - bold) < 0.01);

        section("A comment is semi-bold, and everything else is bold");
        StyleAttributeMap comment = DqlSyntaxDecorator.styleFor(DqlColouring.Kind.COMMENT,
            Theme.syntax().comment(), Fonts.semiBold());
        check("the comment carries the semi-bold family",
              Fonts.semiBold().equals(comment.getFontFamily()));
        check("and is not ALSO bold, which would make it the heaviest thing on the line",
              !comment.isBold());
        StyleAttributeMap keyword = DqlSyntaxDecorator.styleFor(DqlColouring.Kind.KEYWORD,
            Theme.syntax().keyword(), Fonts.semiBold());
        check("a keyword is bold", keyword.isBold());
        // THIS ONCE ASSERTED THE OPPOSITE, and the opposite was the bug: "takes no family of its own,
        // so it draws in the editor's" is a reasonable-sounding sentence that is simply false. A run
        // with no family does not draw in the editor's font; it draws in a default, which is
        // proportional. See everySpanAdvancesAlike below for the measurements.
        check("and names that family, because a bold run does NOT inherit the editor's",
              Fonts.mono().equals(keyword.getFontFamily()));

        section("Without the bundle, a comment is bold — never regular");
        StyleAttributeMap fallback = DqlSyntaxDecorator.styleFor(DqlColouring.Kind.COMMENT,
            Theme.syntax().comment(), null);
        check("no semi-bold family means bold, not a thin span the palette does not describe",
              fallback.isBold());
        check("and the fallback family is named too — 'Monospaced' is a family like any other, and"
              + " leaving it unnamed is what sent a bold run to a proportional default",
              Fonts.mono().equals(fallback.getFontFamily()));
        check("the colour is the same either way — the grey is what makes it recede",
              Theme.syntax().comment().equals(fallback.getTextColor()));

        section("Every span advances like the editor's font, measured and not assumed");
        everySpanAdvancesAlike();
    }

    /**
     * Every span style advances like the editor's own font.
     *
     * <h4>The bug this exists for</h4>
     *
     * <p>A bold run does NOT inherit the control's font family. {@code setBold(true)} on its own
     * resolves against a default, and once the base font is a real family that default is
     * PROPORTIONAL: measured at 15pt over twenty M's, plain 8.90 px/char, setBold alone 12.40, setBold
     * with the family named 8.90. In running text it showed up as the opposite -- lowercase words drawn
     * TIGHT, coloured words sitting closer together than the white ones around them, in an editor whose
     * whole case for monospace is that columns line up.
     *
     * <p>It had always been true and was invisible: the base used to be the logical name "Monospaced",
     * whose default bold is also monospaced (9.00 against 8.90), so every coloured span was already
     * resolving to another font and nothing could tell. Bundling a real family is what exposed it.
     *
     * <p>Every structural check in this suite passed throughout. What found it was a person looking at
     * the window, which is why the assertion below is about MEASURED WIDTH and not about attributes.
     */
    private static void everySpanAdvancesAlike() {
        double base = widthOf(javafx.scene.text.Font.font(Fonts.mono(), 15));
        for (DqlColouring.Kind kind : DqlColouring.Kind.values()) {
            StyleAttributeMap style = DqlSyntaxDecorator.styleFor(kind, Theme.plain(), Fonts.semiBold());
            check(kind + " names its font family, rather than leaving it to a default",
                  style.getFontFamily() != null);
            javafx.scene.text.Font font = javafx.scene.text.Font.font(style.getFontFamily(),
                style.isBold() ? javafx.scene.text.FontWeight.BOLD : javafx.scene.text.FontWeight.NORMAL,
                15);
            double width = widthOf(font);
            check(kind + " advances like the editor's own font: " + width + " vs " + base,
                  Math.abs(width - base) < 1);
        }
    }

    /** The advance width of one character, which is the whole point of a monospaced family. */
    private static double widthOf(javafx.scene.text.Font font) {
        javafx.scene.text.Text ruler = new javafx.scene.text.Text("MMMMMMMMMM");
        ruler.setFont(font);
        return Math.round(ruler.getLayoutBounds().getWidth() * 100) / 100.0;
    }
}
