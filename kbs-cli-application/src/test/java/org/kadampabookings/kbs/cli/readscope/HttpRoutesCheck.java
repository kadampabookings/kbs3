package org.kadampabookings.kbs.cli.readscope;

import java.nio.file.Path;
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
 * <p><b>The live file is NOT ratcheted here, deliberately.</b> It is being rewritten as this is
 * written — ten routes are moving onto the bus or behind minted tickets — so a check that failed on a
 * vocabulary word it had not seen would fail on somebody else's work in progress. What is asserted of
 * the real file is only that it is found and that it parses into rows that look like routes; the
 * behaviour is pinned against a catalogue written here.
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
        "/not/finished\tGET\tsome-plugin\t?\t?\t?",
        "",
        "# And prose underneath, where a trailing note goes.");

    public static void main(String[] args) {
        section("The prose around the rows is not read as rows");
        List<HttpRoutes.Route> routes = HttpRoutes.parse(FABRICATED);
        check("five rows, and neither comment nor header among them: " + routes.size(),
              routes.size() == 5);
        boolean paths = true;
        for (HttpRoutes.Route route : routes)
            paths &= route.path().startsWith("/");
        check("every row is a path", paths);
        check("the header did not become a route",
              routes.stream().noneMatch(route -> "path".equals(route.path())));
        check("a row the catalogue has not finished is still a row, with the rest empty",
              routes.get(4).path().equals("/not/finished") && routes.get(4).summary().isEmpty());
        check("and its columns are what they were written as",
              routes.get(1).caller().equals("none") && routes.get(1).kind().equals("write"));

        section("The combination worth finding in one keystroke");
        check("anybody may send it and it writes: /rest/images/upload",
              routes.get(1).openWrite());
        check("a webhook that proves itself is not in that set",
              !routes.get(2).openWrite() && routes.get(2).writes());
        check("nor is an open READ, which is a different finding",
              !routes.get(3).openWrite() && routes.get(3).unauthenticated());
        check("a row nobody has judged counts as unauthenticated, not as settled",
              routes.get(4).unauthenticated());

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

        section("The catalogue in this checkout is found and reads as routes");
        Path root = args.length > 0 ? Path.of(args[0]) : Path.of("");
        Path found = HttpRoutes.find(root);
        check("found by walking up from " + root.toAbsolutePath(), found != null);
        if (found != null) {
            List<HttpRoutes.Route> live = null;
            try {
                live = HttpRoutes.read(found);
            } catch (Exception e) {
                check("it reads: " + e.getMessage(), false);
            }
            if (live != null) {
                check("it holds routes: " + live.size(), live.size() > 20);
                // NOT EVERY ROW IS A PATH, which this check first assumed and the file disproved:
                // seven rows read (global) or (regex .*), because a handler installed on every
                // request and a pattern route are part of the surface and have no literal path. The
                // assertion is what is actually true of a row -- it names something, and somebody has
                // said what it does.
                boolean shaped = true;
                for (HttpRoutes.Route route : live)
                    shaped &= !route.path().isEmpty() && !route.kind().isEmpty();
                check("every row names something and says what it does", shaped);
                // REPORTED, NOT ASSERTED: this number is meant to fall as the routes move onto the
                // bus and behind tickets, and a check that pinned it would fail on that work landing.
                long open = live.stream().filter(HttpRoutes.Route::openWrite).count();
                System.out.println("  --   " + open + " of " + live.size()
                                   + " are unauthenticated writes, as the catalogue stands today");
            }
        }
        check("and a directory with no checkout above it answers null, rather than guessing",
              HttpRoutes.find(Path.of(System.getProperty("java.io.tmpdir")).getRoot()) == null);

        System.out.println();
        System.out.println("HttpRoutesCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }
}
