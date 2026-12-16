package org.kadampabookings.kbs.cli.readscope;

import java.util.List;

/**
 * Reading the HTTP route catalogue: the shape of the file, and the words it uses.
 *
 * <h3>What would otherwise go wrong silently</h3>
 *
 * <p><b>The prose is read as data.</b> The file is 150 lines of explanation around 50-odd rows, with
 * comment blocks above AND below them. A parser that took the first line as a header, or assumed
 * every line had tabs, would list a paragraph as a route — and a table of routes is exactly the kind
 * of thing nobody counts.
 *
 * <p><b>{@code none} and {@code n/a} get said the same way.</b> The catalogue's own header insists on
 * the difference: {@code n/a} is "there is nothing to tie a caller to", {@code none} is "there is
 * something, and nothing checks it". Collapsing them in the window would turn its most load-bearing
 * distinction into a formatting detail.
 *
 * <p><b>The live file is NOT ratcheted here, deliberately.</b> It is still being rewritten — ten
 * video routes are to be deleted a release after the current one, because blue/green leaves a back
 * office on the old build talking to the new server — so a check that pinned its row count or its
 * vocabulary would fail on somebody else's work landing. CI's own ratchet
 * (scripts/ci/check-http-route-catalogue.py) is where the file is held to the source. What is asserted
 * here is that the catalogue LOADS and parses into rows that look like routes; behaviour is pinned
 * against a catalogue written below.
 *
 * @author Claude Code
 */
public class HttpRoutesCheck {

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

    private static final String FABRICATED = String.join("\n",
        "# A catalogue begins with prose, and this line has no tabs in it at all.",
        "#\tand this comment DOES have a tab, which is why comments are found by their hash",
        "",
        "path\tmethods\tmodule\tcaller\tbinding\tkind\tsummary",
        "/health\tGET\thttp-plugin\tinfra\tn/a\tinfra\tWhat the load balancer polls.",
        "/rest/images/upload\tany\timages-plugin\tnone\tnone\twrite\tThe client names the key.",
        "/payment/stripe/live/webhook\tany\tstripe-plugin\tsignature:hmac\tbody+object\twrite\tProves it.",
        "/rest/videos/library\tGET\tbunny-plugin\tnone\tnone\tread\tResolves credentials.",
        "/rest/audio/upload\tPOST\taudio-plugin\tbearer:upload-ticket\tslot\tinfra\tSpends the ticket.",
        "/rest/audio/upload\tPOST\taudio-plugin\tbearer:upload-ticket\tslot\twrite\tThen takes the body.",
        "/not/finished\tGET\tsome-plugin\t?\t?\t?",
        "",
        "# And prose underneath, where a trailing note goes.");

    /** The first row naming that path -- asked by NAME, because a row inserted above moves indexes. */
    private static HttpRoutes.Route row(List<HttpRoutes.Route> routes, String path) {
        return routes.stream().filter(r -> r.path().equals(path)).findFirst()
                     .orElseThrow(() -> new IllegalStateException("no such row: " + path));
    }

    public static void main(String[] args) {
        section("The prose around the rows is not read as rows");
        List<HttpRoutes.Route> routes = HttpRoutes.parse(FABRICATED);
        check("seven rows, and neither comment nor header among them: " + routes.size(),
              routes.size() == 7);
        boolean paths = true;
        for (HttpRoutes.Route route : routes)
            paths &= route.path().startsWith("/");
        check("every row is a path", paths);
        check("the header did not become a route",
              routes.stream().noneMatch(route -> "path".equals(route.path())));
        check("a row the catalogue has not finished is still a row, with the rest empty",
              row(routes, "/not/finished").summary().isEmpty());
        check("and its columns are what they were written as",
              row(routes, "/rest/images/upload").caller().equals("none")
              && row(routes, "/rest/images/upload").kind().equals("write"));

        section("The combination worth finding in one keystroke");
        check("anybody may send it and it writes: /rest/images/upload",
              row(routes, "/rest/images/upload").openWrite());
        check("a webhook that proves itself is not in that set",
              !row(routes, "/payment/stripe/live/webhook").openWrite()
              && row(routes, "/payment/stripe/live/webhook").writes());
        check("nor is an open READ, which is a different finding",
              !row(routes, "/rest/videos/library").openWrite()
              && row(routes, "/rest/videos/library").unauthenticated());
        check("a row nobody has judged counts as unauthenticated, not as settled",
              row(routes, "/not/finished").unauthenticated());
        check("and a ticket spent before the body is not unauthenticated at all",
              !row(routes, "/rest/audio/upload").unauthenticated());

        section("none and n/a are not the same answer, and are not said the same way");
        // THE CATALOGUE'S OWN DISTINCTION. n/a is "there is nothing to tie"; none is "there is
        // something, and nothing checks it". One is a shrug and the other is a finding.
        check("they read differently",
              !HttpRoutes.bindingInWords("none").equals(HttpRoutes.bindingInWords("n/a")));
        check("and the finding is the loud one",
              HttpRoutes.bindingInWords("none").contains("NOTHING"));
        check("an unknown caller is named as unknown, not as safe",
              HttpRoutes.callerInWords("?").contains("nobody has worked it out"));
        check("a bearer says what holding it buys",
              HttpRoutes.callerInWords("bearer:htmlCacheKey").contains("htmlCacheKey"));
        check("a signature names who proves themselves",
              HttpRoutes.callerInWords("signature:hmac").contains("hmac"));
        check("a write at a third party is not said the same way as a write here",
              !HttpRoutes.kindInWords("write-3p").equals(HttpRoutes.kindInWords("write")));

        section("A path is not a key: one route registered twice is two rows");
        // THE SHAPE A CARELESS READER LOSES. /rest/audio/upload is registered twice -- a guard that
        // spends the upload ticket before the body is read, and the handler that then takes it -- and
        // four paths in the live file appear on more than one row. A parser that keyed by path, or
        // deduped "for tidiness", would drop the guard and report a surface smaller than the one that
        // exists, which is the direction a security reading must never round in.
        long uploadRows = routes.stream().filter(r -> r.path().equals("/rest/audio/upload")).count();
        check("both registration sites survive parsing: " + uploadRows, uploadRows == 2);
        check("and they are told apart by what they do, not by their path",
              routes.stream().filter(r -> r.path().equals("/rest/audio/upload"))
                        .filter(HttpRoutes.Route::writes).count() == 1);

        section("The catalogue bundled with this tool loads and reads as routes");
        // NO PATH AND NO WORKING DIRECTORY. Until 2026-12-14 this walked up from the working directory
        // for a document in the aggregate, which worked from a checkout and nowhere else. It is a
        // resource of kbs-cli-application now, so what is asserted is that the build carries it.
        List<HttpRoutes.Route> live = null;
        try {
            live = HttpRoutes.catalogue();
        } catch (Exception missing) {
            check("the resource is on the classpath: " + missing.getMessage(), false);
        }
        if (live != null) {
            check("it holds routes: " + live.size(), live.size() > 20);
            // NOT EVERY ROW IS A PATH, which this check first assumed and the file disproved: seven
            // rows read (global) or (regex .*), because a handler installed on every request and a
            // pattern route are part of the surface and have no literal path. The assertion is what is
            // actually true of a row -- it names something, and somebody has said what it does.
            boolean shaped = true;
            for (HttpRoutes.Route route : live)
                shaped &= !route.path().isEmpty() && !route.kind().isEmpty();
            check("every row names something and says what it does", shaped);
            // REPORTED, NOT ASSERTED: both numbers are meant to move as routes go onto the bus and
            // behind tickets, and a check that pinned them would fail on that work landing.
            long open = live.stream().filter(HttpRoutes.Route::openWrite).count();
            long distinctPaths = live.stream().map(HttpRoutes.Route::path).distinct().count();
            System.out.println("  --   " + open + " of " + live.size()
                               + " are unauthenticated writes, as the catalogue stands today");
            // ROWS, not registration sites: one site registering a literal prefix in a loop emits two
            // rows (ServerDeeplModuleBooter did, until it was deleted), so the row count is not the site
            // count. Calling them the same thing is the error that reached docs/README.md.
            System.out.println("  --   " + live.size() + " rows over " + distinctPaths
                               + " distinct paths");
        }

        System.out.println();
        System.out.println("HttpRoutesCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }
}
