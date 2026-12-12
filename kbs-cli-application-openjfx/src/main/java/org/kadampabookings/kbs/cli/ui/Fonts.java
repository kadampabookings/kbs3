package org.kadampabookings.kbs.cli.ui;

import javafx.scene.text.Font;

import java.io.InputStream;

/**
 * The window's typeface, bundled rather than borrowed from whatever the machine happens to have.
 *
 * <h3>Why a font is in this repository at all</h3>
 *
 * <p>A SEMI-BOLD was wanted for comments, and there is no other way to get one. The rich text control
 * has exactly two weights -- {@code setBold(true)} or nothing -- so the only route to a third is to
 * name a FONT FAMILY that is itself semi-bold. Probed on 2026-12-12: no monospaced family on this
 * machine has a semibold or medium face (Menlo, Andale Mono, PT Mono, Monospaced), and every attempt
 * to name one fell back to System Regular, which is a PROPORTIONAL font in a code editor.
 *
 * <p>JetBrains Mono has one, and JavaFX exposes it as a family of its own: "JetBrains Mono SemiBold",
 * which is exactly the shape {@code setFontFamily} takes.
 *
 * <h3>Why all three faces, and why they cannot be mixed with anything else</h3>
 *
 * <p>Regular for text no span claims, SemiBold for comments, Bold for every coloured span. They must
 * come from ONE family: two monospaced faces from different families do not share an advance width,
 * so a comment in JetBrains Mono beside Menlo everywhere else would put the columns out -- in an
 * editor whose whole argument for monospace is that columns line up.
 *
 * <p>Bundled under the SIL Open Font License 1.1 (JetBrains Mono 2.304), whose terms permit exactly
 * this and require the licence to travel with the files: it is beside them, in OFL.txt.
 *
 * <h3>What happens when they do not load</h3>
 *
 * <p>The window falls back to "Monospaced" and says nothing: a tool that refuses to open because a
 * font is missing would be worse than one that looks ordinary. {@link #semiBold()} then returns null,
 * which is the decorator's signal to draw comments bold like everything else rather than at a regular
 * weight the palette's contrast measurements do not hold for.
 *
 * @author Claude Code
 */
final class Fonts {

    /** JavaFX's own logical monospace, whatever the platform maps it to. */
    private static final String FALLBACK = "Monospaced";

    private static final String BASE;
    private static final String SEMI_BOLD;

    static {
        // All three or none. A Regular that loaded beside a SemiBold that did not would give comments
        // the fallback's advance width, which is the column misalignment this class exists to avoid.
        String regular = load("JetBrainsMono-Regular.ttf");
        String semiBold = load("JetBrainsMono-SemiBold.ttf");
        String bold = load("JetBrainsMono-Bold.ttf");
        boolean complete = regular != null && semiBold != null && bold != null;
        BASE = complete ? regular : FALLBACK;
        SEMI_BOLD = complete ? semiBold : null;
    }

    private Fonts() {
    }

    /** The family the editors draw in. Never null: the fallback stands in. */
    static String mono() {
        return BASE;
    }

    /** The semi-bold family, or NULL when the bundle did not load and there is no third weight. */
    static String semiBold() {
        return SEMI_BOLD;
    }

    /** Whether the window is drawing in the bundled face rather than the platform's monospace. */
    static boolean bundled() {
        return SEMI_BOLD != null;
    }

    /**
     * Loads one face and returns the family JavaFX filed it under.
     *
     * <p>The family is READ BACK rather than assumed: JavaFX decides what to call a face, and it does
     * not always keep the name in the file. The semi-bold is the case in point -- it becomes a family
     * of its own, "JetBrains Mono SemiBold", while Regular and Bold are two faces of "JetBrains Mono".
     * Asking the loaded font is the only way to know which.
     */
    private static String load(String file) {
        try (InputStream in = Fonts.class.getResourceAsStream("fonts/" + file)) {
            if (in == null)
                return null;
            Font font = Font.loadFont(in, 12);
            return font == null ? null : font.getFamily();
        } catch (Exception e) {
            // Deliberately quiet, and deliberately not fatal: see the class note.
            return null;
        }
    }
}
