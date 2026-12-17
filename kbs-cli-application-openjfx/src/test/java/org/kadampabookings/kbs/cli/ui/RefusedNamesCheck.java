package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The warning about a statement that parses and will still be refused: it names something this session
 * cannot read.
 *
 * <p>The window already paints those names red. What it did not do was say anything when Run was pressed
 * on them - so the statement went, the server refused it, and wrote the refusal into the same log the
 * read census reads. A typo and a closed root cost the same there.
 *
 * <p>The checks below run as the window's default caller, a signed-out visitor, against the declaration
 * built into this build: Event and Organization are public, Document and History are not. If that
 * declaration changes, these change with it - which is the point, since the warning is only ever as good
 * as the declaration behind it.
 */
public final class RefusedNamesCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("RefusedNamesCheck", RefusedNamesCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();
        app.unparsedApproval = (refusal, which) -> true;

        section("What a statement names that this session cannot read");
        check("a public class draws nothing: Event",
              app.refusedNamesIn("select id, name from Event").isEmpty());
        List<String> backOffice = app.refusedNamesIn("select id from Mail where letter=26961");
        check("a back-office class is named: " + backOffice,
              backOffice.size() == 1 && backOffice.get(0).startsWith("Mail ")
              && backOffice.get(0).contains("tier does not read it"));
        // BOUNDED IS NOT SHUT, and the warning gets that right for free by asking the same question the
        // colouring asks. Document is declared `reviewed` with bounded `yes` - a caller with no session
        // must bind, but it may read - so it is not red, and claiming it would be refused would be wrong.
        check("a class a visitor may read when bound is not called refused",
              app.refusedNamesIn("select id from Document where event=1857").isEmpty());
        // ONE PROBLEM, NOT TWO: the class is shut, so its staff-only column is not listed beside it.
        List<String> both = app.refusedNamesIn("select comment from History order by id desc");
        check("a column of a shut class is not named a second time: " + both,
              both.size() == 1 && both.get(0).startsWith("History "));
        // A FIELD ON A PUBLIC CLASS, which is the case the class walk alone would miss: Organization is
        // readable and this column is not, so the whole read is refused over one name.
        List<String> column = app.refusedNamesIn("select bunnyApiKey from Organization");
        check("a refused column is named with its owner: " + column,
              column.size() == 1 && column.get(0).startsWith("Organization.bunnyApiKey")
              && column.get(0).contains("refuses this caller"));
        // ONCE EACH. A class named four times is one thing to be told, not four.
        check("a name repeated is reported once",
              app.refusedNamesIn("select id from Mail where id in (select id from Mail)").size() == 1);

        section("What it stays out of");
        check("a call names nothing, parser or no parser",
              app.refusedNamesIn("call claimable-bookings('audio')").isEmpty());
        check("nor does a transaction command", app.refusedNamesIn("begin").isEmpty());
        check("nor does an empty statement or a null one",
              app.refusedNamesIn("").isEmpty() && app.refusedNamesIn("   ").isEmpty()
              && app.refusedNamesIn(null).isEmpty());
        // Both callers blank comments before this is reached, so a name inside one is already spaces.
        check("a name written in a comment is not a name the statement uses",
              app.refusedNamesIn("select id from Event -- unlike Document").isEmpty());

        section("Run honours the answer, and Analyze asks the same question");
        Class<?> chosenType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Chosen");
        Constructor<?> makeChosen = chosenType.getDeclaredConstructor(String.class, String.class);
        makeChosen.setAccessible(true);
        Method bind = KbsCliUiApplication.class.getDeclaredMethod("bind", chosenType, String[].class);
        bind.setAccessible(true);
        Object shutOne = makeChosen.newInstance("select id from Mail where id=1", "");
        Object openOne = makeChosen.newInstance("select id from Event where id=1", "");

        AtomicReference<List<String>> asked = new AtomicReference<>();
        app.refusedNamesApproval = (shut, which) -> { asked.set(shut); return false; };
        check("cancelling stops it: nothing was bound",
              bind.invoke(app, new Object[]{shutOne, null}) == null);
        check("and the question carried the names: " + asked.get(),
              asked.get() != null && asked.get().get(0).startsWith("Mail "));

        asked.set(null);
        app.refusedNamesApproval = (shut, which) -> { asked.set(shut); return true; };
        check("sending anyway binds it, because the declaration here may not be the server's",
              bind.invoke(app, new Object[]{shutOne, null}) != null && asked.get() != null);

        asked.set(null);
        app.refusedNamesApproval = (shut, which) -> { asked.set(shut); return false; };
        check("a statement naming nothing shut is never asked about",
              bind.invoke(app, new Object[]{openOne, null}) != null && asked.get() == null);

        DqlEditor box = (DqlEditor) field(app, "statementBox");
        box.clear();
        box.appendStatement("select comment from History order by id desc");
        Label status = (Label) field(app, "status");
        status.setText("untouched");
        asked.set(null);
        Method analyze = KbsCliUiApplication.class.getDeclaredMethod("analyzeStatement");
        analyze.setAccessible(true);
        analyze.invoke(app);
        check("Analyze asked before arming anything: " + asked.get(),
              asked.get() != null && asked.get().get(0).startsWith("History "));
        check("and cancelling left it where it was", "untouched".equals(status.getText()));

        section("What that dialog says");
        Method build = KbsCliUiApplication.class.getDeclaredMethod("refusedNamesDialog", List.class,
                                                                   String.class);
        build.setAccessible(true);
        Alert one = (Alert) build.invoke(app, List.of("Document — this caller's tier does not read it"),
                                         " · statement 2 of 3");
        String said = one.getContentText();
        check("the header names the trouble: " + one.getHeaderText(),
              "This statement names what this session cannot read".equals(one.getHeaderText()));
        // WHO IT IS RED FOR. The same statement is refused as one caller and served as another, so a
        // warning that did not say which would send somebody looking for a fault in their statement.
        check("it says which caller it judged for", said.startsWith("As a signed-out visitor,"));
        check("it lists the name it found", said.contains("Document — this caller's tier"));
        check("and says what the server will do with it", said.contains("will refuse the read"));
        check("it admits the declaration here may not be the server's",
              said.contains("declaration built into it") && said.contains("can be wrong about this"));
        check("the statement's label gets its own line", said.endsWith("\n\nstatement 2 of 3"));

        // A HANDFUL, NOT A CATALOGUE: a statement naming thirty shut things has one problem, not thirty.
        List<String> many = List.of("A — x", "B — x", "C — x", "D — x", "E — x",
                                    "F — x", "G — x", "H — x", "I — x");
        String crowd = ((Alert) build.invoke(app, many, "")).getContentText();
        check("six are shown and the rest are counted",
              crowd.contains("F — x") && !crowd.contains("G — x")
              && crowd.contains("and 3 more"));

        // ONE ENDING, SHARED. Both warnings carry the same sentence about the server and the same two
        // buttons; written twice they would have drifted the first time either was reworded.
        Method unparsed = KbsCliUiApplication.class.getDeclaredMethod("unparsedDialog", String.class,
                                                                      String.class);
        unparsed.setAccessible(true);
        Alert other = (Alert) unparsed.invoke(app, "anything at all", "");
        ButtonType sendAnyway = KbsCliUiApplication.sendAnywayIn(one);
        check("the same two buttons as the parse warning",
              one.getButtonTypes().size() == 2 && sendAnyway != null
              && "Send anyway".equals(sendAnyway.getText())
              && other.getButtonTypes().size() == 2);
        check("and Cancel carries the return key here too",
              ((javafx.scene.control.Button) one.getDialogPane().lookupButton(ButtonType.CANCEL))
                  .isDefaultButton()
              && !((javafx.scene.control.Button) one.getDialogPane().lookupButton(sendAnyway))
                      .isDefaultButton());
    }
}
