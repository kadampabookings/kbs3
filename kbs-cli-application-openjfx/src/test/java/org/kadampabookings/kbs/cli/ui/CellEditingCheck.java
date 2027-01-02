package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlEntityTree;
import dev.webfx.stack.db.query.cli.DqlResult;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableCell;
import javafx.scene.control.TreeTableView;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import java.lang.reflect.Method;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * Typing into a result, and what the window does about it.
 *
 * <p>Three properties, and the last is the one worth having a suite for.
 *
 * <p><b>A column that writes nowhere does not open.</b> {@code Expression.setValue} has an empty
 * default body, so a computed column takes a write and drops it; a cell that opened for typing over
 * one would be an invitation to make a change nobody would ever receive.
 *
 * <p><b>Nothing is sent until somebody says so</b>, and while anything is waiting the window says
 * that it is — in a strip that appears, and a wash behind the cell.
 *
 * <p><b>The grid and the graph are two views of ONE object.</b> A name typed into the tree is the
 * name the grid shows, with neither rebuilt, because both ask the session what the cell reads now.
 * That is asserted by editing in one and reading in the other, which is the only way it can fail.
 *
 * @author Claude Code
 */
public final class CellEditingCheck {

    private static final String STATEMENT = "select id,name,latitude from Organization";

    public static void main(String[] args) {
        WindowCheckSupport.run("CellEditingCheck", CellEditingCheck::checks);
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
        Method explore = KbsCliUiApplication.class.getDeclaredMethod("showExplorer", viewType);
        for (Method m : new Method[]{both, show, explore}) m.setAccessible(true);

        // TWO ROWS, so "the row that was edited" is a claim that can fail. id, name and latitude each
        // map 1:1 from the server here — measured, not assumed.
        QueryResultBuilder sent = QueryResultBuilder.create(2, 3);
        sent.setValue(0, 0, 242); sent.setValue(0, 1, "A Centre"); sent.setValue(0, 2, 1.7689121);
        sent.setValue(1, 0, 156); sent.setValue(1, 1, "B Centre"); sent.setValue(1, 2, 51.5);
        var rows = sent.build();
        DqlEntityTable.Table entities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID, STATEMENT, rows, false);
        check("the fixture read as entities, or nothing below means anything", entities != null);
        Object view = call(app, "targetView", false);
        Object drawn = both.invoke(app, new DqlResult(rows), STATEMENT, entities, false, "");
        show.invoke(app, view, drawn);
        settle(stage);
        TableView<?> grid = (TableView<?>) field(view, "table");
        BorderPane holder = (BorderPane) field(view, "holder");
        Label note = (Label) field(view, "editNote");

        section("Only what the database stores opens for typing");
        check("the grid takes edits at all", grid.isEditable());
        check("a stored field does: name", grid.getColumns().get(1).isEditable());
        check("a stored number does: latitude", grid.getColumns().get(2).isEditable());
        check("the key does not — it is what the update finds the row BY",
              !grid.getColumns().get(0).isEditable());
        TableCell<?, ?> key = onScreen(grid, 0, 0);
        key.startEdit();
        check("and pressing it open does nothing at all", !key.isEditing() && key.getGraphic() == null);

        section("Typing into a cell changes what it reads, and nothing else");
        TableCell<?, ?> name = onScreen(grid, 1, 0);
        check("it starts as the answer had it: " + name.getText(), "A Centre".equals(name.getText()));
        check("and nothing is waiting yet", holder.getBottom() == null);
        name.startEdit();
        check("it opens with a box to type in", name.getGraphic() instanceof TextField);
        check("holding what was there, so a correction starts from the value",
              "A Centre".equals(((TextField) name.getGraphic()).getText()));
        ((TableCell<Object, String>) name).commitEdit("The Centre");
        check("the cell now reads what was typed: " + name.getText(),
              "The Centre".equals(name.getText()));
        check("and is washed, so it is visibly not what the server holds",
              name.getStyle().contains(Theme.pendingCell()));
        check("the row below it is untouched: " + onScreen(grid, 1, 1).getText(),
              "B Centre".equals(onScreen(grid, 1, 1).getText()));
        check("and is not washed", !onScreen(grid, 1, 1).getStyle().contains(Theme.pendingCell()));

        section("While something waits, the window says so");
        check("the strip is up", holder.getBottom() != null);
        check("saying how many: " + note.getText(), note.getText().startsWith("1 change waiting"));
        TableCell<?, ?> latitude = onScreen(grid, 2, 0);
        latitude.startEdit();
        ((TableCell<Object, String>) latitude).commitEdit("2.5");
        check("a second change is counted, not replaced: " + note.getText(),
              note.getText().startsWith("2 changes waiting"));

        section("A value the field cannot hold is refused, and the cell keeps what it had");
        TableCell<?, ?> otherLatitude = onScreen(grid, 2, 1);
        otherLatitude.startEdit();
        ((TableCell<Object, String>) otherLatitude).commitEdit("northish");
        check("the cell still reads what it read: " + otherLatitude.getText(),
              "51.5".equals(otherLatitude.getText()));
        check("nothing was added to what is waiting: " + note.getText(),
              note.getText().startsWith("2 changes waiting"));
        // WHITE ON RED, not a note. The cell has snapped back to the value it held, so this sentence
        // is the only thing on screen saying why nothing happened — and the status line paints a
        // message that way only when it is MARKED as a refusal, which is the part that can be
        // forgotten when a message is added later.
        javafx.scene.control.Label statusLine = (javafx.scene.control.Label) field(app, "status");
        check("the reason is on the status line: " + statusLine.getText(),
              statusLine.getText().contains("not a number"));
        check("painted as a refusal, not as ordinary text",
              statusLine.getStyle().contains(Theme.problemBackground())
              && statusLine.getStyle().contains(Theme.problemInk()));

        section("Opening a cell and pressing Enter changes nothing");
        // Reported from the real window: the cell went amber as though it had been edited, and the
        // strip counted a change that would have sent a statement setting a column to what it held.
        String waitingWas = note.getText();
        TableCell<?, ?> untouched = onScreen(grid, 1, 1);
        String held = untouched.getText();
        untouched.startEdit();
        ((TableCell<Object, String>) untouched).commitEdit(held);
        check("the cell reads exactly what it did: " + untouched.getText(),
              held.equals(untouched.getText()));
        check("it is not washed, because nothing is waiting on it",
              !untouched.getStyle().contains(Theme.pendingCell()));
        check("and the count did not move: " + note.getText(), waitingWas.equals(note.getText()));

        section("What would be sent is generated from the changes, not described");
        java.util.List<String> preview = session(drawn).preview();
        check("one statement per row touched, and both changes to one row are one update: "
              + preview.size(), preview.size() == 1);
        String only = preview.isEmpty() ? "" : preview.get(0);
        check("it names both fields: " + only.split("\n")[0],
              only.contains("name") && only.contains("latitude"));
        check("and carries the typed values as parameters",
              only.contains("The Centre") && only.contains("2.5"));

        section("The confirmation holds the statements, not a description of them");
        Method dialog = KbsCliUiApplication.class.getDeclaredMethod("editDialog", viewType,
            java.util.List.class);
        dialog.setAccessible(true);
        javafx.scene.control.Alert asking =
            (javafx.scene.control.Alert) dialog.invoke(app, view, preview);
        check("it says how many are going: " + asking.getHeaderText(),
              asking.getHeaderText().startsWith("Send 1 statement"));
        javafx.scene.layout.VBox framed = (javafx.scene.layout.VBox) asking.getDialogPane().getContent();
        javafx.scene.control.ScrollPane box =
            (javafx.scene.control.ScrollPane) framed.getChildren().get(0);
        javafx.scene.text.TextFlow flow = (javafx.scene.text.TextFlow) box.getContent();
        StringBuilder reading = new StringBuilder();
        for (javafx.scene.Node piece : flow.getChildren())
            if (piece instanceof javafx.scene.text.Text run)
                reading.append(run.getText());
        String inFront = reading.toString();
        check("and holds exactly what the session generated, character for character",
              inFront.equals(String.join("\n", preview)));
        check("which includes the table and the key the update finds the row by",
              inFront.contains("update Organization") && inFront.contains("where id="));

        // COLOURED BY THE EDITOR'S OWN RULES. The point is not that it is pretty: a reader approving
        // a write has spent the session learning that teal is a class and orange is a field, and a
        // preview in flat black asks them to read the most consequential text in the window with none
        // of that. Asserted as "these roles wear different inks", not as literal hex, so the palette
        // can be re-measured without breaking this.
        java.util.Map<String, javafx.scene.paint.Color> ink = new java.util.HashMap<>();
        for (javafx.scene.Node piece : flow.getChildren())
            if (piece instanceof javafx.scene.text.Text run
                && run.getFill() instanceof javafx.scene.paint.Color colour)
                ink.putIfAbsent(run.getText(), colour);
        check("the keyword is coloured as a keyword",
              ink.containsKey("update") && ink.get("update").equals(Theme.syntax().keyword()));
        check("the class is coloured as a class",
              ink.containsKey("Organization") && ink.get("Organization").equals(Theme.syntax().entity()));
        check("the field is coloured as a field",
              ink.containsKey("name") && ink.get("name").equals(Theme.syntax().field()));
        check("and the three do not share one ink",
              java.util.Set.of(ink.get("update"), ink.get("Organization"), ink.get("name")).size() == 3);
        // THE VALUES ARE DATA, NOT DQL. Lexing them would paint a member's name in a column's colour
        // the moment it matched a field name, on the screen where that would mislead most. So no run
        // carrying a value may wear a syntax ink.
        //
        // The previous version of this looked for a run whose text began "    $" and found none —
        // the line is laid out in pieces, so that run never existed and the check passed by never
        // running. It asks about the pieces now.
        javafx.scene.text.Text typed = null, placeholder = null;
        for (javafx.scene.Node piece : flow.getChildren())
            if (piece instanceof javafx.scene.text.Text run) {
                if (run.getText().contains("The Centre"))
                    typed = run;
                if ("$1".equals(run.getText()) && placeholder == null)
                    placeholder = run;
            }
        check("the value that was typed is in the preview as its own piece",
              typed != null && placeholder != null);
        if (typed != null && placeholder != null) {
            java.util.Set<javafx.scene.paint.Color> syntax = java.util.Set.of(
                Theme.syntax().keyword(), Theme.syntax().entity(), Theme.syntax().field(),
                Theme.syntax().comment());
            check("it wears none of the syntax inks", !syntax.contains(typed.getFill()));
            // AND IT IS WRITTEN THE WAY THE GRID WRITES A VALUE: same ink, same weight. It is the
            // same value, moved out of the row and into the sentence about to change it, and the
            // reader checks it here character by character before pressing OK.
            check("it is written in the ink the window writes a value in",
                  Theme.plain().equals(typed.getFill()));
            check("and in the weight the grid gives a value, so it reads as the value it is",
                  typed.getFont().getStyle().toLowerCase().contains("bold"));
            check("while its placeholder keeps the parameter colour, to lead the eye to it",
                  Theme.syntax().parameter().equals(placeholder.getFill())
                  && !placeholder.getFill().equals(typed.getFill()));
        }
        // The rule confirmWrite states: on a dialog that changes a real database, Enter must not send.
        javafx.scene.control.Button sends = (javafx.scene.control.Button)
            asking.getDialogPane().lookupButton(javafx.scene.control.ButtonType.OK);
        javafx.scene.control.Button drops = (javafx.scene.control.Button)
            asking.getDialogPane().lookupButton(javafx.scene.control.ButtonType.CANCEL);
        check("Enter does not send it — Cancel is what the keyboard reaches",
              drops != null && drops.isDefaultButton());
        check("and the button that sends is not the default one",
              sends != null && !sends.isDefaultButton());
        // A BUTTON SAYS WHAT IT DOES. "OK" answers no question; the header asks one, and this is
        // the word that answers it.
        check("it says what pressing it does, not OK: " + (sends == null ? "" : sends.getText()),
              sends != null && "Send".equals(sends.getText()));
        check("and the header asks for that same word, so the two read as question and answer",
              asking.getHeaderText().startsWith("Send "));

        section("The graph is the same object, so a change made there shows here");
        explore.invoke(app, view);
        TreeTableView<DqlEntityTree.Node> tree =
            (TreeTableView<DqlEntityTree.Node>) field(view, "explorer");
        check("the graph takes edits", tree.isEditable());
        TreeItem<DqlEntityTree.Node> first = tree.getRoot().getChildren().get(0);
        first.setExpanded(true);
        settle(stage);
        TreeTableCell<?, ?> onName = treeCell(tree, "name");
        check("the graph's line for name was found", onName != null);
        if (onName != null) {
            check("and it already carries the grid's change: " + onName.getText(),
                  "The Centre".equals(onName.getText()));
            // ONE ANSWER, TWO VIEWS, ONE WAY OF WRITING A VALUE. The two are the same row — the
            // tree is it opened up — so a value cannot be white in the table and grey in the
            // graph without the graph implying it is showing something lesser. Asked against the
            // GRID cell rather than against a colour written here, so the pair moves together and
            // this fails if either side is changed alone.
            TableCell<?, ?> sameInGrid = onScreen(grid, 1, 0);
            check("the graph writes a value in the ink the grid writes it in: "
                  + onName.getTextFill() + " vs " + sameInGrid.getTextFill(),
                  onName.getTextFill().equals(sameInGrid.getTextFill()));
            // ON A LINE NOTHING IS WAITING ON. Asked of `name`, this passed a mutation that took
            // the weight away: that cell is pending, and the amber-wash branch sets the weight
            // again on its way past. `id` is the same kind of line with nothing waiting on it, so
            // it answers for the ordinary case the eye actually spends its time on.
            TreeItem<DqlEntityTree.Node> second = tree.getRoot().getChildren().get(1);
            second.setExpanded(true);
            settle(stage);
            TreeTableCell<?, ?> quiet = null;
            for (javafx.scene.Node node : tree.lookupAll(".tree-table-cell"))
                if (node instanceof TreeTableCell<?, ?> cell
                    && cell.getTableColumn() == tree.getColumns().get(1)
                    && "B Centre".equals(cell.getText()))
                    quiet = cell;
            check("a line with nothing waiting on it was found", quiet != null);
            check("and in the same weight, so neither view looks like the lesser one",
                  onName.getStyle().contains("bold") && sameInGrid.getStyle().contains("bold")
                  && quiet != null && quiet.getStyle().contains("bold"));
            check("which is the window's own value ink, not the dimmer chrome one",
                  Theme.plain().equals(onName.getTextFill())
                  && !Theme.INK.get().equals(onName.getTextFill()));
            onName.startEdit();
            check("it opens for typing", onName.getGraphic() instanceof TextField);
            ((TextField) onName.getGraphic()).setText("A Third Name");
            ((TreeTableCell<Object, Object>) onName).commitEdit(onName.getItem());
            check("the graph now reads it: " + onName.getText(),
                  "A Third Name".equals(onName.getText()));
        }
        TreeTableCell<?, ?> onKey = treeCell(tree, "id");
        check("the key is no more writable here than it was there",
              onKey == null || !editable(onKey));

        call(view, "showRows");   // the graph is in front; the grid has to come back
        settle(stage);
        check("and back in the grid the cell carries what the graph was told: "
              + onScreen(grid, 1, 0).getText(),
              "A Third Name".equals(onScreen(grid, 1, 0).getText()));
        check("still counted once, because it is the same field written twice: " + note.getText(),
              note.getText().startsWith("2 changes waiting"));

        section("Saving goes out through the write door, as the caller the rows were read as");
        // THE ONE UNFORGIVABLE BUG this window is arranged to prevent is a write that goes as somebody
        // other than the caller on screen. Pointed at no server at all, asCaller refuses before it runs
        // anything — and the WRITE refusal is worded differently from the read one, so the words say
        // which door this went through. Submitting outside that call would reach the submit service
        // with no connection and no session restored, and would not produce this sentence.
        Method send = KbsCliUiApplication.class.getDeclaredMethod("sendEdits", viewType,
            dev.webfx.stack.db.query.cli.DqlEntityEdit.class, java.util.List.class, int.class);
        send.setAccessible(true);
        boolean anonymousWas = Boolean.TRUE.equals(field(app, "anonymousCaller"));
        WindowCheckSupport.set(app, "anonymousCaller", true);
        // ON A WORKER, AS THE WINDOW RUNS IT, and joined with a deadline. Called on this thread it
        // would be the FX thread asking itself a question through askOnFxThread if the connection
        // were ever dropped from this path -- a deadlock, which the runner reports as a two-minute
        // hang rather than as the answer to anything. A worker makes that same mistake come back as
        // a plain empty refusal, which is a check failing and saying why.
        String[] said = {""};
        Thread sending = new Thread(() -> {
            try {
                send.invoke(app, view, session(drawn), preview, preview.size());
            } catch (java.lang.reflect.InvocationTargetException wrapped) {
                said[0] = String.valueOf(wrapped.getCause().getMessage());
            } catch (Exception other) {
                said[0] = String.valueOf(other);
            }
        }, "check-send");
        sending.setDaemon(true);
        sending.start();
        sending.join(5000);
        WindowCheckSupport.set(app, "anonymousCaller", anonymousWas);
        String refusal = said[0];
        check("it refused rather than sending: " + refusal, !refusal.isEmpty());
        check("in the words of the WRITE path, not the read one",
              refusal.startsWith("A write with NO session"));
        check("and nothing was sent, so the changes are still waiting",
              session(drawn).hasChanges());

        section("A transaction is open, so these are refused rather than overtaking it");
        dev.webfx.stack.db.query.cli.WriteBatch batch =
            (dev.webfx.stack.db.query.cli.WriteBatch) field(app, "writeBatch");
        batch.begin("alice · no server named");
        call(app, "saveEdits", view);
        javafx.scene.control.Label bar = (javafx.scene.control.Label) field(app, "status");
        check("it says a transaction is in the way: " + bar.getText(),
              bar.getText().contains("transaction is open"));
        check("and says what to do about it rather than only that it will not",
              bar.getText().contains("Commit") && bar.getText().contains("roll it back"));
        check("painted as a refusal", isRefusalStyle(bar));
        check("the changes are untouched", session(drawn).hasChanges());
        batch.rollback();

        section("The two buttons carry pictures, not just words");
        javafx.scene.control.Button saveButton =
            (javafx.scene.control.Button) field(view, "saveEdits");
        javafx.scene.control.Button cancelButton =
            (javafx.scene.control.Button) field(view, "cancelEdits");
        check("Save has one", saveButton.getGraphic() != null);
        check("Cancel has one", cancelButton.getGraphic() != null);
        // AND THEY SAY THEIR OWN NAMES. The strip's note grows with the server's name, an HBox takes
        // the space it needs off whatever will give it, and a Button gives: on production the pair
        // came out as "Can..." and "Sav...", which is the one place in this window where a half-read
        // label decides whether a write happens.
        settle(stage);
        check("Save is wide enough to say Save: " + saveButton.getWidth(),
              saveButton.getWidth() + 0.5 >= saveButton.prefWidth(-1));
        check("and Cancel to say Cancel: " + cancelButton.getWidth(),
              cancelButton.getWidth() + 0.5 >= cancelButton.prefWidth(-1));
        check("and they are not the same picture",
              !WindowCheckSupport.svgOf(saveButton.getGraphic())
                  .equals(WindowCheckSupport.svgOf(cancelButton.getGraphic())));

        section("The strip says which server these changes would land in — in three ways");
        javafx.scene.layout.HBox strip = (javafx.scene.layout.HBox) field(view, "editStrip");
        javafx.scene.control.Label stripNote = (javafx.scene.control.Label) field(view, "editNote");
        Object originWas = field(view, "origin");

        WindowCheckSupport.set(view, "origin",
            dev.webfx.stack.db.query.cli.ResultOrigin.visitor("wss://staging.kadampabookings.org:443/bus"));
        call(app, "syncEditStrip", view);
        String onStaging = strip.getStyle();
        String saidStaging = stripNote.getText();

        WindowCheckSupport.set(view, "origin",
            dev.webfx.stack.db.query.cli.ResultOrigin.visitor("wss://kbs3.kadampabookings.org/bus"));
        call(app, "syncEditStrip", view);
        String onProduction = strip.getStyle();
        String saidProduction = stripNote.getText();

        check("staging and production do not paint the strip the same: "
              + firstColour(onStaging) + " vs " + firstColour(onProduction),
              !onStaging.equals(onProduction));
        // COLOUR IS NOT ENOUGH ON ITS OWN. Red against green is the worst available axis for a safety
        // distinction, so the border is thicker for production and the note says the word — one
        // channel for a reader with a red-green deficiency, one for a monochrome screen.
        check("production draws a thicker border than staging: "
              + width(onProduction) + " vs " + width(onStaging),
              width(onProduction) > width(onStaging));
        check("and the note says staging in words: " + saidStaging,
              saidStaging.endsWith("· staging"));
        check("and says PRODUCTION in words: " + saidProduction,
              saidProduction.contains("PRODUCTION"));
        check("the word is the server the ROWS came from, not wherever the picker points",
              saidProduction.endsWith("· PRODUCTION"));

        // AND THE DIALOG CARRIES IT TOO. The confirmation is a separate window that covers the strip
        // up, and it is where the write is actually agreed to: if the colour stopped at the strip,
        // the last surface a reader looks at before pressing OK would be the one that no longer said
        // which database this lands in. Same three channels, checked the same way.
        javafx.scene.control.Alert onProd = (javafx.scene.control.Alert) dialog.invoke(app, view, preview);
        String dialogProduction = ((javafx.scene.layout.VBox) onProd.getDialogPane().getContent()).getStyle();
        String headerProduction = onProd.getHeaderText();
        WindowCheckSupport.set(view, "origin",
            dev.webfx.stack.db.query.cli.ResultOrigin.visitor("wss://staging.kadampabookings.org:443/bus"));
        javafx.scene.control.Alert onStag = (javafx.scene.control.Alert) dialog.invoke(app, view, preview);
        String dialogStaging = ((javafx.scene.layout.VBox) onStag.getDialogPane().getContent()).getStyle();
        check("the dialog is painted by the server too: "
              + firstColour(dialogStaging) + " vs " + firstColour(dialogProduction),
              !dialogStaging.isBlank() && !dialogStaging.equals(dialogProduction));
        check("and takes the same colour the strip behind it took, not a second opinion",
              firstColour(dialogStaging).equals(firstColour(onStaging))
              && firstColour(dialogProduction).equals(firstColour(onProduction)));
        check("production frames the dialog more thickly than staging: "
              + width(dialogProduction) + " vs " + width(dialogStaging),
              width(dialogProduction) > width(dialogStaging));
        check("and the header names the server in words, for a reader who sees neither: "
              + headerProduction, headerProduction.contains("kadampabookings.org"));

        // THE BUTTON THAT COMMITS WEARS THE SERVER TOO — red because it is production, not red
        // always. An always-red confirm inside a green staging frame would spend the one colour
        // that says "live database" on the saves where it does not apply.
        javafx.scene.control.Button sendsProd = (javafx.scene.control.Button)
            onProd.getDialogPane().lookupButton(javafx.scene.control.ButtonType.OK);
        javafx.scene.control.Button sendsStag = (javafx.scene.control.Button)
            onStag.getDialogPane().lookupButton(javafx.scene.control.ButtonType.OK);
        check("the send button is filled on production: " + firstColour(sendsProd.getStyle()),
              sendsProd.getStyle().contains(Theme.serverFill(org.kadampabookings.kbs.cli.config.ServerEnvironment.PRODUCTION)));
        check("and filled differently on staging: " + firstColour(sendsStag.getStyle()),
              sendsStag.getStyle().contains(Theme.serverFill(org.kadampabookings.kbs.cli.config.ServerEnvironment.STAGING))
              && !sendsStag.getStyle().equals(sendsProd.getStyle()));
        // MEASURED, NOT EYEBALLED. A fill is not a frame: this one has a word printed on it. The
        // staging green the FRAME uses is 3.3:1 against white and would have failed here, which is
        // why serverFill is a scale of its own — and why this check computes the ratio rather than
        // trusting that somebody checked once.
        for (org.kadampabookings.kbs.cli.config.ServerEnvironment each : new org.kadampabookings.kbs.cli.config.ServerEnvironment[]{org.kadampabookings.kbs.cli.config.ServerEnvironment.PRODUCTION,
                org.kadampabookings.kbs.cli.config.ServerEnvironment.STAGING, org.kadampabookings.kbs.cli.config.ServerEnvironment.LOCAL}) {
            double ratio = contrast(Theme.serverFill(each), Theme.serverFillInk());
            check("the word on a " + each.label() + " button is readable on it: "
                  + String.format("%.2f", ratio) + ":1", ratio >= 4.5);
        }
        check("and the ink is stated on the button, never left to the theme",
              sendsProd.getStyle().contains("-fx-text-fill"));
        WindowCheckSupport.set(view, "origin",
            dev.webfx.stack.db.query.cli.ResultOrigin.visitor("wss://kbs3.kadampabookings.org/bus"));

        section("A save refuses once the window is no longer the caller that read the rows");
        // asCaller runs as whoever the PICKER names now. Reading as one caller, switching, and saving
        // would send the changes as somebody else — the substitution this window exists to prevent.
        boolean anonWas = Boolean.TRUE.equals(field(app, "anonymousCaller"));
        WindowCheckSupport.set(app, "anonymousCaller", false);
        call(app, "saveEdits", view);
        javafx.scene.control.Label line = (javafx.scene.control.Label) field(app, "status");
        check("it refuses in words: " + line.getText(),
              line.getText().contains("read as") && line.getText().contains("window is now"));
        check("and says how to put it right", line.getText().contains("Caller"));
        check("painted as a refusal", isRefusalStyle(line));
        check("the changes are still waiting", session(drawn).hasChanges());
        WindowCheckSupport.set(app, "anonymousCaller", anonWas);
        WindowCheckSupport.set(view, "origin", originWas);
        call(app, "syncEditStrip", view);

        section("A write the server would not take says so in red");
        // THE ONE REPORTED FROM THE REAL WINDOW. Every other message on this path was marked as a
        // refusal and this one was not, so it arrived as ordinary grey text — while the rows on
        // screen still showed the typed values, which is the state in which a quiet message is worst.
        Method refuse = KbsCliUiApplication.class.getDeclaredMethod("notSent", viewType,
            Throwable.class);
        refuse.setAccessible(true);
        refuse.invoke(app, view, new IllegalStateException(
            "This write was refused: Server error: [NotAuthorized]"));
        javafx.scene.control.Label refusalLine = (javafx.scene.control.Label) field(app, "status");
        check("it says what the server said: " + refusalLine.getText(),
              refusalLine.getText().contains("Not sent")
              && refusalLine.getText().contains("NotAuthorized"));
        check("painted as a refusal, not as a note", isRefusalStyle(refusalLine));
        check("and says the changes are still waiting, because they are",
              refusalLine.getText().contains("still waiting") && session(drawn).hasChanges());

        section("Cancel leaves the answer as it was read");
        call(app, "cancelEdits", view);
        settle(stage);
        check("the strip is gone", holder.getBottom() == null);
        check("the cell reads what the server sent: " + onScreen(grid, 1, 0).getText(),
              "A Centre".equals(onScreen(grid, 1, 0).getText()));
        check("the number too: " + onScreen(grid, 2, 0).getText(),
              "1.7689121".equals(onScreen(grid, 2, 0).getText()));
        check("and no cell is washed",
              !onScreen(grid, 1, 0).getStyle().contains(Theme.pendingCell()));
        check("nothing is waiting", !session(drawn).hasChanges());

        section("A sorted grid still edits the row it is showing");
        // A TableView SORTS ITS ITEMS LIST IN PLACE, so after a header click a cell's index is its
        // position in the order somebody clicked, and the answer's rows are still in the order they
        // arrived. iconCell is keyed on the row array by identity for exactly this reason; a cell that
        // wrote by index would write to whichever entity happens to sit at that position — the right
        // value, in the right-looking cell, on the wrong row of the database.
        show.invoke(app, view, drawn);          // sorting is destructive; start from the answer's order
        settle(stage);
        javafx.scene.control.TableColumn<?, ?> byName = grid.getColumns().get(1);
        ((javafx.scene.control.TableColumn<Object, Object>) byName)
            .setSortType(javafx.scene.control.TableColumn.SortType.DESCENDING);
        grid.getSortOrder().setAll((javafx.scene.control.TableColumn) byName);
        grid.sort();
        settle(stage);
        TableCell<?, ?> top = onScreen(grid, 1, 0);
        check("the grid is showing the LAST row first: " + top.getText(),
              "B Centre".equals(top.getText()));
        top.startEdit();
        ((TableCell<Object, String>) top).commitEdit("Sorted Centre");
        check("the cell it was typed into shows it: " + top.getText(),
              "Sorted Centre".equals(top.getText()));
        java.util.List<String> sortedPreview = session(drawn).preview();
        check("one statement", sortedPreview.size() == 1);
        String sorted = sortedPreview.isEmpty() ? "" : sortedPreview.get(0);
        check("and it updates the row that was ON SCREEN (156), not the one at that index (242): "
              + sorted.replace("\n", " "), sorted.contains("156") && !sorted.contains("242"));
        check("the other row is untouched: " + onScreen(grid, 1, 1).getText(),
              "A Centre".equals(onScreen(grid, 1, 1).getText()));
        session(drawn).cancel();

        section("The raw reading is read-only, because its columns are not the statement's fields");
        Object raw = call(drawn, "alternate");
        show.invoke(app, view, raw);
        settle(stage);
        check("the grid refuses edits there", !grid.isEditable());
        for (int c = 0; c < grid.getColumns().size(); c++)
            check("column " + c + " of the raw reading is not editable",
                  !grid.getColumns().get(c).isEditable());

        section("A folded row reads what its own lines read");
        // The shape that showed this up: two organisations pointing at ONE country. Editing the
        // country's name updated both rows' name LINES -- one entity, seen twice -- while both
        // rows' folded previews went on showing what the server holds. The folded row is the one
        // a reader is not looking closely at, which makes it the worse of the two places to be
        // out of date.
        // The id columns are the reading's own, not asked for here: a row carries its key and each
        // link carries the key of what it reaches, so four columns answer a two-field statement.
        String linked = "select name,country.name from Organization";
        QueryResultBuilder joined = QueryResultBuilder.create(2, 4);
        joined.setValue(0, 0, 127); joined.setValue(0, 1, "A Centre");
        joined.setValue(0, 2, 77); joined.setValue(0, 3, "United Kingdom");
        joined.setValue(1, 0, 156); joined.setValue(1, 1, "B Centre");
        joined.setValue(1, 2, 77); joined.setValue(1, 3, "United Kingdom");
        var joinedRows = joined.build();
        Object linkedDrawn = both.invoke(app, new DqlResult(joinedRows), linked,
            DqlEntityTable.of(org.kadampabookings.kbs.cli.config.KbsDataSource.ID, linked, joinedRows, false), false, "");
        show.invoke(app, view, linkedDrawn);
        explore.invoke(app, view);
        settle(stage);
        for (TreeItem<DqlEntityTree.Node> root : tree.getRoot().getChildren()) {
            root.setExpanded(true);
            for (TreeItem<DqlEntityTree.Node> branch : root.getChildren())
                branch.setExpanded(true);
        }
        settle(stage);
        check("the folded country reads what the server holds: " + foldedCountry(tree),
              foldedCountry(tree).contains("'United Kingdom'"));
        TreeTableCell<?, ?> countryName = null;
        for (javafx.scene.Node node : tree.lookupAll(".tree-table-cell"))
            if (node instanceof TreeTableCell<?, ?> cell
                && cell.getTableColumn() == tree.getColumns().get(1)
                && "United Kingdom".equals(cell.getText()))
                countryName = cell;
        check("the country's name line was found", countryName != null);
        if (countryName != null) {
            countryName.startEdit();
            ((TextField) countryName.getGraphic()).setText("United Kingdom2");
            ((TreeTableCell<Object, Object>) countryName).commitEdit(countryName.getItem());
            settle(stage);
            // COUNTED ACROSS THE GRAPH rather than read back off the cell that was typed into: a
            // commit refreshes the tree, and the cell object that was edited may by then be drawing
            // another line entirely. Both rows' name lines should read it, for the same reason both
            // folded rows do -- it is one country.
            int lines = 0;
            for (javafx.scene.Node node : tree.lookupAll(".tree-table-cell"))
                if (node instanceof TreeTableCell<?, ?> cell
                    && cell.getTableColumn() == tree.getColumns().get(1)
                    && "United Kingdom2".equals(cell.getText()))
                    lines++;
            check("both name lines read it, since it is one country: " + lines, lines == 2);
            String folded = foldedCountry(tree);
            check("and so does the folded row above it: " + folded,
                  folded.contains("United Kingdom2"));
            check("quoted as the preview quotes a text value, not bare",
                  folded.contains("'United Kingdom2'"));
            check("with nothing left reading the old value: " + folded,
                  !folded.contains("'United Kingdom'"));
            // ONE ENTITY SEEN TWICE. Both organisations point at country 77, so both folded rows
            // have to move -- the same reason both name lines did.
            int moved = 0;
            for (String each : foldedCountries(tree))
                if (each.contains("'United Kingdom2'"))
                    moved++;
            check("both rows' folded previews moved, since it is one country: " + moved, moved == 2);
        }

        section("A yes or a no is drawn as a box, centred");
        // A column of the words true and false is read word by word; a column of boxes is read at a
        // glance, which is what a reader scanning a flag column is doing.
        String flags = "select name,asksForPassport from Site";
        QueryResultBuilder sites = QueryResultBuilder.create(4, 3);
        sites.setValue(0, 0, 1671); sites.setValue(0, 1, "Le Mans");  sites.setValue(0, 2, false);
        sites.setValue(1, 0, 1672); sites.setValue(1, 1, "Online");   sites.setValue(1, 2, true);
        sites.setValue(2, 0, 1673); sites.setValue(2, 1, "Nowhere");  sites.setValue(2, 2, null);
        // A row nothing below edits, so "Escape changed nothing" can be told from "Escape committed
        // the value it already held" -- which look identical on screen and are not the same thing.
        sites.setValue(3, 0, 1674); sites.setValue(3, 1, "Untouched"); sites.setValue(3, 2, true);
        var siteRows = sites.build();
        Object flagged = both.invoke(app, new DqlResult(siteRows), flags,
            DqlEntityTable.of(org.kadampabookings.kbs.cli.config.KbsDataSource.ID, flags, siteRows,
                              false), false, "");
        show.invoke(app, view, flagged);
        call(view, "showRows");
        settle(stage);
        check("a false draws a box rather than the word", boxIn(grid, 1, 0) != null);
        check("and the box is not ticked", boxIn(grid, 1, 0) != null && !boxIn(grid, 1, 0).isSelected());
        check("a true draws a ticked one", boxIn(grid, 1, 1) != null && boxIn(grid, 1, 1).isSelected());
        check("the cell carries no text beside it, which would say the same thing twice",
              onScreen(grid, 1, 0).getText() == null || onScreen(grid, 1, 0).getText().isEmpty());
        // A MARK, NOT A READING: no first letter to start at, no last digit to end on.
        check("the box is centred in its column: " + onScreen(grid, 1, 0).getAlignment(),
              onScreen(grid, 1, 0).getAlignment() == javafx.geometry.Pos.CENTER);
        check("the name beside it is still ranged left",
              onScreen(grid, 0, 0).getAlignment() == javafx.geometry.Pos.CENTER_LEFT);
        // A NULL IS NOT A FALSE. An unticked box would state something the row never said.
        check("a null in a flag column draws NO box", boxIn(grid, 1, 2) == null);
        check("and says nothing rather than 'false': " + onScreen(grid, 1, 2).getText(),
              onScreen(grid, 1, 2).getText() == null || onScreen(grid, 1, 2).getText().isEmpty());
        // The box is a rendering; everything that can only print still prints the word.
        // The box is a rendering; everything that can only print still prints the word.
        dev.webfx.stack.db.query.cli.DqlEntityTable.Value flag =
            (dev.webfx.stack.db.query.cli.DqlEntityTable.Value) call(flagged, "valueAt", 1, 1);
        check("the value still spells itself for a caller that can only print: " + flag.text(),
              "true".equals(flag.text()));
        check("and knows it was a yes or a no, which is how the cell knew to draw a box",
              flag.isBoolean());
        // A CHANGE WAITING ON A FLAG TICKS THE BOX, as it changes the word in any other column.
        session(flagged).set(0, 1, "true");
        session(flagged).set(1, 1, "false");
        grid.refresh();
        settle(stage);
        check("a false that has been set now draws a ticked box",
              boxIn(grid, 1, 0) != null && boxIn(grid, 1, 0).isSelected());
        check("and a true that has been cleared draws an empty one",
              boxIn(grid, 1, 1) != null && !boxIn(grid, 1, 1).isSelected());
        check("with the amber of a waiting cell still behind it: "
              + onScreen(grid, 1, 0).getStyle(),
              onScreen(grid, 1, 0).getStyle().contains(Theme.pendingCell()));

        // ONE CLICK IS THE WHOLE EDIT. Keeping the double-click every other cell uses cost three
        // clicks to change a flag: two to open an editor, one to toggle the box it put there.
        javafx.scene.control.CheckBox live = boxIn(grid, 1, 3);   // the untouched row, reading true
        check("a flag on a writable column can be clicked", live != null && !live.isMouseTransparent());
        check("and the click is wired to something", live != null && live.getOnAction() != null);
        live.setSelected(false);
        live.getOnAction().handle(new javafx.event.ActionEvent());
        settle(stage);
        check("one click changes it", boxIn(grid, 1, 3) != null && !boxIn(grid, 1, 3).isSelected());
        check("and the change is WAITING, not sent", session(flagged).waiting(3, 1));
        check("with the cell washed amber like any other waiting cell",
              onScreen(grid, 1, 3).getStyle().contains(Theme.pendingCell()));
        // CLICKING IT BACK REMOVES THE CHANGE rather than queueing a second one -- what makes a stray
        // click cost nothing: DqlEntityEdit.write drops a value equal to the one the row holds.
        javafx.scene.control.CheckBox back = boxIn(grid, 1, 3);
        back.setSelected(true);
        back.getOnAction().handle(new javafx.event.ActionEvent());
        settle(stage);
        check("clicking it back leaves nothing waiting at all", !session(flagged).waiting(3, 1));
        check("and the cell is no longer washed",
              !onScreen(grid, 1, 3).getStyle().contains(Theme.pendingCell()));

        // THE RAW READING DRAWS WORDS, NOT BOXES. It is the answer as the server sent it, with no
        // entity behind it to take a kind from -- so there is no flag there to draw, and nothing that
        // could be clicked. Worth pinning: it is the one view where a yes still reads as "true".
        Object readOnly = call(flagged, "alternate");
        show.invoke(app, view, readOnly);
        call(view, "showRows");
        settle(stage);
        boolean anyBox = false;
        for (int c = 0; c < grid.getColumns().size(); c++)
            anyBox |= boxIn(grid, c, 1) != null;
        check("the raw reading draws no boxes at all", !anyBox);
        show.invoke(app, view, flagged);
        call(view, "showRows");
        settle(stage);

        // AND THE INERT ARM OF THE BOX ITSELF, which no answer this check can build will reach: a
        // column that cannot be written gets a box that is a picture of one.
        java.lang.reflect.Method ticked = KbsCliUiApplication.class
            .getDeclaredMethod("tick", String.class, java.util.function.Consumer.class);
        ticked.setAccessible(true);
        javafx.scene.control.CheckBox picture =
            (javafx.scene.control.CheckBox) ticked.invoke(null, "true", null);
        check("given nothing to do, the box cannot be clicked", picture.isMouseTransparent());
        check("and is wired to nothing", picture.getOnAction() == null);
        check("while still reading what it was given", picture.isSelected());
        javafx.scene.control.CheckBox working = (javafx.scene.control.CheckBox) ticked.invoke(
            null, "false", (java.util.function.Consumer<Boolean>) set -> { });
        check("given something to do, it can be", !working.isMouseTransparent());
        // A GRID OF FLAGS MUST NOT PUT A TAB STOP BETWEEN EVERY CELL AND THE NEXT.
        check("and neither box is a tab stop",
              !picture.isFocusTraversable() && !working.isFocusTraversable());

        // THE TICK KEEPS ITS COLOUR UNDER THE POINTER. Modena ladders the mark off the control's
        // base colour and hovering swaps that base for a lighter one, so on the dark theme the tick
        // turned black against a dark box exactly while somebody was pointing at it.
        boolean wasDark = Theme.DARK.get();
        Theme.DARK.set(true);
        grid.refresh();
        settle(stage);
        javafx.scene.control.CheckBox hovered = boxIn(grid, 1, 3);
        hovered.setSelected(true);
        hovered.applyCss();
        javafx.scene.paint.Paint resting = markFill(hovered);
        check("the tick is painted at all when resting: " + resting, resting != null);
        hovered.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("hover"), true);
        hovered.applyCss();
        javafx.scene.paint.Paint under = markFill(hovered);
        check("and is the same colour under the pointer: " + resting + " then " + under,
              resting != null && resting.equals(under));
        // THE POINT OF IT: on this theme that colour has to be the light one.
        check("which on the dark theme is the light ink, not black: " + under,
              javafx.scene.paint.Color.WHITE.equals(under));
        hovered.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("hover"), false);
        Theme.DARK.set(wasDark);
        grid.refresh();
        settle(stage);

        // THE SAME BOX IS THE EDITOR. Asking for a flag as text made the reader spell out what the
        // cell was already drawing, and spell it the one way the parser accepts.
        TableCell<?, ?> flagCell = onScreen(grid, 1, 0);
        flagCell.startEdit();
        check("a flag opens onto a box, not a line to type in",
              flagCell.getGraphic() instanceof javafx.scene.control.CheckBox);
        check("and that box is the control itself, not a drawing of one",
              flagCell.getGraphic() instanceof javafx.scene.control.CheckBox open
              && !open.isMouseTransparent());
        check("which opens reading what the cell reads, change and all",
              ((javafx.scene.control.CheckBox) flagCell.getGraphic()).isSelected());
        check("the cell shows no text beside the editor",
              flagCell.getText() == null || flagCell.getText().isEmpty());
        ((javafx.scene.control.CheckBox) flagCell.getGraphic()).fire();
        settle(stage);
        // The toggle IS the decision: there is nothing further to confirm, as there is when a word
        // is half typed.
        check("toggling it is the whole edit, so the cell closes", !flagCell.isEditing());
        check("and the cell now reads the other way",
              boxIn(grid, 1, 0) != null && !boxIn(grid, 1, 0).isSelected());

        // ON THE UNTOUCHED ROW, so what Escape leaves behind can be measured and not just looked at.
        TableCell<?, ?> again = onScreen(grid, 1, 3);
        again.startEdit();
        javafx.scene.control.CheckBox opened = (javafx.scene.control.CheckBox) again.getGraphic();
        opened.getOnKeyPressed().handle(new javafx.scene.input.KeyEvent(
            javafx.scene.input.KeyEvent.KEY_PRESSED, "", "",
            javafx.scene.input.KeyCode.ESCAPE, false, false, false, false));
        settle(stage);
        // A FLAG NOBODY TOGGLED HAS NOT BEEN EDITED. Committing the value it already held would
        // leave the cell waiting to send a write that changes nothing.
        check("Escape closes it", !again.isEditing());
        check("and leaves the value exactly as it was",
              boxIn(grid, 1, 3) != null && boxIn(grid, 1, 3).isSelected());
        // NOTHING IS WAITING AFTERWARDS. This does not prove Escape cancelled rather than committed
        // the value the row already held: DqlEntityEdit.write drops such a value, so both paths leave
        // the row exactly here. It does hold the whole path to that -- a cell that opened, closed and
        // queued nothing -- which is the property worth keeping either way.
        check("and the row is NOT left waiting to send anything",
              !session(flagged).waiting(3, 1));

        TableCell<?, ?> wordCell = onScreen(grid, 0, 0);
        wordCell.startEdit();
        check("a word is still edited as a word",
              wordCell.getGraphic() instanceof javafx.scene.control.TextField);
        wordCell.cancelEdit();

        section("A flag in the tree is a box on its own line, and words inside a preview");
        // A KNOWN STARTING POINT rather than whatever the sections above left behind: Le Mans
        // stores false, and this puts a change to true on it.
        session(flagged).set(0, 1, "true");
        explore.invoke(app, view);
        TreeTableView<DqlEntityTree.Node> graph =
            (TreeTableView<DqlEntityTree.Node>) field(view, "explorer");
        TreeItem<DqlEntityTree.Node> site = graph.getRoot().getChildren().get(0);
        site.setExpanded(true);
        settle(stage);
        // THE LEAF: the flag on a line of its own, under the row it belongs to.
        javafx.scene.control.CheckBox leaf = treeBox(graph, "asksForPassport");
        check("a flag on its own line draws a box", leaf != null);
        TreeTableCell<?, ?> leafCell = treeCell(graph, "asksForPassport");
        check("and the line carries no text beside it",
              leafCell.getText() == null || leafCell.getText().isEmpty());
        check("reading what the line reads, the waiting change included",
              leaf != null && leaf.isSelected());
        // NOT CENTRED, where the grid centres: every line here holds a different field, so a box in
        // the middle of a wide column would be the one value drifted away from its own name.
        check("ranged beside its name rather than centred: " + leafCell.getAlignment(),
              leafCell.getAlignment() != javafx.geometry.Pos.CENTER);
        // THE PREVIEW KEEPS ITS WORDS: a box cannot sit inside a sentence.
        TreeTableCell<?, ?> folded = foldedCell(graph);
        String spelt = previewText(folded);
        check("the folded row still spells the flag out: " + spelt,
              spelt != null && spelt.contains("asksForPassport"));
        check("and draws no box of its own",
              !(folded.getGraphic() instanceof javafx.scene.control.CheckBox));
        // ONE CLICK, as in the grid -- and here it clicks the change back off.
        check("the leaf's box is the control, not a drawing of one",
              !leaf.isMouseTransparent() && leaf.getOnAction() != null);
        leaf.setSelected(false);
        leaf.getOnAction().handle(new javafx.event.ActionEvent());
        settle(stage);
        check("clicking it changes the line",
              treeBox(graph, "asksForPassport") != null
              && !treeBox(graph, "asksForPassport").isSelected());
        // ONE ANSWER, TWO VIEWS: the tree writes by PATH and the grid by COLUMN, onto one field --
        // so a click here is a click there, and this put the row back to what it stores.
        check("and the session agrees, which is what the grid reads from",
              !session(flagged).waiting(0, 1));
        // The other way, to prove the click writes rather than only redraws.
        javafx.scene.control.CheckBox again2 = treeBox(graph, "asksForPassport");
        again2.setSelected(true);
        again2.getOnAction().handle(new javafx.event.ActionEvent());
        settle(stage);
        check("and clicking it on writes a change the grid can see",
              "true".equals(session(flagged).changedText(0, "asksForPassport")));
        javafx.scene.control.CheckBox undo = treeBox(graph, "asksForPassport");
        undo.setSelected(false);
        undo.getOnAction().handle(new javafx.event.ActionEvent());
        settle(stage);

        // AND THE EDITOR TOO, so a flag opened here is never asked for as the words true or false.
        TreeTableCell<?, ?> flagLine = treeCell(graph, "asksForPassport");
        flagLine.startEdit();
        check("opening a flag line gives a box", 
              flagLine.getGraphic() instanceof javafx.scene.control.CheckBox);
        check("and it reads what the line reads",
              flagLine.getGraphic() instanceof javafx.scene.control.CheckBox onLine
              && !onLine.isSelected());
        flagLine.cancelEdit();
        settle(stage);
        TreeTableCell<?, ?> wordLine = treeCell(graph, "name");
        wordLine.startEdit();
        check("while a word on a line is still asked for as a word",
              wordLine.getGraphic() instanceof javafx.scene.control.TextField);
        wordLine.cancelEdit();
        settle(stage);
        call(view, "showRows");
        settle(stage);

        section("A group cell in the grid reads what its own columns read");
        // The same fault on the other side of the window. A group cell is several fields drawn in
        // one place, so a change to one of them has to show here as it shows in the column of its
        // own -- and this one is harder to notice, because the grid is where a reader starts.
        //
        // TWO sub-fields, which is what makes it a GROUP: with one, the cell is an ordinary value
        // cell and has always followed the change. That is why the first probe of this said the
        // grid was fine.
        String grouped = "select name,country.(name, east) from Organization";
        QueryResultBuilder pair = QueryResultBuilder.create(2, 5);
        pair.setValue(0, 0, 127); pair.setValue(0, 1, "A Centre");
        pair.setValue(0, 2, 77);  pair.setValue(0, 3, "United Kingdom"); pair.setValue(0, 4, 1.76);
        pair.setValue(1, 0, 156); pair.setValue(1, 1, "B Centre");
        pair.setValue(1, 2, 77);  pair.setValue(1, 3, "United Kingdom"); pair.setValue(1, 4, 1.76);
        var pairRows = pair.build();
        Object groupedDrawn = both.invoke(app, new DqlResult(pairRows), grouped,
            DqlEntityTable.of(org.kadampabookings.kbs.cli.config.KbsDataSource.ID, grouped, pairRows,
                              false), false, "");
        show.invoke(app, view, groupedDrawn);
        // BACK TO THE ROWS: the section above left the graph on screen, and a grid that is not the
        // centre has no cells to look at.
        call(view, "showRows");
        settle(stage);
        check("the country column is drawn as a group, not one value: " + groupCell(grid, 0),
              groupCell(grid, 0).contains("·"));
        check("and reads what the server holds: " + groupCell(grid, 0),
              groupCell(grid, 0).contains("United Kingdom"));
        check("every member of it knows what it is called",
              session(groupedDrawn) != null
              && session(groupedDrawn).editable("country.name"));
        session(groupedDrawn).set(0, "country.name", "United Kingdom2");
        grid.refresh();
        settle(stage);
        check("the group cell now reads the change: " + groupCell(grid, 0),
              groupCell(grid, 0).contains("United Kingdom2"));
        check("with nothing left reading the old value: " + groupCell(grid, 0),
              !groupCell(grid, 0).contains("United Kingdom · ")
              && !groupCell(grid, 0).startsWith("United Kingdom1.76"));
        check("and the other row moved too, since it is one country: " + groupCell(grid, 1),
              groupCell(grid, 1).contains("United Kingdom2"));
        check("the member beside it is untouched: " + groupCell(grid, 0),
              groupCell(grid, 0).contains("1.76"));
    }

    /** The checkbox on the tree's line for that field, or null when the line draws none. */
    private static javafx.scene.control.CheckBox treeBox(TreeTableView<DqlEntityTree.Node> tree,
                                                         String label) {
        TreeTableCell<?, ?> cell = treeCell(tree, label);
        return cell != null && cell.getGraphic() instanceof javafx.scene.control.CheckBox box
             ? box : null;
    }

    /** The value cell of the first FOLDED line — a row, previewing its fields. */
    private static TreeTableCell<?, ?> foldedCell(TreeTableView<DqlEntityTree.Node> tree) {
        var valueColumn = tree.getColumns().get(1);
        for (javafx.scene.Node node : tree.lookupAll(".tree-table-cell"))
            if (node instanceof TreeTableCell<?, ?> cell && cell.getTableColumn() == valueColumn
                && cell.getItem() instanceof DqlEntityTree.Node twig && twig.row())
                return cell;
        return null;
    }

    /** The words a folded line previews, read off the pieces it is drawn from. */
    private static String previewText(TreeTableCell<?, ?> cell) {
        if (cell == null || !(cell.getGraphic() instanceof javafx.scene.layout.HBox flow))
            return null;
        StringBuilder said = new StringBuilder();
        for (javafx.scene.Node piece : flow.getChildren())
            if (piece instanceof javafx.scene.text.Text drawn)
                said.append(drawn.getText());
        return said.toString();
    }

    /** What colour the tick inside a box is actually painted, or null if it is not painted. */
    private static javafx.scene.paint.Paint markFill(javafx.scene.control.CheckBox box) {
        javafx.scene.Node mark = box.lookup(".mark");
        if (!(mark instanceof javafx.scene.layout.Region drawn) || drawn.getBackground() == null)
            return null;
        java.util.List<javafx.scene.layout.BackgroundFill> fills = drawn.getBackground().getFills();
        // The LAST fill is the mark itself; modena paints a highlight under it.
        return fills.isEmpty() ? null : fills.get(fills.size() - 1).getFill();
    }

    /** The checkbox in a grid cell, or null when the cell draws no box. */
    private static javafx.scene.control.CheckBox boxIn(TableView<?> grid, int column, int row) {
        TableCell<?, ?> cell = onScreen(grid, column, row);
        return cell != null && cell.getGraphic() instanceof javafx.scene.control.CheckBox box
             ? box : null;
    }

    /** A grid group cell, read as the text its pieces spell. */
    private static String groupCell(TableView<?> grid, int row) {
        TableCell<?, ?> cell = onScreen(grid, 1, row);
        if (cell.getText() != null)
            return cell.getText();
        StringBuilder said = new StringBuilder();
        // THE WORDS, NOT THE BOX AROUND THEM. A group cell is wrapped in a CutToFit, whose own
        // children are the row of words and the cut mark; reading those directly spells the mark.
        javafx.scene.layout.HBox words = WindowCheckSupport.wordsIn(cell.getGraphic());
        if (words != null)
            for (javafx.scene.Node piece : words.getChildren())
                if (piece instanceof javafx.scene.text.Text run)
                    said.append(run.getText());
        return said.toString();
    }

    /** The first folded country preview, read as the text its pieces spell. */
    private static String foldedCountry(TreeTableView<DqlEntityTree.Node> tree) {
        java.util.List<String> all = foldedCountries(tree);
        return all.isEmpty() ? "" : all.get(0);
    }

    /** Every folded country preview in the graph, each as one string. */
    private static java.util.List<String> foldedCountries(TreeTableView<DqlEntityTree.Node> tree) {
        java.util.List<String> said = new java.util.ArrayList<>();
        for (javafx.scene.Node node : tree.lookupAll(".tree-table-cell"))
            if (node instanceof TreeTableCell<?, ?> cell
                && cell.getTableColumn() == tree.getColumns().get(1)
                && cell.getItem() instanceof DqlEntityTree.Node twig && "country".equals(twig.label())
                && cell.getGraphic() instanceof javafx.scene.layout.HBox box) {
                StringBuilder reading = new StringBuilder();
                for (javafx.scene.Node piece : box.getChildren())
                    if (piece instanceof javafx.scene.text.Text run)
                        reading.append(run.getText());
                said.add(reading.toString());
            }
        return said;
    }

    /** The session behind a drawn reading. */
    private static dev.webfx.stack.db.query.cli.DqlEntityEdit session(Object result) throws Exception {
        return (dev.webfx.stack.db.query.cli.DqlEntityEdit) call(result, "edit");
    }

    private static boolean editable(TreeTableCell<?, ?> cell) throws Exception {
        Method writable = cell.getClass().getDeclaredMethod("writable");
        writable.setAccessible(true);
        return (Boolean) writable.invoke(cell);
    }

    private static void settle(Stage stage) {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
    }

    private static TableCell<?, ?> onScreen(TableView<?> grid, int column, int row) {
        javafx.scene.control.TableColumn<?, ?> wanted = grid.getColumns().get(column);
        for (javafx.scene.Node node : grid.lookupAll(".table-cell"))
            if (node instanceof TableCell<?, ?> cell && cell.getTableColumn() == wanted
                && cell.getIndex() == row)
                return cell;
        return null;
    }

    /** The value cell of the graph's line for that field, as it is rendered. */
    private static TreeTableCell<?, ?> treeCell(TreeTableView<DqlEntityTree.Node> tree, String label) {
        var valueColumn = tree.getColumns().get(1);
        for (javafx.scene.Node node : tree.lookupAll(".tree-table-cell"))
            if (node instanceof TreeTableCell<?, ?> cell && cell.getTableColumn() == valueColumn
                && cell.getItem() instanceof DqlEntityTree.Node twig && label.equals(twig.label()))
                return cell;
        return null;
    }

    /** Whether the status line is wearing the window's refusal colours rather than plain text. */
    private static boolean isRefusalStyle(javafx.scene.control.Label bar) {
        return bar.getStyle().contains(Theme.problemBackground())
            && bar.getStyle().contains(Theme.problemInk());
    }

    /** The first colour in a style string, for saying what a check compared. */
    private static String firstColour(String style) {
        java.util.regex.Matcher found =
            java.util.regex.Pattern.compile("(#[0-9A-Fa-f]{6}|rgba?\\([^)]*\\))").matcher(style);
        return found.find() ? found.group(1) : "none";
    }

    /** The top border width a style string sets, or 0. */
    /** WCAG relative-luminance contrast between two hex colours, the ratio the guideline states. */
    private static double contrast(String one, String other) {
        double a = luminance(javafx.scene.paint.Color.web(one));
        double b = luminance(javafx.scene.paint.Color.web(other));
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double luminance(javafx.scene.paint.Color colour) {
        return 0.2126 * channel(colour.getRed())
             + 0.7152 * channel(colour.getGreen())
             + 0.0722 * channel(colour.getBlue());
    }

    private static double channel(double value) {
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private static double width(String style) {
        java.util.regex.Matcher found =
            java.util.regex.Pattern.compile("-fx-border-width: *([0-9.]+)").matcher(style);
        return found.find() ? Double.parseDouble(found.group(1)) : 0;
    }
}
