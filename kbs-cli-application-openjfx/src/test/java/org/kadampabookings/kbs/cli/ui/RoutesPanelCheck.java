package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import org.kadampabookings.kbs.cli.readscope.HttpRouteDiff;
import org.kadampabookings.kbs.cli.readscope.HttpRoutes;

import javafx.stage.Stage;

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
 * build dropped its catalogue" are opposite facts and look identical in an empty table. The panel must
 * SAY which. Until 2026-12-14 that was asserted by deleting the file the panel read; the catalogue is a
 * resource of kbs-cli-application now, so it cannot be taken away from a running JVM and the refusal is
 * asserted on the panel's own problem state instead.
 *
 * <p><b>The red that means nothing.</b> Fourteen rows write and twenty-six have no caller; if either
 * alone were painted red, most of the table would be red and the colour would stop being read. The
 * mark is for the combination — anybody may send it AND it changes stored data — and these checks
 * pin that, because the obvious "simplification" is to paint every write.
 *
 * <p><b>A count line that cannot be accounted for.</b> The filter reads five fields, only four of
 * which are on screen, so the line splits its answer: by path, and elsewhere in the row.
 *
 * <h3>Why two catalogues, and which half each one checks</h3>
 *
 * <p><b>Reading</b> is checked against the REAL bundled catalogue, through the rail, because that is
 * now a deterministic thing to check: the rows ship with the tool. Nothing there is hard-coded — the
 * counts are taken from {@link HttpRoutes#catalogue()} and compared with what the table drew, so the
 * ten video routes being deleted a release from now moves both sides together.
 *
 * <p><b>Rendering</b> — the colours, the count line's split, the open-only toggle, the drill-down —
 * is checked against eight rows FABRICATED here and installed into the panel, because those
 * assertions are about shapes a table must tell apart, and shapes the live file is in the middle of
 * losing. A check that read its colour cases out of a file somebody else is editing fails on their
 * work, not on a bug.
 *
 * <p>This check no longer writes or deletes any file. The version that did had to be stopped from
 * destroying the real catalogue when run by hand from the checkout, which was a guard around a hazard
 * rather than the absence of one.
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

    /** Put the fabricated rows in front of the panel, as though they had been read. */
    private static void install(String catalogue) throws Exception {
        WindowCheckSupport.set(app, "routes", HttpRoutes.parse(catalogue));
        WindowCheckSupport.set(app, "routesProblem", null);
        WindowCheckSupport.call(app, "showRouteList");
        settle();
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
        app = new KbsCliUiApplication();
        stage = new Stage();
        app.start(stage);
        stage.show();
        settle();

        section("The catalogue the tool was built with is what the rail opens on");
        openRoutes();
        check("the rail opened it: " + field(app, "openPanel"),
              "routes".equals(field(app, "openPanel")));
        List<HttpRoutes.Route> bundled = HttpRoutes.catalogue();
        // NOTHING HERE IS A LITERAL. Ten video routes are to be deleted a release from now; both
        // sides of each of these comes from the same catalogue, so that lands without touching this.
        check("every bundled row is drawn: " + table().getItems().size() + " of " + bundled.size(),
              table().getItems().size() == bundled.size() && !bundled.isEmpty());
        check("including the handlers that have no path at all", paths().contains("(global)"));
        // A PATH IS NOT A KEY. /rest/audio/upload is registered twice -- the guard that spends the
        // upload ticket before the body is read, and the handler that takes it -- and four paths in
        // the live file are on more than one row. A table that deduped would show a surface smaller
        // than the one that exists.
        long distinct = paths().stream().distinct().count();
        check("and a path registered twice is two rows: " + paths().size() + " rows, "
              + distinct + " paths", distinct < paths().size());
        String counted = countLine();
        check("the line counts what the catalogue holds: " + clip(counted),
              counted.contains(bundled.size() + " routes declared"));
        long open = bundled.stream().filter(HttpRoutes.Route::openWrite).count();
        check("and the combination that matters, from the same rows: " + open,
              counted.contains(open + " are reachable by anybody AND change stored data"));

        section("It says where the rows came from, including the part that is a liability");
        check("that they came from the build, not from a server: " + clip(counted),
              counted.contains("built into this tool") && counted.contains("not from a server"));
        // THE ONE THING A BUNDLED COPY CANNOT PROMISE is that it is today's file. A reader who
        // assumed it was would be wrong in exactly the case that matters -- a catalogue edited this
        // morning -- so the window says so rather than leaving them to find out.
        String tip = tooltip();
        check("that this copy ages with the build: " + clip(tip), tip.contains("as old as this build"));
        check("and where to edit it, which is no longer where it is read",
              tip.contains(HttpRoutes.SOURCE));

        section("Eight fabricated rows, each a shape the panel has to tell apart");
        install(CATALOGUE);
        check("eight rows: " + table().getItems().size(), table().getItems().size() == 8);
        check("including the handler that has no path at all", paths().contains("(global)"));
        counted = countLine();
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

        section("With a catalogue it could not load, it says so rather than drawing an empty table");
        // THE BRANCH, NOT THE CAUSE. A resource cannot be taken off a running JVM's classpath, so
        // what is asserted is what the panel does when the read failed: the refusal reaches the
        // screen instead of an empty table that reads as "this server registers nothing".
        WindowCheckSupport.set(app, "routes", List.of());
        WindowCheckSupport.set(app, "routesProblem",
            HttpRoutes.CATALOGUE + " is not on the classpath beside org.example.Whatever.");
        WindowCheckSupport.call(app, "showRouteList");
        settle();
        check("the table is empty", table().getItems().isEmpty());
        String missing = countLine();
        check("and the line is a refusal, not a count: " + clip(missing), missing.startsWith("✖"));
        check("which names the catalogue it has not got", missing.contains(HttpRoutes.CATALOGUE));
        check("and does not claim a count of zero routes", !missing.contains("0 routes declared"));
        // THE FAILURE THAT WOULD HAVE BEEN SILENT. getMessage() is null on plenty of exceptions, and a
        // null problem is indistinguishable from no problem: the panel would caption an empty table
        // "0 routes declared" and look like a server that registers nothing.
        check("an exception with no message still produces a refusal that says something",
              !((String) WindowCheckSupport.call(app, "problemWords", new RuntimeException()))
                   .isBlank());
        check("and one that has something to say is quoted rather than described",
              "the resource is not there".equals(
                  WindowCheckSupport.call(app, "problemWords",
                                          new IllegalStateException("the resource is not there"))));

        section("Compared with a server that registers something else");
        // The fabricated rows again, and a live table that disagrees with them twice: one declared
        // route the server does not register, and one the server serves that no row names.
        install(CATALOGUE);
        List<HttpRoutes.Route> declared = HttpRoutes.parse(CATALOGUE);
        List<Object> liveTable = new java.util.ArrayList<>();
        for (HttpRoutes.Route route : declared)
            if (!"/rest/images/delete".equals(route.path()))
                liveTable.add(liveRow(route.path()));
        liveTable.add(liveRow("/rest/secret/backdoor"));
        WindowCheckSupport.call(app, "showRouteDiff",
                                HttpRouteDiff.compare(liveTable, declared), "super");
        settle();
        String verdict = diffText();
        // THE RED VERDICT IS THE RESULT STATUS'S, as it is for every other run in this window. The bar
        // reddens itself off the mark the message starts with, and it follows the tab, so the verdict
        // travels with the findings rather than staying behind in a panel that is not holding them.
        check("the verdict is on the result status: " + clip(statusText()),
              statusText().startsWith("✖ 2 disagreement(s)"));
        check("and it carries the counts, so 'disagrees' cannot mean 'compared nothing'",
              statusText().contains("name(s) live"));
        check("the panel does not shout the same thing a foot away",
              !verdict.startsWith("✖"));
        check("what the panel says is where the findings went, beside the rows it marked",
              verdict.contains("result tab"));
        check("and who it was compared as", verdict.contains("super"));
        // THE PANEL IS A SIDE COLUMN. Two findings are five wrapped lines in it and twenty would be
        // fifty; an earlier version put them here and cut the second one off mid-word.
        check("the findings themselves are NOT crammed into the panel",
              !verdict.contains("the server registers it and no catalogue row names it"));

        section("The findings land in a result tab, as every other run's verdicts do");
        List<String[]> landed = resultRows();
        check("two rows, one per finding", landed.size() == 2);
        check("each is marked, so the column is coloured as a problem",
              landed.stream().allMatch(row -> row[0].startsWith("✖")));
        check("the route the server serves and no row declares is one of them",
              landed.stream().anyMatch(row -> "/rest/secret/backdoor".equals(row[1])));
        check("the row the server does not register is the other",
              landed.stream().anyMatch(row -> "/rest/images/delete".equals(row[1])));
        // A COUNT OF ZERO IS WRITTEN. "Live 0" is the finding for a declared-but-unregistered route,
        // and a blank cell there reads as something nobody measured.
        check("a route the server does not register says live 0, rather than leaving it blank",
              landed.stream().anyMatch(row -> "/rest/images/delete".equals(row[1])
                                              && "0".equals(row[2])));
        check("the tab's statement says what was compared and against what",
              statementOf().contains(HttpRoutes.CATALOGUE));
        check("and that nothing was sent at the routes it names",
              statementOf().contains("Nothing was sent"));
        check("and who asked", statementOf().contains("super"));
        // THE ROW THAT CANNOT BE MARKED IS THE DANGEROUS ONE: an undeclared route has no row in the
        // catalogue table to colour, so the grid is the only place it can be seen at all.
        check("the undeclared route is not in the catalogue table",
              !paths().contains("/rest/secret/backdoor"));

        section("The table marks the row it can, in the column the disagreement is about");
        check("the row the server does not register is marked",
              Theme.badMark().equals(ink("Route", "/rest/images/delete")));
        check("a row the server agreed exists is not marked",
              Theme.plain().equals(ink("Route", "/health")));
        // The other columns keep judging what they judged: an open write is still an open write.
        check("the open-write mark is untouched by the comparison",
              Theme.badMark().equals(callerInk("/rest/images/upload")));
        check("the disagreement is first in that row's tooltip, before the summary it contradicts",
              rowTooltip("/rest/images/delete").startsWith("✖ the catalogue describes it as deployed"));

        section("A comparison that could have gone stale is dropped, not left to be read as current");
        WindowCheckSupport.call(app, "forgetRouteDiff", "The caller changed.");
        settle();
        check("the words say why: " + clip(diffText()), "The caller changed.".equals(diffText()));
        check("and the mark goes with them", Theme.plain().equals(ink("Route", "/rest/images/delete")));
        check("so does the tooltip's correction",
              !rowTooltip("/rest/images/delete").startsWith("✖"));

        section("And when the two agree it says so, rather than saying nothing");
        List<Object> matching = new java.util.ArrayList<>();
        for (HttpRoutes.Route route : declared)
            matching.add(liveRow(route.path()));
        int tabsBefore = tabCount();
        WindowCheckSupport.call(app, "showRouteDiff",
                                HttpRouteDiff.compare(matching, declared), "super");
        settle();
        // AND THE GREEN STAYS IN THE PANEL, because an agreement opens no tab and so has no status bar
        // of its own to go to. The asymmetry is the point: each verdict is in the only place it has.
        check("it says they agree: " + clip(diffText()), diffText().startsWith("✓ the live router"));
        check("and opens no further tab", tabCount() == tabsBefore);
        // THE COUNT ALONE WOULD NOT CATCH IT, which a mutation proved: targetView REUSES the tab in
        // front unless it is pinned, so landing an agreement would fill the existing tab rather than
        // add one and the count would not move. What it would do is replace two findings with an
        // empty grid -- a result to close, where a moment ago there was one to read. So the rows are
        // what this asserts.
        check("and does not replace the findings already in the tab with an empty grid",
              resultRows().size() == 2);
        check("nor does it send the reader looking for one", !diffText().contains("result tab"));
        check("it says how many were compared, so 'agreed' cannot mean 'compared nothing'",
              diffText().contains("name(s) live"));
        check("nothing is marked", Theme.plain().equals(ink("Route", "/rest/images/delete")));
    }

    /**
     * One row of a live route table, named the way the server names it.
     *
     * <p>{@code (global)} goes back to a row carrying NEITHER a path nor a regex, which is what the
     * catalogue's notation stands for and what a Vert.x {@code route()} actually is. Writing it
     * through as a literal path would make the check agree with a bug that spelled it that way.
     */
    private static java.util.Map<String, Object> liveRow(String name) {
        java.util.Map<String, Object> row = new java.util.HashMap<>();
        if ("(global)".equals(name))
            row.put("shape", "all");
        else if (name.startsWith("(regex ")) {
            row.put("regex", name.substring(7, name.length() - 1));
            row.put("shape", "regex");
        } else {
            row.put("path", name);
            row.put("shape", "exact");
        }
        return row;
    }

    @SuppressWarnings("unchecked")
    private static List<String[]> resultRows() throws Exception {
        javafx.scene.control.TabPane tabs =
            (javafx.scene.control.TabPane) field(app, "results");
        Object view = tabs.getSelectionModel().getSelectedItem().getUserData();
        TableView<String[]> grid = (TableView<String[]>) WindowCheckSupport.field(view, "table");
        return List.copyOf(grid.getItems());
    }

    private static String statementOf() throws Exception {
        javafx.scene.control.TabPane tabs =
            (javafx.scene.control.TabPane) field(app, "results");
        Object view = tabs.getSelectionModel().getSelectedItem().getUserData();
        return String.valueOf(WindowCheckSupport.field(view, "statement"));
    }

    private static int tabCount() throws Exception {
        return ((javafx.scene.control.TabPane) field(app, "results")).getTabs().size();
    }

    private static String statusText() throws Exception {
        return ((Label) field(app, "status")).getText();
    }

    private static String diffText() throws Exception {
        return ((Label) field(app, "routesDiff")).getText();
    }

    private static String rowTooltip(String path) throws Exception {
        for (javafx.scene.Node node : table().lookupAll(".table-row-cell"))
            if (node instanceof TableRow<?> row && row.getItem() != null
                && path.equals(((HttpRoutes.Route) row.getItem()).path()))
                return row.getTooltip() == null ? "" : row.getTooltip().getText();
        throw new IllegalStateException("no rendered row for " + path);
    }

    /** What the count line says when hovered: where to edit, and that this copy ages. */
    private static String tooltip() throws Exception {
        Tooltip tip = ((Label) field(app, "routesCount")).getTooltip();
        return tip == null ? "" : tip.getText();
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
        return ink("Caller", path);
    }

    /** The ink of a named column's cell in a named row, read off what was actually drawn. */
    private static Color ink(String column, String path) throws Exception {
        TableView<HttpRoutes.Route> list = table();
        for (javafx.scene.Node node : list.lookupAll(".table-row-cell")) {
            if (!(node instanceof TableRow<?> row) || row.getItem() == null)
                continue;
            if (!path.equals(((HttpRoutes.Route) row.getItem()).path()))
                continue;
            for (javafx.scene.Node inside : row.lookupAll(".table-cell"))
                if (inside instanceof TableCell<?, ?> cell
                    && cell.getTableColumn() != null
                    && column.equals(cell.getTableColumn().getText()))
                    return (Color) cell.getTextFill();
        }
        throw new IllegalStateException("no rendered " + column + " cell for " + path);
    }
}
