package org.kadampabookings.kbs.cli.readscope;

import java.util.List;

/**
 * What the editor's {@code call} verb accepts, and the two things it must never accept.
 *
 * <h3>What would otherwise go wrong silently</h3>
 *
 * <p><b>The fence moves to the catalogue.</b> {@link Endpoints#byName} reads the four-item allow-list;
 * {@link Endpoints#catalogue()} reads 122 declared operations, 23 of which write. The two are one
 * refactor apart, and a verb resolving against the second would send {@code commit} or
 * {@code deletePayment} from a text box, past the editor's write confirmation, which is keyed on the
 * shape of a DQL statement and sees nothing here. So the catalogue's names are asked for by name and
 * must be refused.
 *
 * <p><b>A credential becomes a word.</b> The editor writes down what it runs -- statement and bound
 * values both, into {@code conf/statement-history.tsv} -- which is the whole point of the History
 * panel and exactly wrong for the cart uuid. A literal in that position must be refused before
 * anything is sent, and the refusal must say what to write instead, or it will be read as "this
 * endpoint does not work here" and worked around with the dialog's value pasted in.
 *
 * <p><b>The parser and the payload builder drift.</b> {@link Endpoints#argumentFor} is what goes on
 * the bus and it refuses a count it does not expect. A parser that accepted four arguments where the
 * builder wants four of a particular shape would fail at the far end, as a server refusal, which reads
 * like a scope finding. Every endpoint is parsed and then built here, offline.
 *
 * @author Claude Code
 */
public class CallCommandCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok)
            pass++;
        else
            fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    public static void main(String[] args) {
        section("A statement that is not a call is left to DQL");
        check("a select is not a call", CallCommand.of("select id from Person limit 1") == null);
        check("neither is a word that merely begins with it: callable",
              CallCommand.of("callable-bookings") == null);
        check("nor one that contains it: recall x", CallCommand.of("recall x") == null);
        check("blank is not a call", CallCommand.of("   ") == null);

        section("Values written in the statement");
        CallCommand typed = CallCommand.of("call claimable-bookings('audio')");
        check("the name resolves to the endpoint",
              typed != null && typed.endpoint() == Endpoints.CLAIMABLE_BOOKINGS);
        check("and it may be sent", typed != null && typed.refusal() == null);
        check("one slot, holding the literal",
              typed != null && typed.slots().size() == 1
              && "audio".equals(typed.slots().get(0).literal()));
        check("nothing is asked for", typed != null && typed.asked().isEmpty());
        check("the value reaches the payload as written",
              typed != null && List.of("audio").equals(typed.values(null)));
        check("the verb may be shouted: CALL", CallCommand.of("CALL claimable-bookings('audio')") != null);
        check("a trailing semicolon is not part of the name",
              CallCommand.of("call claimable-bookings('audio');") != null
              && CallCommand.of("call claimable-bookings('audio');").refusal() == null);
        check("an unquoted word is a value too",
              CallCommand.of("call livestream-counts(1234)") != null
              && List.of("1234").equals(CallCommand.of("call livestream-counts(1234)").values(null)));

        section("Values asked for by name");
        CallCommand named = CallCommand.of("call claimable-bookings(:scope)");
        check("the slot is a parameter, not a literal",
              named != null && named.slots().get(0).isParameter());
        check("and it is the one to ask for", named != null && named.asked().equals(List.of(0)));
        check("what is typed fills it",
              named != null && List.of("video").equals(named.values(new String[]{"video"})));
        check("a name that is not a name is refused: :1",
              CallCommand.of("call claimable-bookings(:1)").refusal() != null);

        section("Written bare, every value is asked for");
        CallCommand bare = CallCommand.of("call cart-pending-bookings");
        check("it asks", bare != null && bare.asksDialog());
        check("one slot per argument the endpoint takes",
              bare != null && bare.slots().size()
                              == Endpoints.argumentsOf(Endpoints.CART_PENDING_BOOKINGS).size());
        check("all of them are asked for", bare != null && bare.asked().size() == 4);
        check("and the four typed values land in order",
              bare != null && List.of("uuid", "1857", "false", "1,2")
                  .equals(bare.values(new String[]{"uuid", "1857", "false", "1,2"})));

        section("THE FENCE: a name from the allow-list, never an address, never the catalogue");
        CallCommand address = CallCommand.of("call kbs/service/securitywatch/commit('x')");
        check("an address is refused", address != null && address.refusal() != null);
        check("and the refusal says an address is not on offer",
              address != null && address.refusal().contains("never a bus address"));
        // THE CATALOGUE'S OWN NAMES, asked for by name. These three are declared operations the window
        // lists; two of them write. None is in ENDPOINTS, so none may be sent from a text box.
        for (String declared : new String[]{"commit", "deletePayment", "status"}) {
            CallCommand refused = CallCommand.of("call " + declared);
            check("a declared operation outside the allow-list is refused: " + declared,
                  refused != null && refused.refusal() != null && refused.endpoint() == null);
        }
        check("and every refusal names the four that are on offer",
              CallCommand.of("call commit").refusal().contains("claimable-bookings")
              && CallCommand.of("call commit").refusal().contains("cart-pending-bookings"));
        check("the verb with nothing after it is refused, and names them too",
              CallCommand.of("call").refusal() != null
              && CallCommand.of("call").refusal().contains("push-subscription-id"));

        section("THE CREDENTIAL: never a literal, because the editor writes down what it runs");
        CallCommand written = CallCommand.of("call cart-pending-bookings('abc-123', 1857, false, '1,2')");
        check("a cart uuid written into the statement is refused",
              written != null && written.refusal() != null);
        check("and the refusal says what to write instead",
              written != null && written.refusal().contains(":cartUuid"));
        check("and says why, in terms of what the editor keeps",
              written != null && written.refusal().contains("saves and repeats"));
        CallCommand asked = CallCommand.of("call cart-pending-bookings(:cartUuid, 1857, false, '1,2')");
        check("asked for by name it is allowed", asked != null && asked.refusal() == null);
        check("and the window is told it binds one", asked != null && asked.bindsSecret());
        check("a call with no credential in it says so",
              typed != null && !typed.bindsSecret());
        check("the bare form binds one too, so the same rules apply",
              bare != null && bare.bindsSecret());

        section("Arity and quoting are settled before anything is sent");
        check("too many arguments is refused",
              CallCommand.of("call claimable-bookings('a', 'b')").refusal() != null);
        check("and the refusal names what the endpoint takes",
              CallCommand.of("call claimable-bookings('a','b')").refusal().contains("Scope"));
        check("too few is refused",
              CallCommand.of("call cart-pending-bookings(:u, 1857)").refusal() != null);
        check("an unclosed quote is refused rather than guessed at",
              CallCommand.of("call claimable-bookings('audio)").refusal() != null);
        check("unclosed parentheses are refused",
              CallCommand.of("call claimable-bookings('audio'").refusal() != null);
        check("an empty slot is refused, so an omission cannot read as a value",
              CallCommand.of("call cart-pending-bookings(:u, 1857, , '1')").refusal() != null);
        // A QUOTED COMMA IS NOT A SEPARATOR. The cart endpoint's document ids are one argument spelled
        // '1,2,3'; a splitter without quotes would read this call as having six.
        CallCommand list = CallCommand.of("call cart-pending-bookings(:u, 1857, false, '1,2,3')");
        check("a quoted list is one argument, however many commas it holds",
              list != null && list.refusal() == null && list.slots().size() == 4
              && "1,2,3".equals(list.slots().get(3).literal()));

        section("What is parsed is what the bus can be given");
        // OFFLINE, and the point of asking: argumentFor refuses a count it does not expect, and a
        // disagreement between the two would surface as a refusal from the server, which in this window
        // reads like a finding about scope rather than a bug in the tool.
        for (Endpoints.Endpoint endpoint : Endpoints.ENDPOINTS) {
            CallCommand parsed = CallCommand.of("call " + endpoint.name());
            List<String> values = parsed.values(filler(parsed.slots().size()));
            boolean built;
            try {
                Object payload = Endpoints.argumentFor(endpoint, values);
                // NULL IS THE PAYLOAD for an endpoint that takes nothing, not a failure to build one: the
                // bus wants null there, and an empty array would arrive as an argument the far end has to
                // ignore. So this asks the question the name promises -- did a payload build, in the shape
                // this endpoint asks for -- rather than the weaker "is it non-null". A null for one of the
                // four that take values is still the failure it always was.
                built = Endpoints.argumentsOf(endpoint).isEmpty() ? payload == null : payload != null;
            } catch (RuntimeException e) {
                built = false;
            }
            check("the payload builds from a parsed call: " + endpoint.name(), built);
        }

        System.out.println();
        System.out.println("CallCommandCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    private static String[] filler(int many) {
        String[] values = new String[many];
        for (int i = 0; i < many; i++)
            values[i] = "1";
        return values;
    }
}
