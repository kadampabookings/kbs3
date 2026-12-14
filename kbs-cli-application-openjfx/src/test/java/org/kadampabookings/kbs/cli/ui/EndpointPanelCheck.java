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
        check("the drill-down carries three views of one selection: " + tabs,
              tabs.equals(List.of("Endpoint", "Checks", "About")));
        // UNCLOSABLE: they are views, not documents, and a tab shut by accident has no way back short
        // of restarting the window.
        check("none of the three can be closed",
              drill.getTabClosingPolicy() == javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
        // THE EXPLANATION MOVED, AND DID NOT SHRINK ON THE WAY. It was six wrapped lines above the list
        // and is now behind the third tab; a check that it is still REACHABLE is what stops "it was in
        // the way" from quietly becoming "it was deleted". Asked of the node, not of a copy of the
        // words, so it is the panel's own label that has to be in there.
        check("and the About tab still holds the panel's own explanation",
              drill.getTabs().get(2).getContent().lookupAll(".label").contains(field(app, "endpointsNote")));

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
        filter.setText("guest");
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
        Label note = (Label) field(app, "endpointsNote");
        check("the explanation takes the dark theme's muted ink: " + note.getStyle(),
              note.getStyle().contains(darkMuted));
        check("and not the light theme's #555555", !note.getStyle().contains("#555555"));
        check("the caller line too: " + caller.getStyle(), caller.getStyle().contains(darkMuted));
        // AND THE DRILL-DOWN, which is not a cell and not a kept label: a VBox of labels built once
        // per selection, each with the quiet ink baked into a style string. Nothing redraws it on a
        // flip unless restyleChrome rebuilds it, which is what this asks.
        list.getSelectionModel().select(list.getItems().stream()
            .filter(Endpoints.Declared::callable).findFirst().orElseThrow());
        call(app, "restyleChrome");
        settle(stage);
        boolean quietIsDark = false;
        for (Node piece : detail.getChildren())
            quietIsDark |= piece instanceof Label line && line.getStyle().contains(darkMuted);
        check("and the drill-down's own lines, rebuilt in the theme it is now in", quietIsDark);
        Theme.DARK.set(false);
        call(app, "restyleChrome");
        settle(stage);
        check("and back the other way when the theme goes light: " + note.getStyle(),
              note.getStyle().contains(Theme.muted()));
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

    private static void settle(Stage stage) {
        for (int i = 0; i < 6; i++)
            stage.getScene().getRoot().snapshot(null, null);
    }
}
