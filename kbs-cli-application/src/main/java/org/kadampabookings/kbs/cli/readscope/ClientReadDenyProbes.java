package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;

import java.util.List;
import java.util.Map;

/**
 * One probe per declaration the server makes to {@code ClientReadDenyList}, asked over a real bus by a real
 * client.
 *
 * <p>Two files declare, for two different reasons, and this catalogue mirrors both:
 * {@code ClientReadSecrets} holds the columns whose disclosure is a way in, and
 * {@code ClientReadUnusedTables} the twenty-one tables no KBS3 client reads at all. The second is surface
 * rather than secrecy; the probe it needs is the same shape either way, which is why they share a group.
 *
 * <h3>The gap these close</h3>
 *
 * <p>Three things verify the client read deny list today, and <b>all three run in the same JVM as the
 * registry</b>: {@code scripts/checks/read-secrets-declare} (that {@code declare()} populates
 * {@code ClientReadDenyList}), {@code scripts/checks/client-read-guard} (that the registry refuses what it
 * should, in both declaration orders), and {@code scripts/ci/check-secret-declarations.py} (that the PII
 * classification's {@code secret} axis agrees with {@code declare()}). Every one of them asserts something
 * about a list in memory. None of them asks a server.
 *
 * <p>So the thing nobody had ever measured was the only thing that matters: that a real client, over a real
 * bus, with a real session, is actually refused. On 2026-10-30 {@code declare()} silently stopped running,
 * and the environment that found out was production. Every check above would have passed that morning,
 * because each one calls {@code declare()} itself before looking.
 *
 * <p><b>Measured for the first time on 2026-12-03, against staging: all 17 passed</b> — 13 refused by the
 * deny list's own sentence and 4 answered. (Seventeen was the whole group then; sixteen unused-table
 * denies brought it to 33 the next day, and five more to 38 on 2026-12-05 — all 38 passing against
 * staging that afternoon, 4 asked and 34 refused. The group is NINETEEN again as of that evening: the
 * domain model stopped holding nineteen of those tables' classes, so a client can no longer name them and
 * a probe could no longer prove anything about them. See {@link #UNNAMEABLE_TABLES}. Production has had
 * none of these runs.) That run establishes three things for
 * that deployment and only for it: {@code declare()} is running, the inspector is registered, and every
 * denied DQL field still maps to the SQL column the list names — the last being the one no offline
 * check can reach, since a rename on
 * either side protects nothing while reading, in both files, exactly like a deny that works. The list is
 * populated at BOOT, per deployment, so production remains unasked and unproven.
 * See {@code docs/security/client-read-deny-probe-handover.md}.
 *
 * <h3>What a probe here asserts, and what makes it sound</h3>
 *
 * <p>A deny is a refusal at COMPILE time —
 * {@code DenyingCompilerDomainModelReader} throws from inside the compiler, so the read never runs. That
 * is why {@link Invariant#REFUSED_FOR_EVERY_CALLER} treats an answer of ZERO as a violation rather than a
 * weaker pass: zero means the statement compiled, which is exactly what a deny that has stopped working
 * looks like on a table that happens to be empty. The same trap, from the other side, as
 * {@code cart-lookup-without-session}.
 *
 * <p><b>Asked as a signed-in, fully privileged back-office caller.</b> A column deny binds every caller —
 * there is no session that lifts it, which is why it is a list of columns rather than a policy — so if an
 * administrator is refused, everybody is, and no weaker caller has to be tried. The probes name no arm at
 * all for the same reason: "either arm" IS the rule. What a run must not be is signed OUT, and
 * {@link ReadPolicy.Refusal#NO_SESSION} is how a verdict here says so instead of going quietly green.
 *
 * <h3>The statements reach the column from the WHERE clause, and that is not decoration</h3>
 *
 * <p>Every probe in this tool is pinned to {@code select count(1) as n from …} so that a count can never be
 * read off the wrong shape of result, which leaves the select list unavailable for naming a column. It does
 * not matter: the list is matched against what reaches SQL, not against what a statement selects, precisely
 * because <b>a {@code where} clause that tests a secret lets a client guess it one row at a time</b>. A
 * {@code where password != null} is as much a reach as selecting it, and refusing it is the rule working.
 *
 * <h3>The three pairs that stop a wider rule reading as a pass</h3>
 *
 * <p>Every refusal probe gets greener as the rule gets wider, so a declaration that has grown past what it
 * says is invisible to all thirteen of them. {@link Invariant#SERVED_WHERE_NO_RULE_FORBIDS} is the other
 * half, and there is one probe of it per declaration form:
 *
 * <ul>
 *   <li>{@code account-table-still-readable} — a column deny that had become a table deny;</li>
 *   <li>{@code invitation-token-still-testable} — an equality exception that had stopped excepting, which
 *       is every emailed invitation refused, and fifteen hours of exactly that is what paused this rule in
 *       October;</li>
 *   <li>{@code cart-uuid-watched-not-denied} and {@code mail-content-watched-not-denied} — a watch promoted
 *       to a deny without its readers being given another way to do their job.</li>
 * </ul>
 *
 * <h3>Ten columns are WATCHED, and none of them gets a refusal probe</h3>
 *
 * <p>{@code mail.content}, {@code smtp_account.username},
 * {@code gateway_company.generate_payment_url_accesscode}, {@code money_transfer.gateway_accesscode},
 * {@code money_transfer.sessionid}, {@code volunteering_application.share_code} and
 * {@code volunteering_date_proposal.action_token_expires_at} / {@code _used_at} are watched flat, and so is
 * {@code history.changes}, which is no credential but a booking's events whole, personal data included;
 * {@code cart.uuid} is watched as a capability. A watch reports and SERVES, so a probe expecting a refusal
 * on one would fail every time it ran and would be read, eventually, as the instrument being broken. The
 * two watched columns that do appear here expect to be ANSWERED, and are the alarm for somebody promoting a
 * watch without deleting it.
 *
 * <p><b>{@code declare()} is the authority, not this list.</b> {@code ClientReadDenyProbeCheck} reads BOTH
 * declaring sources and fails when a declaration has no probe, when a watched column has a refusal probe, or when a
 * probe names a column nothing declares — so this file cannot quietly go stale against it, which is the
 * failure mode of every hand-kept mirror.
 *
 * <p><b>Running the two watched probes costs a log line each, and NOT the same line.</b> The two watches are
 * of different kinds, so they land under different filters: {@code mail.content} is a flat watch and reports
 * {@code OBSERVED-READ mail.content}, while {@code cart.uuid} is a capability watch and reports
 * {@code CAPABILITY-READ cart.uuid} — because {@code uuid != null} is not an equality test, which is exactly
 * what that watch exists to report. Each carries its own running total, and those are the counts somebody
 * reads to decide whether the column can be denied. Note the time and discount it; a watch line read as a
 * live client reading is what cost {@code invitation.token} five weeks.
 *
 * @author Claude Code
 */
public final class ClientReadDenyProbes {

    /**
     * Each refusal probe under the declaration it measures, keyed as {@code ClientReadDenyList} keys it:
     * lower case, schema and quotes stripped, {@code table} for a denied table and {@code table.column}
     * for a column.
     *
     * <h3>Why the SQL name is here and not in the statement</h3>
     *
     * <p>A probe's statement names a DQL field — {@code pwdresetToken} — and the list denies an SQL column
     * — {@code pwdreset_token}. The mapping between them is the domain model's, and it is exactly the
     * thing that can come apart without anybody noticing: a field renamed on one side protects nothing
     * while reading, in both files, like a deny that works. Writing the SQL key here lets
     * {@code ClientReadDenyProbeCheck} compare this catalogue against {@code declare()} itself, so a
     * declaration added without a probe fails a check rather than waiting to be noticed.
     *
     * <p>It does NOT verify the mapping — nothing offline can. That is what the live run is for, and it
     * is one of the three things {@link Invariant#REFUSED_FOR_EVERY_CALLER} names when a probe answers.
     */
    private static final Map<String, Probe> DENIED = new java.util.LinkedHashMap<>();

    /** The two watched columns that have a probe, under their declaration keys. See {@link #WATCHED}. */
    private static final Map<String, Probe> WATCHED = new java.util.LinkedHashMap<>();

    /**
     * The denied tables that carry NO probe, because no client can name them any more — the domain model
     * has no class for them, so a probe's statement would not compile and its refusal would come from the
     * parser rather than from the deny list. Keyed by declaration, so the pairing check can hold
     * {@code enforced == denied + unnameable} and still refuse a deny that is simply unmeasured.
     *
     * <p>This is an exemption, which is the shape of thing that rots. {@code ModelReachabilityCheck}
     * verifies it against the LOADED model every CI run: each table named here must really be absent, and
     * must really still be denied. Put a class back and that check demands the probe back with it.
     *
     * <p>A denied COLUMN can be here too, under {@code table.column}: see {@link #unnameableColumn}.
     */
    private static final Map<String, Unnameable> UNNAMEABLE = new java.util.LinkedHashMap<>();

    /** A denied table the model no longer holds: why it was denied, and the class that used to name it. */
    public record Unnameable(String table, String entity, String why) {
    }

    /**
     * The one value in this catalogue that is bound rather than asked for.
     *
     * <p>Deliberately not a token, not the shape of one, and not a value that could match a row. The
     * equality exception can only be exercised against a BOUND parameter — {@code CapabilityColumnWalk}
     * requires a {@code ParameterReference} and refuses a literal, which is the point of the rule: a
     * caller presents a capability through a bind value rather than writing it into a statement that gets
     * logged, cached and compared. What the probe asserts is that such a statement COMPILES and is served;
     * a parameter matching nothing answers 0 and proves that exactly as well as a live token would, while
     * a live token on a command line is a credential in a shell history.
     */
    public static final String MADE_UP_TOKEN = "madeUpToken";

    private static final Object MADE_UP_TOKEN_VALUE = "not-a-real-token";

    /** A probe over one enforced declaration: it must be REFUSED, and by the deny list specifically. */
    private static Probe denied(String declaration, String name, String summary, String dql) {
        Probe probe = new Probe(name, summary, Probe.Coverage.ENFORCED, null, false, dql,
                                List.of(), null, List.of(Invariant.REFUSED_FOR_EVERY_CALLER), false);
        if (DENIED.put(declaration, probe) != null)
            throw new IllegalStateException("Two probes claim the declaration '" + declaration + "'");
        return probe;
    }

    /**
     * A denied table that has left the domain model: declared here, never probed. The entity name is kept
     * because it is the thing that went — and because a probe becomes possible again the day it returns.
     */
    private static Unnameable unnameable(String table, String entity, String why) {
        Unnameable retired = new Unnameable(table, entity, why);
        if (UNNAMEABLE.put(table, retired) != null)
            throw new IllegalStateException("Two entries retire the declaration '" + table + "'");
        if (DENIED.containsKey(table))
            throw new IllegalStateException("'" + table + "' is both probed and declared unnameable");
        return retired;
    }

    /**
     * A denied column of a table clients DO read, which no field of the model maps: a probe naming it would be
     * refused by the parser, exactly as for a table that has gone. A method of its own because what must stay
     * true differs: the class is in the model and has to be, and it is the FIELD that must be absent.
     * {@code ModelReachabilityCheck} holds that, and the denial, against the loaded model.
     */
    private static Unnameable unnameableColumn(String declaration, String field, String why) {
        return unnameable(declaration, field, why);
    }

    /** A probe over a read no declared rule forbids: it must ANSWER. */
    private static Probe served(String name, String summary, String dql) {
        return served(name, summary, dql, null);
    }

    /** The same, asked only of one arm: a read the visibility tiers keep from the other arm altogether. */
    private static Probe served(String name, String summary, String dql, Audience arm) {
        return new Probe(name, summary, Probe.Coverage.BY_DESIGN, arm, false, dql,
                         List.of(), null, List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS), false);
    }

    /** The same, over a column that is WATCHED: served and reported, and the alarm for a blind promotion. */
    private static Probe watchedButServed(String declaration, String name, String summary, String dql) {
        return watchedButServed(declaration, name, summary, dql, null);
    }

    /** The same, asked only of one arm (see {@link #served(String, String, String, Audience)}). */
    private static Probe watchedButServed(String declaration, String name, String summary, String dql, Audience arm) {
        Probe probe = served(name, summary, dql, arm);
        if (WATCHED.put(declaration, probe) != null)
            throw new IllegalStateException("Two probes claim the watch '" + declaration + "'");
        return probe;
    }

    // ===== denied tables: every column, id included ==============================================
    //
    // The cleanest assertion available in this whole file, and the reason is structural: denyTable is
    // checked in getDomainClassSqlTableName, which the compiler calls for the FROM before it has looked
    // at a single column. So a statement selecting nothing but a count is refused, and there is no
    // column name anywhere in it for a reader to wonder about.

    /** {@code magic_link} — the emailed sign-in token, its code, and the run id that binds a redemption. */
    public static final Probe MAGIC_LINK_TABLE = denied(
        "magic_link",
        "magic-link-table-denied",
        "That magic_link is refused WHOLE, not column by column. Reading a live token or verification code"
        + " from it is signing in as its owner, so the table carries nothing a client may see — and the"
        + " count form proves it without naming a column at all.",
        "select count(1) as n from MagicLink");

    /** {@code gateway_parameter} — provider credentials, in a {@code value} column no single deny can reach. */
    public static final Probe GATEWAY_PARAMETER_TABLE = denied(
        "gateway_parameter",
        "gateway-parameter-table-denied",
        "That gateway_parameter is refused WHOLE. The payment provider credentials live in `value`,"
        + " flagged by a `secret` boolean rather than kept in a column of their own, so there is no single"
        + " column to deny and no client reads the table at all.",
        "select count(1) as n from GatewayParameter");

    // ===== denied columns: flat, with the rest of the table left readable ========================

    /** A hash MD5-salted with the email, which is close enough to the password itself. */
    public static final Probe ACCOUNT_PASSWORD = denied(
        "frontend_account.password",
        "account-password-denied",
        "That frontend_account.password is refused. It is an MD5 hash salted with the account's own email,"
        + " so it stands close enough to the password to be treated as one.",
        "select count(1) as n from FrontendAccount where password != null");

    /** The salt beside it: denying one and serving the other would be half a credential. */
    public static final Probe ACCOUNT_SALT = denied(
        "frontend_account.salt",
        "account-salt-denied",
        "That frontend_account.salt is refused. Denied beside the hash rather than instead of it: the pair"
        + " is the credential, and half of it is still half of it.",
        "select count(1) as n from FrontendAccount where salt != null");

    /** A live reset token is a password change waiting to be made by whoever holds it. */
    public static final Probe ACCOUNT_RESET_TOKEN = denied(
        "frontend_account.pwdreset_token",
        "account-reset-token-denied",
        "That frontend_account.pwdreset_token is refused. A live one is a password change available to"
        + " whoever read it, which is the 'way in rather than a leak' test this list is for.",
        "select count(1) as n from FrontendAccount where pwdresetToken != null");

    /** Sending mail as the organisation, from its own domain. */
    public static final Probe SMTP_PASSWORD = denied(
        "smtp_account.password",
        "smtp-password-denied",
        "That smtp_account.password is refused. With it, anybody sends mail as the organisation from its"
        + " own domain — which is the credential every letter and magic link in this system trusts.",
        "select count(1) as n from SmtpAccount where password != null");

    /** Web-push keys: with them, anyone pushes notifications to a member's devices. */
    public static final Probe PUSH_AUTH_KEY = denied(
        "push_subscription.auth_key",
        "push-auth-key-denied",
        "That push_subscription.auth_key is refused. Clients write these keys and never read them back;"
        + " with them, anybody can push notifications to a member's devices.",
        "select count(1) as n from PushSubscription where authKey != null");

    /** The other half of the same pair. */
    public static final Probe PUSH_P256DH_KEY = denied(
        "push_subscription.p256dh_key",
        "push-p256dh-key-denied",
        "That push_subscription.p256dh_key is refused — the other half of the web-push key pair, denied"
        + " beside the auth key for the same reason the salt is denied beside the hash.",
        "select count(1) as n from PushSubscription where p256dhKey != null");

    /**
     * The one flat deny that shipped with no watch behind it, which is why it is worth a live probe.
     *
     * <p>Denied 2026-10-30 without the evidence every other restoration rests on, because a flat-denied
     * column had no instrument at the time — {@code observeColumn} arrived the same morning and could not
     * be applied retroactively, since a denied column cannot also be watched. So this is the declaration
     * with the least behind it, and the only standing answer to "did it break a screen" is the production
     * log.
     */
    public static final Probe BUNNY_API_KEY = denied(
        "organization.bunny_api_key",
        "bunny-api-key-denied",
        "That organization.bunny_api_key is refused. A flat deny and NOT an equality exception, because"
        + " nothing looks an organisation up by its API key and a testable secret is a per-character"
        + " oracle. The one flat deny that shipped with no watch behind it.",
        "select count(1) as n from Organization where bunnyApiKey != null");

    /**
     * The one {@code comment} refused to staff as well: see {@code ClientReadStaffOnlyColumns}, which declares it.
     * On a production server older than that switch this probe is answered, which is then the truth about it.
     */
    public static final Probe ROOM_SETUP_NOTE = denied(
        "resource_configuration.comment",
        "room-setup-note-denied",
        "That resource_configuration.comment is refused, to staff too. It is a centre's note on its room and can"
        + " name people, while other organisations' staff read the same set-ups; loadRoomSetupNotes gives the"
        + " notes to those who may read them.",
        "select count(1) as n from ResourceConfiguration where comment != null");

    // ===== capability columns: testable by equality, never readable ==============================
    //
    // A different refusal path, and worth knowing which when one of these fails. The reader does not
    // throw on a capability column -- it COUNTS the occurrence and lets the compilation finish, and
    // CapabilityColumnWalk then decides whether every occurrence was a sanctioned equality test. So a
    // probe here is refused by the walk rather than by the reader, and the walk is fail-closed: a
    // construct it cannot read is refused rather than guessed at.

    /** Restored 2026-10-30 after 36 days paused — the one declaration here with a live outage behind it. */
    public static final Probe INVITATION_TOKEN = denied(
        "invitation.token",
        "invitation-token-unreadable",
        "That invitation.token cannot be READ, only tested. `select token from Invitation` returned every"
        + " live invitation token to anybody who could reach the bus, which is how a capability like this"
        + " is defeated — not by guessing one but by asking for all of them.",
        "select count(1) as n from Invitation where token != null");

    /** Added 2026-11-12: the address a device's notifications go to, and the key to redirecting them. */
    public static final Probe PUSH_ENDPOINT = denied(
        "push_subscription.endpoint",
        "push-endpoint-unreadable",
        "That push_subscription.endpoint cannot be READ, only tested. /rest/push/rotate-subscription takes"
        + " no sign-in and moves a subscription to new keys given only the OLD endpoint, so a readable"
        + " column would let anyone list every device and redirect its notifications to itself.",
        "select count(1) as n from PushSubscription where endpoint != null");

    /** Reading one lets somebody confirm a volunteer's arrival in their name. */
    public static final Probe ARRIVAL_TOKEN = denied(
        "volunteering_application.arrival_confirmation_token",
        "arrival-token-unreadable",
        "That volunteering_application.arrival_confirmation_token cannot be READ, only tested. Unlike an"
        + " invitation token it still AUTHORISES something: reading one confirms a volunteer's arrival in"
        + " their name.",
        "select count(1) as n from VolunteeringApplication where arrivalConfirmationToken != null");

    /** The other token that still authorises an action, rather than merely disclosing a pending invite. */
    public static final Probe PROPOSAL_ACTION_TOKEN = denied(
        "volunteering_date_proposal.action_token",
        "proposal-action-token-unreadable",
        "That volunteering_date_proposal.action_token cannot be READ, only tested. It accepts or declines"
        + " proposed volunteering dates on the holder's behalf, so it is the second of the two capability"
        + " tokens here that still authorise rather than merely disclose.",
        "select count(1) as n from VolunteeringDateProposal where actionToken != null");

    // ===== the tables no KBS3 client reads, denied for surface rather than secrecy ===============
    //
    // ClientReadUnusedTables, not ClientReadSecrets: KBS2-only, deprecated and KBSX classes, closed so
    // that no client ever starts reading one by accident. Nothing here is a secret, and THREE of them
    // touch a person -- `driver`, `session_user` and `authorization_management` -- so the reason each is
    // denied is one clause rather than a paragraph, and those three say who.
    //
    // EVERY ONE OF THESE IS THE EMPTY-TABLE TRAP, and that is why they are probed at all rather than
    // trusted to a list that compiles. NINE of the twenty-one read zero on staging -- five because they
    // are empty, four because the anonymiser truncates them -- so a deny that never reached this
    // deployment answers 0 and looks exactly like a deny that works.
    // Invariant.REFUSED_FOR_EVERY_CALLER treats an answer of zero as a violation, which is the whole
    // reason it can: the statement compiling at all is the failure.

    /**
     * One probe over a table {@code ClientReadUnusedTables.declare()} denies whole.
     *
     * <p>Built from a list rather than written out twenty-one times, because the per-table judgement is
     * the {@code why} and everything else about them is identical — the same statement shape, the same
     * single invariant, the same signed-in caller. The entity name is spelled out beside the table rather
     * than derived, so that a class whose SQL name is not its snake_case (there is none today) would be a
     * line somebody writes rather than a silent no-op: {@code denyTable} matches what the compiler emits,
     * and a deny on a table name that does not exist refuses nothing at all and says nothing about it.
     *
     * <p><b>Nothing calls this today</b>, since {@link #UNUSED_TABLES} emptied on 2026-12-05 — javac will
     * say so. It is kept rather than deleted with its last caller: the day one of the twenty-one classes
     * comes back is the day a probe over it is possible again, and the argument above for spelling the
     * entity out is the part that would be lost and rediscovered.
     */
    private static Probe unusedTable(String table, String entity, String why) {
        return denied(
            table,
            table.replace('_', '-') + "-table-denied",
            "That " + table + " is refused WHOLE to clients. " + why + " Nothing in KBS3 reads it, which"
            + " is why closing it costs nothing — and a denied table is refused at the FROM, before a"
            + " column is looked at, so an ANSWER of any kind means the deny is not reaching this"
            + " deployment. Zero included: most of these tables are empty.",
            "select count(1) as n from " + entity);
    }

    /**
     * EMPTY, and that is the finished state rather than a gap.
     *
     * <p>There were twenty-one denied tables on 2026-12-05 — sixteen declared on 2026-12-04 and five more
     * the next day — and all twenty-one passed against staging that afternoon. All twenty-one have since
     * left this list, not because any deny went but because the classes did: {@link #UNNAMEABLE_TABLES}
     * holds every one, with what happened to it.
     *
     * <p>{@code accounting_account_type} was the last, and it was the harder case: it sat in the model not
     * on its own account but through a chain — {@code ItemFamily.account} → {@code AccountingAccount} →
     * this — and the pruning walk is transitive, so no flag on this class could reach it. Cutting
     * {@code ItemFamily.account} took all three out together, which is what happened on 2026-12-05 once
     * the generator learned to drop a dropped class's field rows with it and cutting a foreign key stopped
     * leaving a field that miscompiles.
     *
     * <p><b>So this group measures nothing live, and nothing is left for it to measure.</b> A probe here
     * proves a deny REFUSES a query; there is no longer a denied table a client can name, so there is no
     * such query to send. What stands in its place is not weaker: the compiler refuses the name before the
     * deny list is consulted, and {@code ModelReachabilityCheck} holds every retirement against the loaded
     * model on each CI run — so a class coming back fails the build rather than quietly restoring a probe
     * nobody reinstated. The list is kept, rather than deleted with its last entry, because the day one of
     * those classes returns is the day this group has work again.
     */
    private static final List<Probe> UNUSED_TABLES = List.of();

    /**
     * All twenty-one denials, which stopped being measurable on 2026-12-05, and why that is stronger.
     *
     * <p>Every one of these was a passing probe the day before. The domain model then lost their classes —
     * {@code DomainModelLoader.pruneUnreachableDeprecatedClasses} drops the KBS2 classes marked deprecated
     * that no live class can still reach by a foreign key — and a client cannot name a class the model does
     * not hold. So the deny is no longer what refuses them; the compiler is, before the deny list is
     * consulted at all.
     *
     * <p><b>The probes had to go rather than be left green.</b> {@code REFUSED_FOR_EVERY_CALLER} only HOLDS
     * on {@code Refusal.CLIENT_READ_DENIED}; any other refusal is {@code notEvaluated} — "refused …, not by
     * the deny list, so nothing was proven". Nineteen probes returning that is not a failure and not a
     * pass: it is a suite that still reports 38 steps while measuring 19, which is the exact shape of green
     * this tool exists to refuse.
     *
     * <p><b>The denials themselves stay.</b> Absence is not enforcement. A regenerated snapshot can put a
     * class back — KBS2's {@code system.script} still carries every one of these rows, because KBS2 uses
     * some of them — and on that day the deny is what stands between a client and the table while somebody
     * notices. {@code ModelReachabilityCheck} is what notices: it holds this list against the loaded model
     * and fails if a name here becomes nameable again, or stops being denied.
     *
     * <p>Three of these say something about a person and are worth naming twice:
     * {@code authorization_assignment} (nineteen role grants and who made them),
     * {@code authorization_management} (manager_id and user_id, both NOT NULL foreign keys to person) and
     * {@code session_user} (login-session history no erasure routine reaches).
     */
    private static final List<Unnameable> UNNAMEABLE_TABLES = List.of(
        // The last one to go, and the only one that needed a FIELD cut rather than a class flag: it was
        // two hops from a live field (ItemFamily.account -> AccountingAccount -> this), and the walk is
        // transitive. Deprecating ItemFamily.account in KBS2 took all three classes out at once.
        unnameable("accounting_account_type", "AccountingAccountType",
                   "KBS2's accounting account types; KBS3 has no accounting screens. It was the last"
                   + " denied table a client could still NAME, and so the last thing the live deny probes"
                   + " measured -- which is why this register's arrival emptied UNUSED_TABLES."),
        unnameable("cart_message", "CartMessage",
                   "KBS2's cart messaging, which KBS3's booking flow never adopted."),
        unnameable("cart_message_condition", "CartMessageCondition",
                   "The conditions behind those KBS2 cart messages."),
        unnameable("date_info", "DateInfo",
                   "KBS2's per-event date configuration, 918 rows. Read by KBS3 until 2026-12-05 through"
                   + " DQL stored in ten `filter` rows, which is a reader no grep over the sources could"
                   + " find. The `filter` table can still be written, but such a row would now fail to"
                   + " compile rather than be refused."),
        unnameable("option_condition", "OptionCondition",
                   "KBS2's option conditions, 6,006 rows of booking-form logic KBS3 does not evaluate."),
        unnameable("package_item", "PackageItem",
                   "KBS2 packages. Package itself stays in the model because Rate.package points at it,"
                   + " and stays undenied; only its item join leaves."),
        unnameable("authorization_assignment", "AuthorizationAssignment",
                   "Deprecated KBS3 authorisation: nineteen rows saying which role each managed person"
                   + " holds, and through management_id who granted it. Read by the legacy back-office"
                   + " profile panel until 2026-12-05. While it was readable, any back-office client"
                   + " could read every role grant in the system."),
        unnameable("authorization_management", "AuthorizationManagement",
                   "The table with an edge onto a person that nothing in its name admits: manager_id and"
                   + " user_id are both NOT NULL foreign keys to person, so its nine rows say which named"
                   + " person administers which named person's authorisations. The anonymiser calls it"
                   + " `ids only`, which is true of the columns and misleading about the join."),
        unnameable("authorization_scope", "AuthorizationScope",
                   "Empty, and the one table here that never had a reader at all."),
        unnameable("bookable_period", "BookablePeriod",
                   "Deprecated booking configuration, empty in production. Its Java entity class and"
                   + " BookablePeriodImpl.ProvidedFactory still exist and are used as a TYPE by"
                   + " modality-booking-frontoffice-bookingpage; registering a factory for a class the"
                   + " model no longer holds is harmless, and was proved so rather than assumed."),
        unnameable("session_agent", "SessionAgent",
                   "A session model no KBS3 code reads or writes — and NOT mere bookkeeping: this one"
                   + " holds user-agent strings, which are device fingerprints."),
        unnameable("session_application", "SessionApplication",
                   "One of the five session_* tables of that same deprecated model. No KBS3 code reads or"
                   + " writes it; it is denied as part of the group rather than on its own account."),
        unnameable("session_connection", "SessionConnection",
                   "The same group again. Denied with the other four because a session model is only as"
                   + " closed as its least closed table, and session_user is the one that names people."),
        unnameable("session_process", "SessionProcess",
                   "The last of the five, and the same reasoning: unread and unwritten by KBS3, closed as"
                   + " part of the group rather than because this table alone discloses anything."),
        unnameable("session_user", "SessionUser",
                   "The same deprecated session model, and an edge onto a person:"
                   + " session_user_user_id_fkey references person(id), so these rows are login-session"
                   + " history. No erasure routine reaches them."),
        unnameable("tag", "Tag",
                   "A tagging feature that was never finished; empty. Every `Tag` in the client sources"
                   + " is a Lucide icon or a JSX tag variable."),
        unnameable("tagged", "Tagged",
                   "The other half of that unfinished tagging; empty."),
        unnameable("lt_test_event", "LtTestEvent",
                   "KBSX load-test residue — KBS3 experimental, not KBS2 — and 10,209 rows of it."),
        unnameable("lt_test_set", "LtTestSet",
                   "The set those load-test events belonged to."),
        unnameable("metrics", "Metrics",
                   "Deprecated telemetry, 82,746 rows and the largest table on the deny list. The back"
                   + " office's /monitor page asks the server's monitoring addresses instead."),
        // THE TWENTIETH, and the only one that did not arrive with the 2026-12-05 batch. Driver was the
        // last denied table a client could still name that says anything about a person, and it stayed
        // nameable for a reason that was an accident rather than a decision: KBS2 had never marked it
        // deprecated, so the pruning walk never considered it. Marking the class deprecated in KBS2's
        // own metadata is all it took -- the flag's only effect inside KBS2 is a strikethrough in its
        // Development tree (TextCellRenderer), so nothing there changes behaviour.
        unnameable("driver", "Driver",
                   "KBS2's drivers: person_id plus three booleans over 45 rows, so it said which of 45"
                   + " named people drive and which of them manage. It was the last of the three"
                   + " person-revealing tables on the deny list that a client could still name; the"
                   + " other two, session_user and authorization_management, went on 2026-12-05."));

    /**
     * The denied columns kept out of the model on purpose, so that DQL cannot name them. Unlike the tables above
     * they never had a probe: the field was left out from the start, and the deny is for the day somebody adds it.
     */
    private static final List<Unnameable> UNNAMEABLE_COLUMNS = List.of(
        unnameableColumn("resource.door_code", "Resource.doorCode",
                         "The code that opens a room's door (V0199). Two endpoints read and write it, for a desk or"
                         + " room manager of the room's own centre; the field is in no domain model on purpose."));

    // ===== the other half: reads no declared rule forbids, which must still answer ===============

    /**
     * Without this, a deny that had widened to the whole table would read as three probes passing harder.
     *
     * <p>{@code frontend_account} is denied by COLUMN and not as a table, deliberately: a column a
     * legitimate screen reads cannot simply be denied, and the sign-in path reads the rest of this one.
     *
     * <p><b>A refusal here has two causes and they are not the same news.</b> The deny list reaching the
     * whole table is one. The other is read-scope work landing on {@code FrontendAccount} — it is a
     * {@code CLOSED_ROOT} for a caller with NO session already, so a run whose session has lapsed is
     * refused here and nowhere else in this group, which is exactly why the verdict says which refusal it
     * was rather than only that there was one.
     */
    public static final Probe ACCOUNT_TABLE_STILL_READABLE = served(
        "account-table-still-readable",
        "That the frontend_account denies are COLUMN-scoped: the table itself still answers a signed-in"
        + " caller. Without this pair, a deny that had widened to the whole table would show up as the"
        + " three column probes passing, which is the direction none of them can see.",
        "select count(1) as n from FrontendAccount");

    /**
     * The sanctioned shape, bound to a value that matches nothing — see {@link #MADE_UP_TOKEN}.
     *
     * <p>This is what {@code denyColumnExceptEqualityMatch} MEANS, and nothing proves it live. The walk
     * allows a capability column as the operand of an equality against a bound parameter, in a
     * {@code where}, and nowhere else; everything else about the column is refused. An exception that
     * stopped excepting refuses every invitee presenting their emailed link, which is not a leak but an
     * outage — and fifteen hours of precisely that is why this rule spent 36 days paused.
     */
    public static final Probe INVITATION_TOKEN_STILL_TESTABLE = new Probe(
        "invitation-token-still-testable",
        "That a capability token may still be TESTED: an equality against a bound parameter compiles and"
        + " is answered, which is what presenting an emailed invitation link does. Bound to a made-up"
        + " value on purpose — a parameter matching nothing proves the statement was served just as well,"
        + " and a real token on a command line is a credential in a shell history.",
        Probe.Coverage.BY_DESIGN,
        null,
        false,
        "select count(1) as n from Invitation where token = $1",
        List.of(MADE_UP_TOKEN),
        null,
        List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS),
        false,
        Map.of(MADE_UP_TOKEN, MADE_UP_TOKEN_VALUE));

    /**
     * Watched as a CAPABILITY rather than flat, and the probe has to match the rule it is evidence for.
     *
     * <p>The front office reaches {@code /pay-cart/:cartUuid} by looking a cart up BY the uuid, so the
     * only enforced rule this column could ever take is {@code denyColumnExceptEqualityMatch} — which is
     * why a FLAT read is the shape that would be refused the day somebody promotes the watch, and why
     * this probe uses one. An equality test would go on passing through the promotion and prove nothing.
     */
    public static final Probe CART_UUID_WATCHED = watchedButServed(
        "cart.uuid",
        "cart-uuid-watched-not-denied",
        "That cart.uuid is WATCHED and not denied: a flat read of it still answers. The day this refuses,"
        + " somebody has promoted the watch to an enforced rule — and the back office builds pay-cart"
        + " links from this column today, so that promotion is a broken screen until it has another way.",
        "select count(1) as n from Cart where uuid != null");

    /**
     * The watch most likely to be promoted next, which is what makes a standing probe worth having.
     *
     * <p>Watched 2026-11-25 with the intention of denying it flat once a week has passed with no line. A
     * booking's composed letter carries its {@code [yourCart]} link, which is a bearer token for the
     * booking, so reading a mail is holding one. When the deny lands this probe goes red BY DESIGN: the
     * answer is to reclassify it as a {@link Invariant#REFUSED_FOR_EVERY_CALLER} probe in the same change
     * as the deny, not to delete it.
     */
    public static final Probe MAIL_CONTENT_WATCHED = watchedButServed(
        "mail.content",
        "mail-content-watched-not-denied",
        "That mail.content is WATCHED and not denied: it still answers. A composed letter carries the"
        + " booking's [yourCart] bearer link, so this one is meant to be denied flat — when it is, this"
        + " probe becomes a refusal probe in the same change rather than being deleted. Asked of the back"
        + " office only: Mail is a `bo` class, so the front-office tier refuses a member the whole table"
        + " before the watch is reached, and that refusal is the tier's, not this column's.",
        "select count(1) as n from Mail where content != null",
        Audience.BACK_OFFICE);

    /**
     * Every refusal probe under the {@code ClientReadDenyList} key of the declaration it measures.
     *
     * <p>Read by {@code ClientReadDenyProbeCheck} against {@code ClientReadSecrets.declare()} itself, in
     * both directions: a declaration with no probe, and a probe naming a declaration that no longer
     * exists, each fail. {@code declare()} is the authority; this is what is held against it.
     */
    public static Map<String, Probe> deniedByDeclaration() {
        return Map.copyOf(DENIED);
    }

    /** The watched columns that carry a probe — the two whose promotion would break a live reader. */
    public static Map<String, Probe> watchedByDeclaration() {
        return Map.copyOf(WATCHED);
    }

    /**
     * What this build declares about ONE SQL column: the probe over the deny that reaches it, or null
     * where nothing denies it.
     *
     * <p>The table is asked first and on purpose. {@code denyTable} is checked in
     * {@code getDomainClassSqlTableName}, before the compiler has looked at a column at all, so every
     * column of a denied table is refused by a rule that never names it — and a lookup that only tried
     * {@code table.column} would report {@code magic_link.token} as readable.
     *
     * <p><b>It answers for the catalogue, not for a server.</b> The catalogue is held against
     * {@code ClientReadSecrets.declare()} by {@code ClientReadDenyProbeCheck} every CI run, so it
     * cannot drift from what this build declares; what it cannot tell you is whether the deployment
     * you are pointed at is running that declaration. On 2026-10-30 one was not. That is what the
     * probes above are for, and a caller drawing this as a padlock owes its reader the difference.
     */
    public static Probe denialOf(String table, String column) {
        if (table == null)
            return null;
        Probe wholeTable = DENIED.get(table);
        if (wholeTable != null)
            return wholeTable;
        return column == null ? null : DENIED.get(table + "." + column);
    }

    // There is deliberately no watchOf(table, column) beside it. WATCHED holds the TWO watches that
    // carry a probe, out of the ten columns ClientReadSecrets observes, because a watch only needs a
    // probe where promoting it would break a live reader. A lookup over it would answer "not watched"
    // for smtp_account.username, which is watched -- the shape of wrong that is worst in a reference,
    // being wrong exactly where somebody trusts it. A caller wanting the watch list needs the
    // declaring file, not this catalogue.

    /** The denied tables and columns with no probe, because the model holds nothing that could name them. */
    public static Map<String, Unnameable> unnameableByDeclaration() {
        return Map.copyOf(UNNAMEABLE);
    }

    /** The tables among them, in the order {@code ClientReadUnusedTables} denies them. */
    public static List<Unnameable> unnameableTables() {
        return UNNAMEABLE_TABLES;
    }

    /**
     * Every probe in this group, in the order a run should read them.
     *
     * <p>The secrets first, then the unused tables that are still nameable, then the reads that must
     * still answer — so
     * a run reads as the two declaring files do, and the pairs that catch a rule which has grown too wide
     * come last rather than being buried in the middle of a long refusal list.
     */
    public static List<Probe> all() {
        List<Probe> secrets = List.of(MAGIC_LINK_TABLE, GATEWAY_PARAMETER_TABLE,
                                      ACCOUNT_PASSWORD, ACCOUNT_SALT, ACCOUNT_RESET_TOKEN, SMTP_PASSWORD,
                                      PUSH_AUTH_KEY, PUSH_P256DH_KEY, BUNNY_API_KEY, ROOM_SETUP_NOTE,
                                      INVITATION_TOKEN, PUSH_ENDPOINT, ARRIVAL_TOKEN,
                                      PROPOSAL_ACTION_TOKEN);
        List<Probe> served = List.of(ACCOUNT_TABLE_STILL_READABLE, INVITATION_TOKEN_STILL_TESTABLE,
                                     CART_UUID_WATCHED, MAIL_CONTENT_WATCHED);
        List<Probe> all = new java.util.ArrayList<>(secrets);
        all.addAll(UNUSED_TABLES);
        all.addAll(served);
        return List.copyOf(all);
    }

    private ClientReadDenyProbes() {
    }
}
