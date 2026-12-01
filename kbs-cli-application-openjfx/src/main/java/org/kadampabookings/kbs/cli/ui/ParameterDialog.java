package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.QueryParameters;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

/**
 * Asks for the values a statement's {@code $1…$n} placeholders need, before it is run.
 *
 * <h3>Why a dialog rather than editing the statement</h3>
 *
 * <p>The alternative is retyping the id inside the statement every time, which edits the one thing that
 * should stay still while the input changes — and leaves a pad full of near-identical statements that
 * differ by a number nobody can see at a glance. One statement, varying inputs, is also how the terminal
 * has always worked: {@code query -c "…" --param 1963}, in {@code $1} order.
 *
 * <h3>What is deliberately not here</h3>
 *
 * <p><b>Values are never written down.</b> They live in the window's memory for as long as it is open and
 * go nowhere else — not into the statement pad, not into {@code conf/}. That is the rule the repl already
 * states for itself ("a cart uuid or a query parameter is recallable while the repl is open and is never
 * written down"), and it holds here for the same reason: a parameter is whatever the operator pasted, and
 * this tool asks about real people.
 *
 * <p><b>No types beyond what the server takes.</b> A number is sent as a number and everything else as a
 * string, exactly as {@code --param} does; see {@link dev.webfx.stack.db.query.cli.QueryParameters}. No
 * NULL box, no date picker: each would be this window guessing at a meaning the server never asked it to
 * supply.
 *
 * @author Claude Code
 */
final class ParameterDialog {

    private ParameterDialog() {
    }

    /**
     * The values typed, in {@code $1…$n} order, or null when the operator cancelled.
     *
     * <p>Blocks until the dialog closes, so it must be called on the FX thread — which is where a Run
     * button handler already is, and is why the statement is not sent before this returns.
     *
     * @param found    what the statement asks for, as the compiler read it
     * @param previous what was typed last time for this same statement, or null
     */
    static String[] ask(Stage owner, String statement, QueryParameters.Found found, String[] previous) {
        int count = found.count();
        Stage stage = new Stage();
        TextField[] fields = new TextField[count];
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        for (int i = 0; i < count; i++) {
            TextField field = new TextField(previous != null && i < previous.length ? previous[i] : "");
            field.setPrefColumnCount(28);
            GridPane.setHgrow(field, Priority.ALWAYS);
            fields[i] = field;
            // '$1' or '?event', as the statement itself wrote it -- never a number standing in for a name.
            Label name = new Label(found.label(i));
            name.setMinWidth(Region.USE_PREF_SIZE);   // never an ellipsis: it is the whole label
            grid.add(name, 0, i);
            grid.add(field, 1, i);
        }

        Label statementLabel = new Label(statement);
        statementLabel.setWrapText(true);
        statementLabel.setMaxWidth(560);
        statementLabel.setStyle("-fx-font-family: monospace");

        Label message = new Label();
        message.setWrapText(true);
        message.setMaxWidth(560);

        // Holder rather than a local: the handlers below write it, and a local cannot be assigned from one.
        String[][] answer = new String[1][];
        Button ok = new Button("Run");
        Button cancel = new Button("Cancel");
        ok.setDefaultButton(true);
        cancel.setCancelButton(true);
        ok.setOnAction(e -> {
            String[] values = new String[count];
            for (int i = 0; i < count; i++) {
                values[i] = fields[i].getText();
                if (values[i] == null || values[i].isBlank()) {
                    // Refused rather than sent as an empty string. A blank box is far more often a
                    // parameter somebody has not filled in yet than one they meant to leave empty, and a
                    // statement that runs on it answers about nothing while looking like it worked.
                    message.setText("✖ " + found.label(i) + " has no value.");
                    fields[i].requestFocus();
                    return;
                }
            }
            answer[0] = values;
            stage.close();
        });
        cancel.setOnAction(e -> stage.close());

        HBox buttons = new HBox(8, ok, cancel);
        VBox root = new VBox(10,
            new Label("This statement takes " + count + (count == 1 ? " value:" : " values:")),
            statementLabel,
            grid,
            buttons,
            message);
        root.setPadding(new Insets(12));

        stage.setTitle("Parameters");
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setScene(new Scene(root, 620, Math.min(520, 240 + count * 32)));
        Theme.applyOnce(stage.getScene());
        // Esc leaves everything alone, which a cancel button alone does not promise on every platform.
        stage.getScene().setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE)
                stage.close();
        });
        if (count > 0)
            fields[0].requestFocus();
        stage.showAndWait();
        return answer[0];
    }
}
