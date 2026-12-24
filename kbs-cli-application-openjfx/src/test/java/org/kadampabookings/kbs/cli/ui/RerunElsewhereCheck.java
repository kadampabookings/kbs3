package org.kadampabookings.kbs.cli.ui;

import org.kadampabookings.kbs.cli.config.StatementHistory;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * Running a recorded statement against a server it was not recorded against: asked for, not refused.
 *
 * <p>It used to be a flat no — one window talks to one server. That rule has not changed, and nothing
 * here happens quietly; what changed is that the window now says what will differ and lets the operator
 * decide. The two things it was standing in the way of are the ordinary ones: rehearsing on staging what
 * is about to run on production, and replaying on staging something production already ran.
 *
 * <p>What the dialog promises is checked here, because every line of it is a difference the operator is
 * accepting: another server, another caller, and values asked for again instead of carried across.
 */
public final class RerunElsewhereCheck {

    private static final String PRODUCTION = "wss://kadampabookings.org:443";
    private static final String STAGING = "wss://staging.kadampabookings.org:443";

    public static void main(String[] args) {
        WindowCheckSupport.run("RerunElsewhereCheck", RerunElsewhereCheck::checks);
    }

    private static StatementHistory.Entry recorded(String server, String statement,
                                                   List<String> parameters) {
        return new StatementHistory.Entry(System.currentTimeMillis(), server, "super",
                                          "bruno@manjushri", "bo", statement, parameters);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();
        app.unparsedApproval = (refusal, which) -> true;
        app.refusedNamesApproval = (shut, which) -> true;

        @SuppressWarnings("unchecked")
        ComboBox<String> serverBox = (ComboBox<String>) field(app, "serverBox");
        serverBox.getEditor().setText(STAGING);
        Label status = (Label) field(app, "status");
        Method rerun = KbsCliUiApplication.class.getDeclaredMethod(
            "rerunFromHistory", StatementHistory.Entry.class, boolean.class);
        rerun.setAccessible(true);

        section("A row from another server is asked about, where it used to be turned away");
        AtomicReference<String> askedAbout = new AtomicReference<>();
        app.elsewhereApproval = (entry, mine) -> { askedAbout.set(entry.server() + " -> " + mine); return false; };
        status.setText("untouched");
        rerun.invoke(app, recorded(PRODUCTION, "select count(1) from History", List.of()), false);
        check("it asked, naming both servers: " + askedAbout.get(),
              (PRODUCTION + " -> " + STAGING).equals(askedAbout.get()));
        // THE OLD REFUSAL IS GONE, not merely unreachable: a status line saying it cannot be repeated
        // here is the thing this change removed, and a check that only counted dialogs would miss it
        // coming back beside one.
        check("and said nothing about it being impossible",
              "untouched".equals(status.getText()));

        askedAbout.set(null);
        app.elsewhereApproval = (entry, mine) -> { askedAbout.set(entry.server()); return false; };
        rerun.invoke(app, recorded(PRODUCTION, "select count(1) from History", List.of()), true);
        check("a favourite is asked about too, not only a history row", PRODUCTION.equals(askedAbout.get()));

        askedAbout.set(null);
        app.elsewhereApproval = (entry, mine) -> { askedAbout.set(entry.server()); return false; };
        rerun.invoke(app, recorded(STAGING, "select count(1) from History", List.of()), false);
        check("a row from THIS server is not asked about at all", askedAbout.get() == null);

        section("What the dialog promises");
        Method build = KbsCliUiApplication.class.getDeclaredMethod(
            "anotherServerDialog", StatementHistory.Entry.class, String.class);
        build.setAccessible(true);
        Alert plain = (Alert) build.invoke(app,
            recorded(PRODUCTION, "select count(1) from History", List.of()), STAGING);
        String said = plain.getContentText();
        check("the header says what is odd about it: " + plain.getHeaderText(),
              "That statement ran against another server".equals(plain.getHeaderText()));
        check("it names where it ran, and as whom",
              said.startsWith("Recorded against " + PRODUCTION + ", as super · bruno@manjushri."));
        check("and where it would run now", said.contains("This window is on " + STAGING + "."));
        // NOT A REPEAT, SAID PLAINLY. The caller a row records belongs to the server it ran against, so
        // there is no session here that could repeat it as it was, whatever Settings says.
        check("it refuses to call it a repeat, and names the caller it will use instead",
              said.contains("will not be a repeat") && said.contains("as anonymous"));
        check("a read says nothing about writing", !said.contains("It is a write"));
        check("with no values recorded, it does not talk about values",
              !said.contains("asked for again"));
        check("and on staging it does not shout about production", !said.contains("PRODUCTION"));

        String withValues = ((Alert) build.invoke(app,
            recorded(PRODUCTION, "select id from Document where event=$1", List.of("1857")), STAGING))
            .getContentText();
        // AN ID IS NOT PORTABLE: 1857 names one event on one server and another on the other, so the
        // values are asked for again rather than carried across, and the dialog says why.
        check("recorded values are asked for again, with the reason",
              withValues.contains("asked for again") && withValues.contains("another row on the other"));

        String writing = ((Alert) build.invoke(app,
            recorded(STAGING, "update Document set confirmed=true where id=1", List.of()), PRODUCTION))
            .getContentText();
        check("a write says so, and names what it changes: "
              + writing.substring(writing.indexOf("It is a write")).split("\\.")[0],
              writing.contains("It is a write on Document"));

        section("Which direction it is going matters, and only one of them is loud");
        serverBox.getEditor().setText(PRODUCTION);
        String ontoProduction = ((Alert) build.invoke(app,
            recorded(STAGING, "select count(1) from History", List.of()), PRODUCTION)).getContentText();
        check("staging to production says PRODUCTION", ontoProduction.contains("This window is on PRODUCTION."));
        serverBox.getEditor().setText(STAGING);
        String ontoStaging = ((Alert) build.invoke(app,
            recorded(PRODUCTION, "select count(1) from History", List.of()), STAGING)).getContentText();
        check("production to staging does not, so the word keeps its weight",
              !ontoStaging.contains("PRODUCTION"));

        section("And the promise about values is one the code keeps");
        // THE DIALOG SAYS the values are asked for again. Nothing else here could tell whether they
        // still are: carrying them would simply run, quietly, with yesterday's production ids in a
        // staging statement. So the decision has a name, and the name is checked.
        Method carried = KbsCliUiApplication.class.getDeclaredMethod("noCarriedValues",
                                                                     StatementHistory.Entry.class);
        carried.setAccessible(true);
        Object none = carried.invoke(null,
            recorded(PRODUCTION, "select id from Document where event=$1", List.of("1857")));
        check("a row recorded with values hands none of them across",
              none instanceof String[] && ((String[]) none).length == 0);

        section("Answered yes, it actually goes");
        // AGAINST A SERVER THAT IS NOT THERE. Proving the yes is honoured means letting the run start,
        // so the window is pointed somewhere nothing answers: port 1 refuses at once, and no real
        // server is touched by a check. What is asserted is only that the press got past this gate -
        // the status line moves, where a gate that asked and then did nothing would leave it alone.
        serverBox.getEditor().setText("wss://localhost:1");
        app.elsewhereApproval = (entry, mine) -> true;
        status.setText("untouched");
        rerun.invoke(app, recorded(PRODUCTION, "select count(1) from History", List.of()), false);
        check("the statement was taken up rather than dropped: " + status.getText(),
              !"untouched".equals(status.getText()));
        check("and nothing told the operator it was impossible",
              !status.getText().contains("cannot be repeated"));
        serverBox.getEditor().setText(STAGING);

        section("The buttons, which are the same two every confirmation in this window uses");
        ButtonType running = KbsCliUiApplication.goAheadIn(plain);
        check("the go-ahead says what it does: " + (running == null ? "none" : running.getText()),
              running != null && "Run here".equals(running.getText())
              && plain.getButtonTypes().size() == 2);
        check("Cancel carries the return key",
              ((Button) plain.getDialogPane().lookupButton(ButtonType.CANCEL)).isDefaultButton()
              && !((Button) plain.getDialogPane().lookupButton(running)).isDefaultButton());
    }
}
