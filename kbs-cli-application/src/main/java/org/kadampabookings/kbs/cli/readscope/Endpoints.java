package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.BusCallRunner;
import one.modality.base.shared.services.domainmodel.BusEndpointCatalogue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * The server endpoints this tool may call, and what each must answer to each kind of caller.
 *
 * <h3>Why endpoints, beside the probes</h3>
 *
 * <p>The read-scope arc moved four reads off the client's DQL and onto the server, because no client
 * statement may read what they need: a guest's read-back of the bookings it has just submitted
 * ({@code cartPendingBookings}), a member's claimable recordings ({@code claimableBookings}), a device's push
 * subscription row ({@code push/subscriptionId}) and the support counts of a livestream
 * ({@code support/livestreamCounts}). Each runs AS THE SERVER behind its own guard, so no probe can see it:
 * the probes ask what a client STATEMENT may read, and these are not statements. What they answer, and to
 * whom, is asked here instead.
 *
 * <h3>An allow-list, on purpose</h3>
 *
 * <p>{@link #ENDPOINTS} is the whole set of addresses {@code call} accepts. A bus address is an operation,
 * and the next one along may write; a command that called whatever address it was given would turn a
 * read-scope tool into a way to run any operation as a signed-in caller. Adding one is a code change, made
 * with its expectations in {@link #checks()} — and only for an endpoint that reads.
 *
 * <h3>What a check asserts</h3>
 *
 * <p>For each {@link CallerKind}: either the server's exact refusal sentence, or a reply of the declared
 * SHAPE — the keys it may carry and nothing else, which is how "no amounts", "no persons" and "no e-mail"
 * are held. A check with no expectation for a kind is not run as that kind.
 *
 * @author Claude Code
 */
public final class Endpoints {

    private Endpoints() {}

    /** Who is calling, as the endpoints' guards tell callers apart. */
    public enum CallerKind {
        /** A signed-in account holder: the front-office and back-office slots. */
        MEMBER("member"),
        /** A cart-link session: a principal with no person and no account. */
        GUEST("guest"),
        /** No session at all. */
        ANONYMOUS("anonymous");

        private final String label;

        CallerKind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** One callable endpoint: a short name for the command line, and the bus address it stands for. */
    public record Endpoint(String name, String address, String summary) {}

    /** Mirrors {@code ClaimableBookingsEndpoint.CLAIMABLE_BOOKINGS_ADDRESS}; pinned by EndpointCatalogueCheck. */
    public static final Endpoint CLAIMABLE_BOOKINGS = new Endpoint("claimable-bookings",
        "modality/service/person/claimableBookings",
        "the bookings of the caller's account whose recordings may be claimed. Argument: video | audio");

    /** Mirrors {@code PushSubscriptionIdEndpoint.PUSH_SUBSCRIPTION_ID_ADDRESS}. */
    public static final Endpoint PUSH_SUBSCRIPTION_ID = new Endpoint("push-subscription-id",
        "modality/service/push/subscriptionId",
        "the id of the push subscription row for a device endpoint. Argument: an https:// URL");

    /** Mirrors {@code LivestreamSupportCountsEndpoint.LIVESTREAM_SUPPORT_COUNTS_ADDRESS}. */
    public static final Endpoint LIVESTREAM_COUNTS = new Endpoint("livestream-counts",
        "modality/service/support/livestreamCounts",
        "open support reports per issue code for a livestream. Argument: a scheduled item id");

    /** Mirrors {@code CartPendingBookingsEndpoint.CART_PENDING_BOOKINGS_ADDRESS}. */
    public static final Endpoint CART_PENDING_BOOKINGS = new Endpoint("cart-pending-bookings",
        "modality/service/payment/cartPendingBookings",
        "a guest's read-back of the bookings it has just submitted. Arguments: <eventId> <id,id,...>;"
        + " the cart uuid is asked for at a prompt, never taken from the command line");

    /**
     * Mirrors the address {@code BusCallServerJob} registers through
     * {@code BusCallService.registerEntryGuardProbeEndpoint()}. It has no endpoint class, which is why
     * {@code check-endpoint-catalogue.py} lists it under OVERLOAD_REGISTERED.
     *
     * <p><b>The first endpoint here that takes nothing, and the first safe to ask about a write.</b> It
     * dispatches to no address, so asking it about the 65 writing operations causes none of them -- the
     * property the other four cannot have. Its answer is the entry listener's and nothing else: see
     * {@code scope} in the reply, and section 16 of docs/security/bus-call-tier-seam.md.
     */
    public static final Endpoint ENTRY_GUARD_PROBE = new Endpoint("entry-guard-probe",
        "service/buscall/probeEntryGuard",
        "what the bus entry guard would decide for THIS caller on every declared address, without"
        + " calling any of them. Takes nothing. Answers about the door, which is not an authorization");

    public static final List<Endpoint> ENDPOINTS =
        List.of(CLAIMABLE_BOOKINGS, PUSH_SUBSCRIPTION_ID, LIVESTREAM_COUNTS, CART_PENDING_BOOKINGS,
                ENTRY_GUARD_PROBE);

    // ---------------------------------------------------------------------------------------------------
    // The declared catalogue: every operation the server has, not only the four this tool calls

    /**
     * One operation as the catalogue declares it, and whether this tool may call it.
     *
     * <p>{@code callable} is the distinction that must not blur. The catalogue is what the SERVER has --
     * 97 operations, most of which write -- and {@link #ENDPOINTS} is the four this tool may send. Showing
     * the first is how an operator sees the surface; being able to press Call on it would be the thing the
     * allow-list exists to prevent. They are one list on screen and two different facts, so the fact
     * travels with the row rather than being worked out again wherever the row is drawn.
     */
    public record Declared(String address, String audience, String kind, String summary, boolean callable) {
        public boolean classified() {
            return !BusEndpointCatalogue.UNCLASSIFIED.equals(audience);
        }

        /** The endpoint this tool would send, or null when it may not send this one. */
        public Endpoint endpoint() {
            for (Endpoint endpoint : ENDPOINTS)
                if (endpoint.address().equals(address))
                    return endpoint;
            return null;
        }
    }

    /**
     * Every operation the declaration names, in its order, each marked callable or not.
     *
     * <p>Read from {@code bus-endpoint-catalogue.tsv} in modality-fork, which is where the server reads it
     * too. <b>It is the declaration, not a measurement</b>: it says what the server is supposed to have, and
     * a running server's own registry ({@code BusCallModuleBooter.getRegisteredEndpoints()}) is what it
     * actually registered. Until a catalogue endpoint serves that registry, anything drawn from this says
     * "declared", and a reader is owed that word rather than being left to assume it was asked.
     */
    public static List<Declared> catalogue() {
        List<Declared> declared = new ArrayList<>();
        for (BusEndpointCatalogue.Entry entry : BusEndpointCatalogue.entries().values()) {
            boolean callable = false;
            for (Endpoint endpoint : ENDPOINTS)
                callable |= endpoint.address().equals(entry.address());
            declared.add(new Declared(entry.address(), entry.audience(), entry.kind(),
                                      entry.summary(), callable));
        }
        return declared;
    }

    /** How many of the catalogue's rows nobody has classified yet. */
    public static long unclassifiedCount() {
        return catalogue().stream().filter(row -> !row.classified()).count();
    }

    // ---------------------------------------------------------------------------------------------------
    // What each endpoint has to be given

    /** What kind of thing a value is, which decides how a caller is asked for it. */
    public enum Kind { TEXT, SECRET, FLAG, LIST }

    /**
     * One value an endpoint has to be given before it can be called.
     *
     * <p>{@code SECRET} marks the one that is a CREDENTIAL rather than a parameter. The cart uuid is
     * what authorises the read-back -- it is the whole of the guest's claim to those bookings -- so the
     * command line asks for it at a prompt rather than taking it as a word, where it would sit in the
     * shell's history. Anything asking for it owes the same: never echoed, never saved with the call,
     * never written into a favourite or a log.
     */
    public record Argument(String label, String hint, Kind kind) {
        public boolean secret() {
            return kind == Kind.SECRET;
        }
    }

    /**
     * The values {@code endpoint} must be given, in the order {@link #argumentFor} expects them.
     *
     * <p>Here rather than in the two callers, so the command line and the window cannot come to two
     * opinions about what an endpoint takes -- and so that the day a fifth endpoint is added, there is
     * one list to add it to.
     */
    public static List<Argument> argumentsOf(Endpoint endpoint) {
        if (endpoint == CART_PENDING_BOOKINGS)
            return List.of(
                new Argument("Cart uuid", "from the booking's link — the credential, not a parameter", Kind.SECRET),
                new Argument("Event id", "the event the bookings belong to", Kind.TEXT),
                new Argument("Include cancelled", "the server's includeCancelled flag", Kind.FLAG),
                new Argument("Document ids", "one or more, separated by commas", Kind.LIST));
        if (endpoint == CLAIMABLE_BOOKINGS)
            return List.of(new Argument("Scope", "video | audio", Kind.TEXT));
        if (endpoint == PUSH_SUBSCRIPTION_ID)
            return List.of(new Argument("Endpoint URL", "the https:// endpoint of a push subscription", Kind.TEXT));
        if (endpoint == LIVESTREAM_COUNTS)
            return List.of(new Argument("Scheduled item id", "the livestream's scheduled item", Kind.TEXT));
        if (endpoint == ENTRY_GUARD_PROBE)
            return List.of();   // takes nothing, and says so here rather than being fallen into
        // EVERY ALLOW-LISTED ENDPOINT IS NAMED ABOVE. This used to end in `return List.of()`, which gave an
        // endpoint nobody had declared the same answer as one that genuinely takes nothing -- the payload
        // then built as null and the call went out argument-less, instead of failing where the omission
        // was. ENTRY_GUARD_PROBE is the first that really takes nothing, so the two had to stop looking
        // alike. Every caller resolves its endpoint through ENDPOINTS, so this is unreachable from the
        // window and the command line both.
        throw new IllegalArgumentException("no argument list declared for endpoint " + endpoint.name());
    }

    /**
     * What goes on the bus: the values in the shape the endpoint unpacks.
     *
     * <p>The cart endpoint's {@code Request} is {@code [cartUuid, eventId, includeCancelled, [ids…]]} and
     * refuses anything else with {@link #INVALID_CART_REQUEST}; the other three take one value.
     */
    public static Object argumentFor(Endpoint endpoint, List<String> values) {
        List<Argument> wanted = argumentsOf(endpoint);
        if (values.size() != wanted.size())
            throw new IllegalArgumentException(endpoint.name() + " takes " + wanted.size()
                                               + ", given " + values.size());
        if (endpoint == CART_PENDING_BOOKINGS) {
            List<Object> ids = new ArrayList<>();
            for (String id : values.get(3).split(","))
                if (!id.isBlank())
                    ids.add(typed(id.trim()));
            return new Object[] { values.get(0), typed(values.get(1)),
                                  Boolean.parseBoolean(values.get(2)), ids.toArray() };
        }
        // NOTHING TO SEND, which is not the same as an empty array. ENTRY_GUARD_PROBE takes no values,
        // and the line below used to be reached with an empty list: the size check passes (0 == 0) and
        // then values.get(0) throws IndexOutOfBoundsException. null is what the bus wants for an
        // argument-less call -- encodeToJson(null) returns null -- whereas new Object[0] would arrive
        // as an empty array the far end has to ignore. Written against `wanted`, not against the
        // endpoint, so the fifth endpoint taking nothing needs no arm of its own here.
        if (wanted.isEmpty())
            return null;
        return new Object[] { typed(values.get(0)) };
    }

    /**
     * A word as the bus should carry it: a number as a number, true/false as a boolean, else text.
     *
     * <p>The distinction is the server's, not a nicety: {@code livestreamCounts} looks up a scheduled
     * item by id, and the string "42" is not the number 42 to a bound parameter.
     */
    public static Object typed(String word) {
        if (word.matches("-?\\d{1,18}"))
            return Long.parseLong(word);
        if (word.equals("true") || word.equals("false"))
            return Boolean.parseBoolean(word);
        return word;
    }

    public static Endpoint byName(String name) {
        for (Endpoint endpoint : ENDPOINTS)
            if (endpoint.name().equals(name))
                return endpoint;
        return null;
    }

    /** The guards' refusal, from {@code MemberSessionGuard.refused()}; pinned by EndpointCatalogueCheck. */
    public static final String NOT_AVAILABLE = "This operation is not available to you";

    /** {@code CartPendingBookingsEndpoint}'s answer to a malformed argument. */
    public static final String INVALID_CART_REQUEST = "Invalid cart bookings request";

    // ---------------------------------------------------------------------------------------------------
    // Expectations

    /** Judges one outcome: null when it held, else what was wrong. */
    @FunctionalInterface
    public interface Expectation {
        String judge(BusCallRunner.Outcome outcome);
    }

    public record Expect(String description, Expectation expectation) {
        public String judge(BusCallRunner.Outcome outcome) {
            return expectation.judge(outcome);
        }
    }

    static Expect refusedWith(String sentence) {
        return new Expect("refused: \"" + sentence + "\"", outcome -> {
            if (!outcome.refused())
                return "answered instead of refusing: " + summarise(outcome.reply());
            return outcome.refusal().contains(sentence) ? null
                : "refused, but with another reason: \"" + outcome.refusal() + "\"";
        });
    }

    static final Set<String> CLAIMABLE_KEYS =
        Set.of("personId", "documentId", "eventName", "settled", "fullyPaid", "paidSomething");

    /** {bookings:[{personId, documentId, eventName, settled, fullyPaid, paidSomething}]} — no amounts. */
    static final Expect CLAIMABLE_SHAPE = answered("{bookings:[...]} with only " + CLAIMABLE_KEYS
                                                   + " per booking (no amounts)", reply -> {
        Map<?, ?> map = asMap(reply);
        if (map == null || !Set.of("bookings").equals(map.keySet()))
            return "expected exactly {bookings}, got " + summarise(reply);
        if (!(map.get("bookings") instanceof List<?> bookings))
            return "bookings is not a list";
        for (Object booking : bookings) {
            Map<?, ?> b = asMap(booking);
            if (b == null)
                return "a booking is not an object";
            for (Object key : b.keySet())
                if (!CLAIMABLE_KEYS.contains(String.valueOf(key)))
                    return "a booking carries '" + key + "', which the reply must not disclose";
            for (String flag : List.of("settled", "fullyPaid", "paidSomething"))
                if (!(b.get(flag) instanceof Boolean))
                    return "'" + flag + "' is not a boolean";
        }
        return null;
    });

    /** {id: null} — a made-up endpoint has no row. */
    static final Expect NO_SUBSCRIPTION = answered("{id: null}", reply -> {
        Map<?, ?> map = asMap(reply);
        if (map == null || !Set.of("id").equals(map.keySet()) || map.get("id") != null)
            return "expected {id: null}, got " + summarise(reply);
        return null;
    });

    /** {counts:{code:n}} — issue codes and numbers, nobody's details. */
    static final Expect COUNTS_SHAPE = answered("{counts:{<issue code>: <number>}} and nothing else", reply -> {
        Map<?, ?> map = asMap(reply);
        if (map == null || !Set.of("counts").equals(map.keySet()))
            return "expected exactly {counts}, got " + summarise(reply);
        Map<?, ?> counts = asMap(map.get("counts"));
        if (counts == null)
            return "counts is not an object";
        for (Map.Entry<?, ?> entry : counts.entrySet())
            if (!(entry.getValue() instanceof Number))
                return "count for '" + entry.getKey() + "' is not a number";
        return null;
    });

    /** What the cart read-back must never name, in its rows or its metadata (CartPendingBookingsCheck's list). */
    static final Pattern NEVER_IN_CART_READ_BACK = Pattern.compile(
        "email|mate\\d+_?name|passport|nationality|birthdate|phone|street|special_?needs|frontend_?account");

    /** Five empty results for a cart nobody holds — and no field that a forwarded link must not disclose. */
    static final Expect EMPTY_CART_READ_BACK = answered("five empty results, naming no e-mail, room-mate name or"
                                                        + " other personal field", reply -> {
        if (!(reply instanceof List<?> results) || results.size() != 5)
            return "expected a batch of five results, got " + summarise(reply);
        for (Object result : results) {
            Map<?, ?> map = asMap(result);
            if (map == null || !(map.get("rowCount") instanceof Number n))
                return "a result is not a query result";
            if (n.intValue() != 0)
                return "a cart nobody holds read " + n + " row(s)";
            // Without the metadata the scan below would read nothing and pass: the endpoint always sends it
            // (the front office rebuilds its entities from it), so its absence is itself a change to look at.
            if (map.get("entityMapping") == null && map.get("columns") == null)
                return "a result came back without its metadata, so what it names cannot be checked";
        }
        java.util.regex.Matcher m = NEVER_IN_CART_READ_BACK.matcher(String.valueOf(reply).toLowerCase(Locale.ROOT));
        return m.find() ? "the reply names '" + m.group() + "'" : null;
    });

    static Expect answered(String description, java.util.function.Function<Object, String> shape) {
        return new Expect("answered: " + description, outcome ->
            outcome.refused() ? "refused: \"" + outcome.refusal() + "\"" : shape.apply(outcome.reply()));
    }

    // ---------------------------------------------------------------------------------------------------
    // Checks

    /**
     * One call and what it must answer per caller kind.
     *
     * <p>{@code argument} is a supplier so that a made-up value (a push endpoint, a cart uuid) is new on every
     * run: never a value somebody could have registered on purpose, and never one that repeats across runs.
     */
    public record EndpointCheck(String name, Endpoint endpoint, String summary, Supplier<Object> argument,
                                Map<CallerKind, Expect> expected) {
        public Expect expectationFor(CallerKind kind) {
            return expected.get(kind);
        }
    }

    /**
     * The probe's reply, as section 16 of docs/security/bus-call-tier-seam.md declares it.
     * {@code BusCallRunner.toPlain} has already turned the AST object into a LinkedHashMap and its array
     * into a List, so this reads plain Java and the probe needs no codec of the application's.
     */
    static final Expect PROBE_SHAPE = answered(
        "{scope, guardWired, caller, enforcing, addresses[{address, audience, outcome, refusedNow}], withheld}",
        reply -> {
            Map<?, ?> map = asMap(reply);
            if (map == null)
                return "expected an object, got " + summarise(reply);
            for (String field : List.of("scope", "guardWired", "caller", "enforcing", "addresses", "withheld"))
                if (!map.containsKey(field))
                    return "no '" + field + "' in the reply";
            // THE BACK-OFFICE FIELDS BELONG TO A BACK-OFFICE CALLER AND NOBODY ELSE, both ways round: the
            // registered-endpoint list is withheld below that rank, and withholding it FROM a back office
            // would be a different fault that an absence check alone would call clean.
            //
            // Keyed on what the REPLY says the caller is, not on this tool's three-way CallerKind. A
            // back-office operator signs in here as a member -- the run prints "back-office, confirmed;
            // member" -- so "kind is MEMBER" and "is not a back office" are different questions. Reading
            // them as one passed every anonymous run and failed on the first back-office one, which is the
            // whole argument for exercising a reply shape against a server instead of against its table.
            boolean backOffice = "backoffice".equals(map.get("caller"));
            for (String ofTheBackOffice : List.of("registered", "registeredByOverload"))
                if (map.containsKey(ofTheBackOffice) != backOffice)
                    return backOffice
                        ? "no '" + ofTheBackOffice + "' for a back-office caller"
                        : "'" + ofTheBackOffice + "' answered to a caller that is not a back office";
            if (!(map.get("scope") instanceof String scope) || scope.isBlank())
                return "no sentence saying what the answer covers";
            if (!(map.get("addresses") instanceof List<?> addresses) || addresses.isEmpty())
                return "addresses is not a non-empty list";
            for (Object row : addresses) {
                Map<?, ?> entry = asMap(row);
                if (entry == null
                    || !entry.keySet().containsAll(Set.of("address", "audience", "outcome", "refusedNow")))
                    return "an address row is not {address, audience, outcome, refusedNow}: " + summarise(row);
                // THE WORDING RULE, PINNED. An outcome that reads as permission would be a false assurance:
                // the entry guard is a floor, and the per-target ownership checks run after it, with the
                // argument this call never sends. The seam doc states the rule; this is what makes breaking
                // it fail a run rather than quietly turn the panel into a claim it cannot support.
                if (String.valueOf(entry.get("outcome")).toLowerCase(Locale.ROOT).contains("allow"))
                    return "an outcome reads as permission, not as what the door found: " + entry.get("outcome");
            }
            return null;
        });

    private static Map<CallerKind, Expect> memberElseRefused(Expect member) {
        Map<CallerKind, Expect> map = new LinkedHashMap<>();
        map.put(CallerKind.MEMBER, member);
        map.put(CallerKind.GUEST, refusedWith(NOT_AVAILABLE));
        map.put(CallerKind.ANONYMOUS, refusedWith(NOT_AVAILABLE));
        return map;
    }

    private static Map<CallerKind, Expect> everyone(Expect expect) {
        Map<CallerKind, Expect> map = new LinkedHashMap<>();
        for (CallerKind kind : CallerKind.values())
            map.put(kind, expect);
        return map;
    }

    /** A push endpoint no browser issued: https, unique per run, on a reserved name that cannot resolve. */
    static String madeUpPushEndpoint() {
        return "https://push.invalid/kbs-cli/" + UUID.randomUUID();
    }

    private static final List<EndpointCheck> CHECKS = List.of(
        new EndpointCheck("claimable-video", CLAIMABLE_BOOKINGS,
            "a member's claimable video bookings, in the declared shape; nobody else's caller is answered",
            () -> new Object[] { "video" }, memberElseRefused(CLAIMABLE_SHAPE)),
        new EndpointCheck("claimable-audio", CLAIMABLE_BOOKINGS,
            "the same for audio",
            () -> new Object[] { "audio" }, memberElseRefused(CLAIMABLE_SHAPE)),
        new EndpointCheck("claimable-unknown-scope", CLAIMABLE_BOOKINGS,
            "a scope that is neither video nor audio is refused, to everyone",
            () -> new Object[] { "everything" }, everyone(refusedWith(NOT_AVAILABLE))),
        new EndpointCheck("push-id-made-up-endpoint", PUSH_SUBSCRIPTION_ID,
            "an endpoint no browser issued has no row; only a member is answered at all",
            () -> new Object[] { madeUpPushEndpoint() }, memberElseRefused(NO_SUBSCRIPTION)),
        new EndpointCheck("push-id-not-https", PUSH_SUBSCRIPTION_ID,
            "an endpoint that is not https is refused, to everyone",
            () -> new Object[] { "http://push.invalid/kbs-cli" }, everyone(refusedWith(NOT_AVAILABLE))),
        new EndpointCheck("livestream-counts", LIVESTREAM_COUNTS,
            "counts per issue code and nothing else; only a member is answered",
            () -> new Object[] { 1 }, memberElseRefused(COUNTS_SHAPE)),
        new EndpointCheck("livestream-counts-zero-id", LIVESTREAM_COUNTS,
            "a scheduled item id that is not positive is refused, to everyone",
            () -> new Object[] { 0 }, everyone(refusedWith(NOT_AVAILABLE))),
        new EndpointCheck("cart-read-back-unknown-cart", CART_PENDING_BOOKINGS,
            "a cart nobody holds reads five empty results, to any caller — the uuid is the credential,"
            + " not the session",
            () -> new Object[] { UUID.randomUUID().toString(), 1, false, new Object[] { 1 } },
            everyone(EMPTY_CART_READ_BACK)),
        new EndpointCheck("cart-read-back-malformed", CART_PENDING_BOOKINGS,
            "three arguments instead of four are refused, to any caller",
            () -> new Object[] { UUID.randomUUID().toString(), 1, false },
            everyone(refusedWith(INVALID_CART_REQUEST))),
        new EndpointCheck("entry-guard-probe", ENTRY_GUARD_PROBE,
            "the door's verdict on every declared address, to any caller, with no back-office rows and no"
            + " outcome that reads as permission -- and nothing dispatched to any of them",
            () -> null, everyone(PROBE_SHAPE)));

    public static List<EndpointCheck> checks() {
        return CHECKS;
    }

    // ---------------------------------------------------------------------------------------------------
    // Plain-reply helpers

    static Map<?, ?> asMap(Object value) {
        return value instanceof Map<?, ?> map ? map : null;
    }

    /** A short rendering of a reply for a message — counts rather than contents for anything large. */
    public static String summarise(Object reply) {
        if (reply instanceof Collection<?> c && c.size() > 5)
            return "a list of " + c.size();
        String text = String.valueOf(reply);
        return text.length() > 200 ? text.substring(0, 200) + "…" : text;
    }

    /**
     * The reply as indented JSON-like text, for {@code call}. Rows of a query result are NOT printed, only
     * counted: the one endpoint returning rows returns booking details read with a credential, and the
     * question a call answers is the shape.
     */
    public static String render(Object reply) {
        StringBuilder sb = new StringBuilder();
        render(reply, sb, "");
        return sb.toString();
    }

    private static void render(Object value, StringBuilder sb, String indent) {
        if (value instanceof Map<?, ?> map) {
            if (map.containsKey("rowCount") && map.containsKey("rows")) {
                sb.append("{rowCount: ").append(map.get("rowCount"))
                  .append(", columns: ").append(map.get("columns"))
                  .append(", rows: (not printed)}");
                return;
            }
            if (map.isEmpty()) {
                sb.append("{}");
                return;
            }
            sb.append("{\n");
            List<String> lines = new ArrayList<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                StringBuilder line = new StringBuilder(indent + "  " + e.getKey() + ": ");
                render(e.getValue(), line, indent + "  ");
                lines.add(line.toString());
            }
            sb.append(String.join(",\n", lines)).append("\n").append(indent).append("}");
        } else if (value instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append("[]");
                return;
            }
            sb.append("[\n");
            List<String> lines = new ArrayList<>();
            for (Object element : list) {
                StringBuilder line = new StringBuilder(indent + "  ");
                render(element, line, indent + "  ");
                lines.add(line.toString());
            }
            sb.append(String.join(",\n", lines)).append("\n").append(indent).append("]");
        } else if (value instanceof String s) {
            sb.append('"').append(s).append('"');
        } else {
            sb.append(value);
        }
    }
}
