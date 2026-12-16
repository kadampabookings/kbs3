package org.kadampabookings.kbs.cli.readscope;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What one {@code entry-guard-probe} reply says, in the few lines worth reading.
 *
 * <h3>Why this is not in either surface</h3>
 *
 * <p>The reply is 133 address rows and prints as about 950 lines. Every number worth having out of it —
 * how the door answers this caller, what enforcement would change, whether the server registered what
 * the catalogue declares — is a count over those rows, and a count written twice is two counts that
 * will one day disagree. The window and the command line therefore share this, as they already share
 * {@link Endpoints#argumentsOf}: the tool says one thing about a reply, whichever surface asked.
 *
 * <h3>What it refuses to say</h3>
 *
 * <p><b>Nothing here is called allowed.</b> The probe answers for the entry listener, which is a floor:
 * it sees a caller and an address, never the row a call is about, and a frame addressed straight at an
 * endpoint does not pass it at all. The reply carries that sentence in {@code scope} and this prints it,
 * because a matrix of ticks with the caveat left in the documentation is a matrix of ticks.
 *
 * <p>The same care applies to {@link #wouldChangeOnEnforcing()}. Those rows are not faults — a back-office
 * address refusing an anonymous caller is the system working. They are what the door would START refusing,
 * which is the shortlist worth reading before a stage turns on, and reading it is how
 * {@code cartPendingBookings} was found to be declared for an audience its real caller never has.
 *
 * @author Claude Code
 */
public final class EntryGuardReport {

    /** One address as the door sees it for the caller that asked. */
    public record Row(String address, String audience, String outcome, boolean refusedNow) {
        /** Whether the door places the caller below this address's declared audience. */
        public boolean belowAudience() {
            return outcome != null && outcome.contains("below");
        }
    }

    private static final Set<String> REQUIRED =
        Set.of("scope", "guardWired", "caller", "enforcing", "addresses", "withheld");

    private final String scope, caller;
    private final boolean guardWired, enforcing;
    private final int withheld;
    private final List<Row> rows;
    /** Addresses this server registered, or null when the caller was not shown them. */
    private final List<String> registeredByClass, registeredByOverload;

    private EntryGuardReport(String scope, String caller, boolean guardWired, boolean enforcing, int withheld,
                             List<Row> rows, List<String> registeredByClass, List<String> registeredByOverload) {
        this.scope = scope;
        this.caller = caller;
        this.guardWired = guardWired;
        this.enforcing = enforcing;
        this.withheld = withheld;
        this.rows = List.copyOf(rows);
        this.registeredByClass = registeredByClass == null ? null : List.copyOf(registeredByClass);
        this.registeredByOverload = registeredByOverload == null ? null : List.copyOf(registeredByOverload);
    }

    /**
     * Reads a probe reply.
     *
     * <p>A missing field is REFUSED rather than defaulted. A report that quietly prints "enforcing: false"
     * because the field was absent says the stage is observing when nothing said so, and that is the one
     * sentence in this output nobody should ever read from a guess.
     *
     * @throws IllegalArgumentException if this is not a probe reply
     */
    public static EntryGuardReport of(Object reply) {
        Map<?, ?> map = Endpoints.asMap(reply);
        if (map == null)
            throw new IllegalArgumentException("not an entry-guard reply: expected an object, got "
                                               + Endpoints.summarise(reply));
        for (String field : REQUIRED)
            if (!map.containsKey(field))
                throw new IllegalArgumentException("not an entry-guard reply: no '" + field + "' in it");
        if (!(map.get("addresses") instanceof List<?> addresses))
            throw new IllegalArgumentException("not an entry-guard reply: 'addresses' is not a list");

        List<Row> rows = new ArrayList<>();
        for (Object entry : addresses) {
            Map<?, ?> row = Endpoints.asMap(entry);
            if (row == null || !row.keySet().containsAll(Set.of("address", "audience", "outcome", "refusedNow")))
                throw new IllegalArgumentException("an address row is not {address, audience, outcome,"
                                                   + " refusedNow}: " + Endpoints.summarise(entry));
            rows.add(new Row(string(row.get("address")), string(row.get("audience")),
                             string(row.get("outcome")), Boolean.TRUE.equals(row.get("refusedNow"))));
        }
        return new EntryGuardReport(string(map.get("scope")), string(map.get("caller")),
                                    Boolean.TRUE.equals(map.get("guardWired")),
                                    Boolean.TRUE.equals(map.get("enforcing")),
                                    map.get("withheld") instanceof Number n ? n.intValue() : 0,
                                    rows, addressesOf(map.get("registered")),
                                    addressesOf(map.get("registeredByOverload")));
    }

    /**
     * The addresses in a {@code registered} list, or null when the field was absent.
     *
     * <p>Its entries read {@code address -> EndpointClass}. Comparing them whole against bare addresses
     * reports every row as differing in both directions, which is what the first reading of this reply
     * did: 133 declared, 133 registered, and 131 "missing" each way. The arrow is the key.
     */
    private static List<String> addressesOf(Object value) {
        if (!(value instanceof List<?> list))
            return null;
        List<String> addresses = new ArrayList<>();
        for (Object entry : list) {
            String text = string(entry);
            int arrow = text.indexOf(" -> ");
            addresses.add(arrow < 0 ? text.trim() : text.substring(0, arrow).trim());
        }
        return addresses;
    }

    private static String string(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    public String scope()      { return scope; }
    public String caller()     { return caller; }
    public boolean guardWired(){ return guardWired; }
    public boolean enforcing() { return enforcing; }
    public int withheld()      { return withheld; }
    public List<Row> rows()    { return rows; }

    /** Whether the caller was shown what this server registered; only a back office is. */
    public boolean hasRegistry() {
        return registeredByClass != null || registeredByOverload != null;
    }

    public List<String> registeredByClass()    { return registeredByClass; }
    public List<String> registeredByOverload() { return registeredByOverload; }

    /** How many addresses carry each (audience, outcome), in a stable order. */
    public Map<String, Integer> countsByAudienceAndOutcome() {
        Map<String, Integer> counts = new TreeMap<>();
        for (Row row : rows)
            counts.merge(row.audience() + "\t" + row.outcome(), 1, Integer::sum);
        return counts;
    }

    /**
     * The addresses the door places this caller below and lets through anyway.
     *
     * <p>Empty once a stage enforces for this caller's rank, and empty for a caller above everything. It
     * is the list that changes when a stage turns on, not a list of faults.
     */
    public List<Row> wouldChangeOnEnforcing() {
        List<Row> changing = new ArrayList<>();
        for (Row row : rows)
            if (row.belowAudience() && !row.refusedNow())
                changing.add(row);
        return changing;
    }

    /** Declared in the catalogue this server loaded but not registered by it, or empty when unknowable. */
    public List<String> declaredNotRegistered() {
        if (!hasRegistry())
            return List.of();
        Set<String> registered = new java.util.HashSet<>();
        if (registeredByClass != null) registered.addAll(registeredByClass);
        if (registeredByOverload != null) registered.addAll(registeredByOverload);
        List<String> missing = new ArrayList<>();
        for (Row row : rows)
            if (!registered.contains(row.address()))
                missing.add(row.address());
        return missing;
    }

    /** Registered by this server but absent from the catalogue it loaded, or empty when unknowable. */
    public List<String> registeredNotDeclared() {
        if (!hasRegistry())
            return List.of();
        Set<String> declared = new java.util.HashSet<>();
        for (Row row : rows)
            declared.add(row.address());
        List<String> extra = new ArrayList<>();
        if (registeredByClass != null)
            for (String address : registeredByClass) if (!declared.contains(address)) extra.add(address);
        if (registeredByOverload != null)
            for (String address : registeredByOverload) if (!declared.contains(address)) extra.add(address);
        return extra;
    }

    /**
     * The summary, one line per entry, for a terminal to print and a window to lay out.
     *
     * <p>Returned as lines rather than as one string so a surface can style them; neither surface decides
     * what they SAY, which is the whole reason this is here rather than in two places.
     */
    public List<String> lines() {
        List<String> out = new ArrayList<>();
        out.add("caller      " + caller + (guardWired ? "" : "   ← NO GUARD IS WIRED: nothing is judging"));
        out.add("stage       " + (enforcing ? "ENFORCING" : "observing")
                + " — " + (enforcing ? "a caller below the declared audience is refused"
                                     : "a caller below the declared audience is still let through"));
        out.add("addresses   " + rows.size() + " declared"
                + (withheld > 0 ? ", " + withheld + " withheld from this caller" : ""));
        out.add("");
        out.add("  " + pad("audience", 11) + pad("outcome", 34) + "n");
        for (Map.Entry<String, Integer> entry : countsByAudienceAndOutcome().entrySet()) {
            String[] parts = entry.getKey().split("\t", 2);
            out.add("  " + pad(parts[0], 11) + pad(parts[1], 34) + entry.getValue());
        }
        out.add("");
        List<Row> changing = wouldChangeOnEnforcing();
        out.add("enforcing would newly refuse this caller at " + changing.size() + " of " + rows.size()
                + (changing.isEmpty() ? "" : "   (not faults — the shortlist to read before a stage turns on)"));
        if (hasRegistry()) {
            int byClass = registeredByClass == null ? 0 : registeredByClass.size();
            int byOverload = registeredByOverload == null ? 0 : registeredByOverload.size();
            List<String> missing = declaredNotRegistered(), extra = registeredNotDeclared();
            // WHOSE CATALOGUE. The one THIS SERVER loaded, never the one in the reader's working tree.
            // The two part company whenever the deployment is not the commit being read, which is the
            // ordinary state of affairs while something is being tested on staging. Said as only "the
            // catalogue", this line invites exactly the wrong reading -- a repository-against-live diff,
            // which it has never been and cannot be: the declarations in it came from the server too.
            // What compares a working tree against a built artifact is check-endpoint-catalogue.py.
            out.add("registry    " + byClass + " by class + " + byOverload + " by overload = "
                    + (byClass + byOverload) + "; "
                    + (missing.isEmpty() && extra.isEmpty()
                           ? "agrees with the catalogue this server loaded, both ways"
                           : "against the catalogue this server loaded: " + missing.size()
                             + " declared and not registered, " + extra.size()
                             + " registered and not declared"));
            for (String address : missing) out.add("              declared, NOT registered: " + address);
            for (String address : extra)   out.add("              registered, NOT declared: " + address);
        } else
            out.add("registry    not shown to this caller — a back office is told what the server registered");
        out.add("");
        out.add(scope);
        return out;
    }

    private static String pad(String text, int width) {
        StringBuilder sb = new StringBuilder(text);
        while (sb.length() < width)
            sb.append(' ');
        return sb.toString();
    }
}
