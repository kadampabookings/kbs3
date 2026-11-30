package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.DelimitedText;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import dev.webfx.stack.db.query.cli.DqlRunner;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
import dev.webfx.stack.db.query.cli.DomainModelDescription;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainField;
import org.kadampabookings.kbs.cli.config.KbsDataSource;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.nio.file.Path;
import java.util.List;

/**
 * The same tool with a window: a statement, a result, and — above both — who is asking.
 *
 * <h3>What this is for</h3>
 *
 * <p>It exists to replace DBeaver for the reading a developer does, so that remote database access can be
 * closed: staging first, production once the tool has earned it. That is a higher bar than a demonstration
 * — it has to be good enough that people stop reaching for the other thing — and it is why the window is
 * organised around the CALLER rather than around the result. Reading rows is what DBeaver already does
 * better; reading them AS somebody, through the application's own rules, is what it cannot do at all.
 *
 * <h3>One process, sharing the libraries rather than talking to the terminal</h3>
 *
 * <p>This is a second executable on the same shared modules, not a front end driving {@code scripts/kbs}.
 * Parsing that tool's output would mean parsing prose — it is written to be read by a person — and driving
 * it over a pipe would mean an RPC protocol to reach a client that is already a bus client. Here the bus
 * connection, the client session state and the domain model are this process's own, exactly as they are
 * the terminal's.
 *
 * <p>The session cache is shared with the terminal, deliberately: sign in at a prompt, see the slot here.
 * That sharing is also what made the cache's lack of locking worth fixing before this module existed.
 *
 * <h3>What v1 does, and what it does not</h3>
 *
 * <p>Runs a statement as the chosen slot and shows the table a UI client would draw — the select clause's
 * own columns, through {@link DqlEntityTable}, with the raw result set as the fallback for anything that
 * is not entity-shaped. Beside it, the domain model this process already holds. No export yet (which needs
 * deciding rather than adding), and no writes, ever: sessions here are read-only by construction and schema
 * changes have a path already.
 *
 * @author Claude Code
 */
public final class KbsCliUiApplication extends Application {

    private static final long TIMEOUT_MILLIS = 30_000;

    /**
     * Which identity THIS WINDOW asks as. Volatile because {@link #execute} reads it on a query thread.
     *
     * <p>Window-local on purpose: choosing here does NOT call {@code makeCurrent}, so the terminal sharing
     * this cache goes on using whatever slot it was using. Two identities at once is the point — a question
     * answered as an administrator and as a guest, side by side, is how you find out that a rule binds.
     * Writing the shared current slot from here would mean a window quietly changing what the next terminal
     * command does, which is the kind of action-at-a-distance this tool exists to remove, not add.
     *
     * <p>Null means "whatever the terminal's current slot is", which is also where the window starts.
     */
    private volatile String selectedSlot;

    private final TextArea statementBox = new TextArea("select name,country.name from Organization order by name limit 20");
    private final TableView<String[]> table = new TableView<>();
    private final ComboBox<SessionCache.Slot> slotPicker = new ComboBox<>();
    private final Label caller = new Label();
    private final Label status = new Label();
    private final Button run = new Button("Run");
    private final Button copy = new Button("Copy");

    /** The result on screen, kept so that Copy sends exactly what is being looked at. */
    private Result shown;

    @Override
    public void start(Stage stage) {
        // One connection for the window's life, as the REPL does for a session: connecting is most of what
        // a command spends (0.14s to boot, 0.62s to boot-connect-and-refuse a probe). It also brings the
        // tested refusal with it — ClientRuntime holds a session to ONE server, which matters here because
        // the bus is a process-wide singleton and a second host would otherwise be answered by the first.
        ClientRuntime.startReusingConnections();
        caller.setStyle("-fx-font-weight: bold");
        statementBox.setPrefRowCount(4);
        table.setPlaceholder(new Label("Nothing run yet."));
        // Otherwise the columns keep their own widths and JavaFX fills what is left with a blank region
        // under a header, which reads as a column the query returned and did not.
        // ALL_COLUMNS rather than FLEX_LAST_COLUMN: the flex policy gives the slack to ONE column, and
        // with no preferred widths set that left `name` filling the table and `country.name` at its
        // 80px default, every value truncated to "Unit...". Here each column asks for what its content
        // needs and the policy scales them together to fill the width.
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        run.setOnAction(e -> runStatement());
        copy.setDisable(true);
        copy.setOnAction(e -> copyToClipboard());
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        // Ctrl/Cmd+Enter, because a developer tool that makes you reach for the mouse to run a query is a
        // developer tool people stop using.
        statementBox.setOnKeyPressed(event -> {
            if (event.isShortcutDown() && event.getCode().getName().equals("Enter"))
                runStatement();
        });

        slotPicker.setConverter(new StringConverter<>() {
            @Override
            public String toString(SessionCache.Slot slot) {
                if (slot == null)
                    return "";
                // The terminal's slot is marked rather than hidden: this window does not change it, and an
                // operator who has both open should be able to see at a glance whether they agree.
                return slot.name() + " · " + slot.entry().username() + (slot.current() ? "  (terminal's)" : "");
            }
            @Override
            public SessionCache.Slot fromString(String string) {
                return null; // not editable; a slot is picked, never typed
            }
        });
        // Re-read as the list DROPS DOWN, not once at startup: the terminal beside this window signs in and
        // out while it is open, and a picker that offers a session which expired twenty minutes ago is worse
        // than one that is slow to open.
        slotPicker.setOnShowing(event -> refreshSlots());
        slotPicker.setOnAction(event -> {
            SessionCache.Slot chosen = slotPicker.getValue();
            if (chosen != null)
                selectedSlot = chosen.name();
            showCaller();
        });
        HBox callerRow = new HBox(8, new Label("as"), slotPicker, caller);
        callerRow.setAlignment(Pos.CENTER_LEFT);

        VBox top = new VBox(6, callerRow, statementBox, new HBox(8, run, copy, status));
        top.setPadding(new Insets(10));
        BorderPane queryPane = new BorderPane(table);
        queryPane.setTop(top);
        refreshSlots();
        // Coming back from the terminal is exactly when the answer on screen has gone stale.
        stage.focusedProperty().addListener((o, was, focused) -> {
            if (focused)
                refreshSlots();
        });

        SplitPane root = new SplitPane(buildModelBrowser(), queryPane);
        root.setDividerPositions(0.3);

        stage.setTitle("KBS read-scope client");
        stage.setScene(new Scene(root, 1200, 700));
        stage.show();
    }


    // ------------------------------------------------------------------ the model browser

    private final ListView<DomainClass> classes = new ListView<>();
    private final TableView<DomainField> fields = new TableView<>();

    /**
     * The classes and fields this server understands, read from the domain model already in this process.
     *
     * <h3>It costs nothing, and that is the point</h3>
     *
     * <p>The snapshot is a resource in this build and is loaded for compiling statements anyway, so the
     * browser needs no connection, no session and no server. Pointed at nothing at all it still answers
     * "what is this field called" — which is most of what anybody opens a schema tree for.
     *
     * <h3>What it is NOT, said on the screen rather than in a comment</h3>
     *
     * <p><b>This is the model, not the database.</b> Tables with no entity — {@code series},
     * {@code mate_invite_token}, {@code webauthn_credential}, {@code bo_device} — do not appear here at
     * all, and a column missing from the snapshot does not resolve in DQL whatever the database holds.
     * A browser that quietly omitted those would be worse than none, because the omission looks exactly
     * like absence. The authority for the tables themselves is
     * {@code scripts/kbs-database-structure.sql}, and the label under the list says so.
     *
     * <p>One limit worth knowing and not worth fixing here: <b>deprecated fields are listed like any
     * other.</b> The loader reads a {@code deprecated} flag per field, but {@code DomainField} has no
     * constructor parameter for it, so the flag dies in the builder and nothing downstream can see it
     * — 16 fields in this model. Marking them means changing {@code webfx-stack-fork}, which feature
     * work does not do; it is a note for whoever next has reason to open that module.
     */
    private javafx.scene.Node buildModelBrowser() {
        TextField filter = new TextField();
        filter.setPromptText("filter classes…");
        classes.setPlaceholder(new Label("The domain model is not loaded."));

        // The same four columns the terminal's `describe` prints, spelled by the same code, so the two
        // front ends cannot come to disagree about what a field is called or what type it has.
        int[] widths = {120, 120, 70, 90};
        List<TableColumn<DomainField, String>> built = new java.util.ArrayList<>();
        for (int c = 0; c < DomainModelDescription.FIELD_HEADERS.length; c++) {
            int index = c;
            TableColumn<DomainField, String> cell = new TableColumn<>(DomainModelDescription.FIELD_HEADERS[c]);
            cell.setCellValueFactory(f -> new SimpleStringProperty(
                DomainModelDescription.describe(f.getValue())[index]));
            cell.setPrefWidth(widths[c]);
            cell.setMinWidth(40);
            built.add(cell);
        }
        // In one go, like the result table's: a constrained policy runs on every change to the column
        // list, so adding them one at a time would stretch the first to fill the pane and starve the
        // rest. This loop escapes that today only because the policy is set on the next line rather than
        // before it — which is not a thing to leave resting on the order of two statements.
        fields.getColumns().addAll(built);
        // Divided among the four rather than left at their preferred widths: this pane is a third of the
        // window, the four together want more than that, and a SplitPane CLIPS what does not fit rather
        // than shrinking it. Unconstrained, 'type' and the foreign class were simply off the edge.
        fields.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        fields.setMinWidth(0);
        fields.setPlaceholder(new Label("Pick a class."));

        classes.getSelectionModel().selectedItemProperty().addListener((o, was, is) -> {
            fields.getItems().clear();
            if (is != null)
                fields.getItems().addAll(is.getFields());
        });
        // Double-click writes a statement rather than running one: the operator reads it before it goes to
        // a server, which is the habit this tool wants — especially the one pointed at production.
        classes.setOnMouseClicked(event -> {
            DomainClass selected = classes.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 2 && selected != null)
                statementBox.setText("select id from " + selected.getName() + " limit 20");
        });
        fields.setOnMouseClicked(event -> {
            DomainField selected = fields.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 2 && selected != null)
                statementBox.insertText(statementBox.getCaretPosition(), selected.getName());
        });

        List<DomainClass> all = DomainModelDescription.classes(KbsDataSource.ID);
        filter.textProperty().addListener((o, was, is) -> {
            String wanted = is == null ? "" : is.trim().toLowerCase();
            classes.getItems().setAll(all.stream()
                .filter(c -> wanted.isEmpty() || c.getName().toLowerCase().contains(wanted))
                .toList());
        });
        classes.getItems().setAll(all);

        Label caveat = new Label("The MODEL, not the database: a table with no entity is absent here, and a"
                                 + " column missing from the snapshot does not resolve in DQL. For the"
                                 + " tables themselves see scripts/kbs-database-structure.sql.");
        caveat.setWrapText(true);
        caveat.setStyle("-fx-text-fill: #555");

        VBox box = new VBox(6, new Label(all.size() + " classes"), filter, classes, fields, caveat);
        box.setPadding(new Insets(10));
        // Without this the box is as wide as its widest child wants to be, the divider clips it, and the
        // caveat — which does wrap — wraps at a width nobody can see and shows one truncated line.
        box.setMinWidth(0);
        classes.setMinWidth(0);
        caveat.setMaxWidth(Double.MAX_VALUE);
        // And it must KEEP the height its wrapping needs. A VBox short of vertical space shrinks its
        // children towards their minimums, and a Label's minimum is one line — so the list and the field
        // table, which both want 400px and between them want more than this pane has, were squeezing the
        // caveat down to a single truncated line however correctly it wrapped.
        caveat.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        VBox.setVgrow(classes, Priority.ALWAYS);
        VBox.setVgrow(fields, Priority.ALWAYS);
        return box;
    }

    /**
     * The live slots, the chosen one kept if it is still among them.
     *
     * <p>Falls back to the terminal's current slot, then to the first live one, then to nothing at all. A
     * slot that has expired since the last look simply is not offered: {@link SessionCache#slots} returns
     * only live ones, and prunes the rest on the way past.
     */
    private void refreshSlots() {
        List<SessionCache.Slot> found;
        try {
            found = new SessionCache(Path.of("conf")).slots(System.currentTimeMillis());
        } catch (Exception e) {
            found = List.of();
        }
        List<SessionCache.Slot> live = found;
        slotPicker.getItems().setAll(live);
        String wanted = selectedSlot;
        SessionCache.Slot keep = live.stream().filter(slot -> slot.name().equals(wanted)).findFirst()
            .orElseGet(() -> live.stream().filter(SessionCache.Slot::current).findFirst()
                .orElse(live.isEmpty() ? null : live.get(0)));
        slotPicker.setValue(keep);
        selectedSlot = keep == null ? null : keep.name();
        showCaller();
    }

    /**
     * Who the next statement will be asked as — read from the cache the terminal shares, on every refresh.
     *
     * <p>Named here for the same reason the prompt names it: an answer that looks right is indistinguishable
     * from an answer that is right, and the only thing that distinguishes them is who asked. The host is
     * shown beside the slot because this tool reaches production as well as staging, and {@code fo} alone
     * reads identically for both.
     */
    private void showCaller() {
        try {
            SessionCache cache = new SessionCache(Path.of("conf"));
            String slot = selectedSlot;
            SessionCache.Entry entry = slot == null
                ? cache.load(System.currentTimeMillis())
                : cache.load(System.currentTimeMillis(), slot);
            if (entry == null) {
                caller.setText("No session — sign in with: scripts/kbs signin");
                run.setDisable(true);
                return;
            }
            // Refused HERE rather than on the next query. The bus is a process-wide singleton, so once this
            // window has connected it answers for that host whatever a later statement names — and the step
            // that was wrong is the switch, not the statement that followed it.
            ServerEndpoint wanted = ServerEndpoint.parse(entry.server());
            ServerEndpoint held = ClientRuntime.pinnedEndpoint();
            if (held != null && wanted != null && !held.equals(wanted)) {
                caller.setText(entry.username() + " · " + entry.server()
                               + " — this window is connected to " + held.describe()
                               + ". One window, one server: open a second window for the other.");
                run.setDisable(true);
                return;
            }
            caller.setText(entry.username() + " · "
                           + (entry.audience() == null ? "unknown arm" : entry.audience().optionValue())
                           + " · " + entry.server());
            run.setDisable(false);
        } catch (Exception e) {
            caller.setText("The session cache could not be read: " + e.getMessage());
            run.setDisable(true);
        }
    }

    /** Runs off the UI thread, because a bus call blocks and a frozen window tells the operator nothing. */
    private void runStatement() {
        String statement = statementBox.getText().strip();
        if (statement.isEmpty())
            return;
        run.setDisable(true);
        status.setText("Running…");
        new Thread(() -> {
            try {
                Result result = execute(statement);
                Platform.runLater(() -> {
                    show(result);
                    status.setText(result.note);
                    run.setDisable(false);
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    table.getColumns().clear();
                    table.getItems().clear();
                    status.setText("✖ " + e.getMessage());
                    run.setDisable(false);
                });
            }
        }, "kbs-ui-query").start();
    }

    private record Result(String[] headers, java.util.List<String[]> rows, String note) {
    }

    /**
     * The rows on screen, onto the clipboard, as tab-separated text.
     *
     * <h3>The clipboard and not a file, deliberately</h3>
     *
     * <p>This is what replacing DBeaver actually needs: rows in a spreadsheet. A file would be the obvious
     * thing and is the one choice this tool should not make lightly — a CSV of members on a laptop is
     * personal data OUTSIDE the database, where {@code scripts/gdpr-anonymise} never reaches it and an
     * erasure request can never find it. The clipboard holds it until the next copy, leaves nothing
     * behind, and needs no deletion path because there is nothing to delete. Somebody can still paste it
     * into a file, and that is then their act rather than this tool's.
     *
     * <p>Tab-separated rather than comma: it is what a spreadsheet accepts from a paste. The quoting rules
     * are the same ones the terminal's CSV uses — see {@link DelimitedText} for why a value containing the
     * separator matters more than it sounds.
     *
     * <h3>Asking, when the host is not one we recognise</h3>
     *
     * <p>Staging and local copy without a word. Anything else — production today, a second environment
     * tomorrow — asks once, naming the host and the row count, because the moment data leaves the database
     * is the moment worth a pause. The terminal does the same thing with a flag instead of a dialog, since
     * a prompt there would land in the file somebody redirected into.
     */
    private void copyToClipboard() {
        Result result = shown;
        if (result == null || result.rows.isEmpty())
            return;
        List<String[]> selected = new java.util.ArrayList<>(table.getSelectionModel().getSelectedItems());
        List<String[]> rows = selected.isEmpty() ? result.rows : selected;
        String host = hostOfChosenSlot();
        if (!ServerEndpoint.isRecognisedEnvironment(host) && !confirmCopy(rows.size(), host))
            return;
        ClipboardContent content = new ClipboardContent();
        content.putString(DelimitedText.render(result.headers, rows, DelimitedText.TAB));
        Clipboard.getSystemClipboard().setContent(content);
        status.setText("Copied " + rows.size() + " row" + (rows.size() == 1 ? "" : "s")
                       + (selected.isEmpty() ? "" : " (the selection)") + " to the clipboard");
    }

    /** Names the host and the count, because "are you sure?" on its own tells nobody anything. */
    private boolean confirmCopy(int rowCount, String host) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Copy rows from " + ServerEndpoint.hostLabel(host));
        alert.setHeaderText("Copy " + rowCount + " row" + (rowCount == 1 ? "" : "s") + " from "
                            + ServerEndpoint.hostLabel(host) + "?");
        alert.setContentText("This host is neither staging nor local. Anything pasted out of here is"
            + " personal data outside the database: the anonymiser does not reach it and an erasure"
            + " request cannot find it. The clipboard holds it until you copy something else.");
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    /** The server of the slot the picker holds, or null when there is none. */
    private String hostOfChosenSlot() {
        try {
            SessionCache cache = new SessionCache(Path.of("conf"));
            String slot = selectedSlot;
            SessionCache.Entry entry = slot == null
                ? cache.load(System.currentTimeMillis())
                : cache.load(System.currentTimeMillis(), slot);
            return entry == null ? null : entry.server();
        } catch (Exception e) {
            // Unreadable means unrecognised, which means it asks. The safe direction.
            return null;
        }
    }

    /**
     * One statement, through exactly the path the terminal takes: the cached session restored into client
     * state, a connection to that session's own server, and the entity table where the statement allows it.
     */
    private Result execute(String statement) throws Exception {
        SessionCache cache = new SessionCache(Path.of("conf"));
        String slot = selectedSlot;
        SessionCache.Entry entry = slot == null
            ? cache.load(System.currentTimeMillis())
            : cache.load(System.currentTimeMillis(), slot);
        if (entry == null)
            throw new IllegalStateException(slot == null
                ? "No usable cached session. Sign in with scripts/kbs signin."
                : "Slot '" + slot + "' holds no live session any more — pick another, or sign in again.");
        ServerEndpoint endpoint = ServerEndpoint.parse(entry.server());
        if (endpoint == null)
            throw new IllegalStateException("The cached session records no usable server.");
        // Before connecting, because the configuration substitutes BUS_SERVER_* when the bus is created and
        // the bus is created inside connect(). Unset, it would resolve to localhost:80 and refuse itself.
        KbsCliUiVariablesResolver.use(endpoint);
        try (ClientRuntime runtime = ClientRuntime.connect(endpoint, org.kadampabookings.kbs.cli.config.KbsDataSource.ID, TIMEOUT_MILLIS)) {
            CallerSession.restore(entry, TIMEOUT_MILLIS);
            DqlResult result = new DqlRunner(org.kadampabookings.kbs.cli.config.KbsDataSource.ID, TIMEOUT_MILLIS)
                .run(statement, new Object[0]);
            DqlEntityTable.Table entities = DqlEntityTable.of(
                org.kadampabookings.kbs.cli.config.KbsDataSource.ID, statement, result.queryResult());
            if (entities != null)
                return new Result(entities.headers(), java.util.List.of(entities.cells()),
                                  result.rowCount() + " rows, as a client draws them");
            // The same fallback the terminal makes, and said out loud for the same reason: an aggregate is
            // not an entity, and a table quietly drawn the other way answers a question nobody asked.
            int columns = result.columnCount();
            String[] headers = new String[columns];
            for (int c = 0; c < columns; c++)
                headers[c] = result.columnName(c);
            java.util.List<String[]> rows = new java.util.ArrayList<>();
            for (int r = 0; r < result.rowCount(); r++) {
                String[] row = new String[columns];
                for (int c = 0; c < columns; c++)
                    row[c] = String.valueOf(result.value(r, c));
                rows.add(row);
            }
            return new Result(headers, rows, result.rowCount() + " rows, raw result set");
        }
    }

    private void show(Result result) {
        table.getColumns().clear();
        table.getItems().clear();
        List<TableColumn<String[], String>> columns = new java.util.ArrayList<>();
        for (int c = 0; c < result.headers.length; c++) {
            int index = c;
            TableColumn<String[], String> column = new TableColumn<>(result.headers[c]);
            column.setCellValueFactory(features -> new SimpleStringProperty(
                index < features.getValue().length ? features.getValue()[index] : ""));
            column.setPrefWidth(preferredWidth(result.headers[c], result.rows, c));
            columns.add(column);
        }
        // ADDED TOGETHER, not one at a time. A constrained policy runs on every change to the column list,
        // so adding them in a loop stretches the first column to fill the whole table and leaves each
        // later one whatever remains: 'name' took 744px of 836 and 'country.name' got 90, below the 122 it
        // had asked for, with every value truncated to "Unit...". Added in one go the same policy divides
        // the width in the ratio the columns asked for — 614 and 220. Measured both ways.
        table.getColumns().addAll(columns);
        table.getItems().addAll(result.rows);
        shown = result;
        copy.setDisable(result.rows.isEmpty());
    }

    /**
     * How wide a result column asks to be: enough for its widest value, within reason.
     *
     * <h3>Why ask at all, when the policy will resize them anyway</h3>
     *
     * <p>A constrained policy divides the width in proportion to what the columns ASK for, so columns that
     * all ask for the same thing all get the same thing — and a table of centre names beside a table of
     * country names is then half wasted and half truncated. The widths here are the ratio the policy works
     * from; the policy still makes them fill the window exactly.
     *
     * <h3>The cap is the point of the method</h3>
     *
     * <p>Without one, a single long value — a note, an address, a description — asks for the whole window
     * and squeezes every other column to nothing, which is the same failure in the other direction. A
     * column may ask for 340px however long its longest value is, so a wide column stays wide and a very
     * wide one stops growing. 7px per character is near enough for the default font; this decides a ratio,
     * not a layout, and the policy measures what actually fits.
     */
    private static double preferredWidth(String header, List<String[]> rows, int index) {
        int longest = header == null ? 0 : header.length();
        for (String[] row : rows)
            if (index < row.length && row[index] != null)
                longest = Math.max(longest, row[index].length());
        return Math.min(340, Math.max(80, longest * 7 + 24));
    }
}
