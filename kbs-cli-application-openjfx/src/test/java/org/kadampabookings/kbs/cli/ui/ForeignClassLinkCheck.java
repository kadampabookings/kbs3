package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The arrow column as a way through: clicking the class a foreign key points at shows that class.
 *
 * <h3>What is worth asserting here</h3>
 *
 * <p>Not that a click selects a row. Three things, each of which is a promise the cursor makes:
 *
 * <ul>
 *   <li><b>It must lead somewhere, or not look as though it does.</b> A hand cursor and an underline
 *       over a word that nothing answers to is a dead link, and the operator learns to distrust the
 *       ones that work.</li>
 *   <li><b>It must reach a class the filters hide</b> -- that is most of the point, since the reason
 *       to follow an arrow is that you were not looking at that class -- <b>and say which filter it
 *       undid</b>, or the list above would be showing more than the box above it claims.</li>
 *   <li><b>It must not also edit the pad.</b> The table's own double-click puts a field name in the
 *       operator's working text; a click that navigated AND typed would be one gesture doing two
 *       unrelated things, one of them to text somebody is writing.</li>
 * </ul>
 *
 * @author Claude Code
 */
public class ForeignClassLinkCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("ForeignClassLinkCheck", ForeignClassLinkCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        @SuppressWarnings("unchecked")
        TableView<Object> fields = (TableView<Object>) WindowCheckSupport.field(app, "fields");
        @SuppressWarnings("unchecked")
        ListView<Object> classList = (ListView<Object>) WindowCheckSupport.field(app, "classes");
        TextField classFilter = (TextField) WindowCheckSupport.field(app, "classFilter");
        CheckBox onlyReadable = (CheckBox) WindowCheckSupport.field(app, "onlyReadable");
        Label status = (Label) WindowCheckSupport.field(app, "status");
        onlyReadable.setSelected(false);
        classFilter.setText("");

        // The LAST of the five columns: padlock, write mark, name, type, and the class an arrow
        // points at. Taken by position because that is how the table is built.
        @SuppressWarnings("unchecked")
        TableColumn<Object, String> arrow =
            (TableColumn<Object, String>) fields.getColumns().get(fields.getColumns().size() - 1);
        @SuppressWarnings("unchecked")
        TableColumn<Object, String> names = (TableColumn<Object, String>) fields.getColumns().get(2);

        String real = nameOf(classList.getItems().get(1));
        check("there is a class to point at", real != null && !real.isBlank());

        section("The key sorts first, and the rest exactly as before");
        classList.getSelectionModel().select(1);
        java.util.List<String> shown = new java.util.ArrayList<>();
        for (Object field : fields.getItems())
            shown.add((String) field.getClass().getMethod("getName").invoke(field));
        Object browsed = classList.getSelectionModel().getSelectedItem();
        String key = nameOfKey(browsed);
        check("the class has a primary key the model can name: " + key, key != null);
        // IT HAS TO BE IN THE TABLE AT ALL. If the key were not among the rows, pinning it first
        // would be a rule about a row that is never drawn -- true, and about nothing.
        check("it is one of the rows", shown.contains(key));
        check("and it is the first of them: " + shown.subList(0, Math.min(4, shown.size())),
              key.equals(shown.get(0)));
        java.util.List<String> rest = shown.subList(1, shown.size());
        java.util.List<String> alphabetical = new java.util.ArrayList<>(rest);
        alphabetical.sort(javafx.scene.control.TableColumn.DEFAULT_COMPARATOR);
        check("everything after it is ordered as it was", rest.equals(alphabetical));

        // Reversing must reverse the WHOLE table: a row pinned through a reversal is a table
        // disobeying its own arrow.
        fields.getSortOrder().get(0).setSortType(TableColumn.SortType.DESCENDING);
        fields.sort();
        java.util.List<String> reversed = new java.util.ArrayList<>();
        for (Object field : fields.getItems())
            reversed.add((String) field.getClass().getMethod("getName").invoke(field));
        check("reversed, the key goes last rather than staying pinned",
              key.equals(reversed.get(reversed.size() - 1)));
        fields.getSortOrder().get(0).setSortType(TableColumn.SortType.ASCENDING);
        fields.sort();

        section("A word that leads somewhere says so, and one that does not says nothing");
        TableCell<Object, String> link = cellShowing(arrow, real);
        check("the arrow cell takes the hand cursor", link.getCursor() == javafx.scene.Cursor.HAND);
        // Colour is spoken for in this column -- it already says whether the target is readable --
        // so the underline is what is left to say "clickable" with.
        check("and is underlined, colour being spoken for here", link.isUnderline());

        TableCell<Object, String> nowhere = cellShowing(arrow, "NoSuchClassInTheModel");
        check("a name no class answers to is not a link", nowhere.getCursor() != javafx.scene.Cursor.HAND
              && !nowhere.isUnderline() && nowhere.getOnMouseClicked() == null);
        TableCell<Object, String> plain = cellShowing(names, real);
        // The same text in the NAME column is a field called that, not a class: a link there would
        // follow a word that means something else.
        check("the same word in the name column is not a link",
              plain.getCursor() != javafx.scene.Cursor.HAND && !plain.isUnderline());

        section("Clicking it shows that class");
        classList.getSelectionModel().clearSelection();
        javafx.scene.input.MouseEvent click = click();
        link.getOnMouseClicked().handle(click);
        check("the class is selected in the list above",
              real.equals(nameOf(classList.getSelectionModel().getSelectedItem())));
        check("and nothing says a filter was touched: " + status.getText(),
              status.getText().equals("✔ " + real + "."));
        // THE PAD IS THE OPERATOR'S. The table's own double-click handler inserts a field name, and
        // an unconsumed click would reach it on the way past.
        check("the click is consumed, so the pad is left alone", click.isConsumed());

        section("It reaches a class the filters are hiding, and says which it cleared");
        classList.getSelectionModel().clearSelection();
        classFilter.setText("zzz-matches-nothing");
        check("the filter is hiding it", !holds(classList, real));
        TableCell<Object, String> filtered = cellShowing(arrow, real);
        filtered.getOnMouseClicked().handle(click());
        check("it is shown anyway", real.equals(nameOf(classList.getSelectionModel().getSelectedItem())));
        check("the box is emptied", classFilter.getText().isEmpty());
        // A filter undone silently leaves the list showing more than the box above it claims.
        check("and the status says so: " + status.getText(),
              status.getText().contains("class filter") && status.getText().contains("cleared"));

        section("Only readable is the last thing it will undo, and never silently");
        // Ticked, this hides every class the selected caller is not declared to read. A target behind
        // it is reachable only by unticking -- the more surprising of the two to find undone, so it
        // is tried second and named when it happens.
        classFilter.setText("");
        onlyReadable.setSelected(true);
        classList.getSelectionModel().clearSelection();
        // TAKEN OUT OF THE LIST BY HAND, because making the real filter hide a class needs a census
        // and an arm: unswept, every class is UNJUDGED and the tick narrows nothing, which is the
        // panel's own deliberate behaviour. What is under test here is the CLEARING -- that a target
        // still missing after the text box was emptied costs the tick, and is said -- so the fixture
        // supplies the one fact the clearing reads: this class is not in the list.
        //
        // The first check was written the other way, asking the model for a class the tick hid. It
        // found none and passed on a vacuous "nothing to prove", which is a check that tests nothing
        // while looking like one that does.
        classList.getItems().remove(classNamed(classList, real));
        check("the class is out of the list", !holds(classList, real));
        TableCell<Object, String> behindTheTick = cellShowing(arrow, real);
        behindTheTick.getOnMouseClicked().handle(click());
        check("it is shown anyway", real.equals(nameOf(classList.getSelectionModel().getSelectedItem())));
        check("the tick is cleared to do it", !onlyReadable.isSelected());
        check("and the status names the tick rather than undoing it quietly: " + status.getText(),
              status.getText().contains("Only readable"));
        check("the text box, which was already empty, is not blamed for it",
              !status.getText().contains("class filter"));
        onlyReadable.setSelected(false);
        classFilter.setText("");
    }

    /** A cell of that column, filled with that value, as the table would draw it. */
    private static TableCell<Object, String> cellShowing(TableColumn<Object, String> column,
                                                         String value) throws Exception {
        TableCell<Object, String> cell = (TableCell<Object, String>) column.getCellFactory().call(column);
        WindowCheckSupport.call(cell, "updateItem", value, false);
        return cell;
    }

    private static javafx.scene.input.MouseEvent click() {
        return new javafx.scene.input.MouseEvent(javafx.scene.input.MouseEvent.MOUSE_CLICKED,
            0, 0, 0, 0, javafx.scene.input.MouseButton.PRIMARY, 1,
            false, false, false, false, true, false, false, true, false, false, null);
    }

    private static Object classNamed(ListView<Object> classList, String name) throws Exception {
        for (Object each : classList.getItems())
            if (name.equals(nameOf(each)))
                return each;
        return null;
    }

    private static boolean holds(ListView<Object> classList, String name) throws Exception {
        for (Object each : classList.getItems())
            if (name.equals(nameOf(each)))
                return true;
        return false;
    }

    /** The name of a class's primary key field, as the model gives it. */
    private static String nameOfKey(Object domainClass) throws Exception {
        Object key = domainClass.getClass().getMethod("getIdField").invoke(domainClass);
        return key == null ? null : (String) key.getClass().getMethod("getName").invoke(key);
    }

    private static String nameOf(Object domainClass) throws Exception {
        return domainClass == null ? null
            : (String) domainClass.getClass().getMethod("getName").invoke(domainClass);
    }
}
