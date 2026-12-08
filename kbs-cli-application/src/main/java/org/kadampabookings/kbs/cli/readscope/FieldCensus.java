package org.kadampabookings.kbs.cli.readscope;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/**
 * What a field sweep found, per class and caller, so the next one can say what CHANGED.
 *
 * <h3>Why the exceptions and not every column</h3>
 *
 * <p>A row per column would be 1,729 lines per caller, and all but a handful would say the same thing
 * every time. The expectation is total — {@link ColumnRules} says which columns must be refused — so the
 * information is the REFUSED SET and the number asked beside it. That is about one line per class, and a
 * diff over it reads as a sentence rather than as a wall.
 *
 * <p>It is also why this file exists beside the entity census rather than inside it. The two record
 * different things and are re-recorded at different times: a census of counts, where a number moving is
 * ordinary traffic, and a census of rules, where a column moving is never ordinary.
 *
 * <h3>The census is not the verdict here</h3>
 *
 * <p>Unlike {@link SweepCensus}, where the comparison IS the verdict because nothing declares what a
 * tier must read, a field sweep judges itself against the declaration on its first run. This file adds
 * the other question: what moved since last time, including the moves that are not findings because the
 * declaration moved with them — a deny that shipped this week closes a column, as declared, and the
 * operator still wants to see it in a list.
 *
 * <h3>Staffness is recorded, because it decides the expectation</h3>
 *
 * <p>The staff-only rule is the one column rule that depends on who is asking, so a slot that was a
 * verified back office when the census was taken and a front office today is not comparable: every
 * comment column would read as having closed. Recorded per slot, in its own namespace, and a change is
 * reported as its own kind rather than as ten findings.
 *
 * @author Claude Code
 */
public final class FieldCensus {

    /** The stem of the file name — one census per host, like the entity sweep's. */
    public static final String FILE_STEM = "read-scope-fields";

    /** What the caller with no session is recorded as, spelled as {@link SweepCensus#NOBODY}. */
    public static final String NOBODY = SweepCensus.NOBODY;

    /** Where a slot's staffness is recorded. */
    public static final String STAFF_PREFIX = "staff.";

    private static final Set<PosixFilePermission> OWNER_ONLY =
        PosixFilePermissions.fromString("rw-------");

    /**
     * What one class answered one caller.
     *
     * @param asked   how many columns were asked about, refused ones included
     * @param refused the FIELD names refused, as the model spells them
     */
    public record Recorded(int asked, Set<String> refused, long recordedAtMillis) {

        public Recorded {
            refused = Set.copyOf(refused);
        }

        /** The value stored on the line, which is the number asked. */
        String value() {
            return String.valueOf(asked);
        }
    }

    /** What moved between two runs. */
    public enum Change {

        /** A column that answered before and is refused now. */
        CLOSED("closed"),

        /** A column that was refused before and answers now. */
        OPENED("opened"),

        /** A class this census had no row for. */
        NEW("new"),

        /** A class the record holds and this run did not ask about. */
        NOT_ASKED("not asked"),

        /** The caller's staffness changed, so its columns are not comparable at all. */
        STAFFNESS("caller changed kind");

        private final String label;

        Change(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        /** Whether this line is one somebody has to look at. */
        public boolean worthReporting() {
            return this == CLOSED || this == OPENED || this == STAFFNESS;
        }
    }

    /** One line of a diff. */
    public record Difference(String entity, String caller, String field, Change change) {

        public String describe() {
            String who = NOBODY.equals(caller) ? "a caller with no session" : "as " + caller;
            return switch (change) {
                case CLOSED -> entity + "." + field + " — CLOSED to " + who
                               + ": it answered when this census was taken and is refused now";
                case OPENED -> entity + "." + field + " — OPENED to " + who
                               + ": it was refused when this census was taken and answers now";
                case NEW -> entity + " — nothing recorded for " + who + " before this run";
                case NOT_ASKED -> entity + " — recorded for " + who + ", not asked this run";
                case STAFFNESS -> caller + " — signed in as a different kind of caller than when this"
                                  + " census was taken, so its columns are not compared";
            };
        }
    }

    private final Path file;

    public FieldCensus(Path directory, String hostLabel) {
        this.file = directory.resolve(fileNameFor(hostLabel));
    }

    /** The census file for one host, named as the entity sweep's is. */
    static String fileNameFor(String hostLabel) {
        if (hostLabel == null || hostLabel.isBlank() || "?".equals(hostLabel))
            return FILE_STEM + ".properties";
        return FILE_STEM + "-" + hostLabel.toLowerCase().replaceAll("[^a-z0-9.-]", "-") + ".properties";
    }

    public Path file() {
        return file;
    }

    /** The key one class's answer is recorded under. */
    public static String keyFor(String entity, String caller) {
        return FieldSweep.NAME_PREFIX + entity + "|" + (caller == null ? NOBODY : caller);
    }

    /** The class a key names, or null when the key is not one of ours. */
    public static String entityOf(String key) {
        if (key == null || !key.startsWith(FieldSweep.NAME_PREFIX))
            return null;
        int bar = key.lastIndexOf('|');
        return bar < 0 ? null : key.substring(FieldSweep.NAME_PREFIX.length(), bar);
    }

    /** The caller a key names, or null when the key is not one of ours. */
    public static String callerOf(String key) {
        if (key == null || !key.startsWith(FieldSweep.NAME_PREFIX))
            return null;
        int bar = key.lastIndexOf('|');
        return bar < 0 ? null : key.substring(bar + 1);
    }

    /** What the file holds, by key — empty when there is no file, never an exception for that. */
    public Map<String, Recorded> load() throws IOException {
        Map<String, Recorded> recorded = new LinkedHashMap<>();
        refuseSymbolicLink();
        if (!Files.exists(file))
            return recorded;
        Properties properties = read();
        for (String name : new TreeSet<>(properties.stringPropertyNames())) {
            if (name.endsWith(".at") || name.endsWith(".shut") || name.startsWith(STAFF_PREFIX))
                continue;
            if (!name.startsWith(FieldSweep.NAME_PREFIX))
                continue;
            int asked;
            try {
                asked = Integer.parseInt(properties.getProperty(name, "").strip());
            } catch (NumberFormatException notACount) {
                // Left out rather than guessed at, as the entity census does: it becomes NEW on the
                // next diff, which is true of a line nobody can read.
                continue;
            }
            recorded.put(name, new Recorded(asked, split(properties.getProperty(name + ".shut", "")),
                                            parseLong(properties.getProperty(name + ".at", "0"))));
        }
        return recorded;
    }

    /** Which slots were a verified back office when this census was taken. */
    public Map<String, Boolean> staffnessOf() throws IOException {
        Map<String, Boolean> staff = new LinkedHashMap<>();
        refuseSymbolicLink();
        if (!Files.exists(file))
            return staff;
        Properties properties = read();
        for (String name : new TreeSet<>(properties.stringPropertyNames()))
            if (name.startsWith(STAFF_PREFIX))
                staff.put(name.substring(STAFF_PREFIX.length()),
                          Boolean.parseBoolean(properties.getProperty(name, "false").strip()));
        return staff;
    }

    /**
     * Writes this run's answers over whatever was recorded before, keeping the rest.
     *
     * <p>Merged rather than replaced, for the reason the entity census gives: a run narrowed to one
     * caller must not silently forget the others. A class the model no longer holds is dropped, and
     * named in the return so a front end can say so rather than leaving a line nothing will answer again.
     */
    public List<String> record(Map<String, Recorded> answers, Set<String> entitiesStillInModel,
                               Map<String, Boolean> staffness) throws IOException {
        refuseSymbolicLink();
        Files.createDirectories(file.getParent());
        if (!Files.exists(file))
            try {
                Files.createFile(file, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
            } catch (UnsupportedOperationException notPosix) {
                Files.createFile(file);
            }
        Properties properties = new Properties();
        List<String> forgotten = new ArrayList<>();
        load().forEach((key, was) -> {
            if (entitiesStillInModel != null && !answers.containsKey(key)) {
                String entity = entityOf(key);
                if (entity != null && !entitiesStillInModel.contains(entity)) {
                    forgotten.add(key);
                    return;
                }
            }
            put(properties, key, was);
        });
        answers.forEach((key, now) -> put(properties, key, now));
        staffnessOf().forEach((slot, was) ->
            properties.setProperty(STAFF_PREFIX + slot, String.valueOf(was)));
        if (staffness != null)
            staffness.forEach((slot, now) ->
                properties.setProperty(STAFF_PREFIX + slot, String.valueOf(now)));
        // Written beside and moved onto, never truncated in place: a store() that failed part way would
        // leave a SHORT census that still parses, and a census missing lines reads as a column that was
        // never asked rather than as a file that was half written.
        Path pending = file.resolveSibling(
            file.getFileName() + ".writing." + ProcessHandle.current().pid());
        Files.deleteIfExists(pending);
        Files.createFile(pending, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
        try (var out = Files.newOutputStream(pending)) {
            properties.store(out, "Which columns each caller was refused, per class, on this server."
                                  + " Column names and counts only - no rows, nothing about any person.");
        }
        try {
            Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE,
                       StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING);
        }
        PosixFileAttributeView view = Files.getFileAttributeView(file, PosixFileAttributeView.class);
        if (view != null)
            view.setPermissions(OWNER_ONLY);
        return List.copyOf(forgotten);
    }

    private static void put(Properties properties, String key, Recorded recorded) {
        properties.setProperty(key, recorded.value());
        properties.setProperty(key + ".at", String.valueOf(recorded.recordedAtMillis()));
        // REMOVED when there is nothing to write, and that is not tidiness. record() puts the OLD row
        // first and this run's over it, so a key left alone keeps the old value: a class that refused
        // three columns last time and refuses none now would keep those three for ever, and every
        // later run would report them OPENED again and --record would never be able to clear them.
        if (recorded.refused().isEmpty())
            properties.remove(key + ".shut");
        else
            properties.setProperty(key + ".shut", String.join(",", new TreeSet<>(recorded.refused())));
    }

    /**
     * How this run differs from the record, column by column.
     *
     * <p>A caller whose staffness changed produces ONE line and none of its columns: the staff-only rule
     * is what decides ten of them, so comparing across the change would report ten findings about one
     * fact, and the one fact is the one worth knowing.
     */
    public static List<Difference> diff(Map<String, Recorded> recorded, Map<String, Recorded> current,
                                        Map<String, Boolean> staffWas, Map<String, Boolean> staffNow) {
        Map<String, Recorded> was = recorded == null ? Map.of() : recorded;
        Map<String, Recorded> now = current == null ? Map.of() : current;
        List<Difference> differences = new ArrayList<>();
        Set<String> changedKind = new LinkedHashSet<>();
        if (staffWas != null && staffNow != null)
            staffNow.forEach((slot, nowStaff) -> {
                Boolean before = staffWas.get(slot);
                if (before != null && !before.equals(nowStaff)) {
                    changedKind.add(slot);
                    differences.add(new Difference(null, slot, null, Change.STAFFNESS));
                }
            });
        Set<String> keys = new LinkedHashSet<>(now.keySet());
        keys.addAll(was.keySet());
        for (String key : keys) {
            String entity = entityOf(key);
            String caller = callerOf(key);
            if (entity == null || changedKind.contains(caller))
                continue;
            Recorded before = was.get(key);
            Recorded after = now.get(key);
            if (after == null) {
                differences.add(new Difference(entity, caller, null, Change.NOT_ASKED));
                continue;
            }
            if (before == null) {
                differences.add(new Difference(entity, caller, null, Change.NEW));
                continue;
            }
            for (String field : new TreeSet<>(after.refused()))
                if (!before.refused().contains(field))
                    differences.add(new Difference(entity, caller, field, Change.CLOSED));
            for (String field : new TreeSet<>(before.refused()))
                if (!after.refused().contains(field))
                    differences.add(new Difference(entity, caller, field, Change.OPENED));
        }
        return differences;
    }

    private static Set<String> split(String value) {
        Set<String> names = new LinkedHashSet<>();
        for (String part : value.split(","))
            if (!part.isBlank())
                names.add(part.strip());
        return names;
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value.strip());
        } catch (NumberFormatException notATime) {
            return 0;
        }
    }

    private Properties read() throws IOException {
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        }
        return properties;
    }

    /** The same refusal the entity census makes about its own file, and for the same reason. */
    private void refuseSymbolicLink() throws IOException {
        if (Files.isSymbolicLink(file))
            throw new IOException("Refusing to use " + file + ": it is a symbolic link. Remove the link;"
                                  + " the tool creates the file itself.");
    }
}
