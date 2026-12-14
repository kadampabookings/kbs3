package org.kadampabookings.kbs.cli.config;

/**
 * Which kind of server a URL names, so a window can say so before anything is run against it.
 *
 * <h3>The default is the whole design</h3>
 *
 * <p>This classifies by an ALLOW LIST: a host is local or staging only if it is named here, and
 * anything else that is not blank is {@link #PRODUCTION}. The direction matters more than the list
 * does. "Looks like production, else staging" would paint a typo, a host nobody listed, or a new
 * production box in the reassuring colour — which is the exact failure the mark exists to prevent.
 * This way round, every one of those comes out as production, and the cost of being wrong is a
 * moment's unnecessary care.
 *
 * <p>So a host is never added here to make a frame look right. It is added when it is known to be
 * safe to be wrong about.
 *
 * <h3>Blank is not production</h3>
 *
 * <p>{@link #UNKNOWN} exists so an empty box is not shouted at. Nothing can be run against a blank
 * server, so there is nothing to warn about, and a mark that is red before anybody types is a mark
 * people learn to look past. Fail-safe applies to hosts that could actually be reached.
 *
 * <h3>Local is not staging</h3>
 *
 * <p>Both are safe and they are not the same, and a colour that means two things costs ten minutes
 * the first time a query against localhost returns what staging would not.
 *
 * @author Claude Code
 */
public enum ServerEnvironment {

    /** Nothing typed yet: not a judgement, and drawn as none. */
    UNKNOWN(""),

    /** A development server on this machine. */
    LOCAL("local"),

    /** The staging server: anonymised data, safe to be wrong about. */
    STAGING("staging"),

    /** Everything else. Shouted, because being wrong here is the expensive direction. */
    PRODUCTION("PRODUCTION");

    private final String label;

    ServerEnvironment(String label) {
        this.label = label;
    }

    /** The word a window shows. Capitals on production alone, and that is the point of them. */
    public String label() {
        return label;
    }

    /** Whether this is the one that wants saying loudly. */
    public boolean dangerous() {
        return this == PRODUCTION;
    }

    /** What kind of server this URL names, erring towards {@link #PRODUCTION}. */
    public static ServerEnvironment of(String server) {
        String host = hostOf(server);
        if (host.isEmpty())
            return UNKNOWN;
        if (host.equals("localhost") || host.equals("127.0.0.1") || host.equals("::1")
            || host.endsWith(".localhost") || host.endsWith(".test"))
            return LOCAL;
        if (host.equals("staging.kadampabookings.org"))
            return STAGING;
        return PRODUCTION;
    }

    /**
     * The host alone: no scheme, no port, no path, lower case.
     *
     * <p>Hand-written rather than {@link java.net.URI}, which rejects what people actually type — a
     * bare "staging.kadampabookings.org" with no scheme is exactly what the server box accepts, and a
     * parser that threw on it would land in the catch and classify a known-safe host as production.
     */
    static String hostOf(String server) {
        if (server == null)
            return "";
        String s = server.trim().toLowerCase();
        int scheme = s.indexOf("://");
        if (scheme >= 0)
            s = s.substring(scheme + 3);
        int slash = s.indexOf('/');
        if (slash >= 0)
            s = s.substring(0, slash);
        if (s.startsWith("[")) {             // [::1]:8443, the bracketed IPv6 form
            int end = s.indexOf(']');
            return end > 0 ? s.substring(1, end) : "";
        }
        // Only ONE colon is a port. A bare IPv6 address has several, and cutting at the last one
        // would turn ::1 into :: and lose the one local address written that way.
        if (s.indexOf(':') >= 0 && s.indexOf(':') == s.lastIndexOf(':'))
            s = s.substring(0, s.indexOf(':'));
        return s;
    }
}
