package org.kadampabookings.kbs.cli.ui;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * A word on a pressed toggle can be read, in both themes.
 *
 * <h3>Why this is measured and not looked at</h3>
 *
 * <p>Because looking at it is how it got here. Modena derives a pressed ToggleButton from
 * {@code -fx-base}, which in the dark theme lands within a few percent of the bar behind it, and Raw,
 * Statement and Pin sat side by side saying nothing about which of them was on — reported from a
 * screenshot, after the same thing had already happened once on the tool bar.
 *
 * <p>Painting the pressed state fixes that and introduces the next failure, which is the one this
 * file guards: a word in the theme's ordinary #BBBBBB on a tinted background. That measures 2.91:1,
 * under the 4.5:1 WCAG AA asks of body text, and it is exactly the kind of thing that reads as "fine"
 * to whoever just chose the colour. This window has a standing precedent for that — its muted label
 * colour was reasoned about, shipped, and turned out to be 1.42:1.
 *
 * <p>So the ratio is computed from the hex the theme actually returns, in both themes, rather than
 * asserted to be some remembered string. A colour may be changed; what it may not do is stop being
 * readable.
 *
 * @author Claude Code
 */
public final class ResultToggleContrastCheck {

    /** What WCAG AA asks of body text, which is what a button's word is. */
    private static final double AA_BODY_TEXT = 4.5;

    public static void main(String[] args) {
        WindowCheckSupport.run("ResultToggleContrastCheck", ResultToggleContrastCheck::checks);
    }

    private static void checks() {
        boolean was = Theme.DARK.get();
        try {
            for (boolean dark : new boolean[]{true, false}) {
                Theme.DARK.set(dark);
                section(dark ? "Dark theme" : "Light theme");
                String ink = Theme.toolSelectedInk(), fill = Theme.toolSelected();
                double ratio = contrast(ink, fill);
                check(String.format("the word on a pressed toggle is readable on it: %s on %s is %.2f:1,"
                        + " against the %.1f:1 AA asks", ink, fill, ratio, AA_BODY_TEXT),
                    ratio >= AA_BODY_TEXT);
                // The failure this replaced: ordinary text on that same tint. Asserted as a FACT about
                // the tint, so that a lighter one chosen later cannot quietly make the old mistake fine
                // and leave this file looking like superstition.
                // Asserted as a FACT about each tint, so that a lighter one chosen later cannot quietly
                // make the old mistake fine and leave this file looking like superstition. The two
                // themes assert OPPOSITE things on purpose: dark mode is where the ordinary ink fails,
                // and light mode is where it never did -- which is why the fault was reported as "ok in
                // light mode" and why a fix that only moved a shared colour would have been wrong.
                double ordinary = contrast(dark ? "#BBBBBB" : "#333333", fill);
                check(String.format(dark
                        ? "...and stating it was the fix, not decoration: the theme's ordinary ink is"
                          + " %.2f:1 on this tint"
                        : "...and this theme was never the problem: ordinary ink is already %.2f:1 here",
                    ordinary), dark ? ordinary < AA_BODY_TEXT : ordinary >= AA_BODY_TEXT);
                check("the focus ring is a colour of its own, not the fill — focused and chosen must not"
                      + " be confusable", !Theme.focusRing().equalsIgnoreCase(fill));
            }
        } finally {
            Theme.DARK.set(was);
        }
    }

    /** WCAG 2.1 contrast ratio between two #RRGGBB colours. */
    private static double contrast(String a, String b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        double r = channel(Integer.parseInt(h.substring(0, 2), 16));
        double g = channel(Integer.parseInt(h.substring(2, 4), 16));
        double b = channel(Integer.parseInt(h.substring(4, 6), 16));
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
