package org.kadampabookings.kbs.cli.readscope;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What the running server's router holds, against what {@link HttpRoutes#CATALOGUE} says it holds.
 *
 * <h3>Why this can exist now and could not before</h3>
 *
 * <p>The catalogue was written by reading the source, and a CI ratchet holds it to the source. That
 * catches a route somebody ADDS to the tree. It cannot catch a route the deployed server registers that
 * the tree does not obviously contain — a path assembled from a configuration key, a plugin present in
 * one environment's jar and not another's, a handler registered by a library. The bus catalogue has a
 * runtime registry to reconcile against; the HTTP side had nothing, and the note that mapped this
 * surface said so: "there is no runtime registry to reconcile against as the bus has".
 *
 * <p>There is one now. The {@code http-routes} endpoint reads the live router's own table, so the
 * declaration can be compared with the thing it declares, against a server that is actually running.
 *
 * <h3>The three questions, and why they are three rather than one</h3>
 *
 * <ul>
 *   <li><b>Live but not declared.</b> The dangerous one: a route serving traffic that nobody has
 *       classified, so nobody has asked what establishes its caller. Every gap found in this surface
 *       stayed invisible for exactly as long as nobody had listed it.
 *   <li><b>Declared deployed but not live.</b> Not dangerous, and not nothing: the catalogue is being
 *       read as a map of the running server, so a row describing a route that is gone misleads whoever
 *       reads it next — and it is how a row that was once true quietly becomes fiction.
 *   <li><b>Declared {@code absent} but live.</b> The inverse check. {@code absent} means "registered by
 *       code that is NOT in the deployed jar", which the CI checker tests against the built jar. This
 *       tests it against the server that is running, which is a different claim: a jar can contain what
 *       an environment does not boot, and an environment can boot what this build's jar never had.
 * </ul>
 *
 * <h3>Comparing on the name, and counting separately</h3>
 *
 * <p>The two sides do not agree on multiplicity and should not be made to. A static pattern is declared
 * ONCE and registered once per configured static route — three times on a deployed server — and the
 * catalogue says so in its own header. So the sets are compared on the name alone and the counts are
 * reported beside them, rather than a difference in count being called a finding. A count that changes
 * is worth a human glance; it is not by itself a route nobody classified.
 *
 * @author Claude Code
 */
public final class HttpRouteDiff {

    private HttpRouteDiff() {
    }

    /**
     * How a live route names itself, in the catalogue's own notation.
     *
     * <p>The join is on this string and nothing else, which is why both notations live here rather than
     * being spelled out at each call site. A Vert.x route matches on a path, on a regex, or on nothing
     * at all; the catalogue writes those three as {@code /some/path}, {@code (regex .*)} and
     * {@code (global)}, and a reader who has only ever seen the file would not guess the last two.
     */
    public static String nameOf(Map<?, ?> liveRow) {
        Object path = liveRow.get("path");
        if (path instanceof String named && !named.isBlank())
            return named;
        Object regex = liveRow.get("regex");
        if (regex instanceof String pattern && !pattern.isBlank())
            return "(regex " + pattern + ")";
        return "(global)";
    }

    /** One way the two sides disagree. */
    public enum Kind {
        /** Serving traffic, and in no row of the catalogue. */
        UNDECLARED,
        /** A row says the server registers this, and the server does not. */
        NOT_REGISTERED,
        /** A row says the code is not in the deployed jar, and the server is serving it. */
        ABSENT_BUT_LIVE
    }

    /**
     * One disagreement, in words a person can act on.
     *
     * @param liveCount    how many times the live table holds it (0 when it does not)
     * @param declaredRows how many catalogue rows name it (0 when none do)
     */
    public record Finding(Kind kind, String name, int liveCount, int declaredRows, String says) {
    }

    /**
     * The whole answer, including the part that is usually empty.
     *
     * @param findings  what disagrees, in a stable order: undeclared first, because it is the one that
     *                  matters; then not-registered; then absent-but-live
     * @param liveNames how many distinct names the server registers
     * @param declared  how many distinct names the catalogue declares as deployed
     */
    public record Report(List<Finding> findings, int liveNames, int declared, int absent,
                         Map<String, Integer> liveCounts) {

        public boolean agrees() {
            return findings.isEmpty();
        }

        /**
         * One line when the two agree, and a block when they do not.
         *
         * <p>Says the counts either way. "Nothing disagreed" and "nothing was compared" read alike
         * otherwise, and the second is what a diff against a server that answered an empty table would
         * produce — the failure mode worth never mistaking for success. {@link #of} refuses that reply
         * before it reaches here, so the counts are a second statement of the same guarantee rather
         * than the only one.
         */
        /**
         * The one line that says whether they agree and how much was compared.
         *
         * <p>Its own method because two callers want it without the findings: the window puts the
         * findings in a result grid and keeps this in the panel, and a caller reaching for
         * {@code lines().get(0)} would be depending on an ordering nothing promises.
         */
        public String headline() {
            return (agrees() ? "✓ the live router and the catalogue agree"
                             : "✖ " + findings.size() + " disagreement(s) between the live router"
                               + " and the catalogue")
                   + ": " + liveNames + " name(s) live, " + declared + " declared deployed, "
                   + absent + " declared absent.";
        }

        public List<String> lines() {
            List<String> lines = new ArrayList<>();
            lines.add(headline());
            for (Finding finding : findings) {
                lines.add("  " + switch (finding.kind()) {
                    case UNDECLARED -> "LIVE BUT NOT DECLARED";
                    case NOT_REGISTERED -> "declared, not registered";
                    case ABSENT_BUT_LIVE -> "DECLARED ABSENT, BUT LIVE";
                } + "  " + finding.name()
                    + (finding.liveCount() > 1 ? "  (×" + finding.liveCount() + " live)" : ""));
                lines.add("      " + finding.says());
            }
            return lines;
        }
    }

    /**
     * The whole job from one {@code http-routes} reply: unpack it, compare it with the bundled
     * catalogue, answer.
     *
     * <p>Refuses a reply it does not recognise rather than comparing against an empty list, for the
     * reason the counts above restate: a diff of nothing against 35 declared rows would report 35
     * routes "not registered" and look like a catastrophic finding, or — with the sets the other way
     * round — like a clean run. Neither is a thing anybody should be shown.
     */
    public static Report of(Object reply) {
        Map<?, ?> map = Endpoints.asMap(reply);
        if (map == null)
            throw new IllegalArgumentException("not an http-routes reply: expected an object, got "
                                               + Endpoints.summarise(reply));
        if (!(map.get("routes") instanceof List<?> routes))
            throw new IllegalArgumentException("not an http-routes reply: no 'routes' list in it");
        if (routes.isEmpty())
            throw new IllegalArgumentException("the server answered an empty route table, which no"
                                               + " running server has: comparing it would report every"
                                               + " declared route as missing");
        return compare(routes, HttpRoutes.catalogue());
    }

    /**
     * Compares one live table with one catalogue.
     *
     * @param liveRows the {@code routes} list from an {@code http-routes} reply, each row a map
     * @param rows     the catalogue, normally {@link HttpRoutes#catalogue()}
     */
    public static Report compare(List<?> liveRows, List<HttpRoutes.Route> rows) {
        Map<String, Integer> live = new TreeMap<>();
        for (Object row : liveRows)
            if (row instanceof Map<?, ?> map)
                live.merge(nameOf(map), 1, Integer::sum);

        Map<String, Integer> declared = new TreeMap<>();
        Map<String, Integer> absent = new TreeMap<>();
        Map<String, String> firstSummary = new LinkedHashMap<>();
        for (HttpRoutes.Route route : rows) {
            boolean notShipped = "absent".equals(route.kind());
            (notShipped ? absent : declared).merge(route.path(), 1, Integer::sum);
            firstSummary.putIfAbsent(route.path(), route.summary());
        }

        List<Finding> findings = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : live.entrySet())
            if (!declared.containsKey(entry.getKey()) && !absent.containsKey(entry.getKey()))
                findings.add(new Finding(Kind.UNDECLARED, entry.getKey(), entry.getValue(), 0,
                    "the server registers it and no catalogue row names it — read its handler and"
                    + " classify it, or find out who added it"));
        for (Map.Entry<String, Integer> entry : declared.entrySet())
            if (!live.containsKey(entry.getKey()))
                findings.add(new Finding(Kind.NOT_REGISTERED, entry.getKey(), 0, entry.getValue(),
                    "the catalogue describes it as deployed and this server does not register it —"
                    + " a plugin this environment does not boot, or a row that has gone stale"));
        for (Map.Entry<String, Integer> entry : absent.entrySet())
            if (live.containsKey(entry.getKey()))
                findings.add(new Finding(Kind.ABSENT_BUT_LIVE, entry.getKey(), live.get(entry.getKey()),
                    entry.getValue(),
                    "the catalogue says this code is not in the deployed jar, and the server is serving"
                    + " it: " + firstSummary.getOrDefault(entry.getKey(), "(no summary)")));
        return new Report(List.copyOf(findings), live.size(), declared.size(), absent.size(),
                          Map.copyOf(live));
    }
}
