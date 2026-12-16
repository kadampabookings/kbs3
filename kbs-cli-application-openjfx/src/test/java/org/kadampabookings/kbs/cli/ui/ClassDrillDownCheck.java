package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.config.StatementHistory;

import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The domain browser's drill-down: what a class HAS, what was KEPT about it, what was ASKED of it.
 *
 * <h3>What is worth asserting here</h3>
 *
 * <p>Not that three tabs exist. The two that matter are both claims about a FILTER, and a filter is
 * the kind of thing that looks right while being wrong in both directions:
 *
 * <ul>
 *   <li><b>It must not show statements about another class.</b> A list under Person that holds a
 *       statement about Organization is worse than no list: it is read as "this is what has been
 *       asked of Person", and that reading is what the panel is for.</li>
 *   <li><b>It must not claim more than it looked for.</b> A statement reaching Person through a
 *       foreign key never writes the word and cannot be found by this rule. The wording says NAMES
 *       for that reason, and the limit is asserted here so it stays a known limit rather than
 *       becoming a surprise.</li>
 * </ul>
 *
 * @author Claude Code
 */
public class ClassDrillDownCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("ClassDrillDownCheck", ClassDrillDownCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();

        // REDIRECTED BEFORE START, because start() hands each list its store as it builds it. The
        // suite already runs in a temp working directory, so conf/ is harmless here -- but this check
        // calls clear(), and nobody should have to remember a rule before running it by hand.
        java.nio.file.Path temp = java.nio.file.Files.createTempDirectory("class-drill-down-check");
        StatementHistory store = new StatementHistory(temp);
        StatementHistory kept = new StatementHistory(temp, "saved-statements.tsv");
        WindowCheckSupport.set(app, "statementHistory", store);
        WindowCheckSupport.set(app, "savedStatements", kept);
        store.clear();
        kept.clear();

        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        section("The drill-down is three answers to one selection");
        SplitPane browser = (SplitPane) WindowCheckSupport.field(app, "browserSplit");
        TabPane drill = (TabPane) browser.getItems().get(1);
        check("the lower half of the browser is a tab pane", drill != null);
        check("holding three tabs", drill.getTabs().size() == 3);
        check("Fields first, being the one the model answers",
              drill.getTabs().get(0).getText().startsWith("Fields"));
        check("then Favourites, then History",
              drill.getTabs().get(1).getText().startsWith("Favourites")
              && drill.getTabs().get(2).getText().startsWith("History"));
        check("the fields table is still what the first tab shows",
              drill.getTabs().get(0).getContent() == WindowCheckSupport.field(app, "fields"));
        section("Each tab wears the mark of what it holds");
        check("all three carry an icon",
              drill.getTabs().stream().allMatch(t -> t.getGraphic() != null));
        // THE SAME GLYPH AS THE RAIL'S TOOL, not a second drawing of the same idea: one mark, one
        // meaning, whether it is on a tool, a tab or a row.
        check("Favourites wears the star the rail's tool wears",
              WindowCheckSupport.sameShape(drill.getTabs().get(1).getGraphic(),
                  ((javafx.scene.control.ToggleButton) WindowCheckSupport.field(app, "savedTool"))
                      .getGraphic()));
        check("History wears the clock the rail's tool wears",
              WindowCheckSupport.sameShape(drill.getTabs().get(2).getGraphic(),
                  ((javafx.scene.control.ToggleButton) WindowCheckSupport.field(app, "historyTool"))
                      .getGraphic()));
        // THE THEME. A glyph drawn in the ink of the moment would keep it when the theme flipped --
        // in dark mode, a near-black mark on a near-black strip, read as an icon that failed to load.
        // Nothing redraws these, so the only thing that can be true is that the stroke is BOUND, and
        // that is what this asserts rather than that some restyle method was called.
        javafx.scene.paint.Color was = Theme.INK.get();
        javafx.scene.paint.Color probe = javafx.scene.paint.Color.web("#123456");
        Theme.INK.set(probe);
        for (Tab tab : drill.getTabs())
            check("the " + tab.getText() + " glyph follows the theme's ink",
                  probe.equals(strokeOf(tab.getGraphic())));
        Theme.INK.set(was);
        check("and back again when the theme goes back",
              was.equals(strokeOf(drill.getTabs().get(0).getGraphic())));

        // A tab closed by accident has no way back short of restarting the window.
        check("none of them can be closed",
              drill.getTabClosingPolicy() == TabPane.TabClosingPolicy.UNAVAILABLE);

        section("Neither statement tab carries a second way to narrow the list");
        // The class IS the filter and the mode is the window's. A filter box here would be a third
        // control claiming to decide what the list holds, in a pane a third of the window wide.
        check("no text field inside either of them",
              drill.getTabs().get(1).getContent().lookup(".text-field") == null
              && drill.getTabs().get(2).getContent().lookup(".text-field") == null);
        check("and no mode buttons of their own",
              drill.getTabs().get(1).getContent().lookup(".toggle-button") == null
              && drill.getTabs().get(2).getContent().lookup(".toggle-button") == null);

        @SuppressWarnings("unchecked")
        ListView<Object> classList = (ListView<Object>) WindowCheckSupport.field(app, "classes");
        check("the model is loaded, so there are classes to drill into", classList.getItems().size() > 2);
        String first = nameOf(classList.getItems().get(0));
        String second = nameOf(classList.getItems().get(1));

        section("A class shows the statements that NAME it, and no others");
        store.record(entry(10L, "select id from " + first), 100);
        store.record(entry(11L, "select id from " + second), 100);
        classList.getSelectionModel().select(0);
        @SuppressWarnings("unchecked")
        ListView<StatementHistory.Entry> history =
            (ListView<StatementHistory.Entry>) WindowCheckSupport.field(app, "classHistoryList");
        check("the one naming " + first + " is there", history.getItems().size() == 1);
        check("and it is that one",
              history.getItems().get(0).statement().endsWith(first));
        // THE DIRECTION THAT MATTERS. A list under one class holding another class's statement is
        // read as a fact about this class, and the panel exists to answer exactly that question.
        check("the one naming " + second + " is not",
              history.getItems().stream().noneMatch(e -> e.statement().endsWith(second)));

        // THE COMPLEMENT OF WHAT THE HISTORY PANEL DOES. There the rows sit behind server tabs, so
        // each row dropped the tag the tab above it already carries. These two lists have no tabs --
        // the class is the question here, and tabs within these tabs would be tabs inside tabs -- so
        // they MIX servers, and this tag is the only thing on the row saying which one.
        javafx.scene.control.ListCell<StatementHistory.Entry> row = history.getCellFactory().call(history);
        WindowCheckSupport.call(row, "updateItem", history.getItems().get(0), false);
        check("a row here still says which server it ran against, nothing else here doing so",
              labelsUnder(row.getGraphic()).stream().anyMatch(each -> each.isVisible()
                  && each.isManaged() && "staging".equals(each.getText())));

        check("the count is on the tab, so an empty one need not be opened to find out",
              drill.getTabs().get(2).getText().equals("History · 1"));
        classList.getSelectionModel().select(1);
        check("picking another class moves the list with it",
              history.getItems().size() == 1 && history.getItems().get(0).statement().endsWith(second));

        section("What it cannot see, it does not claim");
        // A REAL FOREIGN KEY out of the model, not a plausible-looking name: a path that does not
        // resolve would be absent from both classes for the wrong reason, and this assertion would
        // pass while proving nothing about foreign keys at all.
        int[] hop = firstForeignKey(classList);
        check("the model has a foreign key to make this case with", hop != null);
        Object owner = classList.getItems().get(hop[0]);
        Object field = fieldsOf(owner).get(hop[1]);
        String ownerName = nameOf(owner);
        String fieldName = (String) field.getClass().getMethod("getName").invoke(field);
        String target = foreignClassOf(field);
        store.clear();
        store.record(entry(12L, "select " + fieldName + ".id from " + ownerName), 100);
        classList.getSelectionModel().select(hop[0]);
        check("a statement naming " + ownerName + " is found under it: " + fieldName + ".id",
              history.getItems().size() == 1);
        classList.getSelectionModel().select(indexOf(classList, target));
        check("and is NOT found under " + target + ", which it only reaches through " + fieldName,
              history.getItems().isEmpty());
        check("the tab drops its count rather than showing a zero",
              drill.getTabs().get(2).getText().equals("History"));

        section("The favourites tab is the kept templates, narrowed the same way");
        store.clear();
        kept.clear();
        kept.record(entry(13L, "select id from " + first).asTemplate(), 100);
        kept.record(entry(14L, "select id from " + second).asTemplate(), 100);
        classList.getSelectionModel().select(0);
        @SuppressWarnings("unchecked")
        ListView<StatementHistory.Entry> favourites =
            (ListView<StatementHistory.Entry>) WindowCheckSupport.field(app, "classSavedList");
        check("only the kept template naming " + first + " is shown",
              favourites.getItems().size() == 1
              && favourites.getItems().get(0).statement().endsWith(first));
        check("and the tab says so", drill.getTabs().get(1).getText().equals("Favourites · 1"));

        section("With nothing selected it asks for a class rather than showing none");
        classList.getSelectionModel().clearSelection();
        javafx.scene.control.Label note =
            (javafx.scene.control.Label) WindowCheckSupport.field(app, "classHistoryNote");
        check("the note asks for one: " + note.getText(), note.getText().equals("Pick a class."));
        check("and the list holds nothing", history.getItems().isEmpty());

        kept.clear();
        store.clear();
        try (var leftovers = java.nio.file.Files.list(temp)) {
            for (java.nio.file.Path each : leftovers.toList())
                java.nio.file.Files.deleteIfExists(each);
        }
        java.nio.file.Files.deleteIfExists(temp);
    }

    /** The stroke of the first path inside an icon: a StackPane holding a Group of SVGPaths. */
    private static javafx.scene.paint.Paint strokeOf(javafx.scene.Node icon) {
        javafx.scene.Group group = (javafx.scene.Group)
            ((javafx.scene.layout.StackPane) icon).getChildren().get(0);
        return ((javafx.scene.shape.SVGPath) group.getChildren().get(0)).getStroke();
    }

    /** Every Label under one node, for an assertion about what a row shows. */
    private static java.util.List<javafx.scene.control.Label> labelsUnder(javafx.scene.Node node) {
        java.util.List<javafx.scene.control.Label> found = new java.util.ArrayList<>();
        if (node instanceof javafx.scene.control.Label label)
            found.add(label);
        if (node instanceof javafx.scene.Parent parent)
            for (javafx.scene.Node child : parent.getChildrenUnmodifiable())
                found.addAll(labelsUnder(child));
        return found;
    }

    private static StatementHistory.Entry entry(long when, String statement) {
        return new StatementHistory.Entry(when, "wss://staging.kadampabookings.org:443", "bo",
            "someone@example.invalid", "bo", statement, List.of());
    }

    private static String nameOf(Object domainClass) throws Exception {
        return (String) domainClass.getClass().getMethod("getName").invoke(domainClass);
    }

    /** The first {class index, field index} in the model whose field points at another class. */
    private static int[] firstForeignKey(ListView<Object> classList) throws Exception {
        for (int c = 0; c < classList.getItems().size(); c++) {
            Object domainClass = classList.getItems().get(c);
            java.util.List<Object> fields = fieldsOf(domainClass);
            for (int f = 0; f < fields.size(); f++) {
                String foreign = foreignClassOf(fields.get(f));
                // Not a key back to its own class: this case needs two DIFFERENT classes, or
                // "absent under the other one" would be a claim about the same one.
                if (foreign != null && !foreign.isBlank() && !foreign.equals(nameOf(domainClass))
                    && indexOf(classList, foreign) >= 0)
                    return new int[]{c, f};
            }
        }
        return null;
    }

    /**
     * A class's fields, BY NAME.
     *
     * <p>getFields() hands back a HashMap's values, so it is neither a List nor in any order. Scanned
     * as it comes, this check would pick a different foreign key on different runs -- which is how a
     * check starts failing on a Tuesday for a reason nobody changed.
     */
    private static java.util.List<Object> fieldsOf(Object domainClass) throws Exception {
        java.util.List<Object> fields = new java.util.ArrayList<>(
            (java.util.Collection<?>) domainClass.getClass().getMethod("getFields").invoke(domainClass));
        fields.sort(java.util.Comparator.comparing(f -> {
            try {
                return (String) f.getClass().getMethod("getName").invoke(f);
            } catch (Exception e) {
                return "";
            }
        }));
        return fields;
    }

    /** The class a field points at, as the field table spells it, or null. */
    private static String foreignClassOf(Object field) {
        String[] described = dev.webfx.stack.db.query.cli.DomainModelDescription.describe(
            (dev.webfx.stack.orm.domainmodel.DomainField) field);
        String foreign = described[3];
        return foreign == null || foreign.isBlank() ? null : foreign.trim();
    }

    private static int indexOf(ListView<Object> classList, String name) throws Exception {
        for (int i = 0; i < classList.getItems().size(); i++)
            if (name.equals(nameOf(classList.getItems().get(i))))
                return i;
        return -1;
    }
}
