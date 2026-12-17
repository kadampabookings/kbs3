package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.Region;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.VBox;
import org.kadampabookings.kbs.cli.config.ServerEnvironment;
import org.kadampabookings.kbs.cli.config.StatementHistory;

import java.lang.reflect.Method;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The History panel: that it is in the rail, that it shows what the file holds, and that the two
 * buttons which touch the pad cannot damage what is in it.
 *
 * <h3>What is worth asserting here</h3>
 *
 * <p>Not that a list renders. Three behaviours, each of which would be a real fault and none of which
 * looks wrong on screen:
 *
 * <ul>
 *   <li><b>Append must append.</b> The pad is the operator's working text, and a panel that replaced
 *       it would destroy unsaved work to save a paste.</li>
 *   <li><b>Rerun must ASK across servers.</b> One process still talks to one server, and running the
 *       same text against a different database while calling it a repeat is the exact failure this
 *       panel would otherwise add to a tool whose whole purpose is comparing what callers may read.
 *       What changed in December 2026 is the answer to it: the window states the differences and lets
 *       the operator decide, rather than refusing a thing people legitimately want -- rehearsing on
 *       staging what will run on production, and replaying on staging what production ran.
 *       RerunElsewhereCheck covers what it says; this covers that it is asked at all.</li>
 *   <li><b>The panel must read the FILE.</b> A list fed only by this window's own runs would disagree
 *       with a second window of the same tool, silently.</li>
 * </ul>
 *
 * @author Claude Code
 */
public class HistoryPanelCheck {

    /** WCAG relative luminance of a #rrggbb string, so "can it be seen" is a number. */
    private static double luminance(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16) / 255.0;
            c[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    private static double contrast(String one, String other) {
        double a = luminance(one), b = luminance(other);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static String round(double value) {
        return String.valueOf(Math.round(value * 100) / 100.0) + ":1";
    }

    /** The rail's tools, split where the dividers cut it, named by their field. */
    private static List<List<String>> groupsOf(VBox rail, KbsCliUiApplication app) throws Exception {
        List<List<String>> groups = new java.util.ArrayList<>();
        List<String> group = new java.util.ArrayList<>();
        for (javafx.scene.Node node : rail.getChildren()) {
            if (node instanceof ToggleButton tool) {
                group.add(nameOf(tool, app));
            } else if (!group.isEmpty()) {
                groups.add(List.copyOf(group));
                group.clear();
            }
        }
        if (!group.isEmpty())
            groups.add(List.copyOf(group));
        return groups;
    }

    /** Which field a rail button is, so a failure names the tool rather than a position. */
    private static String nameOf(ToggleButton tool, KbsCliUiApplication app) throws Exception {
        for (java.lang.reflect.Field field : KbsCliUiApplication.class.getDeclaredFields()) {
            if (!ToggleButton.class.equals(field.getType()))
                continue;
            field.setAccessible(true);
            if (field.get(app) == tool)
                return field.getName();
        }
        return "an unnamed button";
    }

    private static int total(List<List<String>> groups) {
        return groups.stream().mapToInt(List::size).sum();
    }

    public static void main(String[] args) {
        WindowCheckSupport.run("HistoryPanelCheck", HistoryPanelCheck::checks);
    }

    /** Every tab's word and number, in the order they are drawn. */
    private static List<String> tabTexts(javafx.scene.control.TabPane tabs) {
        return tabs.getTabs().stream()
            .map(tab -> tab.getGraphic() instanceof Label word ? word.getText() : tab.getText())
            .toList();
    }

    /** The word on the tab a panel is showing. */
    private static String selectedTabText(javafx.scene.control.TabPane tabs) {
        javafx.scene.control.Tab tab = tabs.getSelectionModel().getSelectedItem();
        return tab == null ? "" : tab.getGraphic() instanceof Label word ? word.getText() : tab.getText();
    }

    /** The style a tab's word is painted with, for an assertion about its colour. */
    private static String tabStyle(javafx.scene.control.TabPane tabs, String environment) {
        for (javafx.scene.control.Tab tab : tabs.getTabs())
            if (("env-" + environment).equals(tab.getId()) && tab.getGraphic() instanceof Label word)
                return word.getStyle();
        return "";
    }

    /** Every Label under one node, for an assertion about what a row does and does not show. */
    private static List<Label> labelsUnder(javafx.scene.Node node) {
        List<Label> found = new java.util.ArrayList<>();
        if (node instanceof Label label)
            found.add(label);
        if (node instanceof javafx.scene.Parent parent)
            for (javafx.scene.Node child : parent.getChildrenUnmodifiable())
                found.addAll(labelsUnder(child));
        return found;
    }

    /** Picks one panel's server tab, as an operator clicking it would -- which refreshes the list. */
    private static void pickServerTab(Object app, String field, String environment) throws Exception {
        javafx.scene.control.TabPane tabs =
            (javafx.scene.control.TabPane) WindowCheckSupport.field(app, field);
        for (javafx.scene.control.Tab tab : tabs.getTabs())
            if (("env-" + environment).equals(tab.getId()))
                tabs.getSelectionModel().select(tab);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();

        section("It is a tool of the window, like the other four");
        Method buildBar = KbsCliUiApplication.class.getDeclaredMethod("buildToolBar");
        buildBar.setAccessible(true);
        javafx.scene.Node bar = (javafx.scene.Node) buildBar.invoke(app);
        VBox rail = (VBox) ((javafx.scene.layout.HBox) bar).getChildren().get(0);
        ToggleButton history = (ToggleButton) WindowCheckSupport.field(app, "historyTool");
        ToggleButton saved = (ToggleButton) WindowCheckSupport.field(app, "savedTool");
        // THE RAIL IS GROUPED, NOT MERELY ORDERED, since 2026-12-14. Three groups divided by two
        // hairlines: what is wanted every day, then the two surfaces a caller can reach, then the
        // security testing somebody sits down to do. The grouping is a promise to a reader, so it is
        // asserted as groups -- a tool that drifts into the wrong one is a worse fault than a tool in
        // the wrong position was, because the divider says the neighbours have something in common.
        //
        // ASKED AS GROUPS, NOT AS INDEXES. This check named positions 4 and 5 until the HTTP routes
        // tool was added above History, which moved both and failed three assertions about a panel
        // that had not changed.
        List<List<String>> groups = groupsOf(rail, app);
        check("the rail is cut into three groups: " + groups.size(), groups.size() == 3);
        check("every tool is in one of them and none was left out: " + total(groups),
              total(groups) == 8);
        check("day to day first -- Domain, History, Favourites, Settings: " + groups.get(0),
              groups.get(0).equals(List.of("domainTool", "historyTool", "savedTool", "settingsTool")));
        check("then the two surfaces a caller can reach: " + groups.get(1),
              groups.get(1).equals(List.of("endpointsTool", "routesTool")));
        check("then the security testing: " + groups.get(2),
              groups.get(2).equals(List.of("sweepTool", "probesTool")));
        int historyAt = rail.getChildren().indexOf(history);
        int savedAt = rail.getChildren().indexOf(saved);
        check("and Favourites sits beside History, being the same rows kept on purpose",
              savedAt == historyAt + 1);
        // A DIVIDER NOBODY CAN SEE is three groups presented as one list, so it is not enough that the
        // nodes are there: they have to be painted, and repainted when the theme flips.
        for (javafx.scene.Node line : rail.getChildren())
            if (!(line instanceof ToggleButton))
                check("each divider is painted in the theme's divider shade",
                      line.getStyle() != null && line.getStyle().contains("-fx-background-color"));
        section("A divider is only a grouping if it can be seen, in either theme");
        // MEASURED, NOT EYEBALLED. The rail's rule was Theme.hairline() until 2026-12-14, and in the
        // dark that is #282828 on a #313335 bar: 1.16:1, which is nearly nothing. It had never shown
        // before because every other rule in this window has a DIFFERENT surface on its far side --
        // this is the first one with the tool bar on both.
        //
        // The threshold is 1.25:1, just under the light theme's own long-standing 1.29:1, because that
        // is the one value here known to read. It is a floor, not a target: the dark value chosen is
        // 1.51:1.
        boolean wasDark = Theme.DARK.get();
        try {
            Theme.DARK.set(false);
            double light = contrast(Theme.railDivider(), Theme.toolBarBackground());
            check("light: the rule stands off the bar it crosses: " + round(light), light >= 1.25);
            check("and it is darker than the bar, which is the way round that reads there",
                  luminance(Theme.railDivider()) < luminance(Theme.toolBarBackground()));
            Theme.DARK.set(true);
            double dark = contrast(Theme.railDivider(), Theme.toolBarBackground());
            check("dark: it stands off it too: " + round(dark), dark >= 1.25);
            check("and there it is LIGHTER than the bar, which is the way round that reads in the dark",
                  luminance(Theme.railDivider()) > luminance(Theme.toolBarBackground()));
        } finally {
            // PUT THE THEME BACK whatever happened above: every check after this one runs in the window
            // this one was handed, and a theme left flipped is a failure reported against the next check.
            Theme.DARK.set(wasDark);
        }

        check("and it carries a glyph of its own",
              history.getGraphic() != null
              && !WindowCheckSupport.svgOf(history.getGraphic())
                   .equals(WindowCheckSupport.svgOf(
                       ((ToggleButton) WindowCheckSupport.field(app, "sweepTool")).getGraphic())));
        Method titleOf = KbsCliUiApplication.class.getDeclaredMethod("titleOfPanel", String.class);
        titleOf.setAccessible(true);
        check("the panel is titled History", "History".equals(titleOf.invoke(app, "history")));

        section("It shows what the FILE holds, not what this window happens to remember");
        // ITS OWN DIRECTORY, not conf/ beside wherever this was started. The suite runs each check in
        // a temp working directory, so Path.of("conf") is already harmless there -- but this check
        // calls clear(), and a check that deletes the operator's real history when somebody runs it by
        // hand from the repository root is a check nobody should have to remember a rule about.
        //
        // BEFORE the panels are built, not after: each panel captures its store when it is built, so
        // a redirection that came later would leave the window reading the real files while this
        // check wrote to a temp one -- and every assertion below would be about the wrong file.
        java.nio.file.Path temp = java.nio.file.Files.createTempDirectory("history-panel-check");
        StatementHistory store = new StatementHistory(temp);
        StatementHistory kept = new StatementHistory(temp, "saved-statements.tsv");
        WindowCheckSupport.set(app, "statementHistory", store);
        WindowCheckSupport.set(app, "savedStatements", kept);
        store.clear();
        kept.clear();

        Method build = KbsCliUiApplication.class.getDeclaredMethod("buildStatementPanels");
        build.setAccessible(true);
        build.invoke(app);
        check("both panels are built", WindowCheckSupport.field(app, "historyPanel") != null
              && WindowCheckSupport.field(app, "savedPanel") != null);
        // Written straight to the store, as another window of this tool would.
        store.record(new StatementHistory.Entry(1L, "wss://staging.kadampabookings.org:443", "bo",
            "someone@example.invalid", "", "select count(1) from Person", List.of("7")), 100);
        Method refresh = KbsCliUiApplication.class.getDeclaredMethod("refreshHistory");
        refresh.setAccessible(true);
        Method refreshSaved = KbsCliUiApplication.class.getDeclaredMethod("refreshSaved");
        refreshSaved.setAccessible(true);
        refresh.invoke(app);
        @SuppressWarnings("unchecked")
        ListView<StatementHistory.Entry> list =
            (ListView<StatementHistory.Entry>) WindowCheckSupport.field(app, "historyList");
        check("the row written outside this window is shown", list.getItems().size() == 1);
        check("with the values it was run with",
              list.getItems().get(0).parameters().equals(List.of("7")));

        section("Append APPENDS -- the pad is the operator's, not the panel's");
        DqlEditor pad = (DqlEditor) WindowCheckSupport.field(app, "statementBox");
        pad.setText("select 1 from Person");
        Method append = KbsCliUiApplication.class
            .getDeclaredMethod("appendToPad", StatementHistory.Entry.class);
        append.setAccessible(true);
        append.invoke(app, list.getItems().get(0));
        check("what was already in the pad is still there",
              pad.getText().startsWith("select 1 from Person"));
        check("and the remembered statement is after it",
              pad.getText().endsWith("select count(1) from Person"));
        check("separated by a blank line, which is what the pad reads as a break",
              pad.getText().contains("\n\n"));
        pad.setText("");
        append.invoke(app, list.getItems().get(0));
        check("an empty pad gets the statement and no leading blank line",
              pad.getText().equals("select count(1) from Person"));

        section("Rerun ASKS across servers, rather than repeating it somewhere else unasked");
        javafx.scene.control.ComboBox<?> serverBox =
            (javafx.scene.control.ComboBox<?>) WindowCheckSupport.field(app, "serverBox");
        serverBox.getEditor().setText("wss://kadampabookings.org:443");
        Label status = (Label) WindowCheckSupport.field(app, "status");
        status.setText("");
        Method rerun = KbsCliUiApplication.class
            .getDeclaredMethod("rerunFromHistory", StatementHistory.Entry.class, boolean.class);
        rerun.setAccessible(true);
        // THE DANGEROUS DIRECTION: the row ran on staging and this window is on production. Only the
        // refusing answer is driven here - this window is pointed at production, and a check must not
        // be one approval away from sending anything there.
        java.util.concurrent.atomic.AtomicReference<String> asked = new java.util.concurrent.atomic.AtomicReference<>();
        app.elsewhereApproval = (entry, mine) -> { asked.set(entry.server() + " -> " + mine); return false; };
        status.setText("untouched");
        rerun.invoke(app, list.getItems().get(0), false);
        check("it asks rather than refusing: " + asked.get(), asked.get() != null);
        check("and the question names BOTH servers, so it can be answered",
              asked.get().contains("staging.kadampabookings.org")
              && asked.get().contains("wss://kadampabookings.org:443"));
        check("answered no, nothing ran and nothing was said", "untouched".equals(status.getText()));

        section("A theme flip reaches this panel too");
        // The failure this file already records once: a style string is baked in when a label is
        // built, so a note written in the light theme keeps #555555 on a dark panel -- 1.42:1, which
        // is unreadable. The list's cells have the same disease, and its rows carry the environment
        // colours, so a stale one says the wrong thing rather than merely looking faded.
        Theme.DARK.set(false);
        refresh.invoke(app);
        Label note = (Label) WindowCheckSupport.field(app, "historyNote");
        String light = note.getStyle();
        // restyleMutedLabels and not restyleChrome, which wants the whole window built -- it paints
        // the result bar, and there isn't one here. restyleChrome calls this unconditionally, so what
        // is being asserted is the same thing one step in: that this note is on the list at all.
        Method restyle = KbsCliUiApplication.class.getDeclaredMethod("restyleMutedLabels");
        restyle.setAccessible(true);
        Theme.DARK.set(true);
        restyle.invoke(app);
        check("the note is re-stated in the new theme", !note.getStyle().equals(light));
        check("and it carries the dark theme's muted ink",
              note.getStyle().contains(Theme.muted()));
        Theme.DARK.set(false);

        section("The filter narrows the list, and keeps saying what Clear would reach");
        store.clear();
        store.record(new StatementHistory.Entry(70L, "s", "bo", "u", "bo",
            "select name from Organization order by name", List.of()), 100);
        store.record(new StatementHistory.Entry(71L, "s", "bo", "u", "bo",
            "select count(1) from Person", List.of()), 100);
        store.record(new StatementHistory.Entry(72L, "s", "bo", "u", "bo",
            "select organization.name from Event where id=2000", List.of()), 100);
        refresh.invoke(app);
        check("with no filter the whole history is shown", list.getItems().size() == 3);

        javafx.scene.control.TextField filter =
            (javafx.scene.control.TextField) WindowCheckSupport.field(app, "historyFilter");
        filter.setText("Organization");
        check("only the statements naming it survive", list.getItems().size() == 2);
        check("and the one that does not is really gone", list.getItems().stream()
              .noneMatch(e -> e.statement().contains("Person")));
        // The second match is "organization.name" in lower case: typing a class name should find the
        // hop through it as well as the select from it.
        check("case is ignored, so a hop through it matches too", list.getItems().stream()
              .anyMatch(e -> e.statement().contains("organization.name")));
        filter.setText("oRGANIZATION");
        check("typed in any case at all", list.getItems().size() == 2);

        // THE ONE THAT MATTERS. A panel showing 2 rows with a Clear button over it must say what
        // Clear would take, or the filter becomes a way to delete rows you had forgotten were there.
        check("the note gives both numbers: " + note.getText(),
              note.getText().contains("2 of 3") && note.getText().contains("all 3"));

        filter.setText("no statement says this");
        check("a filter matching nothing empties the list rather than ignoring itself",
              list.getItems().isEmpty());
        filter.setText("");
        check("and clearing the filter brings every row back", list.getItems().size() == 3);

        section("Reads and writes are two lists, never one");
        // Every row here carries a button that repeats it with the values it was run with, so for an
        // update or a delete that is a second execution one click away. A single "show reads only"
        // tick would have an unticked state meaning "show everything", putting the writes back AMONG
        // the reads -- and a mixed list is what makes a mis-click possible at all.
        store.clear();
        store.record(new StatementHistory.Entry(80L, "s", "bo", "u", "bo",
            "select name from Organization", List.of()), 100);
        store.record(new StatementHistory.Entry(81L, "s", "bo", "u", "bo",
            "update Person set firstName=:n where id=:id", List.of("x", "1")), 100);
        store.record(new StatementHistory.Entry(82L, "s", "bo", "u", "bo",
            "delete Person where id=:id", List.of("1")), 100);
        // Not parsable as either. The classifier calls nothing a read unless it says select or with,
        // so this has to land on the careful side rather than in the list whose rows look safe.
        store.record(new StatementHistory.Entry(83L, "s", "bo", "u", "bo", "begin", List.of()), 100);
        refresh.invoke(app);

        ToggleButton reads = (ToggleButton) WindowCheckSupport.field(app, "historyReads");
        ToggleButton writes = (ToggleButton) WindowCheckSupport.field(app, "historyWrites");
        check("the panel opens on reads", reads.isSelected() && !writes.isSelected());
        check("and shows only the read", list.getItems().size() == 1
              && list.getItems().get(0).statement().startsWith("select"));
        check("while saying the others exist rather than hiding them silently: " + note.getText(),
              note.getText().contains("in the other mode"));

        writes.setSelected(true);
        check("the writes mode holds exactly the rest", list.getItems().size() == 3);
        check("the update and the delete are both there", list.getItems().stream()
              .filter(e -> e.statement().startsWith("update") || e.statement().startsWith("delete"))
              .count() == 2);
        check("and so is the statement that could not be read as a select", list.getItems().stream()
              .anyMatch(e -> e.statement().equals("begin")));
        check("the two are exclusive — never both at once", !reads.isSelected());

        // A ToggleGroup lets you click the selected one off, which would leave the panel in neither
        // mode, showing nothing, with no way to tell which list you were looking at.
        writes.setSelected(false);
        check("and it cannot be left in neither", reads.isSelected() || writes.isSelected());

        reads.setSelected(true);
        check("back on reads, the writes are gone again", list.getItems().size() == 1);

        section("A call is answered without the DQL compiler, which is not quiet about refusing one");
        // The window launches with whatever the history file holds. A `call` in it is not DQL, and
        // ExpressionParser.parseStatement REPORTS a failure through Console.error before it throws --
        // so catching the exception silences the failure and not the report, and one kept call printed
        // a stack trace on every launch. The fix asks CallCommand first; this says so by listening.
        store.clear();
        store.record(new StatementHistory.Entry(90L, "s", "bo", "u", "bo",
            "call claimable-bookings('audio')", List.of()), 100);
        // THE ROW THAT KEEPS THIS SECTION HONEST. If the compiler is not reachable from here at all,
        // then nothing would print whatever the window did, and the assertion above would pass while
        // testing nothing. This statement is DQL and is wrong, so the parser must object to it -- and
        // if it does not, this check is lying rather than passing.
        store.record(new StatementHistory.Entry(91L, "s", "bo", "u", "bo",
            "select fieldNobodyDeclared from NoSuchClassAnywhere", List.of()), 100);

        java.io.ByteArrayOutputStream heard = new java.io.ByteArrayOutputStream();
        java.io.PrintStream realOut = System.out, realErr = System.err;
        java.io.PrintStream sink = new java.io.PrintStream(heard, true, java.nio.charset.StandardCharsets.UTF_8);
        System.setOut(sink);
        System.setErr(sink);
        try {
            refresh.invoke(app);            // the only thing inside the capture: check() prints too
        } finally {
            System.setOut(realOut);
            System.setErr(realErr);
            sink.flush();
        }
        String said = heard.toString(java.nio.charset.StandardCharsets.UTF_8);

        boolean parserIsLive = said.contains("NoSuchClassAnywhere");
        check("the compiler IS reachable from here, so silence below means something"
              + (parserIsLive ? "" : " — IT IS NOT, so the next assertion proves nothing"),
              parserIsLive);
        check("and the call was never handed to it: nothing was said about it",
              !said.contains("claimable-bookings"));
        check("the call is still classified, and still not called a read",
              list.getItems().stream().noneMatch(e -> e.statement().startsWith("call")));

        section("A star keeps a statement where neither the cap nor Clear history reaches");
        store.clear();
        kept.clear();
        StatementHistory.Entry worthKeeping = new StatementHistory.Entry(90L,
            "wss://staging.kadampabookings.org:443", "bo", "someone@example.invalid", "bo",
            "select firstName from Person where id=:id", List.of("1963"));
        store.record(worthKeeping, 100);
        refreshSaved.invoke(app);
        refresh.invoke(app);

        // THE PANEL OPENS ON THE SERVER IN THE BOX, which a section earlier set to a production URL
        // while every row here ran against staging. So pick staging, as the operator reading these
        // rows would -- selecting the tab refreshes the list by itself.
        pickServerTab(app, "historyServerTabs", "STAGING");

        javafx.scene.control.ListCell<StatementHistory.Entry> starred =
            list.getCellFactory().call(list);
        WindowCheckSupport.call(starred, "updateItem", list.getItems().get(0), false);
        javafx.scene.layout.HBox starredBar = (javafx.scene.layout.HBox)
            ((javafx.scene.layout.VBox) starred.getGraphic()).getChildren().get(1);
        javafx.scene.control.Button star =
            (javafx.scene.control.Button) starredBar.getChildren().get(3);
        check("a History row carries the star", star.isVisible() && star.isManaged());

        star.fire();
        check("firing it writes the statement to the favourites' own file", kept.load().size() == 1);
        StatementHistory.Entry stored = kept.load().get(0);
        check("as a template: the statement and the server it came from",
              stored.isSameAsk(worthKeeping.asTemplate()));
        check("the value it was run with is NOT kept", stored.parameters().isEmpty());
        // A username here is an email address, so leaving it in would hold personal data
        // indefinitely for the sake of a convenience -- which is what dropping the values was about.
        check("nor the caller that ran it", stored.username().isEmpty() && stored.slot().isEmpty()
              && stored.arm().isEmpty());

        // THE PROPERTY THAT MAKES IT A TEMPLATE. The same question asked about somebody else, by
        // somebody else, is the same kept row -- so its star is already lit.
        store.record(new StatementHistory.Entry(91L, "wss://staging.kadampabookings.org:443", "fo",
            "other@example.invalid", "fo", "select firstName from Person where id=:id",
            List.of("1964")), 100);
        refreshSaved.invoke(app);
        refresh.invoke(app);
        javafx.scene.control.ListCell<StatementHistory.Entry> another =
            list.getCellFactory().call(list);
        WindowCheckSupport.call(another, "updateItem", list.getItems().get(0), false);
        javafx.scene.control.Button otherStar = (javafx.scene.control.Button)
            ((javafx.scene.layout.HBox) ((javafx.scene.layout.VBox) another.getGraphic())
                .getChildren().get(1)).getChildren().get(3);
        check("another run of the same question shows as already kept",
              otherStar.getTooltip().getText().startsWith("Kept"));
        check("and keeping is not duplicated by it", kept.load().size() == 1);
        check("and keeping took nothing out of the history: both runs are still there",
              store.load().size() == 2);

        // THE WHOLE POINT. A favourite that the cap or Clear history could take would not be kept at
        // all -- it would be a history row wearing a star.
        store.clear();
        refresh.invoke(app);
        check("Clear history leaves the favourite standing", kept.load().size() == 1);
        @SuppressWarnings("unchecked")
        ListView<StatementHistory.Entry> favourites =
            (ListView<StatementHistory.Entry>) WindowCheckSupport.field(app, "savedList");
        refreshSaved.invoke(app);
        // The favourites are split by server too: a kept statement carries the server it came from,
        // and running it anywhere else is a different question with the same words.
        pickServerTab(app, "savedServerTabs", "STAGING");
        check("and the favourites panel shows it", favourites.getItems().size() == 1);
        store.trim(1);
        check("so does trimming the history to its limit", kept.load().size() == 1);

        section("A favourite kept before templates has its values taken out of the file");
        // The shape that wrote values and callers lived for one commit. Leaving those rows would hold
        // somebody's id and email indefinitely in the file whose values were dropped for that reason,
        // and nothing on screen would distinguish them from the rest.
        kept.clear();
        kept.record(new StatementHistory.Entry(95L, "wss://staging.kadampabookings.org:443", "bo",
            "someone@example.invalid", "bo", "select firstName from Person where id=:id",
            List.of("1963")), 100);
        check("the old shape is there to begin with",
              !kept.load().get(0).parameters().isEmpty());
        status.setText("");
        refreshSaved.invoke(app);
        StatementHistory.Entry migrated = kept.load().get(0);
        check("the value is gone from the file", migrated.parameters().isEmpty());
        check("and so is the caller", migrated.username().isEmpty() && migrated.slot().isEmpty());
        check("the statement and the server are untouched",
              migrated.statement().equals("select firstName from Person where id=:id")
              && migrated.server().equals("wss://staging.kadampabookings.org:443"));
        check("and it says so rather than rewriting the file silently",
              status.getText().contains("templates now"));
        // Twice over must do nothing: a migration that kept firing would rewrite the file on every
        // refresh and keep announcing itself.
        status.setText("");
        refreshSaved.invoke(app);
        check("a second pass does nothing and says nothing", status.getText().isEmpty());

        // Put both files back the way the sections below expect them: that row in the history, and
        // kept, so its star is lit again.
        kept.clear();
        store.clear();
        store.record(worthKeeping, 100);
        kept.record(worthKeeping.asTemplate(), StatementHistory.MAX_LIMIT);
        refreshSaved.invoke(app);
        refresh.invoke(app);
        // Clearing the file took the staging tab with it, so the panel fell back to the server in
        // the box. Putting the row back puts the tab back; this picks it again.
        pickServerTab(app, "historyServerTabs", "STAGING");
        WindowCheckSupport.call(starred, "updateItem", list.getItems().get(0), false);
        check("the row is kept and lit again before the sections that need it",
              starred.getGraphic() != null && kept.load().size() == 1);

        section("A full favourites list refuses rather than forgetting quietly");
        // record() truncates to its limit, so keeping one too many would drop the OLDEST -- the one
        // kept longest -- under a note promising that nothing forgets these but you.
        // That row is kept already, so firing it now UN-keeps: the next click is a keep, which is
        // the branch the cap guards.
        star.fire();
        check("the lit star un-keeps first, so the next click is a keep", kept.load().isEmpty());

        @SuppressWarnings("unchecked")
        java.util.Set<String> keys =
            (java.util.Set<String>) WindowCheckSupport.field(app, "savedKeys");
        for (int i = 0; i < StatementHistory.MAX_LIMIT; i++)
            keys.add("pretend-" + i);
        status.setText("");
        star.fire();
        check("nothing is kept when the list is full", kept.load().isEmpty());
        check("and it says so rather than trading one for another",
              status.getText().startsWith("✖") && status.getText().contains("full"));

        keys.clear();
        refreshSaved.invoke(app);
        star.fire();
        check("and keeping works again the moment there is room", kept.load().size() == 1);

        section("A favourite row has no star, because the bin is what un-keeps it");
        pickServerTab(app, "savedServerTabs", "STAGING");
        javafx.scene.control.ListCell<StatementHistory.Entry> favourite =
            favourites.getCellFactory().call(favourites);
        WindowCheckSupport.call(favourite, "updateItem", favourites.getItems().get(0), false);
        javafx.scene.layout.HBox favouriteBar = (javafx.scene.layout.HBox)
            ((javafx.scene.layout.VBox) favourite.getGraphic()).getChildren().get(1);
        javafx.scene.control.Button notAStar =
            (javafx.scene.control.Button) favouriteBar.getChildren().get(3);
        check("the star is not shown there", !notAStar.isVisible());
        // AND NOT MERELY INVISIBLE. An unmanaged node takes no space, so the three buttons that are
        // there sit where the eye expects them rather than leaving a gap where a control used to be.
        check("nor does it hold a gap open", !notAStar.isManaged());

        section("Un-keeping puts the star out on the row that lit it");
        store.record(worthKeeping, 100);
        refreshSaved.invoke(app);
        refresh.invoke(app);
        javafx.scene.control.ListCell<StatementHistory.Entry> lit = list.getCellFactory().call(list);
        WindowCheckSupport.call(lit, "updateItem", list.getItems().get(0), false);
        javafx.scene.control.Button litStar = (javafx.scene.control.Button)
            ((javafx.scene.layout.HBox) ((javafx.scene.layout.VBox) lit.getGraphic())
                .getChildren().get(1)).getChildren().get(3);
        litStar.fire();
        check("firing a lit star stops keeping it", kept.load().isEmpty());
        check("and the favourites list empties with it", favourites.getItems().isEmpty());

        section("A SUCCESS is what gets remembered, and a refusal is what gets painted");
        // THE WIRE BETWEEN THE TWO HALVES. Everything above drives the panel by writing to the store
        // the way another window would; nothing reaches the path that decides a statement is worth
        // remembering, because that path begins by sending DQL to a real server. These two methods
        // are that decision, pulled out so a check can stand here: delete the recording, or move it
        // up among the lines that set the tab up, and nothing else in this suite would notice.
        store.clear();
        kept.clear();
        Object view = WindowCheckSupport.call(app, "targetView", false);
        WindowCheckSupport.set(view, "statement", "select count(1) from Organization");
        WindowCheckSupport.set(view, "origin", new dev.webfx.stack.db.query.cli.ResultOrigin(
            false, "bo", "someone@example.invalid", "bo",
            "wss://staging.kadampabookings.org:443"));
        WindowCheckSupport.set(view, "typedParameters", new String[]{"7"});

        Class<?> boundType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Bound");
        Class<?> resultType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Class<?> consentType =
            Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$RowsConsent");
        Class<?> viewType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView");
        java.lang.reflect.Constructor<?> boundMaker = boundType.getDeclaredConstructors()[0];
        boundMaker.setAccessible(true);
        // PADDED TO THE RECORD'S WIDTH, so a component added to Bound arrives here as whatever it
        // defaults to rather than as "wrong number of arguments: 9 expected: 10" from a reflective
        // call three hundred lines from the thing that changed. The nine this check is about are
        // positional; a DQL statement carries null for anything after them.
        Object[] made = new Object[boundType.getRecordComponents().length];
        Object[] known = {"select count(1) from Organization",
            "select count(1) from Organization", new Object[0], new String[0], new String[]{"7"},
            "", "", null, null};
        System.arraycopy(known, 0, made, 0, Math.min(known.length, made.length));
        Object one = boundMaker.newInstance(made);
        java.lang.reflect.Constructor<?> resultMaker =
            resultType.getDeclaredConstructor(String[].class, java.util.List.class, String.class);
        resultMaker.setAccessible(true);
        // BUILT, not List.of(new String[]{"1"}) -- that spreads into a one-element List<String>, and
        // the row only turns out to be a String where a String[] was meant once something reads it.
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        rows.add(new String[]{"1"});
        Object result = resultMaker.newInstance(new String[]{"n"}, rows, "1 row");
        java.lang.reflect.Constructor<?> consentMaker = consentType.getDeclaredConstructor();
        consentMaker.setAccessible(true);

        Method answered = KbsCliUiApplication.class.getDeclaredMethod("answered", viewType,
            boundType, resultType, String.class, boolean.class, consentType);
        answered.setAccessible(true);
        Method wasRefused = KbsCliUiApplication.class.getDeclaredMethod("refused", viewType,
            Exception.class, String.class);
        wasRefused.setAccessible(true);

        answered.invoke(app, view, one, result, "bo", false, consentMaker.newInstance());
        check("a statement that landed is remembered", store.load().size() == 1);
        check("with the caller that ran it and the values it was run with",
              store.load().get(0).username().equals("someone@example.invalid")
              && store.load().get(0).parameters().equals(List.of("7")));

        // THE ASYMMETRY IS THE FEATURE. A history of attempts is a different list from a history of
        // executions, and it carries a Rerun button offering to repeat things that cannot be.
        //
        // A DIFFERENT STATEMENT, and that is not a detail. Refusing the one just answered proves
        // nothing: record() drops a duplicate ask before prepending, so a refusal recorded by mistake
        // would collapse into the row already there and the count would not move. This assertion
        // passed against a deliberately broken build until the statement changed.
        WindowCheckSupport.set(view, "statement", "select name from Organization where id=:id");
        wasRefused.invoke(app, view, new IllegalArgumentException("refused"), "bo");
        check("a statement that was refused is NOT remembered", store.load().size() == 1);
        check("and the history holds the one that landed, not the one that was refused",
              store.load().get(0).statement().equals("select count(1) from Organization"));
        WindowCheckSupport.set(view, "statement", "select count(1) from Organization");

        section("No red over an answer, and red over a refusal");
        Object decorator = ((DqlEditor) WindowCheckSupport.field(view, "statementCode"))
            .getSyntaxDecorator();
        @SuppressWarnings("unchecked")
        java.util.function.Predicate<String> afterRefusal =
            (java.util.function.Predicate<String>) WindowCheckSupport.field(decorator, "refusedClass");
        answered.invoke(app, view, one, result, "bo", false, consentMaker.newInstance());
        @SuppressWarnings("unchecked")
        java.util.function.Predicate<String> afterAnswer =
            (java.util.function.Predicate<String>) WindowCheckSupport.field(decorator, "refusedClass");
        // Whatever the declaration predicts, the rows on screen are what happened, so nothing is red.
        check("an answer leaves no name refused",
              !afterAnswer.test("Person") && !afterAnswer.test("Document")
              && !afterAnswer.test("Organization"));
        // Not an assertion about WHICH names go red -- that is StatementStripCheck's -- but that the
        // refusal path installs its own judgement rather than leaving the answer's blanket of no.
        check("and a refusal installed a different one", afterRefusal != afterAnswer);

        section("A narrow panel eats the text, never the buttons");
        // The panel used to stop narrowing while the statement was already clipped and the buttons
        // were cut off behind a horizontal scrollbar -- it was wide BECAUSE its contents did not fit.
        store.clear();
        store.record(new StatementHistory.Entry(8L, "wss://staging.kadampabookings.org:443", "bo",
            "someone@example.invalid", "bo",
            "select name,country.name from Organization order by name limit 20", List.of()), 100);
        refresh.invoke(app);
        javafx.scene.control.ListCell<StatementHistory.Entry> cell =
            list.getCellFactory().call(list);
        WindowCheckSupport.call(cell, "updateItem", list.getItems().get(0), false);
        check("the cell asks for no width of its own, so the list cannot outgrow its viewport",
              cell.getPrefWidth() == 0);
        javafx.scene.layout.VBox row = (javafx.scene.layout.VBox) cell.getGraphic();
        javafx.scene.layout.HBox detail = (javafx.scene.layout.HBox) row.getChildren().get(1);
        check("and the row itself may go to nothing", row.getMinWidth() == 0
              && detail.getMinWidth() == 0);

        // IN A SCENE, WITH THE STYLESHEET ON IT. The first version laid this out detached: with no
        // CSS applied no skin is built, so every width came back 0 and "the buttons kept their width"
        // passed as 0 >= 0 -- against a row that was not measured at all. The guard below is there so
        // that cannot come back quietly.
        javafx.scene.Scene probe = new javafx.scene.Scene(new javafx.scene.Group(row), 500, 200);
        Theme.applyOnce(probe);
        row.applyCss();
        row.layout();
        double wanted = detail.prefWidth(-1);
        check("the row was really measured, not laid out unstyled at zero: " + (int) wanted + "px",
              wanted > 100);

        javafx.scene.control.Label who = (javafx.scene.control.Label) detail.getChildren().get(1);
        double whoWanted = who.prefWidth(-1);
        detail.resize(wanted / 2, detail.prefHeight(-1));
        detail.layout();
        boolean buttonsWhole = true;
        for (int i = 3; i < 7; i++) {   // keep, rerun, append, forget
            Region button = (Region) detail.getChildren().get(i);
            buttonsWhole &= button.getWidth() >= button.prefWidth(-1) - 0.5 && button.getWidth() > 0;
        }
        check("every button keeps its whole width at half the room the row wanted", buttonsWhole);
        check("and it is the timestamp that gave way instead", who.getWidth() < whoWanted);

        section("Rerun is HELD while anything is running");
        // The hazard this closes is the one setBusy's own javadoc names: ClientSideStateSession is per
        // PROCESS, so moving the caller mid-run lands between becomeCaller and the read and answers a
        // query in flight as somebody else. This button moves the picker, and slotPicker.setValue
        // works perfectly well on a DISABLED ComboBox -- so being greyed out was never the guard.
        store.clear();
        store.record(new StatementHistory.Entry(9L, "wss://staging.kadampabookings.org:443", "bo", "u",
            "", "select 1 from Person", List.of()), 100);
        refresh.invoke(app);
        javafx.scene.control.Button run =
            (javafx.scene.control.Button) WindowCheckSupport.field(app, "run");
        serverBox.getEditor().setText("wss://staging.kadampabookings.org:443");
        run.setDisable(true);
        status.setText("");
        rerun.invoke(app, list.getItems().get(0), false);
        check("a rerun during a run is refused", status.getText().startsWith("✖"));
        check("and it says a run is what is in the way",
              status.getText().contains("Something is running"));
        run.setDisable(false);

        section("Rerun REFUSES when either side cannot name its server");
        // Both of these were holes: the first version made each emptiness test DISABLE the guard, so
        // the two states where the server is unknown were exactly the two that skipped the check and
        // ran. A row that cannot name its host can never be shown to be a repeat.
        store.clear();
        store.record(new StatementHistory.Entry(2L, "", "bo", "u", "", "select 1 from Person",
            List.of()), 100);
        refresh.invoke(app);
        // A row that cannot name its server is not on any server's tab: it is on "no server", which
        // exists for exactly this and is how such a row stays visible instead of vanishing.
        pickServerTab(app, "historyServerTabs", "UNKNOWN");
        serverBox.getEditor().setText("wss://staging.kadampabookings.org:443");
        status.setText("");
        rerun.invoke(app, list.getItems().get(0), false);
        check("a row with no server of its own is refused", status.getText().startsWith("✖"));
        check("and it says that is why", status.getText().contains("does not say which server"));

        store.clear();
        store.record(new StatementHistory.Entry(3L, "wss://staging.kadampabookings.org:443", "bo", "u",
            "", "select 1 from Person", List.of()), 100);
        refresh.invoke(app);
        serverBox.getEditor().setText("wss://");          // parses to nothing
        status.setText("");
        rerun.invoke(app, list.getItems().get(0), false);
        check("a window with no readable server is refused too", status.getText().startsWith("✖"));
        check("and it names the row's server, so the operator knows what to point at",
              status.getText().contains("staging.kadampabookings.org"));

        section("A blank statement is never remembered");
        store.clear();
        Method remember = KbsCliUiApplication.class.getDeclaredMethod("rememberInHistory",
            Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView"));
        remember.setAccessible(true);
        remember.invoke(app, (Object) null);
        check("a null view records nothing", store.load().isEmpty());

        section("Forgetting takes the ROW, so a stale list cannot delete the wrong one");
        store.clear();
        StatementHistory.Entry target = new StatementHistory.Entry(50L, "s", "bo", "u", "",
            "select special_needs from Person", List.of("someone@example.invalid"));
        store.record(target, 100);
        refresh.invoke(app);
        // Another window runs two statements AFTER the panel was filled: every position has moved.
        store.record(new StatementHistory.Entry(60L, "s", "bo", "u", "", "select 60", List.of()), 100);
        store.record(new StatementHistory.Entry(61L, "s", "bo", "u", "", "select 61", List.of()), 100);
        check("the row held by the stale panel is still the row that goes",
              store.forget(list.getItems().get(0)));
        check("and the values it carried are gone with it", store.load().stream()
              .noneMatch(e -> e.parameters().contains("someone@example.invalid")));

        section("One tab per kind of server, so production rows are never mixed in");
        store.clear();
        kept.clear();
        filter.setText("");
        reads.setSelected(true);
        serverBox.getEditor().setText("wss://staging.kadampabookings.org:443");
        store.record(new StatementHistory.Entry(200L, "wss://staging.kadampabookings.org:443", "bo",
            "u", "bo", "select name from Organization", List.of()), 100);
        store.record(new StatementHistory.Entry(201L, "wss://kadampabookings.org:443", "bo",
            "u", "bo", "select name from Site", List.of()), 100);
        store.record(new StatementHistory.Entry(202L, "http://localhost:8080", "bo",
            "u", "bo", "select name from Event", List.of()), 100);
        refresh.invoke(app);

        javafx.scene.control.TabPane tabs = (javafx.scene.control.TabPane)
            WindowCheckSupport.field(app, "historyServerTabs");
        // AS THE WINDOW STARTS: no tab chosen yet. Sections above left one selected, and this panel
        // keeps a tab somebody picked rather than moving it underneath them -- which is two checks
        // below, and would otherwise hide what this one is about.
        tabs.getTabs().clear();
        refresh.invoke(app);
        check("three kinds of server, three tabs: " + tabTexts(tabs),
              tabTexts(tabs).equals(List.of("local \u00b7 1", "staging \u00b7 1", "PRODUCTION \u00b7 1")));
        // PRODUCTION IN CAPITALS is ServerEnvironment's own mark for the one it is expensive to be
        // wrong about, and it is what carries the warning here: an ORDER would not survive somebody
        // reordering the enum, and a COLOUR would go stale the next time the window changes theme.
        check("production is the one shouted, and the two safe ones are not",
              tabTexts(tabs).stream().filter(each -> each.startsWith("PRODUCTION")).count() == 1);

        check("the panel opens on the server in the box, where the next run lands",
              "staging \u00b7 1".equals(selectedTabText(tabs)));
        check("and shows that server's row, alone", list.getItems().size() == 1
              && list.getItems().get(0).statement().contains("Organization"));

        pickServerTab(app, "historyServerTabs", "PRODUCTION");
        check("picking production shows the production row, and only it",
              list.getItems().size() == 1 && list.getItems().get(0).statement().contains("Site"));

        // THE COLOUR THE REST OF THE WINDOW ALREADY USES for this, so a tab and the frame around
        // the server box cannot disagree about which server is the dangerous one.
        check("the production tab is painted in the production colour",
              tabStyle(tabs, "PRODUCTION").contains(Theme.serverFrame(ServerEnvironment.PRODUCTION)));
        check("and staging in its own, which is a different colour",
              tabStyle(tabs, "STAGING").contains(Theme.serverFrame(ServerEnvironment.STAGING))
              && !Theme.serverFrame(ServerEnvironment.STAGING)
                      .equals(Theme.serverFrame(ServerEnvironment.PRODUCTION)));

        // AND THE ROW STOPS REPEATING IT. Every row under a tab ran against that tab's server, so the
        // tag was a word that never varied down the list -- while being the loudest thing on the row.
        javafx.scene.control.ListCell<StatementHistory.Entry> tagless =
            list.getCellFactory().call(list);
        WindowCheckSupport.call(tagless, "updateItem", list.getItems().get(0), false);
        check("a row under a server tab carries no server tag of its own",
              labelsUnder(tagless.getGraphic()).stream().noneMatch(
                  each -> each.isVisible() && each.isManaged() && "PRODUCTION".equals(each.getText())));
        check("and still says who ran it and when",
              labelsUnder(tagless.getGraphic()).stream().anyMatch(
                  each -> each.isVisible() && each.getText() != null && each.getText().contains(" \u00b7 ")));
        // WHEN FIRST, who second (Bruno, 2026-12-16). The rows are sorted by time and read down the
        // left edge, so the date is the field the eye is already following; the caller repeats for
        // runs on end and used to push it out of line with a name of varying width.
        String stamped = labelsUnder(tagless.getGraphic()).stream()
            .map(Label::getText)
            .filter(text -> text != null && text.contains(" \u00b7 "))
            .findFirst().orElse("");
        check("the row leads with when it ran: " + stamped,
              !stamped.isEmpty() && Character.isDigit(stamped.charAt(0)));
        check("and names the caller after it, not before: " + stamped,
              stamped.indexOf(list.getItems().get(0).who()) > stamped.indexOf(" \u00b7 "));

        // THE TABS CAN BE RE-PAINTED for a theme change. These colours are picked per theme, and a
        // tab left in the light theme's red over the dark background is the one thing here it would
        // be worst to misread -- the same reason the result tables are refreshed from that listener.
        // It is why the colour went on a Label the window owns: nothing else could be re-asked.
        //
        // THE PAINTER, NOT THE WIRING. This calls repaintServerTabs itself, because the chrome's
        // theme listener is registered by a start path this harness does not run -- probed, by
        // flipping the theme without the call and watching nothing happen. So deleting the call from
        // that listener would NOT fail here: what is asserted is that re-painting works when asked.
        boolean darkWas = Theme.DARK.get();
        String beforeFlip = tabStyle(tabs, "PRODUCTION");
        Theme.DARK.set(!darkWas);
        WindowCheckSupport.call(app, "repaintServerTabs");
        check("a theme change re-paints the tabs instead of leaving the other theme's colour",
              !tabStyle(tabs, "PRODUCTION").equals(beforeFlip)
              && tabStyle(tabs, "PRODUCTION").contains(Theme.serverFrame(ServerEnvironment.PRODUCTION)));
        Theme.DARK.set(darkWas);
        WindowCheckSupport.call(app, "repaintServerTabs");
        check("and back again, leaving the window as this section found it",
              tabStyle(tabs, "PRODUCTION").equals(beforeFlip));

        // AND IT STAYS PICKED. Somebody comparing two servers types the other one into the box;
        // moving their tab at that moment would swap the list out from under the row being read. The
        // box decides where the next run LANDS, not what is being looked at.
        serverBox.getEditor().setText("http://localhost:8080");
        refresh.invoke(app);
        check("changing the server box does not take away the tab being read",
              "PRODUCTION \u00b7 1".equals(selectedTabText(tabs)));
        serverBox.getEditor().setText("wss://staging.kadampabookings.org:443");

        // A TAB'S NUMBER IS WHAT CLICKING IT SHOWS. Counting the file instead would put "PRODUCTION
        // \u00b7 1" over a list the mode leaves empty -- the same quiet disagreement between a number
        // and a list that the note beneath it exists to prevent.
        writes.setSelected(true);
        check("in the writes mode the three read-only servers keep no tab of their own: " + tabTexts(tabs),
              tabTexts(tabs).equals(List.of("staging")));
        reads.setSelected(true);

        // AN EMPTY BOX IS NOT A SERVER. A tab for it took the selection away from the rows that do
        // exist, so opening the panel before typing a server showed an empty history -- which reads
        // as a window that failed to record anything. This suite caught it as the tabs were written.
        serverBox.getEditor().setText("");
        refresh.invoke(app);
        check("a blank server box claims no tab of its own",
              tabs.getTabs().stream().noneMatch(each -> "env-UNKNOWN".equals(each.getId())));
        check("and the rows that do exist are still shown", !list.getItems().isEmpty());

        // BOTH STORES. There are two files in this directory now, and a cleanup that knew about one
        // of them left the other behind -- which is also how this check first noticed there were two.
        store.clear();
        kept.clear();
        try (var leftovers = java.nio.file.Files.list(temp)) {
            for (java.nio.file.Path each : leftovers.toList())
                java.nio.file.Files.deleteIfExists(each);
        }
        java.nio.file.Files.deleteIfExists(temp);
    }
}
