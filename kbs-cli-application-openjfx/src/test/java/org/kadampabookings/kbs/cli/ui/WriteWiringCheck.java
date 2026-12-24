package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The window's WRITE wiring: which door a typed statement goes through, and what a transaction shows.
 *
 * <h3>Why this is a window check and not another unit one</h3>
 *
 * <p>{@code StatementShape}, {@code WritePreview} and {@code WriteBatch} are each checked on their own,
 * and all three can be right while the window sends an update down the read path. What is at stake here
 * is the JOIN: that {@code bind} attaches the shape it worked out, that a write is recognised as one
 * before the operator is asked for anything, that {@code begin} and {@code rollback} are answered by
 * this window rather than sent anywhere, and that an open transaction is visible while it is open.
 *
 * <p>Everything below drives the real application — its own {@code bind}, its own buffer, its own bar.
 * A check that rebuilt any of them would prove that a check can rebuild them.
 *
 * <h3>Three things this cannot reach</h3>
 *
 * <p><b>The confirmation dialog</b> blocks on {@code showAndWait} and there is nobody here to press a
 * button, so {@code executeWrite} is not driven. What is driven is everything up to it and the two
 * commands that need no network at all.
 *
 * <p><b>The send</b> needs a server. Nothing here reaches one, by design: this suite runs with no
 * session and must stay runnable on a machine nobody has signed in on.
 *
 * <p><b>The preview</b> is a read, so it needs a server too. {@code WriteShapeCheck} covers the shapes
 * it is built from, against the real domain model.
 *
 * @author Claude Code
 */
public final class WriteWiringCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("WriteWiringCheck", WriteWiringCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();
        // SEND ANYWAY, SILENTLY. Several statements below are unparseable ON PURPOSE - a class no model
        // knows, a savepoint - because what they check is the first-word fallback that catches them. The
        // window asks the operator about exactly those before sending them (UnparsedStatementCheck), and
        // a dialog in a headless run is a check that never returns rather than one that fails. Answering
        // it here keeps this check about what it was always about.
        app.unparsedApproval = (refusal, which) -> true;
        // AND THE OTHER WARNING, for the same reason: DocumentLine is declared `g`, so the window's
        // default caller - a signed-out visitor - cannot read it, and binding that delete asks.
        app.refusedNamesApproval = (shut, which) -> true;

        Label transaction = (Label) field(app, "transactionLabel");
        Button run = (Button) field(app, "run");
        Object batch = field(app, "writeBatch");

        section("A window with no transaction open says nothing, and takes no room saying it");
        check("the label starts empty: '" + transaction.getText() + "'", transaction.getText().isEmpty());
        check("it is not visible", !transaction.isVisible());
        // MANAGED as well as visible. An invisible label still reserves its width, so a window that
        // only hid it would carry a gap beside Run for a transaction that does not exist.
        check("and it is not managed, so the row reserves no width for it", !transaction.isManaged());
        check("it lives in the same row as Run, which is what makes it a statement about what Run does",
              transaction.getParent() != null && transaction.getParent() == run.getParent());

        section("Which door a statement goes through, worked out by the window's own bind");
        Object read = bind(app, "select id from Document where id=1");
        check("a select is bound and is not a write", read != null && !writes(read));
        check("and it carries no transaction command", command(read) == null);
        check("its shape is the parser's, not a guess at the first word", fromParser(read));

        Object update = bind(app, "update Document set confirmed=true where id=1");
        check("an update IS a write", update != null && writes(update));
        check("and names the class it would change: " + entity(update), "Document".equals(entity(update)));
        Object delete = bind(app, "delete DocumentLine where id=1");
        check("a delete is a write", delete != null && writes(delete));
        Object insert = bind(app, "insert Document set event=1");
        check("an insert is a write", insert != null && writes(insert));
        // The asymmetry that matters: a statement nothing can parse falls back to its first word, and
        // only `select` and `with` make it a read. Calling a read a write costs a refusal somebody can
        // read; calling a write a read sends it somewhere nobody was warned about.
        Object unparseable = bind(app, "update NoSuchClassAnywhere set x=1 where id=1");
        check("a write against a class no model knows is still a write", unparseable != null
              && writes(unparseable));
        check("and says so without having parsed it", !fromParser(unparseable));

        section("begin, commit and rollback are words this window answers, not statements it sends");
        for (String word : new String[]{"begin", "commit", "rollback", "BEGIN", "begin transaction"}) {
            Object one = bind(app, word);
            check("'" + word + "' is a transaction command, not a statement: " + command(one),
                  one != null && command(one) != null);
            check("and carries no shape, because there is nothing to send", shape(one) == null);
        }
        // The vocabulary is short ON PURPOSE. A savepoint quietly treated as a no-op is the worst
        // outcome available: the operator believes there is a point to return to, and there is not.
        Object savepoint = bind(app, "savepoint before_the_risky_bit");
        check("'savepoint' is NOT one of them — it goes to the server and is refused there",
              savepoint != null && command(savepoint) == null);

        section("A write that binds its values by NAME is refused before anything is typed for them");
        Label status = (Label) field(app, "status");
        Object named = bind(app, "update Document set confirmed=true where id=:which");
        check("the bind is refused", named == null);
        check("and the bar says why, naming how a write binds instead: " + status.getText(),
              status.getText().contains("$1") && status.getText().startsWith("✖"));
        // The same statement as a READ is not refused by any of this: the query endpoint carries names.
        check("while the same shape as a select binds normally",
              bind(app, "select id from Document where id=1") != null);

        section("begin opens one, and the window says so for as long as it is open");
        Object opened = call(app, "executeTransactionCommand", new Class<?>[]{boundClass()}, bind(app, "begin"));
        check("the outcome is its own, not a row count: " + outcome(opened),
              "transaction open".equals(outcome(opened)));
        check("and the note says a read will not see what is buffered: " + note(opened),
              note(opened).contains("will not see them"));
        check("the label is showing now", transaction.isVisible() && transaction.isManaged());
        check("and names what is waiting: " + transaction.getText(),
              transaction.getText().contains("0 writes"));

        section("A second begin is refused rather than ignored");
        String refused = refusalFrom(app, "begin");
        check("it throws, naming how much is waiting: " + refused,
              refused != null && refused.contains("already open"));
        check("and the first transaction is still open", isOpen(batch));

        section("rollback discards, and says it undid nothing");
        Object rolled = call(app, "executeTransactionCommand", new Class<?>[]{boundClass()},
                             bind(app, "rollback"));
        check("the outcome is 'rolled back': " + outcome(rolled), "rolled back".equals(outcome(rolled)));
        check("and the note is explicit that nothing was undone: " + note(rolled),
              note(rolled).contains("Nothing was undone"));
        check("the transaction is closed", !isOpen(batch));
        check("and the label has gone, taking its width with it",
              !transaction.isVisible() && !transaction.isManaged());

        section("Nothing to roll back, and nothing to commit, are both refusals rather than silence");
        // CAPTURED ONCE EACH. Every one of these changes the buffer, so a check that calls the thing in
        // its own message and again in its assertion is asking two different questions and reporting one
        // of them -- which is how the empty commit below first "failed": the message consumed the
        // transaction, and the assertion then met a window with none open.
        String noRollback = refusalFrom(app, "rollback");
        check("rollback with none open is refused: " + noRollback,
              String.valueOf(noRollback).contains("nothing to roll back"));
        String noCommit = refusalFrom(app, "commit");
        check("commit with none open is refused: " + noCommit,
              String.valueOf(noCommit).contains("nothing to commit"));
        call(app, "executeTransactionCommand", new Class<?>[]{boundClass()}, bind(app, "begin"));
        String emptyCommit = refusalFrom(app, "commit");
        check("an EMPTY commit is refused too: " + emptyCommit,
              String.valueOf(emptyCommit).contains("empty"));
        check("and it closed the transaction anyway, rather than leaving one nobody can commit",
              !isOpen(batch));

        section("Which door a bound statement actually goes through, asked of the router itself");
        // ANONYMOUS, WITH NO SERVER NAMED, which is the one state where all three doors refuse in words
        // of their own. Nothing here reaches a network: what is being checked is that a read is not sent
        // as a write and a write is not sent as a read, and the two refusals say which happened.
        WindowCheckSupport.set(app, "anonymousCaller", true);
        String readWent = thrownBy(app, "select id from Document where id=1");
        check("a select goes to the READ path: " + readWent,
              String.valueOf(readWent).contains("anonymous read still needs a server"));
        String writeWent = thrownBy(app, "update Document set confirmed=true where id=1");
        check("an update goes to the WRITE path, which says so in its own words: " + writeWent,
              String.valueOf(writeWent).contains("write with NO session still needs a server"));
        check("and the two refusals are not the same sentence, which is the whole check",
              !String.valueOf(readWent).equals(writeWent));
        Object viaRouter = call(app, "executeBound", new Class<?>[]{boundClass()}, bind(app, "begin"));
        check("while begin is answered here and needs no server at all: " + outcome(viaRouter),
              "transaction open".equals(outcome(viaRouter)));
        call(app, "executeBound", new Class<?>[]{boundClass()}, bind(app, "rollback"));
        WindowCheckSupport.set(app, "anonymousCaller", false);

        section("A transaction belongs to the caller that opened it, and cannot change hands");
        // THE DEFECT THIS SECTION EXISTS FOR, found by the security review of 2026-12-09. An immediate
        // write holds one connection for its preview, its confirmation and its send, so what the dialog
        // said and what goes out are the same session's by construction. A BUFFERED write does not: it
        // is confirmed on one run and sent on another, and the first version resolved the caller afresh
        // at commit time. Switch the picker in between and the writes a member approved go out as an
        // administrator — a false negative in a tool whose whole output is "could THIS caller do THIS",
        // and rows changed under a principal nobody confirmed.
        dev.webfx.stack.db.query.cli.WriteBatch buffer =
            (dev.webfx.stack.db.query.cli.WriteBatch) field(app, "writeBatch");
        javafx.scene.control.ComboBox<?> picker =
            (javafx.scene.control.ComboBox<?>) field(app, "slotPicker");
        Button signOut = (Button) field(app, "signOut");
        WindowCheckSupport.set(app, "selectedSlot", "alice");
        call(app, "executeBound", new Class<?>[]{boundClass()}, bind(app, "begin"));
        check("it records who opened it: " + buffer.caller(),
              String.valueOf(buffer.caller()).startsWith("alice"));
        check("the caller picker is HELD while it is open — the half that stops the switch",
              picker.isDisable());
        check("and so is Sign out, which would end the session underneath it", signOut.isDisable());
        // Buffered by hand: the confirmation dialog blocks on showAndWait and there is nobody here to
        // press a button, so what is being checked is the commit's rule and not the dialog's.
        buffer.add(new dev.webfx.stack.db.query.cli.WriteBatch.Pending(
            "delete Document where id in (7)", "delete Document where ref>100", new Object[0], -1));
        WindowCheckSupport.set(app, "selectedSlot", "bob");
        String movedOn = thrownByCommit(app);
        check("committing as somebody else is refused: " + movedOn,
              String.valueOf(movedOn).contains("alice") && String.valueOf(movedOn).contains("bob"));
        check("and it says what to do about it rather than only that it will not",
              String.valueOf(movedOn).contains("Switch back"));
        // REFUSED BEFORE THE DRAIN. Discarding the buffer to punish a mistake the window itself allowed
        // would lose work the operator had already approved.
        check("the transaction survives the refusal", buffer.isOpen() && buffer.size() == 1);
        WindowCheckSupport.set(app, "selectedSlot", "alice");
        call(app, "executeBound", new Class<?>[]{boundClass()}, bind(app, "rollback"));
        check("and the picker is handed back when it closes", !picker.isDisable());
        check("the caller is let go with it, so the next transaction cannot inherit it",
              buffer.caller() == null);

        section("A result's outcome is what the tab is titled, and only a write sets one");
        Class<?> result = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Constructor<?> plain = result.getDeclaredConstructor(String[].class, java.util.List.class, String.class);
        plain.setAccessible(true);
        Object ordinary = plain.newInstance(new String[]{"id"}, List.of(), "2 rows");
        check("an ordinary read leaves the outcome null, so the tab is still counted in rows",
              outcome(ordinary) == null);
        Method outcomeOf = result.getDeclaredMethod("outcome", String[].class, java.util.List.class,
                                                    String.class, String.class);
        outcomeOf.setAccessible(true);
        Object titled = outcomeOf.invoke(null, new String[]{"rows changed"}, List.of(),
                                         "1 row changed.", "1 row changed");
        check("a write names its own: " + outcome(titled), "1 row changed".equals(outcome(titled)));
    }

    // ------------------------------------------------------------------ reaching into the window

    private static Class<?> boundClass() throws Exception {
        return Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Bound");
    }

    /** One statement through the window's own bind, with no preset — so no dialog can be asked for. */
    private static Object bind(KbsCliUiApplication app, String statement) throws Exception {
        Class<?> chosen = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Chosen");
        Constructor<?> make = chosen.getDeclaredConstructor(String.class, String.class);
        make.setAccessible(true);
        return call(app, "bind", new Class<?>[]{chosen, String[].class},
                    make.newInstance(statement, ""), null);
    }

    /** What a commit threw, as a sentence — or null if it did not throw. */
    private static String thrownByCommit(KbsCliUiApplication app) throws Exception {
        try {
            call(app, "commitTransaction", new Class<?>[0]);
            return null;
        } catch (java.lang.reflect.InvocationTargetException thrown) {
            return thrown.getCause() == null ? null : thrown.getCause().getMessage();
        }
    }

    /** What the router threw for a statement, as a sentence — or null if it did not throw. */
    private static String thrownBy(KbsCliUiApplication app, String statement) throws Exception {
        try {
            call(app, "executeBound", new Class<?>[]{boundClass()}, bind(app, statement));
            return null;
        } catch (java.lang.reflect.InvocationTargetException thrown) {
            return thrown.getCause() == null ? null : thrown.getCause().getMessage();
        }
    }

    /** What a transaction command threw, as a sentence — or null if it did not throw. */
    private static String refusalFrom(KbsCliUiApplication app, String word) throws Exception {
        try {
            call(app, "executeTransactionCommand", new Class<?>[]{boundClass()}, bind(app, word));
            return null;
        } catch (java.lang.reflect.InvocationTargetException thrown) {
            return thrown.getCause() == null ? null : thrown.getCause().getMessage();
        }
    }

    private static boolean writes(Object bound) throws Exception {
        return (Boolean) component(bound, "writes");
    }

    private static Object shape(Object bound) throws Exception {
        return component(bound, "shape");
    }

    private static Object command(Object bound) throws Exception {
        return component(bound, "command");
    }

    private static boolean fromParser(Object bound) throws Exception {
        Object shape = shape(bound);
        return shape != null && (Boolean) component(shape, "fromParser");
    }

    private static String entity(Object bound) throws Exception {
        Object shape = shape(bound);
        return shape == null ? null : (String) component(shape, "entity");
    }

    private static String outcome(Object result) throws Exception {
        return (String) component(result, "outcome");
    }

    private static String note(Object result) throws Exception {
        return (String) component(result, "note");
    }

    private static boolean isOpen(Object batch) throws Exception {
        return (Boolean) component(batch, "isOpen");
    }

    private static Object component(Object on, String name) throws Exception {
        Method accessor = on.getClass().getDeclaredMethod(name);
        accessor.setAccessible(true);
        return accessor.invoke(on);
    }

    private static Object call(Object on, String name, Class<?>[] types, Object... args)
            throws Exception {
        Method method = on.getClass().getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(on, args);
    }
}
