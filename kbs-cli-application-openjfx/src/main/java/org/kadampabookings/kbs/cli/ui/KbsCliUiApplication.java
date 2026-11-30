package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import dev.webfx.stack.db.query.cli.DqlRunner;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.nio.file.Path;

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
 * <p>Runs a statement as the current slot and shows the table a UI client would draw — the select clause's
 * own columns, through {@link DqlEntityTable}, with the raw result set as the fallback for anything that
 * is not entity-shaped. No schema browser yet (the domain model is already in this process, so that costs
 * no connection when it comes), no export (which needs deciding rather than adding), and no writes, ever:
 * sessions here are read-only by construction and schema changes have a path already.
 *
 * @author Claude Code
 */
public final class KbsCliUiApplication extends Application {

    private static final long TIMEOUT_MILLIS = 30_000;

    private final TextArea statementBox = new TextArea("select name,country.name from Organization order by name limit 20");
    private final TableView<String[]> table = new TableView<>();
    private final Label caller = new Label();
    private final Label status = new Label();
    private final Button run = new Button("Run");

    @Override
    public void start(Stage stage) {
        caller.setStyle("-fx-font-weight: bold");
        statementBox.setPrefRowCount(4);
        table.setPlaceholder(new Label("Nothing run yet."));
        run.setOnAction(e -> runStatement());
        // Ctrl/Cmd+Enter, because a developer tool that makes you reach for the mouse to run a query is a
        // developer tool people stop using.
        statementBox.setOnKeyPressed(event -> {
            if (event.isShortcutDown() && event.getCode().getName().equals("Enter"))
                runStatement();
        });

        VBox top = new VBox(6, caller, statementBox, new HBox(8, run, status));
        top.setPadding(new Insets(10));
        BorderPane root = new BorderPane(table);
        root.setTop(top);
        showCaller();

        stage.setTitle("KBS read-scope client");
        stage.setScene(new Scene(root, 900, 600));
        stage.show();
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
            SessionCache.Entry entry = cache.load(System.currentTimeMillis());
            if (entry == null) {
                caller.setText("No session — sign in with: scripts/kbs signin");
                run.setDisable(true);
                return;
            }
            caller.setText(cache.currentSlot() + " · " + entry.username() + " · "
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
     * One statement, through exactly the path the terminal takes: the cached session restored into client
     * state, a connection to that session's own server, and the entity table where the statement allows it.
     */
    private Result execute(String statement) throws Exception {
        SessionCache cache = new SessionCache(Path.of("conf"));
        SessionCache.Entry entry = cache.load(System.currentTimeMillis());
        if (entry == null)
            throw new IllegalStateException("No usable cached session. Sign in with scripts/kbs signin.");
        ServerEndpoint endpoint = ServerEndpoint.parse(entry.server());
        if (endpoint == null)
            throw new IllegalStateException("The cached session records no usable server.");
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
        for (int c = 0; c < result.headers.length; c++) {
            int index = c;
            TableColumn<String[], String> column = new TableColumn<>(result.headers[c]);
            column.setCellValueFactory(features -> new SimpleStringProperty(
                index < features.getValue().length ? features.getValue()[index] : ""));
            table.getColumns().add(column);
        }
        table.getItems().addAll(result.rows);
    }
}
