package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlColouring;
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

    private static StyleAttributeMap styleOf(DqlColouring.Kind kind) {
        Theme.Syntax palette = Theme.syntax();
        Color colour = switch (kind) {
            case KEYWORD -> palette.keyword();
            case CLASS -> palette.entity();
            case FIELD -> palette.field();
            case PARAMETER -> palette.parameter();
        };
        // Bold for the two that are not part of the schema: the language's own words, and the holes a
        // caller fills in. The names of things stay regular weight so a statement does not shout.
        boolean bold = kind == DqlColouring.Kind.KEYWORD || kind == DqlColouring.Kind.PARAMETER;
        return StyleAttributeMap.builder().setTextColor(colour).setBold(bold).build();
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
        for (DqlColouring.Span span : DqlColouring.spans(line, vocabulary())) {
            if (span.start() > at)
                paragraph.addSegment(line.substring(at, span.start()), plainStyle());
            paragraph.addSegment(line.substring(span.start(), span.end()), styleOf(span.kind()));
            at = span.end();
        }
        if (at < line.length())
            paragraph.addSegment(line.substring(at), plainStyle());   // the tail, and the whole line when nothing matched
        return paragraph.build();
    }

    /**
     * Nothing to do: every paragraph is lexed on its own, so a change to one cannot alter the colouring of
     * another and there is no cross-paragraph state to repair. A decorator that tracked, say, an open
     * block comment would need this.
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
