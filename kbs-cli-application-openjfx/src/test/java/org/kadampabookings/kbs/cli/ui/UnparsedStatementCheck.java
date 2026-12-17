package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The question asked before a statement nobody can parse is sent to a server that will log it.
 *
 * <p>Reported from production: statements typed against it left "Unable to resolve reference" lines in
 * the server's log, and those lines sit in the same place the read census looks for genuine refusals -
 * so a morning of typos reads there like a morning of a caller being told no. The window holds the whole
 * domain model and parses with the SAME parser the server runs, so it knew every one of them was wrong
 * before it sent it, and said nothing.
 *
 * <p>The dialog itself is not exercised here - a question nobody can answer never returns, and these
 * checks run headless. What is exercised is the pair that matters: which statements are asked about, and
 * whether Run and Analyze honour the answer. A gate that asks and sends regardless looks identical from
 * outside, which is what {@code unparsedApproval} exists to make visible.
 */
public final class UnparsedStatementCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("UnparsedStatementCheck", UnparsedStatementCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();
        // THE OTHER WARNING, ANSWERED. This check is about the parse one; the window also asks about
        // names the session cannot read (RefusedNamesCheck), and a statement here that happened to name
        // one would stop at a dialog nothing in a headless run can answer.
        app.refusedNamesApproval = (shut, which) -> true;

        section("What the window warns about before sending");
        check("a plain read passes without a word",
              app.parseWarningFor("select id from Document") == null);
        check("so does a write", app.parseWarningFor("update Event set state='OPEN' where id=1") == null);
        check("and a with-query, and a union, and a bound parameter",
              app.parseWarningFor("with r as (select id from Document) select id from r") == null
              && app.parseWarningFor("select id from Document union select id from Document") == null
              && app.parseWarningFor("select id from Document where event=$1") == null);
        // THE PARSER'S OWN SENTENCE, which is also the sentence the server would log. One fact, seen
        // twice, rather than two that have to be matched up by hand afterwards.
        String typo = app.parseWarningFor("select label from Event where labl != null");
        check("a misspelt field is named, by name: " + typo,
              typo != null && typo.contains("labl") && typo.contains("Event"));
        check("a class the model does not hold is caught too",
              app.parseWarningFor("select id from NoSuchClass") != null);
        check("and a statement that stops half way",
              app.parseWarningFor("select id from Document where") != null);

        section("What it stays out of");
        // NOT DQL, AND NOT ITS BUSINESS. The parser refuses both of these on sight, so a gate that did
        // not know about them would ask about every procedure call the operator ever made.
        check("a call is let through, parser or no parser",
              app.parseWarningFor("call claimable-bookings('audio')") == null);
        check("so is a transaction command", app.parseWarningFor("begin") == null);
        // NOTHING TO BE WRONG. An empty box is not a statement somebody got wrong, and the parser says
        // "Couldn't repair and continue parse" about it as readily as about a typo.
        check("an empty statement is not an error", app.parseWarningFor("") == null
              && app.parseWarningFor("   ") == null);
        check("nor is a statement that is only a comment",
              app.parseWarningFor("-- a note to myself") == null);

        section("Run honours the answer, which is the half a dialog cannot show");
        Class<?> chosenType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Chosen");
        Constructor<?> makeChosen = chosenType.getDeclaredConstructor(String.class, String.class);
        makeChosen.setAccessible(true);
        Method bind = KbsCliUiApplication.class.getDeclaredMethod("bind", chosenType, String[].class);
        bind.setAccessible(true);
        Object badOne = makeChosen.newInstance("select unknownColumn from Document", "");
        Object goodOne = makeChosen.newInstance("select id from Document", "");

        AtomicReference<String> asked = new AtomicReference<>();
        app.unparsedApproval = (refusal, which) -> { asked.set(refusal); return false; };
        Object refused = bind.invoke(app, new Object[]{badOne, null});
        check("cancelling stops the statement: nothing was bound", refused == null);
        check("and the question carried the parser's words: " + asked.get(),
              asked.get() != null && asked.get().contains("unknownColumn"));

        asked.set(null);
        app.unparsedApproval = (refusal, which) -> { asked.set(refusal); return true; };
        Object sentAnyway = bind.invoke(app, new Object[]{badOne, null});
        check("sending anyway binds it, because this window's model is not the server's",
              sentAnyway != null);
        check("having asked first", asked.get() != null);

        // THE QUIET PATH, asserted rather than assumed: a tool that asked about every statement would
        // be ignored within a day, and that failure looks like nothing at all from the dialog's side.
        asked.set(null);
        app.unparsedApproval = (refusal, which) -> { asked.set(refusal); return false; };
        Object fine = bind.invoke(app, new Object[]{goodOne, null});
        check("a statement that parses is never asked about", asked.get() == null && fine != null);

        section("What the dialog says, which is the only part of it an operator reads");
        Method build = KbsCliUiApplication.class.getDeclaredMethod("unparsedDialog", String.class, String.class);
        build.setAccessible(true);
        javafx.scene.control.ComboBox<String> serverBox =
            (javafx.scene.control.ComboBox<String>) field(app, "serverBox");
        serverBox.getEditor().setText("kadampabookings.org");
        Alert onProduction = (Alert) build.invoke(app, "Unable to resolve reference 'labl' on class Event",
                                                  " \u00b7 statement 3 of 9");
        String said = onProduction.getContentText();
        check("it leads with the parser's sentence, not a paraphrase of it",
              said.startsWith("Unable to resolve reference 'labl' on class Event"));
        check("the header says where the trouble is, not what to do",
              "This statement does not parse here".equals(onProduction.getHeaderText()));
        check("it names the server the statement is about to go to",
              said.contains("kadampabookings.org"));
        check("on production it says so, in the word that stops somebody mid-reflex",
              said.contains("PRODUCTION") && said.contains("census"));
        check("it admits it can be wrong, which is why there is a second button at all",
              said.contains("may not be the one that server runs"));
        // The separator belongs to the status bar, where that label follows other words.
        check("the statement's label gets its own line, without the status bar's dot",
              said.endsWith("\n\nstatement 3 of 9"));

        serverBox.getEditor().setText("staging.kadampabookings.org");
        String onStaging = ((Alert) build.invoke(app, "Error : Couldn't repair and continue parse", ""))
            .getContentText();
        check("on staging the loud sentence is absent, so it means something on production",
              !onStaging.contains("PRODUCTION") && onStaging.contains("staging.kadampabookings.org"));
        check("and with no statement label there is no empty line waiting for one",
              onStaging.endsWith("so it can be wrong about this."));

        Alert buttons = (Alert) build.invoke(app, "anything at all", "");
        ButtonType sendAnyway = KbsCliUiApplication.sendAnywayIn(buttons);
        check("two buttons, and the other one says what it does: "
              + (sendAnyway == null ? "none" : sendAnyway.getText()),
              buttons.getButtonTypes().size() == 2 && sendAnyway != null
              && "Send anyway".equals(sendAnyway.getText()));
        // THE RETURN KEY GOES TO CANCEL. Whoever sees this pressed Run a moment ago and is waiting for
        // rows; the same reflex on a default Send anyway would send the statement.
        check("Cancel carries the return key",
              ((Button) buttons.getDialogPane().lookupButton(ButtonType.CANCEL)).isDefaultButton());
        check("and Send anyway does not",
              !((Button) buttons.getDialogPane().lookupButton(sendAnyway)).isDefaultButton());

        section("Analyze asks it too, because Analyze also sends the statement");
        // DqlAnalyze.arm puts this very statement on the bus, so an analysis of an unparseable statement
        // is logged at the far end exactly as a Run of it would be. Only the refusing answer is driven
        // here: letting it through would reach for a connection this check has not got.
        DqlEditor box = (DqlEditor) field(app, "statementBox");
        box.clear();
        box.appendStatement("select label from Event where labl != null");
        Label status = (Label) field(app, "status");
        status.setText("untouched");
        asked.set(null);
        Method analyze = KbsCliUiApplication.class.getDeclaredMethod("analyzeStatement");
        analyze.setAccessible(true);
        analyze.invoke(app);
        check("Analyze asked before arming anything: " + asked.get(),
              asked.get() != null && asked.get().contains("labl"));
        check("and cancelling left it where it was", "untouched".equals(status.getText()));

        asked.set(null);
        status.setText("untouched");
        app.unparsedApproval = (refusal, which) -> { asked.set(refusal); return false; };
        check("a call analysed is not asked about either",
              app.parseWarningFor("call claimable-bookings('audio')") == null);
    }
}
