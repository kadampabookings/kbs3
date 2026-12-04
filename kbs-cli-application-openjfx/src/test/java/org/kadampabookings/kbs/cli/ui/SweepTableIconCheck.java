package org.kadampabookings.kbs.cli.ui;

import javafx.scene.Node;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.svgOf;

/**
 * The icon actually REACHES the table — not that it was computed, that it is drawn.
 *
 * <h3>Why this is a separate suite from SweepIconCheck</h3>
 *
 * <p>{@code SweepIconCheck} proves the icon and the sentence agree. Both would still agree perfectly if
 * the cell factory were wired to the wrong column, or never set a graphic at all: every assertion there
 * is about values that never meet a scene graph. This one puts rows into the real results table through
 * the window's own {@code show}, lays it out, and reads back what is in the cells — the only question
 * the operator actually has, which is "is it on screen".
 *
 * <p>Laid out by {@code snapshot}, which is a public API that forces CSS and a layout pass. A
 * TableView builds its cells in its skin's layout, so without one the table holds rows and no cells and
 * a check would report an empty column as a missing icon.
 *
 * @author Claude Code
 */
public final class SweepTableIconCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("SweepTableIconCheck", SweepTableIconCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        // The declaration the window itself loaded, because this check is about the plumbing and not
        // about any particular classification.
        VisibilityDeclaration declaration =
            (VisibilityDeclaration) WindowCheckSupport.field(app, "declaration");
        check("the window holds a declaration", declaration != null);
        if (declaration == null)
            return;
        String root = declaration.declaredClasses().stream().sorted()
            .filter(name -> declaration.entryFor(name).read()
                            == VisibilityDeclaration.Audience.NONE)
            .findFirst().orElse(null);
        check("and a root no client may read, to build a row nobody can mistake: " + root,
              root != null);
        if (root == null)
            return;

        section("A swept row reaches the table with its icon beside the number");
        SweepCensus.Answer answered = SweepCensus.Answer.counted(49_667, 1L);
        String[] row = {root, "a caller with no session", "49,667",
                        KbsCliUiApplication.sweepVerdictOf(declaration, root, true, null, answered),
                        "12"};
        Map<String[], Object> icons = new IdentityHashMap<>();
        icons.put(row, KbsCliUiApplication.SweptMark.of(root, "nobody", true, null, answered));
        List<String[]> rows = new ArrayList<>();
        rows.add(row);

        Object view = call(app, "targetView", new Class<?>[]{boolean.class}, false);
        check("the window hands out a result view", view != null);
        if (view == null)
            return;
        Constructor<?> make = Class.forName(
            "org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result")
            .getDeclaredConstructor(String[].class, List.class, String.class,
                                    int.class, int.class, Map.class);
        make.setAccessible(true);
        Object result = make.newInstance(KbsCliUiApplication.SWEEP_COLUMNS, rows, "1 step",
                                         KbsCliUiApplication.SWEEP_VERDICT_COLUMN,
                                         KbsCliUiApplication.SWEEP_ICON_COLUMN, icons);
        Method show = KbsCliUiApplication.class.getDeclaredMethod("show",
            Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView"),
            Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result"));
        show.setAccessible(true);
        show.invoke(app, view, result);

        TableView<?> table = (TableView<?>) WindowCheckSupport.field(view, "table");
        check("the row is in the table", table.getItems().size() == 1);
        check("and it has all five columns", table.getColumns().size() == 5);
        // FORCES CSS AND LAYOUT. Without it the TableView has items and no cells at all.
        stage.getScene().getRoot().snapshot(null, null);

        List<Node> cells = new ArrayList<>(table.lookupAll(".table-cell"));
        check("the table built cells once laid out: " + cells.size(), !cells.isEmpty());
        List<Node> withAGlyph = cells.stream()
            .filter(cell -> !svgOf(cell).isEmpty()).toList();
        check("exactly one cell of the row carries a glyph, and not every cell: "
              + withAGlyph.size() + " of " + cells.size(),
              withAGlyph.size() == 1);
        if (withAGlyph.size() != 1)
            return;
        javafx.scene.control.TableCell<?, ?> drawn =
            (javafx.scene.control.TableCell<?, ?>) withAGlyph.get(0);
        check("it is the ANSWER cell — the glyph sits with the number, not with the root: "
              + drawn.getText(), "49,667".equals(drawn.getText()));
        check("and the number is still there beside it, not replaced by the icon",
              drawn.getText() != null && !drawn.getText().isBlank());
        check("the glyph is the one VisibilityMark draws for that row, path for path",
              svgOf(drawn).equals(svgOf(KbsCliUiApplication.SweptMark
                  .of(root, "nobody", true, null, answered).draw(declaration).glyph())));
        check("and its tooltip is the row's own verdict sentence, not a second wording",
              drawn.getTooltip() != null
              && drawn.getTooltip().getText().equals(row[KbsCliUiApplication.SWEEP_VERDICT_COLUMN]));
    }

    private static Object call(Object on, String name, Class<?>[] types, Object... args)
            throws Exception {
        Method method = on.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(on, args);
    }
}
