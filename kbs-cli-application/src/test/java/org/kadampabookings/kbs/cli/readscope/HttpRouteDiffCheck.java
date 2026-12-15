package org.kadampabookings.kbs.cli.readscope;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Comparing the router a server actually holds with the catalogue that claims to describe it.
 *
 * <h3>What would otherwise go wrong silently</h3>
 *
 * <p><b>A difference in COUNT is not a difference in ROUTES.</b> A static pattern is declared once and
 * registered once per configured static route: on the staging table of 2026-12-15, two {@code /*} rows
 * in the catalogue are six live rows. A comparison that counted would have called a correct catalogue
 * wrong four times over on its first run, and the natural fix — making the catalogue list each host —
 * would have been a worse file written to satisfy a worse check. So the sets are compared on the name
 * and the counts are reported beside them.
 *
 * <p><b>The two sides do not spell the same route the same way.</b> A Vert.x route matches on a path,
 * on a regex, or on nothing; the catalogue writes the last two {@code (regex .*)} and {@code (global)}.
 * Get that wrong and eight infrastructure rows look like eight undeclared routes — a loud, confident,
 * entirely false finding, which is the worst thing a security check can produce, because the next
 * person turns it off.
 *
 * <p><b>An empty answer must not read as a clean one, nor as a catastrophe.</b> Comparing an empty
 * live table against the catalogue would report every declared route as "not registered". Compared the
 * other way, a server that answered nothing would agree with a catalogue of nothing. Both are refused
 * at {@link HttpRouteDiff#of} rather than reported.
 *
 * <p><b>A route the catalogue calls 'absent' and the server serves is not "undeclared".</b> It has a
 * row; the row is wrong in a specific and more interesting way. Reporting it under the generic heading
 * would lose exactly the fact worth acting on.
 *
 * <h3>What is NOT pinned here, deliberately</h3>
 *
 * <p>The real staging table is not a fixture. The catalogue is still being rewritten — the ten video
 * routes went in one release, the image routes are being secured in another — and a check that pinned
 * today's 35 names would fail on somebody else's work landing, which is the fault
 * {@link HttpRoutesCheck} already records for the same file. The logic is pinned against tables written
 * below; the real comparison is what {@code call http-routes --diff} does against a running server.
 *
 * <p>The rules were measured against that real table once, on 2026-12-15, before any of this was
 * written: 45 live rows normalised to 35 names, the catalogue declared 35 deployed and 4 absent, and
 * all three finding sets came back empty. That is why the normalisation is the shape it is.
 *
 * @author Claude Code
 */
public class HttpRouteDiffCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok)
            pass++;
        else
            fail++;
    }

    /** A live route row, as the {@code http-routes} reply carries it. */
    private static Map<String, Object> live(String path, String regex) {
        Map<String, Object> row = new HashMap<>();
        if (path != null)
            row.put("path", path);
        if (regex != null)
            row.put("regex", regex);
        row.put("shape", path != null ? "exact" : regex != null ? "regex" : "all");
        return row;
    }

    private static HttpRoutes.Route row(String path, String kind) {
        return new HttpRoutes.Route(path, "any", "a-module", "none", "none", kind, "what it does");
    }

    private static Set<HttpRouteDiff.Kind> kindsOf(HttpRouteDiff.Report report) {
        Set<HttpRouteDiff.Kind> kinds = new LinkedHashSet<>();
        for (HttpRouteDiff.Finding finding : report.findings())
            kinds.add(finding.kind());
        return kinds;
    }

    public static void main(String[] args) {
        System.out.println("How a live route names itself, in the catalogue's notation");
        check("a path names itself", "/health".equals(HttpRouteDiff.nameOf(live("/health", null))));
        check("a regex route is '(regex ...)'",
            "(regex .*\\.cache\\.js)".equals(HttpRouteDiff.nameOf(live(null, ".*\\.cache\\.js"))));
        check("a route that matches everything is '(global)'",
            "(global)".equals(HttpRouteDiff.nameOf(live(null, null))));
        // A BLANK IS NOT A NAME. An empty path string would otherwise become a key of its own, and every
        // match-all route carrying one would be reported as the same undeclared route.
        check("a blank path falls through to the regex", "(regex .*)".equals(HttpRouteDiff.nameOf(live("", ".*"))));
        check("a blank path and no regex is '(global)'", "(global)".equals(HttpRouteDiff.nameOf(live("", null))));

        System.out.println("A table that matches its catalogue");
        List<HttpRoutes.Route> catalogue = List.of(
            row("/health", "read"), row("/*", "static"), row("/*", "static"),
            row("(global)", "infra"), row("(regex .*)", "infra"),
            row("/login/google", "absent"));
        List<Map<String, Object>> table = List.of(
            live("/health", null), live("/*", null), live(null, null), live(null, ".*"));
        HttpRouteDiff.Report agreed = HttpRouteDiff.compare(table, catalogue);
        check("they agree", agreed.agrees());
        check("nothing is reported", agreed.findings().isEmpty());
        check("the live names are counted", agreed.liveNames() == 4);
        check("the declared names are counted, once each however many rows say them", agreed.declared() == 4);
        check("the absent names are counted apart", agreed.absent() == 1);

        System.out.println("The same table with a pattern registered once per host");
        // THE CASE THAT DECIDED THE DESIGN: six live /* rows against two catalogue rows is agreement.
        List<Map<String, Object>> perHost = new ArrayList<>(table);
        perHost.add(live("/*", null));
        perHost.add(live("/*", null));
        HttpRouteDiff.Report hosts = HttpRouteDiff.compare(perHost, catalogue);
        check("a pattern registered three times is still agreement", hosts.agrees());
        check("and the count is reported, not hidden", hosts.liveCounts().get("/*") == 3);
        check("the line says how many", String.join("\n", hosts.lines()).contains("4 name(s) live"));

        System.out.println("A route serving traffic that no row names");
        List<Map<String, Object>> extra = new ArrayList<>(table);
        extra.add(live("/rest/new-thing", null));
        HttpRouteDiff.Report undeclared = HttpRouteDiff.compare(extra, catalogue);
        check("it does not agree", !undeclared.agrees());
        check("exactly one finding", undeclared.findings().size() == 1);
        check("and it is UNDECLARED", kindsOf(undeclared).equals(Set.of(HttpRouteDiff.Kind.UNDECLARED)));
        check("it names the route", "/rest/new-thing".equals(undeclared.findings().get(0).name()));
        check("the line shouts it", String.join("\n", undeclared.lines()).contains("LIVE BUT NOT DECLARED"));

        System.out.println("A row that describes a route the server does not register");
        List<Map<String, Object>> fewer = List.of(live("/health", null), live("/*", null), live(null, null));
        HttpRouteDiff.Report missing = HttpRouteDiff.compare(fewer, catalogue);
        check("it does not agree", !missing.agrees());
        check("it is NOT_REGISTERED, not UNDECLARED",
            kindsOf(missing).equals(Set.of(HttpRouteDiff.Kind.NOT_REGISTERED)));
        check("it names the row", "(regex .*)".equals(missing.findings().get(0).name()));

        System.out.println("A row that says the code does not ship, and a server serving it");
        List<Map<String, Object>> shipped = new ArrayList<>(table);
        shipped.add(live("/login/google", null));
        HttpRouteDiff.Report absent = HttpRouteDiff.compare(shipped, catalogue);
        check("it does not agree", !absent.agrees());
        // THE PRECEDENCE THAT MATTERS: it has a row, so it is not "undeclared" -- the row is wrong in a
        // more specific way, and saying the generic thing would lose it.
        check("it is ABSENT_BUT_LIVE and nothing else",
            kindsOf(absent).equals(Set.of(HttpRouteDiff.Kind.ABSENT_BUT_LIVE)));
        check("exactly one finding, not one of each", absent.findings().size() == 1);
        check("the line shouts it", String.join("\n", absent.lines()).contains("DECLARED ABSENT, BUT LIVE"));

        System.out.println("Several at once, worst first");
        List<Map<String, Object>> messy = new ArrayList<>(fewer);
        messy.add(live("/rest/new-thing", null));
        messy.add(live("/login/google", null));
        HttpRouteDiff.Report all = HttpRouteDiff.compare(messy, catalogue);
        check("all three kinds are reported", kindsOf(all).size() == 3);
        check("the one that matters is first",
            all.findings().get(0).kind() == HttpRouteDiff.Kind.UNDECLARED);

        System.out.println("A reply this cannot read is refused, not guessed at");
        check("a reply that is not an object", refuses(() -> HttpRouteDiff.of("not an object")));
        check("a reply with no routes list", refuses(() -> HttpRouteDiff.of(Map.of("scope", "everything"))));
        // THE ONE THAT WOULD HAVE LOOKED LIKE A FINDING: 35 declared rows against nothing live.
        check("a reply whose route table is empty",
            refuses(() -> HttpRouteDiff.of(Map.of("scope", "everything", "routes", List.of()))));

        System.out.println("End to end, against the catalogue this build actually bundles");
        // Not a pin on its contents: the table is BUILT from the catalogue, so this says the whole path
        // (unpack the reply, read the resource, compare, print) holds together, and nothing more.
        List<Map<String, Object>> fromCatalogue = new ArrayList<>();
        for (HttpRoutes.Route route : HttpRoutes.catalogue())
            if (!"absent".equals(route.kind()))
                fromCatalogue.add(route.path().startsWith("(regex ")
                    ? live(null, route.path().substring(7, route.path().length() - 1))
                    : "(global)".equals(route.path()) ? live(null, null) : live(route.path(), null));
        HttpRouteDiff.Report real = HttpRouteDiff.of(Map.of("scope", "everything", "routes", fromCatalogue));
        check("a table built from the catalogue agrees with it", real.agrees());
        check("and it compared a real number of routes", real.declared() > 20);

        System.out.println();
        System.out.println("HttpRouteDiffCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    private static boolean refuses(Runnable call) {
        try {
            call.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }
}
