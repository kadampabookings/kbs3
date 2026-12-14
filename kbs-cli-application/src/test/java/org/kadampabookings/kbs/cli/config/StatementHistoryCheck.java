package org.kadampabookings.kbs.cli.config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;

/**
 * That the history keeps what was run, exactly, and that it can be made to forget.
 *
 * <h3>What is actually at risk here</h3>
 *
 * <p>Two things, and neither is "does it store a string".
 *
 * <p><b>Fidelity.</b> A row exists so a statement can be run AGAIN. A statement that comes back with
 * its tabs turned into spaces, its newlines lost or one parameter fewer than it was asked with is not
 * the same question, and a tool whose whole purpose is comparing what two callers may read cannot
 * afford to repeat a question inexactly while labelling it a repeat.
 *
 * <p><b>Forgetting.</b> This file holds the ids, emails and names bound to those questions. The cap,
 * {@code forget} and {@code clear} are the only deletion path that exists for it -- no anonymiser and
 * no erasure routine reaches a file outside the database. A cap that silently kept everything would
 * be a leak that nothing else in this system would ever find.
 *
 * @author Claude Code
 */
public class StatementHistoryCheck {

    private static int pass, fail;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("statement-history-check");
        StatementHistory history = new StatementHistory(dir);

        section("What went in comes back out, character for character");
        // Every separator the format itself uses, inside the data. A statement with a literal
        // backslash-t is the one that catches an unescape written in the wrong order.
        String awkward = "select firstName\n  from Person\n  where name like 'a\\tb'\tand id=:id";
        history.record(new StatementHistory.Entry(1_700_000_000_000L, "wss://staging.kadampabookings.org:443",
            "bo", "jonas@example.invalid", "bo", awkward, List.of("12345")), 100);
        List<StatementHistory.Entry> back = history.load();
        check("one row is kept", back.size() == 1);
        check("the statement survives its newlines, tabs and backslashes",
              back.get(0).statement().equals(awkward));
        check("the parameter survives", back.get(0).parameters().equals(List.of("12345")));
        check("and so do who, when and where",
              back.get(0).whenMillis() == 1_700_000_000_000L
              && back.get(0).username().equals("jonas@example.invalid")
              && back.get(0).server().equals("wss://staging.kadampabookings.org:443"));

        section("A repeat is only a repeat if the VALUES come back too");
        // -1 on the split. Without it a trailing empty value is dropped, and the statement is repeated
        // with one parameter fewer than it was asked with -- which binds the wrong value to the wrong
        // name, or fails, and either way is not what the row says it is.
        history.clear();
        history.record(new StatementHistory.Entry(1L, "s", "bo", "u", "", "select 1 where a=:a and b=:b",
            java.util.Arrays.asList("x", "")), 100);
        check("an empty trailing value is still a value",
              history.load().get(0).parameters().equals(List.of("x", "")));
        history.clear();
        history.record(new StatementHistory.Entry(1L, "s", "bo", "u", "", "select 1", List.of()), 100);
        check("and a statement with no values has none", history.load().get(0).parameters().isEmpty());

        section("Newest first, and the oldest fall off the end");
        history.clear();
        for (int i = 1; i <= 12; i++)
            history.record(new StatementHistory.Entry(i, "s", "bo", "u", "", "select " + i, List.of()), 10);
        List<StatementHistory.Entry> capped = history.load();
        check("the cap is honoured", capped.size() == 10);
        check("the newest is first", capped.get(0).statement().equals("select 12"));
        check("and it is the OLDEST that went", capped.stream()
              .noneMatch(e -> e.statement().equals("select 1") || e.statement().equals("select 2")));

        section("It can be made to forget -- which is the only deletion path this file has");
        check("forgetting a row drops THAT row", history.forget(history.load().get(0))
              && history.load().size() == 9
              && history.load().stream().noneMatch(e -> e.statement().equals("select 12")));
        check("forgetting a row that is not there changes nothing, and says so",
              changesNothing(history));
        history.clear();
        check("clearing removes the FILE, not just its rows", !Files.exists(history.file()));
        check("and loading an absent file is empty, not an error", history.load().isEmpty());

        section("The file is the owner's alone, because of what is in it");
        history.record(new StatementHistory.Entry(1L, "s", "bo", "u", "", "select 1", List.of("someone@example.invalid")), 100);
        PosixFileAttributeView view =
            Files.getFileAttributeView(history.file(), PosixFileAttributeView.class);
        if (view == null) {
            check("not a POSIX filesystem, so permissions are not this check's to assert", true);
        } else {
            var permissions = view.readAttributes().permissions();
            check("no group access", !permissions.contains(PosixFilePermission.GROUP_READ)
                  && !permissions.contains(PosixFilePermission.GROUP_WRITE));
            check("no access for anybody else", !permissions.contains(PosixFilePermission.OTHERS_READ)
                  && !permissions.contains(PosixFilePermission.OTHERS_WRITE));
        }

        section("A damaged line costs one row, not the other ninety-nine");
        Files.write(history.file(), List.of(
            StatementHistory.format(new StatementHistory.Entry(2L, "s", "bo", "u", "", "select good", List.of())),
            "this is not a row",
            "2\tnotanumber\ts\tbo\tu\t\tselect bad",
            StatementHistory.format(new StatementHistory.Entry(1L, "s", "bo", "u", "", "select also good", List.of()))),
            StandardCharsets.UTF_8);
        List<StatementHistory.Entry> survivors = history.load();
        check("the two good rows survive", survivors.size() == 2);
        check("and they are the good ones", survivors.get(0).statement().equals("select good")
              && survivors.get(1).statement().equals("select also good"));

        section("Lowering the limit forgets the rows past it, at once");
        history.clear();
        for (int i = 1; i <= 20; i++)
            history.record(new StatementHistory.Entry(i, "s", "bo", "u", "", "select " + i, List.of("v" + i)), 100);
        history.trim(12);
        check("it keeps the new limit", history.load().size() == 12);
        check("and it is the newest that are kept, values and all",
              history.load().get(0).statement().equals("select 20")
              && history.load().get(0).parameters().equals(List.of("v20")));
        // The trim must not ADD anything -- the first version of this called record() with the newest
        // entry to force a save, which wrote that row a second time and made a duplicate of exactly
        // the row somebody was trying to reduce.
        check("trimming adds nothing", history.load().stream()
              .filter(e -> e.statement().equals("select 20")).count() == 1);
        history.trim(500);
        check("raising it invents nothing", history.load().size() == 12);

        section("Re-asking the same question replaces the older row rather than piling on it");
        history.clear();
        StatementHistory.Entry first = new StatementHistory.Entry(10L, "s", "bo", "u", "bo",
            "select count(1) from Person where id=:id", List.of("1963"));
        history.record(first, 100);
        history.record(new StatementHistory.Entry(11L, "s", "bo", "u", "bo",
            "select count(1) from Person where id=:id", List.of("1963")), 100);
        check("the same ask twice leaves ONE row", history.load().size() == 1);
        check("and it is the newer one, so the list reads newest-first truthfully",
              history.load().get(0).whenMillis() == 11L);

        history.record(new StatementHistory.Entry(12L, "s", "bo", "u", "bo",
            "select count(1) from Person where id=:id", List.of("1964")), 100);
        check("a different VALUE is a different ask", history.load().size() == 2);

        // THE ONE THIS WINDOW EXISTS FOR. The same text asked by a different caller, or on a different
        // arm, is the comparison the tool is built to make -- collapsing those would have the second
        // probe silently delete the evidence of the first.
        history.record(new StatementHistory.Entry(13L, "s", "fo", "u", "fo",
            "select count(1) from Person where id=:id", List.of("1964")), 100);
        check("a different CALLER is a different ask", history.load().size() == 3);
        history.record(new StatementHistory.Entry(14L, "s", "fo", "u", "bo",
            "select count(1) from Person where id=:id", List.of("1964")), 100);
        check("and so is the same caller on a different ARM", history.load().size() == 4);
        history.record(new StatementHistory.Entry(15L, "other", "fo", "u", "bo",
            "select count(1) from Person where id=:id", List.of("1964")), 100);
        check("and the same ask against another SERVER", history.load().size() == 5);

        section("A row from an older format is REFUSED, not read as if it fitted");
        // The dangerous shape, and the reason the version field exists. A version-1 line had no arm,
        // so a v2 parser reading it positionally would take "select * from Person" as the arm and the
        // first PARAMETER as the statement -- and this row has a Run button. Offering a silently
        // different statement as a repeat is the worst thing this file could do.
        history.clear();
        Files.write(history.file(), List.of(
            // A real v1 line, which is refused twice over -- too few fields, and "s" where the time
            // would be.
            "1700000000000\ts\tbo\tu\tselect * from Person\t12345",
            // AND THE LINE THAT ISOLATES THE VERSION TEST. Well formed in every other way: 7 fields,
            // a parsable time, a statement where a statement goes. Only the version differs, so the
            // version check is the ONLY thing that can refuse it -- delete that check and this line
            // parses and appears under a Run button. The v1 line above would still be refused on
            // length and on its unparsable time, so on its own it proved nothing about the version.
            "1\t1700000000001\ts\tbo\tu\t\tselect * from Person",
            StatementHistory.format(new StatementHistory.Entry(2L, "s", "bo", "u", "", "select 2", List.of()))),
            StandardCharsets.UTF_8);
        List<StatementHistory.Entry> mixed = history.load();
        check("neither old line survives", mixed.size() == 1);
        check("and the one that only differs by VERSION is gone too, which is the test",
              mixed.stream().noneMatch(e -> e.statement().equals("select * from Person")));
        check("and nothing claims to be a statement that was a parameter",
              mixed.stream().noneMatch(e -> e.statement().equals("12345")));

        section("Forgetting is by IDENTITY, so a file that moved underneath cannot misfire");
        // The failure this replaces: the panel passed a LIST POSITION, forget() re-read the file, and
        // a second window of this tool having run two statements in between meant the bin deleted an
        // unrelated row while the one being erased on purpose stayed on disk.
        history.clear();
        StatementHistory.Entry target = new StatementHistory.Entry(50L, "s", "bo", "u", "",
            "select special_needs from Person where id=:id", List.of("someone@example.invalid"));
        history.record(target, 100);
        history.record(new StatementHistory.Entry(49L, "s", "bo", "u", "", "select 49", List.of()), 100);
        // Another window runs two statements: every position in the open panel is now wrong by two.
        history.record(new StatementHistory.Entry(60L, "s", "bo", "u", "", "select 60", List.of()), 100);
        history.record(new StatementHistory.Entry(61L, "s", "bo", "u", "", "select 61", List.of()), 100);
        check("the row meant for deletion is the one deleted", history.forget(target));
        check("and it is really gone, values and all", history.load().stream()
              .noneMatch(e -> e.parameters().contains("someone@example.invalid")));
        check("while the rows nobody asked about are untouched", history.load().size() == 3);

        section("A template keeps the shape and nothing about a person");
        StatementHistory.Entry ran = new StatementHistory.Entry(77L, "wss://staging:443", "bo",
            "someone@example.invalid", "bo", "select firstName from Person where id=:id",
            List.of("1963"));
        StatementHistory.Entry template = ran.asTemplate();
        check("the statement survives", template.statement().equals(ran.statement()));
        check("the server survives, so a kept probe still says where it came from",
              template.server().equals(ran.server()));
        check("the time survives, so you can see how old it is", template.whenMillis() == 77L);
        check("the VALUES do not", template.parameters().isEmpty());
        // A username here is an email address. Taking the values out for being personal data and
        // leaving that in would miss the point of having done it.
        check("nor the username", template.username().isEmpty());
        check("nor the slot or the arm", template.slot().isEmpty() && template.arm().isEmpty());
        check("so nothing in a template names a person except what the statement itself says",
              template.askKey().equals(new StatementHistory.Entry(0L, "wss://staging:443", "", "", "",
                  "select firstName from Person where id=:id", List.of()).askKey()));

        // Two runs of one question, by different callers with different values, are ONE template.
        StatementHistory.Entry alsoRan = new StatementHistory.Entry(88L, "wss://staging:443", "fo",
            "other@example.invalid", "fo", "select firstName from Person where id=:id",
            List.of("1964"));
        check("two runs of the same question keep as the same template",
              template.isSameAsk(alsoRan.asTemplate()));

        section("askKey agrees with isSameAsk, or a star would lie");
        StatementHistory.Entry one = new StatementHistory.Entry(1L, "s", "bo", "u", "bo",
            "select count(1) from Person where id=:id", List.of("1963"));
        StatementHistory.Entry same = new StatementHistory.Entry(999L, "s", "bo", "u", "bo",
            "select count(1) from Person where id=:id", List.of("1963"));
        check("the same ask has the same key, whatever the time", one.isSameAsk(same)
              && one.askKey().equals(same.askKey()));
        for (StatementHistory.Entry different : List.of(
                new StatementHistory.Entry(1L, "s", "bo", "u", "bo", "select 2", List.of("1963")),
                new StatementHistory.Entry(1L, "s", "bo", "u", "bo",
                    "select count(1) from Person where id=:id", List.of("1964")),
                new StatementHistory.Entry(1L, "s", "fo", "u", "bo",
                    "select count(1) from Person where id=:id", List.of("1963")),
                new StatementHistory.Entry(1L, "s", "bo", "u", "fo",
                    "select count(1) from Person where id=:id", List.of("1963")),
                new StatementHistory.Entry(1L, "other", "bo", "u", "bo",
                    "select count(1) from Person where id=:id", List.of("1963"))))
            check("a different ask differs both ways: " + different.statement(),
                  !one.isSameAsk(different) && !one.askKey().equals(different.askKey()));
        // The separator matters: two values joined carelessly let ["a","b"] and ["ab"] collide.
        check("and a value boundary is not a place two lists can meet",
              !new StatementHistory.Entry(1L, "s", "bo", "u", "bo", "x", List.of("a", "b")).askKey()
                  .equals(new StatementHistory.Entry(1L, "s", "bo", "u", "bo", "x", List.of("ab"))
                      .askKey()));

        section("A second store under another name shares nothing but the code");
        // The Favourites are this class again, pointed at another file. Both write a pending file
        // before the atomic move, and a pending name taken from the CLASS CONSTANT rather than from
        // the file would have one store publish the other's half-written rows, with no error anywhere.
        StatementHistory other = new StatementHistory(dir, "saved-statements.tsv");
        history.clear();
        other.clear();
        history.record(new StatementHistory.Entry(1L, "s", "bo", "u", "", "select history", List.of()), 100);
        other.record(new StatementHistory.Entry(2L, "s", "bo", "u", "", "select favourite", List.of()), 100);
        check("they are two files", !history.file().equals(other.file()));
        check("the history holds only its own", history.load().size() == 1
              && history.load().get(0).statement().equals("select history"));
        check("and the second only its own", other.load().size() == 1
              && other.load().get(0).statement().equals("select favourite"));
        history.clear();
        check("clearing one leaves the other whole", other.load().size() == 1);
        other.clear();

        section("Clear leaves no half-written copy behind");
        // A crash between createFile and the move leaves a .writing.<pid> holding the same names and
        // values. Owner-only is not the same as deleted, and a Clear that left one would report that
        // the data was gone while a copy of it sat in the same folder.
        Path orphan = history.file().resolveSibling(StatementHistory.FILE_NAME + ".writing.99999");
        Files.write(orphan, List.of("2\t1\ts\tbo\tu\t\tselect 1\tsomeone@example.invalid"),
                    StandardCharsets.UTF_8);
        history.clear();
        check("the half-written copy goes too", !Files.exists(orphan));

        section("The limit is clamped, because zero would be a Clear nobody asked for");
        check("below the floor comes back as the floor",
              StatementHistory.clamp(0) == StatementHistory.MIN_LIMIT
              && StatementHistory.clamp(-5) == StatementHistory.MIN_LIMIT);
        check("above the ceiling comes back as the ceiling",
              StatementHistory.clamp(100_000) == StatementHistory.MAX_LIMIT);
        check("and a hundred, the default, passes through",
              StatementHistory.clamp(StatementHistory.DEFAULT_LIMIT) == StatementHistory.DEFAULT_LIMIT);

        section("A row says which kind of server it ran against");
        check("a staging row knows it",
              new StatementHistory.Entry(1L, "wss://staging.kadampabookings.org:443", "", "", "", "x", List.of())
                  .environment() == ServerEnvironment.STAGING);
        check("and a production row knows it",
              new StatementHistory.Entry(1L, "wss://kadampabookings.org:443", "", "", "", "x", List.of())
                  .environment() == ServerEnvironment.PRODUCTION);
        check("a row with no caller says anonymous rather than nothing",
              new StatementHistory.Entry(1L, "s", "", "", "", "x", List.of()).who().equals("anonymous"));

        deleteTree(dir);
        System.out.println("\nStatementHistoryCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static boolean changesNothing(StatementHistory history) {
        int before = history.load().size();
        boolean claimed = history.forget(new StatementHistory.Entry(
            999L, "s", "bo", "u", "", "select never run", List.of()));
        return !claimed && history.load().size() == before;
    }

    private static void deleteTree(Path dir) throws Exception {
        try (var paths = Files.walk(dir)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (Exception ignored) { }
            });
        }
    }

    private static void section(String title) {
        System.out.println("\n" + title);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }
}
