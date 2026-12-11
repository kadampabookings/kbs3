package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.TextOffsets;
import dev.webfx.stack.db.query.cli.WindowLayout;
import javafx.scene.text.Font;
import jfx.incubator.scene.control.richtext.CodeArea;
import jfx.incubator.scene.control.richtext.SelectionSegment;
import jfx.incubator.scene.control.richtext.TextPos;
import jfx.incubator.scene.control.richtext.model.StyleAttributeMap;

/**
 * The statement box: a {@link CodeArea} wearing the three or four methods the window used to call on a
 * {@code TextArea}.
 *
 * <h3>Why an adapter and not a search-and-replace</h3>
 *
 * <p>A rich-text control counts positions as (paragraph, offset); everything this window does with the
 * caret — choosing the statement to run, inserting a field name where you are pointing — counts characters
 * from the start of the text. Converting at each call site would put the same loop-with-a-newline-in-it in
 * four places, and the cost of getting it wrong is not a crash but the wrong statement running against a
 * real database. So the conversion happens once, here, over {@link TextOffsets}, which has its own cases.
 *
 * <p>The methods are deliberately NOT named {@code getSelectedText} / {@code getCaretPosition}. Those are
 * TextArea's names for TextArea's flat-offset world, and a method here with the same name and a different
 * coordinate system is how somebody later assumes the old semantics and is quietly right four times out
 * of five.
 *
 * @author Claude Code
 */
final class DqlEditor extends CodeArea {

    DqlEditor(Object dataSourceId, String initialText) {
        this(new DqlSyntaxDecorator(dataSourceId), initialText);
    }

    /** With a decorator already made — the seam a rendering check uses to supply a known vocabulary. */
    DqlEditor(DqlSyntaxDecorator decorator, String initialText) {
        setSyntaxDecorator(decorator);
        // Line numbers off: the pad holds a handful of short statements, and a gutter on four lines reads
        // as a listing rather than as the box you type in.
        setLineNumbersEnabled(false);
        setFont(Font.font("Monospaced", WindowLayout.DEFAULT_EDITOR_FONT_SIZE));
        if (initialText != null)
            setText(initialText);
    }

    /** What is selected, or "" — never null, because the only caller asks {@code isBlank()} of it. */
    String selectedText() {
        SelectionSegment selection = getSelection();
        if (selection == null || selection.isCollapsed())
            return "";
        TextPos min = selection.getMin(), max = selection.getMax();
        return TextOffsets.between(getText(), min.index(), min.offset(), max.index(), max.offset());
    }

    /** Where the caret is, counted from the start of the whole text, as {@code StatementBlocks} wants it. */
    int caretOffset() {
        TextPos caret = getCaretPosition();
        return caret == null ? 0 : TextOffsets.flatOffset(getText(), caret.index(), caret.offset());
    }

    /** Puts text in at the caret, with no style of its own so the decorator decides its colour. */
    void insertAtCaret(String text) {
        TextPos caret = getCaretPosition();
        if (text != null && !text.isEmpty())
            insertText(caret == null ? TextPos.ZERO : caret, text, StyleAttributeMap.EMPTY);
    }

    /**
     * Adds a statement at the END of whatever is already there, a blank line between them.
     *
     * <p>Not {@code setText}. Double-clicking a class used to replace the box wholesale, which threw
     * away however many statements somebody had built up — the box is a scratchpad people work in, not
     * a field showing one value, and the blank line is how its statements are already separated.
     *
     * <p>The caret follows the new statement, and that is not a flourish: appended below the fold, it
     * looks exactly like nothing having happened, and the next thing somebody types would land wherever
     * the caret had been left instead.
     */
    void appendStatement(String statement) {
        if (statement == null || statement.isEmpty())
            return;
        String existing = getText();
        StringBuilder added = new StringBuilder();
        // Measured against what is ALREADY there, so a box ending in one newline gains one and a box
        // ending in two gains none — the separator is always exactly one blank line, never two.
        if (!existing.isEmpty()) {
            if (!existing.endsWith("\n"))
                added.append('\n');
            if (!existing.endsWith("\n\n"))
                added.append('\n');
        }
        added.append(statement);
        insertText(getDocumentEnd(), added.toString(), StyleAttributeMap.EMPTY);
        select(getDocumentEnd());
    }

    /**
     * Re-draws the text in the current theme's colours.
     *
     * <p>A {@code SyntaxDecorator} is asked for a paragraph when that paragraph changes, so a palette
     * that changed under it is not noticed by anything: the statement keeps its old colours until the
     * next keystroke, one line at a time. Handing the text back to the model is the blunt way to ask for
     * all of it again, so the caret is put back afterwards — losing the caret on a theme flip would be a
     * small rudeness in a box people are mid-sentence in.
     */
    void refreshColours() {
        TextPos caret = getCaretPosition();
        setText(getText());
        if (caret != null)
            select(caret);
    }

    /**
     * Tells the colourer which classes the running caller may not read, so their names go red.
     *
     * <p>Does not redraw by itself: a SyntaxDecorator is asked for a paragraph only when that
     * paragraph changes, so this is set once and {@link #refreshColours()} is what makes a change of
     * caller show on text that is already on screen.
     */
    void setRefusedClass(java.util.function.Predicate<String> refused) {
        if (getSyntaxDecorator() instanceof DqlSyntaxDecorator decorator)
            decorator.setRefusedClass(refused);
    }

    /** Tells the colourer which columns are refused to the running caller, so their names go red. */
    void setRefusedField(java.util.function.BiPredicate<String, String> refused) {
        if (getSyntaxDecorator() instanceof DqlSyntaxDecorator decorator)
            decorator.setRefusedField(refused);
    }

    /** The point size the statement is drawn at. Monospaced throughout: this is code, not prose. */
    void setFontSize(int points) {
        setFont(Font.font("Monospaced", points));
    }

    /** Calls {@code whenChanged} after every edit — the replacement for {@code textProperty()}. */
    void onTextChanged(Runnable whenChanged) {
        getModel().addListener(change -> whenChanged.run());
    }
}
