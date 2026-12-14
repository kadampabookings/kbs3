package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlColouring;
import dev.webfx.stack.db.query.cli.DqlComments;
import javafx.scene.paint.Color;
import jfx.incubator.scene.control.richtext.SyntaxDecorator;
import jfx.incubator.scene.control.richtext.TextPos;
import jfx.incubator.scene.control.richtext.model.CodeTextModel;
import jfx.incubator.scene.control.richtext.model.RichParagraph;
import jfx.incubator.scene.control.richtext.model.StyleAttributeMap;

/**
 * The colours of the current theme, painted onto one paragraph at a time — the JavaFX half of {@link DqlColouring}.
 *
 * <h3>Why the split</h3>
 *
 * <p>Deciding WHICH characters are a keyword is logic with edges (half-typed words, strings, an unknown
 * character that raises an {@link Error}); turning a decision into a coloured run is three method calls.
 * The first lives in {@code webfx-stack-db-query-cli} where it is checked headlessly against readable
 * masks; only the second needs a toolkit, and that is this class.
 *
 * <h3>Why the vocabulary settles rather than being injected</h3>
 *
 * <p>The class and field names come from the domain model, which the window loads during boot — after
 * this decorator is constructed and possibly after the first paragraph is drawn. Rather than ordering
 * those two events, this asks for the vocabulary each time until it gets a non-empty one and then keeps
 * it. A decoration that happens too early colours keywords only and the next keystroke fixes it, which is
 * invisible; the alternative, caching EMPTY forever because the model was half a second late, would leave
 * class and field colour switched off for the life of the window with nothing to say why.
 *
 * @author Claude Code
 */
final class DqlSyntaxDecorator implements SyntaxDecorator {

    /**
     * The style for one kind, in the CURRENT theme.
     *
     * <p>Built per segment rather than held in four constants, because the colours now depend on
     * {@link Theme} and a constant would freeze the palette the window happened to start in. A four-line
     * editor redraws a few dozen of these, which costs nothing measurable and removes a whole class of
     * "why is it still blue" after a theme flip.
     */
    /** Everything the lexer did not colour, which still has to be a colour — see {@link Theme#plain}. */
    private static StyleAttributeMap plainStyle() {
        return StyleAttributeMap.builder().setTextColor(Theme.plain()).build();
    }

    /**
     * Whether the caller a statement will RUN as may not read a class, by name.
     *
     * <p>Supplied by the window, which is the only thing that knows who is connected and what the
     * census says about them. Nothing by default, so an editor built before any of that exists --
     * or one in a window with no census at all -- simply colours a class as a class.
     *
     * <p>A class name means one class wherever it appears, so the name is the whole question. A
     * field name does not, which is why {@link #refusedField} is asked two things.
     */
    private java.util.function.Predicate<String> refusedClass = name -> false;

    /** Tells this decorator who to ask. Takes effect at the next decoration — see DqlEditor#refreshColours. */
    void setRefusedClass(java.util.function.Predicate<String> refused) {
        this.refusedClass = refused == null ? name -> false : refused;
    }

    /**
     * Whether a field of a named class is one the running caller may not read — asked of the CLASS and
     * the field together, since a field name alone names nothing.
     *
     * <p>Only answerable for a field the colourer resolved against a class, which is why the span
     * carries its owner. In a statement whose scope could not be told — an alias, a subquery — fields
     * are not resolved at all and this is never asked, so they stay the colour they always were.
     *
     * <p><b>A column's own denial, not a class the caller cannot read.</b> The red says: this column
     * is refused though the class around it is readable, which is exactly what nothing else on the
     * line would tell you. Where the class itself is refused, its name is already red beside the
     * field and painting every field red too would bury the rarer signal in the commoner one.
     */
    private java.util.function.BiPredicate<String, String> refusedField = (owner, field) -> false;

    /** Tells this decorator who to ask about a field. Takes effect at the next decoration. */
    void setRefusedField(java.util.function.BiPredicate<String, String> refused) {
        this.refusedField = refused == null ? (owner, field) -> false : refused;
    }

    private StyleAttributeMap styleOf(DqlColouring.Kind kind, String text, String owner) {
        Theme.Syntax palette = Theme.syntax();
        Color colour = switch (kind) {
            case KEYWORD -> palette.keyword();
            // RED OUTRANKS WHAT KIND OF NAME IT IS, and in the padlock's own ink, so the statement
            // pane answers the same question the panel does and answers it the same way.
            case CLASS -> refusedClass.test(text) ? Theme.badMark() : palette.entity();
            case FIELD -> owner != null && refusedField.test(owner, text)
                          ? Theme.badMark() : palette.field();
            case PARAMETER -> palette.parameter();
            case COMMENT -> palette.comment();
        };
        // BOLD FOR EVERYTHING THE LEXER RECOGNISED, which is not a matter of emphasis. A thin stroke
        // in this editor never reaches its own colour: sampled from the real window, the class teal
        // painted #46AC98 against the #4CC7AE of the same colour in the domain panel -- 5.13:1 where
        // the palette says 6.95:1 -- while the bold keywords in the same line landed on #C586C0
        // exactly. Weight is what buys a coloured span its colour back, so the names of things get it
        // too. Asked for as "semi-bold"; the control has no weight attribute between regular and BOLD
        // (it has ITALIC, UNDERLINE and STRIKE_THROUGH, but nothing between the two weights), and no
        // semibold monospace face is installed to reach one through the family instead.
        //
        // THE COMMENT IS SEMI-BOLD, as of 2026-12-12, and getting there took a bundled font. It was
        // regular once, on the reasoning that it should recede; that made it the one span the palette's
        // contrast measurements were untrue of, since Theme records that this editor does not paint a
        // thin stroke at full strength. Bold for a day, then semi-bold once JetBrains Mono was bundled.
        //
        // The control has no weight between regular and BOLD, so the semi-bold is reached the only way
        // it can be: by naming a FAMILY that is itself semi-bold. JavaFX files JetBrains Mono's
        // semibold face under its own family name, which is what makes this possible at all -- see
        // Fonts, which also says what happens when the bundle is missing.
        //
        // It recedes by its grey, as it always should have; the weight is a hair under its neighbours
        // rather than a step under them.
        return styleFor(kind, colour, Fonts.semiBold());
    }

    /**
     * The weight decision, apart from the fonts it depends on, so it can be asked both ways.
     *
     * @param semiBoldFamily the semi-bold family, or null when the bundled font did not load -- in
     *                       which case a comment is BOLD like every other span, never regular: a
     *                       regular span is the one case Theme's measured ratios do not describe.
     */
    static StyleAttributeMap styleFor(DqlColouring.Kind kind, javafx.scene.paint.Color colour,
                                      String semiBoldFamily) {
        if (kind == DqlColouring.Kind.COMMENT && semiBoldFamily != null)
            return StyleAttributeMap.builder().setTextColor(colour)
                .setFontFamily(semiBoldFamily).build();
        // THE FAMILY IS NAMED, and leaving it out is not a tidier way of saying the same thing. A bold
        // run does NOT inherit the control's font family: setBold alone resolves against a default, and
        // with a real family as the base that default is PROPORTIONAL. Measured on 2026-12-12 at 15pt,
        // twenty M's: plain 8.90 px/char, setBold alone 12.40, setBold with the family 8.90. In running
        // text it showed as the opposite, lowercase words drawn TIGHT -- which is how Bruno found it,
        // the coloured words sitting closer than the white ones around them.
        //
        // It was invisible until the bundle landed. The base was the logical name "Monospaced", whose
        // default bold is also monospaced (9.00 against 8.90), so every coloured span had always been
        // resolving to a different font and no one could tell.
        return StyleAttributeMap.builder().setTextColor(colour).setBold(true)
            .setFontFamily(Fonts.mono()).build();
    }

    private final Object dataSourceId;
    private DqlColouring.Vocabulary vocabulary = DqlColouring.Vocabulary.EMPTY;
    private boolean settled;

    DqlSyntaxDecorator(Object dataSourceId) {
        this.dataSourceId = dataSourceId;
    }

    /**
     * With the vocabulary already decided, for rendering checks.
     *
     * <p>The other constructor reads the domain model, which only exists once the WebFX platform has
     * booted — so a check that wanted to see the class and field colours would have to boot the whole
     * stack to look at three colours. This seam lets it hand over the names directly.
     */
    DqlSyntaxDecorator(DqlColouring.Vocabulary fixed) {
        this.dataSourceId = null;
        this.vocabulary = fixed == null ? DqlColouring.Vocabulary.EMPTY : fixed;
        this.settled = true;
    }

    @Override
    public RichParagraph createRichParagraph(CodeTextModel model, int index) {
        RichParagraph.Builder paragraph = RichParagraph.builder();
        String line = model.getPlainText(index);
        if (line == null || line.isEmpty())
            return paragraph.build();
        int at = 0;
        String root = rootClassOf(model, index);
        // WHOSE LINE IS IT. The editor has two verbs and one lexer: a call is not DQL, and handing it
        // to a DQL lexer paints a hyphenated endpoint name as three identifiers and an argument as a
        // literal. CallColouring answers null for everything that is not a call, so this reads as the
        // ordinary path with one exception rather than as a fork.
        boolean inComment = startsInsideBlockComment(model, index);
        java.util.List<DqlColouring.Span> spans = CallColouring.spans(line, inComment);
        if (spans == null)
            spans = DqlColouring.spans(line, vocabulary(), inComment, root);
        for (DqlColouring.Span span : spans) {
            if (span.start() > at)
                paragraph.addSegment(line.substring(at, span.start()), plainStyle());
            String text = line.substring(span.start(), span.end());
            paragraph.addSegment(text, styleOf(span.kind(), text, span.owner()));
            at = span.end();
        }
        if (at < line.length())
            paragraph.addSegment(line.substring(at), plainStyle());   // the tail, and the whole line when nothing matched
        return paragraph.build();
    }

    /**
     * Whether this paragraph opens in the middle of a {@code /* *}{@code /} left open above it.
     *
     * <p>Worked out by reading the paragraphs above, every time. That is O(n) per paragraph and so
     * O(n²) for the document, which would be indefensible in a code editor and is nothing here: this is
     * a scratchpad holding a handful of short statements, and the alternative — caching the state per
     * line and keeping it right across edits — is the kind of bookkeeping that is wrong for a week
     * before anybody notices a line is the wrong colour.
     */
    /**
     * The class the fields on this line belong to, from the statement the line is part of.
     *
     * <p>A decorator is handed ONE LINE, and the {@code from} that says what the line is about may be
     * on another: {@code select name} above {@code from AllocationRule} is two paragraphs and one
     * question. So the statement is gathered first — blank lines are what separate statements in this
     * editor, the same rule {@code StatementBlocks} applies to the text as a whole — and the root is
     * read from that.
     *
     * <p>Costs a walk over the statement per line decorated, which is a few short lines of text; a
     * decorator is asked only about paragraphs that changed, so this is a keystroke's worth of work on
     * the statement being typed, not on the editor's whole contents.
     */
    private String rootClassOf(CodeTextModel model, int index) {
        int first = index, last = index, count = model.size();
        while (first > 0 && !isBlank(model, first - 1))
            first--;
        while (last + 1 < count && !isBlank(model, last + 1))
            last++;
        StringBuilder statement = new StringBuilder();
        for (int i = first; i <= last; i++) {
            if (i > first)
                statement.append('\n');
            String text = model.getPlainText(i);
            if (text != null)
                statement.append(text);
        }
        return DqlColouring.rootClassOf(statement.toString(), vocabulary());
    }

    private static boolean isBlank(CodeTextModel model, int index) {
        String text = model.getPlainText(index);
        return text == null || text.isBlank();
    }

    private static boolean startsInsideBlockComment(CodeTextModel model, int index) {
        if (index <= 0)
            return false;
        StringBuilder above = new StringBuilder();
        for (int i = 0; i < index; i++) {
            String text = model.getPlainText(i);
            if (text != null)
                above.append(text);
            above.append('\n');
        }
        return DqlComments.endsInsideBlockComment(above.toString());
    }

    /**
     * Nothing to do, even now that a paragraph's colour can depend on the ones above it.
     *
     * <p>{@code CodeTextModel.getParagraph} caches nothing — it calls the decorator afresh every time —
     * so a paragraph re-rendered for any reason picks the new state up by itself, and a pad opened with
     * a block comment already in it is right from the first frame.
     *
     * <p>What this cannot promise is that the control re-asks for a paragraph the operator did NOT
     * touch. Typing {@code /*} on one line may therefore leave the lines below it coloured as code
     * until something causes them to be drawn again. The cure, if it ever grates, is the refresh the
     * {@code SyntaxDecorator} contract offers — {@code fireChangeEvent} from here, behind a guard
     * against re-entering itself — and it is not worth that until somebody says it grates.
     */
    @Override
    public void handleChange(CodeTextModel model, TextPos start, TextPos end, int top, int added, int bottom) {
    }


    /** Asked on the FX thread only, which is where decoration happens, so no synchronisation. */
    private DqlColouring.Vocabulary vocabulary() {
        if (!settled) {
            DqlColouring.Vocabulary read = DqlColouring.Vocabulary.of(dataSourceId);
            if (!read.classNames().isEmpty()) {
                vocabulary = read;
                settled = true;
            }
        }
        return vocabulary;
    }
}
