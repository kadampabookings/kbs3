package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.BusCallRunner;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * {@link Endpoints}: that the addresses and sentences it holds are the server's, and that each expectation
 * accepts the answer it describes and nothing near it.
 *
 * <p>The addresses and refusal sentences are copies — a client must not depend on a server plugin — so they
 * are read back out of the endpoints' own sources, as {@code ReadPolicyRefusalCheck} does for the read
 * policy. A renamed address would make every check refuse for a reason that is not the guard; a reworded
 * sentence would read every refusal as a violation.
 *
 * <p>The expectations are judged on made-up outcomes, so that each is seen to FAIL on the reply it exists to
 * catch: an amount in a claimable booking, a person in the counts, an e-mail in the cart read-back, a row
 * read for a cart nobody holds, an answer where a refusal was due.
 *
 * @author Claude Code
 */
public final class EndpointCatalogueCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static final String PERSON_PLUGIN =
        "modality-fork/modality-crm/modality-crm-server-person-plugin/src/main/java/one/modality/crm/server/person/";
    private static final String PAYMENT_SERVER =
        "modality-fork/modality-ecommerce/modality-ecommerce-payment-server/src/main/java/"
        + "one/modality/ecommerce/payment/spi/impl/server/";

    private static String read(Path root, String relative) throws Exception {
        Path path = root.resolve(relative);
        return Files.exists(path) ? Files.readString(path) : "";
    }

    private static BusCallRunner.Outcome reply(Object reply) {
        return new BusCallRunner.Outcome(reply, null);
    }

    private static BusCallRunner.Outcome refusal(String sentence) {
        return new BusCallRunner.Outcome(null, sentence);
    }

    private static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2)
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        return map;
    }

    private static Map<String, Object> emptyResult(String... fields) {
        return map("columns", null, "rowCount", 0, "rows", List.of(), "entityMapping", map("fields", List.of(fields)));
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : ".");

        section("The addresses are the endpoints' own");
        String claimable = read(root, PERSON_PLUGIN + "ClaimableBookingsEndpoint.java");
        String push = read(root, PERSON_PLUGIN + "PushSubscriptionIdEndpoint.java");
        String counts = read(root, PERSON_PLUGIN + "LivestreamSupportCountsEndpoint.java");
        String guard = read(root, PERSON_PLUGIN + "MemberSessionGuard.java");
        String cart = read(root, PAYMENT_SERVER + "CartPendingBookingsEndpoint.java");
        check("every endpoint source was found",
              !claimable.isEmpty() && !push.isEmpty() && !counts.isEmpty() && !guard.isEmpty() && !cart.isEmpty());
        check("claimable-bookings", claimable.contains("\"" + Endpoints.CLAIMABLE_BOOKINGS.address() + "\""));
        check("push-subscription-id", push.contains("\"" + Endpoints.PUSH_SUBSCRIPTION_ID.address() + "\""));
        check("livestream-counts", counts.contains("\"" + Endpoints.LIVESTREAM_COUNTS.address() + "\""));
        check("cart-pending-bookings", cart.contains("\"" + Endpoints.CART_PENDING_BOOKINGS.address() + "\""));

        section("The refusal sentences are the server's own");
        check("the member guard refuses with NOT_AVAILABLE",
              guard.contains("Future.failedFuture(\"" + Endpoints.NOT_AVAILABLE + "\")"));
        check("the three member endpoints go through that guard",
              claimable.contains("whenCallerIsVerifiedMember") && push.contains("whenCallerIsVerifiedMember")
              && counts.contains("whenCallerIsVerifiedMember"));
        check("the cart read-back refuses a malformed argument with INVALID_CART_REQUEST",
              cart.contains("Future.failedFuture(\"" + Endpoints.INVALID_CART_REQUEST + "\")"));
        check("the claimable reply keys are the ones the shape allows",
              Endpoints.CLAIMABLE_KEYS.stream().allMatch(k -> claimable.contains("\"" + k + "\"")));

        section("The allow-list");
        Set<String> names = new HashSet<>(), addresses = new HashSet<>();
        for (Endpoints.Endpoint e : Endpoints.ENDPOINTS) {
            names.add(e.name());
            addresses.add(e.address());
        }
        check("seven endpoints, names and addresses unique",
              Endpoints.ENDPOINTS.size() == 7 && names.size() == 7 && addresses.size() == 7);
        check("byName finds each, and nothing else", Endpoints.ENDPOINTS.stream().allMatch(e -> Endpoints.byName(e.name()) == e)
              && Endpoints.byName(Endpoints.CLAIMABLE_BOOKINGS.address()) == null
              && Endpoints.byName("modality/service/document/submitDocumentChanges") == null);

        section("Every check is runnable");
        Set<String> checkNames = new HashSet<>();
        Set<Endpoints.Endpoint> covered = new HashSet<>();
        for (Endpoints.EndpointCheck c : Endpoints.checks()) {
            checkNames.add(c.name());
            covered.add(c.endpoint());
            check(c.name() + " targets an allow-listed endpoint", Endpoints.ENDPOINTS.contains(c.endpoint()));
            check(c.name() + " has an expectation for every kind of caller",
                  c.expected().keySet().containsAll(List.of(Endpoints.CallerKind.values())));
            // The supplier must produce what its endpoint asks for: null for one that takes nothing, a
            // payload for one that takes values. "Non-null" would fail the probe, whose argument IS null.
            check(c.name() + " builds the argument its endpoint asks for",
                  Endpoints.argumentsOf(c.endpoint()).isEmpty()
                      ? c.argument().get() == null : c.argument().get() != null);
        }
        check("check names are unique", checkNames.size() == Endpoints.checks().size());
        check("every endpoint has at least one check", covered.containsAll(Endpoints.ENDPOINTS));
        Object first = Endpoints.checks().stream().filter(c -> c.name().equals("push-id-made-up-endpoint"))
            .findFirst().orElseThrow().argument().get();
        Object second = Endpoints.checks().stream().filter(c -> c.name().equals("push-id-made-up-endpoint"))
            .findFirst().orElseThrow().argument().get();
        check("a made-up push endpoint is new on every run, and https",
              !java.util.Arrays.equals((Object[]) first, (Object[]) second)
              && ((String) ((Object[]) first)[0]).startsWith("https://push.invalid/"));

        section("A refusal expectation");
        Endpoints.Expect refused = Endpoints.refusedWith(Endpoints.NOT_AVAILABLE);
        check("holds for the sentence, wrapped as the bus wraps it",
              refused.judge(refusal("Server error: " + Endpoints.NOT_AVAILABLE)) == null);
        check("fails on another sentence", refused.judge(refusal("Invalid cart bookings request")) != null);
        check("fails on an answer", refused.judge(reply(map("bookings", List.of()))) != null);

        section("The claimable shape");
        Map<String, Object> booking = map("personId", 1, "documentId", 2, "eventName", "x",
                                          "settled", true, "fullyPaid", true, "paidSomething", false);
        check("holds for the reply as the endpoint builds it",
              Endpoints.CLAIMABLE_SHAPE.judge(reply(map("bookings", List.of(booking)))) == null);
        check("holds for no bookings", Endpoints.CLAIMABLE_SHAPE.judge(reply(map("bookings", List.of()))) == null);
        Map<String, Object> withAmount = new LinkedHashMap<>(booking);
        withAmount.put("price_net", 12000);
        check("fails on an amount", Endpoints.CLAIMABLE_SHAPE.judge(reply(map("bookings", List.of(withAmount)))) != null);
        check("fails on an extra top-level key",
              Endpoints.CLAIMABLE_SHAPE.judge(reply(map("bookings", List.of(), "email", "a@b"))) != null);
        check("fails on a refusal", Endpoints.CLAIMABLE_SHAPE.judge(refusal(Endpoints.NOT_AVAILABLE)) != null);

        section("The push and counts shapes");
        check("{id:null} holds", Endpoints.NO_SUBSCRIPTION.judge(reply(map("id", null))) == null);
        check("an id fails", Endpoints.NO_SUBSCRIPTION.judge(reply(map("id", 42))) != null);
        check("counts hold", Endpoints.COUNTS_SHAPE.judge(reply(map("counts", map("NO_SOUND", 3)))) == null);
        check("empty counts hold", Endpoints.COUNTS_SHAPE.judge(reply(map("counts", map()))) == null);
        check("a person in the counts fails",
              Endpoints.COUNTS_SHAPE.judge(reply(map("counts", map("NO_SOUND", map("personId", 7))))) != null);
        check("a second key fails",
              Endpoints.COUNTS_SHAPE.judge(reply(map("counts", map(), "reports", List.of()))) != null);

        section("The cart read-back of a cart nobody holds");
        List<Object> five = new ArrayList<>();
        for (int i = 0; i < 5; i++)
            five.add(emptyResult("id", "ref", "person_firstName", "person_lastName", "share_mate"));
        check("five empty results naming only what /pay-cart shows hold",
              Endpoints.EMPTY_CART_READ_BACK.judge(reply(five)) == null);
        check("four fail", Endpoints.EMPTY_CART_READ_BACK.judge(reply(five.subList(0, 4))) != null);
        List<Object> withRow = new ArrayList<>(five);
        withRow.set(0, map("columns", null, "rowCount", 1, "rows", List.of(List.of(1))));
        check("a row read fails", Endpoints.EMPTY_CART_READ_BACK.judge(reply(withRow)) != null);
        List<Object> withEmail = new ArrayList<>(five);
        withEmail.set(0, emptyResult("id", "person_email"));
        check("an e-mail field fails", Endpoints.EMPTY_CART_READ_BACK.judge(reply(withEmail)) != null);
        List<Object> withMate = new ArrayList<>(five);
        withMate.set(2, emptyResult("share_owner_mate1Name"));
        check("a room-mate name fails", Endpoints.EMPTY_CART_READ_BACK.judge(reply(withMate)) != null);
        List<Object> bare = new ArrayList<>(five);
        bare.set(1, map("columns", null, "rowCount", 0, "rows", List.of()));
        check("a result without metadata fails, since nothing it names could be seen",
              Endpoints.EMPTY_CART_READ_BACK.judge(reply(bare)) != null);

        section("Rendering");
        String rendered = Endpoints.render(List.of(map("columns", null, "rowCount", 1,
                                                       "rows", List.of(List.of("Somebody")))));
        check("a query result's rows are counted, not printed",
              rendered.contains("rowCount: 1") && !rendered.contains("Somebody"));

        System.out.println();
        System.out.println(fail == 0 ? "✅ endpoint catalogue: all " + pass + " checks passed"
                                     : "❌ endpoint catalogue: " + fail + " check(s) failed");
        // The tally in the shape every other check prints it, because the runner now requires one: a
        // check that exits 0 having printed no tally did not finish, and the status code alone cannot
        // tell the two apart. This was the only one of the sixty-one with nothing to find.
        System.out.println("EndpointCatalogueCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }
}
