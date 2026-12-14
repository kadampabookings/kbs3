package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.Endpoints;

import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The editor's second verb, asked of the window rather than of the parser.
 *
 * <h3>What would otherwise go wrong silently</h3>
 *
 * <p><b>The credential gets written down.</b> This is the whole reason the verb is allowed to touch
 * {@code cart-pending-bookings} at all. Three things in this window keep what a statement was given --
 * the tab holds it, {@code rememberInHistory} writes it into {@code conf/statement-history.tsv}, and
 * Rerun replays it -- and all three read ONE field, {@code Bound.typed}. A call carrying the cart uuid
 * must arrive with that field null, and the proof has to be taken from the Bound the window actually
 * builds: the rule is one ternary, and a ternary is exactly the kind of thing a later edit flips while
 * fixing something else.
 *
 * <p><b>A refusal becomes a tab.</b> A call the fence rejects must never reach a result tab, because a
 * tab in this window is a thing somebody read. It is refused where values are bound, before anything
 * is allocated or sent, and what it says has to name the four -- a refusal nobody can act on gets
 * worked around.
 *
 * <p><b>The answer is shaped as a row set it is not.</b> A bus reply is the SERVER's choice of fields,
 * which is the thing the read-scope work is looking at; reading the headers off the first object would
 * drop a column that only a later one carries, and quietly under-report what came back.
 *
 * @author Claude Code
 */
public class CallVerbCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("CallVerbCheck", CallVerbCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();
        Label status = (Label) field(app, "status");
        int tabsBefore = tabs(app);

        section("A call the fence refuses is said on the status line, and nothing is allocated");
        for (String[] refused : new String[][]{
                {"call kbs/service/securitywatch/commit('x')", "never a bus address"},
                {"call commit", "claimable-bookings"},
                {"call cart-pending-bookings('abc-123', 1857, false, '1')", ":cartUuid"},
                {"call claimable-bookings('a', 'b')", "Scope"}}) {
            Object bound = bind(app, refused[0], null);
            check("refused, and nothing bound: " + refused[0], bound == null);
            check("  and the status line says why: " + status.getText(),
                  status.getText().startsWith("✖") && status.getText().contains(refused[1]));
        }
        check("and no result tab was opened for any of them", tabs(app) == tabsBefore);

        section("A call with its values written in it binds them, and keeps them");
        Object plain = bind(app, "call claimable-bookings('audio')", null);
        check("it binds", plain != null);
        check("the endpoint came through the allow-list",
              plain != null && call(field(plain, "call"), "endpoint") == Endpoints.CLAIMABLE_BOOKINGS);
        check("the value is what reaches the payload",
              plain != null && "audio".equals(((Object[]) field(plain, "parameters"))[0]));
        check("nothing is classified as a write, so no write door is taken",
              plain != null && field(plain, "shape") == null);
        check("and the strip echoes what was given: " + field(plain, "boundNote"),
              plain != null && String.valueOf(field(plain, "boundNote")).contains("Scope=audio"));

        section("A value asked for by name is repeated from a preset rather than asked for again");
        // THE RERUN PATH, and the reason it can be asked headlessly at all: a preset of the right
        // length is used as-is, which is how Rerun repeats a question instead of posing a new one.
        Object named = bind(app, "call claimable-bookings(:scope)", new String[]{"video"});
        check("the preset fills the slot",
              named != null && "video".equals(((Object[]) field(named, "parameters"))[0]));
        check("and it is kept, so this one can be repeated",
              named != null && field(named, "typed") != null
              && "video".equals(((String[]) field(named, "typed"))[0]));

        section("THE CREDENTIAL: bound once, kept nowhere");
        Object secret = bind(app, "call cart-pending-bookings(:cartUuid, 1857, false, '1,2')",
                             new String[]{"a-real-looking-uuid"});
        check("the call binds", secret != null);
        check("the uuid reaches the payload",
              secret != null && "a-real-looking-uuid".equals(((Object[]) field(secret, "parameters"))[0]));
        // ONE FIELD, THREE CONSEQUENCES: the tab, the history file and Rerun all read this.
        check("but nothing is kept, so History records no values and Rerun must ask again",
              secret != null && field(secret, "typed") == null);
        String note = String.valueOf(field(secret, "boundNote"));
        check("the strip says it was given: " + note, note.contains("Cart uuid=(given)"));
        check("  and not what was given", !note.contains("a-real-looking-uuid"));
        check("the values that are not credentials are still echoed", note.contains("Event id=1857"));

        section("What came back is shaped as what it is");
        Object rows = call(app, "callResult", Endpoints.CLAIMABLE_BOOKINGS,
            List.of(new java.util.LinkedHashMap<>(Map.of("id", 1)),
                    orderedBoth()));
        String[] headers = (String[]) field(rows, "headers");
        // THE UNION, in first-seen order: the second object carries a field the first does not.
        check("the headers are the union of the objects' fields: " + String.join(", ", headers),
              headers.length == 2 && headers[0].equals("id") && headers[1].equals("scope"));
        List<?> shaped = (List<?>) field(rows, "rows");
        check("one row per object", shaped.size() == 2);
        check("and a field the first object lacks is empty rather than absent",
              ((String[]) shaped.get(0)).length == 2 && ((String[]) shaped.get(0))[1].isEmpty());

        Object scalar = call(app, "callResult",
                             Endpoints.PUSH_SUBSCRIPTION_ID, (Object) "sub-42");
        check("a scalar answer is one cell under the endpoint's name",
              ((String[]) field(scalar, "headers")).length == 1
              && "sub-42".equals(((String[]) ((List<?>) field(scalar, "rows")).get(0))[0]));
        check("and it is spelled, not counted, so it cannot read as a disclosed row",
              "answered".equals(field(scalar, "outcome")));

        Object empty = call(app, "callResult",
                            Endpoints.LIVESTREAM_COUNTS, (Object) List.of());
        check("an empty list is no rows, counted like any other read",
              ((List<?>) field(empty, "rows")).isEmpty() && field(empty, "outcome") == null);

        section("The router takes the call door, and takes it before anything is sent");
        // ASKED WITHOUT A SERVER, and without one being wanted. Endpoints.argumentFor refuses a count
        // it does not expect, and it does so before the bus is touched -- so a Bound whose values do
        // not match its endpoint produces a sentence only the call path can produce. Routing a call to
        // the query door instead would compile it as DQL and complain about a select nobody wrote,
        // which is the failure this is here to tell apart from a refusal.
        Object misbound = boundFor("call claimable-bookings('audio')", new Object[]{"a", "b"});
        String thrown = thrownByRouter(app, misbound);
        check("a call is routed to the call path: " + thrown,
              thrown != null && thrown.contains("claimable-bookings takes 1"));
        check("  and not compiled as DQL on the way",
              thrown != null && !thrown.toLowerCase().contains("parse"));

        section("A call line is painted as a call, and the allow-list shows while it is typed");
        check("a select is left to the DQL lexer",
              CallColouring.spans("select id from Person", false) == null);
        check("and so is a word that merely starts with the verb",
              CallColouring.spans("callable-bookings('x')", false) == null);
        check("a call inside an unclosed block comment stays comment",
              CallColouring.spans("call claimable-bookings('audio')", true) == null);

        String line = "call claimable-bookings('audio')";
        List<dev.webfx.stack.db.query.cli.DqlColouring.Span> painted = CallColouring.spans(line, false);
        check("the verb is a keyword",
              painted != null && "call".equals(textOf(line, painted.get(0)))
              && painted.get(0).kind() == dev.webfx.stack.db.query.cli.DqlColouring.Kind.KEYWORD);
        check("and the endpoint is painted as what it addresses",
              spanOver(line, painted, "claimable-bookings")
              == dev.webfx.stack.db.query.cli.DqlColouring.Kind.CLASS);
        // THE USEFUL HALF: four names out of a hundred and twenty-two, and which is which is
        // otherwise invisible until the statement is run and refused.
        String unknown = "call deletePayment('audio')";
        check("a name outside the allow-list is left plain, so the fence shows as you type",
              spanOver(unknown, CallColouring.spans(unknown, false), "deletePayment") == null);

        String withName = "call cart-pending-bookings(:cartUuid, 1857, false, 'a:b')";
        List<dev.webfx.stack.db.query.cli.DqlColouring.Span> mixed = CallColouring.spans(withName, false);
        check("a value asked for by name is painted as a parameter",
              spanOver(withName, mixed, ":cartUuid")
              == dev.webfx.stack.db.query.cli.DqlColouring.Kind.PARAMETER);
        check("a boolean is painted as the literal it is",
              spanOver(withName, mixed, "false")
              == dev.webfx.stack.db.query.cli.DqlColouring.Kind.KEYWORD);
        check("and a colon inside a quoted value is not a parameter",
              spanOver(withName, mixed, ":b") == null);

        String noted = "call claimable-bookings('audio') -- what a guest sees";
        check("a trailing comment is still a comment",
              spanOver(noted, CallColouring.spans(noted, false), "-- what a guest sees")
              == dev.webfx.stack.db.query.cli.DqlColouring.Kind.COMMENT);

        // THE DECORATOR WALKS THEM IN ORDER and slices the line between them: one span that started
        // before the last one ended would hand it a negative range.
        boolean ordered = true;
        int ends = 0;
        for (dev.webfx.stack.db.query.cli.DqlColouring.Span span : mixed) {
            ordered &= span.start() >= ends && span.end() > span.start()
                       && span.end() <= withName.length();
            ends = span.end();
        }
        check("the spans are in order and do not overlap", ordered);

        check("every shape says a bus call is not a query",
              String.valueOf(field(rows, "note")).contains("not a query")
              && String.valueOf(field(scalar, "note")).contains("the server chose these"));
    }

    private static String textOf(String line, dev.webfx.stack.db.query.cli.DqlColouring.Span span) {
        return line.substring(span.start(), span.end());
    }

    /** What kind the span covering exactly this text is, or null when nothing covers it. */
    private static dev.webfx.stack.db.query.cli.DqlColouring.Kind spanOver(
            String line, List<dev.webfx.stack.db.query.cli.DqlColouring.Span> spans, String text) {
        if (spans == null)
            return null;
        for (dev.webfx.stack.db.query.cli.DqlColouring.Span span : spans)
            if (textOf(line, span).equals(text))
                return span.kind();
        return null;
    }

    /** An object whose fields are in a known order, so the union can be asserted by position. */
    private static Map<String, Object> orderedBoth() {
        Map<String, Object> object = new java.util.LinkedHashMap<>();
        object.put("id", 2);
        object.put("scope", "audio");
        return object;
    }

    /** A Bound carrying a parsed call and whatever values the caller wants to give it. */
    private static Object boundFor(String statement, Object[] values) throws Exception {
        Class<?> boundType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Bound");
        java.lang.reflect.Constructor<?> maker = boundType.getDeclaredConstructors()[0];
        maker.setAccessible(true);
        return maker.newInstance(statement, statement, values, null, null, "", "", null, null,
                                 org.kadampabookings.kbs.cli.readscope.CallCommand.of(statement));
    }

    /**
     * What the router threw for a bound statement, as a sentence — or null if it did not throw.
     *
     * <p>{@code call} matches by name and ARGUMENT COUNT and unwraps the cause itself, so the thing
     * the window threw arrives here as itself rather than inside an InvocationTargetException.
     */
    private static String thrownByRouter(KbsCliUiApplication app, Object bound) {
        try {
            call(app, "executeBound", bound);
            return null;
        } catch (Exception thrown) {
            return thrown.getMessage();
        }
    }

    private static Object bind(KbsCliUiApplication app, String statement, String[] preset)
            throws Exception {
        Class<?> chosenType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Chosen");
        java.lang.reflect.Constructor<?> maker = chosenType.getDeclaredConstructors()[0];
        maker.setAccessible(true);
        return call(app, "bind", maker.newInstance(statement, ""), preset);
    }

    private static int tabs(KbsCliUiApplication app) throws Exception {
        return ((javafx.scene.control.TabPane) field(app, "results")).getTabs().size();
    }
}
