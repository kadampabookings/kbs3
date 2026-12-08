package org.kadampabookings.kbs.cli.readscope;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * That {@link ColumnRules} still says what the server declares about a column.
 *
 * <h3>Why a second mirror check, beside the deny probes'</h3>
 *
 * <p>{@code ClientReadDenyProbeCheck} holds the PROBES against the declarations, and it reads the same
 * two files. It covers the denies and, for the watches, only that no probe expects one to be refused —
 * because the catalogue carries probes for two of the nine watched columns and never claimed to hold the
 * other seven. {@link ColumnRules} does claim to: it answers "what does this build say about this
 * column" for every column in the model, and it is consulted by the field sweep to decide which columns
 * must never be asked and by the Domain panel's padlock to decide what a field looks like. A set of
 * hand-copied strings answering that question is exactly the mirror that rots, so both of its lists are
 * held against the declaring sources here, in both directions.
 *
 * <p>The cost of drift is not symmetric, which is why both directions matter:
 *
 * <ul>
 *   <li>A watched column MISSING from the list gets asked by the sweep, and every run adds to the
 *       running total that decides its deny — the {@code invitation.token} precedent, five weeks and a
 *       deploy spent on a tool's own line read as a client's.</li>
 *   <li>A watched column that is no longer watched stays unasked forever, so a column the sweep believes
 *       it is covering is never measured, and the run says so to nobody.</li>
 *   <li>A staff-only column missing from the list is expected OPEN, so every run reports a finding on a
 *       control that is working — and a sweep that cries wolf is a sweep nobody reads.</li>
 * </ul>
 *
 * <h3>And that the staff-only rule is still a tripwire</h3>
 *
 * <p>{@code ClientReadStaffOnlyColumns.ENFORCING} is true on staging and false on production by design,
 * so those columns are refused on one server and merely counted on the other. {@link FieldSweep} encodes
 * that as {@link FieldSweep.Expectation#EITHER}: neither answer is a finding, the measurement reads the
 * tripwire's state, and the census reports the day it changes. If the tripwire is ever retired — the
 * flag the same on both branches — that expectation becomes a verdict somebody can assert, so this check
 * fails to say so rather than leaving a weaker rule in place unnoticed.
 *
 * @author Claude Code
 */
public final class ColumnRulesCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static final Pattern OBSERVED = Pattern.compile(
        "ClientReadDenyList\\.(?:observeColumn|observeColumnExceptEqualityMatch)"
        + "\\(\"([^\"]+)\"\\s*,\\s*\"([^\"]+)\"\\);");

    private static final Pattern STAFF_ONLY_ROW = Pattern.compile(
        "\\{\"([a-z_]+)\"\\s*,\\s*\"([a-z_]+)\"\\}");

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : ".");
        Path authz = root.resolve("modality-fork/modality-crm/modality-crm-server-authz-required-plugin"
                                  + "/src/main/java/one/modality/crm/server/services/authz");
        Path secrets = authz.resolve("ClientReadSecrets.java");
        Path staffOnly = authz.resolve("ClientReadStaffOnlyColumns.java");

        section("The declaring files are read, not remembered");
        check("ClientReadSecrets.java was found", Files.exists(secrets));
        check("ClientReadStaffOnlyColumns.java was found", Files.exists(staffOnly));
        if (!Files.exists(secrets) || !Files.exists(staffOnly)) {
            System.out.println("\n✗ " + fail + " failed — nothing below could be checked");
            System.exit(1);
        }
        String secretsSource = Files.readString(secrets);
        String staffOnlySource = Files.readString(staffOnly);

        section("Every column the server WATCHES is one this build knows is watched");
        Set<String> declaredWatches = keys(OBSERVED.matcher(secretsSource));
        // A parse that found nothing would make the comparison below trivially true, which is the shape
        // of green this whole tool is written against. The floor is well under today's nine.
        check("enough observe() calls were parsed to be reading the real thing — "
              + declaredWatches.size(), declaredWatches.size() >= 5);
        Set<String> watched = ColumnRules.watchedColumns();
        check("the same set, both ways — " + declaredWatches.size() + " declared, " + watched.size()
              + " in the catalogue", declaredWatches.equals(watched));
        report(declaredWatches, watched, "watched by the server but not by this build",
               "watched by this build but no longer by the server");
        for (String key : declaredWatches)
            check(key + " resolves as WATCHED, so the sweep will not ask for it",
                  ruleOf(key) == ColumnRules.Rule.WATCHED);

        section("Every column the server reserves to STAFF is one this build knows is staff-only");
        Set<String> declaredStaffOnly = keys(
            STAFF_ONLY_ROW.matcher(between(staffOnlySource, "STAFF_ONLY = {", "};")));
        check("enough rows were parsed out of the STAFF_ONLY array — " + declaredStaffOnly.size(),
              declaredStaffOnly.size() >= 5);
        Set<String> staff = ColumnRules.staffOnlyColumns();
        check("the same set, both ways — " + declaredStaffOnly.size() + " declared, " + staff.size()
              + " in the catalogue", declaredStaffOnly.equals(staff));
        report(declaredStaffOnly, staff, "staff-only on the server but not in this build",
               "staff-only in this build but not on the server");
        for (String key : declaredStaffOnly)
            check(key + " resolves as STAFF_ONLY", ruleOf(key) == ColumnRules.Rule.STAFF_ONLY);

        section("No column is named by two rules, because the server would not accept it");
        // ClientReadDenyList refuses to hold a watch and a deny for the same column at all, and declaring
        // a column of a wholly denied table as staff-only THROWS at boot -- which it did on staging on
        // 2026-12-07, aborting the declaration job and leaving every policy after it unregistered. So an
        // overlap here is not a tidiness question: it means the catalogue describes a server that cannot
        // start.
        Set<String> denied = ClientReadDenyProbes.deniedByDeclaration().keySet();
        check("no watched column is also denied", disjoint(watched, denied));
        check("no staff-only column is also denied", disjoint(staff, denied));
        check("no staff-only column is also watched", disjoint(staff, watched));
        for (String key : staff) {
            String table = key.substring(0, key.indexOf('.'));
            check(key + " is not on a wholly denied table — declaring that throws at boot",
                  ClientReadDenyProbes.denialOf(table, null) == null);
        }

        section("A deny is answered FIRST, and names the declaration somebody can go and read");
        ColumnRules.Verdict wholeTable = ColumnRules.of("magic_link", "token");
        check("a column of a denied TABLE is DENIED", wholeTable.rule() == ColumnRules.Rule.DENIED);
        check("and its declaration is the table, which is what was actually written — "
              + wholeTable.declaration(), "magic_link".equals(wholeTable.declaration()));
        ColumnRules.Verdict flat = ColumnRules.of("frontend_account", "password");
        check("a flatly denied column is DENIED", flat.rule() == ColumnRules.Rule.DENIED);
        check("and its declaration is the column — " + flat.declaration(),
              "frontend_account.password".equals(flat.declaration()));
        check("a denied column carries the probe's own sentence, so the panel says why",
              flat.sentence() != null && flat.sentence().length() > 40);
        check("a column nothing names is NONE", ColumnRules.of("person", "first_name").rule()
                                                == ColumnRules.Rule.NONE);
        check("and a null column asks nothing of the lists",
              ColumnRules.of("person", null).rule() == ColumnRules.Rule.NONE
              && ColumnRules.of(null, "first_name").rule() == ColumnRules.Rule.NONE);

        section("Who a rule refuses");
        check("a deny refuses staff too — that is what makes it a deny",
              flat.refuses(true) && flat.refuses(false));
        ColumnRules.Verdict comment = ColumnRules.of("document", "comment");
        check("staff-only refuses a caller outside staff", comment.refuses(false));
        check("and serves a verified back office", !comment.refuses(true));
        ColumnRules.Verdict watch = ColumnRules.of("mail", "content");
        check("a watch refuses nobody — it is not a protection", !watch.refuses(false));
        check("and refusesSomebody() says so, which is what the padlock draws",
              !watch.refusesSomebody() && comment.refusesSomebody() && flat.refusesSomebody());

        section("The staff-only rule is still a TRIPWIRE, so EITHER answer is still correct");
        String enforcing = enforcingLine(staffOnlySource);
        check("the ENFORCING flag was found — " + enforcing, enforcing != null);
        if (enforcing != null) {
            check("and it still carries the branch marker that makes a merge conflict on a flip",
                  enforcing.contains("staging:") || enforcing.contains("prod:"));
            check("so a non-staff caller's expectation is EITHER, not a verdict",
                  FieldSweep.expectationFor(column("document", "comment"), false)
                  == FieldSweep.Expectation.EITHER);
            check("and a verified back office expects to read it",
                  FieldSweep.expectationFor(column("document", "comment"), true)
                  == FieldSweep.Expectation.OPEN);
        }

        System.out.println();
        System.out.println((fail == 0 ? "✓ " : "✗ ") + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static FieldSweep.Column column(String table, String column) {
        return new FieldSweep.Column("Entity", "field", table, column);
    }

    private static ColumnRules.Rule ruleOf(String key) {
        int dot = key.indexOf('.');
        return ColumnRules.of(key.substring(0, dot), key.substring(dot + 1)).rule();
    }

    private static Set<String> keys(Matcher matcher) {
        Set<String> keys = new LinkedHashSet<>();
        while (matcher.find())
            keys.add(matcher.group(1) + "." + matcher.group(2));
        return keys;
    }

    /** The text between two markers, or "" — so a renamed array fails the floor rather than silently. */
    private static String between(String source, String from, String to) {
        int start = source.indexOf(from);
        if (start < 0)
            return "";
        int end = source.indexOf(to, start);
        return end < 0 ? "" : source.substring(start, end);
    }

    private static String enforcingLine(String source) {
        for (String line : source.split("\n"))
            if (line.contains("boolean ENFORCING"))
                return line.trim();
        return null;
    }

    private static boolean disjoint(Set<String> left, Set<String> right) {
        Set<String> both = new TreeSet<>(left);
        both.retainAll(right);
        if (!both.isEmpty())
            System.out.println("         in both: " + both);
        return both.isEmpty();
    }

    private static void report(Set<String> declared, Set<String> catalogued, String missing,
                               String extra) {
        if (declared.equals(catalogued))
            return;
        Set<String> unknown = new TreeSet<>(declared);
        unknown.removeAll(catalogued);
        Set<String> stale = new TreeSet<>(catalogued);
        stale.removeAll(declared);
        check("  " + missing + ": " + unknown, unknown.isEmpty());
        check("  " + extra + ": " + stale, stale.isEmpty());
    }

    private ColumnRulesCheck() {
    }
}
