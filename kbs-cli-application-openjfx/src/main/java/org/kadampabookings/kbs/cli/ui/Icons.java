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

    /**
     * lucide-react v0.474.0 "pin" — the marker on a result tab that Run must not overwrite.
     *
     * <p>Copied from {@code kbs3-react/node_modules/lucide-react/dist/esm/icons/pin.js}, the same
     * package and the same version the rest of this set came from, so this one needs no hand-conversion
     * and WILL diff against lucide character for character — unlike the constants above that began as a
     * {@code <rect>} or a {@code <polygon>}.
     */
    private static final String[] PIN = {
        "M12 17v5",
        "M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2"
        + " 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1"
        + " 1 0 0 1 1 1z"};

    /**
     * lucide-react v0.474.0 "code" — shows the statement a result came from.
     *
     * <p>Two {@code <polyline>}s there ({@code "16 18 22 12 16 6"} and {@code "8 6 2 12 8 18"}), written
     * out as path data here. The same hand-conversion {@link #PLAY} needed, and OPEN rather than closed:
     * a polyline is not a polygon, so neither ends in {@code Z} — closing them would draw two filled
     * triangles instead of two chevrons.
     */
    private static final String[] CODE = {
        "M16 18 L22 12 L16 6",
        "M8 6 L2 12 L8 18"};

    /**
     * lucide-react v0.474.0 "rotate-cw" — asks a tab's own statement again.
     *
     * <p>Path data in the original, so unlike {@link #PLAY} and {@link #CODE} there is nothing to
     * convert and this will diff against lucide character for character. "rotate-cw" rather than
     * "refresh-cw": one arrow is a repeat, two circling arrows read as a sync.
     */
    private static final String[] ROTATE_CW = {
        "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8",
        "M21 3v5h-5"};

    /**
     * lucide-react v0.474.0 "shield" — the read-scope probes and the scenarios over them.
     *
     * <p>Path data in the original, so nothing is converted. Copied from
     * {@code kbs3-react/node_modules/lucide-react/dist/esm/icons/shield.js}.
     *
     * <p>This was {@code list-checks}, on the argument that the tool ASKS and judges, and that a shield
     * would claim the answers are reassuring before anybody has run them. The overclaiming worry is
     * real and it is why this is the PLAIN shield and never {@code shield-check}: a tick would say the
     * controls hold, which is exactly what this panel exists to find out and currently answers "not
     * everywhere". But a rail icon names a subject rather than asserting a state — the gear does not
     * claim the settings are right — and every scenario here is about who may read what. Against that,
     * a checklist reads as a to-do list, which in a three-icon rail is the more misleading of the two.
     */
    private static final String[] SHIELD = {
        "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2"
        + " 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z"};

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

    /**
     * lucide-react v0.474.0 "component" — the Domain tool's icon in the vertical bar.
     *
     * <p>Four diamonds, not lucide's "database". The panel itself says in its own caveat that it shows
     * THE MODEL AND NOT THE DATABASE — a table with no entity is absent from it — so a drum would
     * advertise the exact thing the panel spends a paragraph denying. "boxes" was the other candidate and
     * is twelve paths, which is a thicket at the 18px a tool bar gives it.
     */
    private static final String[] COMPONENT = {
        "M15.536 11.293a1 1 0 0 0 0 1.414l2.376 2.377a1 1 0 0 0 1.414 0l2.377-2.377a1 1 0 0 0 0-1.414l-2.377-2.377a1 1 0 0 0-1.414 0z",
        "M2.297 11.293a1 1 0 0 0 0 1.414l2.377 2.377a1 1 0 0 0 1.414 0l2.377-2.377a1 1 0 0 0 0-1.414L6.088 8.916a1 1 0 0 0-1.414 0z",
        "M8.916 17.912a1 1 0 0 0 0 1.415l2.377 2.376a1 1 0 0 0 1.414 0l2.377-2.376a1 1 0 0 0 0-1.415l-2.377-2.376a1 1 0 0 0-1.414 0z",
        "M8.916 4.674a1 1 0 0 0 0 1.414l2.377 2.376a1 1 0 0 0 1.414 0l2.377-2.376a1 1 0 0 0 0-1.414l-2.377-2.377a1 1 0 0 0-1.414 0z"};

    /**
     * lucide-react v0.474.0 "panel-left-close" — the panel's own "put me away" button.
     *
     * <p>Its {@code <rect x=3 y=3 w=18 h=18 rx=2>} is written out as a path for the reason {@link #COPY}
     * explains.
     */
    private static final String[] PANEL_LEFT_CLOSE = {
        "M5 3 h14 a2 2 0 0 1 2 2 v14 a2 2 0 0 1 -2 2 h-14 a2 2 0 0 1 -2 -2 v-14 a2 2 0 0 1 2 -2 z",
        "M9 3v18",
        "m16 15-3-3 3-3"};

    /**
     * lucide-react v0.474.0 "table" — a result read as rows and columns.
     *
     * <p>Its {@code <rect x=3 y=3 w=18 h=18 rx=2>} is written out as a path for the reason {@link #COPY}
     * explains — the same frame {@link #PANEL_LEFT_CLOSE} uses, with lucide's own ruling inside it.
     *
     * <p>Worn by BOTH table segments, which is deliberate: the drawn table and the raw one are the same
     * shape of answer read two ways, and giving one of them a different glyph would claim a difference
     * in kind that is not there. The word beside it is what distinguishes them, and in a segmented
     * control the word is always on screen.
     */
    private static final String[] TABLE = {
        "M5 3 h14 a2 2 0 0 1 2 2 v14 a2 2 0 0 1 -2 2 h-14 a2 2 0 0 1 -2 -2 v-14 a2 2 0 0 1 2 -2 z",
        "M12 3v18",
        "M3 9h18",
        "M3 15h18"};

    /**
     * lucide-react v0.474.0 "list-tree" — the same answer read as a graph.
     *
     * <p>Three rows with two of them indented behind an elbow: the indent IS the icon, because what the
     * tree offers over the table is depth. A glyph of three flat rows would be the list icon again, and
     * would say the same thing as the table beside it.
     */
    private static final String[] LIST_TREE = {
        "M21 12h-8",
        "M21 6H8",
        "M21 18h-8",
        "M3 6v4c0 1.1.9 2 2 2h3",
        "M3 10v6c0 1.1.9 2 2 2h3"};

    /**
     * lucide-react v0.474.0 "server" — beside the field naming which server everything talks to.
     *
     * <p>Two {@code <rect>}s written out as paths, as {@link #COPY} explains. Its two indicator lights are
     * {@code <line>}s of length 0.01 in lucide, which draw as dots only because the stroke has round
     * caps — kept as the same hair-length segments here rather than "tidied" into something with extent,
     * since a zero-length round-capped stroke IS the circle lucide intends.
     */
    /**
     * lucide-react v0.474.0 "globe" — the other door: the server's HTTP surface.
     *
     * <p>Copied from {@code kbs3-react/node_modules/lucide-react/dist/esm/icons/globe.js}, whose first
     * element is a {@code <circle cx=12 cy=12 r=10>}; as {@link #USER}'s does, it becomes the two
     * half-arcs a path needs. The other two are lucide's own data and will diff against it character
     * for character.
     *
     * <p>A GLOBE RATHER THAN A SECOND SERVER: the rail already spends {@link #SERVER} on the bus
     * endpoints, and the point of the two panels sitting next to each other is that they are different
     * doors into the same machine. One mark, one meaning.
     */
    private static final String[] GLOBE = {
        "M12 2 a10 10 0 0 1 0 20 a10 10 0 0 1 0 -20 z",
        "M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20",
        "M2 12h20"};

    private static final String[] SERVER = {
        "M4 2 h16 a2 2 0 0 1 2 2 v4 a2 2 0 0 1 -2 2 h-16 a2 2 0 0 1 -2 -2 v-4 a2 2 0 0 1 2 -2 z",
        "M4 14 h16 a2 2 0 0 1 2 2 v4 a2 2 0 0 1 -2 2 h-16 a2 2 0 0 1 -2 -2 v-4 a2 2 0 0 1 2 -2 z",
        "M6 6 h0.01",
        "M6 18 h0.01"};

    /**
     * lucide-react v0.474.0 "radar" — the sweep: every root in the model, asked and compared.
     *
     * <p>Copied from {@code kbs3-react/node_modules/lucide-react/dist/esm/icons/radar.js}. Its
     * {@code <circle cx=12 cy=12 r=2>} becomes the two half-arcs a path needs, as {@link #USER}'s does;
     * everything else is lucide's own path data and will diff against it character for character.
     *
     * <p><b>A subject, not a state</b>, which is the rule the plain {@link #SHIELD} was chosen under and
     * for the same reason: a radar sweeps, and says nothing about whether what it finds is reassuring.
     * {@code scan-search} was the alternative and claims less accurately — this does not look for a
     * thing somebody named, it asks every root there is, which is the entire argument for it existing.
     * {@code git-compare} names the diff, which is only half of what the panel does and the half that
     * cannot happen on a first run.
     */
    private static final String[] RADAR = {
        "M19.07 4.93A10 10 0 0 0 6.99 3.34",
        "M4 6h.01",
        "M2.29 9.62A10 10 0 1 0 21.31 8.35",
        "M16.24 7.76A6 6 0 1 0 8.23 16.67",
        "M12 18h.01",
        "M17.99 11.66A6 6 0 0 1 15.77 16.67",
        "M14 12 a2 2 0 1 1 -4 0 a2 2 0 1 1 4 0",
        "m13.41 10.59 5.66-5.66"};

    /** lucide-react v0.474.0 "log-out" — its {@code <polyline>} is open, so the arrow head is not closed. */
    private static final String[] LOG_OUT = {
        "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
        "M16 17 L21 12 L16 7",
        "M21 12 H9"};

    /**
     * lucide-react v0.474.0 "user" — a slot with a live session, in the "as" picker.
     *
     * <p>Its {@code <circle cx=12 cy=7 r=4>} becomes the two half-arcs a path needs to draw a circle.
     */
    private static final String[] USER = {
        "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
        "M16 7 a4 4 0 1 1 -8 0 a4 4 0 1 1 8 0"};

    /**
     * lucide-react v0.474.0 "venetian-mask" — the anonymous caller.
     *
     * <p>Not "user", because the row is explicitly NOT a user: it reads "anonymous (no session)" and the
     * status line calls what it does "read with NO session". That distinction is most of what this tool
     * is for, so the picker should not spell it with the same glyph as a signed-in slot. And not
     * "user-x" either, which reads as "remove this user" — anonymous here is a deliberate, ordinary
     * choice (what can a signed-out visitor see?), not a disabled or deleted anything.
     */
    private static final String[] VENETIAN_MASK = {
        "M18 11c-1.5 0-2.5.5-3 2",
        "M4 6a2 2 0 0 0-2 2v4a5 5 0 0 0 5 5 8 8 0 0 1 5 2 8 8 0 0 1 5-2 5 5 0 0 0 5-5V8a2 2 0 0 0-2-2h-3a8 8 0 0 0-5 2 8 8 0 0 0-5-2z",
        "M6 11c1.5 0 2.5.5 3 2"};

    /** lucide-react v0.474.0 "log-in" — the row that opens the sign-in dialog rather than choosing a caller. */
    private static final String[] LOG_IN = {
        "M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4",
        "M10 17 L15 12 L10 7",
        "M15 12 H3"};

    /**
     * What button text is drawn in, so an icon beside it does not read as a different kind of thing.
     *
     * <p>{@link Theme#INK} and not a constant, because an icon built once must follow the theme. Each
     * path BINDS to it rather than reading it, so flipping to dark repaints every icon already on screen
     * without anything having to go and find them.
     */

    /**
     * lucide-react v0.474.0 "trash-2" — forgetting one remembered statement, or all of them.
     *
     * <p>The lidded bin rather than the plain one, because what it removes does not go anywhere it can
     * be fetched back from: the row and the values bound to it are deleted from the file outright.
     */
    /** lucide "star" — the Favourites tool, and the keep button on a History row. */
    /**
     * lucide-react v0.474.0 "list" — the fields a class holds.
     *
     * <p>Copied from {@code kbs3-react/node_modules/lucide-react/dist/esm/icons/list.js}, and will
     * diff against it character for character. The three {@code h.01} strokes are lucide's own way of
     * drawing a dot, and they depend on the round cap this file sets for every glyph.
     *
     * <p><b>A list, not a table</b>, though the tab holds a TableView: {@code table} is a grid of
     * cells and what is being named here is the names down its first column. Beside a star and a
     * clock it also has to read at 13px, where a four-line grid is a smudge.
     */
    private static final String[] LIST = {
        "M3 12h.01",
        "M3 18h.01",
        "M3 6h.01",
        "M8 12h13",
        "M8 18h13",
        "M8 6h13"};

    private static final String[] STAR = {
        "M11.525 2.295a.53.53 0 0 1 .95 0l2.31 4.679a2.123 2.123 0 0 0 1.595 1.16l5.166.756a.53.53 0"
        + " 0 1 .294.904l-3.736 3.638a2.123 2.123 0 0 0-.611 1.878l.882 5.14a.53.53 0 0"
        + " 1-.771.56l-4.618-2.428a2.122 2.122 0 0 0-1.973 0L6.396 21.01a.53.53 0 0"
        + " 1-.77-.56l.881-5.139a2.122 2.122 0 0 0-.611-1.879L2.16 9.795a.53.53 0 0 1"
        + " .294-.906l5.165-.755a2.122 2.122 0 0 0 1.597-1.16z"
    };

    private static final String[] TRASH = {
        "M3 6h18",
        "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
        "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
        "M10 11v6",
        "M14 11v6"};

    /**
     * lucide-react v0.474.0 "history" — a clock whose arrow turns back, for the statements already run.
     *
     * <p>Names a SUBJECT, as the other tools' glyphs do: time passed, not an action offered. A clock
     * alone would have said "timeout", which this window also has and means something else by.
     */
    private static final String[] HISTORY = {
        "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
        "M3 3v5h5",
        "M12 7v5l4 2"};

    /** lucide-react v0.474.0 "settings" — the gear, with its {@code <circle cx=12 cy=12 r=3>} written out. */
    private static final String[] SETTINGS = {
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M15 12 a3 3 0 1 1 -6 0 a3 3 0 1 1 6 0"};

    /**
     * lucide-react v0.474.0 "lock" and "lock-open" — the declared visibility of one root, in the Domain
     * list and nowhere else.
     *
     * <p>Both begin as a {@code <rect width=18 height=11 x=3 y=11 rx=2 ry=2>}, hand-converted the way
     * {@link #SETTINGS}'s circle was: start at {@code (x+rx, y)} and walk the four sides, each corner a
     * 2-unit arc. The shackle is the part that differs — closed, it comes back down to {@code v4};
     * open, it stops at {@code 9.9-1}, which is lucide's own asymmetry and not a truncation.
     *
     * <p><b>The glyph carries the DECLARATION, never the measurement.</b> The count beside it already
     * says what was read; a lock that repeated that would be a second copy of one fact and no copy of
     * the other. See {@code VisibilityMark}, which is the only place either is turned into a picture.
     */
    private static final String[] LOCK_BODY = {
        "M5 11 h14 a2 2 0 0 1 2 2 v7 a2 2 0 0 1 -2 2 h-14 a2 2 0 0 1 -2 -2 v-7 a2 2 0 0 1 2 -2 Z"};

    private static final String[] LOCK = {LOCK_BODY[0], "M7 11V7a5 5 0 0 1 10 0v4"};

    private static final String[] LOCK_OPEN = {LOCK_BODY[0], "M7 11V7a5 5 0 0 1 9.9-1"};
    // A ban, not a padlock. The padlock is the READ verdict in the column beside it, and the same glyph
    // in two columns meaning two different questions is how a reader learns to misread both.
    private static final String[] BAN = {
        "M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20",
        "M4.9 4.9 19.1 19.1"};

    /**
     * lucide-react v0.474.0 "circle-help" — a root the declaration says NOTHING about.
     *
     * <p>Deliberately not a lock in any colour. "Nobody has said" is not an expectation that can agree
     * or disagree with a measurement, and it is the one state the sweep REFUSES on — the Food/FoodGroup
     * case. Drawn as a different shape so it cannot be read as a quiet verdict.
     *
     * <p>Its {@code <circle cx=12 cy=12 r=10>} is written out in {@link #SETTINGS}'s form, and
     * {@code M12 17h.01} is a zero-length segment that the round cap draws as the question mark's dot.
     */
    /**
     * lucide-react v0.474.0 "eye" — the Read tab of the Scope view.
     *
     * <p>The circle is drawn as two half-arcs, as every circle in this file is: lucide gives it as a
     * {@code <circle>} element, and an SVGPath takes path data only.
     */
    private static final String[] EYE = {
        "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0"
        + " 1-19.876 0",
        "M15 12 a3 3 0 1 1 -6 0 a3 3 0 1 1 6 0"};

    /**
     * lucide-react v0.474.0 "pen-line" — the Write tab of the Scope view.
     *
     * <p>It replaced the conical flask on 2026-12-11. The flask means ANALYZE here and in the back
     * office, so on the writing tab it said nothing true; Bruno asked what it had to do with writing,
     * which is the right question. A pen draws on the thing it touches, which is the distinction the
     * two tabs exist to make.
     */
    private static final String[] PEN_LINE = {
        "M12 20h9",
        "M16.376 3.622a1 1 0 0 1 3.002 3.002L7.368 18.635a2 2 0 0 1-.855.506l-2.872.838a.5.5 0 0"
        + " 1-.62-.62l.838-2.872a2 2 0 0 1 .506-.854z"};

    private static final String[] CIRCLE_HELP = {
        "M22 12 a10 10 0 1 1 -20 0 a10 10 0 1 1 20 0",
        "M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3",
        "M12 17h.01"};

    /**
     * lucide-react v0.474.0 "circle-minus" — a root this judgement deliberately does not reach.
     *
     * <p>The opposite of {@link #CIRCLE_HELP} and easy to confuse with it, which is why they are
     * different shapes: this one means somebody DID decide — `reviewed`, governed by its own scope —
     * or that the caller on screen is one the declaration does not judge for this root yet. A gap in
     * the file and a deliberate abstention must not look alike.
     */
    /**
     * The letter i in a circle: lucide's "info", the same circle the two above draw.
     *
     * <p>The dot is a zero-length segment — "h.01" — and not a tiny circle, which is how lucide draws
     * every dot in this set; it survives scaling because the stroke cap rounds it, so the glyph does not
     * need a second shape for one pixel.
     */
    private static final String[] CIRCLE_INFO = {
        "M22 12 a10 10 0 1 1 -20 0 a10 10 0 1 1 20 0",
        "M12 16v-4",
        "M12 8h.01"};

    private static final String[] CIRCLE_MINUS = {
        "M22 12 a10 10 0 1 1 -20 0 a10 10 0 1 1 20 0",
        "M8 12h8"};

    /**
     * lucide-react v0.474.0 "loader-circle" — something is in flight, and the window is waiting on it.
     *
     * <p>Path data in the original, so like {@link #ROTATE_CW} this will diff against lucide character
     * for character. Three quarters of a circle: the GAP is the whole icon, because a shape that is
     * rotationally symmetric cannot be seen to turn, and a spinner that cannot be seen to turn is a
     * decoration that says nothing.
     *
     * <p>Not {@code ROTATE_CW}, which is the Rerun button's arrow and already means "ask again". Two
     * controls three inches apart must not wear the same picture for "press me" and "wait".
     */
    private static final String[] LOADER_CIRCLE = {"M21 12a9 9 0 1 1-6.219-8.56"};

    /**
     * lucide-react v0.474.0 "save" — sends the waiting changes to the database.
     *
     * <p>Path data in the original, so this diffs against lucide character for character. The floppy
     * disk is an odd picture for a database write in 2026 and it is still the one every reader knows
     * for "commit what I typed"; the alternatives say something else — a cloud is an upload, a check
     * is "this is correct", and an arrow into a tray is an import.
     */
    private static final String[] SAVE = {
        "M15.2 3a2 2 0 0 1 1.4.6l3.8 3.8a2 2 0 0 1 .6 1.4V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        "M17 21v-7a1 1 0 0 0-1-1H8a1 1 0 0 0-1 1v7",
        "M7 3v4a1 1 0 0 0 1 1h7"};

    /**
     * lucide-react v0.474.0 "undo-2" — puts the typed values back to what was read.
     *
     * <p><b>Not an X.</b> The button beside Save does not dismiss anything: it restores every cell to
     * the value the answer arrived with, which is what an undo arrow says and what a close cross does
     * not. The pair then reads as "send it" against "put it back" rather than "yes" against "no".
     */
    private static final String[] UNDO_2 = {
        "M9 14 4 9l5-5",
        "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5a5.5 5.5 0 0 1-5.5 5.5H11"};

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

    /** Which server the window talks to. */
    static Node server(double size) {
        return icon(size, false, SERVER);
    }

    /** The server's HTTP routes: the door the bus does not go through. */
    static Node globe(double size) {
        return icon(size, false, GLOBE);
    }

    /** Sign out of the chosen slot. */
    static Node signOut(double size) {
        return icon(size, false, LOG_OUT);
    }

    /** A slot holding a live session, in the colour that says so. */
    static Node userLive(double size) {
        return icon(size, false, Theme.LIVE, USER);
    }

    /** A slot that is only remembered: the same figure, quietened, with no session behind it. */
    static Node userExpired(double size) {
        return icon(size, false, Theme.EXPIRED, USER);
    }

    /** The visitor with no session at all. */
    static Node anonymous(double size) {
        return icon(size, false, VENETIAN_MASK);
    }

    /** Save: send the changes waiting in a grid to the database. */
    static Node save(double size) {
        return icon(size, false, SAVE);
    }

    /** Cancel: put every edited cell back to what the answer held. */
    static Node undo(double size) {
        return icon(size, false, UNDO_2);
    }

    /** The picker row that opens the sign-in dialog. */
    static Node signIn(double size) {
        return icon(size, false, LOG_IN);
    }

    /**
     * Keeping a statement. Hollow when it is not kept, SOLID when it is.
     *
     * <p>Two states in one glyph, because the button both says what is true and offers to change it.
     * A star that looked the same either way would make "keep this" and "stop keeping this" the same
     * click with no way to tell which you were about to make.
     */
    static Node list(double size) {
        return icon(size, false, LIST);
    }

    static Node star(double size, boolean kept) {
        return icon(size, kept, STAR);
    }

    /** The Favourites tool, in the vertical bar on the left. */
    static Node star(double size) {
        return icon(size, false, STAR);
    }

    /** Forgetting a remembered statement, in the History panel. */
    static Node trash(double size) {
        return icon(size, false, TRASH);
    }

    /** The History tool, in the vertical bar on the left. */
    static Node history(double size) {
        return icon(size, false, HISTORY);
    }

    /** The Settings tool, in the vertical bar on the left. */
    static Node settings(double size) {
        return icon(size, false, SETTINGS);
    }

    /** The Domain tool, in the vertical bar on the left. */
    static Node domain(double size) {
        return icon(size, false, COMPONENT);
    }

    /**
     * The Scope tool: the curated cases, read and write, and the scenarios that run groups of them.
     *
     * <p><b>The shield is back here, where it was before 2026-12-11.</b> It was swapped with the
     * sweep's radar that day, and put back the next: the wish behind the request was to move the SWEEP
     * TOOL up the rail, not to move the glyphs, and swapping the glyphs was a misreading of it. The
     * rail now reads domain, sweep, scope, settings, and the shield marks Scope.
     *
     * <p>Both glyphs were picked to name a SUBJECT and not a state, and that holds either way round —
     * see {@link #SHIELD} and {@link #RADAR}, whose notes argue it at length. That is what made the
     * swap defensible for a day and what made putting it back cost nothing.
     */
    static Node probes(double size) {
        return icon(size, false, SHIELD);
    }

    /**
     * The sweep panel's tool in the vertical bar.
     *
     * <p>Not a broom, whichever glyph sits here: this sweep scans every root in the model, it does not
     * tidy anything away. Asked about it on 2026-12-11; lucide has no broom in any case, and a
     * hand-drawn one would be the only foreign shape among twenty-three lucide paths.
     *
     * <p>It held the shield for one day, 2026-12-11 to 2026-12-12, while the two glyphs were swapped
     * — see {@link #probes}. The radar is the original and the current one, and the objection raised
     * against it that day — that a radar on Sweep made the tool read as a second Domain view — is what
     * the rail now says on purpose: Sweep sits directly under Domain, because a sweep is a walk through
     * the domain.
     */
    static Node sweep(double size) {
        return icon(size, false, RADAR);
    }

    /** The Read tab of the Scope view: what a caller may see. */
    static Node eye(double size) {
        return icon(size, false, EYE);
    }

    /** The Write tab of the Scope view: what a caller may change. */
    static Node penLine(double size) {
        return icon(size, false, PEN_LINE);
    }

    /**
     * The status bar's spinner: an arc the caller turns, rather than a picture that turns itself.
     *
     * <p>The rotation is deliberately NOT built in here. An animation that started with the node would
     * run for as long as the window is open whether or not anything is happening, and it would be
     * invisible to a check — what the operator is owed is that it turns while a run is in flight and
     * stops when the run ends, which is a statement about the WINDOW. So the window owns the
     * transition and this owns the shape.
     */
    static Node spinner(double size) {
        return icon(size, false, LOADER_CIRCLE);
    }

    /** Ask this tab's own statement again. */
    static Node rerun(double size) {
        return icon(size, false, ROTATE_CW);
    }

    /**
     * A result read as rows and columns, in whichever ink its segment is wearing.
     *
     * <p>The ink is passed in rather than taken from {@link Theme#INK} because these ride INSIDE a
     * segmented control: on the chosen segment the words switch to {@code toolSelectedInk} for
     * contrast, and a glyph left on the ordinary ink beside them would be two inks in one button.
     */
    static Node table(double size, javafx.beans.value.ObservableValue<Color> ink) {
        return icon(size, false, ink, TABLE);
    }

    /** The same answer read as a graph, in whichever ink its segment is wearing. */
    static Node listTree(double size, javafx.beans.value.ObservableValue<Color> ink) {
        return icon(size, false, ink, LIST_TREE);
    }

    /** Show or hide the statement that produced the result. */
    static Node code(double size) {
        return icon(size, false, CODE);
    }

    /** A result tab that Run and Analyze must leave alone. */
    static Node pin(double size) {
        return icon(size, false, PIN);
    }

    /** Put the left panel away — the arrow points into the panel's own edge, as it does in an IDE. */
    static Node hidePanel(double size) {
        return icon(size, false, PANEL_LEFT_CLOSE);
    }

    /** Declared readable by the caller on screen. The INK is the verdict — see {@code VisibilityMark}. */
    static Node lockOpen(double size, Color ink) {
        return icon(size, false, ink, LOCK_OPEN);
    }

    /** Declared NOT readable by the caller on screen. */
    static Node lockClosed(double size, Color ink) {
        return icon(size, false, ink, LOCK);
    }

    /** Refused to EVERY client's write, whatever the session — see {@code WriteColumnRules}. */
    static Node writeDenied(double size, Color ink) {
        return icon(size, false, ink, BAN);
    }

    /**
     * The question mark in a circle: an explanation, not a verdict.
     *
     * <p>The same glyph {@link #undeclared} draws, and deliberately NOT the same method. That one takes
     * an ink because its colour is the information — it says a row carries no judgement, in the verdict
     * colour of the panel it sits on. This one is a tab's own marker and follows {@link Theme#INK} like
     * every other chrome icon here, so it survives a theme flip; given a colour it would keep the light
     * theme's ink on a dark tab strip.
     */
    static Node help(double size) {
        return icon(size, false, CIRCLE_HELP);
    }

    /**
     * The i in a circle: a standing fact about what you are looking at, not a verdict on it.
     *
     * <p>Takes {@link Theme#INK} like the other chrome icons rather than an ink of its own, for the
     * reason spelled out on {@link #help}: a colour passed in here would be frozen at the moment it was
     * read, and would keep the light theme's ink on a dark panel after a flip.
     */
    static Node info(double size) {
        return icon(size, false, CIRCLE_INFO);
    }

    /** No row in the declaration at all. */
    static Node undeclared(double size, Color ink) {
        return icon(size, false, ink, CIRCLE_HELP);
    }

    /** A root the declaration deliberately does not judge for this caller. */
    static Node notJudged(double size, Color ink) {
        return icon(size, false, ink, CIRCLE_MINUS);
    }

    /**
     * One icon, scaled from lucide's 24-unit box into a square of {@code size}.
     *
     * <p>The {@link StackPane} is not decoration: a scaled {@link Group} keeps the layout bounds of its
     * unscaled contents, so dropping one straight into a button reserves 24px and draws 16, leaving the
     * label pushed away from a picture that no longer reaches it. The holder is pinned to the drawn size
     * and centres the group inside it.
     *
     * <p>Ink defaults to {@link Theme#INK}, and almost everything takes the default. A disabled JavaFX
     * control fades its whole graphic with it, so one ink matching the button text is right in both
     * states, and a colour chosen per icon is one more thing to keep in step with the theme. The
     * exception is an icon whose COLOUR IS THE INFORMATION — the picker's live and expired callers —
     * where the ink is the point and is passed in; it is still a {@link Theme} property, so it follows a
     * flip like every other colour here.
     */
    private static Node icon(double size, boolean filled, String... paths) {
        return icon(size, filled, Theme.INK, paths);
    }

    /**
     * The same icon in ONE colour rather than a theme property.
     *
     * <p>For an ink that is a VERDICT: it comes from {@link Theme} like every other colour here, but it
     * is re-decided per cell rather than bound, because which of three colours applies depends on the
     * row and not only on the theme. {@code restyleChrome} already calls {@code classes.refresh()} on a
     * flip, which re-runs the cell and re-asks Theme — the same arrangement the result tables' verdict
     * marks use, and the reason a bound property would buy nothing here.
     */
    private static Node icon(double size, boolean filled, Color ink, String... paths) {
        return icon(size, filled, new javafx.beans.property.SimpleObjectProperty<>(ink), paths);
    }

    private static Node icon(double size, boolean filled,
                             javafx.beans.value.ObservableValue<Color> ink, String... paths) {
        Group group = new Group();
        for (String data : paths) {
            SVGPath path = new SVGPath();
            path.setContent(data);
            // The ELSE is not optional. An SVGPath's default fill is BLACK, so an outlined icon that is
            // never told otherwise is drawn as a solid blob -- which the gear showed plainly and the
            // thinner icons hid. Dark mode hid it too, a black fill on #3c3f41 reading as an outline,
            // so this was visible in exactly one of the two themes.
            if (filled)
                path.fillProperty().bind(ink);
            else
                path.setFill(null);
            path.strokeProperty().bind(ink);
            path.setStrokeWidth(2);
            path.setStrokeLineCap(StrokeLineCap.ROUND);     // lucide's own round caps and joins; without
            path.setStrokeLineJoin(StrokeLineJoin.ROUND);   // them the flask's neck ends in hard corners
            group.getChildren().add(path);
        }
        double scale = size / 24;
        group.setScaleX(scale);
        group.setScaleY(scale);
        StackPane holder = new StackPane(group);
        // NO PIXEL SNAPPING, and it is a rotation bug rather than a tidiness one. Every lucide glyph
        // here is 21 units wide once its 2-unit stroke is counted, and 21 is ODD: centring it in a box
        // of EVEN size needs a half-pixel offset, which snapping rounds away. A still icon half a pixel
        // off its box is nothing; a TURNING one orbits, because `rotate` pivots on the centre of the
        // node's bounds and the circle's centre is no longer there. Measured across sizes 12 to 28:
        // snapped, every even size is out by exactly (0.5, 0.5) and every odd size is exact -- which is
        // why the status bar's spinner at 13 looked right and a placeholder at 22 visibly wobbled. The
        // holder's own size is pinned min/pref/max below, so this moves nothing but the glyph inside it.
        holder.setSnapToPixel(false);
        holder.setMinSize(size, size);
        holder.setPrefSize(size, size);
        holder.setMaxSize(size, size);
        return holder;
    }
}
