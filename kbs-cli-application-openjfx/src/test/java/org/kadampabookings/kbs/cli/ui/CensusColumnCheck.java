package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.util.ArrayList;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The Domain panel's census column: whose answers it shows, and how much of the model it claims to judge.
 *
 * <p>Builds the REAL application rather than a reconstruction of it — the wiring between the selector, the
 * legend and the cells is the subject, and a harness that rebuilt the three would be asserting about
 * itself. {@code docs/guides/headless-javafx-checks.md} says what makes that possible without a display.
 *
 * <h3>The legend's numbers are derived, not pasted</h3>
 *
 * <p>Writing "125 of 137" here would pin a sentence to the day somebody classified the last table: the
 * next row added to {@code domain-class-visibility.tsv} would turn a correct window red. What the check
 * asserts instead is the RULE — a visitor's judged roots are the declared ones that are not {@code
 * reviewed}, a client's are the {@code none}/{@code server} tier — computed from the same declaration the
 * window reads, so the two can disagree and only one of them can be right.
 *
 * @author Claude Code
 */
public final class CensusColumnCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("CensusColumnCheck", CensusColumnCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);

        section("The caller selector offers what was swept, and nothing typed in");
        @SuppressWarnings("unchecked")
        ComboBox<String> caller = (ComboBox<String>) WindowCheckSupport
            .callerCombo(stage.getScene().getRoot());
        check("the Domain panel has a caller selector", caller != null);
        if (caller == null)
            return;
        ComboBox<?> server = WindowCheckSupport.serverCombo(stage.getScene().getRoot(), caller);
        check("and the window has a server box", server != null);
        if (server == null)
            return;
        @SuppressWarnings("unchecked")
        ComboBox<String> serverBox = (ComboBox<String>) server;
        // A HOST, not a connection. Choosing one makes the window read that host's RECORDED census off
        // the disk; nothing is asked of any server here and nothing is signed in.
        serverBox.setValue("wss://staging.kadampabookings.org");

        List<String> items = new ArrayList<>();
        caller.getItems().forEach(item -> items.add(String.valueOf(item)));
        check("the visitor is always offered, whatever a census holds: " + items,
              items.contains(KbsCliUiApplication.VISITOR_ITEM));

        section("The legend says how much of the model is judged, and why the rest is not");
        ListView<?> list = WindowCheckSupport.classList(stage.getScene().getRoot());
        check("the class list is findable", list != null);
        Label legend = WindowCheckSupport.legend(stage.getScene().getRoot());
        check("there is a legend", legend != null);
        if (legend == null || list == null)
            return;

        VisibilityDeclaration declaration = VisibilityDeclaration.bundled();
        int roots = list.getItems().size();
        check("the model loaded — a process that never booted reports zero roots and no reason",
              roots > 100);

        int judgedForAVisitor = 0, judgedForAnArmlessClient = 0, judgedForABackOffice = 0;
        for (Object item : list.getItems())
            if (item instanceof dev.webfx.stack.orm.domainmodel.DomainClass domainClass) {
                String name = domainClass.getName();
                VisibilityDeclaration.Entry entry = declaration.entryFor(name);
                if (entry != null && entry.read() != VisibilityDeclaration.Audience.REVIEWED)
                    judgedForAVisitor++;
                if (declaration.judgesClients(name))
                    judgedForAnArmlessClient++;
                if (declaration.judgesClients(name, VisibilityDeclaration.Arm.BACK_OFFICE))
                    judgedForABackOffice++;
            }

        caller.getSelectionModel().select(KbsCliUiApplication.VISITOR_ITEM);
        check("for the visitor it is every declared root that is not `reviewed` — "
              + judgedForAVisitor + " of " + roots + ": " + legend.getText(),
              legend.getText().startsWith(judgedForAVisitor + " of " + roots));
        String visitorLegend = legend.getText();

        // ASSERTED, not skipped when absent. The runner seeds a census of its own into the temporary
        // conf directory precisely so this case runs everywhere; if the slot is missing, the seed is
        // what is broken, and a check that quietly asserted nothing instead would hide that.
        check("the seeded census's signed-in slots are offered: " + items,
              items.contains("bo") && items.contains("fo"));
        if (!items.contains("bo") || !items.contains("fo"))
            return;

        // THE SEEDED CENSUS CARRIES AN ARM FOR `bo` AND NOT FOR `fo`, so one file exercises both
        // halves: what an arm buys, and what its absence costs.
        caller.getSelectionModel().select("bo");
        // Kept for the last check: since DevIssue moved super -> bo (2026-12-06) no class is declared
        // `super`, so a back-office arm judges exactly the roots a visitor does and the two COUNTS are
        // rightly equal. What must still differ is the legend the selector shows.
        String backOfficeLegend = legend.getText();
        check("with the arm confirmed it is every tier but `reviewed` and `super` — "
              + judgedForABackOffice + " of " + roots + ": " + legend.getText(),
              legend.getText().startsWith(judgedForABackOffice + " of " + roots));
        check("and the legend names the arm beside the slot", legend.getText().contains("bo (bo)"));
        check("and says which two tiers are left", legend.getText().contains("`super`"));
        check("and an arm with no recorded time judges everything in the file, so nothing is held back",
              !legend.getText().contains("before that arm was proved"));

        // THE ONE PLACE THE NUMBER AND THE COLUMN CAN DISAGREE. `super`'s arm was proved AFTER its
        // Event count was taken, so that answer falls back to the tier that needs no arm and its cell
        // shows the unjudged mark under a legend that counted it. The legend has to name the gap: a
        // count that quietly included it would be the stale-answer trap the timestamp exists to stop.
        caller.getSelectionModel().select("super");
        check("an answer older than the arm is named rather than silently counted: " + legend.getText(),
              legend.getText().contains("1 answer was recorded before that arm was proved"));
        check("and the legend says what to do about it",
              legend.getText().contains("re-record"));

        caller.getSelectionModel().select("fo");
        check("with NO arm recorded it falls back to the tier that needs none — "
              + judgedForAnArmlessClient + " of " + roots + ": " + legend.getText(),
              legend.getText().startsWith(judgedForAnArmlessClient + " of " + roots));
        check("and it says the census is what is missing, not the rule",
              legend.getText().contains("recorded no arm")
              && legend.getText().contains("only `none` and `server`"));
        check("an arm therefore judges strictly MORE than no arm",
              judgedForABackOffice > judgedForAnArmlessClient);
        check("and both differ from the visitor's legend — a selector that changed nothing would read"
              + " exactly like one that works",
              judgedForAVisitor != judgedForAnArmlessClient
              && !backOfficeLegend.equals(visitorLegend));
        caller.getSelectionModel().select(KbsCliUiApplication.VISITOR_ITEM);
    }
}
