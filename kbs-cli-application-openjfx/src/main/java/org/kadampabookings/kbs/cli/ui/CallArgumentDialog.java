package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.CallCommand;
import org.kadampabookings.kbs.cli.readscope.Endpoints;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Asks for the values a {@code call} did not spell out.
 *
 * <h3>Why this is not {@link ParameterDialog}</h3>
 *
 * <p>The editor already has a dialog for a statement's values, and it is the wrong one here for two
 * reasons. It knows a value only by the spelling the statement used -- {@code :scope} -- where an
 * endpoint can say "Scope" and "video | audio", which is the difference between a dialog somebody can
 * answer and one they have to look up. And it has a text field and nothing else, where the cart uuid
 * needs a masked one: the drill-down's Call dialog has had a {@link PasswordField} there since it was
 * written, for the same reason the command line reads that value at a prompt instead of taking it as
 * an argument.
 *
 * <p>So a call's values are asked for by the endpoint's own description of them, in the endpoint's
 * own order, with the credential handled as the credential it is. What comes back goes to the bus
 * once; the window decides separately what it may keep, and for a secret the answer is nothing.
 *
 * @author Claude Code
 */
final class CallArgumentDialog {

    private CallArgumentDialog() {
    }

    /**
     * @return one value per {@link CallCommand#asked()} entry, in that order, or null if cancelled
     */
    static String[] ask(Stage owner, CallCommand call) {
        Endpoints.Endpoint endpoint = call.endpoint();
        List<Endpoints.Argument> wanted = Endpoints.argumentsOf(endpoint);
        List<Integer> asked = call.asked();
        if (asked.isEmpty())
            return new String[0];

        Alert dialog = KbsCliUiApplication.themedAlert(Alert.AlertType.CONFIRMATION);
        dialog.initOwner(owner);
        dialog.setTitle("Call " + endpoint.name());
        dialog.setHeaderText(endpoint.name() + " — "
                             + (asked.size() == 1 ? "one value to give it" : asked.size() + " values to give it"));
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, new ButtonType("Call", ButtonType.OK.getButtonData()));

        Label address = new Label(endpoint.address());
        address.setStyle("-fx-text-fill: " + Theme.muted() + ";");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        ColumnConstraints labels = new ColumnConstraints();
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        fields.setFillWidth(true);
        grid.getColumnConstraints().setAll(labels, fields);

        List<Supplier<String>> reads = new ArrayList<>();
        List<TextInputControl> typed = new ArrayList<>();
        boolean secret = false;
        int row = 0;
        for (int slot : asked) {
            Endpoints.Argument argument = wanted.get(slot);
            secret |= argument.secret();
            javafx.scene.Node control;
            switch (argument.kind()) {
                case SECRET -> {
                    PasswordField masked = new PasswordField();
                    masked.setMaxWidth(Double.MAX_VALUE);
                    typed.add(masked);
                    reads.add(masked::getText);
                    control = masked;
                }
                case FLAG -> {
                    CheckBox flag = new CheckBox();
                    reads.add(() -> String.valueOf(flag.isSelected()));
                    control = flag;
                }
                default -> {
                    TextField text = new TextField();
                    text.setMaxWidth(Double.MAX_VALUE);
                    typed.add(text);
                    reads.add(text::getText);
                    control = text;
                }
            }
            Label name = new Label(argument.label());
            Label hint = new Label(argument.hint());
            hint.setStyle("-fx-text-fill: " + Theme.muted() + "; -fx-font-size: 11px;");
            grid.add(name, 0, row);
            grid.add(control, 1, row);
            grid.add(hint, 1, row + 1);
            row += 2;
        }

        VBox body = new VBox(8, address, grid);
        if (secret) {
            // SAID WHERE IT IS TYPED, because the consequence is not obvious and it is the reason this
            // call behaves unlike every other statement in the window: its tab cannot be repeated and
            // History will not carry what it was given.
            Label kept = new Label("The credential is used for this call and kept nowhere: it is not"
                                   + " written to History, not shown on the tab, and Rerun will ask"
                                   + " for it again rather than repeat it.");
            kept.setWrapText(true);
            kept.setMaxWidth(420);
            kept.setStyle("-fx-text-fill: " + Theme.muted() + ";");
            body.getChildren().add(kept);
        }
        dialog.getDialogPane().setContent(body);
        // CLEARED WHATEVER CLOSED IT -- the button, the escape key or the title bar -- which is why it
        // hangs off the dialog rather than off the line after showAndWait.
        dialog.setOnHidden(gone -> {
            for (TextInputControl field : typed)
                field.clear();
        });
        if (!typed.isEmpty())
            dialog.setOnShown(shown -> typed.get(0).requestFocus());

        ButtonType pressed = dialog.showAndWait().orElse(ButtonType.CANCEL);
        if (pressed.getButtonData() != ButtonType.OK.getButtonData())
            return null;
        String[] values = new String[reads.size()];
        for (int i = 0; i < reads.size(); i++)
            values[i] = reads.get(i).get();
        return values;
    }
}
