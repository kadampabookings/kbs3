package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainField;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import org.kadampabookings.kbs.cli.readscope.ColumnRules;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import org.kadampabookings.kbs.cli.writescope.WriteColumnRules;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * What a row of the Domain panel actually LOOKS like — read back off the laid-out cells.
 *
 * <h3>Why a suite of its own</h3>
 *
 * <p>{@code VisibilityMarkCheck} proves the mark for a pair is the right shape, ink and standing;
 * every assertion there is about a value that never meets a scene graph. This one hands the real
 * window a crafted census, lays the list out, and asks the three questions the operator has: is the
 * padlock the colour the caller's standing deserves, did the words go, and is the row that disagrees
 * visibly a finding. Each of those lives in the CELL FACTORY, which neither of the other suites
 * touches: wire the row's red to the wrong branch and both of them stay green.
 *
 * <h3>What is pinned, since this is where a rendering decision gets its record</h3>
 *
 * <p>Changed on 2026-12-08 — the colour used to be the verdict:
 *
 * <ul>
 *   <li>A root that ANSWERED wears an open padlock in {@code Theme.openMark()}, whether or not that
 *       was declared; a root the server REFUSED wears a shut one in {@code Theme.shutMark()}. So a
 *       tier's shape can be read down the column, which is what somebody opens this panel for.</li>
 *   <li>A row whose standing is {@code NOT_AS_DECLARED} takes {@code Theme.problemRow()} as its
 *       background and a bold class name. The bold is not decoration: red/green is the worst pair to
 *       carry meaning alone, and the agreement no longer has a shape of its own.</li>
 *   <li>The words beside the padlock go ONLY for a refusal BY THE TIER that was also declared —
 *       {@code refused:no_session} and {@code refused:*_tier}. {@code denied}, {@code token bound},
 *       {@code absent}, a word this build does not know, and every refusal that is a FINDING keep
 *       their words, because each says something the "Mask for" selector does not.</li>
 * </ul>
 *
 * <p>Laid out by {@code snapshot}, as {@code SweepTableIconCheck} explains: a ListView builds its
 * cells in its skin's layout, so without one this would read an empty list as a missing row.
 *
 * @author Claude Code
 */
public final class DomainRowCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("DomainRowCheck", DomainRowCheck::checks);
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
        ComboBox<String> caller =
            (ComboBox<String>) WindowCheckSupport.callerCombo(stage.getScene().getRoot());
        check("the window holds a declaration, a class list and a caller selector",
              declaration != null && list != null && caller != null);
        if (declaration == null || list == null || caller == null)
            return;

        // THE DECLARATION'S OWN ROOTS, not names typed here. A check that spelled "Event" would turn
        // red the day somebody reclassified it, which is a fact about the classification and not about
        // the cell this suite is for.
        List<String> publics = roots(declaration,
            entry -> entry.read() == VisibilityDeclaration.Audience.PUBLIC);
        // SHUT TO A VISITOR is every tier above public except `reviewed`, which has no expectation to
        // disagree with. Not `none` alone: this panel's own classification has one `none` root left,
        // so a check that asked for four would have been asserting about the classification.
        List<String> shuts = roots(declaration,
            entry -> entry.read() != VisibilityDeclaration.Audience.PUBLIC
                     && entry.read() != VisibilityDeclaration.Audience.REVIEWED);
        check("the declaration offers at least two public roots and four shut ones: "
              + publics.size() + " public, " + shuts.size() + " shut",
              publics.size() >= 2 && shuts.size() >= 4);
        if (publics.size() < 2 || shuts.size() < 4)
            return;

        // Six rows, one per state the cell can be in. Named for what each one IS so a failure reads
        // as a sentence rather than as an index.
        String openAsDeclared = publics.get(0);
        String refusedThoughPublic = publics.get(1);
        String shutAsDeclared = shuts.get(0);
        String openThoughShut = shuts.get(1);
        String deniedNotByTheTier = shuts.get(2);
        String neverMeasured = shuts.get(3);

        Map<String, SweepCensus.Answer> crafted = new LinkedHashMap<>();
        crafted.put(key(openAsDeclared), SweepCensus.Answer.counted(12, WHEN));
        crafted.put(key(refusedThoughPublic),
                    SweepCensus.Answer.unanswered("refused:no_session", WHEN));
        crafted.put(key(shutAsDeclared),
                    SweepCensus.Answer.unanswered("refused:guest_tier", WHEN));
        crafted.put(key(openThoughShut), SweepCensus.Answer.counted(49_667, WHEN));
        crafted.put(key(deniedNotByTheTier),
                    SweepCensus.Answer.unanswered("refused:client_read_denied", WHEN));

        @SuppressWarnings("unchecked")
        Map<String, SweepCensus.Answer> census =
            (Map<String, SweepCensus.Answer>) WindowCheckSupport.field(app, "census");
        census.clear();
        census.putAll(crafted);
        caller.getSelectionModel().select(KbsCliUiApplication.VISITOR_ITEM);

        List<String> wanted = List.of(openAsDeclared, refusedThoughPublic, shutAsDeclared,
                                      openThoughShut, deniedNotByTheTier, neverMeasured);
        List<DomainClass> rows = new ArrayList<>();
        for (Object item : list.getItems())
            if (item instanceof DomainClass domainClass
                && wanted.contains(domainClass.getName()))
                rows.add(domainClass);
        check("all six roots are in the model's class list: " + rows.size() + " of 6",
              rows.size() == 6);
        if (rows.size() != 6)
            return;
        @SuppressWarnings("unchecked")
        ListView<DomainClass> classes = (ListView<DomainClass>) list;
        classes.getItems().setAll(rows);
        // FORCES CSS AND LAYOUT. Without it the list holds items and no cells at all.
        stage.getScene().getRoot().snapshot(null, null);

        Map<String, ListCell<?>> drawn = cellsByName(classes);
        check("the list built a cell for each of the six once laid out: " + drawn.keySet().size(),
              drawn.size() == 6);
        if (drawn.size() != 6)
            return;

        section("The padlock says OPEN or SHUT, and says it for the row that disagrees too");
        check("a root that answered as declared is an open padlock in the open ink",
              Theme.openMark().equals(inkOf(drawn.get(openAsDeclared))));
        check("a root the server refused as declared is a shut padlock in the shut red",
              Theme.shutMark().equals(inkOf(drawn.get(shutAsDeclared))));
        // THE CHANGE, in one assertion. Before 2026-12-08 this row's ink was the "bad" red because
        // the colour carried the verdict; a check that only asserted "red somewhere" would have
        // passed on both designs.
        check("a root that answered though it is declared shut is STILL the open ink — the glyph"
              + " reports what was read, not whether it was allowed",
              Theme.openMark().equals(inkOf(drawn.get(openThoughShut))));
        check("and a public root the server refused is STILL the shut red, finding or not",
              Theme.shutMark().equals(inkOf(drawn.get(refusedThoughPublic))));
        check("a root nothing measured is neither: it keeps the muted ink",
              Theme.mutedMark().equals(inkOf(drawn.get(neverMeasured))));
        check("so open and shut differ in SHAPE as well as in colour, which is what carries the"
              + " column for a reader who cannot tell the two apart",
              !WindowCheckSupport.sameShape(glyphOf(drawn.get(openAsDeclared)),
                                            glyphOf(drawn.get(shutAsDeclared))));

        section("A disagreement is the whole row, and it is not red alone");
        check("the row that answered though declared shut is painted " + Theme.problemRow(),
              drawn.get(openThoughShut).getStyle().contains(Theme.problemRow()));
        check("so is the public root that was refused — the opposite finding, marked the same way",
              drawn.get(refusedThoughPublic).getStyle().contains(Theme.problemRow()));
        check("a row that agrees carries no background of its own",
              drawn.get(openAsDeclared).getStyle().isEmpty()
              && drawn.get(shutAsDeclared).getStyle().isEmpty());
        check("nor does an unmeasured one — 'not compared' must not read as 'wrong'",
              drawn.get(neverMeasured).getStyle().isEmpty());
        check("the class name goes BOLD on a finding, so the two states never differ by colour alone",
              nameOf(drawn.get(openThoughShut)).getStyle().contains("bold")
              && nameOf(drawn.get(refusedThoughPublic)).getStyle().contains("bold"));
        check("and stays plain on a row that agrees",
              !nameOf(drawn.get(openAsDeclared)).getStyle().contains("bold"));

        section("The words go only where the selector above already says it");
        check("a tier refusal that was declared drops its words: the padlock and the `Mask for`"
              + " selector have said it twice already",
              recordedOf(drawn.get(shutAsDeclared)).getText().isEmpty());
        // THE LIMIT OF THAT RULE, and the reason it is two conditions and not one. The same outcome
        // word on a row that is a FINDING keeps its words: dropping them would leave a red row whose
        // only account of itself is a padlock.
        check("the SAME outcome on a public root keeps its words, because there it is the finding",
              recordedOf(drawn.get(refusedThoughPublic)).getText().contains("no session"));
        check("`denied` keeps its words — the client read deny list is not the tier, and the"
              + " selector does not say it",
              "denied".equals(recordedOf(drawn.get(deniedNotByTheTier)).getText()));
        check("a number is never dropped: it is the record, and on a finding it is the evidence",
              "12".equals(recordedOf(drawn.get(openAsDeclared)).getText())
              && "49,667".equals(recordedOf(drawn.get(openThoughShut)).getText()));
        check("and a pair nothing measured still says so rather than going blank like a quiet row",
              "—".equals(recordedOf(drawn.get(neverMeasured)).getText()));
        check("the number is muted on a row that agrees and plain on one that does not — painting a"
              + " MEASUREMENT red would assert the measurement is what is wrong",
              recordedOf(drawn.get(openAsDeclared)).getStyle().contains(Theme.muted())
              && !recordedOf(drawn.get(openThoughShut)).getStyle().contains(Theme.muted()));

        section("The padlocks are a column, whatever the answer beside them is");
        // WHY THIS IS AN ASSERTION AND NOT A GLANCE. The glyph used to come BEFORE the answer, so its
        // x was wherever that answer's width left it; once a declared tier refusal stopped carrying
        // words, "" against "refused: no session" was a 115px step and the column staggered. These six
        // rows carry an empty answer, a number, a short word and a long sentence between them, which
        // is the whole range the panel can show.
        double x = glyphXOf(drawn.get(openAsDeclared));
        check("a row with no words puts its padlock where a row with a number does",
              Math.abs(glyphXOf(drawn.get(shutAsDeclared)) - x) < 0.5);
        check("and so does the longest sentence the column can hold, on a finding at that",
              Math.abs(glyphXOf(drawn.get(refusedThoughPublic)) - x) < 0.5);
        check("and a one-word outcome, and a row nothing measured",
              Math.abs(glyphXOf(drawn.get(deniedNotByTheTier)) - x) < 0.5
              && Math.abs(glyphXOf(drawn.get(neverMeasured)) - x) < 0.5);
        ListCell<?> finding = drawn.get(openThoughShut);
        check("the padlock LEADS the row — it is read against the class name, which is what this"
              + " panel is a list of, and it is the one position that lines up without a spacer",
              rowOf(finding).getChildren().indexOf(glyphOf(finding)) == 0);
        // THE SPACER'S OWN JOB, and the glyph's position no longer proves it. With the padlock first
        // its x is straight by construction, so the assertion above would pass on a row whose ANSWER
        // was ragged -- which is the half the spacer is actually there for.
        check("the answers end at one x as well, which is what the spacer between them does",
              Math.abs(answerRightOf(drawn.get(shutAsDeclared))
                       - answerRightOf(drawn.get(openThoughShut))) < 0.5
              && Math.abs(answerRightOf(drawn.get(refusedThoughPublic))
                          - answerRightOf(drawn.get(neverMeasured))) < 0.5);
        check("and the class names therefore start at one x too, however wide the answer is",
              Math.abs(nameOf(drawn.get(shutAsDeclared)).localToScene(
                           nameOf(drawn.get(shutAsDeclared)).getBoundsInLocal()).getMinX()
                       - nameOf(drawn.get(refusedThoughPublic)).localToScene(
                           nameOf(drawn.get(refusedThoughPublic)).getBoundsInLocal()).getMinX())
              < 0.5);

        section("The tooltip still carries the sentence the picture drops");
        check("a quiet row is not a silent one — its tooltip says what was declared and what"
              + " happened",
              drawn.get(shutAsDeclared).getTooltip() != null
              && drawn.get(shutAsDeclared).getTooltip().getText().contains("refused"));

        section("The class ban follows the DECLARATION, not an arithmetic of its columns");
        // FROM THE MODEL, not from the list above: this check narrows that list to six crafted rows,
        // and a derivation reading it would quietly find nothing and pass by saying so.
        DomainClass declaredWhole = null, partlyDenied = null;
        int markedInModel = 0, classesInModel = 0;
        for (DomainClass c : rows.get(0).getDomainModel().getAllClasses()) {
            classesInModel++;
            String t = c.getSqlTableName();
            if (t == null)
                continue;
            if (WriteColumnRules.deniedTables().contains(t)) {
                markedInModel++;
                if (declaredWhole == null) declaredWhole = c;
                continue;
            }
            int cols = 0, denied = 0;
            for (dev.webfx.stack.orm.domainmodel.DomainField f : c.getFields()) {
                if (f.getSqlColumnName() == null) continue;
                cols++;
                if (WriteColumnRules.of(t, f.getSqlColumnName()).denied()) denied++;
            }
            // THE CASE THE RULE IS ABOUT: denied in part, so an "all columns denied" predicate would
            // one day mark it and a declaration-reading one never will.
            if (denied > 0 && denied < cols && (partlyDenied == null
                    || denied > countDenied(partlyDenied)))
                partlyDenied = c;
        }
        // THE COUNT IS A TRIPWIRE, and it is meant to be re-looked-at rather than quietly re-fitted:
        // it fires whenever the declaration grows, which is the moment somebody should check that the
        // panel marks what the server refuses. Last moved from 11 on 2026-12-12, when modality-fork
        // 36ba2d486 added video and person_account_move to ClientWriteSecrets.
        check("the declaration marks thirteen of the model's classes: " + markedInModel
              + " of " + classesInModel, markedInModel == 13 && classesInModel == 109);
        check("and a class denied only in PART is not among them: "
              + (partlyDenied == null ? "none found"
                 : partlyDenied.getName() + " at " + countDenied(partlyDenied) + " columns"),
              partlyDenied != null
              && !WriteColumnRules.deniedTables().contains(partlyDenied.getSqlTableName()));
        if (declaredWhole != null && partlyDenied != null) {
            classes.getItems().setAll(List.of(declaredWhole, partlyDenied));
            stage.getScene().getRoot().snapshot(null, null);
            Map<String, ListCell<?>> banRows = cellsByName(classes);
            ListCell<?> marked = banRows.get(declaredWhole.getName());
            ListCell<?> unmarked = banRows.get(partlyDenied.getName());
            check("both rows drew: " + banRows.keySet(), marked != null && unmarked != null);
            if (marked != null && unmarked != null) {
                Node markedSlot = rowOf(marked).getChildren().get(1);
                Node unmarkedSlot = rowOf(unmarked).getChildren().get(1);
                check("the padlock still leads, and the ban sits in the slot after it",
                      rowOf(marked).getChildren().indexOf(glyphOf(marked)) == 0
                      && markedSlot instanceof javafx.scene.layout.StackPane);
                check("the declared class draws a ban there: " + declaredWhole.getName(),
                      !WindowCheckSupport.svgOf(markedSlot).isEmpty());
                check("the partly-denied class draws NOTHING there, though most of its columns are"
                      + " denied: " + partlyDenied.getName(),
                      WindowCheckSupport.svgOf(unmarkedSlot).isEmpty());
                // THE SLOT'S OWN JOB. A glyph added only to marked rows would shift the name beside
                // it, and 109 names that start at two different x are what the padlock's position
                // note above exists to prevent.
                check("and the names still start at one x, which is why the slot is kept even when"
                      + " empty",
                      Math.abs(nameOf(marked).localToScene(nameOf(marked).getBoundsInLocal()).getMinX()
                               - nameOf(unmarked).localToScene(
                                   nameOf(unmarked).getBoundsInLocal()).getMinX()) < 0.5);
            }
            classes.getItems().setAll(rows);
            stage.getScene().getRoot().snapshot(null, null);
            drawn = cellsByName(classes);
        }

        section("A class name is the colour a class name is in the statement pane");
        // FROM THE PALETTE, not from a hex written here. The point of the change is that the panel and
        // the editor cannot come to disagree, and a check that pinned "#C792EA" would be a third place
        // to have to remember -- it would pass on the day the panel froze an old colour.
        javafx.scene.paint.Color classInk = Theme.syntax().entity();
        String expected = String.format("#%02X%02X%02X",
            (int) Math.round(classInk.getRed() * 255), (int) Math.round(classInk.getGreen() * 255),
            (int) Math.round(classInk.getBlue() * 255));
        Map<String, ListCell<?>> painted = cellsByName(classes);
        String ordinaryName = null;
        for (Map.Entry<String, ListCell<?>> e : painted.entrySet()) {
            // AN ORDINARY ROW IS BOTH: not a finding, and one the caller may read. Either of those
            // takes the name's colour for itself -- the finding by the rule below, the refusal by
            // the red the section after this one is about -- so a row picked on only one of them
            // asks a question with two right answers. This assertion failed the day the red went
            // in, on a row that was simply refused.
            if (e.getValue().getStyle() != null && e.getValue().getStyle().contains("-fx-background-color"))
                continue;
            DomainClass c = null;
            for (DomainClass candidate : classes.getItems())
                if (candidate.getName().equals(e.getKey())) { c = candidate; break; }
            if (c == null)
                continue;
            VisibilityMark.Mark m = (VisibilityMark.Mark) WindowCheckSupport.call(app, "classMark", c);
            if (m.access() == VisibilityMark.Access.OPEN) {
                ordinaryName = e.getKey();
                break;
            }
        }
        javafx.scene.control.Label ordinaryLabel = ordinaryName == null ? null
            : nameLabelOf(painted.get(ordinaryName));
        check("a row that is not a finding draws its name in the class colour " + expected,
              ordinaryLabel != null && ordinaryLabel.getStyle().contains(expected));

        if (ordinaryName != null) {
            // SELECTED, the colour has to go. These hues are picked against the list background; on
            // the selection bar the class purple measures 1.99:1, which is a shape and not a word.
            for (DomainClass c : classes.getItems())
                if (c.getName().equals(ordinaryName)) {
                    classes.getSelectionModel().select(c);
                    break;
                }
            stage.getScene().getRoot().snapshot(null, null);
            javafx.scene.control.Label selectedLabel = nameLabelOf(cellsByName(classes).get(ordinaryName));
            check("and a SELECTED row gives it up, rather than keeping a colour picked for another"
                  + " background",
                  selectedLabel != null && !selectedLabel.getStyle().contains("-fx-text-fill"));
            classes.getSelectionModel().clearSelection();
            stage.getScene().getRoot().snapshot(null, null);
        }

        section("A name the caller cannot read is red, not merely padlocked");
        javafx.scene.paint.Color refusedInk = Theme.badMark();
        String redHex = String.format("#%02X%02X%02X",
            (int) Math.round(refusedInk.getRed() * 255), (int) Math.round(refusedInk.getGreen() * 255),
            (int) Math.round(refusedInk.getBlue() * 255));
        // FROM THE ROWS ACTUALLY DRAWN. A ListView builds cells for what is on screen, so a class
        // picked from the model might have no cell at all and the assertion would be vacuous.
        String shutRow = null, openRow = null;
        for (Map.Entry<String, ListCell<?>> e : cellsByName(classes).entrySet()) {
            DomainClass c = null;
            for (DomainClass candidate : classes.getItems())
                if (candidate.getName().equals(e.getKey())) { c = candidate; break; }
            if (c == null) continue;
            VisibilityMark.Mark m = (VisibilityMark.Mark) WindowCheckSupport.call(app, "classMark", c);
            // A row that DISAGREES keeps its own ink by a rule of its own, so it would answer a
            // different question than the one this section is asking.
            if (m.disagrees()) continue;
            if (m.access() == VisibilityMark.Access.SHUT && shutRow == null) shutRow = e.getKey();
            if (m.access() == VisibilityMark.Access.OPEN && openRow == null) openRow = e.getKey();
        }
        check("the panel is showing both a readable root and a refused one to compare: "
              + openRow + " against " + shutRow, openRow != null && shutRow != null);
        if (openRow != null && shutRow != null) {
            Map<String, ListCell<?>> inked = cellsByName(classes);
            javafx.scene.control.Label shutLabel = nameLabelOf(inked.get(shutRow));
            javafx.scene.control.Label openLabel = nameLabelOf(inked.get(openRow));
            check("a refused root draws its name in the padlock's OWN red " + redHex
                  + ", so the two cannot drift apart",
                  shutLabel != null && shutLabel.getStyle().contains(redHex));
            check("and a readable one still says what KIND of name it is",
                  openLabel != null && openLabel.getStyle().contains(expected));
            // THE SAME QUESTION THE STATEMENT PANE ASKS, through the window rather than the
            // decorator: EditorRefusalColourCheck proves the colour follows the answer, and this
            // proves the answer is the right one. Those are two different ways to be wrong, and the
            // wiring between them -- a census lookup keyed on the CONNECTED caller rather than the
            // panel's what-if -- is the half no amount of colour-checking would catch. Both callers
            // are the signed-out visitor in a check, so the two agree here by construction.
            check("the statement pane would call " + shutRow + " refused for the running caller",
                  (boolean) WindowCheckSupport.call(app, "refusedToTheRunningCaller", shutRow));
            check("and would leave " + openRow + " alone",
                  !(boolean) WindowCheckSupport.call(app, "refusedToTheRunningCaller", openRow));
            // A FIELD'S RED IS A DIFFERENT QUESTION, asked here against the real model and the real
            // column rules rather than a fixture, because the answer is a fact about this build.
            check("bunnyApiKey on Organization is refused by its own column rule",
                  (boolean) WindowCheckSupport.call(app, "refusedColumnToTheRunningCaller",
                                                    "Organization", "bunnyApiKey"));
            check("while name, on the same class, is not",
                  !(boolean) WindowCheckSupport.call(app, "refusedColumnToTheRunningCaller",
                                                     "Organization", "name"));
            // THE DELIBERATE NON-RED, asserted so it is not mistaken later for a gap. Every field of a
            // class the caller cannot read is unreadable too, and none of them goes red: the class
            // name beside them already says it, and a wall of red would hide the single denied column
            // in an otherwise readable statement, which is the only thing this colour can tell you
            // that nothing else on the line does.
            Object shutClass = WindowCheckSupport.call(app, "classNamed", shutRow);
            String someField = shutClass == null ? null
                : ((dev.webfx.stack.orm.domainmodel.DomainClass) shutClass).getFields()
                      .iterator().next().getName();
            check("a field of " + shutRow + " (" + someField + ") is refused, but not BY ITS COLUMN",
                  someField != null
                  && !(boolean) WindowCheckSupport.call(app, "refusedColumnToTheRunningCaller",
                                                        shutRow, someField));
        }

        section("The readable filter hides what is shut, and NEVER hides a finding");
        // THE PANEL'S OWN full list, not the model's: that is what the filter narrows, and a count
        // taken from anywhere else would be asserting against a different number.
        @SuppressWarnings("unchecked")
        List<DomainClass> allInPanel = (List<DomainClass>) WindowCheckSupport.field(app, "allClasses");
        int allCount = allInPanel == null ? 0 : allInPanel.size();
        check("the panel kept the whole model to filter from: " + allCount, allCount > 100);
        javafx.scene.control.CheckBox onlyReadable =
            (javafx.scene.control.CheckBox) WindowCheckSupport.field(app, "onlyReadable");
        check("the panel offers the box, and it starts unticked — the list is the MODEL until"
              + " somebody says otherwise",
              onlyReadable != null && !onlyReadable.isSelected());
        check("it is labelled like every other control in this window, which starts with a capital",
              onlyReadable != null && "Only readable".equals(onlyReadable.getText()));
        // Ticking it is a preference and not a gesture: somebody working through one caller's reach
        // will want the next window to open the same way. Asserted through the layout the window
        // actually holds, so a listener that forgot to write fails here rather than on a restart.
        Object layout = WindowCheckSupport.field(app, "layout");
        onlyReadable.setSelected(true);
        check("ticking it is written down", (boolean) WindowCheckSupport.call(layout, "onlyReadable"));
        onlyReadable.setSelected(false);
        check("and so is unticking it", !(boolean) WindowCheckSupport.call(layout, "onlyReadable"));
        if (onlyReadable != null) {
            // The six crafted roots keep their crafted answers: the filter rebuilds from the whole
            // model, so the other classes come in with whatever they really declare, and these six
            // carry the cases this section is about.
            onlyReadable.setSelected(true);
            stage.getScene().getRoot().snapshot(null, null);
            List<String> shown = new ArrayList<>();
            for (Object item : classes.getItems())
                if (item instanceof DomainClass c) shown.add(c.getName());
            check("ticking it narrows the list: " + shown.size() + " of " + allCount,
                  shown.size() < allCount && !shown.isEmpty());
            check("a class this caller is declared to read is kept: " + openAsDeclared,
                  shown.contains(openAsDeclared));
            check("a class declared shut, and shut as declared, is gone: " + shutAsDeclared,
                  !shown.contains(shutAsDeclared));
            // Declared shut and READ anyway: a finding, but its access is OPEN, so it would survive
            // on the open clause alone. Kept as a case, not as evidence about the exemption — which
            // is worth saying, because it reads like the exemption's test and is not.
            check("a root read though declared shut is kept, its access being OPEN: " + openThoughShut,
                  shown.contains(openThoughShut));
            // THE ONE THE EXEMPTION IS ACTUALLY FOR, and the only row that proves it: declared public,
            // refused by the server, therefore SHUT — a public booking page that has lost its read.
            // Hiding the single most interesting row on the panel behind a convenience is how a tool
            // starts lying by omission rather than by assertion. Probed: remove the exemption and this
            // assertion alone fails.
            check("and a SHUT finding is kept too — declared public, refused: " + refusedThoughPublic,
                  shown.contains(refusedThoughPublic));
            check("the header says how much is hidden, so a narrowed list is not read as the model: "
                  + WindowCheckSupport.field(app, "domainTitle"),
                  String.valueOf(WindowCheckSupport.field(app, "domainTitle"))
                      .contains(" of " + allCount + " classes"));

            // THE TRAP: a caller change REPAINTS the rows, and only re-filtering changes which rows
            // there are. Without it the previous caller's membership stays on screen wearing the new
            // caller's padlocks.
            List<String> before = List.copyOf(shown);
            // THE SELECTOR'S ITEMS COME FROM THE CENSUS, so a second caller has to be put there before
            // one can be switched to — the same way FieldRowCheck reaches its `bo` slot.
            census.put(key(openAsDeclared, "bo"), SweepCensus.Answer.counted(77, WHEN));
            census.put(key(shutAsDeclared, "bo"), SweepCensus.Answer.counted(5, WHEN));
            invoke(app, "sayCensus");
            stage.getScene().getRoot().snapshot(null, null);
            String otherCaller = null;
            for (String text : caller.getItems())
                if (!text.equals(caller.getValue())) { otherCaller = text; break; }
            check("the selector offers a second caller to switch to: " + caller.getItems(),
                  otherCaller != null);
            if (otherCaller != null) {
                caller.getSelectionModel().select(otherCaller);
                stage.getScene().getRoot().snapshot(null, null);
                List<String> after = new ArrayList<>();
                for (Object item : classes.getItems())
                    if (item instanceof DomainClass c) after.add(c.getName());
                // NON-EMPTY, and that is not padding. An earlier draft of the filter read the muted
                // SHUT of an unswept pair as a refusal and hid all 109 rows for this caller; the
                // assertion as first written passed, because "the membership changed" is just as true
                // of a list that emptied.
                check("switching caller re-filters rather than only repainting: " + before.size()
                      + " then " + after.size(), !after.equals(before));
                check("and the new list is not EMPTY — nothing was swept for this caller, so nothing"
                      + " is known to be shut, so nothing may be hidden on that ground",
                      !after.isEmpty());
            }
            onlyReadable.setSelected(false);
            stage.getScene().getRoot().snapshot(null, null);
            check("unticking restores the whole model, and the header drops the 'of'",
                  classes.getItems().size() == allCount
                  && !String.valueOf(WindowCheckSupport.field(app, "domainTitle")).contains(" of "));
            classes.getItems().setAll(rows);
            stage.getScene().getRoot().snapshot(null, null);
            drawn = cellsByName(classes);
        }

        section("Double-clicking a class APPENDS its statement, and keeps what was there");
        DqlEditor box = (DqlEditor) WindowCheckSupport.field(app, "statementBox");
        check("the window has a statement box to write into", box != null);
        if (box != null) {
            classes.getItems().setAll(rows);
            stage.getScene().getRoot().snapshot(null, null);
            box.setText("");
            DomainClass first = rows.get(0), second = rows.get(1);

            classes.getSelectionModel().select(first);
            doubleClick(classes);
            String afterFirst = box.getText();
            // WHAT IT SEPARATES, never what it says. These assertions used to spell the statement out,
            // and so failed the day a double-click began naming readable fields instead of the id —
            // a true change breaking a check that was only ever about blank lines.
            check("into an empty box it writes the statement alone, with no blank line in front",
                  !afterFirst.isEmpty() && !afterFirst.startsWith("\n")
                  && afterFirst.startsWith("select ") && afterFirst.contains(first.getName()));

            classes.getSelectionModel().select(second);
            doubleClick(classes);
            String afterSecond = box.getText();
            // THE WHOLE POINT. This used to be setText, so the second double-click destroyed the first
            // statement — and anything else somebody had typed around it.
            check("a second double-click KEEPS the first statement: " + afterSecond.startsWith(afterFirst),
                  afterSecond.startsWith(afterFirst));
            String added = afterSecond.substring(afterFirst.length());
            check("and separates the two by exactly one blank line",
                  added.startsWith("\n\nselect ") && !added.startsWith("\n\n\n")
                  && added.contains(second.getName()));

            // A box somebody was mid-sentence in, ending in no newline at all: the separator is
            // measured against what is there, so this gains two and the case above gains none.
            box.setText("select count(1) from Person\n\n");
            classes.getSelectionModel().select(first);
            doubleClick(classes);
            check("a box already ending in a blank line gains no second one",
                  box.getText().startsWith("select count(1) from Person\n\nselect ")
                  && !box.getText().contains("\n\n\n"));

            box.setText("select count(1) from Person");
            classes.getSelectionModel().select(first);
            doubleClick(classes);
            check("and one ending mid-line gains the newline AND the blank line",
                  box.getText().startsWith("select count(1) from Person\n\nselect ")
                  && !box.getText().contains("\n\n\n"));
            box.setText("");
        }

        section("The select names the fields this caller may read, and no denied column");
        if (box != null) {
            classes.getItems().setAll(allInPanel);
            stage.getScene().getRoot().snapshot(null, null);
            // A ROOT THIS CALLER READS, found rather than chosen, so the section says nothing about
            // one particular class that a later declaration edit could quietly make untrue.
            DomainClass readable = null;
            for (DomainClass c : allInPanel)
                if (c.getFields().size() > 3 && survives(app, c)) { readable = c; break; }
            check("the model offers a readable class with fields to name: "
                  + (readable == null ? "none" : readable.getName()), readable != null);
            if (readable != null) {
                box.setText("");
                classes.getSelectionModel().select(readable);
                doubleClick(classes);
                String sql = box.getText();
                System.out.println("    → " + sql.replace("\n", "\n      "));
                check("it names more than the id", !sql.startsWith("select id from "));

                // THE ORDER, read back off the statement itself rather than off the list that built
                // it, because the order somebody reads is the one the text is in.
                List<String> listed = fieldListOf(sql);
                check("the id is named first: " + (listed.isEmpty() ? "nothing" : listed.get(0)),
                      !listed.isEmpty() && listed.get(0).equals("id"));
                List<String> sorted = new ArrayList<>(listed.subList(1, listed.size()));
                sorted.sort(String.CASE_INSENSITIVE_ORDER);
                check("and the rest run alphabetically: " + listed.size() + " fields",
                      sorted.equals(listed.subList(1, listed.size())));
                check("it still reads as one select of that class",
                      sql.startsWith("select ") && sql.contains(" from " + readable.getName())
                      && sql.endsWith(" limit 20"));
                // EVERY class in the model has an id, so every statement it writes should be ordered
                // by it. Asserted over all 109 rather than the one above, so that a class arriving
                // without an id is reported here rather than as a statement that will not run.
                int noId = 0, disagree = 0;
                for (DomainClass c : allInPanel) {
                    boolean hasId = false;
                    for (DomainField f : c.getFields())
                        if ("id".equals(f.getName())) { hasId = true; break; }
                    if (!hasId) noId++;
                    box.setText("");
                    classes.getSelectionModel().select(c);
                    doubleClick(classes);
                    boolean ordered = box.getText().endsWith(" order by id desc limit 20");
                    if (ordered != hasId) disagree++;
                }
                // ORDERED BY ID EXACTLY WHEN THERE IS ONE — both directions in one statement, over the
                // whole model rather than the single class above. Today every class has an id, so the
                // second direction cannot bite and this assertion is only as strong as the first half;
                // it is written this way so the day a class arrives without one, the answer comes from
                // here rather than from a statement that will not run.
                check("every statement orders by id exactly when its class has one: " + disagree
                      + " disagree across " + allInPanel.size() + " classes, " + noId
                      + " of which have no id", disagree == 0);

                // NO BARE FOREIGN KEY. A bare FK does not fetch a key, it fetches the target's whole
                // display group -- which on this schema is how a query asking about a booking comes
                // back carrying somebody's special needs.
                int fks = 0, bare = 0;
                for (DomainField f : readable.getFields())
                    if (f.getForeignClass() != null) {
                        fks++;
                        if (sql.matches("(?s).*[ ,(]" + f.getName() + "[ ,\\n].*")) bare++;
                    }
                check("every foreign key is written name.id, none bare: " + fks + " keys, "
                      + bare + " bare", bare == 0);

                // A column the read rules deny is absent, derived from the rules themselves.
                // A CLASS THAT ACTUALLY HAS ONE, hunted for rather than hoped for: asking this of
                // whichever class came first made the assertion pass by having nothing to find.
                DomainClass withDenial = null;
                String denied = null;
                for (DomainClass c : allInPanel) {
                    if (!survives(app, c)) continue;
                    for (DomainField f : c.getFields())
                        if (ColumnRules.of(c.getSqlTableName(), f.getSqlColumnName()).refuses(false)) {
                            withDenial = c; denied = f.getName(); break;
                        }
                    if (withDenial != null) break;
                }
                check("the rules deny a column on some class this caller reads: "
                      + (denied == null ? "none found" : withDenial.getName() + "." + denied),
                      withDenial != null);
                if (withDenial != null) {
                    box.setText("");
                    classes.getSelectionModel().select(withDenial);
                    doubleClick(classes);
                    String guarded = box.getText();
                    check("and the select leaves it out: " + denied,
                          !guarded.matches("(?s).*[ ,]" + denied + "[ ,\\n].*"));
                    check("while still naming that class's other fields",
                          guarded.startsWith("select ") && !guarded.startsWith("select id from "));
                }

                int longest = 0;
                for (String line : sql.split("\n")) longest = Math.max(longest, line.length());
                check("it is wrapped rather than one endless line: longest " + longest,
                      longest <= 100);
            }
            box.setText("");
            classes.getItems().setAll(rows);
            stage.getScene().getRoot().snapshot(null, null);
            drawn = cellsByName(classes);
        }

        section("A recycled cell carries nothing onto the next row");
        // THE ONE BUG A BACKGROUND INTRODUCES, and the reason the empty branch clears the style as
        // well as the graphic. A ListCell is reused down the list as it scrolls, so a red set on a
        // finding and never cleared would paint whichever row — or whichever blank — landed in that
        // cell next. Every one of these cells has just held a finding.
        List<DomainClass> agreeing = new ArrayList<>();
        for (DomainClass row : rows)
            if (row.getName().equals(openAsDeclared) || row.getName().equals(shutAsDeclared))
                agreeing.add(row);
        classes.getItems().setAll(agreeing);
        stage.getScene().getRoot().snapshot(null, null);
        List<ListCell<?>> reused = new ArrayList<>();
        for (Node node : classes.lookupAll(".list-cell"))
            if (node instanceof ListCell<?> cell)
                reused.add(cell);
        check("the two rows that remain are both found again after the swap: " + reused.size()
              + " cells in all", cellsByName(classes).size() == 2);
        check("and not one cell in the list is still painted — filled or empty: " + reused.size()
              + " checked",
              !reused.isEmpty() && reused.stream().allMatch(cell -> cell.getStyle().isEmpty()));

    }

    /**
     * The declaration's own roots matching a rule, in a fixed order so two runs pick the same ones.
     *
     * <p>Token-bound roots are left out whatever their audience: for those a refusal is the rule
     * working and an ANSWER is the finding, so one picked as "a public root" would read backwards.
     */
    private static List<String> roots(VisibilityDeclaration declaration,
                                      java.util.function.Predicate<VisibilityDeclaration.Entry> rule) {
        return declaration.declaredClasses().stream().sorted()
            .filter(name -> declaration.entryFor(name).bounded()
                            != VisibilityDeclaration.Bounded.TOKEN)
            .filter(name -> rule.test(declaration.entryFor(name)))
            .toList();
    }

    /** The census key for the caller with no session, spelled as the window spells it. */
    private static String key(String entity, String caller) throws Exception {
        java.lang.reflect.Method method = KbsCliUiApplication.class
            .getDeclaredMethod("keyFor", String.class, String.class);
        method.setAccessible(true);
        return (String) method.invoke(null, entity, caller);
    }

    private static String key(String entity) throws Exception {
        java.lang.reflect.Method method =
            KbsCliUiApplication.class.getDeclaredMethod("anonymousKeyFor", String.class);
        method.setAccessible(true);
        return (String) method.invoke(null, entity);
    }

    /** The laid-out cells, by the root each one is showing. */
    private static Map<String, ListCell<?>> cellsByName(ListView<DomainClass> list) {
        Map<String, ListCell<?>> found = new LinkedHashMap<>();
        for (Node node : list.lookupAll(".list-cell"))
            if (node instanceof ListCell<?> cell && cell.getItem() instanceof DomainClass item)
                found.put(item.getName(), cell);
        return found;
    }

    /** A cell's row box: glyph, name, spacer, recorded answer — the glyph FIRST, which is the point. */
    private static HBox rowOf(ListCell<?> cell) {
        return (HBox) cell.getGraphic();
    }

    /** The class name: the FIRST label, the recorded answer being the last. Found by what it is, for
     *  the reason {@link #glyphOf} gives. */
    /** How many of a class's real columns the write deny list names. */
    private static int countDenied(DomainClass c) {
        int denied = 0;
        for (dev.webfx.stack.orm.domainmodel.DomainField f : c.getFields())
            if (f.getSqlColumnName() != null
                && WriteColumnRules.of(c.getSqlTableName(), f.getSqlColumnName()).denied())
                denied++;
        return denied;
    }

    private static void invoke(Object on, String name) throws Exception {
        java.lang.reflect.Method m = on.getClass().getDeclaredMethod(name, String.class);
        m.setAccessible(true);
        m.invoke(on, "");
    }

    /**
     * A synthetic double-click on a list, so the handler is tested through its own wiring.
     *
     * <p>Fired at the node rather than handed to {@code getOnMouseClicked()} directly. It is the more
     * faithful of the two -- the event travels the node's own dispatch chain, which is what a real
     * click does -- and it keeps the promise-completion scanner quiet: that check forbids
     * {@code .handle(call)} on anything but an already-completed future, and it matches the text, so
     * a JavaFX EventHandler.handle read as a Vert.x promise and failed payment-webhook-auth.
     */
    private static void doubleClick(javafx.scene.Node node) {
        javafx.event.Event.fireEvent(node, new javafx.scene.input.MouseEvent(
            javafx.scene.input.MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0,
            javafx.scene.input.MouseButton.PRIMARY, 2,
            false, false, false, false, true, false, false, false, false, false, null));
    }

    /** The field names a generated select lists, in the order the text lists them. */
    private static List<String> fieldListOf(String statement) {
        int from = statement.indexOf("\n  from ");
        String list = statement.substring("select ".length(), from < 0 ? statement.length() : from);
        List<String> names = new ArrayList<>();
        for (String piece : list.split(","))
            if (!piece.isBlank()) names.add(piece.trim());
        return names;
    }

    /** Whether the panel's own filter would keep this class — its readable predicate, reused. */
    private static boolean survives(Object app, DomainClass of) throws Exception {
        java.lang.reflect.Method m = app.getClass()
            .getDeclaredMethod("survivesReadableFilter", DomainClass.class);
        m.setAccessible(true);
        return (Boolean) m.invoke(app, of);
    }

    private static Label nameOf(ListCell<?> cell) {
        return labelsOf(cell).get(0);
    }

    /**
     * The glyph, found by what it IS and not by where it sits.
     *
     * <p>By position, every assertion in this file would break at once the day somebody reordered the
     * row — and the failures would all read "the ink is wrong", which is a diagnosis of the wrong
     * thing. Found by its paths, a reorder fails exactly the assertions about the order.
     */
    private static Node glyphOf(ListCell<?> cell) {
        for (Node child : rowOf(cell).getChildren())
            if (!WindowCheckSupport.svgOf(child).isEmpty())
                return child;
        return null;
    }

    /** The recorded answer: the LAST label, the class name being the first. */
    private static Label recordedOf(ListCell<?> cell) {
        List<Label> labels = labelsOf(cell);
        return labels.get(labels.size() - 1);
    }

    private static List<Label> labelsOf(ListCell<?> cell) {
        List<Label> labels = new ArrayList<>();
        for (Node child : rowOf(cell).getChildren())
            if (child instanceof Label label)
                labels.add(label);
        return labels;
    }

    /** Where a row's recorded answer ENDS, which is the other thing the spacer has to keep straight. */
    private static double answerRightOf(ListCell<?> cell) {
        Label recorded = recordedOf(cell);
        return recorded.localToScene(recorded.getBoundsInLocal()).getMaxX();
    }

    /** Where a row's padlock was actually drawn, in the window's own coordinates. */
    private static double glyphXOf(ListCell<?> cell) {
        Node glyph = glyphOf(cell);
        return glyph.localToScene(glyph.getBoundsInLocal()).getMinX();
    }

    /** The name label inside a class row, which is the third thing in it after the two marks. */
    private static javafx.scene.control.Label nameLabelOf(ListCell<?> cell) {
        if (cell == null || !(cell.getGraphic() instanceof javafx.scene.layout.HBox row))
            return null;
        return row.getChildren().size() > 2 && row.getChildren().get(2) instanceof javafx.scene.control.Label label
               ? label : null;
    }

    private static javafx.scene.paint.Paint inkOf(ListCell<?> cell) {
        return WindowCheckSupport.inkOf(glyphOf(cell));
    }
}
