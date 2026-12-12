package org.kadampabookings.kbs.cli.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What was run, by whom, against which server, and with what bound to it.
 *
 * <h3>This file holds personal data, and that was decided rather than overlooked</h3>
 *
 * <p>The window's {@code ResultView.typedParameters} carries a rule in its own javadoc: those values
 * "live exactly as long as the tab and are written nowhere", because this tool asks about real people
 * and the values bound to its questions are their ids, their emails and their names. A persisted
 * history with a working Rerun is the first thing in this tool to write them down.
 *
 * <p>Bruno was asked and chose to persist them, on 2026-12-12, knowing the cost. So the cost is paid
 * here rather than ignored:
 *
 * <ul>
 *   <li>the file is created <b>owner-only</b> (rw-------), as the session cache is, and the temporary
 *       file it is written through is created that way FIRST -- a file that is world-readable for the
 *       millisecond before a chmod is a file that was world-readable;</li>
 *   <li>{@code conf/} is already git-ignored, so it cannot be committed by accident;</li>
 *   <li>it is capped, so it forgets by itself;</li>
 *   <li>and {@link #clear()} and {@link #forget} exist, which is the deletion path that neither the
 *       anonymiser nor the erasure tooling can offer for a file outside the database.</li>
 * </ul>
 *
 * <p>Anything added to an {@link Entry} later inherits that decision without being asked about it
 * again. Results are deliberately NOT here: a statement is a question, and a question about somebody
 * is a far smaller thing to keep than the answer.
 *
 * <h3>Why every execution is a row, and not every statement</h3>
 *
 * <p>Running the same text twice makes two rows, because who ran it and when are part of what is
 * being recorded -- unlike {@code ServerHistory} next door, which is a most-recently-used list of
 * names where a repeat means the same thing as the original.
 *
 * @author Claude Code
 */
public final class StatementHistory {

    /** As many as the window keeps unless Settings says otherwise. */
    public static final int DEFAULT_LIMIT = 100;

    /** The range Settings may move it within. A limit of zero would be a Clear that cannot be undone. */
    public static final int MIN_LIMIT = 10, MAX_LIMIT = 1000;

    public static final String FILE_NAME = "statement-history.tsv";

    /**
     * The format's own version, written as each line's first field.
     *
     * <p><b>A positional record that gains a field must be able to say so.</b> Version 1 had no arm,
     * so a v1 line read by a v2 parser would take its STATEMENT as the arm and its first parameter as
     * the statement -- and this row has a Run button on it. A silently different statement offered as
     * a repeat is the worst failure this file could have, so a line that does not open with the
     * version this class writes is not parsed at all; {@link #load()} skips it as damage.
     */
    private static final String VERSION = "2";

    private static final Set<PosixFilePermission> OWNER_ONLY = PosixFilePermissions.fromString("rw-------");

    /**
     * One execution.
     *
     * @param whenMillis when it was run, by this machine's clock
     * @param server     the server it was sent to, as the window named it
     * @param slot       the caller's slot name, or "" when it ran as a signed-out visitor
     * @param username   who the caller was, or "" when anonymous
     * @param arm        the audience's option value the caller was reading as, or ""
     * @param statement  the statement text, exactly as it was sent
     * @param parameters what was bound to it, in order -- see the class note on why these are written
     */
    public record Entry(long whenMillis, String server, String slot, String username, String arm,
                        String statement, List<String> parameters) {

        public Entry {
            server = server == null ? "" : server;
            slot = slot == null ? "" : slot;
            username = username == null ? "" : username;
            arm = arm == null ? "" : arm;
            statement = statement == null ? "" : statement;
            parameters = parameters == null ? List.of() : List.copyOf(parameters);
        }

        /** Who to show against the row: the username when there is one, else that nobody was signed in. */
        public String who() {
            if (!username.isEmpty())
                return slot.isEmpty() ? username : slot + " · " + username;
            return slot.isEmpty() ? "anonymous" : slot;
        }

        /** Which kind of server this ran against, for a row that has to say so. */
        /**
         * Whether that row is THE SAME ASK as this one, and so only an older timestamp of it.
         *
         * <p>Same statement, same values, same caller, same arm, same server. Iterating on a query --
         * run, fix a name, run again -- is what fills this list, and twenty rows of one statement bury
         * the twenty different ones underneath them.
         *
         * <p><b>The caller and the arm are part of the ask, not decoration.</b> This window exists to
         * show that one statement answers differently depending on who sends it, so the same text run
         * as the member and as the back office are two findings, not a repeat -- and the second must
         * not silently delete the first. Only the time differs between rows this collapses.
         */
        public boolean isSameAsk(Entry other) {
            return other != null
                && statement.equals(other.statement())
                && parameters.equals(other.parameters())
                && slot.equals(other.slot())
                && username.equals(other.username())
                && arm.equals(other.arm())
                && server.equals(other.server());
        }

        /**
         * This row as a TEMPLATE: the statement and the server it came from, and nothing else.
         *
         * <p>What the Favourites keep. The values go because a statement kept for months with
         * somebody's id and email bound to it is personal data held indefinitely for the sake of a
         * convenience -- and the shape is the part worth keeping anyway, since the row you want next
         * week is this question about a different person.
         *
         * <p><b>The caller goes with them.</b> Partly because a username here is an email address, so
         * keeping it would leave the file holding personal data after the values were taken out of it
         * for exactly that reason. Partly because it would not work: a template pinned to the session
         * that first ran it is unusable the moment that session lapses, and "run this as whoever I am
         * now" is what a template means.
         *
         * <p>The time stays. It says how old a kept probe is, which is worth knowing about a question
         * you are asking the database again.
         */
        public Entry asTemplate() {
            return new Entry(whenMillis, server, "", "", "", statement, List.of());
        }

        /**
         * The same identity {@link #isSameAsk} compares, as one string.
         *
         * <p>For callers that must ask "is this row in that list" about many rows at once, where a
         * pairwise walk is the wrong shape. <b>It must agree with {@link #isSameAsk}</b>, which is why
         * it lives against it: two notions of "the same question" that drift apart would show a star
         * on a row the other list does not hold.
         */
        public String askKey() {
            return String.join("\u0000", statement, String.join("\u0001", parameters),
                               slot, username, arm, server);
        }

        public ServerEnvironment environment() {
            return ServerEnvironment.of(server);
        }
    }

    private final Path file;

    public StatementHistory(Path confDirectory) {
        this(confDirectory, FILE_NAME);
    }

    /**
     * The same store under another name, for the window's second list.
     *
     * <p>The Favourites are the same rows in the same format with the same handling: owner-only at
     * creation, published atomically, versioned, forgettable one at a time and clearable whole. A
     * second implementation of a file holding people's ids and emails would be a second chance to get
     * any of that wrong, and the two would drift. What differs is the POLICY around them, which lives
     * in the window: the history forgets by itself at a cap and the favourites are kept until somebody
     * says otherwise -- which is the whole point of them, and also why they are a deliberate decision
     * about retention rather than a free feature.
     */
    public StatementHistory(Path confDirectory, String fileName) {
        this.file = confDirectory.resolve(fileName);
    }

    public Path file() {
        return file;
    }

    /** Newest first, which is the order it is written in and the order anybody reads it in. */
    public List<Entry> load() {
        List<Entry> entries = new ArrayList<>();
        try {
            if (!Files.exists(file))
                return entries;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                Entry entry = parse(line);
                // A malformed line is SKIPPED rather than thrown on. One bad row must not cost the
                // other ninety-nine, and this file is edited by nothing but this class -- so a line
                // that will not parse is damage, and damage is exactly when the rest matters most.
                if (entry != null)
                    entries.add(entry);
            }
        } catch (IOException e) {
            return entries;
        }
        return entries;
    }

    /** Puts one at the front and drops whatever falls past the limit. */
    public void record(Entry entry, int limit) {
        if (entry == null || entry.statement().isBlank())
            return;
        List<Entry> entries = load();
        entries.removeIf(entry::isSameAsk);
        entries.add(0, entry);
        save(entries, limit);
    }

    /**
     * Drops one particular row, and says whether it was there.
     *
     * <p><b>By identity, never by position.</b> The first version took the list index from the panel
     * and removed whatever now sat at it, having re-read the file in between -- so a second window of
     * this tool running two statements shifted every index, and the bin button deleted an unrelated
     * row while the one the operator meant to erase stayed on disk. For values somebody is deleting
     * ON PURPOSE, a deletion path that can quietly miss is worse than none, because it reports
     * success.
     *
     * @return whether a row matched and was removed
     */
    public boolean forget(Entry entry) {
        if (entry == null)
            return false;
        List<Entry> entries = load();
        for (int i = 0; i < entries.size(); i++) {
            Entry candidate = entries.get(i);
            if (candidate.whenMillis() == entry.whenMillis()
                && candidate.statement().equals(entry.statement())
                && candidate.parameters().equals(entry.parameters())) {
                entries.remove(i);
                save(entries, MAX_LIMIT);
                return true;
            }
        }
        return false;
    }

    /**
     * Drops whatever is past the limit, without adding anything.
     *
     * <p>For the moment the limit is LOWERED. Waiting until the next run to apply it would leave the
     * rows somebody has just asked to stop keeping sitting on disk until they happen to run something
     * -- and those rows are the values bound to questions about real people, which is the only reason
     * anybody lowers this.
     */
    public void trim(int limit) {
        List<Entry> entries = load();
        if (entries.size() > clamp(limit))
            save(entries, limit);
    }

    /** Removes the file, not merely its contents: an empty file still says a history was kept here. */
    public void clear() {
        try {
            Files.deleteIfExists(file);
            // AND ANY HALF-WRITTEN COPY. A crash between createFile and the move leaves a
            // statement-history.tsv.writing.<pid> holding the same names and values, and a Clear that
            // left it behind would report that the data was gone while a copy of it sat in the same
            // folder. It is owner-only, which is not the same as deleted.
            try (var siblings = Files.list(file.getParent())) {
                String mine = file.getFileName().toString() + ".writing.";
                for (Path orphan : siblings
                        .filter(p -> p.getFileName().toString().startsWith(mine))
                        .toList())
                    Files.deleteIfExists(orphan);
            }
        } catch (IOException ignored) {
            // Nothing useful to do, and nothing that reads this afterwards depends on it having worked:
            // load() answers from what is on disk either way.
        }
    }

    /** How many are kept, clamped -- a value out of range is a mistake, not an instruction. */
    public static int clamp(int limit) {
        return Math.max(MIN_LIMIT, Math.min(MAX_LIMIT, limit));
    }

    private void save(List<Entry> entries, int limit) {
        List<String> lines = new ArrayList<>();
        for (Entry entry : entries.subList(0, Math.min(entries.size(), clamp(limit))))
            lines.add(format(entry));
        try {
            Files.createDirectories(file.getParent());
            // THIS FILE'S NAME, not the class's default. Two stores now share this code, and a
            // pending file named after the constant would have both of them writing one temp file and
            // then ATOMIC_MOVEing it over different destinations -- the favourites publishing the
            // history's half-written rows, or the reverse, with no error anywhere.
            Path pending = file.resolveSibling(
                file.getFileName() + ".writing." + ProcessHandle.current().pid());
            Files.deleteIfExists(pending);
            // OWNER-ONLY AT CREATION, not afterwards. Files.write then chmod leaves a window in which
            // the names and emails in here are readable by every account on the machine, and a window
            // is all a thing like that needs.
            try {
                Files.createFile(pending, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
            } catch (UnsupportedOperationException notPosix) {
                Files.createFile(pending);
            }
            Files.write(pending, lines, StandardCharsets.UTF_8);
            Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // A history that cannot be written is a history that is not kept. It is not worth failing
            // a query over, and the window says nothing it would then have to take back.
        }
    }

    static String format(Entry entry) {
        StringBuilder line = new StringBuilder();
        line.append(VERSION).append('\t')
            .append(entry.whenMillis()).append('\t')
            .append(escape(entry.server())).append('\t')
            .append(escape(entry.slot())).append('\t')
            .append(escape(entry.username())).append('\t')
            .append(escape(entry.arm())).append('\t')
            .append(escape(entry.statement()));
        for (String parameter : entry.parameters())
            line.append('\t').append(escape(parameter));
        return line.toString();
    }

    static Entry parse(String line) {
        if (line == null || line.isBlank())
            return null;
        // -1, so a run whose last parameter was empty keeps its arity. Without it "a\t\t" is two fields
        // and the statement would be repeated with one value fewer than it was asked with.
        String[] fields = line.split("\t", -1);
        // The version FIRST, before anything is believed. A line from another version is not a line
        // this parser can read fields out of, whatever its shape happens to be.
        if (fields.length < 7 || !VERSION.equals(fields[0]))
            return null;
        long when;
        try {
            when = Long.parseLong(fields[1]);
        } catch (NumberFormatException notATime) {
            return null;
        }
        List<String> parameters = new ArrayList<>();
        for (int i = 7; i < fields.length; i++)
            parameters.add(unescape(fields[i]));
        return new Entry(when, unescape(fields[2]), unescape(fields[3]), unescape(fields[4]),
                         unescape(fields[5]), unescape(fields[6]), parameters);
    }

    /**
     * One line per entry, so the file stays greppable and a damaged line costs one row.
     *
     * <p>The backslash goes FIRST on the way out and LAST on the way back, or a statement containing
     * a literal backslash-t would come back as a tab and the text would not be what was run.
     */
    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\t", "\\t")
                    .replace("\n", "\\n").replace("\r", "\\r");
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 >= value.length()) {
                out.append(c);
                continue;
            }
            char next = value.charAt(++i);
            switch (next) {
                case 't' -> out.append('\t');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case '\\' -> out.append('\\');
                default -> out.append('\\').append(next);
            }
        }
        return out.toString();
    }
}
