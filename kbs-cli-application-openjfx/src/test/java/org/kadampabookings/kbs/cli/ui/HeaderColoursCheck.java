package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import javafx.scene.Node;
import javafx.geometry.Pos;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.lang.reflect.Method;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * Column headers painted as the fields they are — and NOT painted where they are not fields.
 *
 * <h3>Why this check exists</h3>
 *
 * <p>Because a colour in this window is a claim about what a word IS, and the same word means
 * different things in the two readings of one answer. In the drawn reading {@code id} is the field
 * the statement asked for; in the raw reading beside it, {@code id} is a column the server named.
 * Painting both the same teal would say they are the same thing, one table apart, and the whole
 * point of keeping both readings is that they are not.
 *
 * <p>So the assertions here are mostly about restraint: what is left alone. A plan's headers, a
 * receipt's {@code rows changed}, the server's column names — all plain. Only the one reading whose
 * headers came out of the statement is coloured, and it is coloured by the same lexer and the same
 * palette as the statement sitting directly above it.
 *
 * @author Claude Code
 */
public class HeaderColoursCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("HeaderColoursCheck", HeaderColoursCheck::checks);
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
        Method headerText = KbsCliUiApplication.class.getDeclaredMethod("headerText", String.class,
                                                                        String.class);
        for (Method m : new Method[]{both, show, headerText}) m.setAccessible(true);

        QueryResultBuilder sent = QueryResultBuilder.create(1, 3);
        sent.setValue(0, 0, 242);
        sent.setValue(0, 1, "A Centre");
        sent.setValue(0, 2, "United Kingdom");
        var rows = sent.build();
        String statement = "select id,name,country.name from Organization";
        DqlEntityTable.Table entities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID, statement, rows, false);
        Object view = call(app, "targetView", false);
        Object drawn = both.invoke(app, new DqlResult(rows), statement, entities, false, "");

        section("1. Only one reading has headers that are fields at all");
        check("the drawn one does", (boolean) call(drawn, "fieldHeaders"));
        Object raw = call(drawn, "alternate");
        check("the raw one does not — those are the server's column names",
              raw != null && !(boolean) call(raw, "fieldHeaders"));

        section("2. The drawn reading's headers are lexed and coloured");
        show.invoke(app, view, drawn);
        List<?> columns = (List<?>) ((javafx.scene.control.TableView<?>) field(view, "table")).getColumns();
        check("there is a column for each field asked for: " + columns.size(), columns.size() == 3);
        Color fieldInk = Theme.syntax().field();
        for (Object each : columns) {
            TableColumn<?, ?> column = (TableColumn<?, ?>) each;
            // Text AND graphic would draw the header twice.
            check("a painted header carries no plain text of its own", column.getText() == null);
            // THE BOX AND THE WORDS. What a column carries is the box that keeps the name inside
            // the column (see PaintedHeader); the words it was painted as are in there.
            check("it is drawn instead", words(column.getGraphic()) != null);
        }
        HBox path = words(((TableColumn<?, ?>) columns.get(2)).getGraphic());
        // A header sits in the middle of its column whether it is painted or plain. Asserted because
        // the box is stretched to the column's width, so the alignment that is right for a CELL quietly
        // left-aligns a header, and only the two readings side by side show it.
        check("a painted header sits where a plain one sits", path.getAlignment() == Pos.CENTER);
        check("a dotted path is three pieces, not one string: " + path.getChildren().size(),
              path.getChildren().size() == 3);
        check("the field before the dot is in the field colour",
              fill(path, 0).equals(fieldInk) && said(path, 0).equals("country"));
        // Punctuation joining two names, dimmed as the explorer dims the dot in `country · Country 77`.
        check("the dot between them is dimmed", said(path, 1).equals(".")
              && fill(path, 1).equals(Theme.EXPIRED.get()));
        check("and the field after it is a field too",
              fill(path, 2).equals(fieldInk) && said(path, 2).equals("name"));

        section("3. The raw reading is left alone");
        show.invoke(app, view, raw);
        for (Object each : (List<?>) ((javafx.scene.control.TableView<?>) field(view, "table")).getColumns()) {
            TableColumn<?, ?> column = (TableColumn<?, ?>) each;
            // THE HONEST CASE. `id` is here too, and it is a column, not a field. Teal would say it was
            // the same word as the one in the reading next door.
            check("a server column name stays plain: " + column.getText(),
                  column.getGraphic() == null && column.getText() != null);
        }

        section("4. So is everything that was never a reading of rows");
        Object receipt = resultType
            .getDeclaredConstructor(String[].class, List.class, String.class)
            .newInstance(new Object[]{new String[]{"#", "rows changed", "statement"},
                                       List.<String[]>of(new String[]{"1", "11483", "update …"}),
                                       "a receipt"});
        check("a write receipt's headers are labels this tool wrote, not fields",
              !(boolean) call(receipt, "fieldHeaders"));
        show.invoke(app, view, receipt);
        TableColumn<?, ?> changed =
            (TableColumn<?, ?>) ((javafx.scene.control.TableView<?>) field(view, "table")).getColumns().get(1);
        check("so they are drawn as written: " + changed.getText(),
              changed.getGraphic() == null && "rows changed".equals(changed.getText()));

        section("5. A word the lexer does not know is not dimmed for it");
        // EXPIRED means absent in this window. A header it could not place is unremarkable, not absent,
        // and saying the second thing with the first thing's colour would be a different claim.
        HBox unknown = words(headerText.invoke(app, "zzqqx", null));
        boolean anyDim = unknown.getChildren().stream()
            .anyMatch(piece -> piece instanceof Text t && Theme.EXPIRED.get().equals(t.getFill()));
        check("an unrecognised header stays in ordinary ink", !anyDim);

        section("6. Painted against the statement's own class, not against every name in the model");
        // WITHOUT A ROOT this is the flat set of every field name anywhere, which paints `country.name`
        // whether or not Country has a `name`. The header has no `from` of its own to find one in, so
        // it is handed the statement's -- and the colour then means what the pad above means by it.
        WindowCheckSupport.set(view, "statement", statement);
        WindowCheckSupport.set(view, "statementIsExecutable", true);
        show.invoke(app, view, drawn);
        HBox hop = words(((TableColumn<?, ?>) ((javafx.scene.control.TableView<?>) field(view, "table"))
            .getColumns().get(2)).getGraphic());
        check("a field reached through a hop is still a field", fill(hop, 2).equals(fieldInk));
        // The group that started this: before the lexer descended into `.( … )`, everything inside was
        // asked of Organization, so `continent` went plain while `name` passed by coincidence.
        HBox group = words(headerText.invoke(app, "country.(name,continent.name)", "Organization"));
        StringBuilder drew = new StringBuilder();
        for (javafx.scene.Node piece : group.getChildren())
            drew.append(((Text) piece).getFill().equals(fieldInk) ? "F" : ".");
        check("every name in a `.( … )` group is coloured: " + drew, drew.indexOf(".") < 0
              || drew.chars().filter(ch -> ch == 'F').count() == 4);
        boolean allFields = group.getChildren().stream()
            .filter(piece -> !((Text) piece).getText().matches("[.,()]+"))
            .allMatch(piece -> ((Text) piece).getFill().equals(fieldInk));
        check("including the one past the comma, which used to go plain", allFields);
        // THROUGH show(), not by calling the painter with a root chosen here: the thing being asserted
        // is that paintHeaders FINDS one. `name` is a field name somewhere in the model, so the flat
        // set colours `zzqqx.name` happily; only a root can say Organization has no `zzqqx` to hang it
        // off, and that once a hop fails the rest of the path is plain too.
        Object odd = resultType.getDeclaredMethod("withEntities", List.class).invoke(
            resultType.getDeclaredConstructor(String[].class, List.class, String.class)
                .newInstance(new Object[]{new String[]{"zzqqx.name"},
                                          List.<String[]>of(new String[]{"-"}), "an odd header"}),
            List.of());
        check("it counts as a reading of fields, so it is painted at all",
              (boolean) call(odd, "fieldHeaders"));
        show.invoke(app, view, odd);
        HBox wrong = words(((TableColumn<?, ?>) ((javafx.scene.control.TableView<?>) field(view, "table"))
            .getColumns().get(0)).getGraphic());
        boolean anyField = wrong.getChildren().stream()
            .anyMatch(piece -> ((Text) piece).getFill().equals(fieldInk));
        check("a path off a name the class has not got is plain at every hop", !anyField);
        WindowCheckSupport.set(view, "statement", "");

        section("7. An identity in a cell is named and coloured as the explorer names it");
        show.invoke(app, view, drawn);
        javafx.scene.control.TableView<?> grid = (javafx.scene.control.TableView<?>) field(view, "table");
        check("the id column holds the name, not a debugger's spelling: " + cellOf(grid, 0, 0),
              "Organization 242".equals(cellOf(grid, 0, 0)));
        check("and a value column is untouched: " + cellOf(grid, 1, 0),
              "A Centre".equals(cellOf(grid, 1, 0)));
        // Only the column that HAS one gets the painting cell; everything else keeps the cell it had.
        // ON SCREEN, not in a cell built to one side. A cell made from the factory and never added to
        // the scene has had no stylesheet applied to it, so it answers for what the code sets rather
        // than for what the window shows. Nothing is known to differ between the two here -- measured,
        // both ways, after a flip and after a forced restyle -- but the rendered cell is the one the
        // operator reads, so it is the one asserted about.
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        javafx.scene.control.TableCell<?, ?> idCell = onScreen(grid, 0, 0);
        javafx.scene.control.TableCell<?, ?> nameCell = onScreen(grid, 1, 0);
        check("the cell is really in the window, or nothing below means anything",
              idCell != null && nameCell != null && idCell.getScene() != null);
        check("the identity is in the entity colour, as `country · Country 77` is in the tree: "
              + idCell.getTextFill(), Theme.syntax().entity().equals(idCell.getTextFill()));
        check("and carries the weight that colour needs to reach itself",
              javafx.scene.text.FontWeight.BOLD == javafx.scene.text.FontWeight.findByName(
                  idCell.getFont().getStyle()) || idCell.getStyle().contains("bold"));
        check("while the value beside it is not painted as an identity: " + nameCell.getTextFill(),
              !Theme.syntax().entity().equals(nameCell.getTextFill()));
        // THE WINDOW'S WHITE, not the control's. A cell left alone is drawn in the stylesheet's text
        // colour, a grey off the control base, so values sat a shade under the statement quoting them.
        check("a value is in the window's own plain ink: " + nameCell.getTextFill(),
              Theme.plain().equals(nameCell.getTextFill()));
        check("and bold, like the identity beside it — one weight across the grid",
              nameCell.getStyle().contains("bold") && idCell.getStyle().contains("bold"));

        section("9. a column of numbers is read from its last digit");
        // ITS OWN STATEMENT, and a field of Organization itself. Bolting a fourth column onto the
        // fixture above does not add a fourth value: the compiler asks the database for the terms it
        // needs, which for two fields off one join is not the field list, so the number landed under
        // `country.name` and `country.east` came back blank. Measured rather than assumed, and the
        // assertion below is the guard -- a statement whose number does not arrive fails HERE, as a
        // fixture that did not say what it meant, rather than passing as an alignment that works.
        QueryResultBuilder measured = QueryResultBuilder.create(1, 3);
        measured.setValue(0, 0, 242);
        measured.setValue(0, 1, "A Centre");
        measured.setValue(0, 2, 1.7689121);
        var numericRows = measured.build();
        String withNumber = "select id,name,latitude from Organization";
        DqlEntityTable.Table numericEntities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID, withNumber, numericRows, false);
        Object drawnNumeric = both.invoke(app, new DqlResult(numericRows), withNumber, numericEntities, false, "");
        show.invoke(app, view, drawnNumeric);
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        javafx.scene.control.TableCell<?, ?> number = onScreen(grid, 2, 0);
        javafx.scene.control.TableCell<?, ?> words = onScreen(grid, 1, 0);
        javafx.scene.control.TableCell<?, ?> identity = onScreen(grid, 0, 0);
        check("the number reached the column that has to range right: " + number.getText(),
              "1.7689121".equals(number.getText()));
        check("a numeric column ranges right: " + number.getAlignment(),
              javafx.geometry.Pos.CENTER_RIGHT == number.getAlignment());
        check("a text column starts where text starts: " + words.getAlignment(),
              javafx.geometry.Pos.CENTER_LEFT == words.getAlignment());
        check("an identity is text, however numeric its key looks: " + identity.getAlignment(),
              javafx.geometry.Pos.CENTER_LEFT == identity.getAlignment());

        // THE SAME COLUMN, THE OTHER READING, AND THE OTHER ANSWER. `id` is an identity where a
        // client draws it and a number where the server sent it, so each reading has to decide from
        // what IT was handed. One reading borrowing the other's answer would put `Organization 242`
        // against the right edge, or leave a column of plain integers hanging off the left.
        Object rawReading = call(drawnNumeric, "alternate");
        show.invoke(app, view, rawReading);
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        javafx.scene.control.TableCell<?, ?> rawId = onScreen(grid, 0, 0);
        check("raw, the id column is the number the server sent: " + rawId.getText(),
              "242".equals(rawId.getText()));
        check("so raw, it ranges right: " + rawId.getAlignment(),
              javafx.geometry.Pos.CENTER_RIGHT == rawId.getAlignment());

        section("10. a group is drawn as its members, each in its own colour");
        // Columns 2 and 4 carry the members, 0 and 3 the keys that reach them — measured, because a
        // fixture built on the field list leaves the group empty and every assertion below vacuous.
        QueryResultBuilder inGroup = QueryResultBuilder.create(1, 5);
        inGroup.setValue(0, 0, 242);
        inGroup.setValue(0, 1, "A Centre");
        inGroup.setValue(0, 2, 77);
        inGroup.setValue(0, 3, 77);
        inGroup.setValue(0, 4, "United Kingdom");
        var groupRows = inGroup.build();
        DqlEntityTable.Table groupEntities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID,
            "select name,country.(id, name) from Organization", groupRows, false);
        show.invoke(app, view, both.invoke(app, new DqlResult(groupRows), "select name,country.(id, name) from Organization", groupEntities, false, ""));
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        javafx.scene.control.TableCell<?, ?> groupCell = onScreen(grid, 1, 0);
        check("the group cell draws nodes, not a string",
              groupCell != null && groupCell.getGraphic() instanceof javafx.scene.layout.HBox);
        check("and holds no text of its own beside them", groupCell.getText() == null);
        java.util.List<javafx.scene.text.Text> drawnParts = new java.util.ArrayList<>();
        for (javafx.scene.Node node : ((javafx.scene.layout.HBox) groupCell.getGraphic()).getChildren())
            if (node instanceof javafx.scene.text.Text text)
                drawnParts.add(text);
        check("three runs: a member, a separator, a member — not " + drawnParts.size(),
              drawnParts.size() == 3);
        check("the identity member is named: " + drawnParts.get(0).getText(),
              "Country 77".equals(drawnParts.get(0).getText()));
        check("and painted as an identity, exactly as it would be in a column of its own: "
              + drawnParts.get(0).getFill(),
              Theme.syntax().entity().equals(drawnParts.get(0).getFill()));
        check("the member beside it is an ordinary value: " + drawnParts.get(2).getText(),
              "United Kingdom".equals(drawnParts.get(2).getText())
              && Theme.plain().equals(drawnParts.get(2).getFill()));
        check("the separator between them recedes, being punctuation: " + drawnParts.get(1).getFill(),
              Theme.EXPIRED.get().equals(drawnParts.get(1).getFill()));
        check("a column that holds no group draws no box",
              onScreen(grid, 0, 0).getGraphic() == null);
        // THE RECYCLE PATH, ASKED DIRECTLY. A cell is reused down the whole table as it scrolls, so
        // the one that just drew a group is the one that must come up blank on a row below the data.
        // Asserting that a NEIGHBOUR has no box does not test this at all — it passed while the line
        // that clears the box was deleted, because that column never had one to clear.
        java.lang.reflect.Method updateItem = javafx.scene.control.Cell.class
            .getDeclaredMethod("updateItem", Object.class, boolean.class);
        updateItem.setAccessible(true);
        updateItem.invoke(groupCell, null, true);
        check("the cell that drew a group comes up blank when it is reused for an empty row",
              groupCell.getGraphic() == null);

        section("8. A theme flip repaints them");
        show.invoke(app, view, drawn);
        HBox before = words(((TableColumn<?, ?>) ((javafx.scene.control.TableView<?>) field(view, "table"))
            .getColumns().get(1)).getGraphic());
        Color was = fill(before, 0);
        Theme.DARK.set(!Theme.DARK.get());
        HBox after = words(((TableColumn<?, ?>) ((javafx.scene.control.TableView<?>) field(view, "table"))
            .getColumns().get(1)).getGraphic());
        // A header is painted ONCE. refresh() re-asks Theme for every cell and no header at all, so
        // without a repaint the field colours above the rows stay in the palette the window just left.
        check("the header follows the window into the other palette", !fill(after, 0).equals(was));
        check("and it is the new palette's field colour", fill(after, 0).equals(Theme.syntax().field()));
        Theme.DARK.set(!Theme.DARK.get());
    }

    /** The text of a built cell, which is what the operator actually reads. */
    private static String cellOf(javafx.scene.control.TableView<?> grid, int column, int row) {
        return drawn(grid, column, row).getText();
    }

    /**
     * The cell the window is actually showing for that column and row, with its styles applied.
     *
     * <p>Found by walking what the table built rather than by building one: a cell outside the scene
     * has had no stylesheet applied to it, so it answers for the code and not for the window.
     */
    private static javafx.scene.control.TableCell<?, ?> onScreen(
            javafx.scene.control.TableView<?> grid, int column, int row) {
        TableColumn<?, ?> wanted = grid.getColumns().get(column);
        for (javafx.scene.Node node : grid.lookupAll(".table-cell"))
            if (node instanceof javafx.scene.control.TableCell<?, ?> cell
                && cell.getTableColumn() == wanted && cell.getIndex() == row)
                return cell;
        return null;
    }

    /** One cell of that column, run through the factory and filled with that row, as the table does. */
    @SuppressWarnings("unchecked")
    private static javafx.scene.control.TableCell<String[], String> drawn(
            javafx.scene.control.TableView<?> grid, int column, int row) {
        TableColumn<String[], String> at = (TableColumn<String[], String>) grid.getColumns().get(column);
        javafx.scene.control.TableCell<String[], String> cell =
            (javafx.scene.control.TableCell<String[], String>) at.getCellFactory().call(at);
        cell.updateTableColumn(at);
        cell.updateTableView((javafx.scene.control.TableView<String[]>) grid);
        cell.updateIndex(row);
        return cell;
    }

    /** The words a header was painted as, out of the box that keeps them in their column. */
    private static HBox words(Object graphic) {
        return WindowCheckSupport.headerWords((Node) graphic);
    }

    private static String said(HBox flow, int at) {
        return ((Text) flow.getChildren().get(at)).getText();
    }

    private static Color fill(HBox flow, int at) {
        Node piece = flow.getChildren().get(at);
        return (Color) ((Text) piece).getFill();
    }
}
