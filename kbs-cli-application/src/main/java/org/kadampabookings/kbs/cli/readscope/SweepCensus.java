package org.kadampabookings.kbs.cli.readscope;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import java.util.Set;
import java.util.TreeSet;

/**
 * What every root answered last time, so this time's run can report what MOVED.
 *
 * <h3>Why a diff and not more invariants</h3>
 *
 * <p>An invariant catches a relation somebody predicted. The sweep's roots have no predicted relation —
 * {@code Event} answers a caller with no session because the booking page reads it, and {@code History}
 * answers one because nobody closed it, and nothing in the model tells the two apart. So the question a
 * census can answer is not <i>is this number right?</i> but <i>is this number the same as when somebody
 * last looked?</i>
 *
 * <p>That is the gap this exists for. On 11 November a count changed and no run compared it with anything;
 * it was found in December by reading production logs. A recorded census makes the comparison the default
 * and the silence impossible: a root that opens between two runs is one line of output, not an audit.
 *
 * <h3>Per host, never shared</h3>
 *
 * <p>One file per server, like the repl's history, because the counts are not comparable across them.
 * Staging holds an anonymised copy with {@code mail} emptied — 21 rows against production's real number —
 * so a single file would report every root as having moved on the first run after switching servers, and
 * the real movements would be lost in it. A census compared against the wrong server is worse than none:
 * it is a diff that is always loud, which is a diff nobody reads.
 *
 * <h3>What is in it</h3>
 *
 * <p>Counts and refusals, keyed by probe and caller. No rows, no identities, nothing about any person —
 * the same category as {@code BaselineStore}, and like it, it does not need the session cache's treatment.
 * What it DOES carry is a map of which roots answer a caller with no session, which is a description of
 * this deployment's exposure; it lives in {@code conf/} beside the rest rather than anywhere it would be
 * committed.
 *
 * @author Claude Code
 */
public final class SweepCensus {

    public static final String FILE_STEM = "read-scope-sweep";

    /** What a step with no session is recorded under, where a signed-in one records its slot. */
    public static final String NOBODY = "nobody";

    /**
     * What a slot's CONFIRMED ARM is recorded under: {@code arm.<slot>}, holding {@code fo} or {@code bo}.
     *
     * <h3>Why the census has to carry it</h3>
     *
     * <p>A slot name is whatever an operator typed — {@code bo}, {@code fo}, {@code super}, {@code david}.
     * The arm is not: {@code CallerSession.confirmAudience} reads it back off the token the server minted
     * and the run aborts when it is not the one asked for, so by the time a sweep records anything, every
     * slot's arm has been proved. Until this key existed that proof was thrown away with the process, and
     * a RECORDED census could only ever be judged on the one tier that needs no audience — which is
     * exactly what the reports said, in two places, for as long as it was missing.
     *
     * <p>A census written before this key simply has no arms. That is a narrower judgement, not a wrong
     * one: {@link #armsOf} returns an empty map, and every reader falls back to the {@code none}/{@code
     * server} tier it judged before. Re-record to widen it.
     */
    public static final String ARM_PREFIX = "arm.";

    /** The key one slot's confirmed arm is recorded under. */
    public static String armKeyFor(String slot) {
        return ARM_PREFIX + (slot == null || slot.isBlank() ? NOBODY : slot);
    }

    /**
     * One slot's arm and WHEN it was proved.
     *
     * <h3>Why the time is not decoration</h3>
     *
     * <p>Because the census merges and the arms merge with it. A slot signed in as the back office in
     * November and as the front office in December keeps its November ANSWERS for every root December
     * did not ask — and judging those under December's arm would say a front-office session read a root
     * that a back-office session read. The verdict would be about a caller that never asked.
     *
     * <p>So an arm applies to an answer only when the answer is at least as new as the arm:
     * {@link #armApplies}. An older answer falls back to the tier that needs no arm, which is narrower
     * and never wrong — the same trade the whole arm namespace makes when it is absent.
     */
    public record RecordedArm(String code, long recordedAtMillis) {}

    /**
     * Whether this arm may judge this answer: only when the answer is no older than the arm.
     *
     * <p>Equal is the normal case, not an edge one — a run writes its answers and its arms in the same
     * call, with one timestamp.
     */
    public static boolean armApplies(RecordedArm arm, Answer answer) {
        return arm != null && answer != null && answer.recordedAtMillis() >= arm.recordedAtMillis();
    }

    /**
     * What the database says when the MODEL names a table it does not have.
     *
     * <p>Found by the first sweep ever run: {@code Food} and {@code FoodGroup} are in the domain model and
     * in no KBS3 database, because the model is generated from KBS2's {@code system.script} and those two
     * tables were never created here. The server answers SQLSTATE 42P01, which is neither a refusal nor
     * this tool breaking — it is the model and the database disagreeing, which is a finding of its own and
     * one only a sweep can make. Recorded, so the next run says if a migration has since created it.
     */
    public static final String ABSENT = "absent";

    /** Postgres's SQLSTATE for an undefined table — part of the wire protocol, not of any message text. */
    public static final String UNDEFINED_TABLE_SQLSTATE = "42P01";

    /** Whether a step that broke broke because the model names a table the database does not have. */
    public static boolean saysTableIsAbsent(String failure) {
        return failure != null && failure.contains(UNDEFINED_TABLE_SQLSTATE);
    }

    /**
     * What the census records for one step of a run, or null when a step records nothing.
     *
     * <h3>Why this is not written out at the call site</h3>
     *
     * <p>Because there are two front ends now, and the mapping from "what the server did" to "what goes
     * in the census" is the part that must not drift between them. A terminal and a window that disagreed
     * about whether a refusal is recorded as {@code refused} or as {@code refused:no_session} would write
     * two incompatible censuses into the same file, and every root would read as RECLASSIFIED on the
     * first run after switching front end — an always-loud diff, manufactured by the tool.
     *
     * <p>The three rules it carries, each with a reason that is not obvious from the outside:
     *
     * <ul>
     *   <li><b>A refusal records WHICH refusal.</b> A root that moves between the no-session policy and
     *       the deny list has changed cover rather than traffic, and a census that wrote only
     *       {@code refused} could not show it — that is {@link Change#RECLASSIFIED}'s whole subject.</li>
     *   <li><b>An absent table is recorded, a broken step is not.</b> SQLSTATE 42P01 is the model and the
     *       database disagreeing, which is a finding; anything else that failed is this tool breaking,
     *       and recording it would turn our own failure into next run's movement.</li>
     *   <li><b>A skip records nothing</b>, for the same reason: a step that did not happen has no answer,
     *       and writing one would make the next run report it as having moved.</li>
     * </ul>
     */
    public static Answer answerFor(ScenarioRunner.Outcome outcome, long atMillis) {
        if (outcome == null)
            return null;
        return switch (outcome.status()) {
            case ASKED -> outcome.count() == null ? null : Answer.counted(outcome.count(), atMillis);
            case REFUSED -> {
                ReadPolicy.Refusal why = ReadPolicy.reasonIn(outcome.note());
                yield Answer.unanswered(why == null ? "refused" : "refused:" + why.name().toLowerCase(),
                                        atMillis);
            }
            case FAILED -> saysTableIsAbsent(outcome.note())
                           ? Answer.unanswered(ABSENT, atMillis) : null;
            default -> null;
        };
    }

    /**
     * Whether this step broke in the tool, as opposed to answering, being refused, or naming a table the
     * database does not have.
     *
     * <p>Told apart because the two have opposite consequences for a FIRST census: a run with broken
     * steps must not establish one, since the answers it is missing come back as {@link Change#NEW} —
     * deliberately not a finding — so a root that was wide open would read as a clean run for as long as
     * nobody re-recorded. An absent table is a recorded answer and does not spoil a baseline.
     */
    public static boolean brokeInTheTool(ScenarioRunner.Outcome outcome) {
        return outcome != null && outcome.status() == ScenarioRunner.Status.FAILED
               && !saysTableIsAbsent(outcome.note());
    }

    /**
     * Owner-only, like the session cache and for a narrower but real reason.
     *
     * <p>It holds no credential and nothing about any person — but what it DOES hold is a list of every
     * root a caller with no session can read, with the number of rows behind each. That is a shortlist of
     * what to try, assembled and sorted, and leaving it world-readable on a shared machine would be
     * handing over the one artefact this tool produces that is worth stealing.
     */
    private static final Set<PosixFilePermission> OWNER_ONLY = PosixFilePermissions.fromString("rw-------");

    private final Path file;

    public SweepCensus(Path directory, String hostLabel) {
        this.file = directory.resolve(fileNameFor(hostLabel));
    }

    /**
     * The census file for one host.
     *
     * <p>Falls back to the bare stem when no host is known, which a sweep cannot actually reach — a run
     * has connected to something by the time it has answers to record. Kept so the type is total.
     */
    static String fileNameFor(String hostLabel) {
        if (hostLabel == null || hostLabel.isBlank() || "?".equals(hostLabel))
            return FILE_STEM + ".properties";
        return FILE_STEM + "-" + hostLabel.toLowerCase().replaceAll("[^a-z0-9.-]", "-") + ".properties";
    }

    public Path file() {
        return file;
    }

    /** The key one answer is recorded under: which probe, asked by whom. */
    public static String keyFor(String probeName, String caller) {
        return probeName + "|" + (caller == null || caller.isBlank() ? NOBODY : caller);
    }

    /** The caller half of a key, or {@link #NOBODY} when the key names none. */
    public static String callerOf(String key) {
        if (key == null)
            return NOBODY;
        int bar = key.lastIndexOf('|');
        return bar < 0 || bar == key.length() - 1 ? NOBODY : key.substring(bar + 1);
    }

    /**
     * Whether a signed-in caller asked this, rather than the signed-out half.
     *
     * <p>Worth telling apart because the two drift for different reasons. The signed-out answer is the
     * whole of whatever a root exposes, and it moves because people are booking. A SIGNED-IN caller's
     * answer is their own scope, and it moves because their own slice changed — so a large jump in it is
     * not traffic, it is the scope having widened, which is the regression this whole arc is about.
     * {@link Change#MOVED} cannot tell those apart ({@code Person|fo} going 1 → 49,667 is a MOVED like
     * any other), so the reporting side lists a scoped drift by name rather than folding it into the
     * count. See {@code KbsCli.sweep}.
     */
    public static boolean askedBySomebody(String key) {
        return !NOBODY.equals(callerOf(key));
    }

    /**
     * Of the differences that are not findings, the ones a SIGNED-IN caller produced by drifting.
     *
     * <p>Split out because the reporting rule differs: these are listed by name, the rest are counted.
     * A signed-out count moving is traffic — people are booking, and on production {@code Document},
     * {@code Cart} and {@code Attendance} move every minute, which is why {@link Change#MOVED} is not a
     * finding at all. A signed-in caller's count is their own SCOPE, and a jump in it is the scope having
     * widened: {@code sweep:Person|fo} going from 1 to 49,667 is read enforcement lost, and it wears the
     * same MOVED label as a booking arriving.
     *
     * <p>This does not judge them, and deliberately. Calling a jump a finding needs a threshold, and the
     * only honest ones need a reference this sweep does not yet take — an unscoped answer for the same
     * entity, which {@code Scenario} already models as {@code baselineSlot}. Until it does, the choice is
     * between listing these and hiding them in a count, and a collapse onto the unscoped count going out
     * inside "(1 moved — not findings)" is the failure worth avoiding.
     */
    public static List<Difference> scopedDrift(List<Difference> differences) {
        if (differences == null)
            return List.of();
        return differences.stream()
            .filter(d -> d.change() == Change.MOVED && askedBySomebody(d.key()))
            .toList();
    }

    /** The quiet differences that are NOT a signed-in caller's drift — counted rather than listed. */
    public static List<Difference> quietRest(List<Difference> differences) {
        if (differences == null)
            return List.of();
        return differences.stream()
            .filter(d -> !d.change().worthReporting() && d.change() != Change.UNCHANGED)
            .filter(d -> !(d.change() == Change.MOVED && askedBySomebody(d.key())))
            .toList();
    }

    /**
     * One recorded answer: a count, or the reason there is no count, with when it was taken.
     *
     * <p>The reason is recorded and not merely the fact, because the three refusals mean different things
     * and a root moving between them is a change somebody should see. A root that went from "needs a
     * signed-in caller" to "a client may not read this" has been covered by the deny list; one that went
     * the other way has lost that cover and kept the policy. A census that wrote only {@code refused}
     * would show neither, and both are the kind of quiet move this instrument exists to catch.
     */
    public record Answer(Long count, String outcome, long recordedAtMillis) {

        public Answer {
            if ((count == null) == (outcome == null))
                throw new IllegalArgumentException("An answer is either a count or a reason there is"
                                                   + " none — never both and never neither");
        }

        public static Answer counted(long count, long atMillis) {
            return new Answer(count, null, atMillis);
        }

        /** No count, and why: a refusal's own word, or {@link #ABSENT}. */
        public static Answer unanswered(String outcome, long atMillis) {
            return new Answer(null, outcome == null || outcome.isBlank() ? "refused" : outcome, atMillis);
        }

        /** Whether the server gave a number, as opposed to turning the read away or failing to find it. */
        public boolean answered() {
            return count != null;
        }

        /** What this answer is written as, and compared by. */
        public String value() {
            return answered() ? String.valueOf(count) : outcome;
        }
    }

    /** How one root's answer differs from the recorded one. */
    public enum Change {

        /** Recorded and asked again, with the same answer. The overwhelming majority, and not reported. */
        UNCHANGED("unchanged", false),

        /** Asked, and never recorded before. A new entity, or the first run on this server. */
        NEW("new", false),

        /**
         * A count that is not the count it was, with both above zero.
         *
         * <p>NOT reported by default, and that is the difference between an instrument somebody runs and
         * one somebody mutes. On a live server {@code Document}, {@code Cart} and {@code Attendance} move
         * every minute because people are booking; a diff that called each of those a finding would be
         * loud on every single run, and a diff that is always loud is a diff nobody reads. The flaw was
         * visible the moment this was run twice.
         *
         * <p>What is reported is every transition that changes what a caller can see AT ALL —
         * {@link #OPENED}, {@link #CLOSED}, {@link #WIDENED} and {@link #NARROWED}. Magnitude is traffic;
         * those four are the security events.
         */
        MOVED("moved", false),

        /**
         * It read nothing and now it reads something.
         *
         * <p>A count crossing zero upwards is an opening in everything but name: the root always answered,
         * and what it answered WITH was nothing. 11 November was exactly this — a number changed with
         * nobody comparing — so it is a finding, while the drift above it is not.
         */
        WIDENED("WIDENED", true),

        /** It read something and now reads nothing. Judged by a person, for {@link #CLOSED}'s reason. */
        NARROWED("narrowed", true),

        /**
         * Refused before and refused now, by a different rule.
         *
         * <p>Nothing a caller can see has changed, so it is easy to file with the drift — and it is not
         * drift. A root the deny list now covers where the no-session policy used to turn it away has
         * gained cover that applies to EVERY caller; one that went the other way has lost it and kept
         * only the policy, which answers a signed-in caller. Same two words in the census, opposite
         * directions, and only this tells them apart.
         */
        RECLASSIFIED("reclassified", true),

        /**
         * It was refused and now it answers.
         *
         * <p>The finding this whole instrument is for: a root that was closed and is not. Reported apart
         * from a count that merely moved, because the two need different people to look at them.
         */
        OPENED("OPENED", true),

        /**
         * It answered and is now refused.
         *
         * <p>Not automatically good news. A remedy one notch too wide closes a root somebody's screen
         * reads, which is the failure {@code cart-lookup-without-session} exists to catch — so this is
         * reported as loudly as OPENED and judged by a person.
         */
        CLOSED("closed", true),

        /** Recorded, and this run did not ask it. An entity dropped from the model, or a narrowed run. */
        GONE("not asked", false);

        private final String label;
        private final boolean worthReporting;

        Change(String label, boolean worthReporting) {
            this.label = label;
            this.worthReporting = worthReporting;
        }

        public String label() {
            return label;
        }

        /** Whether a diff that reports only what moved should print this one. */
        public boolean worthReporting() {
            return worthReporting;
        }
    }

    /** One line of a diff. */
    public record Difference(String key, Change change, String was, String now, long recordedAtMillis) {

        /** The line a report prints, without deciding where it goes. */
        public String describe() {
            return switch (change) {
                case UNCHANGED -> key + "  unchanged (" + now + ")";
                case NEW -> key + "  new — " + now + ", nothing recorded before";
                case MOVED -> key + "  moved  " + was + " → " + now;
                case WIDENED -> key + "  WIDENED  read " + was + ", now reads " + now;
                case NARROWED -> key + "  narrowed  read " + was + ", now reads " + now;
                case RECLASSIFIED -> key + "  RECLASSIFIED  refused " + was + ", now refused " + now;
                case OPENED -> key + "  OPENED  was " + was + ", now answers " + now;
                case CLOSED -> key + "  CLOSED  answered " + was + ", now " + now;
                case GONE -> key + "  not asked this run — recorded answer was " + was;
            };
        }
    }

    /** Every recorded answer, by key, in the file's own order. */
    public Map<String, Answer> load() throws IOException {
        Map<String, Answer> answers = new LinkedHashMap<>();
        refuseSymbolicLink();
        if (!Files.exists(file))
            return answers;
        Properties properties = read();
        // Sorted, because Properties is a Hashtable and a census that reorders itself between two
        // readings is one nobody trusts -- the same reason DomainModelDescription sorts its classes.
        for (String name : new TreeSet<>(properties.stringPropertyNames())) {
            // NOT ANSWERS. `.at` is the timestamp of the line above it; the arm namespace says what a
            // slot was signed in as. Both would otherwise land in this map as roots nothing can parse,
            // be diffed as keys, and have callerOf() read a caller out of their own name.
            if (name.endsWith(".at") || name.startsWith(ARM_PREFIX))
                continue;
            String value = properties.getProperty(name, "").strip();
            long at = parseLong(properties.getProperty(name + ".at", "0"));
            try {
                answers.put(name, Answer.counted(Long.parseLong(value), at));
            } catch (NumberFormatException notACount) {
                // Anything that is not a number is the reason there is no number, kept verbatim. Not
                // matched against a known set: a census written by a later version of this tool must
                // still read here, and a word it does not recognise still compares correctly.
                if (!value.isBlank()) {
                    answers.put(name, Answer.unanswered(value, at));
                    continue;
                }
                // A line nobody can read is left out rather than guessed at: it becomes NEW on the next
                // diff, which says "nothing recorded before" and is true of a line that cannot be read.
            }
        }
        return answers;
    }

    /**
     * Every slot's confirmed arm, as the run that recorded them proved it — empty for a census written
     * before {@link #ARM_PREFIX} existed, which is the signal to judge only the tier that needs no arm.
     *
     * <p>An arm line with no {@code .at} beside it reads as proved at zero, so it judges every answer in
     * the file. That is the right reading of the only files that can hold one: written before the stamp
     * existed, where the arms recorded the run that had just produced every answer there.
     */
    public Map<String, RecordedArm> armsOf() throws IOException {
        Map<String, RecordedArm> arms = new LinkedHashMap<>();
        refuseSymbolicLink();
        if (!Files.exists(file))
            return arms;
        Properties properties = read();
        for (String name : new TreeSet<>(properties.stringPropertyNames())) {
            if (!name.startsWith(ARM_PREFIX) || name.endsWith(".at"))
                continue;
            String value = properties.getProperty(name, "").strip();
            if (!value.isBlank())
                arms.put(name.substring(ARM_PREFIX.length()),
                         new RecordedArm(value, parseLong(properties.getProperty(name + ".at", "0"))));
        }
        return arms;
    }

    /**
     * Merges these answers into the census, KEEPING what this run did not ask.
     *
     * <p>Merged rather than replaced, because a run can legitimately be narrower than the one before it.
     * {@code sweep --anonymous-only --record} after a full run would, on a replacing write, silently
     * throw away every signed-in answer — a census destroyed by a flag whose name says nothing about
     * writing, and the loss would only show up as a hundred NEW lines on the next full run, which reads
     * like nothing being wrong.
     *
     * <p>The cost is that an entity dropped from the model keeps its last answer for ever. That is the
     * better failure: it is reported as "not asked" on every run, it carries the date it was taken, and
     * deleting the file is one command. The other direction loses measurements nobody can retake.
     */
    public void record(Map<String, Answer> answers) throws IOException {
        record(answers, null, Map.of());
    }

    /**
     * Record this run's answers, forgetting the roots that have left the model.
     *
     * <p>{@link #record(Map)} MERGES, so a narrowed run keeps what it did not ask — without that,
     * {@code sweep --anonymous-only --record} after a full run would throw away every signed-in answer.
     * But merging cannot tell a narrowed run from a root that is genuinely gone, so a removed class would
     * sit in the census as a "not asked" line on every run from then on. That is the always-loud failure
     * this tool argues against, in miniature.
     *
     * <p>The sweep can tell them apart, because it holds the model's entity list: narrowing picks fewer
     * CALLERS, never fewer entities. So a recorded key whose ENTITY is no longer in the model is dead —
     * no caller will ever answer for it again — and only that key is dropped.
     *
     * <p>Found by removing {@code Food} and {@code FoodGroup} from KBS2's model on 2026-12-04, which the
     * sweep itself had found: in the model, in no database. Their four keys survived the re-record.
     *
     * @param entitiesStillInModel the entity names the model holds now, or null to merge everything
     * @return the keys forgotten, so the caller can say so rather than drop them silently
     */
    public List<String> record(Map<String, Answer> answers, Set<String> entitiesStillInModel)
            throws IOException {
        return record(answers, entitiesStillInModel, Map.of());
    }

    /**
     * The same, recording what each slot's session was CONFIRMED to be.
     *
     * <p>Merged like the answers, and for the same reason: a narrowed run asks fewer slots, and dropping
     * the arms it did not ask would quietly take the wider judgement away from every root it did not
     * touch. An arm this run proved overwrites the one recorded before it.
     *
     * @param arms slot name to arm code ({@code fo} or {@code bo}), empty when nothing was signed in
     */
    public List<String> record(Map<String, Answer> answers, Set<String> entitiesStillInModel,
                               Map<String, String> arms) throws IOException {
        refuseSymbolicLink();
        Files.createDirectories(file.getParent());
        // Created owner-only BEFORE anything is written, so the content is never briefly world-readable.
        // A chmod after the write is a window, and the window is when the file is most interesting.
        if (!Files.exists(file))
            try {
                Files.createFile(file, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
            } catch (UnsupportedOperationException notPosix) {
                Files.createFile(file);   // Windows: the ACL is the platform's business, not this tool's
            }
        Properties properties = new Properties();
        List<String> forgotten = new ArrayList<>();
        // What was there first, so this run's answers overwrite only the keys it actually asked --
        // except the keys whose entity has left the model, which nothing will ever answer again.
        load().forEach((key, answer) -> {
            if (entitiesStillInModel != null && !answers.containsKey(key)) {
                String entity = EntitySweep.entityOf(key.substring(0, Math.max(key.lastIndexOf('|'), 0)));
                if (entity != null && !entitiesStillInModel.contains(entity)) {
                    forgotten.add(key);
                    return;
                }
            }
            properties.setProperty(key, answer.value());
            properties.setProperty(key + ".at", String.valueOf(answer.recordedAtMillis()));
        });
        answers.forEach((key, answer) -> {
            properties.setProperty(key, answer.value());
            properties.setProperty(key + ".at", String.valueOf(answer.recordedAtMillis()));
        });
        // The arms this run proved, over the ones recorded before it. Written AFTER load() has been
        // replayed above -- which skips this namespace -- so the previous file's arms are restored here
        // rather than by that loop. Each carries the time it was proved, which is what stops it from
        // judging answers taken before it: see RecordedArm.
        Map<String, RecordedArm> alreadyProved = armsOf();
        alreadyProved.forEach((slot, arm) -> {
            properties.setProperty(armKeyFor(slot), arm.code());
            properties.setProperty(armKeyFor(slot) + ".at", String.valueOf(arm.recordedAtMillis()));
        });
        long armsProvedAt = answers.values().stream()
                                   .mapToLong(Answer::recordedAtMillis).max()
                                   .orElse(System.currentTimeMillis());
        arms.forEach((slot, arm) -> {
            if (arm == null || arm.isBlank())
                return;
            properties.setProperty(armKeyFor(slot), arm);
            // THE STAMP MOVES ONLY WHEN THE ARM DOES, and that is the whole of this branch. A slot
            // re-proved as the SAME arm is the same evidence, so answers taken under the earlier
            // proof are still judged by it. Stamping every re-record with this run's time instead
            // made a narrowed run -- `--anonymous-only --record`, which proves the arms and asks
            // almost nothing -- push the stamp past every signed-in answer in the file, and all of
            // them fell back to the `none`/`server` tier. That is exactly the silent narrowing the
            // merge in this method exists to prevent, arriving by the one door it had left open.
            RecordedArm before = alreadyProved.get(slot);
            long at = before != null && before.code().equals(arm) ? before.recordedAtMillis()
                                                                  : armsProvedAt;
            properties.setProperty(armKeyFor(slot) + ".at", String.valueOf(at));
        });
        // WRITTEN BESIDE AND MOVED ONTO, not truncated in place, for the reason SessionCache.write
        // gives next door and one more that is specific to this file. Files.newOutputStream truncates
        // first, so a store() that fails part way leaves a SHORT census -- and load() tolerates
        // unreadable lines by design, so it parses the remains as a valid census rather than refusing
        // them. A census truncated to nothing reads as "no census yet", which makes the next run a
        // first census: a root that OPENED is then reported as 'new', which is deliberately not a
        // finding. The caller is told "nothing was written" while something was. One step for any
        // reader instead, and the pending file is owner-only before it holds anything.
        Path pending = file.resolveSibling(
            file.getFileName() + ".writing." + ProcessHandle.current().pid());
        Files.deleteIfExists(pending);
        Files.createFile(pending, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
        try (var out = Files.newOutputStream(pending)) {
            properties.store(out, "What every root answered, per caller, on this server."
                                  + " Counts and refusals only - no rows, nothing about any person.");
        }
        try {
            Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE,
                       StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            // Nothing here runs across filesystems, so this is a floor rather than a path anyone takes.
            Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING);
        }
        // Re-applied rather than assumed: a file that already existed was created by an earlier version
        // of this tool, or restored from a backup, and would keep whatever mode it arrived with.
        PosixFileAttributeView view = Files.getFileAttributeView(file, PosixFileAttributeView.class);
        if (view != null)
            view.setPermissions(OWNER_ONLY);
        return List.copyOf(forgotten);
    }

    /**
     * The same refusal {@code SessionCache} makes about its own file, for a weaker but real reason.
     *
     * <p>This file holds no credential, so a link here is a floor rather than a hole — writing it needs
     * local write access to the directory already. But the census is a sorted list of every root a
     * signed-out caller can read, with counts, which is the one artefact this tool produces that is worth
     * taking; and without this check a link would be followed, written through, and then chmodded 600 —
     * this tool quietly tightening permissions on somebody else's file. One line, and the file is the
     * file it claims to be.
     */
    private void refuseSymbolicLink() throws IOException {
        if (Files.isSymbolicLink(file))
            throw new IOException("Refusing to use " + file + ": it is a symbolic link. Remove the link;"
                                  + " the tool creates the file itself.");
    }

    /**
     * How this run's answers differ from the recorded ones.
     *
     * <p>Every key from both sides, so a root that stopped being asked is a line too. The order is the
     * run's, then whatever only the record holds — a reader following a run wants its own order back.
     */
    public static List<Difference> diff(Map<String, Answer> recorded, Map<String, Answer> current) {
        Map<String, Answer> was = recorded == null ? Map.of() : recorded;
        Map<String, Answer> now = current == null ? Map.of() : current;
        List<Difference> differences = new ArrayList<>();
        now.forEach((key, answer) -> {
            Answer before = was.get(key);
            if (before == null) {
                differences.add(new Difference(key, Change.NEW, null, answer.value(), 0));
                return;
            }
            Change change;
            if (!before.answered() && answer.answered())
                change = Change.OPENED;
            else if (before.answered() && !answer.answered())
                change = Change.CLOSED;
            else if (before.value().equals(answer.value()))
                change = Change.UNCHANGED;
            else if (!before.answered())
                // Both unanswered, and not the same word: a refusal that changed KIND, which is a change
                // of cover rather than of traffic.
                change = Change.RECLASSIFIED;
            else if (before.count() == 0)
                change = Change.WIDENED;
            else if (answer.count() == 0)
                change = Change.NARROWED;
            else
                change = Change.MOVED;
            differences.add(new Difference(key, change, before.value(), answer.value(),
                                           before.recordedAtMillis()));
        });
        for (String key : new TreeSet<>(was.keySet()))
            if (!now.containsKey(key))
                differences.add(new Difference(key, Change.GONE, was.get(key).value(), null,
                                               was.get(key).recordedAtMillis()));
        return List.copyOf(differences);
    }

    private static long parseLong(String text) {
        try {
            return Long.parseLong(text.strip());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private Properties read() throws IOException {
        Properties properties = new Properties();
        try (var in = Files.newInputStream(file)) {
            properties.load(in);
        }
        return properties;
    }
}
