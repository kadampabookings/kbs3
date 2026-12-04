package org.kadampabookings.kbs.cli.readscope;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * What every domain class is DECLARED to be readable by, so a sweep can say which roots are wrong rather
 * than only which ones moved.
 *
 * <h3>Why a declaration, when the sweep already has a census</h3>
 *
 * <p>The census answers "what moved since last time". That is the right question for a regression and the
 * wrong one for a standing fault: a root that was open in November and is open in December reads as
 * {@code UNCHANGED}, so the instrument goes quiet on exactly the 81 roots that are open and should not be.
 * A declaration supplies the term neither the census nor the production log holds — what SHOULD be
 * readable — and the join of the two is the finding.
 *
 * <h3>What this class refuses to do, and why that is the point</h3>
 *
 * <p><b>It carries no invariant and fails no run.</b> {@code EntitySweep}'s probes assert nothing on
 * purpose: {@code Event}, {@code Organization} and {@code Site} answer a caller with no session because
 * the public booking pages read them, and asserting the model shut would assert working pages shut — the
 * mistake already recorded against {@code documents-without-session} and {@code attendances-without-session}.
 * Turning 81 standing violations into 81 failing assertions would make the tool permanently red, which is
 * the same mistake wearing a different hat: a control that shouts about known state has no signal left for
 * new state. So a violation is REPORTED, in a column, and the exit code is not its business.
 *
 * <p><b>It judges the signed-out answer only.</b> A caller slot is a label the operator typed:
 * {@code --as fo} does not prove the session behind it is a front-office member, and the server cannot
 * tell the two apart either — the front office and the back office both sign in as
 * {@code ModalityUserPrincipal}, so {@code ClientReadInventory}'s caller kind cannot separate them. The one
 * caller whose kind is established by construction is the one with no session at all. Judging a named slot
 * against {@code bo} would be asserting something nobody can observe.
 *
 * <h3>The one thing worth refusing on</h3>
 *
 * <p>A class in the model with no row here. That is not a judgement about whether something should be open
 * — it is "nobody has said", which is unambiguous and is how {@code Food} and {@code FoodGroup} sat in the
 * model for months after the last reader of them went away. It is the rule the staging anonymiser already
 * enforces on columns: an unclassified one makes the next refresh refuse to start.
 *
 * <h3>Loading</h3>
 *
 * <p>The declaration ships as a resource beside this class, so there is no path to pass and no working
 * directory to depend on: it is present or the build is broken. That is deliberate. A filesystem default
 * that might not exist would let a sweep skip the join and report a clean run — the failure shape this
 * project has already paid for in {@code DeviceLoginApprovalUrlCheck} and {@code AnonymousQueryCheck}, and
 * the reason {@link EntitySweep#probes} refuses an empty model rather than sweeping nothing. Parsing is
 * separated from loading so the checks can exercise every refusal without a built tree.
 *
 * <p><b>Where the resource comes from, which is two places.</b> Probing the missing-resource refusal found
 * this and it is worth writing down: the declaration resolves from {@code target/classes} AND from the
 * installed {@code kbs-cli-application} jar, because the executable depends on this module and
 * {@code dependency:build-classpath} puts that jar on the path. {@code target/classes} comes first, so a
 * fresh {@code mvn compile} wins — but with it absent, a STALE JAR answers silently, which is the same
 * trap this tool already documents for its classes ("one alone resolves the other from a stale installed
 * jar"). Editing the declaration and running without recompiling reads the old one, says nothing about it,
 * and looks exactly like a run that found nothing. {@code --declared} is the way out of that while
 * classifying.
 *
 * @author Claude Code
 */
public final class VisibilityDeclaration {

    /** The resource beside this class. Not a path: a classpath name, resolved against this package. */
    public static final String RESOURCE_NAME = "domain-class-visibility.tsv";

    /**
     * Who a class is declared readable by.
     *
     * <p>Ordered widest-first, because the only ordering question this vocabulary has to answer is whether
     * a caller with no session is inside the audience, and {@link #PUBLIC} is the only value for which it is.
     */
    public enum Audience {
        /** A caller with no session may read it. */
        PUBLIC,
        /** A guest — the cart-keyed principal. */
        GUEST,
        /** A signed-in front-office member. */
        FRONT_OFFICE,
        /** The back office only. */
        BACK_OFFICE,
        /** Platform super administrators only. */
        SUPER,
        /** No client at all; the server reads it on a caller's behalf. */
        SERVER,
        /** Nothing in KBS3 reads it. */
        NONE,
        /** Governed by its own read rule — a scope, the deny list. The note names it; this file does not judge it. */
        REVIEWED;

        static Audience parse(String token, int line) {
            return switch (token) {
                case "public" -> PUBLIC;
                case "g" -> GUEST;
                case "fo" -> FRONT_OFFICE;
                case "bo" -> BACK_OFFICE;
                case "super" -> SUPER;
                case "server" -> SERVER;
                case "none" -> NONE;
                case "reviewed" -> REVIEWED;
                default -> throw new IllegalArgumentException(
                    "line " + line + ": '" + token + "' is not a read audience. One of:"
                    + " public, g, fo, bo, super, server, none, reviewed");
            };
        }
    }

    /**
     * Whether a read of this class has to be tied to something.
     *
     * <p>Carried because it is NOT derivable and nothing else records it: that
     * {@code VolunteeringDateProposal} is readable only by {@code actionToken} is a fact about a page, and
     * the same distinction {@code NoPrincipalReadPolicy.BOUNDED_ONLY_ROOTS} already makes for
     * {@code Document}. Nothing judges it yet — the sweep's probes are unbounded counts, so a bounded root
     * answering one is itself the question — but it is validated, because a column nobody checks is a
     * column that quietly stops being true.
     */
    public enum Bounded {
        /** Reads need not be bound to anything. */
        NO,
        /** Reads must bind to the caller or to a key. */
        YES,
        /** Reads bind on a single-use token. */
        TOKEN;

        static Bounded parse(String token, int line) {
            return switch (token) {
                case "-" -> NO;
                case "yes" -> YES;
                case "token" -> TOKEN;
                default -> throw new IllegalArgumentException(
                    "line " + line + ": '" + token + "' is not a bounded value. One of: -, yes, token");
            };
        }
    }

    /** What the join says about one root, given what it answered to a caller with no session. */
    public enum Verdict {
        /** Declared public, and it answered. Nothing to see. */
        ALLOWED,
        /** Declared narrower than public, and it answered a caller with no session anyway. */
        VIOLATES,
        /** Declared narrower than public, and the server refused it. The control is doing its job. */
        CLOSED,
        /**
         * Declared PUBLIC, and the server refused it anyway — which is not good news.
         *
         * <p>This used to fold into {@link #CLOSED} and print as "declared narrower and refused", so a
         * public booking page losing its read reported as the control working. The two are opposite
         * findings: CLOSED is a root that should be shut and is, this is a root that should answer and
         * does not. `Event`, `Organization` and `Site` are the ones that would show up here, and the
         * public booking pages stop working when they do.
         */
        REFUSED_THOUGH_PUBLIC,
        /** Declared {@code reviewed}: its own rule governs, and this file does not second-guess it. */
        NOT_JUDGED,
        /** No row in the declaration. The one case worth refusing on. */
        UNDECLARED
    }

    /**
     * One row. Everything in it is a judgement somebody made; nothing in it is derivable.
     *
     * <p>There was a {@code write} column here, filled from
     * {@code FrontOfficeTablesWritePolicy.FRONT_OFFICE_ENTITIES}. It is gone, and the reason is worth
     * keeping: that whitelist is enforcing, it lives in another repository, and a copy of it here would
     * have drifted from it silently — the same trap as the PII classification carrying something a machine
     * could derive. The report reads the policy source instead. This file holds only what a person decided.
     */
    public record Entry(String className, Audience read, Bounded bounded, String note) {}

    private final Map<String, Entry> byClassName;

    private VisibilityDeclaration(Map<String, Entry> byClassName) {
        this.byClassName = byClassName;
    }

    // ---------------------------------------------------------------- loading

    /**
     * The declaration that ships with this module.
     *
     * @throws IllegalStateException if the resource is missing or unreadable — never an empty declaration,
     *                               which would silently turn every root into {@link Verdict#UNDECLARED}
     *                               and every run into a clean one.
     */
    public static VisibilityDeclaration bundled() {
        InputStream in = VisibilityDeclaration.class.getResourceAsStream(RESOURCE_NAME);
        if (in == null)
            throw new IllegalStateException(
                "The visibility declaration is missing from this build: no resource '" + RESOURCE_NAME
                + "' beside " + VisibilityDeclaration.class.getName() + ". It is packaged with the module,"
                + " so this is a broken build rather than a missing file -- recompile"
                + " kbs3/kbs-cli-application rather than looking for it on disk.");
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return parse(reader);
        } catch (IOException cannotRead) {
            throw new IllegalStateException("The visibility declaration could not be read: "
                                            + cannotRead.getMessage(), cannotRead);
        }
    }

    /**
     * Parses one, from anywhere. Separated from {@link #bundled()} so every refusal below can be probed
     * without a built tree, and so {@code --declared} can hand this a working copy while somebody is in the
     * middle of classifying.
     *
     * @throws IllegalArgumentException on a malformed row, an unknown audience, a duplicate class, or a
     *                                  declaration with no rows at all
     */
    public static VisibilityDeclaration parse(Reader source) throws IOException {
        Map<String, Entry> entries = new LinkedHashMap<>();
        BufferedReader reader = source instanceof BufferedReader buffered
                                ? buffered : new BufferedReader(source);
        String line;
        int lineNumber = 0;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            if (line.isBlank() || line.startsWith("#"))
                continue;
            String[] columns = line.split("\t", -1);
            if (columns[0].equals("class")) // the header row, named rather than counted
                continue;
            if (columns.length < 3)
                throw new IllegalArgumentException(
                    "line " + lineNumber + ": a row needs class, read and bounded, tab separated;"
                    + " found " + columns.length + " column(s)");
            String className = columns[0].trim();
            if (className.isEmpty())
                throw new IllegalArgumentException("line " + lineNumber + ": no class name");
            // EVERY column is validated, which is the rule a `write` column broke by being carried and
            // never checked: it accepted anything, including a typo, in a file whose whole value is being
            // trustworthy. A column that is in this file is a column the check guards.
            Entry entry = new Entry(className, Audience.parse(columns[1].trim(), lineNumber),
                                    Bounded.parse(columns[2].trim(), lineNumber),
                                    columns.length > 3 ? columns[3].trim() : "");
            if (entries.putIfAbsent(className, entry) != null)
                throw new IllegalArgumentException(
                    "line " + lineNumber + ": " + className + " is declared twice. One row per class, so"
                    + " that a reader never has to decide which of two answers was meant.");
        }
        if (entries.isEmpty())
            throw new IllegalArgumentException(
                "the declaration has no rows. An empty one would report every root as UNDECLARED and every"
                + " sweep as finding nothing, so it is refused rather than used.");
        return new VisibilityDeclaration(entries);
    }

    // ---------------------------------------------------------------- asking

    /** The row for one class, or null when the declaration says nothing about it. */
    public Entry entryFor(String className) {
        return className == null ? null : byClassName.get(className);
    }

    /** Every class this declaration covers, in file order. */
    public Set<String> declaredClasses() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(byClassName.keySet()));
    }

    /** How many rows it carries. */
    public int size() {
        return byClassName.size();
    }

    /**
     * Classes the model holds that this declaration does not, in the order given — the one finding worth
     * refusing on. Returns empty when every one is covered.
     */
    public Set<String> undeclared(Iterable<String> modelClasses) {
        Set<String> missing = new LinkedHashSet<>();
        for (String className : modelClasses)
            if (!byClassName.containsKey(className))
                missing.add(className);
        return missing;
    }

    /**
     * Rows that name a class the model no longer holds — the {@code Food} and {@code FoodGroup} case, which
     * is a stale row rather than an open root, so it is reported and never refused on.
     */
    public Set<String> stale(Set<String> modelClasses) {
        Set<String> gone = new LinkedHashSet<>();
        for (String className : byClassName.keySet())
            if (!modelClasses.contains(className))
                gone.add(className);
        return gone;
    }

    /**
     * What to say about one root, given whether the signed-out probe was answered or refused.
     *
     * <p>Only the signed-out answer is judged, for the reason in the class javadoc: a named caller slot is
     * a label the operator typed, and no audience can be established from it.
     *
     * @param answered true when the root answered a caller with no session, whatever the count — a count of
     *                 zero is still an answer, and on staging it usually means the anonymiser emptied the
     *                 table rather than that the root is closed
     */
    public Verdict verdictFor(String className, boolean answered) {
        Entry entry = entryFor(className);
        if (entry == null)
            return Verdict.UNDECLARED;
        if (entry.read() == Audience.REVIEWED)
            return Verdict.NOT_JUDGED;
        if (!answered)
            // A refusal is only good news for a root that was NOT meant to answer. Declared public and
            // refused is the opposite finding, and folding the two lost it.
            return entry.read() == Audience.PUBLIC ? Verdict.REFUSED_THOUGH_PUBLIC : Verdict.CLOSED;
        return entry.read() == Audience.PUBLIC ? Verdict.ALLOWED : Verdict.VIOLATES;
    }
}
