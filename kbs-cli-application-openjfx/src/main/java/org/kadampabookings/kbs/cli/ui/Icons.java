package org.kadampabookings.kbs.cli.ui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * The handful of icons this window wears, as {@link SVGPath}s.
 *
 * <h3>Where the shapes come from, and why not a font</h3>
 *
 * <p>The path data is <b>lucide</b>'s, copied from the {@code lucide-react} the React back office already
 * uses, so the window's Run and Analyze read as the same tool as {@code /monitor} — whose Analyze button
 * is this same {@code FlaskConical}. lucide is ISC licensed and the Feather-derived parts MIT, both of
 * which permit this; the version the shapes were taken from is named on each constant.
 *
 * <p>An icon FONT was the other candidate, and {@code webfx-extras-fonticons-feather} is sitting in the
 * workspace unused. It works on this target — the {@code .woff} loads despite OpenJFX's loader being
 * documented as TTF/OTF, and registers as family {@code FeatherIcons} — but it does not resolve by itself
 * here, because its {@code @font-face} lives in a WebFX-generated {@code main.css} that this executable
 * does not have (it logs "main.css not found"; the back office and front office both ship one). That is
 * fixable. What is not fixable is that <b>Feather has no flask</b>: 286 glyphs, and the nearest Analyze
 * icons are a pulse line or a lightning bolt. A font remains the better answer the day this window wants
 * twenty icons; for two, it would cost a module and a generated stylesheet to arrive at a different
 * picture from the one being matched.
 *
 * <h3>Stroke width is deliberately left to scale</h3>
 *
 * <p>lucide draws at stroke 2 in a 24-unit box, so scaling to 16px thins the stroke to about 1.3 — which
 * is exactly what the browser shows at that size, and therefore what /monitor looks like. Compensating
 * the stroke back up to 2 would make these heavier than the icons they are matching.
 *
 * @author Claude Code
 */
final class Icons {

    /** lucide-react v0.474.0 "play" — a polygon there ("6 3 20 12 6 21 6 3"), closed into a path here. */
    private static final String[] PLAY = {"M6 3 L20 12 L6 21 Z"};

    /** lucide-react v0.474.0 "flask-conical" — the icon /monitor's Analyze button uses. */
    private static final String[] FLASK_CONICAL = {
        "M14 2v6a2 2 0 0 0 .245.96l5.51 10.08A2 2 0 0 1 18 22H6a2 2 0 0 1-1.755-2.96l5.51-10.08A2 2 0 0 0 10 8V2",
        "M6.453 15h11.094",
        "M8.5 2h7"};

    /**
     * lucide-react v0.474.0 "copy".
     *
     * <p>Two shapes there, and the first is a {@code <rect>} rather than a path:
     * {@code x=8 y=8 w=14 h=14 rx=2 ry=2}. {@link SVGPath} draws path data only, so the rectangle is
     * written out here -- top edge from the corner radius to the far one, a quarter-arc at each corner.
     * The same hand-conversion {@link #PLAY} needed for its polygon, and the reason both constants say
     * what the original was: the data is lucide's, the spelling is not, so a later diff against lucide
     * will not match character for character and should not be expected to.
     */
    private static final String[] COPY = {
        "M10 8 h10 a2 2 0 0 1 2 2 v10 a2 2 0 0 1 -2 2 h-10 a2 2 0 0 1 -2 -2 v-10 a2 2 0 0 1 2 -2 z",
        "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"};

    /** What button text is drawn in, so an icon beside it does not read as a different kind of thing. */
    static final Color INK = Color.web("#333333");

    private Icons() {
    }

    /** Run: a filled triangle, because lucide draws play solid while the rest of the set is outlined. */
    static Node play(double size) {
        return icon(size, true, PLAY);
    }

    /** Analyze: the conical flask, the same shape as the back office's Analyze. */
    static Node flask(double size) {
        return icon(size, false, FLASK_CONICAL);
    }

    /** Copy: two sheets, outlined like the rest of the set. */
    static Node copy(double size) {
        return icon(size, false, COPY);
    }

    /**
     * One icon, scaled from lucide's 24-unit box into a square of {@code size}.
     *
     * <p>The {@link StackPane} is not decoration: a scaled {@link Group} keeps the layout bounds of its
     * unscaled contents, so dropping one straight into a button reserves 24px and draws 16, leaving the
     * label pushed away from a picture that no longer reaches it. The holder is pinned to the drawn size
     * and centres the group inside it.
     *
     * <p>No colour parameter. A disabled JavaFX control fades its whole graphic with it, so one ink that
     * matches the button text is right in both states, and a second colour would only be a second thing
     * to keep in step with the theme.
     */
    private static Node icon(double size, boolean filled, String... paths) {
        Group group = new Group();
        for (String data : paths) {
            SVGPath path = new SVGPath();
            path.setContent(data);
            path.setFill(filled ? INK : null);
            path.setStroke(INK);
            path.setStrokeWidth(2);
            path.setStrokeLineCap(StrokeLineCap.ROUND);     // lucide's own round caps and joins; without
            path.setStrokeLineJoin(StrokeLineJoin.ROUND);   // them the flask's neck ends in hard corners
            group.getChildren().add(path);
        }
        double scale = size / 24;
        group.setScaleX(scale);
        group.setScaleY(scale);
        StackPane holder = new StackPane(group);
        holder.setMinSize(size, size);
        holder.setPrefSize(size, size);
        holder.setMaxSize(size, size);
        return holder;
    }
}
