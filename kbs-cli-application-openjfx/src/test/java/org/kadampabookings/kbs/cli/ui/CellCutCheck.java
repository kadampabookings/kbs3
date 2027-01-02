package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlEntityTable.Value;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.lang.reflect.Method;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.wordsIn;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * A group cell that will not fit says so, instead of stopping mid-word.
 *
 * <h3>Why this check exists</h3>
 *
 * <p>The sibling of {@link HeaderCutCheck}, and the opposite failure. A painted HEADER is drawn at the
 * width of its own words and spills out of its column; a CELL cannot spill, because JavaFX hangs a clip
 * the width of the column on every one (measured, CellProbe 2026-12-17: a 213-wide graphic in a 60-wide
 * cell, clip {@code Rectangle[0,0,60,24]}). It is cut exactly at the edge, mid-glyph, silently.
 *
 * <p>Which is the worse of the two to leave alone. A smeared header is visibly broken and a reader
 * distrusts it; a group cut clean at the column edge is not visibly anything. {@code United Kingdom ·
 * Europe} in a narrow column reads as a country called {@code United Kin}. A plain cell never had this
 * problem — JavaFX ellipsises its TEXT — so the one kind of cell drawn as NODES was the one kind that
 * could lie about what it held.
 *
 * <p>So: the box is held to the cell's own content width, what will not fit is clipped, and the clip
 * stops short of a mark that says it was cut. The tooltip, which has always carried the whole value, is
 * what the mark sends the reader to.
 *
 * @author Claude Code
 */
public class CellCutCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("CellCutCheck", CellCutCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Class<?> resultType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Class<?> viewType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView");
        Method show = KbsCliUiApplication.class.getDeclaredMethod("show", viewType, resultType);
        show.setAccessible(true);
        Object view = call(app, "targetView", false);

        // THE SHAPE THAT BREAKS: `country.(name, continent.name)` -- one column, one cell, several
        // members drawn as several pieces, which is the only cell in this grid made of nodes.
        // LONG ENOUGH THAT NO FONT MAKES IT FIT. The first version of this check used "United Kingdom
        // · Europe", which wanted 137 points in 132 of room -- a five-point overflow, and a check that
        // would have started passing for the wrong reason the day the grid's face changed.
        String reads = "United Kingdom of Great Britain and Northern Ireland · Western Europe";
        Value group = new Value(reads, Value.Kind.GROUP,
            new Value[]{new Value("United Kingdom of Great Britain and Northern Ireland",
                                  Value.Kind.OTHER, null, null),
                        new Value("Western Europe", Value.Kind.OTHER, null, null)}, null);
        Object base = resultType.getDeclaredConstructor(String[].class, List.class, String.class)
            .newInstance(new Object[]{new String[]{"country"},
                                      List.<String[]>of(new String[]{reads}), "a group read"});
        Method withEntities = resultType.getDeclaredMethod("withEntities", List.class);
        withEntities.setAccessible(true);
        Method withValues = resultType.getDeclaredMethod("withValues", Value[][].class);
        withValues.setAccessible(true);
        Object result = withValues.invoke(withEntities.invoke(base, List.of()),
                                          (Object) new Value[][]{{group}});
        show.invoke(app, view, result);

        TableView<?> grid = (TableView<?>) field(view, "table");

        section("1. A group wider than its cell is held to the cell");
        // THE GRID IS NARROWED, NOT THE COLUMN: this table resizes its columns to fill it, so a
        // prefWidth set on the column is overwritten by the policy before the first cell is drawn.
        settle(stage, grid, 140);
        TableCell<?, ?> cell = cellWithABox(grid);
        check("the cell is drawn as a box of words and not as one string", cell != null);
        StackPane box = (StackPane) cell.getGraphic();
        HBox words = wordsIn(box);
        check("there are words in it", words != null);
        double room = cell.getWidth() - cell.getInsets().getLeft() - cell.getInsets().getRight();
        // THE BUG, IN ONE LINE: unbound, the box is laid out at the width of its own words -- 150-odd
        // in a 90-wide cell -- and the cell's clip takes the rest off without a word.
        check(String.format("the words would like %.0f and the cell has room for %.0f",
                            words.prefWidth(-1), room), words.prefWidth(-1) > room);
        check(String.format("the box took the room and no more: %.1f", box.getWidth()),
              box.getWidth() <= room + 1);
        check(String.format("and the words inside it with it: %.1f", words.getWidth()),
              words.getWidth() <= box.getWidth() + 0.5);

        section("2. What will not fit is clipped, and the clip leaves the mark room");
        Rectangle clip = (Rectangle) words.getClip();
        check("the words are clipped", clip != null);
        check(String.format("to no more than the box: %.1f", clip.getWidth()),
              clip.getWidth() <= box.getWidth() + 0.5);
        check("and as tall as the cell", clip.getHeight() >= box.getHeight() - 0.5);
        Text mark = markOf(box);
        check("there is a mark, and it is shown", mark != null && mark.isVisible());
        check("it is the same one a plain cell beside it would use: " + mark.getText(),
              new Label().getEllipsisString().equals(mark.getText()));
        check(String.format("the two together still fit the cell: %.1f + %.1f vs %.1f",
                            clip.getWidth(), mark.prefWidth(-1), box.getWidth()),
              clip.getWidth() + mark.prefWidth(-1) <= box.getWidth() + 0.5);
        check(String.format("and the mark begins exactly where the clip stops: %.1f vs %.1f",
                            mark.getLayoutX() + mark.getTranslateX(), words.getLayoutX() + clip.getWidth()),
              Math.abs(mark.getLayoutX() + mark.getTranslateX()
                       - (words.getLayoutX() + clip.getWidth())) < 1);
        check("and the words start at the left, so the FIRST member is the one kept",
              words.getAlignment() == Pos.CENTER_LEFT);

        section("2b. And the cut falls between two letters, not through one");
        // HALF A LETTER IS A DIFFERENT LETTER, which is the whole of this section. Found by opening
        // the window rather than by any check: `United Kingdom of Great B` with the B sliced down its
        // stem reads as an E, and nothing on screen says otherwise. The plain cell in the same row,
        // truncated by JavaFX itself, has always stopped at a whole character.
        //
        // AT A RANGE OF WIDTHS, NOT ONE, and that is not thoroughness for its own sake: whether any
        // single width cuts mid-glyph is an accident of the string and the font. Written against one
        // width this section passed on the broken build, because that width happened to land on a
        // letter's end. The sweep is what makes the negative control below mean anything.
        int tried = 0, whole = 0, sliced = 0, flush = 0;
        for (double wide = 130; wide <= 330; wide += 7) {
            settle(stage, grid, wide);
            StackPane at = (StackPane) cellWithABox(grid).getGraphic();
            HBox said = wordsIn(at);
            Text says = markOf(at);
            if (says == null || !says.isVisible())
                continue;                       // not cut at this width: nothing to land anywhere
            tried++;
            double stop = ((Rectangle) said.getClip()).getWidth(), edge = at.getWidth() - says.prefWidth(-1);
            if (WindowCheckSupport.betweenLetters(said, stop)
                && WindowCheckSupport.nothingMoreFits(said, stop, edge))
                whole++;
            if (Math.abs(says.getLayoutX() + says.getTranslateX() - (said.getLayoutX() + stop)) < 1)
                flush++;
            // What the clip used to stop at: the box less the mark, wherever in a letter that fell.
            if (!WindowCheckSupport.betweenLetters(said, edge))
                sliced++;
        }
        check("cut at " + tried + " widths, and at every one the clip lands where a letter ends"
              + " with nothing more that would have fitted: " + whole, tried > 10 && whole == tried);
        check("and at every one the mark begins where the clip stops: " + flush, flush == tried);
        // THE NEGATIVE CONTROL. Without it this section passes on a build that never moved the clip
        // at all, which is exactly what happened the first time it was written.
        check("while the edge it used to stop at would have sliced one at " + sliced + " of them",
              sliced > 0);

        section("3. A group that fits is not marked at all");
        settle(stage, grid, 640);
        TableCell<?, ?> roomy = cellWithABox(grid);
        check("the cell is still a box of words", roomy != null);
        StackPane wide = (StackPane) roomy.getGraphic();
        HBox all = wordsIn(wide);
        check("which now fits", all != null && all.prefWidth(-1) <= wide.getWidth() + 0.5);
        Text none = markOf(wide);
        check("so nothing says it was cut", none != null && !none.isVisible());
        check("and the whole value is there to read: " + all.getChildren().size() + " pieces",
              all.getChildren().size() >= 3);      // two members and the separator between them
    }

    /**
     * Lay the window out, then narrow the grid, then lay out the grid alone.
     *
     * <p>IN THAT ORDER. Laying the window out again after the resize hands the grid the width of the
     * pane it sits in and the narrowing is undone — which is how this check first reported a cell 799
     * wide that it had just asked to be 140.
     *
     * <p>Twice, because the first pass is what gives the cell a width for its binding to read, and the
     * box can only take the room on the pass after the room is known.
     */
    private static void settle(Stage stage, TableView<?> grid, double width) {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        for (int pass = 0; pass < 2; pass++) {
            grid.resize(width, 200);
            grid.applyCss();
            grid.layout();
        }
    }

    private static TableCell<?, ?> cellWithABox(TableView<?> grid) {
        for (Node node : grid.lookupAll(".table-cell"))
            if (node instanceof TableCell<?, ?> cell && cell.getGraphic() instanceof StackPane)
                return cell;
        return null;
    }

    /** The mark is the one piece of text the box holds itself, beside the words. */
    private static Text markOf(StackPane box) {
        for (Node node : box.getChildren())
            if (node instanceof Text text)
                return text;
        return null;
    }
}
