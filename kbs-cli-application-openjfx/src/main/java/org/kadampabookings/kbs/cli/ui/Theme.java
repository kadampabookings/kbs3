package org.kadampabookings.kbs.cli.ui;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Scene;
import javafx.scene.paint.Color;
import org.kadampabookings.kbs.cli.config.ServerEnvironment;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Light or dark, and every colour that has to change with it.
 *
 * <h3>Why one class and not a stylesheet alone</h3>
 *
 * <p>Most of the window is ordinary JavaFX, and Modena derives nearly all of its colours from four
 * variables — so {@link #DARK_CSS} turns the lists, tables, fields, buttons and even the incubator
 * {@code CodeArea} dark in about a dozen lines, which was checked before any of this was written rather
 * than hoped for. What CSS cannot reach is the colour decided in Java: the stroke of an {@link Icons}
 * path, the four syntax colours a {@code SyntaxDecorator} hands to a text segment, the red of a refusal.
 * Those live here, beside the theme they belong to, so that adding a colour anywhere means adding its
 * other half here rather than discovering it later on a dark background.
 *
 * <h3>The stylesheet is a data: URI</h3>
 *
 * <p>Not a resource file. A resource would need a package opened in a WebFX-managed {@code module-info},
 * survive {@code webfx update}, and be found at runtime from a classpath launch — three ways to be
 * missing — for a dozen lines of text. A {@code data:} URI is accepted by {@code Scene.getStylesheets()}
 * exactly like a file one, which was verified rather than assumed, and keeps the CSS next to the Java
 * colours it has to agree with.
 *
 * @author Claude Code
 */
final class Theme {

    /** Whether the window is dark. Everything else here reads from it; the window listens to it. */
    static final BooleanProperty DARK = new SimpleBooleanProperty(false);

    /**
     * What an {@link Icons} path is drawn in — a PROPERTY, because icons are built once and must change
     * with the theme. Each path binds its stroke to this, so a flip repaints every icon already on screen
     * without anything having to find them again.
     */
    static final ObjectProperty<Color> INK = new SimpleObjectProperty<>(Color.web("#333333"));

    /**
     * The caller picker's two session colours: a slot holding a live session, and one only remembered.
     *
     * <p>Properties for the same reason {@link #INK} is one — an icon is built once and has to follow the
     * theme — and a pair rather than one plus {@link #INK}, because the question they answer is "is there
     * a session here", and an answer where one state is "the ordinary colour" reads as no answer at all.
     *
     * <p><b>The colour is not the only signal.</b> Green and grey are a reminder for somebody who already
     * knows the convention; the row also says "(expired)" in words, because a picker that distinguishes a
     * usable identity from an unusable one by hue alone is one that excludes the people most likely to
     * pick the wrong row. Both greens clear 5:1 on their own background and both greys clear 4.5:1, so
     * neither is merely a tint of the other.
     */
    static final ObjectProperty<Color> LIVE = new SimpleObjectProperty<>(Color.web("#15803D"));

    static final ObjectProperty<Color> EXPIRED = new SimpleObjectProperty<>(Color.web("#767676"));

    /** The syntax colours, as a set, so a palette cannot be half-changed. */
    record Syntax(Color keyword, Color entity, Color field, Color parameter, Color comment) {
    }

    // WHAT DECIDES THESE, learned on 2026-12-11 by getting it wrong three times in one afternoon.
    //
    // First: two roles may not share a hue. Classes were asked to be purple and the parameters
    // already were -- 263° against 262° in this theme, a ONE DEGREE gap. Both legible, both well
    // clear of 4.5:1, and the pane would have had two roles wearing one colour.
    //
    // Then, twice: hue alone does not separate small text, and LIGHTNESS is what the eye reads
    // first at 12px. Purple classes (75%) against orange fields (67%) washed together at 112° of
    // hue. Moving the keywords to that purple put 65% against the field's 67% and did it again.
    // Both were reported from the real window; neither was caught by any ratio.
    //
    // So the keywords are blue and the parameters purple, which is where they began. The two that
    // sit side by side in the model panel -- a field name and the class its foreign key points at
    // -- are separated three ways: cool against warm, 128° of hue, and 55% lightness against 65%.
    //
    // The comment is the one meant to RECEDE -- the only span saying nothing about the query -- so
    // it is the quietest thing that still clears 4.5:1, and grey here rather than a sixth hue.
    private static final Syntax LIGHT = new Syntax(
        Color.web("#0033B3"), Color.web("#008060"), Color.web("#7F6000"), Color.web("#6D28D9"),
        Color.web("#6A737D"));

    // On the dark editor's #2b2b2b: the same ROLES in the same hues as above, re-picked for this
    // background rather than lightened mechanically -- #0033B3 on #2b2b2b is 1.3:1, which is not a
    // colour, it is a smudge. The two themes agree about which role owns which hue, because a
    // reader who learns the convention in one should not have to learn it again in the other.
    //
    // Measured here: keyword 4.80:1, class 6.95:1, field 8.94:1, parameter 6.93:1, comment 4.64:1.
    //
    // THE PARAMETER IS PINK HERE AND VIOLET IN THE LIGHT THEME, which is the one place the two
    // disagree about a hue, and it is not an oversight. Asked for as "lighter"; on #2b2b2b lighter
    // means more contrast (#C586C0 at 65% lightness and 5.09:1 became #FF92D0 at 79% and 6.93:1),
    // and on white it means less. The light theme's equivalent of this move would be a deep rose,
    // which is not lighter at all, so it keeps the violet it can actually read. It stays 74° from
    // the field gold and 14 points of lightness above it, the other way round from the classes.
    //
    // THE EDITOR DOES NOT PAINT A THIN STROKE AT FULL STRENGTH, and a measurement of a colour is
    // not a measurement of what lands on screen. Sampled from a screenshot of the real window while
    // the class names were still regular weight: the teal painted #4CC7AE in the domain panel
    // (6.80:1, 7% of its pixels reaching the exact hex) and #46AC98 in the editor (5.13:1, one pixel
    // in two thousand), while the bold keywords in the same line landed on #C586C0 exactly. Every
    // coloured span is bold now for that reason -- see DqlSyntaxDecorator -- so these ratios are
    // roughly what the editor delivers. They would not be again for anything drawn at regular
    // weight, which is worth remembering before the next span is added.
    //
    // THE COMMENT IS GREY HERE TOO, as of 2026-12-12. It was green -- the convention's #6A9955, then
    // #71A05C once that was measured on this background rather than the convention's #1E1E1E and
    // found at 4.25:1. Green was never the point: the LIGHT theme has always said what the comment is
    // for in its own note above -- "the quietest thing that still clears 4.5:1, and grey here rather
    // than a sixth hue" -- and the dark theme was quietly keeping a sixth hue for the one span that
    // says nothing about the query. Asked about by Bruno, who had the light theme's grey on screen
    // beside this green.
    //
    // #949494 is the QUIETEST grey that matches the green it replaces: 4.67:1 against the green's
    // 4.64:1, so nothing became louder in the swap. The two themes now agree about the comment as
    // they agree about every other role.
    private static final Syntax NIGHT = new Syntax(
        Color.web("#569CD6"), Color.web("#4EC9B0"), Color.web("#FFC44D"), Color.web("#FF92D0"),
        Color.web("#949494"));

    private Theme() {
    }

    /**
     * What UNCOLOURED statement text is drawn in — commas, dots, operators, numbers, an identifier the
     * model does not know.
     *
     * <p>It has to be stated. A {@code RichParagraph} segment given no style does not inherit the
     * control's text colour, so on a dark editor every comma, bracket and number went black on near-black
     * and the statement appeared to be missing its punctuation. The coloured words were fine, which is
     * what made it look like a font problem rather than a missing default.
     */
    static Color plain() {
        // WHITE, because this is the only span left that cannot buy contrast with weight. Every
        // coloured one is bold now, which is what lets a thin stroke reach its own colour; the
        // uncoloured text is regular by design -- it is what a comma, a bracket, a number and an
        // identifier the model does not know are drawn in -- so what it loses to antialiasing it
        // has to be given up front.
        //
        // The ladder this climbed, each step measured and each one still too dim in the window:
        // #BBBBBB at 7.38:1 painted `count(1)` in #898989 to #A3A3A3, the faintest thing on screen;
        // #DCDCDC at 10.33:1; #F0F0F0 at 12.42:1. #FFFFFF is 14.16:1 and leaves nothing above it,
        // which is the right way round -- a default that cannot be emphasised should not be
        // competing with one that can.
        return DARK.get() ? PLAIN_DARK : PLAIN_LIGHT;
    }

    /**
     * The two inks {@link #plain} chooses between, as constants.
     *
     * <p>Named rather than written into {@code plain()} because the STYLESHEET needs them too, at class
     * initialisation, where {@code plain()} cannot be asked: it reads {@link #DARK}, and a static string
     * built once would freeze whichever theme the process started in. That is the whole of the bug this
     * pair exists to prevent, and it is the bug the window had — every tick in it was painted the ink of
     * the theme it was built under and kept it across a flip.
     */
    private static final Color PLAIN_LIGHT = Color.web("#1F1F1F"), PLAIN_DARK = Color.WHITE;

    static Syntax syntax() {
        return DARK.get() ? NIGHT : LIGHT;
    }

    /**
     * The fill behind a refusal, which is drawn as a badge with white text rather than as red words.
     *
     * <p>Red text on the window's own background is the conventional answer and it was not enough here:
     * the status line sits at the bottom of a pane full of rows, and a sentence that differs from its
     * neighbours only in hue is a sentence people run a second query without having read. A filled strip
     * is a different SHAPE, and shape is what the eye catches before colour.
     *
     * <p>Both carry white at better than 5:1, and both sit at least 1.9:1 against the bar behind them —
     * so the badge reads as a badge in either theme rather than merging into a dark bar. Re-picked for
     * the dark background rather than lightened, as everything else here is.
     */
    static String problemBackground() {
        return DARK.get() ? "#C5342B" : "#B3261E";
    }

    /** What is written ON that badge. Stated rather than assumed white, so the pair moves together. */
    static String problemInk() {
        return "#FFFFFF";
    }

    /**
     * The fill behind a run that held — the same badge as a refusal, in the other direction.
     *
     * <p>Symmetrical on purpose. A result that is only ever marked when it is BAD teaches people to read
     * the absence of red as success, and the absence of red is also what a run that measured nothing
     * looks like. Both carry white above 5:1.
     */
    static String successBackground() {
        return DARK.get() ? "#3B8A47" : "#2E7D32";
    }

    /**
     * What an invariant that could not be judged is drawn in.
     *
     * <p>BLUE, and it was amber first, which was wrong twice over. A violation is a wrong answer and
     * this is no answer, so red was never right — but amber says "something is off", and most of the
     * time nothing is: the commonest unjudged verdict in a run is the BASELINE's own row, which cannot
     * compare itself against a baseline because it IS one. Warning somebody about the yardstick is how
     * a report trains them to ignore it.
     *
     * <p>The loudness the catalogue asks for — {@code Verdict.describe} prints {@code ??} as loudly as
     * {@code FAIL} — belongs to the RUN, not the row. A run that judged nothing is the instrument this
     * arc was misled by, and that is marked red in the status bar. One row saying "not this one" among
     * a column of ticks is information, and blue is what information looks like.
     */
    static Color unjudged() {
        return DARK.get() ? Color.web("#7AA7E0") : Color.web("#1D4ED8");
    }

    /** A verdict that held, as TEXT in a table cell. The same green the picker uses for a live session. */
    static Color goodMark() {
        return LIVE.get();
    }

    /**
     * A verdict that was violated, as TEXT in a table cell.
     *
     * <p>Not {@link #problemBackground}, which is a badge fill meant to carry white. These sit on the
     * table's own background — white, or #2b2b2b in the dark — so they are picked against that instead,
     * and clear 6:1 on each.
     *
     * <h3>It sat close to the field colour, and on 2027-01-02 that pair proved too close</h3>
     *
     * <p>Measured: #F87171 is 168° of hue and 16 points of lightness from the class teal, which is why
     * a refused CLASS name reads instantly — but it had only 28° and 3.7 points from the field amber
     * #FFA657, the closest pair in the palette and the one standing side by side in the field table and
     * the statement pane. Bruno read a column of OPEN History fields as refused ones: every padlock
     * beside them was the open green and every name was the ordinary amber, and the amber was warm
     * enough, light enough and near enough to this red to be taken for it.
     *
     * <p>THE RED STILL CANNOT MOVE, which is what this note concluded before and it was right. The
     * parameter pink is 34° the other way and is in fact the nearest thing to this red in the whole
     * palette — ΔE2000 20.9, against the amber's 25.4 — so going that way closes a gap that is already
     * tighter. And every red dark enough to separate on LIGHTNESS falls through this palette's 4.5:1
     * floor on #2b2b2b: #EF4444 is 3.76:1, #E5484D 3.62:1, #E03131 3.14:1. Opening one gap closed the
     * other, or the floor.
     *
     * <p>SO THE FIELD COLOUR MOVED INSTEAD, which the old note never considered because it had only
     * asked what the red could do: #FFA657 → #FFC44D in the dark theme, #9C5100 → #7F6000 in the light.
     * That separates the pair on both axes this palette cares about — 40° of hue and 5.7 points of
     * lightness in the dark (ΔE2000 25.4 → 38.6), 42° and 16.1 points in the light (18.1 → 31.5) — and
     * it widens the field's other gaps rather than trading one for another: the parameter went 62° →
     * 74°, the class stayed 128° away, and the field's own contrast went 7.31:1 → 8.94:1 in the dark
     * while the light one did not move at all (5.85:1 → 5.87:1). {@code SyntaxPaletteCheck} now holds
     * this pair apart on two axes, so it cannot quietly close again.
     *
     * <p>A strike-through on refused names was built for exactly this and REMOVED on 2026-12-11:
     * Bruno tried it in the window and found it less readable, not more. Do not re-propose the line
     * through the word — the colour is the decision, and it is now a measured distance rather than an
     * accepted risk.
     */
    static Color badMark() {
        return DARK.get() ? Color.web("#F87171") : Color.web("#B3261E");
    }

    /**
     * A root the caller in the selector COULD read — an open padlock.
     *
     * <p>The verdict pair's own green, borrowed on purpose and named separately because it says
     * something else. Until 2026-12-08 a padlock's colour WAS the verdict, and a tier that behaves was
     * then a column of green whatever it was looking at; the colour now says open or shut, which is what
     * somebody opens that panel to see, and {@link VisibilityMark.Standing} carries the verdict to the
     * row's background instead. One name each, so the day the two reds should differ there is a seam.
     */
    static Color openMark() {
        return goodMark();
    }

    /**
     * A root the server REFUSED that caller — a shut padlock, in red.
     *
     * <p>Red for shut rather than red for wrong, which is this palette's one counter-intuitive pairing
     * and is deliberate: on a tier that refuses most of the model, most of this column is red and means
     * the controls are working. {@link #problemRow} is what "wrong" looks like, and it is a whole row
     * rather than a glyph, so the two cannot be mistaken for each other at a glance.
     */
    static Color shutMark() {
        return badMark();
    }

    /**
     * The fill behind a row whose measurement does not match what was declared.
     *
     * <p>A WASH, not {@link #problemBackground}: that one is a badge fill that carries white ink, and a
     * row of this list carries the list's own ink — the class name, and the number beside it. So it is
     * picked to sit under the text already there rather than to replace it, and keeps the name above 7:1
     * in both themes.
     *
     * <p>It is never the only difference. The class name is drawn bold on such a row, and a refusal that
     * is a surprise keeps the words a refusal as declared drops — so the two states differ in weight and
     * in content, not in colour alone. Red and green are the worst pair to carry meaning by themselves,
     * and this palette now spends red twice.
     */
    static String problemRow() {
        return DARK.get() ? "#5B2120" : "#FBD9D6";
    }

    /**
     * A mark that is a DECLARATION with no measurement behind it — drawn, and drawn quiet.
     *
     * <p>Derived from {@link #muted()} rather than picked beside it, so the grey of an unmeasured lock
     * and the grey of the number next to it cannot drift apart.
     *
     * <p>It exists because of the rule {@link #successBackground} states: marking only what is BAD
     * teaches people to read the absence of red as success, and the absence of red is also what a run
     * that measured nothing looks like. A root nobody has swept on this host has a declared shape and
     * no verdict, and showing it in green would invent one.
     */
    static Color mutedMark() {
        return Color.web(muted());
    }

    /**
     * The fill behind a cell holding a change nobody has sent yet.
     *
     * <p>A WASH for {@link #problemRow}'s reason — it sits under ink the cell already has, which here
     * carries its own meaning (teal for an identity, plain for a value), so the colour of a changed
     * cell must not be the colour of what is in it.
     *
     * <p>AMBER rather than red or green, because waiting is neither. Red would say the edit is wrong
     * and green would say it is done, and the one thing this state means is that the server has not
     * been told. It is the same hue the field headers take, which is the window's colour for "this is
     * a field", and a pending cell is a field about to be written.
     */
    static String pendingCell() {
        return DARK.get() ? "#453613" : "#FBEFCB";
    }

    /**
     * A colour as CSS writes it, for the inline styles this window is built from.
     *
     * <p>Every style here is a string assembled at paint time, and the colours are {@link Color}
     * objects; without this each caller writes the hex twice, once as a Color and once as a literal,
     * and the two drift.
     */
    static String css(Color colour) {
        return String.format("#%02X%02X%02X",
            Math.round(colour.getRed() * 255),
            Math.round(colour.getGreen() * 255),
            Math.round(colour.getBlue() * 255));
    }

    /** The hairline above the result bar and down the side of the tool bar. */
    static String hairline() {
        return DARK.get() ? "#282828" : "#d0d0d0";
    }

    /**
     * The rule between two groups of tools on the rail -- a hairline everywhere except in the dark.
     *
     * <p>Every other rule in this window has a DIFFERENT surface on each side of it: the tool bar's
     * border divides the bar from the content, the result bar's divides it from the rows. This one has
     * the tool bar on both sides, so {@link #hairline()}'s dark value -- #282828, a darker line on the
     * #313335 bar -- was the first place that pair sat against itself, and it came out barely visible.
     * A divider nobody can see is not a subtle grouping; it is three groups presented as one list.
     *
     * <p>So the dark value goes LIGHTER than the bar instead of darker, which is the way round that
     * reads on a dark surface. Light is unchanged: #d0d0d0 on #ebebeb is already legible, and changing
     * a value that works to match one that did not would be symmetry for its own sake.
     */
    static String railDivider() {
        return DARK.get() ? "#4a4e52" : "#d0d0d0";
    }

    /** The tool bar's own shade, a step away from the window behind it in either direction. */
    static String toolBarBackground() {
        return DARK.get() ? "#313335" : "#ebebeb";
    }

    /**
     * The background of the tool whose view is open.
     *
     * <p>Stated rather than left to Modena, which derives a pressed ToggleButton from {@code -fx-base}
     * and so lands within a few percent of the tool bar's own shade — the selected tool was selected and
     * looked exactly like the one that was not, in both themes. A tool bar whose whole job is to say
     * which view you are looking at cannot afford that.
     */
    static String toolSelected() {
        return DARK.get() ? "#4A6B8A" : "#C3D9F0";
    }

    /**
     * Ink on {@link #toolSelected}, stated rather than inherited.
     *
     * <p>The tool bar can leave this alone: its buttons carry GLYPHS, and a shape on a tinted square
     * reads at a contrast a word does not. These are words. Dark mode's ordinary #BBBBBB on the
     * #4A6B8A of a pressed toggle measures 2.91:1 — under the 4.5:1 WCAG AA asks of body text, and
     * "Pinned" is text the operator reads rather than a shape they recognise. White on that same tint
     * is 5.58:1; #333333 on the light theme's #C3D9F0 is 8.73:1.
     *
     * <p>Which is also why the pressed state is painted at all here: Modena derives it from
     * {@code -fx-base} and lands within a few percent of the bar behind it, so three toggles side by
     * side said nothing about which of them was on. The same failure as the tool bar's, with words.
     */
    static String toolSelectedInk() {
        return DARK.get() ? "#FFFFFF" : "#333333";
    }

    /**
     * The ring around whichever tool has keyboard focus.
     *
     * <p>Needed because the flat style states {@code -fx-background-color} outright, and Modena draws its
     * focus ring AS a background layer — so a tool bar that merely went flat lost all trace of focus, and
     * tabbing through it became invisible. Separate from {@link #toolSelected}: a tool can be focused
     * without being chosen, and the two must not be confusable.
     */
    static String focusRing() {
        return DARK.get() ? "#6FA8DC" : "#3D7EB5";
    }

    /**
     * Secondary text — the browser's caveat, and anything else deliberately quieter.
     *
     * <p>Quieter, not unreadable. #9aa0a6 on the panel's #3c3f41 measures 4.02:1, under the 4.5:1 WCAG
     * AA asks of body text, and these labels are body text: they are the sentences explaining what a
     * sweep costs and which census a record would go into. #a6acb2 measures 4.63:1 on that background
     * and 5.9:1 on the #2b2b2b of the lists and the editor, while staying clearly below the #BBBBBB of
     * ordinary text — which is the whole job of a muted colour.
     *
     * <p>Measured off screenshots rather than reasoned about, because the first version of this was
     * reasoned about and the sentences came out at 1.42:1.
     */
    static String muted() {
        return DARK.get() ? "#a6acb2" : "#555555";
    }

    /**
     * The frame around the pad, saying which kind of server a statement would be sent to.
     *
     * <h3>Chosen so the two states differ WITHOUT their hue</h3>
     *
     * <p>The obvious pair — the app's own success green and problem red — measured 1.27:1 apart in
     * light and <b>1.00:1 in dark</b>: identical luminance, so stripped of hue the two frames are the
     * same picture. Red and green is already the worst available axis, a red-green deficiency being
     * the common one and carried by roughly one man in twelve. A pair that also matched in brightness
     * would have left nothing at all.
     *
     * <p>These are 1.98:1 apart in light and 2.10:1 in dark, each still 3.30:1 or better against the
     * pad it surrounds, where 3:1 is the bar for something that is not text. Production also draws
     * THICKER — see {@link #serverFrameWidth} — which is a channel that survives any colour vision at
     * all, and the server label says the word, which survives a monochrome screen.
     *
     * <p>Three channels for one fact is not belt and braces here. The fact is which database a write
     * lands in.
     */
    static String serverFrame(ServerEnvironment environment) {
        return switch (environment) {
            case PRODUCTION -> DARK.get() ? "#E53935" : "#B3261E";
            case STAGING -> DARK.get() ? "#81C784" : "#43A047";
            case LOCAL -> DARK.get() ? "#7AA7E0" : "#1D4ED8";
            case UNKNOWN -> hairline();
        };
    }

    /**
     * The wash over the whole pad -- the caller row, the editor's surround and the Run/Analyze row --
     * so the environment is ambient rather than a detail at one edge.
     *
     * <h3>Twelve per cent, and the ceiling is text</h3>
     *
     * <p>Derived from {@link #serverFrame} rather than stated, so the wash and the band cannot drift
     * into two different reds. Expressed with an alpha so it composites over whatever the theme puts
     * behind it, instead of assuming a panel colour that a later theme change would falsify silently.
     *
     * <p>The alpha is set by the dimmest text standing on it. The dark panel's muted ink measures
     * 4.63:1 on #3c3f41 -- already within a tenth of the 4.5:1 WCAG asks of body text -- so a wash
     * strong enough to be obvious takes it under: at 12% the caret line would read 4.36:1 in the
     * production wash and 3.73:1 in the staging one. That is why {@link #mutedOnServerPanel} exists,
     * and the pair is measured together: 12% with that lifted ink is 4.55:1 at worst.
     *
     * <h3>What this channel does NOT carry</h3>
     *
     * <p>A wash is a HUE shift at nearly equal luminance -- 1.06:1 for production against the bare
     * panel -- so to a reader who cannot separate the hues it is not there at all. That is deliberate
     * and it is why it was added to the band and the word rather than instead of them. Making it
     * carry its own weight would mean a luminance step big enough to drag every control on the pad
     * with it.
     */
    static String serverPanel(ServerEnvironment environment) {
        if (environment == ServerEnvironment.UNKNOWN)
            return "transparent";
        Color c = Color.web(serverFrame(environment));
        return String.format("rgba(%d, %d, %d, 0.12)",
            Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }

    /**
     * The muted ink for text standing on a washed pad -- in practice the caret line.
     *
     * <p>Lifted in the dark theme only, where {@link #muted}'s #a6acb2 is 4.63:1 on the bare panel and
     * falls to 3.73:1 under the staging wash. #B8BEC4 holds 4.55:1 across all three washes AND on the
     * bare panel, so one value serves whether the pad is washed or not and nothing flickers as the
     * server changes. The light theme needs no lift: #555555 is 5.58:1 at worst under a wash.
     */
    static String mutedOnServerPanel() {
        return DARK.get() ? "#B8BEC4" : muted();
    }

    /** Production draws thicker, so the difference survives a reader who cannot see the colour. */
    /**
     * The FILL of a button that commits to this server, as opposed to the hairline that frames it.
     *
     * <p>A frame colour and a fill colour cannot be the same value. A frame is seen against the
     * window's own background and is tuned for that; a fill has white text on it and must carry that
     * text. {@link #serverFrame}'s staging green is {@code #81C784} in the dark theme and
     * {@code #43A047} in the light one — measured against a panel, where they are right, and 2.1:1
     * and 3.3:1 against white, where they are not. So this is a separate scale, measured for the job
     * it does: every value here carries {@link #serverFillInk} at 4.5:1 or better.
     *
     * <p>It does not change with the theme, and that is deliberate rather than an omission. The
     * contrast that matters is between the fill and the word printed on it, and both travel together;
     * swinging the fill lighter in dark mode, as the frame does, would only put the pair back under
     * the ratio this exists to hold.
     *
     * <p>Null for a server nobody has named — an unstyled button, since there is nothing to say.
     */
    static String serverFill(ServerEnvironment environment) {
        return switch (environment) {
            // The ratios are the ones CellEditingCheck measures, not ones estimated here.
            case PRODUCTION -> "#B3261E"; // 6.54:1 on white
            case STAGING -> "#2E7D32";    // 5.13:1 — NOT #43A047, which measures 3.30:1 and fails
            case LOCAL -> "#1D4ED8";      // 6.70:1
            case UNKNOWN -> null;
        };
    }

    /** What is written ON that fill. Stated, never inherited: see {@link #serverFill}. */
    static String serverFillInk() {
        return "#FFFFFF";
    }

    static double serverFrameWidth(ServerEnvironment environment) {
        return environment.dangerous() ? 3 : environment == ServerEnvironment.UNKNOWN ? 1 : 1.5;
    }

    /**
     * Modena's four derivation points, plus the selection colours it does not derive.
     *
     * <p>Setting {@code -fx-base} alone recolours almost every control, because Modena computes its
     * borders, hovers and pressed states from it. {@code -fx-control-inner-background} is what makes the
     * insides of lists, tables, text fields AND the incubator CodeArea dark; without it the chrome goes
     * dark and every field stays a white hole.
     */
    private static final String DARK_CSS = String.join(" ",
        ".root {",
        "  -fx-base: #3c3f41;",
        "  -fx-background: #3c3f41;",
        "  -fx-control-inner-background: #2b2b2b;",
        "  -fx-control-inner-background-alt: #313335;",
        "  -fx-text-background-color: #bbbbbb;",
        "  -fx-accent: #2675bf;",
        "  -fx-focus-color: #3d7eb5;",
        "  -fx-faint-focus-color: #3d7eb522;",
        "  -fx-selection-bar: #2675bf;",
        "  -fx-selection-bar-non-focused: #4a4d4f;",
        "}",
        // The editor is not an ordinary control: its caret, selection and current-line band are Paths
        // built by the rich-text skin, with their own style classes and their own paint. Modena's
        // variables do not reach them, so a dark window had a BLACK caret on a near-black editor and a
        // pale cyan selection under pale text -- the two places in this window where you cannot see
        // what you are doing. Scoped to .code-area so ordinary text fields keep the caret Modena
        // already derives for them.
        ".code-area .caret {",
        "  -fx-stroke: #FFFFFF;",                 // a caret is one hair wide; anything softer disappears
        "}",
        ".code-area .selection-highlight {",
        // 1.7:1 against the editor's #2b2b2b, so the band is plainly there, and 4.4:1 for ordinary text
        // drawn on top of it, so the words inside a selection stay words. Pushing it darker for the text
        // makes the selection itself vanish -- the two pull against each other and this is the balance.
        "  -fx-fill: #264F78;",
        "}",
        // THE SELECTED TAB, which this theme had made invisible. Modena tells a selected tab from an
        // unselected one by ONE substitution: the unselected gets -fx-body-color (derived from -fx-base)
        // and the selected gets -fx-background. Stock Modena has those two a shade apart -- #ececec and
        // #f4f4f4 -- so the swap reads. Setting both to #3c3f41 above, which is what makes the rest of
        // the window dark, collapsed the difference to nothing and left the tab strip a flat row.
        //
        // Stated as the CONTENT's colour rather than as some third grey: a selected tab opening into the
        // pane below it is exactly the metaphor Modena is drawing in light mode, and it comes out darker
        // than its neighbours here rather than lighter, which is what every dark IDE does.
        ".tab-pane > .tab-header-area > .headers-region > .tab:selected {",
        "  -fx-background-color: -fx-outer-border, -fx-inner-border, #2b2b2b;",
        "}",
        // And the label brightened, because the fill alone is a subtle cue on a strip of small text.
        ".tab-pane > .tab-header-area > .headers-region > .tab:selected > .tab-container > .tab-label {",
        "  -fx-text-fill: #FFFFFF;",
        "}",
        // THE TICK'S OWN INK, the dark half of the rule BASE_CSS states in full. Appended after the
        // base sheet and therefore winning it, which is how a stylesheet swap re-colours every box in
        // the window without rebuilding one of them.
        ".check-box, .radio-button {",
        "  -fx-mark-color: " + css(PLAIN_DARK) + ";",
        "}",
        // The dark half of the prose rule the base sheet states for light. Appended after it and
        // therefore winning, the way the tick's ink does three rules above.
        ".readable-prose {",
        "  -fx-text-fill: " + css(PLAIN_DARK) + ";",
        "}",
        ".readable-prose-tree .label {",
        "  -fx-text-fill: " + css(PLAIN_DARK) + ";",
        "}",
        ".code-area .caret-line {",
        // Not switched on today (highlightCurrentParagraph is left at its default), but the Path exists
        // and is painted #e7f6fb -- so without this, turning it on would lay a near-white band across
        // the statement. Styled now because the person who enables it will not be looking for this.
        "  -fx-fill: #323232;",
        "}");

    /**
     * What every scene wears in EITHER theme.
     *
     * <h3>Why a tick needs a rule at all</h3>
     *
     * <p>Modena does not store a colour in {@code -fx-mark-color}: it stores
     * {@code ladder(-fx-color, …)}, and a ladder is resolved where it is USED, against the
     * {@code -fx-color} in scope at that node. Hovering a control substitutes {@code -fx-hover-base}
     * for {@code -fx-color}, so the ladder is re-climbed under the pointer and can cross its own
     * threshold — which is how a tick came out black on a dark box at the one moment somebody is
     * looking hardest at it. There is no state to patch, because the colour is a function of a value
     * three rules away; what fixes it is giving the property a CONSTANT.
     *
     * <h3>Why in a stylesheet and not on the control</h3>
     *
     * <p>It was on the control, on four of the window's twelve boxes, as a style string assembled from
     * {@link #plain()} at the moment the box was built. That is two bugs: the other eight kept Modena's
     * ladder, and the four kept the ink of the theme the window STARTED in, so a flip to dark left a
     * black tick on a dark box. A scene stylesheet has neither failure mode — it beats Modena by origin
     * at any specificity, it is re-resolved on a flip because the flip swaps the stylesheet, and a box
     * added to this window tomorrow is covered without anybody remembering to cover it.
     *
     * <p>The highlight goes with it: it is the pale shadow Modena lays under a mark to lift it off a
     * light box, and under a pinned tick it only furs the edges.
     *
     * <p>{@code .radio-button} carries the same ladder for its dot. There is not one in this window
     * today; the rule costs a selector and means the first one will not arrive with this bug.
     */
    private static final String BASE_CSS = String.join(" ",
        ".check-box, .radio-button {",
        "  -fx-mark-color: " + css(PLAIN_LIGHT) + ";",
        "  -fx-mark-highlight-color: transparent;",
        "}",
        // A TAB'S CONTENTS IN THE PLAIN INK, which Modena does not give them. It derives a label's
        // fill from the background through a ladder, and on this window's panels that lands on a
        // mid grey: readable on a diagram, thin for a paragraph and thinner for a monospaced table
        // of counts, which is what the drill-down tabs mostly hold. Reported from the window.
        //
        // ONE CLASS, ON THE PROSE NODE ITSELF, and emphatically not a descendant selector. The first
        // try was ".tab-pane > .tab-content-area .label", which reads as "a tab's contents" and is in
        // fact "every label inside one" -- including the cells of the field table, where a computed
        // field's dash is drawn in the MUTED ink to say it is not the red ban beside it. That rule
        // repainted the dash and FieldRowCheck caught it. A data cell's colour is its meaning; only
        // the prose gets brightened, and only where this class is put.
        ".readable-prose {",
        "  -fx-text-fill: " + css(PLAIN_LIGHT) + ";",
        "}",
        // THE SAME INK, ONE LEVEL DOWN, for a tab whose content is a BOX of labels rather than one
        // label. -fx-text-fill does not inherit in JavaFX, so the rule above reaches a container and
        // stops there. This one is a descendant selector and is therefore the dangerous kind -- it is
        // put on two named boxes by hand, never by scrollable(), because the panels that method also
        // wraps hold tables, and a data cell's colour is its meaning.
        //
        // What it deliberately does NOT disturb: a label muted with an inline setStyle (inline beats a
        // stylesheet), and a Text node, which is .text and not .label -- which is what the verdict
        // marks in the endpoint detail are drawn as.
        ".readable-prose-tree .label {",
        "  -fx-text-fill: " + css(PLAIN_LIGHT) + ";",
        "}");

    private static final String BASE_URI = "data:text/css;base64,"
        + Base64.getEncoder().encodeToString(BASE_CSS.getBytes(StandardCharsets.UTF_8));

    private static final String DARK_URI = "data:text/css;base64,"
        + Base64.getEncoder().encodeToString(DARK_CSS.getBytes(StandardCharsets.UTF_8));

    /**
     * Puts the scene in the current theme, and keeps it there.
     *
     * <p>Called once per scene. The listener is what makes the toggle live: adding or removing one
     * stylesheet re-resolves every derived colour in the window, with no restart and nothing rebuilt.
     */
    static void apply(Scene scene) {
        dress(scene, DARK.get());
        DARK.addListener((o, was, dark) -> dress(scene, dark));
    }

    /**
     * Dresses a scene that will not outlive the current theme — a dialog's.
     *
     * <p>Deliberately WITHOUT a listener. Every dialog in this window is modal, so the theme cannot
     * change while one is open; a listener would therefore never fire, and would instead keep a dismissed
     * dialog's scene reachable from a static property for the life of the process. Dialogs are opened
     * repeatedly, so that is a leak that grows.
     */
    static void applyOnce(Scene scene) {
        if (scene != null)
            stylesheet(scene, DARK.get());
    }

    private static void dress(Scene scene, boolean dark) {
        stylesheet(scene, dark);
        INK.set(Color.web(dark ? "#C8C8C8" : "#333333"));
        // Re-picked for the dark background rather than lightened, for the reason the syntax palette is:
        // #15803D on #3c3f41 is 1.9:1, which is a smudge where a green was meant to be.
        LIVE.set(Color.web(dark ? "#4ADE80" : "#15803D"));
        EXPIRED.set(Color.web(dark ? "#949494" : "#767676"));
    }

    private static void stylesheet(Scene scene, boolean dark) {
        // THE BASE SHEET FIRST, and never removed: it is what both themes rest on, and the dark one is
        // appended after it so that same-specificity rules in the dark sheet win. A flip removes and
        // re-adds the dark sheet, which keeps it last however many times the theme is toggled.
        if (!scene.getStylesheets().contains(BASE_URI))
            scene.getStylesheets().add(BASE_URI);
        if (dark && !scene.getStylesheets().contains(DARK_URI))
            scene.getStylesheets().add(DARK_URI);
        else if (!dark)
            scene.getStylesheets().remove(DARK_URI);
    }
}
