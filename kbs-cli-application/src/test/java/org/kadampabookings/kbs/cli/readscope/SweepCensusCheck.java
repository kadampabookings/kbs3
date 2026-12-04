package org.kadampabookings.kbs.cli.readscope;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * That the census tells apart the changes that matter from the ones that do not.
 *
 * <h3>The property, and why it is the whole feature</h3>
 *
 * <p>A sweep has no invariants: every verdict it reaches, it reaches by comparing this run with the last.
 * So the diff IS the instrument, and the two ways it can fail are opposites. Miss a change and the tool
 * is a wall of numbers that reports a clean run over a root that opened. Report every change and it is
 * loud on every run against a live server, because people are booking — and a diff that is always loud is
 * a diff nobody reads, which fails the same way more slowly.
 *
 * <p>Every transition is pinned here: refused↔answered, zero↔non-zero, one refusal to another, and the
 * drift between two non-zero counts that is deliberately NOT a finding. The drift case was found by
 * running the sweep twice rather than by thinking about it.
 *
 * @author Claude Code
 */
public class SweepCensusCheck {

    static int pass, fail;

    public static void main(String[] args) throws Exception {

        section("One file per host, because counts are not comparable across them");
        // Staging holds an anonymised copy with mail emptied -- 21 rows against production's real number
        // -- so a shared file would report every root as moved on the first run after switching servers,
        // and the real movements would be lost in the noise.
        check("staging and production are different files",
              !SweepCensus.fileNameFor("staging").equals(SweepCensus.fileNameFor("production")));
        check("a host with awkward characters is still one file name",
              SweepCensus.fileNameFor("Back Office/Staging")
                         .matches("read-scope-sweep-[a-z0-9.\\-]+\\.properties"));
        check("an unknown host falls back rather than throwing",
              SweepCensus.fileNameFor(null).equals("read-scope-sweep.properties")
              && SweepCensus.fileNameFor("?").equals("read-scope-sweep.properties"));

        section("An answer is a count, or the reason there is none — never both");
        check("a count is answered", SweepCensus.Answer.counted(7, 1).answered());
        check("and reads back as its number", SweepCensus.Answer.counted(7, 1).value().equals("7"));
        check("a refusal is not answered", !SweepCensus.Answer.unanswered("refused:no_session", 1).answered());
        check("and reads back as its reason",
              SweepCensus.Answer.unanswered("refused:no_session", 1).value().equals("refused:no_session"));
        check("both at once is refused", refuses(() -> new SweepCensus.Answer(3L, "refused", 1)));
        check("neither is refused too", refuses(() -> new SweepCensus.Answer(null, null, 1)));

        section("A root that OPENED is the finding this exists for");
        check("refused, now answers",
              change(unanswered("refused:no_session"), counted(12)) == SweepCensus.Change.OPENED);
        check("absent, now answers — a migration created the table",
              change(unanswered(SweepCensus.ABSENT), counted(1)) == SweepCensus.Change.OPENED);
        check("and it is reported", SweepCensus.Change.OPENED.worthReporting());

        section("And a root that CLOSED is reported just as loudly");
        // Not automatically good news: a remedy one notch too wide closes a root somebody's screen reads,
        // which is what cart-lookup-without-session exists to catch.
        check("answered, now refused",
              change(counted(12), unanswered("refused:client_read_denied")) == SweepCensus.Change.CLOSED);
        check("and it is reported", SweepCensus.Change.CLOSED.worthReporting());

        section("Crossing zero is a finding; drifting is not");
        // THE correction that came from running it twice. On a live server Document, Cart and Attendance
        // move every minute because people are booking. Calling each of those a finding would be loud on
        // every single run. What changes what a caller can SEE is the crossing, not the magnitude.
        check("0 → something WIDENED", change(counted(0), counted(4)) == SweepCensus.Change.WIDENED);
        check("something → 0 narrowed", change(counted(4), counted(0)) == SweepCensus.Change.NARROWED);
        check("both are reported",
              SweepCensus.Change.WIDENED.worthReporting() && SweepCensus.Change.NARROWED.worthReporting());
        check("1,389,489 → 1,389,measurably-more is drift",
              change(counted(1_389_489), counted(1_389_502)) == SweepCensus.Change.MOVED);
        check("and drift is NOT reported, which is what keeps this runnable on production",
              !SweepCensus.Change.MOVED.worthReporting());
        check("the same number is unchanged",
              change(counted(99), counted(99)) == SweepCensus.Change.UNCHANGED);
        check("and so is the same refusal",
              change(unanswered("refused:no_session"), unanswered("refused:no_session"))
                  == SweepCensus.Change.UNCHANGED);

        section("A refusal that changed KIND is cover changing, not traffic");
        // Nothing a caller can see has changed, so it is easy to file with the drift -- and it is not
        // drift. The deny list applies to every caller; the no-session policy answers a signed-in one.
        check("policy → deny list is RECLASSIFIED",
              change(unanswered("refused:no_session"), unanswered("refused:client_read_denied"))
                  == SweepCensus.Change.RECLASSIFIED);
        check("and it is reported", SweepCensus.Change.RECLASSIFIED.worthReporting());

        section("Both sides of the comparison are accounted for");
        check("asked and never recorded is NEW",
              change(null, counted(3)) == SweepCensus.Change.NEW);
        Map<String, SweepCensus.Answer> was = new LinkedHashMap<>();
        was.put("sweep:Gone@nobody|nobody", counted(5));
        List<SweepCensus.Difference> gone = SweepCensus.diff(was, Map.of());
        check("recorded and not asked is GONE",
              gone.size() == 1 && gone.get(0).change() == SweepCensus.Change.GONE);
        check("neither NEW nor GONE is a finding — one is a new table, the other a narrowed run",
              !SweepCensus.Change.NEW.worthReporting() && !SweepCensus.Change.GONE.worthReporting());
        check("a null record diffs as all-new rather than throwing",
              SweepCensus.diff(null, Map.of("k", counted(1))).get(0).change() == SweepCensus.Change.NEW);
        check("and a null run as all-gone",
              SweepCensus.diff(was, null).get(0).change() == SweepCensus.Change.GONE);

        section("Every change says in words what it is");
        for (SweepCensus.Change kind : SweepCensus.Change.values()) {
            SweepCensus.Difference difference =
                new SweepCensus.Difference("sweep:Person@nobody|nobody", kind, "1", "2", 0);
            check(kind + " describes itself without throwing",
                  difference.describe().contains("sweep:Person@nobody"));
        }

        section("What is written is read back");
        Path directory = Files.createTempDirectory("sweep-census-check");
        try {
            SweepCensus census = new SweepCensus(directory, "staging");
            check("nothing recorded reads as nothing, not as an error", census.load().isEmpty());
            Map<String, SweepCensus.Answer> answers = new LinkedHashMap<>();
            answers.put(SweepCensus.keyFor("sweep:Person@nobody", null), counted(49_667));
            answers.put(SweepCensus.keyFor("sweep:MagicLink@nobody", "bo"),
                        unanswered("refused:client_read_denied"));
            answers.put(SweepCensus.keyFor("sweep:Food@nobody", null), unanswered(SweepCensus.ABSENT));
            census.record(answers);
            Map<String, SweepCensus.Answer> back = census.load();
            check("every answer survives the round trip", back.size() == 3);
            check("and the file it was written to is owner-only",
                  java.nio.file.Files.getPosixFilePermissions(census.file()).equals(
                      java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")));
            check("a count comes back a count",
                  back.get(SweepCensus.keyFor("sweep:Person@nobody", null)).count() == 49_667L);
            check("a refusal comes back with its reason",
                  back.get(SweepCensus.keyFor("sweep:MagicLink@nobody", "bo")).value()
                      .equals("refused:client_read_denied"));
            check("an absent table comes back absent",
                  back.get(SweepCensus.keyFor("sweep:Food@nobody", null)).value()
                      .equals(SweepCensus.ABSENT));
            check("a round trip reports nothing moved",
                  SweepCensus.diff(back, answers).stream().noneMatch(d -> d.change().worthReporting()));
            // A word a LATER version of this tool writes must still compare correctly here, or an
            // upgrade would report every refusal as having moved.
            answers.put(SweepCensus.keyFor("sweep:Person@nobody", null),
                        unanswered("refused:something-invented-later"));
            census.record(answers);
            check("an unrecognised reason is kept verbatim rather than guessed at",
                  census.load().get(SweepCensus.keyFor("sweep:Person@nobody", null)).value()
                        .equals("refused:something-invented-later"));
            // A narrowed run must not destroy a wider census: --anonymous-only --record after a full
            // run would otherwise throw away every signed-in answer, and the loss would show up only as
            // a hundred NEW lines on the next full run, which reads like nothing being wrong.
            Map<String, SweepCensus.Answer> narrow = new LinkedHashMap<>();
            narrow.put(SweepCensus.keyFor("sweep:Person@nobody", null), counted(50_000));
            census.record(narrow);
            Map<String, SweepCensus.Answer> afterNarrow = census.load();
            check("a narrowed run keeps what it did not ask", afterNarrow.size() == 3);
            check("and overwrites only what it did",
                  afterNarrow.get(SweepCensus.keyFor("sweep:Person@nobody", null)).count() == 50_000L
                  && afterNarrow.get(SweepCensus.keyFor("sweep:MagicLink@nobody", "bo")).value()
                               .equals("refused:client_read_denied"));
            check("the caller is part of the key, so two callers' answers never overwrite each other",
                  !SweepCensus.keyFor("sweep:Person@nobody", "bo")
                              .equals(SweepCensus.keyFor("sweep:Person@nobody", "fo")));
            check("and no caller is recorded as nobody",
                  SweepCensus.keyFor("p", null).endsWith("|" + SweepCensus.NOBODY)
                  && SweepCensus.keyFor("p", " ").endsWith("|" + SweepCensus.NOBODY));

            section("The confirmed ARM rides with the answers, and is not one of them");
            // WHY IT IS IN THE FILE AT ALL: a slot NAME is whatever an operator typed, so a recorded
            // census could only ever be judged on the tier that needs no audience. The arm was proved
            // during the run -- CallerSession.confirmAudience reads it back off the token the server
            // minted and aborts on a mismatch -- and was then thrown away with the process.
            SweepCensus armed = new SweepCensus(directory, "armed");
            Map<String, SweepCensus.Answer> armedAnswers = new LinkedHashMap<>();
            armedAnswers.put(SweepCensus.keyFor("sweep:Person", "bo"), counted(7));
            armed.record(armedAnswers, null, Map.of("bo", "bo", "fo", "fo"));
            check("the arms come back as they went in",
                  codesOf(armed).equals(Map.of("bo", "bo", "fo", "fo")));
            check("and they are NOT answers -- an arm line read as a root would be diffed as one",
                  armed.load().size() == 1
                  && armed.load().containsKey(SweepCensus.keyFor("sweep:Person", "bo")));
            check("so a census with arms diffs clean against its own answers",
                  SweepCensus.diff(armed.load(), armedAnswers).stream()
                             .allMatch(d -> d.change() == SweepCensus.Change.UNCHANGED));
            // MERGED LIKE THE ANSWERS, for the same reason: `--anonymous-only --record` asks no slot,
            // and dropping the arms it did not ask would quietly narrow every later judgement back to
            // the tier that needs none.
            Map<String, SweepCensus.Answer> anonOnlyRun = new LinkedHashMap<>();
            anonOnlyRun.put(SweepCensus.keyFor("sweep:Event@nobody", null), counted(3));
            armed.record(anonOnlyRun);
            check("a narrowed run keeps the arms it did not ask about",
                  codesOf(armed).equals(Map.of("bo", "bo", "fo", "fo")));
            armed.record(anonOnlyRun, null, Map.of("fo", "bo"));
            check("and a run that proved a different arm for a slot overwrites that one only",
                  codesOf(armed).equals(Map.of("bo", "bo", "fo", "bo")));
            SweepCensus armless = new SweepCensus(directory, "armless");
            armless.record(armedAnswers);
            check("a census written without arms simply has none, which is the narrower judgement",
                  armless.armsOf().isEmpty() && armless.load().size() == 1);

            // WHEN IT WAS PROVED IS PART OF THE ARM, because a slot's name is a label an operator can
            // repoint. `bo` signed in as the back office last month and as the front office today is
            // one slot with two arms, and the answers from each run must be judged by the arm that was
            // live when they were taken. An arm applies FORWARD only: an older answer falls back to the
            // tier that needs no arm, which is narrower and never wrong.
            SweepCensus.RecordedArm proved = new SweepCensus.RecordedArm("bo", 1_700_000_000_000L);
            check("an arm judges an answer recorded at the same moment",
                  SweepCensus.armApplies(proved, counted(1)));
            check("and one recorded after it",
                  SweepCensus.armApplies(proved,
                      SweepCensus.Answer.counted(1, 1_700_000_000_001L)));
            check("but NOT one taken before it, which the slot may have been a different arm for",
                  !SweepCensus.armApplies(proved,
                      SweepCensus.Answer.counted(1, 1_699_999_999_999L)));
            check("and no arm judges anything",
                  !SweepCensus.armApplies(null, counted(1))
                  && !SweepCensus.armApplies(proved, null));
            check("the stamp written is the newest answer of the run that proved it",
                  armed.armsOf().get("fo").recordedAtMillis() == 1_700_000_000_000L);

            // AND IT MOVES ONLY WHEN THE ARM DOES. `--anonymous-only --record` proves the arms and
            // asks almost nothing, so stamping every re-record with the new run's time pushed the
            // stamp past every signed-in answer already in the file and un-judged all of them -- the
            // silent narrowing this method's merge exists to prevent, by the one door it had left.
            SweepCensus steady = new SweepCensus(directory, "steady");
            Map<String, SweepCensus.Answer> first = new LinkedHashMap<>();
            first.put(SweepCensus.keyFor("sweep:Person", "bo"), counted(7));
            steady.record(first, null, Map.of("bo", "bo"));
            long provedAt = steady.armsOf().get("bo").recordedAtMillis();
            Map<String, SweepCensus.Answer> later = new LinkedHashMap<>();
            later.put(SweepCensus.keyFor("sweep:Event@nobody", null),
                      SweepCensus.Answer.counted(3, 1_700_000_900_000L));
            steady.record(later, null, Map.of("bo", "bo"));
            check("re-proving the SAME arm keeps the stamp it was first proved at",
                  steady.armsOf().get("bo").recordedAtMillis() == provedAt);
            check("so the earlier answers it judges are still judged by it",
                  SweepCensus.armApplies(steady.armsOf().get("bo"),
                                         steady.load().get(SweepCensus.keyFor("sweep:Person", "bo"))));
            steady.record(later, null, Map.of("bo", "fo"));
            check("but a slot repointed at another arm takes the new run's time",
                  steady.armsOf().get("bo").recordedAtMillis() == 1_700_000_900_000L
                  && steady.armsOf().get("bo").code().equals("fo"));
            check("and the answers taken before that are no longer judged by it, which is the point",
                  !SweepCensus.armApplies(steady.armsOf().get("bo"),
                                          steady.load().get(SweepCensus.keyFor("sweep:Person", "bo"))));

            section("A scoped caller's drift reads apart from the signed-out half");
            // Both are MOVED and neither is a finding, but only one of them is traffic. The signed-out
            // answer moves because people are booking; a signed-in caller's answer is their own scope,
            // so Person|fo going 1 -> 49,667 is enforcement lost wearing the same label as a booking
            // arriving. The reporter lists the scoped ones by name instead of counting them, and that
            // split is only as good as this telling them apart.
            check("a key with a slot was asked by somebody",
                  SweepCensus.askedBySomebody(SweepCensus.keyFor("sweep:Person", "fo")));
            check("the signed-out half was not",
                  !SweepCensus.askedBySomebody(SweepCensus.keyFor("sweep:Person@nobody", null)));
            check("and neither was a key naming the nobody slot explicitly",
                  !SweepCensus.askedBySomebody(SweepCensus.keyFor("sweep:Person@nobody", " ")));
            check("the caller reads back out of the key",
                  SweepCensus.callerOf(SweepCensus.keyFor("sweep:Person", "bo")).equals("bo"));
            check("a key that names none reads back as nobody, not as null",
                  SweepCensus.callerOf("sweep:Person@nobody").equals(SweepCensus.NOBODY)
                  && SweepCensus.callerOf(null).equals(SweepCensus.NOBODY)
                  && SweepCensus.callerOf("sweep:Person|").equals(SweepCensus.NOBODY));

            section("A root that LEFT the model is forgotten; a narrowed run still keeps its own");
            // The two look identical to a merge and are opposites. Narrowing picks fewer CALLERS, so the
            // entity is still in the model and its other answers must survive -- without that,
            // `sweep --anonymous-only --record` after a full run destroys every signed-in answer. A
            // removed CLASS is gone for every caller, and merging it forward makes it a "not asked" line
            // on every run from then on. Found for real: removing Food and FoodGroup from KBS2's model
            // on 2026-12-04 left their four keys in the census.
            SweepCensus withDead = new SweepCensus(directory, "deadroots");
            Map<String, SweepCensus.Answer> before = new LinkedHashMap<>();
            before.put(SweepCensus.keyFor("sweep:Food@nobody", null), unanswered(SweepCensus.ABSENT));
            before.put(SweepCensus.keyFor("sweep:Food", "bo"), unanswered(SweepCensus.ABSENT));
            before.put(SweepCensus.keyFor("sweep:Person@nobody", null), counted(49_667));
            before.put(SweepCensus.keyFor("sweep:Person", "bo"), counted(1));
            withDead.record(before);
            check("all four start in the census", withDead.load().size() == 4);

            // An anonymous-only re-record: Person is still in the model, so its signed-in answer stays;
            // Food is not, so both of its go.
            Map<String, SweepCensus.Answer> anonymousOnly = new LinkedHashMap<>();
            anonymousOnly.put(SweepCensus.keyFor("sweep:Person@nobody", null), counted(49_670));
            List<String> forgotten = withDead.record(anonymousOnly, Set.of("Person"));
            Map<String, SweepCensus.Answer> after = withDead.load();
            check("the removed root's answers are forgotten, both callers", forgotten.size() == 2);
            check("and reported rather than dropped silently",
                  forgotten.stream().allMatch(k -> k.contains("Food")));
            check("the signed-in answer for a root STILL in the model survives the narrowed run",
                  after.containsKey(SweepCensus.keyFor("sweep:Person", "bo"))
                  && after.get(SweepCensus.keyFor("sweep:Person", "bo")).count() == 1L);
            check("the asked answer is updated",
                  after.get(SweepCensus.keyFor("sweep:Person@nobody", null)).count() == 49_670L);
            check("and nothing of the dead root is left", after.size() == 2);
            check("merging with no model given forgets nothing, as before",
                  withDead.record(anonymousOnly, null).isEmpty());

            section("A signed-in caller's drift is listed, never folded into the count");
            // THE CASE: Person|fo going from 1 (the caller's own row, read scope enforcing) to 49,667
            // (enforcement lost) is a MOVED like any other, so the run would have said "nothing moved",
            // added "(1 moved - not findings)" and exited 0 -- a scheduled run reporting clean over the
            // exact regression this arc exists for. It is still not JUDGED, because nothing here says
            // what the caller's slice should be; it is listed by name so a reader sees it.
            List<SweepCensus.Difference> mixed = SweepCensus.diff(
                Map.of(SweepCensus.keyFor("sweep:Person", "fo"), counted(1),
                       SweepCensus.keyFor("sweep:Attendance@nobody", null), counted(6_717_081L),
                       SweepCensus.keyFor("sweep:Gone@nobody", null), counted(5)),
                Map.of(SweepCensus.keyFor("sweep:Person", "fo"), counted(49_667),
                       SweepCensus.keyFor("sweep:Attendance@nobody", null), counted(6_717_090L),
                       SweepCensus.keyFor("sweep:New@nobody", null), counted(2)));
            List<SweepCensus.Difference> scoped = SweepCensus.scopedDrift(mixed);
            check("the scoped caller's jump is singled out", scoped.size() == 1);
            check("and it is the one a caller asked",
                  SweepCensus.askedBySomebody(scoped.get(0).key())
                  && scoped.get(0).key().startsWith("sweep:Person"));
            check("the signed-out drift is NOT, because that one is traffic",
                  SweepCensus.quietRest(mixed).stream()
                      .anyMatch(d -> d.key().startsWith("sweep:Attendance")
                                     && d.change() == SweepCensus.Change.MOVED));
            check("NEW and GONE stay with the counted rest, not with the scoped list",
                  SweepCensus.quietRest(mixed).stream()
                      .anyMatch(d -> d.change() == SweepCensus.Change.NEW)
                  && SweepCensus.quietRest(mixed).stream()
                      .anyMatch(d -> d.change() == SweepCensus.Change.GONE)
                  && scoped.stream().allMatch(d -> d.change() == SweepCensus.Change.MOVED));
            check("the two partitions never hold the same difference twice",
                  scoped.stream().noneMatch(d -> SweepCensus.quietRest(mixed).contains(d)));
            check("a finding is in neither — those are reported on their own",
                  SweepCensus.scopedDrift(mixed).stream().noneMatch(d -> d.change().worthReporting())
                  && SweepCensus.quietRest(mixed).stream().noneMatch(d -> d.change().worthReporting()));
            check("neither throws on nothing at all",
                  SweepCensus.scopedDrift(null).isEmpty() && SweepCensus.quietRest(null).isEmpty());

            section("The census file is the file it claims to be");
            // SessionCache refuses a symbolic link at its own path because it holds live tokens. This
            // file holds none, so a link here is a floor rather than a hole -- but it is still a sorted
            // list of every root a signed-out caller can read, and following a link would have this tool
            // write through it and then chmod 600 somebody else's file.
            Path linked = directory.resolve("read-scope-sweep-linktest.properties");
            Path elsewhere = directory.resolve("not-the-census.properties");
            Files.writeString(elsewhere, "x=1\n");
            Files.createSymbolicLink(linked, elsewhere);
            SweepCensus viaLink = new SweepCensus(directory, "linktest");
            check("recording through a symbolic link is refused",
                  refusesIO(() -> viaLink.record(Map.of(SweepCensus.keyFor("p", null), counted(1)))));
            check("and so is reading through one",
                  refusesIO(viaLink::load));
            check("the file it pointed at is untouched",
                  Files.readString(elsewhere).equals("x=1\n"));

            section("A census is replaced in ONE step, so a half-written one is never a census");
            // The write goes to a pending file and is MOVED onto the census, because
            // Files.newOutputStream truncates first: a store() that died part way would leave a SHORT
            // file, and load() tolerates unreadable lines by design, so it would parse the remains as a
            // valid census. Truncated to nothing it reads as "no census yet", which makes the next run
            // a first census -- and a root that OPENED then arrives as 'new', which is not a finding.
            //
            // NOT PINNED HERE: the atomicity itself. Provoking a crash between truncate and flush needs
            // a fault-injection seam in production code, and a seam added to prove this would be worth
            // less than the property. What IS pinned is the half that a later run can observe.
            SweepCensus replaced = new SweepCensus(directory, "atomic");
            replaced.record(Map.of(SweepCensus.keyFor("p", null), counted(1)));
            Path pending = replaced.file().resolveSibling(
                replaced.file().getFileName() + ".writing." + ProcessHandle.current().pid());
            check("a record leaves no pending file behind", !Files.exists(pending));
            // A run that died mid-write leaves one. The next record must go through anyway -- otherwise
            // one crash makes every later sweep on that host unrecordable until somebody deletes a file
            // they have never heard of.
            Files.writeString(pending, "junk from a run that died\n");
            replaced.record(Map.of(SweepCensus.keyFor("q", null), counted(2)));
            check("a leftover from a run that died does not block the next record",
                  replaced.load().containsKey(SweepCensus.keyFor("q", null)));
            check("the earlier answer is still there, because record merges",
                  replaced.load().containsKey(SweepCensus.keyFor("p", null)));
            check("and the leftover is gone", !Files.exists(pending));
            check("the census is still owner-only after being replaced",
                  Files.getPosixFilePermissions(replaced.file()).equals(
                      java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")));
        } finally {
            try (var walk = Files.walk(directory)) {
                walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                });
            }
        }

        section("A missing table is told from this tool breaking");
        // The model is generated from KBS2's system.script, so it names tables no KBS3 database has --
        // Food and FoodGroup, found by the first sweep ever run. 42P01 is Postgres's SQLSTATE for an
        // undefined table, part of the wire protocol rather than of any message this project writes.
        check("42P01 anywhere in the failure says the table is absent",
              SweepCensus.saysTableIsAbsent(
                  "The query was refused: Server error: ERROR: relation \"food\" does not exist (42P01)"));
        check("another server error is not that",
              !SweepCensus.saysTableIsAbsent("Server error: column person_nope does not exist (42703)"));
        check("and neither is nothing at all", !SweepCensus.saysTableIsAbsent(null));

        System.out.println();
        section("What a run RECORDS is one mapping, because two front ends write the same file");
        long at = 1_700_000_000_000L;
        // A terminal and a window that spelled a refusal differently would write two incompatible
        // censuses into one file, and every root would read as RECLASSIFIED on the first run after
        // somebody switched front end -- an always-loud diff manufactured by the tool itself.
        check("an answered step records its count",
              valueOf(SweepCensus.answerFor(outcome(ScenarioRunner.Status.ASKED, 42L, null), at))
                  .equals("42"));
        check("a refusal records WHICH refusal, so a change of cover is visible",
              valueOf(SweepCensus.answerFor(outcome(ScenarioRunner.Status.REFUSED, null,
                  "Server error: " + ReadPolicy.DENY_REFUSAL), at)).equals("refused:client_read_denied"));
        check("and the no-session policy's refusal is a different word",
              valueOf(SweepCensus.answerFor(outcome(ScenarioRunner.Status.REFUSED, null,
                  "Server error: " + ReadPolicy.REFUSAL), at)).equals("refused:no_session"));
        check("a refusal this build cannot name is still recorded, as 'refused'",
              valueOf(SweepCensus.answerFor(outcome(ScenarioRunner.Status.REFUSED, null,
                  "turned away for reasons of its own"), at)).equals("refused"));
        check("a table the database does not have is recorded as absent, not as a break",
              valueOf(SweepCensus.answerFor(outcome(ScenarioRunner.Status.FAILED, null,
                  "ERROR: relation \"food\" does not exist (" + SweepCensus.UNDEFINED_TABLE_SQLSTATE
                  + ")"), at)).equals(SweepCensus.ABSENT));
        check("a step that broke records NOTHING — our own failure must not become next run's movement",
              SweepCensus.answerFor(outcome(ScenarioRunner.Status.FAILED, null, "bus closed"), at) == null);
        check("and neither does a skip, which did not happen at all",
              SweepCensus.answerFor(outcome(ScenarioRunner.Status.SKIPPED, null, "no live session"), at)
                  == null);
        check("an ASKED step with no count records nothing rather than a zero",
              SweepCensus.answerFor(outcome(ScenarioRunner.Status.ASKED, null, null), at) == null);
        check("every recorded answer carries the time it was taken",
              SweepCensus.answerFor(outcome(ScenarioRunner.Status.ASKED, 1L, null), at)
                  .recordedAtMillis() == at);
        check("and nothing at all is not an answer",
              SweepCensus.answerFor(null, at) == null);

        section("A step that BROKE is told from one that found no table, because a first census turns on it");
        check("a failure that is not 42P01 broke in the tool",
              SweepCensus.brokeInTheTool(outcome(ScenarioRunner.Status.FAILED, null, "bus closed")));
        check("a failure that IS 42P01 did not — it is the model and the database disagreeing",
              !SweepCensus.brokeInTheTool(outcome(ScenarioRunner.Status.FAILED, null,
                  "relation does not exist (" + SweepCensus.UNDEFINED_TABLE_SQLSTATE + ")")));
        check("a refusal is not a break",
              !SweepCensus.brokeInTheTool(outcome(ScenarioRunner.Status.REFUSED, null, "refused")));
        check("an answer is not a break",
              !SweepCensus.brokeInTheTool(outcome(ScenarioRunner.Status.ASKED, 7L, null)));
        check("and nothing at all is not a break",
              !SweepCensus.brokeInTheTool(null));

        System.out.println("SweepCensusCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    /** Just the codes, for the cases that are about which arm and not about when it was proved. */
    static Map<String, String> codesOf(SweepCensus census) throws IOException {
        Map<String, String> codes = new LinkedHashMap<>();
        census.armsOf().forEach((slot, arm) -> codes.put(slot, arm.code()));
        return codes;
    }

    static SweepCensus.Answer counted(long n) {
        return SweepCensus.Answer.counted(n, 1_700_000_000_000L);
    }

    static SweepCensus.Answer unanswered(String outcome) {
        return SweepCensus.Answer.unanswered(outcome, 1_700_000_000_000L);
    }

    /** The one change a single key produces, so each case reads as the transition it is. */
    static SweepCensus.Change change(SweepCensus.Answer was, SweepCensus.Answer now) {
        String key = "sweep:X@nobody|nobody";
        Map<String, SweepCensus.Answer> recorded = was == null ? Map.of() : Map.of(key, was);
        Map<String, SweepCensus.Answer> current = now == null ? Map.of() : Map.of(key, now);
        List<SweepCensus.Difference> differences = SweepCensus.diff(recorded, current);
        return differences.isEmpty() ? null : differences.get(0).change();
    }

    /** An IOException is the refusal here, because the census is a file rather than an argument. */
    static boolean refusesIO(ThrowingRunnable what) {
        try {
            what.run();
            return false;
        } catch (java.io.IOException expected) {
            return true;
        } catch (Exception other) {
            return false;
        }
    }

    /** A step's outcome, built here because a check cannot have a server produce one. */
    static ScenarioRunner.Outcome outcome(ScenarioRunner.Status status, Long count, String note) {
        ScenarioPlan.Step step = new ScenarioPlan.Step(
            EntitySweep.probeFor("Person", true), SweepCensus.NOBODY, false,
            ScenarioPlan.Reason.ASKED, null);
        return new ScenarioRunner.Outcome(step, status, count, 1, note, null, List.of());
    }

    /** An answer's recorded value, or a word no comparison will match when there is no answer. */
    static String valueOf(SweepCensus.Answer answer) {
        return answer == null ? "(nothing recorded)" : answer.value();
    }

    interface ThrowingRunnable {
        void run() throws Exception;
    }

    static boolean refuses(Runnable what) {
        try {
            what.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }

    static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    static void check(String why, boolean ok) {
        if (ok) pass++; else fail++;
        System.out.println((ok ? "  ok   " : "  FAIL ") + why);
    }
}
