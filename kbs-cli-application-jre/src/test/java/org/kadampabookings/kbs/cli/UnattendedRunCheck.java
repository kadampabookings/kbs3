package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.SessionCache;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Which cached session a run nobody typed may present, and to which host.
 *
 * <p>The rule (Bruno, 31 December 2026): on a host that is neither staging nor local, an unattended run
 * presents a cached session only when it is a restricted-read one. Every condition is checked from both
 * sides, because the failure that matters is the quiet one: an ordinary session on such a host passing
 * because one of the four tests was written the wrong way round.
 *
 * @author Claude Code
 */
public class UnattendedRunCheck {

    private static final String ELSEWHERE = "wss://kbs.example.org:443";
    private static final String STAGING = "wss://staging.kbs.example.org:443";
    private static final String LOCAL = "ws://localhost:8080";

    private static int pass, fail;

    public static void main(String[] args) throws Exception {
        long now = System.currentTimeMillis();
        SessionCache.Entry ordinary = new SessionCache.Entry("not-a-token", "someone@kbs-check.invalid",
                                                             Audience.BACK_OFFICE, ELSEWHERE, now);
        SessionCache.Entry restricted = ordinary.asRestrictedRead();

        System.out.println();
        System.out.println("The rule");
        check("an ordinary session on an unrecognised host is refused without a terminal",
            KbsCli.unattendedProblem(ordinary, false) != null);
        check("and the refusal names the host and the way out",
            KbsCli.unattendedProblem(ordinary, false).contains("kbs.example.org")
            && KbsCli.unattendedProblem(ordinary, false).contains("--restricted-read")
            && KbsCli.unattendedProblem(ordinary, false).contains("terminal"));
        check("the same session is presented when somebody typed the command",
            KbsCli.unattendedProblem(ordinary, true) == null);
        check("a restricted-read session there is presented without a terminal",
            KbsCli.unattendedProblem(restricted, false) == null);
        check("an ordinary session on staging is presented without a terminal",
            KbsCli.unattendedProblem(entryOn(STAGING, now), false) == null);
        check("and on a local server",
            KbsCli.unattendedProblem(entryOn(LOCAL, now), false) == null);
        check("a session that records no server is refused: nothing says it is staging or local",
            KbsCli.unattendedProblem(entryOn(null, now), false) != null);
        check("no entry is not this rule's refusal to make",
            KbsCli.unattendedProblem(null, false) == null);

        System.out.println();
        System.out.println("The mark survives the cache, and does not outlive its session");
        check("every way in but asRestrictedRead makes an ordinary entry", !ordinary.restrictedRead());
        check("the redacted text says which kind it is and still hides the token",
            restricted.toString().contains("restrictedRead=true") && !restricted.toString().contains("not-a-token"));
        Path directory = Files.createTempDirectory("unattended-run-check");
        directory.toFile().deleteOnExit();
        SessionCache cache = new SessionCache(directory);
        cache.file().toFile().deleteOnExit();
        cache.store("claude", restricted);
        check("a restricted-read entry is read back as one", cache.load(now, "claude").restrictedRead());
        cache.store("mine", ordinary);
        check("an ordinary entry is read back as ordinary", !cache.load(now, "mine").restrictedRead());
        check("and the other slot is untouched by it", cache.load(now, "claude").restrictedRead());
        cache.store("claude", ordinary);
        check("an ordinary session stored over a restricted-read slot does not inherit the mark",
            !cache.load(now, "claude").restrictedRead());
        check("the field's name cannot be taken as a slot name", SessionCache.slotNameProblem("restrictedRead") != null);
        Files.deleteIfExists(cache.file());

        System.out.println();
        System.out.println("The guard is asked where the token is put on the wire");
        // No server is needed for the refusing side: the guard answers before anything is sent.
        try {
            CallerSession.setPresentationGuard(entry -> KbsCli.unattendedProblem(entry, false));
            boolean refused = false;
            try {
                CallerSession.restore(ordinary, 1000);
            } catch (IllegalStateException e) {
                refused = e.getMessage().contains("neither staging nor local");
            }
            check("restore refuses the ordinary session with the rule's own words", refused);
        } finally {
            CallerSession.setPresentationGuard(null);
        }

        System.out.println();
        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    private static SessionCache.Entry entryOn(String server, long now) {
        return new SessionCache.Entry("not-a-token", "someone@kbs-check.invalid", Audience.BACK_OFFICE, server, now);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "  ✓ " : "  ✗ ") + name);
        if (ok) pass++; else fail++;
    }
}
