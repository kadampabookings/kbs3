package org.kadampabookings.kbs.cli.config;

/**
 * That an unrecognised host is treated as production.
 *
 * <h3>Why this is the assertion that matters</h3>
 *
 * <p>{@link ServerEnvironment} exists so a window can colour itself by the kind of server it points at.
 * The colours are the visible part; the DIRECTION OF THE DEFAULT is the part that decides whether the
 * mark protects anything. Classified the other way round -- "looks like production, else staging" -- a
 * typo, a host nobody listed, or a new production box would all be painted in the reassuring colour,
 * which is the exact failure the mark exists to prevent.
 *
 * <p>So most of what follows asserts a NEGATIVE: that hosts nobody has heard of, hosts that merely
 * resemble a safe one, and hosts assembled to slip past a sloppy matcher all come out as production.
 * A check that only confirmed the three known hosts would pass just as happily on a classifier that
 * answered STAGING to everything else.
 *
 * @author Claude Code
 */
public class ServerEnvironmentCheck {

    private static int pass, fail;

    public static void main(String[] args) {

        section("The hosts that are known to be safe");
        is("wss://staging.kadampabookings.org:443", ServerEnvironment.STAGING);
        is("wss://staging.kadampabookings.org", ServerEnvironment.STAGING);
        is("staging.kadampabookings.org", ServerEnvironment.STAGING);          // what people type
        is("STAGING.KadampaBookings.ORG", ServerEnvironment.STAGING);
        is("https://staging.kadampabookings.org/some/path", ServerEnvironment.STAGING);
        is("http://localhost:8080", ServerEnvironment.LOCAL);
        is("localhost", ServerEnvironment.LOCAL);
        is("ws://127.0.0.1:8443", ServerEnvironment.LOCAL);
        is("wss://[::1]:8443", ServerEnvironment.LOCAL);
        is("::1", ServerEnvironment.LOCAL);
        is("kbs.localhost:3000", ServerEnvironment.LOCAL);
        is("whatever.test", ServerEnvironment.LOCAL);

        section("Everything else is production, including everything nobody thought of");
        is("wss://kadampabookings.org:443", ServerEnvironment.PRODUCTION);     // the real one
        is("kadampabookings.org", ServerEnvironment.PRODUCTION);
        is("www.kadampabookings.org", ServerEnvironment.PRODUCTION);
        is("wss://some-host-nobody-listed.example.org", ServerEnvironment.PRODUCTION);
        is("wss://new-staging-box.kadampabookings.org", ServerEnvironment.PRODUCTION);
        is("10.0.3.17:8443", ServerEnvironment.PRODUCTION);                    // a LAN box, not localhost

        section("A host that merely RESEMBLES a safe one is not a safe one");
        // Each of these contains "staging.kadampabookings.org" or "localhost" as a substring. A matcher
        // written with contains() rather than equals() would call every one of them safe, and the last
        // is the one an attacker would register: a domain whose owner is not us, ending in a name that
        // looks reassuring to a careless reader and to a careless classifier alike.
        is("staging.kadampabookings.org.evil.example", ServerEnvironment.PRODUCTION);
        is("notstaging.kadampabookings.org", ServerEnvironment.PRODUCTION);
        is("staging.kadampabookings.organisation.example", ServerEnvironment.PRODUCTION);
        is("localhost.example.org", ServerEnvironment.PRODUCTION);
        is("mylocalhost", ServerEnvironment.PRODUCTION);
        is("test.example.org", ServerEnvironment.PRODUCTION);                  // ".test" must END it

        section("Blank is not a judgement, so it is not production either");
        // Nothing can be run against a blank server, so there is nothing to warn about -- and a mark
        // that is red before anybody has typed is a mark people learn to look past.
        is(null, ServerEnvironment.UNKNOWN);
        is("", ServerEnvironment.UNKNOWN);
        is("   ", ServerEnvironment.UNKNOWN);
        is("wss://", ServerEnvironment.UNKNOWN);

        section("The host is taken out of the URL, and nothing else is");
        check("a port is not part of the host",
              ServerEnvironment.hostOf("wss://staging.kadampabookings.org:443")
                  .equals("staging.kadampabookings.org"));
        check("a path is not part of the host",
              ServerEnvironment.hostOf("https://localhost:8080/bus/x").equals("localhost"));
        // A bare IPv6 address has several colons, and cutting at the last one would turn ::1 into ::
        // and lose the one local address written that way.
        check("a bare IPv6 address survives having no port",
              ServerEnvironment.hostOf("::1").equals("::1"));
        check("a bracketed IPv6 address gives up its brackets and its port",
              ServerEnvironment.hostOf("wss://[::1]:8443").equals("::1"));

        section("Production is the one that says it loudly");
        check("only production is dangerous()",
              ServerEnvironment.PRODUCTION.dangerous()
              && !ServerEnvironment.STAGING.dangerous()
              && !ServerEnvironment.LOCAL.dangerous()
              && !ServerEnvironment.UNKNOWN.dangerous());
        check("and only production is in capitals, which is the point of them",
              ServerEnvironment.PRODUCTION.label().equals("PRODUCTION")
              && ServerEnvironment.STAGING.label().equals("staging")
              && ServerEnvironment.LOCAL.label().equals("local")
              && ServerEnvironment.UNKNOWN.label().isEmpty());

        section("Local and staging are told apart, because a colour meaning two things means neither");
        check("localhost is not classified as staging",
              ServerEnvironment.of("http://localhost:8080") != ServerEnvironment.STAGING);

        System.out.println("\nServerEnvironmentCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static void is(String server, ServerEnvironment expected) {
        ServerEnvironment actual = ServerEnvironment.of(server);
        check("'" + server + "' → " + expected + (actual == expected ? "" : " but was " + actual),
              actual == expected);
    }

    private static void section(String title) {
        System.out.println("\n" + title);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }
}
