package org.kadampabookings.kbs.cli.ui;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.Endpoints;

import java.util.ArrayList;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The Endpoints panel: the calls this tool may make that are not statements.
 *
 * <h3>What is worth asserting here</h3>
 *
 * <p>That the panel draws the ALLOW-LIST and nothing else. Every other tool on this rail asks what a
 * client statement may do; these four run as the server behind their own guards, and the set of them
 * is deliberately closed — a bus address is an operation, and the next one along may write. A panel
 * that offered a box to type an address into would turn a read-scope tool into a way to run any
 * operation as a signed-in caller, so what is asserted is that the table IS {@code Endpoints.ENDPOINTS}
 * until the catalogue is asked for, and that Call reaches nothing outside it either way.
 *
 * <p><b>And that the filter cannot move the fence.</b> The box above the table changes what is in it on
 * every keystroke, so a check that only looked at the four with an empty box would be checking the one
 * state in which the question cannot be got wrong. What is asked instead is that the fence hangs off the
 * SELECTED ROW: a catalogue row leaves Call disabled and {@code sendable} returns null for it, whatever
 * is in the box and whatever the tick says.
 *
 * <p>The drill-down is asked for the things a four-column row cannot carry — the bus address, the values
 * the endpoint takes, which of them is a credential, and what each check declares per kind of caller.
 * Those were in the declaration all along; before the pane the only way to see any of them was to press
 * Call, so a check that the pane says them is a check that the panel can be read without being fired.
 *
 * <p>And that the panel names the KIND of caller a run would go out as. Each check declares an
 * expectation per kind, and a kind it says nothing about is not run as that kind — so a reader
 * looking at nine checks and a run of six needs the panel to say which six, and why.
 *
 * <p>What cannot be asserted here is what the server answers: that needs a session and a host. The
 * terminal's {@code endpoints --run} covers it, over the same {@code BusCallRunner} and the same
 * expectations this panel judges with.
 *
 * @author Claude Code
 */
public class EndpointPanelCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("EndpointPanelCheck", EndpointPanelCheck::checks);
    }

    @SuppressWarnings("unchecked")
    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        section("The rail carries the tool, and it opens a panel of its own");
        ToggleButton tool = (ToggleButton) field(app, "endpointsTool");
        check("the tool is on the rail", tool != null);
        check("the panel is named Bus endpoints: " + call(app, "titleOfPanel", "endpoints"),
              "Bus endpoints".equals(call(app, "titleOfPanel", "endpoints")));
        check("and the name it remembers is its own",
              "endpoints".equals(WindowCheckSupport.staticField(
                  KbsCliUiApplication.class, "PANEL_ENDPOINTS")));
        tool.fire();
        settle(stage);
        check("firing it opens that panel",
              call(app, "panelFor", "endpoints") == field(app, "endpointsPanel"));
        check("and lights the tool", tool.isSelected());

        section("The panel draws the allow-list, and only it");
        TableView<Endpoints.Declared> list = (TableView<Endpoints.Declared>) field(app, "endpointList");
        check("it lists every endpoint the tool may call: " + list.getItems().size(),
              list.getItems().size() == Endpoints.ENDPOINTS.size());
        check("every row in it is one this tool may send",
              list.getItems().stream().allMatch(Endpoints.Declared::callable));
        check("and between them they are the allow-list",
              list.getItems().stream().map(Endpoints.Declared::address).sorted().toList()
                  .equals(Endpoints.ENDPOINTS.stream().map(Endpoints.Endpoint::address).sorted().toList()));
        // THE ADDRESS IS STILL ON SCREEN, one pane further down. A table row is four short words and
        // the name in it is OURS; the address is the operation, and a reader checking that this tool
        // calls what they think it calls reads that -- so the drill-down is asked for it, per row,
        // rather than the table. A pane that showed the name and not the address would be a tool
        // asserting its own vocabulary and hiding what the vocabulary stands for.
        javafx.scene.layout.VBox detail = (javafx.scene.layout.VBox) field(app, "endpointDetail");
        boolean everyAddress = true;
        for (Endpoints.Endpoint endpoint : Endpoints.ENDPOINTS) {
            list.getSelectionModel().select(list.getItems().stream()
                .filter(row -> row.address().equals(endpoint.address())).findFirst().orElseThrow());
            settle(stage);
            List<String> said = textOf(detail);
            everyAddress &= said.contains(endpoint.address()) && said.contains(endpoint.name());
        }
        check("picking a row names it AND the bus address it stands for", everyAddress);
        list.getSelectionModel().select(list.getItems().stream()
            .filter(row -> row.address().equals(Endpoints.CLAIMABLE_BOOKINGS.address()))
            .findFirst().orElseThrow());
        settle(stage);
        check("and what the endpoint answers",
              textOf(detail).stream().anyMatch(t -> t.contains("Argument: video | audio")));
        // AND WHAT IT HAS TO BE GIVEN, which no pane said before this one: the four take between one
        // and four values, and the cart uuid among them is a CREDENTIAL rather than a parameter.
        list.getSelectionModel().select(list.getItems().stream()
            .filter(row -> row.address().equals(Endpoints.CART_PENDING_BOOKINGS.address()))
            .findFirst().orElseThrow());
        settle(stage);
        List<String> cartSaid = textOf(detail);
        boolean namesEveryValue = true;
        for (Endpoints.Argument argument : Endpoints.argumentsOf(Endpoints.CART_PENDING_BOOKINGS))
            namesEveryValue &= cartSaid.stream().anyMatch(t -> t.contains(argument.label()));
        check("the drill-down names every value the endpoint takes", namesEveryValue);
        check("and says which of them is a credential",
              cartSaid.stream().anyMatch(t -> t.contains("a credential")));
        check("and what a check says it must answer, per kind of caller",
              cartSaid.stream().anyMatch(t -> t.startsWith("     " + Endpoints.CallerKind.GUEST.label())));

        section("The catalogue can be shown whole, and Call stays fenced to the four");
        javafx.scene.control.CheckBox all = (javafx.scene.control.CheckBox) field(app, "endpointsAll");
        all.setSelected(true);
        call(app, "showEndpointList");
        settle(stage);
        check("ticking it shows every declared operation: " + list.getItems().size(),
              list.getItems().size() == Endpoints.catalogue().size());
        check("which is more than the four", list.getItems().size() > Endpoints.ENDPOINTS.size());
        long callable = list.getItems().stream().filter(Endpoints.Declared::callable).count();
        check("and only " + callable + " of them are callable from here",
              callable == Endpoints.ENDPOINTS.size());
        // THE FENCE. A catalogue row is an operation this tool does not send -- most of them write --
        // and the whole point of an allow-list is that drawing one does not make it reachable.
        Endpoints.Declared other = list.getItems().stream()
            .filter(row -> !row.callable()).findFirst().orElseThrow();
        list.getSelectionModel().select(other);
        settle(stage);
        javafx.scene.control.Button callButton = (javafx.scene.control.Button) field(app, "endpointsCall");
        check("selecting one this tool may not send leaves Call disabled: " + other.address(),
              callButton.isDisabled());
        // IN WORDS, not only as a greyed button. A disabled control says "not now"; which of the two
        // kinds of row this is, and why, is a sentence -- and the pane is where the row is explained.
        check("and the drill-down says so rather than leaving the grey button to imply it",
              textOf(detail).stream().anyMatch(t -> t.contains("Call does not reach this one")));
        // AND THE SECOND HALF OF IT: a double-click reaches callEndpoint whatever is under it, so the
        // question is asked again there. Asserted through `sendable` rather than by invoking the whole
        // of callEndpoint: a broken fence would open a modal dialog, and showAndWait on this thread
        // enters a nested event loop -- the check would hang instead of failing, which is what the
        // first version of it did under mutation.
        Object may = call(app, "sendable", other);
        check("the window will not send a row outside the allow-list: " + other.address(), may == null);
        check("and will send one inside it",
              call(app, "sendable", list.getItems().stream()
                  .filter(Endpoints.Declared::callable).findFirst().orElseThrow()) != null);
        // Safe to invoke now: the fence above is what makes this return at once rather than open.
        int windowsBefore = javafx.stage.Window.getWindows().size();
        if (may == null) {
            call(app, "callEndpoint", other);
            settle(stage);
            check("so asking it to call one opens nothing",
                  javafx.stage.Window.getWindows().size() == windowsBefore);
        } else {
            check("so asking it to call one opens nothing — NOT ASKED, the fence above is open", false);
        }
        list.getSelectionModel().select(list.getItems().stream()
            .filter(Endpoints.Declared::callable).findFirst().orElseThrow());
        settle(stage);
        check("while one of the four leaves Call live", !callButton.isDisabled());
        Label count = (Label) field(app, "endpointsCount");
        check("the count line says how many are declared: " + count.getText(),
              count.getText().contains(String.valueOf(Endpoints.catalogue().size())));
        // DECLARED, NOT ASKED. Nothing in this panel has spoken to a server about what it runs.
        check("and that it is the declaration, not a server's answer",
              count.getText().contains("not from a server"));
        all.setSelected(false);
        call(app, "showEndpointList");
        settle(stage);
        check("unticking it goes back to the four", list.getItems().size() == Endpoints.ENDPOINTS.size());

        section("The table sits above a drill-down, and the words that were above it are in one of its tabs");
        javafx.scene.control.SplitPane split =
            (javafx.scene.control.SplitPane) field(app, "endpointsSplit");
        check("the panel is the table and one other thing, in that order",
              split.getItems().size() == 2 && split.getItems().get(0) == list);
        // VERTICAL, so the table keeps the whole width of a panel that is a third of the window. Split
        // the other way the four columns would be sharing 160px with the pane that explains them.
        check("split vertically, so the table keeps the panel's width",
              split.getOrientation() == javafx.geometry.Orientation.VERTICAL);
        javafx.scene.control.TabPane drill = (javafx.scene.control.TabPane) split.getItems().get(1);
        List<String> tabs = new ArrayList<>();
        for (javafx.scene.control.Tab tab : drill.getTabs())
            tabs.add(tab.getText());
        check("the drill-down carries four views of one selection: " + tabs,
              tabs.equals(List.of("Endpoint", "Checks", "Door", "About")));
        // UNCLOSABLE: they are views, not documents, and a tab shut by accident has no way back short
        // of restarting the window.
        check("none of the four can be closed",
              drill.getTabClosingPolicy() == javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
        // THE EXPLANATION MOVED, AND DID NOT SHRINK ON THE WAY. It was six wrapped lines above the list
        // and is now behind the third tab; a check that it is still REACHABLE is what stops "it was in
        // the way" from quietly becoming "it was deleted". Asked of the node, not of a copy of the
        // words, so it is the panel's own label that has to be in there.
        // FOUND BY ITS NAME, not by its position. It was get(2) until the Door tab went in front of it,
        // and an index is a claim about the order of the tabs made inside a check about their contents:
        // the one it broke on was the arrival of a tab, which is not what this is asking about.
        javafx.scene.control.Tab about = drill.getTabs().stream()
            .filter(t -> "About".equals(t.getText())).findFirst().orElseThrow();
        check("and the About tab still holds the panel's own explanation",
              about.getContent().lookupAll(".label").contains(field(app, "endpointsNote")));

        section("The door is asked about every address and sends to none");
        javafx.scene.control.Tab door = drill.getTabs().stream()
            .filter(t -> "Door".equals(t.getText())).findFirst().orElseThrow();
        check("the Door tab holds the summary label",
              door.getContent().lookupAll(".label").contains(field(app, "endpointsDoor")));
        // A TAB GRAPHIC MUST FOLLOW THE THEME. The one-argument Icons calls do; the two-argument ones
        // keep the colour they were given, which in a flipped theme is the tab-strip bug this window
        // has written down twice. Two glyphs were rejected here before one fitted.
        check("and carries a graphic", door.getGraphic() != null);
        // MEASURED, NOT ASSUMED. The brightening is a stylesheet rule keyed on .tab-content-area; a
        // selector that matches nothing fails silently, leaving Modena's derived grey and no error
        // anywhere. So the check reads the ink the label actually resolved to, with the tab selected
        // so that CSS has run on it at all.
        drill.getSelectionModel().select(door);
        settle(stage);
        stage.getScene().getRoot().snapshot(null, null);
        Label doorInk = (Label) field(app, "endpointsDoor");
        check("a tab's contents resolve to the plain ink, not Modena's derived grey: "
              + doorInk.getTextFill(), Theme.plain().equals(doorInk.getTextFill()));
        // THE THEME THE OPERATOR ACTUALLY RUNS. This suite runs light, so the light half is the only
        // one a check sees unless it asks; the rule has a dark half written separately, and a sheet
        // that never matched would look identical from here.
        boolean doorWasDark = Theme.DARK.get();
        Theme.DARK.set(true);
        settle(stage);
        stage.getScene().getRoot().snapshot(null, null);
        check("and in the dark theme it is the dark plain ink, not the light one: "
              + doorInk.getTextFill(), Theme.plain().equals(doorInk.getTextFill()));
        Theme.DARK.set(doorWasDark);
        settle(stage);
        // SEMI-BOLD IS A FAMILY HERE, never a weight -- JavaFX has nothing between regular and BOLD,
        // so "-fx-font-weight: 600" would have been a silent no-op.
        check("the summary is drawn in the bundled face, semi-bold when it loaded: "
              + doorInk.getFont().getFamily(),
              Fonts.bundled()
                  ? Fonts.semiBold().equals(doorInk.getFont().getFamily())
                  : doorInk.getFont().getFamily() != null);

        section("The other text tabs are brightened too, without repainting what a colour means");
        drill.getSelectionModel().select(about);
        settle(stage);
        stage.getScene().getRoot().snapshot(null, null);
        Label aboutInk = (Label) field(app, "endpointsNote");
        check("the About tab's explanation is in the plain ink: " + aboutInk.getTextFill(),
              Theme.plain().equals(aboutInk.getTextFill()));
        // A BOX, NOT A LABEL, which is the whole reason this tab needed a second rule: the class the
        // wrapper puts on the content styles that node, and -fx-text-fill does not inherit from it.
        javafx.scene.layout.VBox detailBox = (javafx.scene.layout.VBox) field(app, "endpointDetail");
        Label prose = new Label("a line of the detail");
        Label mutedOnPurpose = new Label("a line that is muted on purpose");
        mutedOnPurpose.setStyle("-fx-text-fill: " + Theme.muted() + ";");
        detailBox.getChildren().addAll(prose, mutedOnPurpose);
        drill.getSelectionModel().select(drill.getTabs().get(0));
        settle(stage);
        stage.getScene().getRoot().snapshot(null, null);
        check("a plain label inside the Endpoint tab's box takes the plain ink: " + prose.getTextFill(),
              Theme.plain().equals(prose.getTextFill()));
        // THE ONE THAT GUARDS THE REST. A descendant selector is how the first attempt at this repainted
        // the field table's muted dash; this rule is survivable only because an inline style outranks a
        // stylesheet. If that ever stopped being true, every muted line in these two boxes would go
        // white and say something the panel does not mean.
        check("and a label muted with an inline style keeps its own ink: " + mutedOnPurpose.getTextFill(),
              !Theme.plain().equals(mutedOnPurpose.getTextFill()));
        detailBox.getChildren().removeAll(prose, mutedOnPurpose);
        javafx.scene.control.Button ask =
            (javafx.scene.control.Button) field(app, "endpointsAsk");
        check("the button says what it asks", ask.getText().toLowerCase(java.util.Locale.ROOT).contains("door"));
        check("and says in its tooltip that it calls none of them",
              ask.getTooltip() != null && ask.getTooltip().getText().contains("calls none"));
        // NOTHING IS CLAIMED BEFORE IT IS ASKED. A panel that showed a verdict column filled in from
        // the catalogue would be presenting a declaration as a measurement, which is the confusion the
        // whole tab exists to end.
        boolean emptyUntilAsked = true;
        for (Object row : list.getItems())
            if (!((java.util.Map<?, ?>) field(app, "doorByAddress")).isEmpty())
                emptyUntilAsked = false;
        check("and no verdict is shown until the door has answered", emptyUntilAsked);

        section("An answer fills the column, and the panel says who it was asked as");
        // A SYNTHETIC ANSWER, because this suite has no server. What it exercises is the window's half
        // -- the label, the column, and the forgetting -- while the reading of a real reply is
        // EntryGuardReportCheck's and the reply itself is judged by endpoints --run against staging.
        all.setSelected(true);
        call(app, "showEndpointList");
        settle(stage);
        String refusedAddress = ((Endpoints.Declared) list.getItems().get(0)).address();
        String belowAddress = ((Endpoints.Declared) list.getItems().get(1)).address();
        String admittedAddress = ((Endpoints.Declared) list.getItems().get(2)).address();
        // THE THREE STATES THE COLUMN HAS INK FOR. Two of them share their wording, which is why the
        // colours below are looked up by address and not by the text in the cell.
        java.util.Map<String, Object> refusedRow = new java.util.LinkedHashMap<>();
        refusedRow.put("address", refusedAddress);
        refusedRow.put("audience", "bo");
        refusedRow.put("outcome", "caller below declared audience");
        refusedRow.put("refusedNow", true);
        java.util.Map<String, Object> onlyRow = new java.util.LinkedHashMap<>();
        onlyRow.put("address", belowAddress);
        onlyRow.put("audience", "bo");
        onlyRow.put("outcome", "caller below declared audience");
        onlyRow.put("refusedNow", false);
        java.util.Map<String, Object> admittedRow = new java.util.LinkedHashMap<>();
        admittedRow.put("address", admittedAddress);
        admittedRow.put("audience", "public");
        admittedRow.put("outcome", "not refused at entry");
        admittedRow.put("refusedNow", false);
        java.util.Map<String, Object> reply = new java.util.LinkedHashMap<>();
        reply.put("scope", "It is not an authorization.");
        reply.put("guardWired", true);
        reply.put("caller", "anonymous");
        reply.put("enforcing", false);
        reply.put("addresses", List.of(refusedRow, onlyRow, admittedRow));
        reply.put("withheld", 0);
        Object report = org.kadampabookings.kbs.cli.readscope.EntryGuardReport.of(reply);
        call(app, "showDoorAnswer", report, "no session at all");
        settle(stage);
        Label doorText = (Label) field(app, "endpointsDoor");
        // WHO ASKED IS PART OF THE ANSWER. A verdict with no caller on it is a sentence about nobody,
        // and this panel can be looking at one caller while the header names another.
        check("the summary names the caller it was asked as",
              doorText.getText().contains("asked as") && doorText.getText().contains("no session at all"));
        check("and carries the counts", doorText.getText().contains("caller below declared audience"));
        check("and prints the scope sentence rather than leaving it to documentation",
              doorText.getText().contains("It is not an authorization."));

        // FORCES CSS AND LAYOUT, as DomainRowCheck's note explains: without it the table holds items
        // and no cells, and a column checked before layout reads as empty whatever it would draw.
        stage.getScene().getRoot().snapshot(null, null);
        boolean drawn = false;
        for (Node cell : list.lookupAll(".table-cell"))
            if (cell instanceof javafx.scene.control.TableCell<?, ?> tableCell
                && "caller below declared audience".equals(tableCell.getText()))
                drawn = true;
        check("the verdict is drawn in the table beside the declared audience", drawn);

        section("The ink says what the door is DOING, and never that a caller is safe");
        java.util.Map<String, String> inkByAddress = new java.util.HashMap<>();
        for (Node cell : list.lookupAll(".table-cell"))
            if (cell instanceof javafx.scene.control.TableCell<?, ?> tableCell
                && tableCell.getItem() instanceof Endpoints.Declared itsRow)
                inkByAddress.put(itsRow.address(), tableCell.getStyle());
        String shut = Theme.css(Theme.shutMark());
        String information = Theme.css(Theme.unjudged());
        String open = Theme.css(Theme.openMark());
        check("a door that IS refusing this caller is red, the colour shutMark is documented for",
              inkByAddress.getOrDefault(refusedAddress, "").contains(shut));
        // THE DISTINCTION THE WHOLE COLUMN EXISTS FOR. While the stage observes, every address comes
        // back refusedNow=false; red on these would report a refusal that is not happening.
        check("one that merely sits below the audience is NOT red -- nothing is refusing it yet",
              !inkByAddress.getOrDefault(belowAddress, "").contains(shut)
              && inkByAddress.getOrDefault(belowAddress, "").contains(information));
        // NO GREEN ANYWHERE. openMark means "a root the caller COULD read"; the door is a floor, and
        // some addresses it admits are writes. A green cell would read as "safe for this caller".
        check("and an admitted address takes no ink at all, least of all the open green",
              inkByAddress.getOrDefault(admittedAddress, "x").isBlank());
        boolean noGreen = true;
        for (String ink : inkByAddress.values())
            if (ink != null && ink.contains(open))
                noGreen = false;
        check("no cell in the column is painted the open-padlock green", noGreen);

        // THE REGISTRY BLOCK -- the half of the door's answer that says what the server actually
        // REGISTERED at boot, against the catalogue it loaded. Nothing in this suite asserted it until
        // 2026-12-16: the reading is EntryGuardReportCheck's, but whether the WINDOW puts it on screen
        // was covered by nothing, so the panel could have stopped showing the one line that reveals a
        // declared endpoint which never came up, and every check here would have stayed green.
        java.util.Map<String, Object> withRegistry = new java.util.LinkedHashMap<>(reply);
        withRegistry.put("registered", List.of(
            refusedAddress + " -> one.example.RefusedEndpoint",
            admittedAddress + " -> one.example.AdmittedEndpoint",
            "a/nowhere/declared -> one.example.StrangerEndpoint"));
        withRegistry.put("registeredByOverload", List.of("bus/isCallPending"));
        call(app, "showDoorAnswer",
             org.kadampabookings.kbs.cli.readscope.EntryGuardReport.of(withRegistry), "a back office");
        settle(stage);
        check("the panel shows the registry, counted by class and by overload",
              doorText.getText().contains("registry")
              && doorText.getText().contains("3 by class + 1 by overload"));
        // THE POINT OF THE WORDING. Read as a repository-against-live diff, this line would say the
        // working tree agrees with production, which it never claimed and cannot know.
        check("and names the catalogue it compared against, which is the server's own",
              doorText.getText().contains("the catalogue this server loaded"));
        check("a declared address the server never registered is named, not merely counted",
              doorText.getText().contains("declared, NOT registered: " + belowAddress));
        check("and so is an address the server registered under no declaration at all",
              doorText.getText().contains("registered, NOT declared: a/nowhere/declared"));

        // THE OTHER HALF, and the dangerous one: a caller shown no registry must be told it was not
        // shown one. Silence here reads as agreement -- the panel would look exactly as it does when
        // the server registered precisely what it declared.
        call(app, "showDoorAnswer",
             org.kadampabookings.kbs.cli.readscope.EntryGuardReport.of(reply), "no session at all");
        settle(stage);
        check("a caller shown no registry is told so, and is not told anything agrees",
              doorText.getText().contains("not shown to this caller")
              && !doorText.getText().contains("agrees with the catalogue"));

        // DRIVEN THROUGH THE PICKER, not by calling the method. Calling it directly passed while the
        // line that calls it was deleted from the picker's handler -- every check in this suite still
        // green -- so the method was covered and the thing that invokes it was not. ComboBox fires its
        // action handler SYNCHRONOUSLY from setValue, as that handler's own comment says, which is what
        // makes the real path reachable from here.
        @SuppressWarnings("unchecked")
        javafx.scene.control.ComboBox<Object> picker =
            (javafx.scene.control.ComboBox<Object>) field(app, "slotPicker");
        // A REAL TRANSITION. The window already selects the anonymous row at startup, so setting it
        // again changes nothing and ComboBox fires no action at all -- the first attempt at this check
        // failed for that reason and not because the wiring was missing. Anonymous to a signed-in slot
        // is the switch an operator actually makes.
        Object anonymousRow = WindowCheckSupport.staticField(KbsCliUiApplication.class, "ANONYMOUS");
        Object slotRow = backOfficeSlot();
        picker.getItems().setAll(anonymousRow, slotRow);
        picker.setValue(slotRow);
        settle(stage);
        check("and moving the caller picker takes the answer away again",
              ((java.util.Map<?, ?>) field(app, "doorByAddress")).isEmpty()
              && doorText.getText().contains("Ask the door again"));

        section("The box above the table narrows it, over the name and the address");
        javafx.scene.control.TextField filter =
            (javafx.scene.control.TextField) field(app, "endpointFilter");
        all.setSelected(true);
        call(app, "showEndpointList");
        settle(stage);
        int whole = list.getItems().size();
        filter.setText("payment");
        settle(stage);
        check("typing a word narrows it: " + list.getItems().size() + " of " + whole,
              list.getItems().size() > 0 && list.getItems().size() < whole);
        boolean everyRowCarriesIt = true;
        for (Endpoints.Declared row : list.getItems())
            everyRowCarriesIt &= (((String) call(app, "endpointName", row)) + " " + row.address())
                .toLowerCase().contains("payment");
        check("and every row left carries it in its name or its address", everyRowCarriesIt);

        // THE ADDRESS IS HALF THE FILTER AND IS NOT A COLUMN. The table draws the address's LAST WORD
        // and calls it the operation; a search for the service it belongs to is the reason the whole
        // address is read, and it is also the one way a row can arrive with no visible reason.
        filter.setText("securitywatch");
        settle(stage);
        int byService = list.getItems().size();
        check("a service name finds every operation under it: " + byService, byService > 0);
        long named = 0;
        for (Endpoints.Declared row : list.getItems())
            if (((String) call(app, "endpointName", row)).toLowerCase().contains("securitywatch"))
                named++;
        check("  and none of them carries it in the name the table draws", named == 0);
        Label counted = (Label) field(app, "endpointsCount");
        check("the count line says it is showing a part: " + counted.getText(),
              counted.getText().startsWith("Showing " + byService + " — "));
        // AND HOW EACH ROW GOT IN, which is what makes a result accountable rather than merely short.
        // Computed here from the items rather than copied from the line, so the two have to agree
        // about a number neither of them can see.
        check("  and how many came in by name rather than by address: " + named + " of " + byService,
              counted.getText().contains(named + " by name, " + (byService - named) + " by address."));

        // NOT THE SUMMARY, and this is the assertion that pins the narrowing. It read the summary
        // once: "check" returned eighteen rows, sixteen of them matched on sentences describing what
        // each operation checks, and nothing on screen accounted for them. A result a reader cannot
        // explain is worse than a narrow one, because it cannot be told from a broken filter.
        // The word is a guard's class name, not an everyday one: this read "guest" until loadSameGuests
        // arrived and carried it in an address, which turned a correct filter red.
        String onlyInSummaries = "routeaccessguard";
        check("that word is in a summary and in no address, so an empty table means something",
              Endpoints.catalogue().stream().anyMatch(row -> row.summary().toLowerCase().contains(onlyInSummaries))
              && Endpoints.catalogue().stream().noneMatch(row -> row.address().toLowerCase().contains(onlyInSummaries)));
        filter.setText(onlyInSummaries);
        settle(stage);
        check("a word that appears only in the summaries finds nothing: " + list.getItems().size(),
              list.getItems().isEmpty());
        check("  and the empty table says why rather than looking like a catalogue without those rows",
              list.getPlaceholder() instanceof Label none
              && none.getText().toLowerCase().contains("no operation matches"));

        // AND THE WHOLE OF IT BACK. A filter that cannot be undone is a panel that quietly lies about
        // how much the catalogue has in it from then on.
        filter.setText("");
        settle(stage);
        check("clearing it gives the catalogue back: " + list.getItems().size(),
              list.getItems().size() == whole);
        check("and the count line stops claiming a part: " + counted.getText(),
              !counted.getText().startsWith("Showing"));
        all.setSelected(false);
        call(app, "showEndpointList");
        settle(stage);

        section("A caller kind reads as a phrase, and says how much of the run applies");
        for (Endpoints.CallerKind kind : Endpoints.CallerKind.values()) {
            String phrase = (String) call(app, "callingAs", kind);
            check("a " + kind.label() + " reads as a sentence: " + phrase,
                  phrase != null && phrase.startsWith("Calling"));
            // "member" and "guest" take an article; "anonymous" does not, and the first version
            // wrote "as a anonymous" from the column label.
            check("  with no column label wearing an article: " + phrase,
                  !phrase.contains("a anonymous"));
        }
        Label caller = (Label) field(app, "endpointsCaller");
        check("the panel says who a run would go out as: " + caller.getText(),
              caller.getText() != null && !caller.getText().isBlank());

        section("Nothing has been run, and the panel says so rather than looking clean");
        ListView<String[]> results = (ListView<String[]>) field(app, "endpointChecks");
        check("no rows", results.getItems().isEmpty());
        check("and a placeholder that says why, not an empty box",
              results.getPlaceholder() instanceof Label said
              && said.getText().toLowerCase().contains("nothing run"));

        section("Calling one asks for exactly what it takes, and the credential as a credential");
        // THE SPEC IS Endpoints', shared with the command line, so the window cannot ask for three
        // values at an endpoint that unpacks four — the server answers a wrong shape with one word.
        for (Endpoints.Endpoint endpoint : Endpoints.ENDPOINTS) {
            Alert dialog = (Alert) call(app, "callDialog", endpoint, Endpoints.CallerKind.MEMBER);
            List<String> labels = textOf(dialog.getDialogPane());
            boolean asksAll = true;
            for (Endpoints.Argument argument : Endpoints.argumentsOf(endpoint))
                asksAll &= labels.contains(argument.label());
            check(endpoint.name() + " asks for all " + Endpoints.argumentsOf(endpoint).size()
                  + " values it takes", asksAll);
            check("  and names the bus address it would call", labels.contains(endpoint.address()));
            check("  and who it would go out as",
                  dialog.getHeaderText().contains("member"));
            // A PasswordField for the cart uuid, a TextField for everything else: the uuid is the whole
            // of a guest's claim to those bookings, and the command line asks for it at a prompt for
            // the same reason — so it stays out of the shell's history.
            long masked = dialog.getDialogPane().lookupAll(".password-field").size();
            long secrets = Endpoints.argumentsOf(endpoint).stream().filter(Endpoints.Argument::secret).count();
            check("  " + secrets + " of its values are credentials, and " + masked + " field(s) mask what is typed",
                  masked == secrets);
            dialog.close();
        }

        section("A credential does not outlive the dialog");
        Alert cart = (Alert) call(app, "callDialog", Endpoints.CART_PENDING_BOOKINGS,
                                  Endpoints.CallerKind.GUEST);
        javafx.scene.control.PasswordField secret = (javafx.scene.control.PasswordField)
            cart.getDialogPane().lookupAll(".password-field").iterator().next();
        // SHOWN AND THEN CLOSED, the way a reader leaves one: the clearing hangs off the dialog's own
        // hidden event, and hiding the underlying stage behind its back does not fire it.
        cart.show();
        secret.setText("not-a-real-uuid");
        check("something was typed into it", !secret.getText().isEmpty());
        cart.close();
        settle(stage);
        check("and closing the dialog clears it: \"" + secret.getText() + "\"", secret.getText().isEmpty());

        section("Its quiet text is the THEME's quiet, not the one it was built under");
        // A style string is baked in when the label is built, and the window starts light. The panel's
        // explanation and its caller line kept #555555 on the dark #3c3f41 — 1.42:1, measured off a
        // screenshot — which is the same failure Theme.muted()'s own javadoc records.
        boolean wasDark = Theme.DARK.get();
        Theme.DARK.set(true);
        call(app, "restyleChrome");
        settle(stage);
        String darkMuted = Theme.muted();
        // THE EXPLANATION LEFT THIS SET on 2026-12-15 and is asked the opposite question now: it is a
        // whole tab of prose, so it takes the PLAIN ink and has no baked style to go stale. The guard
        // itself stays, re-pointed at the labels that are still quiet -- the bug it was written for
        // (a style string built under one theme, kept under the other) is theirs as much as it ever
        // was, and deleting the section along with the label would have taken the guard with it.
        Label note = (Label) field(app, "endpointsNote");
        check("the explanation carries no baked muted style at all: \"" + note.getStyle() + "\"",
              !note.getStyle().contains(darkMuted) && !note.getStyle().contains("#555555"));
        stage.getScene().getRoot().snapshot(null, null);
        check("and resolves to the dark theme's plain ink: " + note.getTextFill(),
              Theme.plain().equals(note.getTextFill()));
        check("the caller line is still quiet, in THIS theme's quiet: " + caller.getStyle(),
              caller.getStyle().contains(darkMuted));
        check("and not the light theme's #555555", !caller.getStyle().contains("#555555"));
        // AND THE DRILL-DOWN, which stopped baking an ink on 2026-12-15 and is therefore asked a
        // stronger question than it used to be. It was a VBox of labels each carrying the quiet ink in
        // a style string, correct only while something remembered to rebuild it on a flip; its lines
        // now carry no fill at all and take the plain ink from the sheet, which is re-resolved by the
        // flip itself. So: no baked ink anywhere in it, and the right one resolved regardless.
        list.getSelectionModel().select(list.getItems().stream()
            .filter(Endpoints.Declared::callable).findFirst().orElseThrow());
        settle(stage);
        stage.getScene().getRoot().snapshot(null, null);
        int lines = 0;
        boolean noneBaked = true, allPlain = true;
        for (Node piece : detail.getChildren())
            if (piece instanceof Label line && !line.getStyle().contains("bold")) {
                lines++;
                noneBaked &= !line.getStyle().contains("-fx-text-fill");
                allPlain &= Theme.plain().equals(line.getTextFill());
            }
        check("the drill-down built its lines: " + lines, lines > 0);
        check("none of them bakes an ink into a style string", noneBaked);
        check("and every one resolves to the dark theme's plain ink, with no rebuild asked for",
              allPlain);
        Theme.DARK.set(false);
        call(app, "restyleChrome");
        settle(stage);
        check("and back the other way when the theme goes light: " + caller.getStyle(),
              caller.getStyle().contains(Theme.muted()));
        stage.getScene().getRoot().snapshot(null, null);
        check("while the explanation follows the theme through the sheet, not a style string: "
              + note.getTextFill(), Theme.plain().equals(note.getTextFill()));
        Theme.DARK.set(wasDark);
        call(app, "restyleChrome");

        section("A run of one at a time");
        // The flag is read in the method, not left to the button: a disabled button is a statement
        // about the last time something called sync, and two runs share one connection.
        WindowCheckSupport.set(app, "endpointsRunning", true);
        call(app, "runEndpointChecks");
        settle(stage);
        Label progress = (Label) field(app, "endpointsProgress");
        check("a second run is refused while one is in flight: " + progress.getText(),
              progress.getText() != null && progress.getText().startsWith("✖"));
        check("and says why — they share a connection",
              progress.getText().contains("connection"));
        WindowCheckSupport.set(app, "endpointsRunning", false);

        // AND PUT THE RAIL BACK. Opening a tool writes it into the remembered layout, which outlives
        // this process: the next check in the suite opened on Endpoints and found no class list, which
        // is how this was noticed. A check that moves remembered state restores it.
        ((ToggleButton) field(app, "domainTool")).fire();
        settle(stage);
        check("the panel is left as it was found, on Domain",
              "domain".equals(field(app, "openPanel")));
    }

    /** Every label's words under a node. */
    private static List<String> textOf(Node under) {
        List<String> said = new ArrayList<>();
        for (Node piece : under.lookupAll(".label"))
            if (piece instanceof Label label && label.getText() != null)
                said.add(label.getText());
        return said;
    }

    /** A live back-office slot, wrapped as the window's own private Caller, as CensusFollowsSessionCheck does. */
    private static Object backOfficeSlot() throws Exception {
        String host = "wss://example.invalid:443";
        dev.webfx.stack.db.query.cli.SessionCache.Entry entry =
            new dev.webfx.stack.db.query.cli.SessionCache.Entry("not-a-token", "bo@example.invalid",
                dev.webfx.stack.db.query.cli.Audience.BACK_OFFICE, host, System.currentTimeMillis());
        dev.webfx.stack.db.query.cli.SessionCache.Identity identity =
            new dev.webfx.stack.db.query.cli.SessionCache.Identity(entry.username(),
                dev.webfx.stack.db.query.cli.Audience.BACK_OFFICE, host, entry.storedAtMillis());
        dev.webfx.stack.db.query.cli.SessionCache.Slot slot =
            new dev.webfx.stack.db.query.cli.SessionCache.Slot("bo", false, entry, identity);
        Class<?> callerClass = Class.forName(KbsCliUiApplication.class.getName() + "$Caller");
        Class<?> kindClass = Class.forName(KbsCliUiApplication.class.getName() + "$Kind");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object kindSlot = Enum.valueOf((Class) kindClass, "SLOT");
        java.lang.reflect.Constructor<?> constructor = callerClass.getDeclaredConstructor(
            String.class, dev.webfx.stack.db.query.cli.SessionCache.Slot.class, boolean.class, kindClass);
        constructor.setAccessible(true);
        return constructor.newInstance("bo", slot, false, kindSlot);
    }

    private static void settle(Stage stage) {
        for (int i = 0; i < 6; i++)
            stage.getScene().getRoot().snapshot(null, null);
    }
}
