package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.TreeTableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import java.lang.reflect.Method;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The graph in place of the grid: when it is offered, what it replaces, and what stands down for it.
 *
 * <h3>Why the toggle has to go dead</h3>
 *
 * <p>Most answers in this window have no entities behind them -- a plan, a write receipt, an aggregate.
 * A Tree button that looked pressable on those would promise a graph of nothing, which is the same
 * failure the Raw button had for every anonymous read until today: a grey button and a live one are
 * told apart at a glance, and only one of them is a statement about the answer.
 *
 * @author Claude Code
 */
public class EntityExplorerCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("EntityExplorerCheck", EntityExplorerCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Class<?> resultType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Class<?> viewType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView");
        Method both = KbsCliUiApplication.class.getDeclaredMethod("bothReadings", DqlResult.class, String.class,
            DqlEntityTable.Table.class, boolean.class, String.class);
        Method show = KbsCliUiApplication.class.getDeclaredMethod("show", viewType, resultType);
        Method showExplorer = KbsCliUiApplication.class.getDeclaredMethod("showExplorer", viewType);
        Method syncShapes = KbsCliUiApplication.class.getDeclaredMethod("syncShapes", viewType);
        for (Method m : new Method[]{both, show, showExplorer, syncShapes})
            m.setAccessible(true);

        String statement = "select id,name,country.name from Organization";
        QueryResultBuilder sent = QueryResultBuilder.create(1, 4);
        sent.setValue(0, 0, 242);
        sent.setValue(0, 1, "A Centre");
        sent.setValue(0, 2, 77);
        sent.setValue(0, 3, "United Kingdom");
        var rows = sent.build();
        DqlEntityTable.Table entities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID, statement, rows, false);
        // IF THIS IS NULL THE WHOLE CHECK PROVES NOTHING, so it is asserted rather than branched on.
        check("the fixture maps to entities", entities != null && entities.entities() != null);
        Object answer = both.invoke(app, new DqlResult(rows), statement, entities, false, "");
        Object nothing = both.invoke(app, new DqlResult(rows), statement, null, false, "");

        section("One control naming all three shapes, in the order they step away from the rows");
        ToggleButton tree = (ToggleButton) WindowCheckSupport.field(app, "treeShape");
        ToggleButton grid = (ToggleButton) WindowCheckSupport.field(app, "tableShape");
        javafx.scene.control.CheckMenuItem rawItem =
            (javafx.scene.control.CheckMenuItem) WindowCheckSupport.field(app, "rawReadingItem");
        HBox bar = (HBox) WindowCheckSupport.field(app, "resultBar");
        HBox choice = (HBox) WindowCheckSupport.field(app, "shapeChoice");
        check("the bar holds the control", bar.getChildren().contains(choice));
        check("which holds both shapes", choice.getChildren().containsAll(
              java.util.List.of(tree, grid)));
        check("Tree, then Table",
              choice.getChildren().indexOf(tree) < choice.getChildren().indexOf(grid));
        // RAW IS NOT A SHAPE, so it is not here. It asks which GRID, which only a grid can be asked,
        // and it lives on the table it re-reads.
        check("and Raw is not among them", !choice.getChildren().contains(rawItem));
        // THE MIDDLE STATE HAS A NAME NOW. With two toggles, "the table a client draws" was whatever
        // you got by switching Tree off -- the only one of the three you could not point at.
        check("and the ordinary one is a segment like the others, not an absence",
              "Table".equals(grid.getText()) && grid.getOnAction() != null);
        check("each of them does something when pressed", tree.getOnAction() != null
              && grid.getOnAction() != null);
        // Separated, or two touching buttons read as one wide button with a lit patch in it.
        check("with a hairline between them", choice.getChildren().size() == 3);
        // EVERY CONTROL IN THE BAR, not just this one. The bar squeezes its buttons to "…" when the
        // status label is long -- which is exactly when a refusal is on screen and you want to press
        // one. Rerun, Statement and Pin were each added without joining the list that prevents it, and
        // so was Tree. A check naming only Tree would let the next one through the same way.
        java.util.List<javafx.scene.Node> everything = new java.util.ArrayList<>(bar.getChildren());
        everything.addAll(choice.getChildren());   // the segments are a level down now
        for (javafx.scene.Node each : everything) {
            if (!(each instanceof javafx.scene.control.Labeled labelled) || each == status(app))
                continue;
            check("'" + labelled.getText() + "' keeps its width when the bar is tight",
                  labelled.getMinWidth() == javafx.scene.layout.Region.USE_PREF_SIZE);
        }

        section("Offered only where there are entities to walk");
        Object view = WindowCheckSupport.call(app, "targetView", false);
        show.invoke(app, view, nothing);
        check("an answer with none leaves it dead", tree.isDisabled());
        show.invoke(app, view, answer);
        check("an answer with entities wakes it", !tree.isDisabled());
        check("but the grid is still what is on screen", !treeShown(view));

        section("The graph TAKES the grid's place, as a plan does");
        BorderPane holder = (BorderPane) WindowCheckSupport.field(view, "holder");
        Object table = WindowCheckSupport.field(view, "table");
        showExplorer.invoke(app, view);
        TreeTableView<?> explorer = (TreeTableView<?>) WindowCheckSupport.field(view, "explorer");
        check("the tree is in the middle now", holder.getCenter() == explorer);
        check("the toggle says so", tree.isSelected() && treeShown(view));
        check("two columns: a field, and a value with a column of its own",
              explorer.getColumns().size() == 2);
        // The root is the list itself and has nothing to say; showing it would put one permanent line
        // above the answer that opens onto all of it.
        check("the root is hidden, so the rows are the top level", !explorer.isShowRoot());
        check("one line per row of the answer", explorer.getRoot().getChildren().size() == 1);
        check("which opens, because the row has fields the query loaded",
              !explorer.getRoot().getChildren().get(0).isLeaf());

        section("A name is written the same way here as in the statement above");
        javafx.scene.control.TreeItem<?> row = explorer.getRoot().getChildren().get(0);
        Object rowNode = row.getValue();
        // The fixture's fields, in the order the tree puts them: what the entity holds, then what it
        // points at. `name` was named by the statement; `country` is the foreign key the join needed.
        Object plain = ((javafx.scene.control.TreeItem<?>) row.getChildren().get(0)).getValue();
        Object link = ((javafx.scene.control.TreeItem<?>) row.getChildren().get(1)).getValue();
        Theme.Syntax palette = Theme.syntax();
        check("a row takes the class colour", palette.entity().equals(paint(explorer, 0, rowNode)));
        check("a field takes the field colour", palette.field().equals(paint(explorer, 0, plain)));
        // `country · Country 77` -- the field and what it leads to, as one fact, in the column that
        // answers "what is this line". The value column is then free to say only what is inside it.
        check("a field that leads somewhere names it beside itself: " + flowText(explorer, 0, link),
              ("country · " + target(link)).equals(flowText(explorer, 0, link)));
        check("the field half is still a field",
              palette.field().equals(fill(explorer, 0, link, "country")));
        check("and the half naming a class is still a class",
              palette.entity().equals(fill(explorer, 0, link, "Country 77")));
        check("the dot joining them is punctuation, not a third thing being said",
              Theme.EXPIRED.get().equals(fill(explorer, 0, link, " · ")));
        // Bold for the reason the editor gives: a thin stroke never reaches its own colour.
        check("and both are bold", style(explorer, 0, rowNode).contains("bold")
                                   && style(explorer, 0, plain).contains("bold"));
        check("a field the statement named is upright", !style(explorer, 0, plain).contains("italic"));
        // ITALIC RATHER THAN GREY: the field still has to say what KIND of name it is, so the mark
        // that says nobody asked for it cannot be the colour.
        check("one nobody asked for is italic, and keeps its colour",
              part(explorer, 0, link, "country").getStyle().contains("italic")
              && palette.field().equals(fill(explorer, 0, link, "country")));
        check("its name is on the left: " + text(explorer, 0, rowNode),
              "Organization 242".equals(text(explorer, 0, rowNode)));

        section("An object previews itself, and the drawing says what the text says");
        // THE AGREEMENT IS THE POINT. The coloured preview and value() are two renderings of one list,
        // and the only thing stopping them drifting -- until the one nobody looks at is the wrong one
        // -- is that this fails when they disagree.
        check("a row's preview reads as its value does: " + flowText(explorer, 1, rowNode),
              flowText(explorer, 1, rowNode).equals(value(rowNode)));
        check("and so does a link's: " + flowText(explorer, 1, link),
              flowText(explorer, 1, link).equals(value(link)));
        check("a field name inside the preview is still a field name",
              palette.field().equals(fill(explorer, 1, rowNode, "name")));
        check("the drawn cell carries no plain text of its own, only the parts",
              text(explorer, 1, rowNode).isEmpty());
        // ONE LINE, AT ANY WIDTH. This was a TextFlow until a row came out five hundred pixels tall:
        // asked how tall it wants to be at a narrow width, a TextFlow answers with the height of the
        // paragraph it would wrap into, and the cell reserved all of it. Asked at 100px, a layout that
        // wraps gives itself away; one that does not is unmoved.
        // MEASURED ON THE LAID-OUT WINDOW, not asked of the layout in isolation. The first version of
        // this assertion asked the preview how tall it would like to be at 100px and was satisfied by
        // the answer -- and a TextFlow, which really did make rows five hundred pixels tall, passed it.
        // What goes wrong goes wrong during layout inside a cell, so that is where it has to be read.
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        double tallest = 0;
        for (javafx.scene.Node drawn : explorer.lookupAll(".tree-table-row-cell"))
            tallest = Math.max(tallest, drawn.getBoundsInLocal().getHeight());
        double oneLine = new javafx.scene.text.Text("Xg").getLayoutBounds().getHeight();
        // NO EMPTY THIRD COLUMN. Left to their preferred widths the two columns stop where they stop
        // and the table draws a nameless remainder beside them -- a column that holds nothing and
        // never can. Measured on the laid-out table, because it is a question about what it does with
        // the width it is given.
        double taken = 0;
        for (javafx.scene.control.TreeTableColumn<?, ?> column : explorer.getColumns())
            taken += column.getWidth();
        check("the columns fill the table: " + Math.round(taken) + "px of "
              + Math.round(explorer.getWidth()), explorer.getWidth() > 0
              && taken >= explorer.getWidth() - 4);
        check("a row with a preview in it is one line tall: " + Math.round(tallest) + "px, where a"
              + " line is " + Math.round(oneLine) + "px", tallest > 0 && tallest < oneLine * 3);

        section("The grid is one press away, and the reading waits on the grid");
        check("Table stays live while the graph is up", !grid.isDisabled());
        check("and the graph is what is lit", tree.isSelected() && !grid.isSelected());
        // THE MENU CANNOT BE OPENED FROM HERE, and does not need to be: the entities are the same
        // objects on both readings, so under the tree "which reading" changes nothing you can see.
        check("the raw reading rides on the table, which is not on screen",
              WindowCheckSupport.field(view, "table") instanceof javafx.scene.control.TableView<?> t
              && t.getContextMenu() != null && t.getContextMenu().getItems().contains(rawItem));
        grid.fire();
        check("pressing Table leaves the graph", !treeShown(view) && grid.isSelected());
        tree.fire();
        check("and the graph is still there to go back to", treeShown(view) && tree.isSelected());

        section("A new answer comes back as a grid");
        WindowCheckSupport.call(view, "showRows");
        check("the grid is in the middle again", holder.getCenter() == table);
        syncShapes.invoke(app, view);
        check("and the toggle is no longer pressed", !tree.isSelected() && !treeShown(view));

        section("Except that the choice is remembered, across answers and across restarts");
        // Somebody walking a graph runs a statement, opens what it returned, changes the statement and
        // runs it again. Dropping back to the grid each time would make the tree something you
        // re-open rather than something you are in.
        check("a fresh window opens as a grid", !dev.webfx.stack.db.query.cli.WindowLayout
              .DEFAULT_EXPLORER_TREE);
        WindowCheckSupport.set(app, "preferExplorer", true);
        show.invoke(app, view, answer);
        check("but once chosen, the next answer opens as the tree", treeShown(view));
        // The same line that honours the preference is the one that declines to where there is
        // nothing to walk: a plan and a write receipt come through here too.
        WindowCheckSupport.call(view, "showRows");
        show.invoke(app, view, nothing);
        check("an answer with nothing to walk still opens as a grid", !treeShown(view));
        check("and the button is dead rather than pressed", tree.isDisabled() && !tree.isSelected());

        // BOTH WAYS, which is the half a preference written only on the way IN would miss: choosing a
        // table while standing in the tree has to be remembered as "not the tree", or the very next
        // answer re-opens the graph and the operator's click is undone by the thing that recorded it.
        show.invoke(app, view, answer);
        check("the tree is back, as the preference still says", treeShown(view));
        grid.fire();
        check("choosing Table leaves it", !treeShown(view) && grid.isSelected());
        show.invoke(app, view, answer);
        check("and leaving is remembered too — the next answer opens as a grid", !treeShown(view));
    }

    /** Draws one cell of one column off-screen, so what the operator would see can be asserted. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static javafx.scene.control.TreeTableCell<?, ?> drawn(TreeTableView<?> explorer, int column,
                                                                  Object node) throws Exception {
        javafx.scene.control.TreeTableColumn col =
            (javafx.scene.control.TreeTableColumn) explorer.getColumns().get(column);
        javafx.scene.control.TreeTableCell cell =
            (javafx.scene.control.TreeTableCell) col.getCellFactory().call(col);
        Method update = javafx.scene.control.Cell.class.getDeclaredMethod("updateItem", Object.class,
                                                                          boolean.class);
        update.setAccessible(true);
        update.invoke(cell, node, false);
        return cell;
    }

    private static javafx.scene.paint.Paint paint(TreeTableView<?> explorer, int column, Object node)
        throws Exception {
        return drawn(explorer, column, node).getTextFill();
    }

    private static String style(TreeTableView<?> explorer, int column, Object node) throws Exception {
        String style = drawn(explorer, column, node).getStyle();
        return style == null ? "" : style;
    }

    private static String text(TreeTableView<?> explorer, int column, Object node) throws Exception {
        String text = drawn(explorer, column, node).getText();
        return text == null ? "" : text;
    }

    /** Everything the drawn preview says, in order — what a reader would see as one line. */
    private static String flowText(TreeTableView<?> explorer, int column, Object node) throws Exception {
        StringBuilder said = new StringBuilder();
        for (javafx.scene.Node piece : flow(explorer, column, node).getChildrenUnmodifiable())
            said.append(((javafx.scene.text.Text) piece).getText());
        return said.toString();
    }

    /** The colour one run of the preview is drawn in. */
    private static javafx.scene.paint.Paint fill(TreeTableView<?> explorer, int column, Object node,
                                                 String said) throws Exception {
        javafx.scene.text.Text piece = part(explorer, column, node, said);
        return piece == null ? null : piece.getFill();
    }

    /** One run of a composed cell, found by what it says. */
    private static javafx.scene.text.Text part(TreeTableView<?> explorer, int column, Object node,
                                               String said) throws Exception {
        for (javafx.scene.Node piece : flow(explorer, column, node).getChildrenUnmodifiable())
            if (said.equals(((javafx.scene.text.Text) piece).getText()))
                return (javafx.scene.text.Text) piece;
        return null;
    }

    private static String target(Object node) throws Exception {
        return (String) node.getClass().getMethod("target").invoke(node);
    }

    /**
     * The preview's layout, as a Region and not as whichever class it happens to be.
     *
     * <p>So the height assertion below is about BEHAVIOUR -- does this stay one line -- rather than
     * about the layout being an HBox. A check that named the class would pass the day somebody
     * swapped in another wrapping layout.
     */
    private static javafx.scene.layout.Region flow(TreeTableView<?> explorer, int column, Object node)
        throws Exception {
        return (javafx.scene.layout.Region) drawn(explorer, column, node).getGraphic();
    }

    private static String value(Object node) throws Exception {
        Method value = node.getClass().getMethod("value");
        return (String) value.invoke(node);
    }

    /** The bar's status label, which is the one control that MUST be allowed to shrink. */
    private static Object status(KbsCliUiApplication app) throws Exception {
        return WindowCheckSupport.field(app, "status");
    }

    /** Whether the reading on screen is the raw one, asked of the result rather than of the button. */
    private static boolean rawShown(Object view) throws Exception {
        Object shown = WindowCheckSupport.field(view, "shown");
        Method reading = shown.getClass().getDeclaredMethod("rawReading");
        reading.setAccessible(true);
        return (boolean) reading.invoke(shown);
    }

    private static boolean treeShown(Object view) throws Exception {
        return (boolean) WindowCheckSupport.field(view, "treeShown");
    }
}
