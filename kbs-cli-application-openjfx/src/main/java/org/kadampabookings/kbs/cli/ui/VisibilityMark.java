package org.kadampabookings.kbs.cli.ui;

import javafx.scene.Node;
import javafx.scene.paint.Color;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

/**
 * One (root, caller) pair turned into a picture: what the declaration EXPECTED, and whether the sweep
 * agrees with it.
 *
 * <h3>The split, and why this way round</h3>
 *
 * <p><b>The MARK says what the caller in the selector can read; the STANDING says whether that is what
 * was declared.</b> An open padlock in green is a root that answered, a shut one in red is a root the
 * server refused, and the Domain panel draws a row whose standing is {@code NOT_AS_DECLARED} on a red
 * background. So the column can be scanned for the shape of a tier — which is the question somebody
 * opens this panel with — and the rows that are wrong still find the eye.
 *
 * <p>It was the other way round until 2026-12-08: the colour carried the agreement, so a tier that
 * behaves is a column of green whether every root in it is open or shut, and the one fact a reader
 * wanted was the one the picture did not hold. The agreement did not go away, it moved to the row.
 *
 * <p>The mark is not a second copy of the number beside it. The number is a RECORD — {@code 49,667},
 * {@code absent}, {@code denied} — and the mark is what the declaration and the census make of it
 * together; where the two say the same thing, the words are dropped rather than the picture (see the
 * Domain panel's cell), because the selector above already says which caller is being asked about.
 *
 * <h3>No judgement is made here</h3>
 *
 * <p>Every verdict comes from {@link VisibilityDeclaration#verdictFor} or
 * {@link VisibilityDeclaration#clientVerdictFor}, and this class only chooses a picture for one. That is
 * deliberate and it is the whole reason this is a class rather than a few lines in a cell factory: the
 * terminal and this window must not disagree about whether a root is in breach. A window that judged
 * one more tier than the CLI would be a second opinion derived from the same file — the trap the
 * declaration's own history already records, where a {@code write} column copied an enforcing list and
 * drifted from it in silence.
 *
 * <p>How much is judged for a signed-in caller depends on whether the census recorded that slot's ARM.
 * With one, every tier is judged except {@code reviewed} and {@code super}-asked-by-a-back-office. With
 * none — a census taken before arms were written into it — it is the {@code none}/{@code server} tier
 * alone and the rest show {@link Icons#notJudged}. Either way the size of the unjudged matrix is a column
 * somebody can count rather than a sentence in a javadoc.
 *
 * <h3>Four colours, never colour alone</h3>
 *
 * <p>Red and green are the worst pair to carry meaning by themselves, so no two states here differ in
 * colour only. Open and shut are a different SHAPE before they are a different colour; the two unjudged
 * states are two more shapes; and a disagreement is a whole red row, carrying a bold class name and the
 * words that an agreeing row drops. {@code Theme.problemBackground}'s own note is the rule — shape is
 * what the eye catches before colour.
 *
 * @author Claude Code
 */
final class VisibilityMark {

    /** The size every one of these is drawn at, so the column lines up without each caller saying so. */
    static final double SIZE = 13;

    /**
     * What to draw, in what colour, the sentence that says the same thing in words, and whether the
     * measurement matched what was declared.
     *
     * <p>The sentence is not decoration: it is what goes in the tooltip, and having the cell and the
     * tooltip read the same record is what stops a picture and its explanation from drifting.
     *
     * <p>{@code standing} is what the colour used to carry. It is a value rather than a colour because
     * two different things now draw it — a row's background in the Domain panel, the verdict column in
     * a sweep's results — and a caller that compared inks would have to know which red it was looking
     * at.
     */
    record Mark(Node glyph, Color ink, String sentence, Standing standing) {

        /** Whether this row should be marked as a finding. */
        boolean disagrees() {
            return standing == Standing.NOT_AS_DECLARED;
        }
    }

    /** What the census and the declaration make of each other for one pair. */
    enum Standing {
        /** The measurement is what the declaration says it should be. */
        AS_DECLARED,
        /** It is not — a root open that should be shut, or shut that should be open. */
        NOT_AS_DECLARED,
        /** Nothing was measured, or the declaration does not judge this pair. */
        NOT_JUDGED
    }

    private VisibilityMark() {
    }

    /**
     * The mark for one root as one caller whose arm is not known — the {@code none}/{@code server} tier.
     */
    static Mark of(VisibilityDeclaration declaration, String entity, String caller,
                   SweepCensus.Answer answer) {
        return of(declaration, entity, caller, null, answer);
    }

    /**
     * The mark for one root as one caller.
     *
     * @param caller the signed-in slot, or null for the caller with no session — which is not a label
     *               somebody typed but the one caller whose kind is established by construction, and
     *               the reason the two verdict methods are different functions
     * @param arm    that slot's CONFIRMED arm as the census recorded it, or null when it recorded none.
     *               A slot name is typed; an arm was read back off the token the server minted, which is
     *               what lets the tiers above {@code none}/{@code server} be judged at all
     * @param answer what the census recorded for that pair, or null when nothing did
     */
    static Mark of(VisibilityDeclaration declaration, String entity, String caller,
                   VisibilityDeclaration.Arm arm, SweepCensus.Answer answer) {
        VisibilityDeclaration.Entry entry = declaration.entryFor(entity);
        if (entry == null)
            return new Mark(Icons.undeclared(SIZE, Theme.unjudged()), Theme.unjudged(),
                entity + " has no row in the declaration: nobody has said what may read it."
                + " This is the one finding a sweep refuses on.", Standing.NOT_JUDGED);

        String declared = "declared " + entry.read().name().toLowerCase().replace('_', '-');
        String note = entry.note().isEmpty() ? "" : "\n" + entry.note();

        // NEITHER ANSWERED NOR REFUSED is its own state, and folding it into "refused" was the first
        // draft's bug: Answer.answered() is false for ABSENT, where the model names a table the
        // database does not have. That is the model and the database disagreeing, not a control
        // working, and painting it green would report a missing table as a closed root.
        if (answer == null || isAbsent(answer))
            return new Mark(expectedGlyph(declaration, entry, caller, arm, Theme.mutedMark()),
                Theme.mutedMark(),
                declared + ". " + (answer == null
                    ? "No sweep has recorded this root for this caller on this host, so there is"
                      + " nothing to compare it with."
                    : "The model names this table and the database does not have it, which is neither"
                      + " an open root nor a closed one.") + note, Standing.NOT_JUDGED);

        boolean answered = answer.answered();
        if (caller == null)
            return visitorMark(declaration, entity, declared, note, answered);
        return clientMark(declaration, entity, declared, note, answered, caller, arm);
    }

    /** What a sweep recorded when the model named a table the database does not have. */
    private static boolean isAbsent(SweepCensus.Answer answer) {
        return !answer.answered() && SweepCensus.ABSENT.equals(answer.outcome());
    }

    /** The caller with no session: the full six verdicts, because that caller's kind is not in doubt. */
    private static Mark visitorMark(VisibilityDeclaration declaration, String entity, String declared,
                                    String note, boolean answered) {
        return switch (declaration.verdictFor(entity, answered)) {
            case ALLOWED -> new Mark(Icons.lockOpen(SIZE, Theme.openMark()), Theme.openMark(),
                declared + ", and a caller with no session read it. As declared." + note,
                Standing.AS_DECLARED);
            case VIOLATES -> new Mark(Icons.lockOpen(SIZE, Theme.openMark()), Theme.openMark(),
                declared + ", and a caller with no session read it anyway." + note,
                Standing.NOT_AS_DECLARED);
            case CLOSED -> new Mark(Icons.lockClosed(SIZE, Theme.shutMark()), Theme.shutMark(),
                declared + ", and the server refused a caller with no session. The control holds."
                + note, Standing.AS_DECLARED);
            // The opposite finding from CLOSED, and it used to be folded into it in the terminal: a
            // root the declaration says is PUBLIC, refused. That is a public booking page that has
            // lost its read, and it must not be drawn as a control doing its job. The padlock is the
            // same shut red as the one above -- what tells them apart is the row it sits on.
            case REFUSED_THOUGH_PUBLIC -> new Mark(Icons.lockClosed(SIZE, Theme.shutMark()),
                Theme.shutMark(),
                declared + ", and the server REFUSED a caller with no session — the public pages"
                + " reading it do not work." + note, Standing.NOT_AS_DECLARED);
            case NOT_JUDGED -> new Mark(Icons.notJudged(SIZE, Theme.unjudged()), Theme.unjudged(),
                declared + ": its own read rule governs it, and the declaration does not"
                + " second-guess that." + note, Standing.NOT_JUDGED);
            case UNDECLARED -> new Mark(Icons.undeclared(SIZE, Theme.unjudged()), Theme.unjudged(),
                entity + " has no row in the declaration." + note, Standing.NOT_JUDGED);
        };
    }

    /**
     * A signed-in caller, judged against the tier its ARM puts it in.
     *
     * <p>The caller's NAME is evidence in the sentence and never the premise: what judges is the arm,
     * read back off the token the server minted. Without one, this falls back to the tier that needs no
     * audience at all, and says so.
     */
    private static Mark clientMark(VisibilityDeclaration declaration, String entity, String declared,
                                   String note, boolean answered, String caller,
                                   VisibilityDeclaration.Arm arm) {
        String who = caller + (arm == null ? "" : " (" + arm.code() + ")");
        return switch (declaration.clientVerdictFor(entity, answered, arm)) {
            case SERVED_TO_A_CLIENT -> new Mark(Icons.lockOpen(SIZE, Theme.openMark()),
                Theme.openMark(),
                declared + ", which " + who + " is outside — and it read it anyway." + note,
                Standing.NOT_AS_DECLARED);
            case CLOSED_TO_CLIENTS -> new Mark(Icons.lockClosed(SIZE, Theme.shutMark()),
                Theme.shutMark(),
                declared + ", which " + who + " is outside, and the server refused it. The control"
                + " holds." + note, Standing.AS_DECLARED);
            case ALLOWED_TO_A_CLIENT -> new Mark(Icons.lockOpen(SIZE, Theme.openMark()),
                Theme.openMark(),
                declared + ", which " + who + " is inside, and it read it. As declared." + note,
                Standing.AS_DECLARED);
            // The opposite finding from CLOSED_TO_CLIENTS, exactly as REFUSED_THOUGH_PUBLIC is one tier
            // out: a screen that is supposed to read this root cannot.
            case REFUSED_THOUGH_PERMITTED -> new Mark(Icons.lockClosed(SIZE, Theme.shutMark()),
                Theme.shutMark(),
                declared + ", which " + who + " is inside — and the server REFUSED it, so the page"
                + " reading it does not work." + note, Standing.NOT_AS_DECLARED);
            case NOT_JUDGED -> new Mark(Icons.notJudged(SIZE, Theme.unjudged()), Theme.unjudged(),
                declared + ". " + (arm == null
                    ? "This census recorded no arm for " + caller + ", so only the tier that needs"
                      + " none — `none` and `server` — is judged. Re-record a sweep to widen it."
                    : "Not judged for " + who + ": `reviewed` is governed by its own rule, and whether"
                      + " a back-office session is a platform administrator is not in the token.")
                + note, Standing.NOT_JUDGED);
            case UNDECLARED -> new Mark(Icons.undeclared(SIZE, Theme.unjudged()), Theme.unjudged(),
                entity + " has no row in the declaration." + note, Standing.NOT_JUDGED);
        };
    }

    /**
     * The shape a root WOULD be judged by, for a pair nothing has measured.
     *
     * <p>Shown rather than left blank, because the declaration is a fact of this build and does not
     * depend on anybody having run a sweep. A grey closed padlock says "expected shut, not measured
     * here", which is a different sentence from a green one and must look like one.
     */
    private static Node expectedGlyph(VisibilityDeclaration declaration,
                                      VisibilityDeclaration.Entry entry, String caller,
                                      VisibilityDeclaration.Arm arm, Color ink) {
        if (entry.read() == VisibilityDeclaration.Audience.REVIEWED)
            return Icons.notJudged(SIZE, ink);
        if (caller != null) {
            // ASKED OF THE DECLARATION, never restated here. A pair it does not judge for this caller
            // has no expectation to draw, and which pairs those are is the arm's business.
            if (!declaration.judgesClients(entry.className(), arm))
                return Icons.notJudged(SIZE, ink);
            boolean inside = arm != null && entry.read().ordinal() <= arm.reaches().ordinal();
            return inside ? Icons.lockOpen(SIZE, ink) : Icons.lockClosed(SIZE, ink);
        }
        return entry.read() == VisibilityDeclaration.Audience.PUBLIC
               ? Icons.lockOpen(SIZE, ink) : Icons.lockClosed(SIZE, ink);
    }
}
