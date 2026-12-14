package org.kadampabookings.kbs.cli.writescope;

import java.util.Map;
import java.util.Set;

/**
 * Columns and tables no CLIENT may ever write, mirrored from the server's {@code ClientWriteSecrets}.
 *
 * <h3>What this is for</h3>
 *
 * <p>The Domain panel's field table draws a read padlock per column, from {@code ColumnRules}. This is
 * the write half of the same question, and the only half of it that can be answered without asking a
 * server: a column here is refused to every client, in every session, whatever row it is on. The write
 * sweep answers the other half, per caller and per row, by probing.
 *
 * <h3>Why a mirror, and what keeps it honest</h3>
 *
 * <p>The declaration lives in {@code ClientWriteSecrets}, in a server plugin the CLI does not depend on,
 * and it is package-private: the tool cannot read it at runtime. Worse, the list is populated by
 * {@code declare()} at BOOT, so even on the server's own classpath an un-booted process sees it empty —
 * which is indistinguishable from "nothing is denied". So this is a copy, and a copy drifts.
 *
 * <p>{@code scripts/checks/write-secrets-declare} is what makes the copy safe: it calls
 * {@code declare()} for real, walks the domain model asking {@code ClientWriteDenyList} about every
 * table and column the model can name, and fails unless the answer is exactly what is written here. It
 * also fails if {@code declare()} populates nothing at all — the read side has had that check since
 * {@code declare()} silently stopped running on 2026-10-30 and the environment that found out was
 * production; the write side had none until this file needed one.
 *
 * <h3>Absence is not permission</h3>
 *
 * <p><b>A column missing from this list is not a column a caller may write.</b> Whose row a client may
 * write is a different question, answered by the application's row rules against the actual row and
 * session — which is why the panel marks a denied column and leaves every other one blank rather than
 * drawing an open padlock. An open mark would compress "no absolute rule names this column" into
 * "writable", and those are not the same sentence.
 *
 * <p>Generated from a run of the real declaration, not transcribed: {@code denyTable} and
 * {@code denyColumn} are called from loops over other constants, so the source does not list these
 * names in one place and reading it off by eye would have missed some.
 *
 * @author Claude Code
 */
public final class WriteColumnRules {

    private WriteColumnRules() {}

    /** What names a column for writes, if anything does. */
    public enum Rule {

        /** No absolute rule names it. NOT the same as writable — see the class note. */
        NONE,

        /** The whole table is refused to clients; every column of it goes with it. */
        TABLE_DENIED,

        /** This column is refused to clients, on a table they may otherwise write. */
        COLUMN_DENIED,

        /**
         * There is no column: the field is computed, an expression over others. Nothing can write it,
         * by anybody, ever — which is STRONGER than either deny above and must not be drawn as the
         * blank {@link #NONE}, or an expression field would read as the most permissive row on a table
         * where nothing at all is writable.
         */
        NO_COLUMN
    }

    /** What this build says about writing one column. */
    public record Verdict(Rule rule, String sentence) {

        /**
         * Whether a client write that sets this column is refused outright BY THE DENY LIST. False
         * for {@link Rule#NO_COLUMN}, which is not a deny: nothing declared it, there is simply
         * nothing there to write.
         */
        public boolean denied() { return rule == Rule.TABLE_DENIED || rule == Rule.COLUMN_DENIED; }

        /** Whether anything at all is to be shown for this field: a deny, or the absence of a column. */
        public boolean marked() { return rule != Rule.NONE; }
    }

    private static final Verdict NOTHING = new Verdict(Rule.NONE, null);

    /** Tables that are nothing but credentials, or whose every write is an endpoint now. */
    private static final Set<String> DENIED_TABLES = Set.of(
        "bracket_pattern",       // BracketPattern
        "gateway_company",       // GatewayCompany
        "gateway_parameter",     // GatewayParameter
        "invitation",            // Invitation
        "letter_type",           // LetterType
        "magic_link",            // MagicLink
        "mail_account",          // MailAccount
        "money_account",         // MoneyAccount
        "money_transfer",        // MoneyTransfer
        "person",                // Person
        "person_account_move",   // PersonAccountMove — the account change log, written by the server
        "smtp_account",          // SmtpAccount
        "video"                  // Video
    );

    /** Columns refused on a table a client may otherwise write. */
    private static final Map<String, Set<String>> DENIED_COLUMNS = Map.of(
        // Document
        "document", Set.of(
            "trigger_send_letter_id"),
        // EventType
        "event_type", Set.of(
            "registration_mail_account_id"),
        // FrontendAccount
        "frontend_account", Set.of(
            "admin",
            "corporation_id",
            "developer",
            "disabled",
            "password",
            "pwdreset_expires",
            "pwdreset_token",
            "salt",
            "security",
            "tester",
            "translator",
            "trigger_send_password",
            "trigger_send_password_event_id",
            "username"),
        // Mail
        "mail", Set.of(
            "error",
            "magic_link_id",
            "transmission_date",
            "transmitted"),
        // Site
        "site", Set.of(
            "asks_for_passport")
    );

    /** What this build says about a client writing {@code table.column}. */
    public static Verdict of(String table, String column) {
        if (table == null)
            return NOTHING;
        // BEFORE the table deny, deliberately. On a table denied whole an expression field would
        // otherwise be reported as denied by the deny list, and the deny list does not name it — it
        // cannot, there is no column to name. "There is no column to write" is both the more precise
        // answer and the one that survives the table being un-denied tomorrow.
        if (column == null)
            return new Verdict(Rule.NO_COLUMN,
                "A computed field: there is no column behind it, so there is nothing for a client to"
                + " write and no rule that needs to refuse one.");
        if (DENIED_TABLES.contains(table))
            return new Verdict(Rule.TABLE_DENIED,
                "No client may write the " + table + " table at all — the server writes it, through the"
                + " flows that prove who is asking.");
        Set<String> columns = DENIED_COLUMNS.get(table);
        if (columns != null && columns.contains(column))
            return new Verdict(Rule.COLUMN_DENIED,
                "No client may set " + table + "." + column + ", whatever else it changes on the row.");
        return NOTHING;
    }

    /** Every denied table, for the check that compares this mirror with the server's declaration. */
    public static Set<String> deniedTables() { return DENIED_TABLES; }

    /** Every denied column by table, for that same check. */
    public static Map<String, Set<String>> deniedColumns() { return DENIED_COLUMNS; }
}
