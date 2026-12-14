package org.kadampabookings.kbs.cli.readscope;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The server's HTTP surface, as the catalogue declares it.
 *
 * <h3>Why this is read from a file in the repository</h3>
 *
 * <p>Its sibling, {@link Endpoints#catalogue()}, reads a classpath RESOURCE: the bus catalogue lives
 * inside {@code modality-fork} and travels in the jar, so the window can read it wherever it runs.
 * This one is {@code docs/security/http-route-catalogue.tsv} in the aggregate, which is not on any
 * classpath — so it is found by walking up from the working directory, and the panel says plainly when
 * it is not there rather than drawing an empty table that looks like a server with no routes.
 *
 * <p>That is deliberate for now and not a conclusion. The file is being edited as this is written: ten
 * routes are moving onto the bus or behind server-minted tickets, so the shape of the catalogue is in
 * motion. Reading it where it lives means the panel shows today's truth on every open, and the
 * question of whether it should become a resource can be answered once it has stopped moving.
 *
 * <h3>What the columns mean</h3>
 *
 * <p>The same three questions the bus catalogue asks, in the vocabulary of HTTP: who the caller is
 * established to be ({@code caller}), what ties that caller to the thing the call acts on
 * ({@code binding}), and whether a successful call changes anything ({@code kind}). The combination
 * worth looking for is a caller of {@code none} with a {@code kind} that writes — a request nobody
 * has to be anybody to send, which changes stored data.
 *
 * @author Claude Code
 */
public final class HttpRoutes {

    private HttpRoutes() {
    }

    /** Where the catalogue lives, relative to the root of the aggregate checkout. */
    public static final String CATALOGUE = "docs/security/http-route-catalogue.tsv";

    /**
     * One route the server registers.
     *
     * @param path     the Vert.x path, parameters and all: {@code /payment/paypal/live/return/:id}
     *                 -- or {@code (global)} for a handler that runs on every request, or
     *                 {@code (regex .*)} for a route matched by pattern. Those are part of the
     *                 surface and have no literal path, so this column is a NAME, not a URL
     * @param methods  what it answers to — {@code any} where the route is registered without one
     * @param module   the plugin that registers it, so a row can be traced to the code
     * @param caller   how the caller is established: {@code none}, {@code infra}, {@code bearer:…},
     *                 {@code signature:…}, {@code path}, or {@code ?} where nobody has worked it out
     * @param binding  what ties that caller to the thing acted on, or {@code n/a} when there is
     *                 nothing to tie — {@code none} and {@code n/a} are NOT the same answer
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
     * The catalogue found by walking up from {@code from}, or null when no checkout is above it.
     *
     * <p>Upward rather than a fixed path, because the window is run from wherever its {@code conf}
     * directory is — the aggregate root for one person, a module directory for another, a scratch
     * directory under a check harness for a third. The walk stops at the filesystem root and answers
     * null, which the panel reports as "not found here" along with what it looked for.
     */
    public static Path find(Path from) {
        Path at = from == null ? Path.of("") : from;
        at = at.toAbsolutePath();
        while (at != null) {
            Path candidate = at.resolve(CATALOGUE);
            if (Files.isReadable(candidate))
                return candidate;
            at = at.getParent();
        }
        return null;
    }

    public static List<Route> read(Path file) throws IOException {
        return parse(Files.readString(file, StandardCharsets.UTF_8));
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
