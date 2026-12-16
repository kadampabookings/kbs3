package org.kadampabookings.kbs.cli.ui;

import dev.webfx.extras.type.PrimType;
import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.lang.reflect.Method;
import java.time.LocalDate;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The editor a date cell offers, and the spellings behind it.
 *
 * <p>Until December 2026 a date could not be typed at all: the parser refused every date and time
 * alike, on the grounds that taking one means deciding a format and a zone and that guessing either
 * is how a date lands a day out with nothing on screen to show it. That holds for an INSTANT, which
 * is a moment on the timeline and needs a zone to name. It does not hold for the four types that
 * carry no zone, where ISO-8601 is the one spelling and java.time refuses the rest — so those are
 * taken now, and the instant is still refused, by a sentence that says why.
 */
public final class DateCellCheck {

    // name is text, startDate is a LOCAL_DATE: one cell of each kind, side by side, so "a date cell
    // opens a calendar" is a claim that can fail on the cell beside it.
    private static final String STATEMENT = "select id,name,startDate from Event";

    public static void main(String[] args) {
        WindowCheckSupport.run("DateCellCheck", DateCellCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Class<?> resultType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Class<?> viewType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView");
        Method both = KbsCliUiApplication.class.getDeclaredMethod("bothReadings", DqlResult.class,
            String.class, DqlEntityTable.Table.class, boolean.class, String.class);
        Method show = KbsCliUiApplication.class.getDeclaredMethod("show", viewType, resultType);
        for (Method m : new Method[]{both, show}) m.setAccessible(true);

        // TWO ROWS THAT HOLD THE DATE DIFFERENTLY. Row 0 holds a LocalDate; row 1 holds the same date
        // as TEXT, which is not contrived: Entity.getLocalDateFieldValue runs what a row holds through
        // Times.toLocalDate, so what arrives for a date column need not be a LocalDate at all. If the
        // cell decided by the value's class, row 1 would open a text box and row 0 a calendar.
        QueryResultBuilder sent = QueryResultBuilder.create(2, 3);
        sent.setValue(0, 0, 1857); sent.setValue(0, 1, "A Retreat"); sent.setValue(0, 2, LocalDate.of(2026, 12, 25));
        sent.setValue(1, 0, 1933); sent.setValue(1, 1, "B Retreat"); sent.setValue(1, 2, "2026-12-25");
        var rows = sent.build();
        DqlEntityTable.Table entities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID, STATEMENT, rows, false);
        check("the fixture read as entities, or nothing below means anything", entities != null);
        Object view = call(app, "targetView", false);
        Object drawn = both.invoke(app, new DqlResult(rows), STATEMENT, entities, false, "");
        show.invoke(app, view, drawn);
        settle(stage);
        TableView<?> grid = (TableView<?>) field(view, "table");
        Label note = (Label) field(view, "editNote");
        Label statusLine = (Label) field(app, "status");

        section("A date column holds a date, whatever the server sent for it");
        // THE FACT THE EDITOR RESTS ON. Both cells are classified by the class of what the row holds,
        // the way a boolean cell is - which is only safe because the mapper converts to the field's
        // declared type on the way in. Row 1 was sent the STRING "2026-12-25" and holds a LocalDate.
        // If that ever stops being true, a date cell quietly goes back to being a text box, and this
        // is the line that says so rather than the calendar simply not appearing.
        Object sentAsText = entities.entities().get(1).getFieldValue("startDate");
        Object sentAsDate = entities.entities().get(0).getFieldValue("startDate");
        check("a date sent as text is held as a date: " + describe(sentAsText),
              sentAsText instanceof LocalDate);
        check("and one sent as a date still is: " + describe(sentAsDate), sentAsDate instanceof LocalDate);

        section("A date cell opens a calendar, and the cell beside it does not");
        TableCell<?, ?> date = onScreen(grid, 2, 0);
        date.startEdit();
        check("the date cell is edited with a date picker: " + describe(date.getGraphic()),
              date.getGraphic() instanceof DatePicker);
        date.cancelEdit();
        TableCell<?, ?> text = onScreen(grid, 1, 0);
        text.startEdit();
        check("the text cell beside it still gets a plain box: " + describe(text.getGraphic()),
              text.getGraphic() instanceof TextField && !(text.getGraphic() instanceof DatePicker));
        text.cancelEdit();

        date.startEdit();
        javafx.scene.Node asPicker = date.getGraphic();
        asPicker.applyCss();
        double pickerHigh = asPicker.prefHeight(-1);
        date.cancelEdit();
        text.startEdit();
        javafx.scene.Node asBox = text.getGraphic();
        asBox.applyCss();
        double boxHigh = asBox.prefHeight(-1);
        text.cancelEdit();
        // NOT TALLER THAN WHAT IT REPLACES. A calendar is a bigger control than a box, and a row that
        // grows when a cell is opened moves every row under it away from the hand that is editing.
        // Measured rather than assumed: it comes out smaller, and this says so if that changes.
        check("the calendar is no taller than the box it stands in for: "
              + pickerHigh + " against " + boxHigh, pickerHigh <= boxHigh);

        section("Which cells are dates is asked of the FIELD, not of what the row happens to hold");
        TableCell<?, ?> heldAsText = onScreen(grid, 2, 1);
        heldAsText.startEdit();
        check("a date arriving as text opens the same calendar: " + describe(heldAsText.getGraphic()),
              heldAsText.getGraphic() instanceof DatePicker);
        check("and it opens showing what the row reads", heldAsText.getGraphic() instanceof DatePicker picker
              && "2026-12-25".equals(picker.getEditor().getText()));
        heldAsText.cancelEdit();

        section("The calendar writes the one spelling, and reads only that one");
        date.startEdit();
        DatePicker picker = (DatePicker) date.getGraphic();
        var spelling = picker.getConverter();
        check("a date is written as ISO, which is what the grid draws and the parser takes",
              "2026-12-25".equals(spelling.toString(LocalDate.of(2026, 12, 25))));
        check("and read back from it", LocalDate.of(2026, 12, 25).equals(spelling.fromString("2026-12-25")));
        // THE DEFAULT CONVERTER WOULD HAVE WRITTEN THIS, and the parser behind the cell would have
        // refused it: 05/06/2027 is two dates depending on which country the machine thinks it is in.
        check("the machine's own locale spelling is not read as a date",
              spelling.fromString("25/12/2026") == null);
        check("nothing is not a date either", spelling.fromString("  ") == null);
        check("and null is written as an empty cell, which is what empty means here",
              "".equals(spelling.toString(null)));
        date.cancelEdit();

        section("Typing a date into the cell is taken");
        String waitingWas = note.getText();
        date.startEdit();
        ((TableCell<Object, String>) date).commitEdit("2026-12-26");
        check("the cell reads the date that was typed: " + date.getText(),
              "2026-12-26".equals(date.getText()));
        check("and a change is waiting on it: " + note.getText(),
              note.getText() != null && note.getText().startsWith("1 change waiting"));

        section("A date in any other spelling is refused, by name");
        TableCell<?, ?> other = onScreen(grid, 2, 1);
        other.startEdit();
        ((TableCell<Object, String>) other).commitEdit("25/12/2026");
        check("the cell keeps what it read: " + other.getText(), "2026-12-25".equals(other.getText()));
        // THE SHAPE IT WANTED, on the status line. "is not a date" alone leaves a reader guessing which
        // of the several ways they might write one this tool takes.
        check("the reason says how to write it: " + statusLine.getText(),
              statusLine.getText() != null && statusLine.getText().contains("2026-12-25"));
        check("and it is painted as a refusal",
              statusLine.getStyle().contains(Theme.problemBackground()));

        section("The picker's own commit, which is what Enter and the calendar reach");
        // WRITTEN AGAINST THE HANDLER, not against TableCell.commitEdit. Committing the cell directly
        // tests the session; it does not test the line that decides WHAT the picker hands it. A
        // mutation that sent "" whenever the text could not be read - clearing the field for a typo -
        // passed every check here until this section existed.
        TableCell<?, ?> byHand = onScreen(grid, 2, 0);
        byHand.startEdit();
        DatePicker chosen = (DatePicker) byHand.getGraphic();
        chosen.setValue(LocalDate.of(2027, 1, 5));
        chosen.getOnAction().handle(new javafx.event.ActionEvent());
        check("a date chosen from the calendar reaches the cell: " + byHand.getText(),
              "2027-01-05".equals(byHand.getText()));
        TableCell<?, ?> mistyped = onScreen(grid, 2, 1);
        mistyped.startEdit();
        DatePicker typedInto = (DatePicker) mistyped.getGraphic();
        // What a reader typing the British spelling and pressing Enter leaves behind: text the
        // converter could not read, and so no value at all.
        typedInto.getEditor().setText("25/12/2026");
        typedInto.setValue(null);
        typedInto.getOnAction().handle(new javafx.event.ActionEvent());
        check("a spelling it cannot read does NOT empty the field: " + mistyped.getText(),
              "2026-12-25".equals(mistyped.getText()));
        check("it is refused by name instead: " + statusLine.getText(),
              statusLine.getText() != null && statusLine.getText().contains("2026-12-25"));

        section("A date that does not exist is not a date");
        other.startEdit();
        ((TableCell<Object, String>) other).commitEdit("2026-02-30");
        check("the thirtieth of February is refused: " + other.getText(),
              "2026-12-25".equals(other.getText()));

        section("The graph opens the same calendar on the same field");
        Method explore = KbsCliUiApplication.class.getDeclaredMethod("showExplorer", viewType);
        explore.setAccessible(true);
        explore.invoke(app, view);
        javafx.scene.control.TreeTableView<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> tree =
            (javafx.scene.control.TreeTableView<dev.webfx.stack.db.query.cli.DqlEntityTree.Node>)
                field(view, "explorer");
        tree.getRoot().getChildren().get(0).setExpanded(true);
        settle(stage);
        javafx.scene.control.TreeTableCell<?, ?> dateLine = treeCell(tree, "startDate");
        check("the graph's line for startDate was found", dateLine != null);
        if (dateLine != null) {
            dateLine.startEdit();
            check("it opens a calendar, as the grid's cell does: " + describe(dateLine.getGraphic()),
                  dateLine.getGraphic() instanceof DatePicker);
            dateLine.cancelEdit();
        }
        javafx.scene.control.TreeTableCell<?, ?> nameLine = treeCell(tree, "name");
        if (nameLine != null) {
            nameLine.startEdit();
            check("and a line of text still gets a plain box: " + describe(nameLine.getGraphic()),
                  nameLine.getGraphic() instanceof TextField
                  && !(nameLine.getGraphic() instanceof DatePicker));
            nameLine.cancelEdit();
        }

        section("The types that carry no zone are typed; the one that does is refused");
        Method valueOf = Class.forName("dev.webfx.stack.db.query.cli.DqlEntityEdit")
            .getDeclaredMethod("valueOf", String.class, dev.webfx.extras.type.Type.class);
        valueOf.setAccessible(true);
        check("a time is taken", "14:30".equals(String.valueOf(typed(valueOf, "14:30", PrimType.LOCAL_TIME))));
        check("a date and a time are taken",
              "2026-12-25T14:30".equals(String.valueOf(typed(valueOf, "2026-12-25T14:30", PrimType.LOCAL_DATE_TIME))));
        // Both spellings are unambiguous; the space is the one people type.
        check("written with a space where ISO puts a T, it is still taken",
              "2026-12-25T14:30".equals(String.valueOf(typed(valueOf, "2026-12-25 14:30", PrimType.LOCAL_DATE_TIME))));
        check("a month is taken", "2026-12".equals(String.valueOf(typed(valueOf, "2026-12", PrimType.YEAR_MONTH))));
        check("an empty cell clears the field rather than storing an empty string",
              typed(valueOf, "", PrimType.LOCAL_DATE) == null);
        String refusal = refusalFor(valueOf, "2026-12-25", PrimType.INSTANT);
        check("an INSTANT is still refused: " + refusal, refusal != null);
        check("and the refusal says the missing thing is a zone, not that the tool is incapable",
              refusal != null && refusal.contains("zone"));
    }

    private static Object typed(Method valueOf, String text, PrimType type) throws Exception {
        return valueOf.invoke(null, text, type);
    }

    private static String refusalFor(Method valueOf, String text, PrimType type) {
        try {
            valueOf.invoke(null, text, type);
            return null;
        } catch (Exception refused) {
            return refused.getCause() == null ? refused.getMessage() : refused.getCause().getMessage();
        }
    }

    private static String describe(Object thing) {
        return thing == null ? "nothing" : thing.getClass().getSimpleName();
    }

    private static void settle(Stage stage) {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
    }

    /** The graph's value cell for the line with that label, as it is rendered. */
    private static javafx.scene.control.TreeTableCell<?, ?> treeCell(
            javafx.scene.control.TreeTableView<dev.webfx.stack.db.query.cli.DqlEntityTree.Node> tree, String label) {
        var valueColumn = tree.getColumns().get(1);
        for (javafx.scene.Node node : tree.lookupAll(".tree-table-cell"))
            if (node instanceof javafx.scene.control.TreeTableCell<?, ?> cell
                && cell.getTableColumn() == valueColumn
                && cell.getItem() instanceof dev.webfx.stack.db.query.cli.DqlEntityTree.Node twig
                && label.equals(twig.label()))
                return cell;
        return null;
    }

    private static TableCell<?, ?> onScreen(TableView<?> grid, int column, int row) {
        javafx.scene.control.TableColumn<?, ?> wanted = grid.getColumns().get(column);
        for (javafx.scene.Node node : grid.lookupAll(".table-cell"))
            if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() == wanted
                && cell.getIndex() == row)
                return cell;
        return null;
    }
}
