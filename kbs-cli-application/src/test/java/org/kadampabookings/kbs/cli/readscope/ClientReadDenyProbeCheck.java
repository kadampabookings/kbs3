package org.kadampabookings.kbs.cli.readscope;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * That the deny-list probes still describe what the server declares, which is the authority.
 *
 * <p>Two files declare: {@code ClientReadSecrets} (the columns whose disclosure is a way in) and
 * {@code ClientReadUnusedTables} (the tables no KBS3 client reads). Both are read here, and a declaration
 * in either with no probe beside it fails.
 *
 * <h3>What this is for, and what it deliberately cannot do</h3>
 *
 * <p>The probes are a mirror of a list in another repository, and every hand-kept mirror drifts. A column
 * denied next year with no probe beside it leaves the suite reporting a clean run over a question nobody
 * asked — the quietest failure this arc keeps finding — so the catalogue is held against the declarations
 * themselves, read out of the plugin's source, in BOTH directions: a declaration with no probe fails, and
 * a probe naming a declaration that no longer exists fails too.
 *
 * <p>It cannot check the one thing only a live run can: that the DQL field a probe names still maps to the
 * SQL column the list denies. A rename on either side protects nothing while reading, in both files, like
 * a deny that works. What this does instead is pin the NAMES to each other mechanically — the statement
 * must name the entity the table becomes and the field the column becomes — so a probe pointed at the
 * wrong column is caught here and only a mapping change survives to the run.
 *
 * <h3>Watched columns get no refusal probe, and that is checked rather than remembered</h3>
 *
 * <p>Nine columns are WATCHED: reported when read, and served. A probe expecting a refusal on one would
 * fail every single run and be read, soon enough, as the instrument being broken rather than as a rule
 * that was never enforced. The two watched columns that do appear expect to be ANSWERED.
 *
 * @author Claude Code
 */
public final class ClientReadDenyProbeCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    /** One line of {@code declare()}: the form it used, the table, and the column or null. */
    private record Declaration(String form, String table, String column) {

        /** The key {@code ClientReadDenyList} itself would use. */
        String key() {
            return column == null ? table : table + "." + column;
        }

        boolean enforced() {
            return form.startsWith("deny");
        }
    }

    private static final Pattern DECLARATION = Pattern.compile(
        "^ClientReadDenyList\\.(denyTable|denyColumn|denyColumnExceptEqualityMatch|observeColumn"
        + "|observeColumnExceptEqualityMatch)\\(\"([^\"]+)\"(?:\\s*,\\s*\"([^\"]+)\")?\\);$");

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args.length > 0 ? args[0] : ".");
        Path authz = root.resolve("modality-fork/modality-crm/modality-crm-server-authz-required-plugin"
                                  + "/src/main/java/one/modality/crm/server/services/authz");
        // EVERY declaring file, because there were two and the second one arrived after this check did.
        // A check that went on reading one of them would pass over twenty-one denies with no probe behind
        // them -- which is precisely the drift it was written to catch, in the one direction it could not
        // see. Any file here that declares is read: a THIRD reason to deny a table will show up without
        // anybody having to remember this line.
        List<Path> sources = List.of(authz.resolve("ClientReadSecrets.java"),
                                     authz.resolve("ClientReadUnusedTables.java"),
                                     // For the one comment it denies to staff too; the rest are ColumnRulesCheck's.
                                     authz.resolve("ClientReadStaffOnlyColumns.java"));

        section("The declarations are read out of declare(), not remembered");
        StringBuilder declaringSource = new StringBuilder();
        for (Path source : sources) {
            check(source.getFileName() + " was found", Files.exists(source));
            if (Files.exists(source))
                declaringSource.append(Files.readString(source)).append('\n');
        }
        List<Declaration> declarations = declarationsIn(declaringSource.toString());
        // A parse that silently found nothing would make every comparison below trivially true, which is
        // the shape of green this whole tool is written against. The floor is deliberately well under
        // today's count: it is here to catch a parser that stopped working, not to be a second tally.
        // A floor that would also fail if ONE of the two files stopped being read: ClientReadSecrets
        // declares 22 and ClientReadUnusedTables 21, so either alone is under it. Still well under the
        // 43 they make together -- it is here to catch a parser that stopped working, not to be a second
        // tally that drifts into a lie the first time somebody adds a line.
        check("and enough declarations were parsed out of them to be reading the real thing — "
              + declarations.size(), declarations.size() >= 30);
        Set<String> enforced = new LinkedHashSet<>();
        Set<String> watched = new LinkedHashSet<>();
        for (Declaration declaration : declarations)
            (declaration.enforced() ? enforced : watched).add(declaration.key());
        check("every declaration was parsed exactly once",
              enforced.size() + watched.size() == declarations.size());

        section("Every enforced declaration is accounted for, and nothing is accounted for twice");
        // A declaration is accounted for by a PROBE, which measures it against a running server, or by a
        // RETIREMENT, which says the model no longer holds a class that could name the table -- so a
        // probe's statement would not compile and its refusal would come from the parser rather than from
        // the deny list. Nineteen moved from the first to the second on 2026-12-05 and the denials stayed
        // where they were, so a check reading only the probes would have reported nineteen unmeasured
        // denies, and a check that simply dropped them would have let a real gap in behind the same word.
        //
        // What stops "retired" becoming a hiding place is NOT here: ModelReachabilityCheck holds the same
        // list against the LOADED model and fails if any of these names is nameable again, or has stopped
        // being denied. This check only insists that every declaration is in exactly one of the two.
        Map<String, Probe> denied = ClientReadDenyProbes.deniedByDeclaration();
        Map<String, ClientReadDenyProbes.Unnameable> retired = ClientReadDenyProbes.unnameableByDeclaration();
        Set<String> accounted = new TreeSet<>(denied.keySet());
        accounted.addAll(retired.keySet());
        check("the same set, both ways — " + enforced.size() + " declarations, " + denied.size()
              + " probed and " + retired.size() + " retired as unnameable",
              enforced.equals(accounted));
        if (!enforced.equals(accounted)) {
            Set<String> unaccounted = new TreeSet<>(enforced);
            unaccounted.removeAll(accounted);
            Set<String> undeclared = new TreeSet<>(accounted);
            undeclared.removeAll(enforced);
            check("  declared, neither probed nor retired: " + unaccounted, unaccounted.isEmpty());
            check("  probed or retired but not declared: " + undeclared, undeclared.isEmpty());
        }
        Set<String> both = new TreeSet<>(denied.keySet());
        both.retainAll(retired.keySet());
        check("and none is both probed and retired — " + both, both.isEmpty());
        check("every retirement names the class that went, so the probe can come back with it",
              retired.values().stream().allMatch(u -> u.entity() != null && !u.entity().isBlank()));
        check("and says why the table was denied in the first place",
              retired.values().stream().allMatch(u -> u.why() != null && u.why().length() > 40));

        section("A WATCHED column never gets a refusal probe — it is served, so one would always fail");
        for (String key : watched)
            check(key + " is watched, and no probe expects it to be refused", !denied.containsKey(key));
        Map<String, Probe> watchProbes = ClientReadDenyProbes.watchedByDeclaration();
        for (Map.Entry<String, Probe> each : watchProbes.entrySet())
            check(each.getKey() + " is a column declare() really watches",
                  watched.contains(each.getKey()));
        check("and each watch probe expects an ANSWER, which is what a watch gives",
              watchProbes.values().stream().allMatch(
                  probe -> probe.invariants().equals(List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS))));

        section("Each statement names the entity and the field its declaration denies");
        // The mechanical half of the mapping. snake_case to the names DQL uses: a table becomes the
        // entity's Pascal name, a column becomes a camelCase field. Every declaration in this list
        // follows that rule today, so a probe pointed at the wrong column fails here rather than at a
        // staging prompt -- and a declaration that does NOT follow it fails here too, which is the point:
        // it is then a probe somebody has to write by hand and say so.
        for (Map.Entry<String, Probe> each : denied.entrySet()) {
            String[] parts = each.getKey().split("\\.");
            Probe probe = each.getValue();
            check(probe.name() + " reads from " + pascal(parts[0]),
                  probe.dql().contains(" from " + pascal(parts[0])));
            if (parts.length > 1)
                check(probe.name() + " reaches " + camel(parts[1]),
                      probe.dql().contains(camel(parts[1])));
            else
                check(probe.name() + " needs no column: a denied TABLE is refused before one is reached",
                      !probe.dql().contains("where"));
        }

        section("A refusal probe asserts a refusal by the DENY LIST, and nothing else");
        for (Probe probe : denied.values()) {
            check(probe.name() + " asserts exactly that, and no count relation beside it",
                  probe.invariants().equals(List.of(Invariant.REFUSED_FOR_EVERY_CALLER)));
            check(probe.name() + " is asked by a SIGNED-IN caller — a no-session refusal proves nothing",
                  !probe.anonymous());
            check(probe.name() + " names no arm, because a column deny binds every caller",
                  probe.audience() == null);
            check(probe.name() + " has no row form: there are no rows to show of a refused read",
                  !probe.hasRows());
            check(probe.name() + " is a control in place, not a gap",
                  probe.coverage() == Probe.Coverage.ENFORCED);
            check(probe.name() + " needs nothing from the run",
                  probe.runSuppliedParameters().isEmpty());
        }

        section("The other half — the reads no declared rule forbids, which must still answer");
        List<Probe> served = ClientReadDenyProbes.all().stream()
            .filter(probe -> probe.invariants().contains(Invariant.SERVED_WHERE_NO_RULE_FORBIDS)).toList();
        check("there is one per declaration form: column deny, equality exception, and a watch of each kind",
              served.size() == 4);
        for (Probe probe : served) {
            check(probe.name() + " asserts the read still answers",
                  probe.invariants().equals(List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS)));
            check(probe.name() + "'s answer is deliberate, not a gap",
                  probe.coverage() == Probe.Coverage.BY_DESIGN);
            check(probe.name() + " is asked by a signed-in caller", !probe.anonymous());
        }
        check("the sibling-column probe reaches no column at all — that is what makes it the pair",
              !ClientReadDenyProbes.ACCOUNT_TABLE_STILL_READABLE.dql().contains("where")
              && ClientReadDenyProbes.ACCOUNT_TABLE_STILL_READABLE.dql().contains("FrontendAccount"));
        check("and it names the same table the three column denies do",
              denied.containsKey("frontend_account.password"));

        section("The equality exception is exercised against a BOUND parameter, and a made-up one");
        Probe testable = ClientReadDenyProbes.INVITATION_TOKEN_STILL_TESTABLE;
        // A literal would not do: CapabilityColumnWalk sanctions an equality only when the other side is
        // a ParameterReference, which is the rule itself -- a caller presents a capability through a bind
        // value rather than writing it into a statement that gets logged, cached and compared.
        check("it binds $1 rather than writing a value into the statement",
              testable.dql().contains("token = $1") && testable.parameterCount() == 1);
        check("and the catalogue supplies that value, so no run has to type a token",
              testable.isFixed(ClientReadDenyProbes.MADE_UP_TOKEN)
              && testable.runSuppliedParameters().isEmpty());
        check("a run that supplies one anyway is REFUSED, not quietly overridden",
              testable.fixedParameterRefusal(ClientReadDenyProbes.MADE_UP_TOKEN) != null);
        Object bound = testable.bindValues(Map.of(ClientReadDenyProbes.MADE_UP_TOKEN, "a-real-token"))[0];
        check("and the catalogue's value is what gets bound, whatever a run says",
              "not-a-real-token".equals(bound));
        check("the bound value is plainly not a token — it says so in the value itself",
              String.valueOf(bound).contains("not-a-real"));

        section("The group is part of the one catalogue");
        for (Probe probe : ClientReadDenyProbes.all()) {
            check(probe.name() + " is registered in Probes", Probes.byName(probe.name()) == probe);
            check(probe.name() + " reads nothing personal and shows no rows",
                  !probe.showsPersonalData() && !probe.hasRows());
        }
        check("every probe in the maps is one of them",
              ClientReadDenyProbes.all().containsAll(denied.values())
              && ClientReadDenyProbes.all().containsAll(watchProbes.values()));
        check("and the scenario asks all of them, derived from the relations rather than listed",
              Scenarios.CLIENT_READ_DENY.probes().containsAll(ClientReadDenyProbes.all()));
        // Since 2026-12-07 the staff-only comment probes carry the same two relations, so the derivation picks
        // them up too -- and must pick up nothing else.
        java.util.Set<Probe> staffOnly = java.util.Set.of(Probes.BOOKING_COMMENT_STAFF_ONLY,
            Probes.BOOKING_LINE_COMMENT_STAFF_ONLY, Probes.BOOKING_COMMENT_BY_PATH_STAFF_ONLY,
            Probes.RATE_COMMENT_STAFF_ONLY, Probes.RATE_COMMENT_STAFF_ONLY_WITHOUT_SESSION,
            Probes.COMMENTS_SERVED_TO_STAFF,
            // The counterweight of the CTE-path probe carries SERVED_WHERE_NO_RULE_FORBIDS too. It is a member's
            // probe, so this back-office scenario lists it and skips it as the wrong arm.
            Probes.SHAPE_PATH_FROM_REAL_CTE_COLUMN);
        check("beside them it asks the staff-only comment probes and the CTE-path counterweight, and nothing else",
              Scenarios.CLIENT_READ_DENY.probes().stream()
                  .filter(p -> !ClientReadDenyProbes.all().contains(p))
                  .collect(java.util.stream.Collectors.toSet()).equals(staffOnly));

        System.out.println();
        System.out.println("ClientReadDenyProbeCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    /**
     * The declarations in {@code declare()}, read a line at a time.
     *
     * <p>Only a line whose trimmed form IS a call counts, which is what keeps the comments out: that file
     * quotes {@code denyColumn("mail", "content")} inside a note saying what to do next, and a regex over
     * the whole text would read an instruction as a declaration.
     */
    private static List<Declaration> declarationsIn(String source) {
        List<Declaration> found = new java.util.ArrayList<>();
        for (String line : source.split("\n")) {
            Matcher matcher = DECLARATION.matcher(line.trim());
            if (matcher.matches())
                found.add(new Declaration(matcher.group(1), matcher.group(2), matcher.group(3)));
        }
        return List.copyOf(found);
    }

    /** {@code frontend_account} as DQL names its entity. */
    private static String pascal(String sqlTableName) {
        StringBuilder name = new StringBuilder();
        for (String word : sqlTableName.split("_"))
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return name.toString();
    }

    /** {@code pwdreset_token} as DQL names its field. */
    private static String camel(String sqlColumnName) {
        String[] words = sqlColumnName.split("_");
        StringBuilder name = new StringBuilder(words[0]);
        for (int i = 1; i < words.length; i++)
            name.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
        return name.toString();
    }

    private ClientReadDenyProbeCheck() {
    }
}
