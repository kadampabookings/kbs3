package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DomainModelDescription;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainField;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.ClientReadDenyProbes;
import org.kadampabookings.kbs.cli.writescope.WriteColumnRules;
import org.kadampabookings.kbs.cli.readscope.ColumnRules;
import org.kadampabookings.kbs.cli.readscope.Probe;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * What a row of the FIELD table looks like — the padlock beside a column, read back off the cells.
 *
 * <h3>The one thing this column can say that the class list cannot</h3>
 *
 * <p>Read scope is declared per root, so a field's answer is its class's answer and most of this
 * column is that answer repeated. The exception is the whole reason it exists: the client read deny
 * list is the only rule in this build that names a COLUMN, it binds every caller, and so a denied
 * column is shut on a class the caller reads freely. That one row is what these checks are pointed
 * at — a wiring that drew the class's padlock everywhere would look right on 109 classes and be
 * wrong on the nine columns somebody opens this panel to think about.
 *
 * <h3>The class and the column are DERIVED, never typed</h3>
 *
 * <p>The pair comes from the deny catalogue matched against the loaded model, for the reason
 * {@code DomainRowCheck} gives about root names: a check spelling {@code FrontendAccount.password}
 * would turn red the day that deny is lifted, which is a fact about the declaration and not about
 * the cell this suite is for. It would also have passed while the lookup matched nothing at all.
 *
 * <h3>And what left the table</h3>
 *
 * <p>The SQL column name was the fourth column here until 2026-12-08. It is pinned gone, and pinned
 * still present in {@code DomainModelDescription.FIELD_HEADERS}, because the terminal's {@code
 * describe} keeps printing it: the divergence is deliberate and an undocumented one would read as a
 * front end that had drifted.
 *
 * @author Claude Code
 */
public final class FieldRowCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("FieldRowCheck", FieldRowCheck::checks);
    }

    private static final long WHEN = 1_765_000_000_000L;

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        VisibilityDeclaration declaration =
            (VisibilityDeclaration) WindowCheckSupport.field(app, "declaration");
        ListView<?> list = WindowCheckSupport.classList(stage.getScene().getRoot());
        @SuppressWarnings("unchecked")
        TableView<DomainField> fields = (TableView<DomainField>) WindowCheckSupport.field(app, "fields");
        @SuppressWarnings("unchecked")
        ComboBox<String> caller =
            (ComboBox<String>) WindowCheckSupport.callerCombo(stage.getScene().getRoot());
        check("the window holds a declaration, a class list, a field table and a caller selector",
              declaration != null && list != null && fields != null && caller != null);
        if (declaration == null || list == null || fields == null || caller == null)
            return;

        section("The SQL column name is gone from the TABLE, and only from the table");
        List<String> headers = fields.getColumns().stream().map(TableColumn::getText).toList();
        check("the table carries five columns — a padlock, a write ban and the three words: " + headers,
              headers.size() == 5);
        check("and not one of them is the SQL column name",
              headers.stream().noneMatch("column"::equalsIgnoreCase));
        check("the padlock column leads, and is headed with nothing: a blank header is why it must"
              + " not be sortable either",
              headers.get(0).isEmpty() && !fields.getColumns().get(0).isSortable());
        // SECOND, and blank-headed for the padlock's reason. The two glyph columns sit together so a
        // row reads as "read, then write" rather than with a word wedged between them.
        check("the write ban follows it, headed with nothing and sortable by nothing either",
              headers.get(1).isEmpty() && !fields.getColumns().get(1).isSortable());
        check("and it is pinned to the padlock's width, so the constrained policy cannot stretch a"
              + " 13px glyph across a quarter of the table: "
              + fields.getColumns().get(1).getMinWidth() + "/" + fields.getColumns().get(1).getPrefWidth()
              + "/" + fields.getColumns().get(1).getMaxWidth(),
              fields.getColumns().get(1).getMinWidth() == 24
              && fields.getColumns().get(1).getPrefWidth() == 24
              && fields.getColumns().get(1).getMaxWidth() == 24
              && !fields.getColumns().get(1).isResizable());
        check("the other three are spelled by the shared describer, in its order: "
              + headers.subList(2, 5),
              headers.get(2).equals(DomainModelDescription.FIELD_HEADERS[0])
              && headers.get(3).equals(DomainModelDescription.FIELD_HEADERS[2])
              && headers.get(4).equals(DomainModelDescription.FIELD_HEADERS[3]));
        // THE DIVERGENCE, pinned on purpose. The terminal's `describe` still prints four columns, so
        // this is one front end choosing what to show and not the describer losing a field.
        check("and the describer still has it, because `describe` in the terminal still prints it",
              DomainModelDescription.FIELD_HEADERS.length == 4
              && "column".equals(DomainModelDescription.FIELD_HEADERS[1]));

        section("A column no client may write is marked, and a column with no rule is left BLANK");
        // DERIVED, like the deny pair below it: a class the model holds whose table is not denied
        // whole, one column of it the write deny list names and one it does not. Typing a pair here
        // would make the check a second copy of the mirror it is supposed to be independent of.
        DomainClass writeTarget = null;
        String writeDenied = null, writeFree = null;
        for (DomainClass c : ((ListView<DomainClass>) list).getItems()) {
            String table = c.getSqlTableName();
            if (table == null || WriteColumnRules.deniedTables().contains(table))
                continue;
            String isDenied = null, notDenied = null;
            for (DomainField f : c.getFields()) {
                String column = f.getSqlColumnName();
                if (column == null)
                    continue;
                if (WriteColumnRules.of(table, column).denied())
                    isDenied = column;
                else if (notDenied == null)
                    notDenied = column;
            }
            if (isDenied != null && notDenied != null) {
                writeTarget = c; writeDenied = isDenied; writeFree = notDenied;
                break;
            }
        }
        check("the model holds a class with a write-denied column and an ordinary one beside it: "
              + (writeTarget == null ? "none found"
                 : writeTarget.getName() + "." + writeDenied + " denied, " + writeFree + " not"),
              writeTarget != null);
        if (writeTarget != null) {
            String table = writeTarget.getSqlTableName();
            check("the denied column is refused as a COLUMN deny, not as a whole table",
                  WriteColumnRules.of(table, writeDenied).rule()
                      == WriteColumnRules.Rule.COLUMN_DENIED);
            // THE WHOLE DESIGN, asserted: blank is not permission. A mark on the ordinary column
            // would say "writable" about something only the row rules can answer, and somebody
            // would read a clean row as a green light.
            check("and the ordinary column beside it carries NO verdict at all, because 'no absolute"
                  + " rule names this column' is not 'this caller may write it'",
                  !WriteColumnRules.of(table, writeFree).denied()
                  && WriteColumnRules.of(table, writeFree).rule() == WriteColumnRules.Rule.NONE
                  && WriteColumnRules.of(table, writeFree).sentence() == null);
            check("the denied column's sentence names the column, so the tooltip is not a generic"
                  + " refusal: [" + WriteColumnRules.of(table, writeDenied).sentence() + "]",
                  WriteColumnRules.of(table, writeDenied).sentence().contains(table + "." + writeDenied));
        }
        // A table denied WHOLE answers for every column of it, including one the model does not hold:
        // the deny is on the table, so a column name cannot be what rescues a write.
        String wholeDeniedTable = WriteColumnRules.deniedTables().stream().sorted().findFirst().orElse(null);
        check("a table denied whole refuses a column nobody named: " + wholeDeniedTable,
              wholeDeniedTable != null
              && WriteColumnRules.of(wholeDeniedTable, "a_column_no_deny_names").rule()
                  == WriteColumnRules.Rule.TABLE_DENIED);
        // NO CALLER ANYWHERE ABOVE, which is the point and not an omission: the client write deny
        // list is absolute, so the same table and column answer the same way for a visitor and for a
        // verified back office. The read padlock beside it takes a caller; this one has none to take.
        check("and the same column answers the same for every caller, there being no caller to pass",
              wholeDeniedTable == null
              || WriteColumnRules.of(wholeDeniedTable, "anything").rule()
                  == WriteColumnRules.Rule.TABLE_DENIED);

        // THE PAIR, derived: a class the model holds, one column of it the deny list names, and one
        // it does not. Nothing here is typed, so the check follows the declaration rather than
        // asserting about it.
        Denied target = denied(list, declaration);
        check("the model holds a class with a denied column and an ordinary one beside it: "
              + (target == null ? "none found" : target.describe()), target != null);
        if (target == null)
            return;

        @SuppressWarnings("unchecked")
        Map<String, SweepCensus.Answer> census =
            (Map<String, SweepCensus.Answer>) WindowCheckSupport.field(app, "census");
        Map<String, SweepCensus.Answer> crafted = new LinkedHashMap<>();
        // THE CLASS IS OPEN TO THIS CALLER. That is the case worth drawing: on a class the server
        // refuses, every padlock is shut and a broken column lookup is invisible.
        crafted.put(key(target.owner().getName()), SweepCensus.Answer.counted(1_234, WHEN));
        census.clear();
        census.putAll(crafted);
        caller.getSelectionModel().select(KbsCliUiApplication.VISITOR_ITEM);

        @SuppressWarnings("unchecked")
        ListView<DomainClass> classes = (ListView<DomainClass>) list;
        classes.getSelectionModel().select(target.owner());

        section("The KEY arrives first and the rest in NAME order, as a sort the header carries");
        List<String> shown = fields.getItems().stream().map(DomainField::getName).toList();
        // THE KEY IS NOT ALPHABETICAL AND IS NOT MEANT TO BE. Everything else hangs off it, and
        // sorted by name it lands among the f-to-l fields, which is the one place nobody looks.
        String primaryKey = target.owner().getIdField() == null ? null
                            : target.owner().getIdField().getName();
        check("the key the model names is the first row: " + first(shown),
              primaryKey != null && primaryKey.equals(shown.get(0)));
        List<String> rest = shown.subList(1, shown.size());
        List<String> alphabetical = rest.stream().sorted(Comparator.naturalOrder()).toList();
        check("and everything after it is in name order", rest.equals(alphabetical));
        check("by a real sort order on the `field` column, so the header carries the arrow and a"
              + " click can take the model's own order back",
              fields.getSortOrder().size() == 1
              && fields.getSortOrder().get(0) == fields.getColumns().get(2));
        List<String> asModelled = target.owner().getFields().stream().map(DomainField::getName).toList();
        // NOT VACUOUS: a class whose own order happens to be alphabetical would pass the assertion
        // above with no sorting at all, so the class is chosen for having one that is not.
        check("and the class's own order is NOT that, so the assertion above has something to"
              + " prove: " + first(asModelled),
              !asModelled.equals(alphabetical));

        // Two rows, laid out: the denied column and an ordinary one. Two rather than sixty-seven
        // because a TableView builds cells only for what is on screen, and this table's floor is
        // sixty pixels.
        fields.getItems().setAll(List.of(target.plain(), target.denied()));
        stage.getScene().getRoot().snapshot(null, null);
        Map<String, TableRow<?>> drawn = rowsByField(fields);
        check("the table built a cell for both once laid out: " + drawn.keySet(), drawn.size() == 2);
        if (drawn.size() != 2)
            return;

        section("A field's padlock is its class's — until a rule names the column");
        VisibilityMark.Mark classMark = VisibilityMark.of(
            declaration, target.owner().getName(), null, null,
            SweepCensus.Answer.counted(1_234, WHEN));
        check("the class itself reads as OPEN to this caller, which is the case being drawn: "
              + classMark.access(), classMark.access() == VisibilityMark.Access.OPEN);
        check("an ordinary field of it wears the class's own open padlock, in the open ink",
              Theme.openMark().equals(inkOf(drawn.get(target.plain().getName()))));
        // THE ASSERTION THE WHOLE COLUMN IS FOR. Same class, same caller, same row: one column is
        // readable and the one beside it is not.
        check("and the DENIED column beside it is shut, in the shut red, on that same open class",
              Theme.shutMark().equals(inkOf(drawn.get(target.denied().getName()))));
        check("so the two differ in shape as well as in colour",
              !WindowCheckSupport.sameShape(glyphOf(drawn.get(target.plain().getName())),
                                            glyphOf(drawn.get(target.denied().getName()))));

        section("The tooltip says which rule, and that nothing measured it here");
        String denied = tooltipOf(drawn.get(target.denied().getName()));
        check("the denied column's tooltip is the deny's own sentence, not a second wording: "
              + first(List.of(denied)), denied.startsWith(target.probe().summary()));
        check("and it says the deny is DECLARED by this build rather than measured on this server,"
              + " which is the difference a red padlock would otherwise swallow",
              denied.contains("not measured here"));
        check("and names the probe that does ask the server: " + target.probe().name(),
              denied.contains(target.probe().name()));
        check("an ordinary field's tooltip is its class's sentence, word for word — the field table"
              + " must not invent a second account of the same fact",
              classMark.sentence().equals(tooltipOf(drawn.get(target.plain().getName()))));

        section("The padlock leads the row, and holds one width whatever the pane does");
        TableRow<?> row = drawn.get(target.denied().getName());
        check("the cell carrying the glyph is the row's first",
              cellsOf(row).indexOf(cellWithGlyph(row)) == 0);
        TableColumn<DomainField, ?> lock = fields.getColumns().get(0);
        check("and its column cannot be resized or stretched by the constrained policy: "
              + lock.getMinWidth() + "/" + lock.getPrefWidth() + "/" + lock.getMaxWidth(),
              !lock.isResizable() && lock.getMinWidth() == lock.getMaxWidth()
              && lock.getPrefWidth() == lock.getMinWidth());

        section("A class the server refused shuts every column of it, denied or not");
        census.clear();
        census.put(key(target.owner().getName()),
                   SweepCensus.Answer.unanswered("refused:no_session", WHEN));
        fields.refresh();
        stage.getScene().getRoot().snapshot(null, null);
        drawn = rowsByField(fields);
        check("the ordinary column is shut now, by the class's refusal and not by a rule of its own",
              Theme.shutMark().equals(inkOf(drawn.get(target.plain().getName()))));
        check("and the denied one is shut as it was — a column deny is not loosened by the tier"
              + " above it",
              Theme.shutMark().equals(inkOf(drawn.get(target.denied().getName()))));

        section("The column REPAINTS when the question changes, caller and host alike");
        // WHY THIS IS HERE AND NOT LEFT TO THE EYE. The field padlocks are computed per cell from the
        // census and the chosen caller, so every place that invalidates the class column has to
        // invalidate this one too -- and a half-repainted panel is the worst outcome of the three:
        // Invitation's fields would be answering about the visitor while Invitation itself answered
        // about somebody else, with nothing on screen saying which. The assertion is not "it is
        // green now" but "it says what the class above it says", which holds whatever the census and
        // the arms on this machine happen to be.
        //
        // NOTHING IS REPOPULATED BETWEEN THE READINGS, and the first draft of this section was worth
        // the run it took to find out: it re-selected the class and re-set the items after changing
        // the census, which redraws every cell by itself. Deleting the repaint the section is named
        // for then failed nothing at all. A check that refreshes the thing it is checking is a check
        // of its own fixture.
        census.clear();
        census.put(key(target.owner().getName()), SweepCensus.Answer.counted(1_234, WHEN));
        invoke(app, "sayCensus");
        classes.getItems().setAll(List.of(target.owner()));
        classes.getSelectionModel().select(target.owner());
        fields.getItems().setAll(List.of(target.plain(), target.denied()));
        stage.getScene().getRoot().snapshot(null, null);
        javafx.scene.paint.Paint asVisitor = inkOf(rowsByField(fields).get(target.plain().getName()));
        check("the ordinary column is drawn in the ink its CLASS is drawn in",
              asVisitor != null && asVisitor.equals(classInk(classes, target.owner())));
        check("and that ink is the open one, since this caller read the class",
              Theme.openMark().equals(asVisitor));

        // THE HOST'S HALF: a census reloaded under a panel nobody touched. Switching server is what
        // does this in use, and it replaces every recorded answer at once.
        census.put(key(target.owner().getName()),
                   SweepCensus.Answer.unanswered("refused:no_session", WHEN));
        invoke(app, "sayCensus");
        stage.getScene().getRoot().snapshot(null, null);
        javafx.scene.paint.Paint reloaded = inkOf(rowsByField(fields).get(target.plain().getName()));
        check("a census reloaded under the panel reaches the fields too, with nothing reselected: "
              + asVisitor + " then " + reloaded,
              reloaded != null && !reloaded.equals(asVisitor));
        check("and it still says what the class above it says",
              reloaded.equals(classInk(classes, target.owner())));

        // THE CALLER'S HALF, and it is weaker than the one above it -- said here rather than left
        // for somebody to discover by trusting it. Choosing a value in the selector marks the panel
        // for layout, and a layout pass makes the table's VirtualFlow rebuild its cells, so the
        // padlocks come out right even with `fields.refresh()` deleted from that listener: the
        // mutation is not caught. Pinning the table's height does not change that. What these two
        // assertions hold is the BEHAVIOUR -- after a caller change the column says what the class
        // says -- which is the thing an operator depends on; the explicit repaint stays because
        // depending on a layout pass somebody else triggers is how this works today and not a
        // property of it. The host's half above IS killed by its mutant (nothing relayouts there),
        // so the two halves together do cover the rule even where one line of it is unprobed.
        census.put(key(target.owner().getName(), "bo"), SweepCensus.Answer.counted(77, WHEN));
        invoke(app, "sayCensus");
        check("the selector offers the slot the census now holds: " + caller.getItems(),
              caller.getItems().contains("bo"));
        if (caller.getItems().contains("bo")) {
            caller.getSelectionModel().select("bo");
            stage.getScene().getRoot().snapshot(null, null);
            javafx.scene.paint.Paint asSlot =
                inkOf(rowsByField(fields).get(target.plain().getName()));
            check("choosing another caller repaints the field column, not only the class list: "
                  + reloaded + " then " + asSlot,
                  asSlot != null && !asSlot.equals(reloaded));
            check("and the field still agrees with its class, whatever that caller turned out to be",
                  asSlot.equals(classInk(classes, target.owner())));
            caller.getSelectionModel().select(KbsCliUiApplication.VISITOR_ITEM);
        }

        section("The ban is DRAWN on the denied column, and the free one stays empty");
        // The wiring, not the rule: everything above asked WriteColumnRules and would pass with the
        // cell factory pointed at the wrong column, or at nothing. Two rows laid out, for the reason
        // the padlock's pair gives — a TableView builds cells only for what is on screen.
        if (writeTarget != null) {
            DomainField deniedField = null, freeField = null;
            for (DomainField f : writeTarget.getFields()) {
                if (writeDenied.equals(f.getSqlColumnName())) deniedField = f;
                else if (writeFree.equals(f.getSqlColumnName())) freeField = f;
            }
            if (deniedField != null && freeField != null) {
                classes.getSelectionModel().select(writeTarget);
                fields.getItems().setAll(List.of(freeField, deniedField));
                stage.getScene().getRoot().snapshot(null, null);
                Map<String, TableRow<?>> writeRows = rowsByField(fields);
                TableColumn<DomainField, ?> banColumn = fields.getColumns().get(1);
                TableCell<?, ?> deniedCell = cellIn(writeRows.get(deniedField.getName()), banColumn);
                TableCell<?, ?> freeCell = cellIn(writeRows.get(freeField.getName()), banColumn);
                check("the denied field's ban cell carries a glyph: " + writeTarget.getName()
                      + "." + writeDenied,
                      deniedCell != null && deniedCell.getGraphic() != null);
                check("and a tooltip that says the deny is absolute, so nobody reads the mark as"
                      + " this caller's problem",
                      deniedCell != null && deniedCell.getTooltip() != null
                      && deniedCell.getTooltip().getText().contains("no session lifts it"));
                // THE BLANK, asserted as a blank. This is the assertion that fails if somebody later
                // decides an open mark would be friendlier.
                check("the free field's ban cell is EMPTY — no glyph and no tooltip, because the"
                      + " panel has nothing true to say about writing it: " + writeFree,
                      freeCell != null && freeCell.getGraphic() == null
                      && freeCell.getTooltip() == null);
                check("and the padlock beside it is still drawn, so the ban did not take the read"
                      + " column's place",
                      cellIn(writeRows.get(deniedField.getName()), fields.getColumns().get(0)) != null
                      && cellIn(writeRows.get(deniedField.getName()),
                                fields.getColumns().get(0)).getGraphic() != null);
            }
            classes.getSelectionModel().select(target.owner());
            fields.getItems().setAll(List.of(target.plain(), target.denied()));
            stage.getScene().getRoot().snapshot(null, null);
        }

        section("A computed field is a DASH, because blank would be weaker than the truth");
        // DERIVED, and deliberately on a table denied WHOLE: that is the case the dash exists for.
        // There every real column carries a ban, so a computed field left blank would be the single
        // most permissive-looking row on a table where nothing whatever is writable.
        DomainClass exprOwner = null;
        DomainField exprField = null, plainOnSameClass = null;
        // FROM THE MODEL, not from the window's class list: by this point an earlier section has
        // narrowed that list to a single class, and a derivation that read it would quietly find
        // nothing and report "none found" about a model holding 189 computed fields.
        for (DomainClass c : target.owner().getDomainModel().getAllClasses()) {
            String t = c.getSqlTableName();
            if (t == null || !WriteColumnRules.deniedTables().contains(t))
                continue;
            DomainField computed = null, ordinary = null;
            for (DomainField f : c.getFields()) {
                if (f.getSqlColumnName() == null) computed = f;
                else if (ordinary == null) ordinary = f;
            }
            if (computed != null && ordinary != null) {
                exprOwner = c; exprField = computed; plainOnSameClass = ordinary;
                break;
            }
        }
        check("the model holds a computed field on a table denied whole: "
              + (exprOwner == null ? "none found"
                 : exprOwner.getName() + "." + exprField.getName() + " beside "
                   + plainOnSameClass.getName()),
              exprOwner != null);
        if (exprOwner != null) {
            String exprTable = exprOwner.getSqlTableName();
            WriteColumnRules.Verdict computedVerdict = WriteColumnRules.of(exprTable, null);
            // THE ORDERING, asserted: no column beats table-denied. The deny list does not name this
            // field and could not — there is no column to name — so reporting it as a deny would put
            // a provenance on the mark that write-secrets-declare would be right to contradict.
            check("it answers NO_COLUMN and not TABLE_DENIED, though its table is denied whole: "
                  + computedVerdict.rule(),
                  computedVerdict.rule() == WriteColumnRules.Rule.NO_COLUMN);
            check("and that is NOT a deny — nothing declared it, there is simply nothing to write",
                  !computedVerdict.denied() && computedVerdict.marked());
            check("while the ordinary column beside it on that same table IS a deny",
                  WriteColumnRules.of(exprTable, plainOnSameClass.getSqlColumnName()).denied());

            classes.getSelectionModel().select(exprOwner);
            fields.getItems().setAll(List.of(exprField, plainOnSameClass));
            stage.getScene().getRoot().snapshot(null, null);
            Map<String, TableRow<?>> exprRows = rowsByField(fields);
            TableCell<?, ?> exprCell = cellIn(exprRows.get(exprField.getName()), fields.getColumns().get(1));
            check("the computed field's cell carries a dash, not a blank and not a ban glyph",
                  exprCell != null
                  && exprCell.getGraphic() instanceof javafx.scene.control.Label dash
                  && "—".equals(dash.getText()));
            // NOT THE BAN, proven by the absence of a path rather than by the text alone: a glyph
            // swapped in later would still have to answer this. The graphic must EXIST for this to
            // say anything — a blank cell has no SVG either, and would otherwise pass it.
            check("and it draws no SVG at all, so it cannot be the ban wearing different text",
                  exprCell != null && exprCell.getGraphic() != null
                  && WindowCheckSupport.svgOf(exprCell).isEmpty());
            check("in the muted ink, which the red ban beside it is not",
                  exprCell != null
                  && exprCell.getGraphic() instanceof javafx.scene.control.Label inked
                  && Theme.mutedMark().equals(inked.getTextFill()));
            check("and it says why, so nobody reads the dash as a shrug",
                  exprCell != null && exprCell.getTooltip() != null
                  && exprCell.getTooltip().getText().contains("writable by nobody"));
            TableCell<?, ?> banCell =
                cellIn(exprRows.get(plainOnSameClass.getName()), fields.getColumns().get(1));
            check("while the ordinary column beside it still draws the ban, so the two states are"
                  + " told apart on one screen",
                  banCell != null && banCell.getGraphic() != null
                  && !WindowCheckSupport.svgOf(banCell).isEmpty());

            classes.getSelectionModel().select(target.owner());
            fields.getItems().setAll(List.of(target.plain(), target.denied()));
            stage.getScene().getRoot().snapshot(null, null);
        }

        section("A pair nothing measured is grey, and a computed field has no column to deny");
        census.clear();
        fields.refresh();
        stage.getScene().getRoot().snapshot(null, null);
        drawn = rowsByField(fields);
        check("with no census at all an ordinary column is muted, exactly as its class is: a field"
              + " nobody swept is not a field that was refused",
              Theme.mutedMark().equals(inkOf(drawn.get(target.plain().getName()))));
        check("and the denied column is STILL shut red, because the deny list does not depend on"
              + " anybody having run a sweep",
              Theme.shutMark().equals(inkOf(drawn.get(target.denied().getName()))));
        // A TABLE DENIED WHOLE, asked of the mark rather than of a row, and the isolation is the
        // point. Every class whose table is denied whole is declared shut anyway, so a drawn row
        // would be shut whether or not the lookup consulted the table at all -- the assertion would
        // pass over a lookup that only ever tried `table.column`, which is the failure the catalogue
        // names: it would report magic_link.token as readable. Handed an OPEN class mark, only the
        // table lookup can shut it.
        String wholeTable = ClientReadDenyProbes.deniedByDeclaration().keySet().stream()
            .filter(key -> key.indexOf('.') < 0).sorted().findFirst().orElse(null);
        check("the catalogue denies at least one table whole: " + wholeTable, wholeTable != null);
        if (wholeTable != null)
            check("and every column of it is shut, including one no key in the catalogue names",
                  VisibilityMark.ofField(classMark, wholeTable, "a_column_no_key_names", false)
                      .access() == VisibilityMark.Access.SHUT);

        VisibilityMark.Mark unmeasured = VisibilityMark.of(declaration, target.owner().getName(),
                                                           null, null, null);
        check("a field the model COMPUTES has no SQL column, so no column rule can reach it: it is"
              + " its class's mark, unchanged",
              VisibilityMark.ofField(unmeasured, target.owner().getSqlTableName(), null, false)
              == unmeasured);
        check("and so is a column no rule names",
              VisibilityMark.ofField(unmeasured, target.owner().getSqlTableName(),
                                     "no_rule_names_this_column", false) == unmeasured);

        // THE RULE THAT DEPENDS ON WHO IS ASKING, and the one this padlock got wrong for a day: it
        // read the deny list alone, so a staff-only comment drew OPEN to a guest while the server
        // refuses it. Three rules name columns and ColumnRules is the one answer to all three.
        section("A staff-only column is shut to a visitor and open to a back office");
        String staffOnly = ColumnRules.staffOnlyColumns().stream().sorted().findFirst().orElse(null);
        check("the catalogue holds at least one staff-only column: " + staffOnly, staffOnly != null);
        if (staffOnly != null) {
            String table = staffOnly.substring(0, staffOnly.indexOf('.'));
            String column = staffOnly.substring(staffOnly.indexOf('.') + 1);
            VisibilityMark.Mark toVisitor = VisibilityMark.ofField(classMark, table, column, false);
            check("shut to a caller outside staff, over a class the visitor reads freely",
                  toVisitor.access() == VisibilityMark.Access.SHUT);
            check("and the hover says the rule is a tripwire rather than a measurement",
                  toVisitor.sentence().contains("TRIPWIRE")
                  && toVisitor.sentence().contains("Run fields sweep"));
            check("it is not a finding — the rule working is not a fault",
                  !toVisitor.disagrees());
            check("and to a verified back office it is the class's mark, untouched",
                  VisibilityMark.ofField(classMark, table, column, true) == classMark);
        }
        check("while a DENY is shut to staff too — that is what makes it a deny",
              VisibilityMark.ofField(classMark, target.owner().getSqlTableName(),
                                     target.denied().getSqlColumnName(), true).access()
              == VisibilityMark.Access.SHUT);
        check("and a WATCHED column is not shut at all: a watch is reported and served, so a padlock"
              + " would claim a protection that is not there",
              VisibilityMark.ofField(classMark, "mail", "content", false) == classMark);
    }

    /** A class, one column of it the deny list names, and one it does not. */
    private record Denied(DomainClass owner, DomainField denied, DomainField plain, Probe probe) {
        String describe() {
            return owner.getName() + "." + denied.getName() + " denied, " + plain.getName()
                   + " not (" + probe.name() + ")";
        }
    }

    /**
     * The first class in the model carrying both a denied column and an ordinary one, whose own field
     * order is not already alphabetical, and which the declaration judges OPEN to a visitor that read
     * it.
     *
     * <p>Whole-table denies are skipped on purpose: there every column is denied, so there is no
     * ordinary field to contrast with and the row that matters cannot be drawn.
     *
     * <p>The open-to-a-visitor condition is the one that took a run to find. The first match was
     * {@code FrontendAccount}, which is declared {@code reviewed} — so its padlock is "not judged"
     * however the sweep answers, every field of it inherits that, and the contrast this suite exists
     * to draw (a shut column on an open class) cannot happen there at all. A check whose fixture
     * cannot exhibit the thing it is checking passes for the wrong reason or fails for one.
     */
    private static Denied denied(ListView<?> list, VisibilityDeclaration declaration) {
        for (Object item : list.getItems()) {
            if (!(item instanceof DomainClass owner))
                continue;
            String table = owner.getSqlTableName();
            if (table == null || ClientReadDenyProbes.denialOf(table, null) != null)
                continue;
            DomainField shut = null;
            DomainField open = null;
            Probe probe = null;
            for (DomainField field : owner.getFields()) {
                Probe rule = ClientReadDenyProbes.denialOf(table, field.getSqlColumnName());
                if (rule != null && shut == null) {
                    shut = field;
                    probe = rule;
                } else if (rule == null && open == null && field.getSqlColumnName() != null) {
                    open = field;
                }
            }
            List<String> names = owner.getFields().stream().map(DomainField::getName).toList();
            boolean alreadySorted =
                names.equals(names.stream().sorted(Comparator.naturalOrder()).toList());
            boolean openToAVisitor = VisibilityMark.of(
                declaration, owner.getName(), null, null,
                SweepCensus.Answer.counted(1, 0L)).access() == VisibilityMark.Access.OPEN;
            if (shut != null && open != null && !alreadySorted && openToAVisitor)
                return new Denied(owner, shut, open, probe);
        }
        return null;
    }

    /** The census key for the caller with no session, spelled as the window spells it. */
    private static String key(String entity) throws Exception {
        java.lang.reflect.Method method =
            KbsCliUiApplication.class.getDeclaredMethod("anonymousKeyFor", String.class);
        method.setAccessible(true);
        return (String) method.invoke(null, entity);
    }

    /** The same for a signed-in slot — the window's own speller, so a key cannot be guessed wrong. */
    private static String key(String entity, String caller) throws Exception {
        java.lang.reflect.Method method = KbsCliUiApplication.class
            .getDeclaredMethod("keyFor", String.class, String.class);
        method.setAccessible(true);
        return (String) method.invoke(null, entity, caller);
    }

    /** Calls one of the window's own no-argument methods, so a check drives it rather than mimicking it. */
    private static void invoke(Object on, String name) throws Exception {
        java.lang.reflect.Method method = on.getClass().getDeclaredMethod(name, String.class);
        method.setAccessible(true);
        method.invoke(on, "a crafted census");
    }

    /** The ink the CLASS list drew for one root, which is what a field of it has to agree with. */
    private static javafx.scene.paint.Paint classInk(ListView<DomainClass> classes, DomainClass of) {
        for (Node node : classes.lookupAll(".list-cell"))
            if (node instanceof javafx.scene.control.ListCell<?> cell
                && cell.getItem() instanceof DomainClass item && item.getName().equals(of.getName())
                && cell.getGraphic() != null)
                for (Node child : ((javafx.scene.layout.HBox) cell.getGraphic()).getChildren())
                    if (!WindowCheckSupport.svgOf(child).isEmpty())
                        return WindowCheckSupport.inkOf(child);
        return null;
    }

    /** The laid-out rows, by the field each one is showing. */
    private static Map<String, TableRow<?>> rowsByField(TableView<DomainField> table) {
        Map<String, TableRow<?>> found = new LinkedHashMap<>();
        for (Node node : table.lookupAll(".table-row-cell"))
            if (node instanceof TableRow<?> row && row.getItem() instanceof DomainField field)
                found.put(field.getName(), row);
        return found;
    }

    private static List<TableCell<?, ?>> cellsOf(TableRow<?> row) {
        List<TableCell<?, ?>> cells = new ArrayList<>();
        for (Node child : row.getChildrenUnmodifiable())
            if (child instanceof TableCell<?, ?> cell)
                cells.add(cell);
        return cells;
    }

    /**
     * The cell carrying the padlock, found by what it IS rather than by where it sits — the lesson
     * {@code DomainRowCheck.glyphOf} records: by index, a reorder fails every assertion at once and
     * every failure reads as a diagnosis of the wrong thing.
     */
    /** The cell of one row in one column, by identity rather than by child order. */
    private static TableCell<?, ?> cellIn(TableRow<?> row, TableColumn<?, ?> column) {
        if (row == null)
            return null;
        for (Node node : row.getChildrenUnmodifiable())
            if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() == column)
                return cell;
        return null;
    }

    private static TableCell<?, ?> cellWithGlyph(TableRow<?> row) {
        for (TableCell<?, ?> cell : cellsOf(row))
            if (!WindowCheckSupport.svgOf(cell).isEmpty())
                return cell;
        return null;
    }

    private static Node glyphOf(TableRow<?> row) {
        TableCell<?, ?> cell = cellWithGlyph(row);
        return cell == null ? null : cell.getGraphic();
    }

    private static javafx.scene.paint.Paint inkOf(TableRow<?> row) {
        Node glyph = glyphOf(row);
        return glyph == null ? null : WindowCheckSupport.inkOf(glyph);
    }

    private static String tooltipOf(TableRow<?> row) {
        TableCell<?, ?> cell = cellWithGlyph(row);
        return cell == null || cell.getTooltip() == null ? "" : cell.getTooltip().getText();
    }

    /** The head of a list, for a failure message that names what it saw without printing sixty. */
    private static String first(List<String> names) {
        return names.size() <= 4 ? names.toString() : names.subList(0, 4) + " …";
    }
}
