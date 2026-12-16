package org.kadampabookings.kbs.cli.readscope;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The server's HTTP surface, as the catalogue declares it.
 *
 * <h3>Why this is a resource</h3>
 *
 * <p>It is read the way its sibling {@link Endpoints#catalogue()} reads the bus catalogue: off the
 * classpath, beside the class that parses it, so the tool carries its own copy and needs no checkout
 * to be run from. It did not start there. Until 2026-12-14 the file was
 * {@code docs/security/http-route-catalogue.tsv} in the aggregate and was found by walking up from the
 * working directory, which worked from a repository and nowhere else -- and a walk-up has nothing to
 * fall back ON, since a tool run outside a checkout has no checkout above it to find.
 *
 * <p><b>It lives in THIS module rather than beside the bus catalogue</b>, and the asymmetry is the
 * point. {@code bus-endpoint-catalogue.tsv} sits in a shared module because the SERVER reads it at
 * runtime -- {@code BusCallEntryPolicy} asks it who may call an address -- so it has to be on the
 * server's classpath. Nothing on the server reads this one: its readers are a CI check and this tool.
 * Shipping 32 KB of prose and fifty-odd rows into every server deployment to feed one desktop panel
 * would be paying a deployment for a window. The precedent for an authoritative TSV in the module that
 * reads it, linked from the documentation index rather than filed in it, is {@code classification.tsv}.
 *
 * <p><b>What the move costs, stated rather than discovered:</b> this is the copy built into the tool,
 * so it is as old as the build. A catalogue edited in the repository does not change what this window
 * says until the module is rebuilt. That is the trade for being readable anywhere, and the panel names
 * it on screen rather than leaving a reader to assume they are looking at today's file.
 *
 * <h3>What the columns mean</h3>
 *
 * <p>The same three questions the bus catalogue asks, in the vocabulary of HTTP: who the caller is
 * established to be ({@code caller}), what ties that caller to the thing the call acts on
 * ({@code binding}), and whether a successful call changes anything ({@code kind}). The combination
 * worth looking for is a caller of {@code none} with a {@code kind} that writes -- a request nobody
 * has to be anybody to send, which changes stored data.
 *
 * @author Claude Code
 */
public final class HttpRoutes {

    private HttpRoutes() {
    }

    /** The catalogue: a resource in this package, beside this class. */
    public static final String CATALOGUE = "http-route-catalogue.tsv";

    /** Where it is EDITED, which is not where it is read -- named so the panel can say both. */
    public static final String SOURCE =
        "kbs3/kbs-cli-application/src/main/resources/org/kadampabookings/kbs/cli/readscope/"
        + CATALOGUE;

    /**
     * One route the server registers.
     *
     * @param path     the Vert.x path, parameters and all: {@code /payment/paypal/live/return/:id}
     *                 -- or {@code (global)} for a handler that runs on every request, or
     *                 {@code (regex .*)} for a route matched by pattern. Those are part of the
     *                 surface and have no literal path, so this column is a NAME, not a URL.
     *                 <b>Nor is it a key</b>: three paths appear on more than one row. A row is ONE
     *                 PATH AS ONE REGISTRATION ESTABLISHES IT, which is neither a path nor a
     *                 registration site -- the row count sits between the two, and equals neither.
     *                 A path gains a row when a second site registers it; a single site emits TWO
     *                 rows when it registers a literal prefix in a loop, which
     *                 {@code ServerDeeplModuleBooter} did for {@code /rest/deepl/translate*} and
     *                 {@code /rest/deepl/usage*} from one {@code router.route()} until both were
     *                 deleted on 2026-12-16. Saying "a row is a
     *                 registration site" is therefore wrong in both directions, and it has already
     *                 put a wrong sentence into docs/README.md once. A reader that kept one row per
     *                 path would report a surface smaller than the one that exists -- and the two
     *                 reasons a path repeats are not the same finding, so neither is the thing such
     *                 a reader would drop.
     *                 {@code /rest/audio/upload} is registered twice with IDENTICAL columns: an
     *                 admission guard that spends the upload ticket before the body is read, and the
     *                 handler that then takes the body -- two sites behind one guard. The second
     *                 reason is ONE PATH UNDER TWO METHODS, whose rows differ where it counts, and
     *                 <b>no surviving row demonstrates it</b>: the example was
     *                 {@code /rest/videos/library-video}, {@code GET}/{@code read} against
     *                 {@code DELETE}/{@code write-3p}, and it left with the ten {@code /rest/videos/*}
     *                 routes when they moved onto the bus. The parser must still keep both rows when
     *                 it comes back, which is why this is written as a rule and not as a description
     *                 of today's file -- a reader rebuilt around "every repeat is the same guard
     *                 twice" would be right about all three repeats now and wrong about the first
     *                 route that answers two verbs
     * @param methods  what it answers to -- {@code any} where the route is registered without one
     * @param module   the plugin that registers it, so a row can be traced to the code
     * @param caller   how the caller is established: {@code none}, {@code infra}, {@code bearer:...},
     *                 {@code signature:...}, {@code path}, or {@code ?} where nobody has worked it out.
     *                 {@code bearer:} is not a principal: it says the caller presents a secret that
     *                 stands for one, and the three in use differ in strength -- a server-minted
     *                 single-use upload ticket, a cache key in a URL, and the push endpoint the caller
     *                 already held
     * @param binding  what ties that caller to the thing acted on, or {@code n/a} when there is
     *                 nothing to tie -- {@code none} and {@code n/a} are NOT the same answer
     * @param kind     {@code read}, {@code write}, {@code write-3p}, {@code proxy}, {@code infra},
     *                 {@code static}, {@code redirect}, {@code absent}
     */
    public record Route(String path, String methods, String module, String caller,
                        String binding, String kind, String summary) {

        /** Whether a successful call changes something, by this catalogue's vocabulary. */
        public boolean writes() {
            return kind != null && kind.startsWith("write");
        }

        /** Whether nobody has to be anybody to send it. */
        public boolean unauthenticated() {
            return "none".equals(caller) || "?".equals(caller);
        }

        /**
         * THE COMBINATION WORTH SEEING AT A GLANCE: anybody may send it, and it changes stored data.
         *
         * <p>Not a verdict. A webhook is meant to be callable by a third party that holds no session,
         * and says so in its summary; the row is still worth finding in one keystroke, because the
         * difference between that and an oversight is a sentence somebody has to read.
         */
        public boolean openWrite() {
            return unauthenticated() && writes();
        }
    }

    /**
     * Every row of the bundled catalogue.
     *
     * <p>Throws rather than answering an empty list when the resource is not there, because the two
     * readings of an empty answer -- "this server registers no routes" and "this build dropped its
     * catalogue" -- are opposite facts, and a caller handed {@code List.of()} cannot tell them apart.
     * A build without it is broken; that is worth a sentence a reader can act on.
     */
    public static List<Route> catalogue() {
        try (InputStream resource = HttpRoutes.class.getResourceAsStream(CATALOGUE)) {
            if (resource == null)
                throw new IllegalStateException(
                    CATALOGUE + " is not on the classpath beside " + HttpRoutes.class.getName()
                    + ". It is a resource of kbs-cli-application, built from " + SOURCE
                    + " -- a build that dropped it is a broken build, not a server with no routes.");
            return parse(new String(resource.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            throw new IllegalStateException("Could not read " + CATALOGUE, unreadable);
        }
    }

    /**
     * The rows of a catalogue, with its prose left behind.
     *
     * <p>The file is mostly COMMENT -- a hundred and fifty lines of how each column is to be decided,
     * above and below fifty-odd rows -- so a parser that assumed the first line was the header, or
     * that every line had tabs in it, would read the explanation as data. A line is a row only when it
     * is not blank, does not open with {@code #}, and carries tabs; the first such line is the header
     * and is dropped by name rather than by position.
     */
    public static List<Route> parse(String text) {
        List<Route> routes = new ArrayList<>();
        boolean headerSeen = false;
        for (String line : text.split("\n", -1)) {
            String row = line.strip();
            if (row.isEmpty() || row.startsWith("#") || line.indexOf('\t') < 0)
                continue;
            String[] fields = line.split("\t", -1);
            if (!headerSeen) {
                headerSeen = true;
                if ("path".equals(fields[0].strip()))
                    continue;   // the header, named rather than counted
            }
            routes.add(new Route(at(fields, 0), at(fields, 1), at(fields, 2), at(fields, 3),
                                 at(fields, 4), at(fields, 5), at(fields, 6)));
        }
        return List.copyOf(routes);
    }

    /** A field that may not be there: a row the catalogue has not finished is still a row. */
    private static String at(String[] fields, int index) {
        return index < fields.length ? fields[index].strip() : "";
    }

    /** How the caller of such a route is established, in words. */
    public static String callerInWords(String caller) {
        String word = caller == null ? "" : caller.strip();
        if (word.startsWith("bearer:"))
            return "whoever holds " + word.substring("bearer:".length())
                   + " — possession of it is the whole guard";
        if (word.startsWith("signature:"))
            return "a third party proving itself by " + word.substring("signature:".length());
        return switch (word) {
            case "none" -> "NOBODY: the request carries nothing that says who sent it";
            case "infra" -> "the infrastructure — a handler, not a route somebody calls";
            case "path" -> "whatever the path says, which the caller writes";
            default -> "nobody has worked it out yet";
        };
    }

    /** What ties the caller to the thing the call acts on, in words. */
    public static String bindingInWords(String binding) {
        String word = binding == null ? "" : binding.strip();
        return switch (word) {
            case "n/a" -> "nothing to tie: the route acts on nothing in particular";
            case "none" -> "NOTHING — the caller names the target and no check says they may have it";
            case "?" -> "nobody has worked it out yet";
            default -> word;
        };
    }

    /** Whether a successful call changes anything, in words. */
    public static String kindInWords(String kind) {
        return switch (kind == null ? "" : kind.strip()) {
            case "read" -> "reads: a successful call changes nothing stored";
            case "write" -> "WRITES: a successful call changes stored data";
            case "write-3p" -> "WRITES at a third party: it changes something outside this system";
            case "proxy" -> "relays the request to another system";
            case "infra" -> "infrastructure: it runs on the way to something else";
            case "static" -> "serves files";
            case "redirect" -> "answers with somewhere else to go";
            case "absent" -> "does not ship: the plugin is not built in";
            default -> "nobody has worked out what it does";
        };
    }
}
