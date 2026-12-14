package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import org.kadampabookings.kbs.cli.readscope.HttpRoutes;

import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The HTTP routes panel: the second door, drawn beside the first.
 *
 * <h3>What this is for</h3>
 *
 * <p>The window's other panels ask what a STATEMENT may do, and the endpoints panel asks what the
 * tool may CALL. This one asks neither: it draws a surface this tool cannot knock on, so that the
 * question "who may reach that" has one place to be asked whichever door it is about.
 *
 * <h3>What would otherwise go wrong silently</h3>
 *
 * <p><b>A missing catalogue drawn as an empty table.</b> "This server registers no routes" and "this
 * window is not running in a checkout" are opposite facts and look identical in an empty table. The
 * panel must SAY which, and that is asserted here by running with no catalogue at all — which is how
 * the check harness runs by default, in a temporary directory with no repository above it.
 *
 * <p><b>The red that means nothing.</b> Fourteen rows write and twenty-six have no caller; if either
 * alone were painted red, most of the table would be red and the colour would stop being read. The
 * mark is for the combination — anybody may send it AND it changes stored data — and these checks
 * pin that, because the obvious "simplification" is to paint every write.
 *
 * <p><b>A count line that cannot be accounted for.</b> The filter reads five fields, only four of
 * which are on screen, so the line splits its answer: by path, and elsewhere in the row.
 *
 * <p>The catalogue used here is WRITTEN BY THIS CHECK, in the harness's own working directory. The
 * real one is being rewritten as this is written — ten routes are moving onto the bus or behind
 * minted tickets — so a check that counted its rows would fail on that work landing, which is not
 * what a check about a table is for.
 *
 * @author Claude Code
 */
public class RoutesPanelCheck {

    /** Eight rows, each a shape the panel has to tell apart. */
    private static final String CATALOGUE = String.join("\n",
        "# Prose above the rows, with no tabs in it.",
        "path\tmethods\tmodule\tcaller\tbinding\tkind\tsummary",
        "/health\tGET\thttp-plugin\tinfra\tn/a\tinfra\tWhat the load balancer polls.",
        "/rest/images/upload\tany\timages-plugin\tnone\tnone\twrite\tThe client names the whole key.",
        "/rest/images/delete\tany\timages-plugin\tnone\tnone\twrite\tDeletes the key the client chose.",
        "/rest/videos/status\tGET\tbunny-plugin\tnone\tnone\twrite\tA GET that inserts a Media row.",
        "/rest/videos/library\tGET\tbunny-plugin\tnone\tnone\tread\tResolves the event credentials.",
        "/payment/stripe/live/webhook\tany\tstripe-plugin\tsignature:hmac\tbody+object\twrite\tProves it.",
        "/payment/square/form/:key\tany\tsquare-plugin\tbearer:key\tn/a\tread\tPossession is the guard.",
        "(global)\tany\thttp-plugin\tinfra\tn/a\tinfra\tSessionHandler: it authenticates nobody.",
        "",
        "# And prose underneath.");

    /**
     * REFUSE TO RUN WHERE THERE IS A REAL CATALOGUE TO DESTROY.
     *
     * <p>This check writes and deletes {@code docs/security/http-route-catalogue.tsv} in its working
     * directory, which under the suite is a fresh temporary one. Run by hand from the aggregate root
     * it would delete the real catalogue — a hand-written document, and as this is written one that
     * another session is in the middle of editing. The history panel's check states the same rule
     * about {@code conf/}: a check nobody should have to remember a rule about.
     *
     * <p>Asked ONCE, before anything is written or deleted, because the first thing these checks do is
     * remove a catalogue to prove the panel reports its absence.
     */
    private static void refuseToTrampleARealCatalogue() {
        Path file = Path.of(HttpRoutes.CATALOGUE);
        if (Files.exists(file))
            throw new IllegalStateException(
                file.toAbsolutePath() + " already exists, and this check would delete it. It writes"
                + " its own catalogue in its working directory, so run it from the suite"
                + " (scripts/checks/read-scope-ui/run.sh), which gives each check a temporary one —"
                + " not from the checkout.");
    }

    private static void writeCatalogue() throws Exception {
        Path file = Path.of(HttpRoutes.CATALOGUE);
        Files.createDirectories(file.getParent());
        Files.writeString(file, CATALOGUE);
    }

    private static void removeCatalogue() throws Exception {
        Files.deleteIfExists(Path.of(HttpRoutes.CATALOGUE));
    }

    private static KbsCliUiApplication app;
    private static Stage stage;

    @SuppressWarnings("unchecked")
    private static TableView<HttpRoutes.Route> table() throws Exception {
        return (TableView<HttpRoutes.Route>) field(app, "routeList");
    }

    private static String countLine() throws Exception {
        return ((Label) field(app, "routesCount")).getText();
    }

    private static void filter(String typed) throws Exception {
        ((TextField) field(app, "routeFilter")).setText(typed);
    }

    /** Open the panel the way the rail does, so what is asserted is what a press produces. */
    private static void openRoutes() throws Exception {
        ((ToggleButton) field(app, "routesTool")).fire();
        settle();
    }

    private static List<String> paths() throws Exception {
        return table().getItems().stream().map(HttpRoutes.Route::path).toList();
    }

    private static void settle() {
        for (int i = 0; i < 4; i++)
            stage.getScene().getRoot().snapshot(null, null);
    }

    public static void main(String[] args) {
        WindowCheckSupport.run("RoutesPanelCheck", RoutesPanelCheck::checks);
    }

    private static void checks() throws Exception {
        refuseToTrampleARealCatalogue();
        app = new KbsCliUiApplication();
        stage = new Stage();
        app.start(stage);
        stage.show();
        settle();
        section("With no catalogue above it, the panel says so rather than drawing an empty table");
        removeCatalogue();
        openRoutes();
        check("the rail opened it: " + field(app, "openPanel"),
              "routes".equals(field(app, "openPanel")));
        check("the table is empty", table().getItems().isEmpty());
        String missing = countLine();
        check("and the line is a refusal, not a count: " + clip(missing), missing.startsWith("✖"));
        check("it names the file it looked for", missing.contains(HttpRoutes.CATALOGUE));
        check("and says why a jar would not hold it", missing.contains("not a resource"));

        section("With one, every row is drawn");
        writeCatalogue();
        openRoutes();          // closes it
        openRoutes();          // and opens it again, which is what re-reads
        check("eight rows: " + table().getItems().size(), table().getItems().size() == 8);
        check("including the handler that has no path at all",
              paths().contains("(global)"));
        String counted = countLine();
        check("the line counts them: " + clip(counted), counted.contains("8 routes declared"));
        check("and counts the combination that matters: " + clip(counted),
              counted.contains("3 are reachable by anybody AND change stored data"));

        section("The filter, and a count line that accounts for what it found");
        filter("images");
        check("by path: the two image routes", paths().size() == 2
              && paths().contains("/rest/images/upload"));
        check("and the line splits where the matches came from: " + clip(countLine()),
              countLine().contains("2 by path, 0 elsewhere"));
        filter("bunny-plugin");
        check("by module, which is not on screen: " + paths().size(), paths().size() == 2);
        check("and the line says those did NOT match on the path: " + clip(countLine()),
              countLine().contains("0 by path, 2 elsewhere"));
        filter("write");
        check("by a word in a column: the four writes", paths().size() == 4);
        filter("signature");
        check("by the caller column: the webhook", paths().equals(List.of("/payment/stripe/live/webhook")));
        // A RESULT THE READER CANNOT ACCOUNT FOR is worse than a narrow one -- the rule the endpoints
        // filter arrived at. "polls" is in /health's summary and nowhere else; if it found that row,
        // somebody would be looking at a match with no visible cause, on a table whose summaries run
        // to paragraphs.
        filter("polls");
        check("a word that is only in a summary finds nothing: " + paths().size(), paths().isEmpty());
        filter("");
        check("cleared, all eight are back", paths().size() == 8);

        section("Open writes only: the combination, not either half");
        CheckBox only = (CheckBox) field(app, "routesOpenOnly");
        only.setSelected(true);
        check("three rows", paths().size() == 3);
        check("the signed webhook is NOT one, though it writes",
              !paths().contains("/payment/stripe/live/webhook"));
        check("nor is the open READ, which is a different finding",
              !paths().contains("/rest/videos/library"));
        check("and a GET is one when the GET writes",
              paths().contains("/rest/videos/status"));
        only.setSelected(false);

        section("The colour is spent on that combination and nowhere else");
        settle();
        check("an unauthenticated write is marked", Theme.badMark().equals(callerInk("/rest/images/upload")));
        check("an unauthenticated read is quietened, not marked",
              Theme.mutedMark().equals(callerInk("/rest/videos/library")));
        check("a caller that proves itself is plain",
              Theme.plain().equals(callerInk("/payment/stripe/live/webhook")));
        check("and so is the infrastructure", Theme.plain().equals(callerInk("(global)")));

        section("The drill-down says the columns in words");
        select("/rest/images/upload");
        String said = detail();
        check("the caller, loudly: " + clip(said), said.contains("NOBODY"));
        check("the binding, which is not the same as having none to make",
              said.contains("NOTHING") && !said.contains("nothing to tie"));
        check("what a call changes", said.contains("WRITES"));
        check("and the catalogue's own note", said.contains("names the whole key"));
        select("/health");
        said = detail();
        check("a route with nothing to tie says that instead", said.contains("nothing to tie"));
        check("and is not called a write", !said.contains("WRITES"));
        select("/payment/square/form/:key");
        said = detail();
        check("a bearer names what holding it buys: " + clip(said), said.contains("whoever holds key"));
        check("and it is not called unguarded, because possession IS the guard",
              !said.contains("NOBODY"));

        // THE HARNESS'S OWN WORKING DIRECTORY is a temporary one, but a catalogue left behind
        // would be found by anything else run from it afterwards.
        removeCatalogue();
    }

    private static String clip(String said) {
        return said.length() > 90 ? said.substring(0, 90) + "…" : said;
    }

    private static void select(String path) throws Exception {
        for (HttpRoutes.Route route : table().getItems())
            if (route.path().equals(path)) {
                table().getSelectionModel().select(route);
                return;
            }
        throw new IllegalStateException("no such row: " + path);
    }

    /** Everything the drill-down is saying, as one string. */
    private static String detail() throws Exception {
        javafx.scene.layout.VBox box =
            (javafx.scene.layout.VBox) field(app, "routeDetail");
        StringBuilder said = new StringBuilder();
        for (javafx.scene.Node node : box.getChildren()) {
            if (node instanceof Label label)
                said.append(label.getText()).append('\n');
            else if (node instanceof TextFlow flow)
                for (javafx.scene.Node part : flow.getChildren())
                    if (part instanceof Text text)
                        said.append(text.getText());
            said.append('\n');
        }
        return said.toString();
    }

    /**
     * The ink the Caller cell of one row is drawn in.
     *
     * <p>Read off the RENDERED cell rather than from the function behind it: what is being checked is
     * that an operator looking at the table sees the mark, and a colour decided correctly and then
     * not applied looks exactly like no colour at all.
     */
    private static Color callerInk(String path) throws Exception {
        TableView<HttpRoutes.Route> list = table();
        for (javafx.scene.Node node : list.lookupAll(".table-row-cell")) {
            if (!(node instanceof TableRow<?> row) || row.getItem() == null)
                continue;
            if (!path.equals(((HttpRoutes.Route) row.getItem()).path()))
                continue;
            for (javafx.scene.Node inside : row.lookupAll(".table-cell"))
                if (inside instanceof TableCell<?, ?> cell
                    && cell.getTableColumn() != null
                    && "Caller".equals(cell.getTableColumn().getText()))
                    return (Color) cell.getTextFill();
        }
        throw new IllegalStateException("no rendered Caller cell for " + path);
    }
}
