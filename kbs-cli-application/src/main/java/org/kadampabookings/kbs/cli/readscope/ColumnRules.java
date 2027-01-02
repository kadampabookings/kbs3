package org.kadampabookings.kbs.cli.readscope;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * What this build declares about ONE column, and for which caller — the three rules that name a column
 * rather than a root.
 *
 * <h3>Why this is one class and not three lookups</h3>
 *
 * <p>Read scope is declared per ROOT almost everywhere: the tiers, the row scopes and the entity sweep
 * all work in whole entities. Three declarations are the exception, they are in three different files on
 * the server, and anything asking "may this caller read this column" has to consult all three or be
 * wrong in a way that looks right:
 *
 * <ul>
 *   <li>{@code ClientReadSecrets} — the columns whose disclosure is a way in, refused to EVERY caller.
 *       Mirrored by {@link ClientReadDenyProbes}, which this class delegates to rather than copying.</li>
 *   <li>the same file's WATCHES — ten columns reported when read and never refused. Not a protection:
 *       a watched column is one that is not protected YET, and the count is how a deny gets decided.</li>
 *   <li>{@code ClientReadStaffOnlyColumns} — every {@code comment}, refused to everyone except a
 *       VERIFIED back office. This is the only column rule that depends on who is asking.</li>
 * </ul>
 *
 * <p>Consulting one of the three and calling the answer "the column rules" is the mistake this class
 * exists to stop. The Domain panel's field padlock did exactly that for a day: it read the deny list
 * alone, so it drew {@code Document.comment} open to a guest while the server refuses it.
 *
 * <h3>Mirrors drift, so both new ones are held against the source</h3>
 *
 * <p>The watch list and the staff-only list are hand-kept copies of arrays in another repository, which
 * is the shape of thing {@link ClientReadDenyProbes}'s own javadoc says rots. {@code ClientReadDenyProbeCheck}
 * reads both declaring files out of {@code modality-fork} and fails on a difference in either direction —
 * a declaration with no row here, and a row here naming a declaration that no longer exists.
 *
 * <h3>What it cannot tell you</h3>
 *
 * <p>Whether the server you are pointed at is RUNNING any of this. A catalogue is what this build
 * declares; {@code declare()} silently stopped running on 2026-10-30 and the environment that found out
 * was production. The deny probes and {@link FieldSweep} are what ask a server.
 *
 * @author Claude Code
 */
public final class ColumnRules {

    /** What names a column, if anything does. */
    public enum Rule {

        /** Nothing names it: readable by any caller who can read the root at all. */
        NONE,

        /**
         * Refused to every caller, with no session lifting it — a flat deny, a table denied whole, or a
         * capability column that may be TESTED by equality and never read. The three are one rule here
         * because a statement that SELECTS the column is refused by all of them; which one it was is in
         * the probe's own sentence.
         */
        DENIED,

        /** Refused unless the caller is a verified back office. Every {@code comment} in the model. */
        STAFF_ONLY,

        /**
         * Reported when read and SERVED. Deliberately a rule of its own rather than {@link #NONE}: a
         * caller may read it, and a tool must not ask for it — see {@link #WATCHED}.
         */
        WATCHED
    }

    /**
     * What this build says about one column: the rule, the declaration key it comes from, and the
     * sentence to show.
     */
    public record Verdict(Rule rule, String declaration, String sentence) {

        /** Whether a caller of this kind is refused a statement that selects the column. */
        public boolean refuses(boolean staffCaller) {
            return rule == Rule.DENIED || (rule == Rule.STAFF_ONLY && !staffCaller);
        }

        /** Whether any caller is refused it — the half of the rule that does not depend on who asks. */
        public boolean refusesSomebody() {
            return rule == Rule.DENIED || rule == Rule.STAFF_ONLY;
        }
    }

    private static final Verdict NOTHING = new Verdict(Rule.NONE, null, null);

    /**
     * The ten columns {@code ClientReadSecrets} OBSERVES — reported when a client reads one, and served.
     *
     * <p><b>A tool must not read one of these, and that is the opposite of the obvious reading.</b> Each
     * read writes a line carrying its own running total, and that total is the evidence somebody uses to
     * decide whether the column can be denied — the {@code invitation.token} precedent is five weeks and a
     * production deploy spent on a probe's own line read as a live client's. A sweep that selected every
     * column would add to every one of these counters on every run, so no deny could ever again be
     * promoted on a quiet window. {@link FieldSweep} leaves them out and says it did.
     *
     * <p>Two of them carry probes in {@link ClientReadDenyProbes}; this is all ten, which is why the set
     * is here and not derived from that map. A lookup over the probed two would answer "not watched"
     * about {@code smtp_account.username}, which is watched.
     */
    private static final Set<String> WATCHED = Set.of(
        "mail.content",
        "cart.uuid",
        "smtp_account.username",
        "gateway_company.generate_payment_url_accesscode",
        "money_transfer.gateway_accesscode",
        "money_transfer.sessionid",
        "volunteering_application.share_code",
        "volunteering_date_proposal.action_token_expires_at",
        "volunteering_date_proposal.action_token_used_at",
        "history.changes");

    /**
     * The nine columns {@code ClientReadStaffOnlyColumns} denies outside staff: every {@code comment} but a room's.
     *
     * <p>No comment is read back by the front office — a booker's "special request" goes in once and is
     * read by staff — and free text is assumed to carry special-category data whatever its label. A row
     * rule could not say this: the booking-line scope lets a room owner read a room-mate's whole line,
     * which is rightly theirs to see, and the comment on it is not.
     *
     * <p>Not in it, deliberately: {@code resource_configuration.comment}, which the same file refuses to staff
     * too (a probe in {@link ClientReadDenyProbes}); {@code scheduled_item.comment} and the {@code *_comment_label_id}
     * columns, which are catalogue text staff write for the public, and {@code lt_test_set.comment},
     * whose table is denied whole — declaring that one here throws at boot.
     */
    private static final Set<String> STAFF_ONLY = Set.of(
        "document.comment",
        "document_line.comment",
        "money_transfer.comment",
        "budget_transfer.comment",
        "history.comment",
        "list_item.comment",
        "room_cleaning.comment",
        "rate.comment",
        "option.document_line_comment");

    private ColumnRules() {
    }

    /**
     * What this build declares about one column.
     *
     * <p>The deny is asked FIRST, and the order is a rule rather than a style: a table denied whole
     * refuses its columns by a rule that never names them, and the registry refuses to hold a watch and
     * a deny for the same column at all. A column that is both in this file's lists and in the deny
     * catalogue is a mirror that has gone stale, which the mirror check fails on rather than silently
     * resolving here.
     */
    public static Verdict of(String table, String column) {
        if (table == null || column == null)
            return NOTHING;
        String key = table + "." + column;
        Probe denial = ClientReadDenyProbes.denialOf(table, column);
        if (denial != null)
            // The DECLARATION that refused it, which is the table when the table is denied whole: a
            // verdict reporting `magic_link.token` would name a declaration nobody wrote, and the
            // operator looking for it would find nothing in either file.
            return new Verdict(Rule.DENIED,
                               ClientReadDenyProbes.denialOf(table, null) != null ? table : key,
                               denial.summary());
        if (STAFF_ONLY.contains(key))
            return new Verdict(Rule.STAFF_ONLY, key,
                "That " + key + " is read by STAFF only. No comment is ever read back by the front"
                + " office — not a staff note, and not a booker's own \"special request\", which goes in"
                + " once and is read by staff — and free text is assumed to carry special-category data"
                + " whatever its label. A verified back-office session reads it; a member, a guest and a"
                + " caller with no session are refused any statement that reaches it, however it is"
                + " phrased.");
        if (WATCHED.contains(key))
            return new Verdict(Rule.WATCHED, key,
                "That " + key + " is WATCHED, which means it is not protected. A client reading it is"
                + " reported and served, and the running total in that report is how its deny gets"
                + " decided — so a tool must not read it, and the field sweep does not ask.");
        return NOTHING;
    }

    /** Every watched column, as {@code table.column}. */
    public static Set<String> watchedColumns() {
        return new LinkedHashSet<>(WATCHED);
    }

    /** How many declarations refuse a column to every caller — tables denied whole included. */
    public static int deniedColumnCount() {
        return ClientReadDenyProbes.deniedByDeclaration().size();
    }

    /** Every staff-only column, as {@code table.column}. */
    public static Set<String> staffOnlyColumns() {
        return new LinkedHashSet<>(STAFF_ONLY);
    }
}
