package org.kadampabookings.kbs.cli.ui;

import javafx.scene.paint.Color;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The five syntax colours can be read, and can be told apart.
 *
 * <h3>The second half is the one that has already gone wrong</h3>
 *
 * <p>Contrast against the background is guarded elsewhere in this window and is guarded here too,
 * because a palette is where it is easiest to lose: the colour is chosen beside the one it replaces
 * rather than against the surface it lands on.
 *
 * <p>But on 2026-12-11 the classes were asked to be purple, and the parameters already were. In the
 * light theme the parameter violet sits at 263° and every purple worth the name for a class landed
 * between 262° and 273° — a ONE DEGREE gap at the closest. Both would have passed a contrast check
 * comfortably, both would have been perfectly legible, and the statement pane would have had two
 * roles wearing one colour with nothing anywhere to say so. The hues were traded instead, and this
 * is what holds them apart.
 *
 * <p>So: every role clears 4.5:1 on its own theme's background, and no two roles that HAVE a hue sit
 * within 25° of each other. Grey is exempt from the second rule and not from the first — the light
 * comment is grey on purpose, it is the one span saying nothing about the query, and a hue it does
 * not have cannot collide with anything.
 *
 * <h3>And the refusal red, which is not a role but lands on the same words</h3>
 *
 * <p>It went wrong a second way on 2027-01-02, which nothing here was watching. A class or field the
 * caller cannot read is painted in {@link Theme#badMark()}, beside names that are not — so that red
 * is a sixth colour in the same column, and it had drifted to 28° of hue and 3.7 points of lightness
 * from the field amber. Bruno read a column of OPEN History fields as refused ones. The field colour
 * moved for it (#FFA657 → #FFC44D, #9C5100 → #7F6000), and the last section below is what keeps it
 * moved: the red must clear every name it can be mistaken for on ONE axis by more than the 25° two
 * ordinary roles need — 35° of hue, or 10 points of lightness. The amber had neither.
 *
 * @author Claude Code
 */
public final class SyntaxPaletteCheck {

    /** What WCAG AA asks of body text, which is what a word in a statement is. */
    private static final double AA_BODY_TEXT = 4.5;

    /**
     * How far apart two hues must sit to be two colours rather than one.
     *
     * <p>Not a standard — there is none — but it is well clear of the 1° that prompted this and well
     * under the 39° the palette actually holds in both themes, so it fails on a collision and not on
     * an ordinary adjustment.
     */
    private static final double HUE_APART = 25;

    /** Below this, a colour is a grey: it has no hue to collide with. */
    private static final double HAS_A_HUE = 0.2;

    /**
     * What the refusal red needs against a name it is painted instead of, on one axis or the other.
     *
     * <p>Wider than {@link #HUE_APART} on purpose: two ordinary roles sit in different places in a
     * line and are read in sequence, while these two occupy the SAME place — one column of field
     * names, some refused and some not — and are told apart only by looking.
     *
     * <p>THE LIGHTNESS ARM IS 14 BECAUSE 10 WAS NOT ENOUGH, and only a mutation said so. Two pairs
     * had to fail this: the dark amber at 28° and 3.7 points, and the light #9C5100 at 28° and 10.4.
     * The first figure written here was 10, which the dark pair failed and the LIGHT one cleared by
     * four tenths of a point — and by ΔE2000 the light pair was the closer of the two (18.1 against
     * 25.4), so the threshold was letting the worse of them through. 14 fails both and still sits
     * under the 15.9 and 16.1 the palette now holds, the same way {@link #HUE_APART} sits under the
     * 39° of the roles: it fails a collision, not an ordinary adjustment.
     */
    private static final double REFUSAL_HUE_APART = 35, REFUSAL_LIGHTNESS_APART = 14;

    /** The roles a refused name wears this red INSTEAD of: see the field table's {@code ink()}. */
    private static final int[] PAINTED_WHEN_REFUSED = {1, 2}; // class, field

    private static final String[] ROLES = {"keyword", "class", "field", "parameter", "comment"};

    public static void main(String[] args) {
        WindowCheckSupport.run("SyntaxPaletteCheck", SyntaxPaletteCheck::checks);
    }

    private static void checks() {
        boolean was = Theme.DARK.get();
        try {
            for (boolean dark : new boolean[]{true, false}) {
                Theme.DARK.set(dark);
                Theme.Syntax palette = Theme.syntax();
                Color[] colours = {palette.keyword(), palette.entity(), palette.field(),
                                   palette.parameter(), palette.comment()};
                // The surface each is drawn on: the editor and the model lists share it.
                Color background = dark ? Color.web("#2b2b2b") : Color.WHITE;
                String where = dark ? "the dark editor" : "the light editor";

                section("Every colour can be read on " + where);
                for (int i = 0; i < ROLES.length; i++) {
                    double ratio = contrast(colours[i], background);
                    check(String.format("%s is %.2f:1", ROLES[i], ratio), ratio >= AA_BODY_TEXT);
                }
                // THE UNCOLOURED TEXT IS TEXT TOO, and it is the most of it: every comma, bracket,
                // number and operator, and any identifier the model does not know. It was the
                // faintest thing in the editor while the five above were all being measured.
                double plain = contrast(Theme.plain(), background);
                check(String.format("and so can everything the lexer did not colour: %.2f:1", plain),
                      plain >= AA_BODY_TEXT);

                section("And no two of them are the same colour on " + where);
                for (int i = 0; i < ROLES.length; i++)
                    for (int j = i + 1; j < ROLES.length; j++) {
                        if (colours[i].getSaturation() < HAS_A_HUE || colours[j].getSaturation() < HAS_A_HUE)
                            continue;
                        double apart = hueGap(colours[i], colours[j]);
                        check(String.format("%s and %s are %.0f° apart", ROLES[i], ROLES[j], apart),
                              apart >= HUE_APART);
                    }

                section("And the refusal red is none of them on " + where);
                Color refusal = Theme.badMark();
                // IT IS TEXT TOO, and on the same surface as the five: a refused name is a word in the
                // statement and a row in the field table, not a badge with a fill of its own.
                double readable = contrast(refusal, background);
                check(String.format("it can be read at all: %.2f:1", readable), readable >= AA_BODY_TEXT);
                for (int i : PAINTED_WHEN_REFUSED) {
                    double apart = hueGap(refusal, colours[i]), lighter =
                        Math.abs(lightness(refusal) - lightness(colours[i]));
                    check(String.format("a refused %s is %.0f° and %.1f points from an open one",
                                        ROLES[i], apart, lighter),
                          apart >= REFUSAL_HUE_APART || lighter >= REFUSAL_LIGHTNESS_APART);
                }
            }
        } finally {
            // RESTORED whatever happens: this check shares its JVM with nothing today, and the next
            // one to be added to this file would inherit a flipped theme if it did not.
            Theme.DARK.set(was);
        }
    }

    /**
     * HSL lightness, as a percentage, which is what the notes in {@link Theme} are written in.
     *
     * <p>JavaFX hands out HSB, where brightness is the top of the colour rather than its middle:
     * #FFC44D is 100% bright and 65% light. The palette was picked in HSL and the two disagree most
     * exactly where this check looks — a saturated colour — so it is converted rather than read off.
     */
    private static double lightness(Color c) {
        return c.getBrightness() * (2 - c.getSaturation()) / 2 * 100;
    }

    /** The shorter way round the wheel, which is the only distance that means anything here. */
    private static double hueGap(Color a, Color b) {
        double d = Math.abs(a.getHue() - b.getHue());
        return Math.min(d, 360 - d);
    }

    /** WCAG 2.1 contrast ratio. */
    private static double contrast(Color a, Color b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(Color c) {
        return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
    }

    private static double channel(double value) {
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
