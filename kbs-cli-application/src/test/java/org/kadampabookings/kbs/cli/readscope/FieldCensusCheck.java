package org.kadampabookings.kbs.cli.readscope;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * That the field census records what was measured, and reports what moved.
 *
 * <h3>What it is protecting</h3>
 *
 * <p>The field sweep judges itself against the declaration, so unlike the entity sweep it has a verdict
 * on its first run. The census adds the second question — what CHANGED — and that is the question that
 * catches the rules nobody wrote down: a column closed by a deny that shipped this week, a column opened
 * by a policy that stopped registering. A diff that silently reported nothing would look exactly like a
 * server where nothing moved, which is the shape of green this whole arc keeps finding.
 *
 * <p>The staffness rows are the subtle half. The staff-only rule is the one column rule that depends on
 * who is asking, so a slot that was a verified back office when the census was taken and a front office
 * today is not comparable: ten comment columns would read as having closed, all of them false. One line
 * is reported instead, and that caller's columns are not compared at all.
 *
 * @author Claude Code
 */
public final class FieldCensusCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static FieldCensus.Recorded recorded(int asked, String... refused) {
        return new FieldCensus.Recorded(asked, Set.of(refused), 1_700_000_000_000L);
    }

    private static Set<String> changes(List<FieldCensus.Difference> differences,
                                       FieldCensus.Change change) {
        Set<String> named = new TreeSet<>();
        for (FieldCensus.Difference difference : differences)
            if (difference.change() == change)
                named.add(difference.entity() + (difference.field() == null
                                                 ? "" : "." + difference.field()));
        return named;
    }

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("field-census-check");

        section("A key carries both halves, and both come back out");
        String key = FieldCensus.keyFor("Document", "bo");
        check("the key names the sweep, the class and the caller — " + key,
              key.equals("fields:Document|bo"));
        check("the class comes back", "Document".equals(FieldCensus.entityOf(key)));
        check("the caller comes back", "bo".equals(FieldCensus.callerOf(key)));
        check("a null caller is recorded as the signed-out one",
              FieldCensus.keyFor("Document", null).endsWith("|" + FieldCensus.NOBODY));
        check("and a key belonging to the ENTITY sweep is not one of ours — the two files are separate",
              FieldCensus.entityOf("sweep:Document|bo") == null
              && FieldCensus.callerOf("sweep:Document|bo") == null);

        section("One census file per host, so two servers are never compared by accident");
        check("a host becomes part of the name",
              FieldCensus.fileNameFor("staging.kbs.org")
                  .equals("read-scope-fields-staging.kbs.org.properties"));
        check("an unknown host still gets a file rather than an exception",
              FieldCensus.fileNameFor("?").equals("read-scope-fields.properties")
              && FieldCensus.fileNameFor(null).equals("read-scope-fields.properties"));
        check("and a path cannot come through it — every separator is scrubbed, so the result is"
              + " still one name in the directory the caller chose",
              FieldCensus.fileNameFor("../../etc/Passwd")
                  .equals("read-scope-fields-..-..-etc-passwd.properties"));

        section("No file is not an error — the first run has none");
        FieldCensus census = new FieldCensus(directory, "staging");
        check("load() of a census that does not exist is empty", census.load().isEmpty());
        check("and so is its staffness", census.staffnessOf().isEmpty());

        section("What is recorded comes back, refused set and all");
        Map<String, FieldCensus.Recorded> first = new LinkedHashMap<>();
        first.put(FieldCensus.keyFor("Organization", FieldCensus.NOBODY),
                  recorded(39, "bunnyApiKey"));
        first.put(FieldCensus.keyFor("Document", FieldCensus.NOBODY), recorded(67));
        census.record(first, Set.of("Organization", "Document"), Map.of("bo", true, "fo", false));
        Map<String, FieldCensus.Recorded> back = census.load();
        check("both classes came back — " + back.size(), back.size() == 2);
        check("with the count asked",
              back.get(FieldCensus.keyFor("Organization", FieldCensus.NOBODY)).asked() == 39);
        check("and the refused column, by the name the model spells it",
              back.get(FieldCensus.keyFor("Organization", FieldCensus.NOBODY)).refused()
                  .equals(Set.of("bunnyApiKey")));
        check("a class that refused nothing records an empty set, not a missing row",
              back.containsKey(FieldCensus.keyFor("Document", FieldCensus.NOBODY))
              && back.get(FieldCensus.keyFor("Document", FieldCensus.NOBODY)).refused().isEmpty());
        check("and the time it was taken is kept, so a stale census can say how stale",
              back.get(FieldCensus.keyFor("Document", FieldCensus.NOBODY)).recordedAtMillis() > 0);
        check("staffness came back for both slots",
              census.staffnessOf().equals(Map.of("bo", true, "fo", false)));

        section("The file is the owner's alone — it names what each caller may read");
        var permissions = Files.getPosixFilePermissions(census.file());
        check("rw------- and nothing more — " + PosixFilePermissions.toString(permissions),
              permissions.equals(Set.of(PosixFilePermission.OWNER_READ,
                                        PosixFilePermission.OWNER_WRITE)));
        check("and nothing was left behind half written",
              Files.list(directory).noneMatch(p -> p.getFileName().toString().contains(".writing.")));

        section("A second run merges rather than replaces — a narrowed run must not forget a caller");
        Map<String, FieldCensus.Recorded> second = new LinkedHashMap<>();
        second.put(FieldCensus.keyFor("Organization", "bo"), recorded(39));
        census.record(second, Set.of("Organization", "Document"), Map.of("bo", true));
        Map<String, FieldCensus.Recorded> merged = census.load();
        check("the new caller is there", merged.containsKey(FieldCensus.keyFor("Organization", "bo")));
        check("and the old one was kept — " + merged.size(), merged.size() == 3);
        check("the slot whose staffness this run did not measure keeps the one it had",
              Boolean.FALSE.equals(census.staffnessOf().get("fo")));

        section("A class the model no longer holds is dropped, and said out loud");
        // Not left behind: it would report as "not asked" on every run from now on, which reads as a
        // narrowed run rather than as a class that is gone.
        List<String> forgotten = census.record(
            Map.of(FieldCensus.keyFor("Organization", FieldCensus.NOBODY), recorded(39)),
            Set.of("Organization"), Map.of());
        check("Document's row was forgotten, and named — " + forgotten,
              forgotten.size() == 1 && forgotten.get(0).contains("Document"));
        check("and are gone from the file",
              census.load().keySet().stream().noneMatch(k -> k.contains("Document")));
        check("while Organization's rows stayed — both callers",
              census.load().size() == 2);

        section("A symbolic link is refused rather than followed");
        Path elsewhere = Files.createTempDirectory("field-census-link");
        Path link = elsewhere.resolve(FieldCensus.fileNameFor("staging"));
        try {
            Files.createSymbolicLink(link, census.file());
            boolean refused = false;
            try {
                new FieldCensus(elsewhere, "staging").load();
            } catch (Exception expected) {
                refused = expected.getMessage() != null
                          && expected.getMessage().contains("symbolic link");
            }
            check("load() through a link is refused", refused);
        } catch (UnsupportedOperationException | SecurityException cannotLink) {
            check("(this filesystem will not make a symbolic link — not checked here)", true);
        }

        section("The diff says what moved, column by column");
        Map<String, FieldCensus.Recorded> was = Map.of(
            FieldCensus.keyFor("Organization", FieldCensus.NOBODY), recorded(39, "bunnyApiKey"),
            FieldCensus.keyFor("Document", FieldCensus.NOBODY), recorded(67),
            FieldCensus.keyFor("Mail", FieldCensus.NOBODY), recorded(12));
        Map<String, FieldCensus.Recorded> now = Map.of(
            FieldCensus.keyFor("Organization", FieldCensus.NOBODY), recorded(39),
            FieldCensus.keyFor("Document", FieldCensus.NOBODY), recorded(67, "comment"),
            FieldCensus.keyFor("Person", FieldCensus.NOBODY), recorded(40));
        List<FieldCensus.Difference> differences = FieldCensus.diff(was, now, Map.of(), Map.of());
        check("a column refused now and not before is CLOSED — " + changes(differences,
              FieldCensus.Change.CLOSED),
              changes(differences, FieldCensus.Change.CLOSED).equals(Set.of("Document.comment")));
        check("a column refused before and not now is OPENED — " + changes(differences,
              FieldCensus.Change.OPENED),
              changes(differences, FieldCensus.Change.OPENED).equals(Set.of("Organization.bunnyApiKey")));
        check("a class with no row before is NEW",
              changes(differences, FieldCensus.Change.NEW).equals(Set.of("Person")));
        check("a class recorded and not asked this run says so",
              changes(differences, FieldCensus.Change.NOT_ASKED).equals(Set.of("Mail")));
        check("CLOSED and OPENED are worth reporting",
              FieldCensus.Change.CLOSED.worthReporting()
              && FieldCensus.Change.OPENED.worthReporting());
        check("NEW and NOT ASKED are counted, not reported — a narrowed run is not a finding",
              !FieldCensus.Change.NEW.worthReporting()
              && !FieldCensus.Change.NOT_ASKED.worthReporting());
        for (FieldCensus.Difference difference : differences)
            check("  " + difference.describe(), difference.describe().length() > 20);

        section("A caller that changed kind is one line, not ten findings");
        Map<String, FieldCensus.Recorded> staffWasRun = Map.of(
            FieldCensus.keyFor("Document", "bo"), recorded(67));
        Map<String, FieldCensus.Recorded> staffNowRun = Map.of(
            FieldCensus.keyFor("Document", "bo"), recorded(67, "comment"));
        List<FieldCensus.Difference> kind = FieldCensus.diff(
            staffWasRun, staffNowRun, Map.of("bo", true), Map.of("bo", false));
        check("the staffness change is reported",
              kind.stream().anyMatch(d -> d.change() == FieldCensus.Change.STAFFNESS));
        check("and it is worth reporting", FieldCensus.Change.STAFFNESS.worthReporting());
        check("while that caller's columns are not compared at all — they are not comparable",
              kind.stream().noneMatch(d -> d.change() == FieldCensus.Change.CLOSED));
        check("exactly one line, whatever the ten comment columns did", kind.size() == 1);
        List<FieldCensus.Difference> sameKind = FieldCensus.diff(
            staffWasRun, staffNowRun, Map.of("bo", true), Map.of("bo", true));
        check("a caller of the SAME kind is compared, so a real closure is still seen",
              changes(sameKind, FieldCensus.Change.CLOSED).equals(Set.of("Document.comment")));

        section("A column that stopped being refused stops being recorded as refused");
        // THE RECORD IS MERGED, so a key nobody overwrites keeps what it held. The refused set is a
        // key of its own, and the first version of record() only ever WROTE it: a class that refused
        // a column last run and refuses none now kept that column for ever, every later run reported
        // it OPENED again, and --record could not clear it because recording is what left it there.
        Path reopened = Files.createTempDirectory("field-census-reopen");
        FieldCensus shutThenOpen = new FieldCensus(reopened, "staging");
        shutThenOpen.record(
            Map.of(FieldCensus.keyFor("Organization", FieldCensus.NOBODY),
                   recorded(39, "bunnyApiKey")),
            Set.of("Organization"), Map.of());
        check("it was refused to begin with",
              shutThenOpen.load().get(FieldCensus.keyFor("Organization", FieldCensus.NOBODY))
                  .refused().equals(Set.of("bunnyApiKey")));
        shutThenOpen.record(
            Map.of(FieldCensus.keyFor("Organization", FieldCensus.NOBODY), recorded(40)),
            Set.of("Organization"), Map.of());
        FieldCensus.Recorded cleared =
            shutThenOpen.load().get(FieldCensus.keyFor("Organization", FieldCensus.NOBODY));
        check("and the second recording clears it — " + cleared.refused(),
              cleared.refused().isEmpty());
        check("while the rest of the row was written", cleared.asked() == 40);
        check("and the next run compares clean rather than reporting it OPENED for ever",
              FieldCensus.diff(shutThenOpen.load(),
                               Map.of(FieldCensus.keyFor("Organization", FieldCensus.NOBODY),
                                      recorded(40)),
                               Map.of(), Map.of()).isEmpty());
        // A row this run did not ask about keeps its refused set, which is the merge working.
        shutThenOpen.record(
            Map.of(FieldCensus.keyFor("Document", FieldCensus.NOBODY), recorded(67, "comment")),
            Set.of("Organization", "Document"), Map.of());
        shutThenOpen.record(
            Map.of(FieldCensus.keyFor("Organization", FieldCensus.NOBODY), recorded(40)),
            Set.of("Organization", "Document"), Map.of());
        check("a caller this run never asked keeps what it was refused",
              shutThenOpen.load().get(FieldCensus.keyFor("Document", FieldCensus.NOBODY))
                  .refused().equals(Set.of("comment")));

        section("A diff with nothing on either side is empty, not an exception");
        check("both null", FieldCensus.diff(null, null, null, null).isEmpty());
        check("and a key that is not ours is ignored",
              FieldCensus.diff(Map.of("sweep:Document|bo", recorded(1)), Map.of(), null, null)
                  .isEmpty());

        System.out.println();
        System.out.println((fail == 0 ? "✓ " : "✗ ") + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private FieldCensusCheck() {
    }
}
