package org.kadampabookings.kbs.cli.readscope;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import one.modality.base.shared.services.domainmodel.DomainClassVisibility;

/**
 * What every domain class is DECLARED to be readable by, so a sweep can say which roots are wrong rather
 * than only which ones moved.
 *
 * <h3>Why a declaration, when the sweep already has a census</h3>
 *
 * <p>The census answers "what moved since last time". That is the right question for a regression and the
 * wrong one for a standing fault: a root that was open in November and is open in December reads as
 * {@code UNCHANGED}, so the instrument goes quiet on exactly the 82 roots that are open and should not be.
 * A declaration supplies the term neither the census nor the production log holds — what SHOULD be
 * readable — and the join of the two is the finding.
 *
 * <h3>What this class refuses to do, and why that is the point</h3>
 *
 * <p><b>It carries no invariant and fails no run.</b> {@code EntitySweep}'s probes assert nothing on
 * purpose: {@code Event}, {@code Organization} and {@code Site} answer a caller with no session because
 * the public booking pages read them, and asserting the model shut would assert working pages shut — the
 * mistake already recorded against {@code documents-without-session} and {@code attendances-without-session}.
 * Turning 82 standing violations into 82 failing assertions would make the tool permanently red, which is
 * the same mistake wearing a different hat: a control that shouts about known state has no signal left for
 * new state. So a violation is REPORTED, in a column, and the exit code is not its business.
 *
 * <p><b>No verdict here depends on WHICH client asked.</b> A caller slot is a label the operator typed:
 * {@code --as super} does not prove the session behind it belongs to a platform administrator, and
 * {@code ClientReadInventory}'s caller kind cannot separate a front office from a back office either —
 * both sign in as {@code ModalityUserPrincipal}. A verdict resting on the slot would be asserting
 * something nobody here can observe, so there is none.
 *
 * <p><b>What that leaves is the tier where it does not matter.</b> {@code none} and {@code server} say NO
 * CLIENT may read the root, so a signed-in caller being answered is the same finding whichever caller it
 * was — {@link #clientVerdictFor} judges those and nothing else, and names the slot as evidence rather
 * than as a premise. The measurements for the wider tiers have been in the census since the first sweep
 * and were never judged; {@link Audience} says what each of them would still take, and which takes
 * nothing but a decision.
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

    /**
     * The declaration's file name, for messages only — this class no longer opens it.
     *
     * <p>It used to be a classpath name resolved against this package, because the file shipped beside this
     * class. It now lives in {@code modality-base-shared-domainmodel}, next to the model snapshot, and
     * {@link DomainClassVisibility} is the one thing that opens it: the SERVER enforces the {@code public}
     * tier from the same rows, and {@code kbs3} depends on {@code modality-fork} rather than the reverse,
     * so the file had to move to be readable from both sides. Keeping a second copy here was the
     * alternative, and the file's own header records why that is not done.
     */
    public static final String RESOURCE_NAME = "domain-class-visibility.tsv";

    /**
     * Who a class is declared readable by.
     *
     * <h3>The order is a lattice, and it is load-bearing</h3>
     *
     * <p>Declared widest-first: {@code public} ⊂ {@code g} ⊂ {@code fo} ⊂ {@code bo} ⊂
     * {@code super} ⊂ {@code server}. A root the front office may read, the back office may read; a
     * root refused to the back office is refused to the front office. {@link #NONE} and {@link #REVIEWED}
     * sit outside it — {@code none} is "nothing reads it", and {@code reviewed} is a root governed by a
     * rule this file does not restate.
     *
     * <p><b>The chain holds for ANSWERABILITY and not for rows.</b> A member reads their own booking at a
     * centre whose staff cannot read it, so {@code bo ⊇ fo} is false of row sets and true of "did the
     * server answer at all". Only the second is ever a verdict here, which is what makes the chain safe to
     * use: every judgement below is about a refusal, never about a count.
     *
     * <h3>Which tiers {@link #clientVerdictFor} judges, and on what</h3>
     *
     * <ul>
     *   <li><b>{@code none} and {@code server}</b> — judged with or without an arm. They say NO CLIENT
     *       may read the root, so the existence of a session is the whole premise: the finding is the
     *       same whether the client was the front office, the back office or a platform
     *       administrator.</li>
     *   <li><b>{@code public}, {@code g}, {@code fo}, {@code bo}</b> — judged whenever the caller's ARM
     *       is known, which is what {@link Arm} is for. The arm is not a slot name: {@code
     *       CallerSession.confirmAudience} reads it back off the token the server minted and aborts the
     *       run when it is not the one the plan assumed, so a recorded arm has been proved. Against the
     *       chain above, a declared tier at or below the arm means the caller is INSIDE the audience, so
     *       a refusal is the finding; above it means the caller is outside, so an answer is.</li>
     *   <li><b>{@code super}</b> — judged for a front-office arm (which is below it, so an answer is a
     *       violation) and NOT judged for a back-office one. That is the single undecidable cell in the
     *       table: the confirmed audience is front office or back office, and whether a given back-office
     *       session is also a platform administrator is not in the token. A verdict there would be
     *       asserting a slot name back at whoever typed it.</li>
     *   <li><b>{@code reviewed}</b> — never judged here by anything; its own rule governs and the note
     *       names it.</li>
     * </ul>
     *
     * <p><b>Without an arm, only the first bullet applies.</b> A census recorded before the arm was
     * written into it carries none, and every reader then judges exactly the tier it judged before —
     * narrower, never wrong.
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
     * The arm a signed-in caller's session was CONFIRMED to be, and the widest declared tier it is
     * therefore known to be inside.
     *
     * <h3>Two values, because the server mints two</h3>
     *
     * <p>{@code dev.webfx.stack.db.query.cli.Audience} has exactly {@code fo} and {@code bo} — they are
     * the codes the server signs into the token's {@code $aud} claim. This enum is the same vocabulary
     * seen from the judging side, deliberately re-declared rather than depended on: a declaration file is
     * not a client of the session layer, and {@code VisibilityDeclarationCheck} pins the two codes.
     *
     * <p><b>A back-office arm reaches {@code bo} and stops there.</b> It may belong to a platform super
     * administrator and it may not, and nothing in the token says which — which is why {@code super} is
     * the one tier a back-office caller is not judged on. Reading it as {@link Audience#SUPER} here would
     * turn every super-declared root into a verdict about a guess.
     */
    public enum Arm {
        /**
         * A guest: the cart-keyed principal, signed in through a booking's cart link. Its token is signed
         * {@code fo} like a member's, so the token alone cannot tell the two apart — {@link #codeForSession}
         * does, from how the session was obtained. Judged as a member, every {@code fo} class the guest tier
         * correctly refuses read as a finding on every run.
         */
        GUEST("g", Audience.GUEST, "guest"),
        /** A signed-in front-office member. */
        FRONT_OFFICE("fo", Audience.FRONT_OFFICE, "front-office member"),
        /** A back-office session, super administrator or not. */
        BACK_OFFICE("bo", Audience.BACK_OFFICE, "back-office");

        private final String code;
        private final Audience reaches;
        private final String label;

        Arm(String code, Audience reaches, String label) {
            this.code = code;
            this.reaches = reaches;
            this.label = label;
        }

        /** The code the server signs into a token and the census records. */
        public String code() {
            return code;
        }

        /**
         * What to call this arm in a sentence: "a guest caller", "a back-office caller".
         *
         * <p>Never the audience. A GUEST holds a front-office token, so describing it by its audience
         * puts one word on two different things -- which is how a guest came to be judged as a member
         * on the write side as well as the read side. Shared with the window for the reason
         * {@link #codeForSession} is shared: the two must not disagree about who a slot is.
         */
        public String label() {
            return label;
        }

        /** The widest declared tier this arm is KNOWN to be inside. */
        public Audience reaches() {
            return reaches;
        }

        /**
         * The username a guest session is cached under. Written by the cart sign-in path itself
         * ({@code KbsCli.guestLogin}, {@code GUEST_CALLER}), never typed by the operator, and never an
         * account's: an account's username is an e-mail address.
         */
        public static final String GUEST_USERNAME = "guest";

        /**
         * The arm code to judge and record a cached session by: its token's code, except that a
         * front-office session obtained through a cart link is a GUEST. One rule for the terminal sweep and
         * the window, so the two cannot disagree about who a slot is.
         *
         * @param tokenCode the code the server signed into the token ({@code fo}/{@code bo})
         * @param username  the cache entry's username
         */
        public static String codeForSession(String tokenCode, String username) {
            return FRONT_OFFICE.code.equals(tokenCode) && GUEST_USERNAME.equals(username) ? GUEST.code : tokenCode;
        }

        /** The arm this code names, or null when it names none — an unrecorded arm included. */
        public static Arm ofCode(String code) {
            if (code != null)
                for (Arm arm : values())
                    if (arm.code.equals(code.strip()))
                        return arm;
            return null;
        }
    }

    /**
     * Whether a read of this class has to be tied to something.
     *
     * <p>Carried because it is NOT derivable and nothing else records it: that
     * {@code VolunteeringDateProposal} is readable only by {@code actionToken} is a fact about a page, and
     * the same distinction {@code NoPrincipalReadPolicy.BOUNDED_ONLY_ROOTS} already makes for
     * {@code Document}. {@link #TOKEN} is judged since 2026-12-07 (see {@link #verdictFor}): the sweep's
     * probes are unbounded counts, so a token-bound root must REFUSE one to every caller but the back
     * office, which TokenBoundReadPolicy exempts. {@link #YES} is validated and not judged, because a
     * column nobody checks is a column that quietly stops being true.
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
     * What the join says about one root, given whether a SIGNED-IN client could read it.
     *
     * <p>Separate from {@link Verdict} because it answers a different question on a different warrant.
     * {@code Verdict} judges the one caller whose kind is established by construction — the one with no
     * session at all. This judges callers whose kind rests on something else, so it judges only the tier
     * where nothing rests on it: {@code none} and {@code server} say NO CLIENT may read the root, and a
     * client reading it is the same finding whether that client was the front office, the back office or
     * a platform administrator.
     *
     * <p>The gap it closes is not a missing measurement. The sweep has always ASKED every root as every
     * signed-in slot and recorded every answer in the census; what it never did was judge that half, so
     * a root declared readable by nothing at all answering a member's session produced no verdict and no
     * line of output. On the staging census of December 2026 that was 33 roots out of 33.
     */
    public enum ClientVerdict {
        /**
         * The caller is OUTSIDE the declared audience, and it was answered anyway.
         *
         * <p>Without an arm this is the {@code none}/{@code server} tier alone — no client at all may
         * read the root and one did. With an arm it is every tier above the caller's: a front-office
         * session answered by a root declared {@code bo} is the same statement one step in.
         */
        SERVED_TO_A_CLIENT,
        /** The caller is outside the declared audience, and the server refused it. The control works. */
        CLOSED_TO_CLIENTS,
        /** The caller is INSIDE the declared audience, and it was answered. As declared. */
        ALLOWED_TO_A_CLIENT,
        /**
         * The caller is inside the declared audience, and the server REFUSED it.
         *
         * <p>The opposite finding from {@link #CLOSED_TO_CLIENTS} and not a stronger form of it — the
         * same pair {@link Verdict#REFUSED_THOUGH_PUBLIC} and {@link Verdict#CLOSED} make one tier out.
         * A root declared {@code bo} that refuses a confirmed back-office session is a staff screen that
         * does not work, reported as a control doing its job if the two were folded together.
         */
        REFUSED_THOUGH_PERMITTED,
        /**
         * Not judged: {@code reviewed} at any time, {@code super} asked by a back-office arm, and —
         * when no arm was recorded — every tier except {@code none} and {@code server}. {@link Audience}
         * says why each of those is where it is.
         */
        NOT_JUDGED,
        /** No row in the declaration, which {@link #undeclared} reports and the sweep refuses on. */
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
        // DomainClassVisibility.text() throws when the resource is missing or empty, with a message naming
        // the module that packages it. Not re-checked here: two guards on one file is two messages to keep
        // true, and the one that fires would be whichever happened to run first.
        try (Reader reader = new StringReader(DomainClassVisibility.text())) {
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
        // TOKEN-BOUND FIRST. The sweep counts without the token, and TokenBoundReadPolicy refuses exactly
        // that, so for these roots a refusal is the rule working and an answer is the finding. Judged as
        // public it read the other way round: the volunteer pages were reported broken on every run.
        if (entry.bounded() == Bounded.TOKEN)
            return answered ? Verdict.VIOLATES : Verdict.CLOSED;
        if (!answered)
            // A refusal is only good news for a root that was NOT meant to answer. Declared public and
            // refused is the opposite finding, and folding the two lost it.
            return entry.read() == Audience.PUBLIC ? Verdict.REFUSED_THOUGH_PUBLIC : Verdict.CLOSED;
        return entry.read() == Audience.PUBLIC ? Verdict.ALLOWED : Verdict.VIOLATES;
    }

    /**
     * What to say about one root, given whether a SIGNED-IN client read it, when its arm is not known.
     *
     * <p>Judges the {@code none}/{@code server} tier and nothing else — the tier whose verdict turns on a
     * session having existed and not on whose. Everything else comes back {@link ClientVerdict#NOT_JUDGED},
     * which is what a census recorded before arms were written into it can honestly say.
     *
     * @param answered true when the caller got an answer — whatever the count. WHICH caller is reportage
     *                 at this tier and not part of the judgement.
     */
    public ClientVerdict clientVerdictFor(String className, boolean answered) {
        return clientVerdictFor(className, answered, null);
    }

    /**
     * The same, for a caller whose ARM the run confirmed.
     *
     * <p>The whole rule, and it is the chain in {@link Audience} applied once: a declared tier AT OR
     * BELOW the arm means the caller is inside the audience, so a REFUSAL is the finding; a tier above
     * the arm means the caller is outside, so an ANSWER is. {@code none} and {@code server} are above
     * every arm, which is why they judge the same with an arm and without one.
     *
     * <p>Two cells are not judged, and both are honest rather than cautious. {@code reviewed} is governed
     * by a rule this file does not restate. {@code super} asked by a BACK-OFFICE arm is undecidable: the
     * token says back office, not whether this back office is a platform administrator, and either
     * verdict would be a statement about the slot name instead of the session. A front-office arm on the
     * same root IS judged, because front office is below {@code super} whatever else is true.
     *
     * @param arm the confirmed arm, or null when none was recorded — see the two-argument form
     */
    public ClientVerdict clientVerdictFor(String className, boolean answered, Arm arm) {
        Entry entry = entryFor(className);
        if (entry == null)
            return ClientVerdict.UNDECLARED;
        Audience declared = entry.read();
        if (declared == Audience.REVIEWED)
            return ClientVerdict.NOT_JUDGED;
        // ABOVE EVERY ARM, so these two need none: no client may read the root, and one either did or
        // did not. This is the whole of what the two-argument form judges.
        if (declared == Audience.NONE || declared == Audience.SERVER)
            return answered ? ClientVerdict.SERVED_TO_A_CLIENT : ClientVerdict.CLOSED_TO_CLIENTS;
        if (arm == null)
            return ClientVerdict.NOT_JUDGED;
        // Token-bound, as in verdictFor: an unbound count must be refused to a front-office caller. The
        // back office is exempt from TokenBoundReadPolicy, so it falls through to the chain below.
        if (entry.bounded() == Bounded.TOKEN && arm != Arm.BACK_OFFICE)
            return answered ? ClientVerdict.SERVED_TO_A_CLIENT : ClientVerdict.CLOSED_TO_CLIENTS;
        if (declared == Audience.SUPER && arm == Arm.BACK_OFFICE)
            return ClientVerdict.NOT_JUDGED;   // the one undecidable cell; the javadoc above says why
        // THE CHAIN, as one comparison. Ordinals are the lattice order and VisibilityDeclarationCheck
        // asserts they stay that way, so this is the declared order and not an accident of listing.
        boolean inside = declared.ordinal() <= arm.reaches().ordinal();
        if (inside)
            return answered ? ClientVerdict.ALLOWED_TO_A_CLIENT
                            : ClientVerdict.REFUSED_THOUGH_PERMITTED;
        return answered ? ClientVerdict.SERVED_TO_A_CLIENT : ClientVerdict.CLOSED_TO_CLIENTS;
    }

    /** Whether {@link #clientVerdictFor} judges this root at all for a caller whose arm is not known. */
    public boolean judgesClients(String className) {
        return judgesClients(className, null);
    }

    /**
     * Whether {@link #clientVerdictFor} reaches a verdict on this root for a caller with this arm.
     *
     * <p>Derived from {@code clientVerdictFor} rather than restating which tiers are judged, so the two
     * cannot drift. It exists so a caller can tell a root that REFUSED a client from one no step ever
     * asked: both arrive at {@code clientVerdictFor} with {@code answered} false, and without this a
     * sweep's own gap is reported as a control working. A root nothing asked is neither open nor shut and
     * has to be named as neither.
     */
    public boolean judgesClients(String className, Arm arm) {
        ClientVerdict verdict = clientVerdictFor(className, false, arm);
        return verdict != ClientVerdict.NOT_JUDGED && verdict != ClientVerdict.UNDECLARED;
    }
}
