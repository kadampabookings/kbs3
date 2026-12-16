package org.kadampabookings.kbs.cli.readscope;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * That the summary of a probe reply counts what is there and says nothing more.
 *
 * <h3>What these fixtures can and cannot show</h3>
 *
 * <p>They are hand-built replies, so they prove the arithmetic and the wording, not the shape: a server
 * that renamed a field would pass every check here and fail on the first real call. That half is
 * {@code Endpoints.PROBE_SHAPE}, judged against a reply from a running server by {@code endpoints --run},
 * and it has already earned its place twice — a payload assertion that read "non-null" as "built", and a
 * back-office check that read this tool's three-way CallerKind as "is a back office".
 *
 * <p>So the fixtures here deliberately include the two shapes a live run cannot easily produce on demand:
 * a reply with no registry (any caller below a back office) and one whose registry disagrees with the
 * catalogue. Staging has had no such disagreement to show us.
 *
 * @author Claude Code
 */
public final class EntryGuardReportCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static Map<String, Object> row(String address, String audience, String outcome, boolean refusedNow) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("address", address);
        row.put("audience", audience);
        row.put("outcome", outcome);
        row.put("refusedNow", refusedNow);
        return row;
    }

    private static final String BELOW = "caller below declared audience";
    private static final String ADMITTED = "not refused at entry";
    private static final String SCOPE = "What the bus entry listener would decide for this caller, per"
                                        + " declared address. It is not an authorization.";

    private static Map<String, Object> reply(String caller, boolean enforcing, List<Object> addresses,
                                             List<String> registered, List<String> byOverload) {
        Map<String, Object> reply = new LinkedHashMap<>();
        reply.put("scope", SCOPE);
        reply.put("guardWired", true);
        reply.put("caller", caller);
        reply.put("enforcing", enforcing);
        reply.put("addresses", addresses);
        reply.put("withheld", 0);
        if (registered != null) reply.put("registered", registered);
        if (byOverload != null) reply.put("registeredByOverload", byOverload);
        return reply;
    }

    private static String refusalOf(Object reply) {
        try {
            EntryGuardReport.of(reply);
            return null;
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    public static void main(String[] args) {
        List<Object> anonymous = List.of(
            row("a/public/one", "public", ADMITTED, false),
            row("a/public/two", "public", ADMITTED, false),
            row("a/fo/one", "fo", BELOW, false),
            row("a/bo/one", "bo", BELOW, false),
            row("a/bo/two", "bo", BELOW, true));

        section("The counts are the reply's, not a re-reading of it");
        EntryGuardReport anon = EntryGuardReport.of(reply("anonymous", false, anonymous, null, null));
        check("every address row is kept", anon.rows().size() == 5);
        check("the caller and the stage are the reply's",
              anon.caller().equals("anonymous") && !anon.enforcing() && anon.guardWired());
        Map<String, Integer> counts = anon.countsByAudienceAndOutcome();
        check("public/admitted counts 2", counts.get("public\t" + ADMITTED) == 2);
        check("bo/below counts 2", counts.get("bo\t" + BELOW) == 2);
        check("fo/below counts 1", counts.get("fo\t" + BELOW) == 1);
        check("and the counts add up to the rows",
              counts.values().stream().mapToInt(Integer::intValue).sum() == anon.rows().size());

        section("What enforcement would change is BELOW and NOT ALREADY REFUSED");
        // The row refused today is already being refused: counting it would overstate what a stage
        // changes, which is the number somebody decides to turn enforcement on by.
        check("the two below-and-admitted rows are listed", anon.wouldChangeOnEnforcing().size() == 2);
        check("the row already refused is not", anon.wouldChangeOnEnforcing().stream()
              .noneMatch(r -> r.address().equals("a/bo/two")));
        check("an admitted public row is not", anon.wouldChangeOnEnforcing().stream()
              .noneMatch(r -> r.audience().equals("public")));

        section("Nothing in the output calls anything allowed");
        // The probe answers for a floor. A summary that said "allowed" would be making the claim the
        // endpoint's own per-target checks exist to make, about a call this never sends.
        boolean saysAllowed = false;
        for (String line : anon.lines())
            if (line.toLowerCase(java.util.Locale.ROOT).contains("allow"))
                saysAllowed = true;
        check("no line reads as permission", !saysAllowed);
        check("and the scope sentence is printed, not left to documentation",
              anon.lines().stream().anyMatch(l -> l.equals(SCOPE)));
        check("the stage says what observing MEANS, not just its name",
              anon.lines().stream().anyMatch(l -> l.startsWith("stage") && l.contains("still let through")));

        section("The registry is read only when the caller was shown one");
        check("a caller without it is not guessed at", !anon.hasRegistry());
        check("and no drift is claimed either way",
              anon.declaredNotRegistered().isEmpty() && anon.registeredNotDeclared().isEmpty());
        check("the line says so rather than printing a zero that looks like agreement",
              anon.lines().stream().anyMatch(l -> l.startsWith("registry") && l.contains("not shown")));

        section("A registry entry is address -> Class, and the arrow is the key");
        // Read whole, every entry differs from every bare address and the report claims total drift in
        // both directions. That is exactly what the first reading of a real reply produced.
        EntryGuardReport bo = EntryGuardReport.of(reply("backoffice", false, anonymous,
            List.of("a/public/one -> com.example.OneEndpoint", "a/public/two -> com.example.TwoEndpoint",
                    "a/fo/one -> com.example.FoEndpoint", "a/bo/one -> com.example.BoEndpoint"),
            List.of("a/bo/two")));
        check("the registry is seen", bo.hasRegistry());
        check("all five addresses match, so nothing is declared-not-registered",
              bo.declaredNotRegistered().isEmpty());
        check("and nothing is registered-not-declared", bo.registeredNotDeclared().isEmpty());
        check("the line says both ways round", bo.lines().stream()
              .anyMatch(l -> l.startsWith("registry") && l.contains("agrees with the catalogue this server loaded, both ways")));

        section("Real drift is named, in whichever direction it runs");
        EntryGuardReport missing = EntryGuardReport.of(reply("backoffice", false, anonymous,
            List.of("a/public/one -> com.example.OneEndpoint"), List.of("a/nowhere/declared")));
        check("four declared addresses are not registered", missing.declaredNotRegistered().size() == 4);
        check("one registered address is not declared",
              missing.registeredNotDeclared().equals(List.of("a/nowhere/declared")));
        check("and each is printed with its direction", missing.lines().stream()
              .anyMatch(l -> l.contains("declared, NOT registered: a/fo/one"))
              && missing.lines().stream().anyMatch(l -> l.contains("registered, NOT declared: a/nowhere/declared")));

        section("An enforcing stage says the other thing");
        EntryGuardReport enforcing = EntryGuardReport.of(reply("anonymous", true, anonymous, null, null));
        check("the stage line names it", enforcing.lines().stream()
              .anyMatch(l -> l.startsWith("stage") && l.contains("ENFORCING") && l.contains("is refused")));

        section("A reply missing a field is refused, never defaulted");
        // A report that prints "observing" because the field was absent says the stage is off when
        // nothing said so. That is the one sentence here nobody should read from a guess.
        for (String field : List.of("scope", "guardWired", "caller", "enforcing", "addresses", "withheld")) {
            Map<String, Object> short_ = reply("anonymous", false, anonymous, null, null);
            short_.remove(field);
            String refusal = refusalOf(short_);
            check("without '" + field + "' it refuses and names it",
                  refusal != null && refusal.contains("'" + field + "'"));
        }
        check("a reply that is not an object is refused", refusalOf("not an object") != null);
        check("an address row missing a key is refused and shown",
              refusalOf(reply("anonymous", false, List.of(Map.of("address", "a", "audience", "b")), null, null))
                  != null);

        section("A guard that is not wired is said out loud");
        Map<String, Object> unwired = reply("anonymous", false, anonymous, null, null);
        unwired.put("guardWired", false);
        check("the caller line carries the warning", EntryGuardReport.of(unwired).lines().stream()
              .anyMatch(l -> l.startsWith("caller") && l.contains("NO GUARD IS WIRED")));

        System.out.println();
        System.out.println("EntryGuardReportCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
