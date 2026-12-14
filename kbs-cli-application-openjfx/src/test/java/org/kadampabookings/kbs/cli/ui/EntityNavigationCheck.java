package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlEntityTree;
import dev.webfx.stack.db.query.cli.DqlResult;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableView;
import javafx.stage.Stage;

import java.lang.reflect.Method;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * A name drawn in the grid opens the graph at the object it names.
 *
 * <p>The grid writes {@code Country 77} and the explorer writes {@code Country 77}: the same object,
 * said the same way in two places, and this is the step between them. What is asserted here is the
 * step, not the drawing — that pressing the name really changes what is on screen, really opens the
 * row the reader was looking at, and really lands on that object rather than near it.
 *
 * @author Claude Code
 */
public final class EntityNavigationCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("EntityNavigationCheck", EntityNavigationCheck::checks);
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
        for (Method m : new Method[]{both, show}) m.setAccessible(true);

        // Two rows, so "the row the reader was on" is a claim that can fail. Columns 2 and 4 carry the
        // group's members and 0 and 3 the keys that reach them — measured, not assumed.
        QueryResultBuilder sent = QueryResultBuilder.create(2, 5);
        sent.setValue(0, 0, 242); sent.setValue(0, 1, "A Centre");
        sent.setValue(0, 2, 77);  sent.setValue(0, 3, 77); sent.setValue(0, 4, "United Kingdom");
        sent.setValue(1, 0, 156); sent.setValue(1, 1, "B Centre");
        sent.setValue(1, 2, 159); sent.setValue(1, 3, 159); sent.setValue(1, 4, "Singapore");
        var rows = sent.build();
        DqlEntityTable.Table entities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID,
            "select name,country.(id, name) from Organization", rows, false);
        check("the fixture read as entities, or nothing below means anything", entities != null);
        Object view = call(app, "targetView", false);
        show.invoke(app, view, both.invoke(app, new DqlResult(rows), "select name,country.(id, name) from Organization", entities, false, ""));
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        TableView<?> grid = (TableView<?>) field(view, "table");

        section("A drawn identity says it can be pressed");
        TableCell<?, ?> groupCell = onScreen(grid, 1, 1);
        javafx.scene.text.Text identity = memberOf(groupCell, 0);
        javafx.scene.text.Text plain = memberOf(groupCell, 2);
        check("the identity member is the one with the key: " + identity.getText(),
              "Country 159".equals(identity.getText()));
        check("it takes the hand", javafx.scene.Cursor.HAND == identity.getCursor());
        check("and answers a press", identity.getOnMouseClicked() != null);
        check("the value beside it does neither: " + plain.getText(),
              plain.getCursor() == null && plain.getOnMouseClicked() == null);
        identity.getOnMouseEntered().handle(click());
        check("it underlines under the pointer, since a coloured word is not obviously a button",
              identity.isUnderline());
        identity.getOnMouseExited().handle(click());
        check("and stops when the pointer leaves", !identity.isUnderline());

        section("Pressing it opens the graph on that object, in that row");
        identity.getOnMouseClicked().handle(click());
        check("the window moved to the graph", (boolean) field(view, "treeShown"));
        TreeTableView<DqlEntityTree.Node> explorer =
            (TreeTableView<DqlEntityTree.Node>) field(view, "explorer");
        TreeItem<DqlEntityTree.Node> second = explorer.getRoot().getChildren().get(1);
        check("the row that was pressed is open", second.isExpanded());
        check("the row before it was left alone", !explorer.getRoot().getChildren().get(0).isExpanded());
        TreeItem<DqlEntityTree.Node> chosen = explorer.getSelectionModel().getSelectedItem();
        check("something is selected", chosen != null);
        check("and it is the object that was pressed: "
              + (chosen == null ? "nothing" : chosen.getValue().target()),
              chosen != null && "Country 159".equals(chosen.getValue().target()));
        check("shown open, so what it holds is readable without a second press",
              chosen != null && chosen.isExpanded());
        check("and it is a line of the row that was pressed",
              chosen != null && chosen.getParent() == second);

        section("The id column names the row's own object");
        show.invoke(app, view, both.invoke(app, new DqlResult(rows), "select name,country.(id, name) from Organization", entities, false, ""));
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        // `name` heads column 0 here; the row's own identity is what the explorer calls the row.
        TreeItem<DqlEntityTree.Node> firstRow = explorer.getRoot().getChildren().get(0);
        String rowName = firstRow.getValue().label();
        Method reveal = KbsCliUiApplication.class.getDeclaredMethod("reveal", viewType, int.class,
                                                                    String.class);
        reveal.setAccessible(true);
        reveal.invoke(app, view, 0, rowName);
        TreeTableView<DqlEntityTree.Node> after =
            (TreeTableView<DqlEntityTree.Node>) field(view, "explorer");
        TreeItem<DqlEntityTree.Node> selected = after.getSelectionModel().getSelectedItem();
        check("the row's own name lands on the row and not under it: " + rowName,
              selected != null && rowName.equals(selected.getValue().label())
              && selected.getParent() == after.getRoot());
        check("open, like anything else that is pressed", selected != null && selected.isExpanded());

        section("An object the query never loaded leaves the reader where they were");
        reveal.invoke(app, view, 1, "Country 999999");
        TreeTableView<DqlEntityTree.Node> missed =
            (TreeTableView<DqlEntityTree.Node>) field(view, "explorer");
        TreeItem<DqlEntityTree.Node> fallback = missed.getSelectionModel().getSelectedItem();
        // Not finding it is possible: the graph is only what the query loaded. Landing nowhere, with a
        // shut tree, would say nothing about why.
        check("the row is still opened and selected", fallback != null
              && fallback.getParent() == missed.getRoot() && fallback.isExpanded());
        check("and it is the row that was asked for",
              fallback == missed.getRoot().getChildren().get(1));

        section("A plain identity column is pressable too, and lets go when it is reused");
        // A COLUMN OF IDENTITIES, not a group — the handler sits on the CELL there, and that is the one
        // a scrolling table reuses. Asserting this on a group cell would assert nothing: a group cell
        // never carried a handler, so it passes whether or not the clearing happens.
        QueryResultBuilder plainIds = QueryResultBuilder.create(1, 2);
        plainIds.setValue(0, 0, 242);
        plainIds.setValue(0, 1, "A Centre");
        var idRows = plainIds.build();
        DqlEntityTable.Table idEntities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID,
            "select id,name from Organization", idRows, false);
        call(view, "showRows");                      // the graph is in front; the grid has to come back
        show.invoke(app, view, both.invoke(app, new DqlResult(idRows), "select id,name from Organization", idEntities, false, ""));
        call(view, "showRows");
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        TableCell<?, ?> idCell = onScreen(grid, 0, 0);
        check("the cell is in the window: " + (idCell == null ? "no cell" : idCell.getText()),
              idCell != null && "Organization 242".equals(idCell.getText()));
        check("an identity cell answers a press", idCell.getOnMouseClicked() != null);
        check("and takes the hand", javafx.scene.Cursor.HAND == idCell.getCursor());
        Method updateItem = javafx.scene.control.Cell.class
            .getDeclaredMethod("updateItem", Object.class, boolean.class);
        updateItem.setAccessible(true);
        updateItem.invoke(idCell, null, true);
        check("emptied, it answers none", idCell.getOnMouseClicked() == null);
        check("and takes no hand", idCell.getCursor() == null);
        check("nor is it left underlined from the last time a pointer crossed it",
              !idCell.isUnderline());
    }

    /** The cell the window is showing for that column and row, with its styles applied. */
    private static TableCell<?, ?> onScreen(TableView<?> grid, int column, int row) {
        javafx.scene.control.TableColumn<?, ?> wanted = grid.getColumns().get(column);
        for (javafx.scene.Node node : grid.lookupAll(".table-cell"))
            if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() == wanted
                && cell.getIndex() == row)
                return cell;
        return null;
    }

    /** One drawn run of a group cell. */
    private static javafx.scene.text.Text memberOf(TableCell<?, ?> cell, int at) {
        return (javafx.scene.text.Text)
            ((javafx.scene.layout.HBox) cell.getGraphic()).getChildren().get(at);
    }

    private static javafx.scene.input.MouseEvent click() {
        return new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_CLICKED,
            0, 0, 0, 0, javafx.scene.input.MouseButton.PRIMARY, 1,
            false, false, false, false, true, false, false, true, false, false, null);
    }
}
