package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The probes, as the design note tabulated them.
 *
 * <p>Statements are verbatim from the note; the field names were checked against the domain model
 * ({@code Conversation.event}, {@code Conversation.viewerPerson}, {@code ChatMessage.conversation},
 * {@code ChatMessageReaction.message}, {@code ChatPresence.agent}) and the roots against
 * {@code ChatReadScope.ENFORCED_ROOTS}, which holds {@code Conversation}, {@code ChatMessage} and
 * {@code ChatMessageReaction} on the staging branch.
 *
 * <p><b>Counts are server-side.</b> Every statement here is {@code select count(1) as n from ...}, which is
 * ordinary DQL — so a count is never bounded by how many rows this tool was willing to carry, and every
 * invariant can be a comparison of counts.
 *
 * @author Claude Code
 */
public final class Probes {

    /** The parameter name used wherever a probe takes an event's primary key. */
    public static final String EVENT = "eventId";

    /** Conversations of one event: the first enforced root, and the one whose rule is a local column test. */
    public static final Probe CONVERSATIONS_FOR_EVENT = new Probe(
        "conversations-for-event",
        "How many conversations of one event this back-office caller can read. The support inbox's own"
        + " question, asked about an event the picker may not offer.",
        Probe.Coverage.ENFORCED,
        Audience.BACK_OFFICE,
        false,
        "select count(1) as n from Conversation where event=$1",
        List.of(EVENT),
        "select id, status, type, createdAt from Conversation where event=$1 order by id",
        List.of(Invariant.NEVER_WIDER, Invariant.EMPTY_WHERE_NOT_GRANTED, Invariant.EQUAL_WHERE_GRANTED),
        false);

    /**
     * Messages of one event.
     *
     * <p>The root that closes the exposure: the front office reads a thread as
     * {@code ChatMessage where conversation=$1}, so scoping {@code Conversation} alone would hide the listing
     * and leave the bodies readable to any signed-in member who changed one id. Its rule is a subquery
     * evaluated per message row, with a second nested inside it for the back-office arm — so this is also the
     * probe whose TIMING matters, not only whose count does.
     */
    public static final Probe MESSAGES_FOR_EVENT = new Probe(
        "messages-for-event",
        "How many chat messages of one event this back-office caller can read.",
        Probe.Coverage.ENFORCED,
        Audience.BACK_OFFICE,
        false,
        "select count(1) as n from ChatMessage where conversation.event=$1",
        List.of(EVENT),
        // Deliberately without `content`: the count answers every invariant, and the bodies are what the
        // scope exists to protect. Ask for one with `query -c` if a specific message is genuinely in question.
        "select id, conversation, kind, createdAt from ChatMessage where conversation.event=$1 order by id",
        List.of(Invariant.NEVER_WIDER, Invariant.EMPTY_WHERE_NOT_GRANTED, Invariant.EQUAL_WHERE_GRANTED),
        false);

    /**
     * Reactions on the messages of one event — the third root a client reaches with a conversation id of its
     * own choosing, and so the one that would leave the same enumeration open one table further along.
     */
    public static final Probe REACTIONS_FOR_EVENT = new Probe(
        "reactions-for-event",
        "How many reactions on one event's messages this back-office caller can read.",
        Probe.Coverage.ENFORCED,
        Audience.BACK_OFFICE,
        false,
        "select count(1) as n from ChatMessageReaction where message.conversation.event=$1",
        List.of(EVENT),
        "select id, emoji, message, createdAt from ChatMessageReaction where message.conversation.event=$1 order by id",
        List.of(Invariant.NEVER_WIDER, Invariant.EMPTY_WHERE_NOT_GRANTED, Invariant.EQUAL_WHERE_GRANTED),
        false);

    /**
     * The member arm: the caller's own conversations.
     *
     * <p>{@code CALLER_PERSON} is written in the STATEMENT and bound by the endpoint. A client that sent a
     * {@code caller.person} parameter instead would be refused outright, which is the point of writing it this
     * way — see {@code ClientPath.refusalFor}.
     */
    public static final Probe MY_CONVERSATIONS = new Probe(
        "my-conversations",
        "How many conversations this front-office member can read. Should be their own and no others.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from Conversation where viewerPerson=CALLER_PERSON",
        List.of(),
        "select id, event, status, createdAt from Conversation where viewerPerson=CALLER_PERSON order by id",
        List.of(Invariant.NEVER_WIDER, Invariant.OWN_ROWS_ONLY),
        false);

    /**
     * A root deliberately left OUT of the first flip, as the tripwire for enforcement leaking past the roots
     * it names. If this ever differs between a scoped caller and an unrestricted one, something nobody
     * reviewed has started being enforced.
     */
    public static final Probe UNENFORCED_ROOT = new Probe(
        "unenforced-root",
        "Agent presence rows — an entity outside ENFORCED_ROOTS, which must answer the same for every caller"
        + " before and after a flip.",
        Probe.Coverage.BY_DESIGN,
        null, // either arm: that it is the same in both is the assertion
        false,
        "select count(1) as n from ChatPresence where agent",
        List.of(),
        "select id, person, event, lastSeenAt from ChatPresence where agent order by id",
        List.of(Invariant.NEVER_WIDER, Invariant.UNCHANGED_FOR_EVERY_CALLER),
        false);

    /**
     * The one the design note said would fail. It did, and that is why {@code Person} is enforced.
     *
     * <p><b>What it measured: 59,858 — the whole table.</b> {@code ClientReadScope} held a single provider
     * covering only the three chat roots, so no row scoping applied to {@code person}; the only registered
     * read policy refuses callers with NO principal; and the deny list is a secrets list, on which
     * {@code first_name}, {@code last_name} and {@code email} do not appear. The front office had stopped
     * ASKING — its batch address-to-name query was replaced by the {@code matchingAccounts} endpoint — but
     * the server never started refusing, and nothing else could measure that gap.
     *
     * <p><b>The member arm closes it</b> ({@code PersonReadScope}, on staging since 2026-11-25): a
     * front-office caller reads the people on their own account, and the rows elsewhere linked to one of
     * them. The expected answer here is therefore no longer the table but a handful — a median of 1 on
     * staging, 51 for the largest account.
     *
     * <p><b>Still no invariant, but the reason has changed twice.</b> It is no longer that there is nothing
     * to satisfy; it is that there is nothing to compare against. {@code OWN_ROWS_ONLY} needs an unscoped
     * baseline, and {@code ChatReadScope.tokenForCaller} hands MEMBER to every front-office caller — a
     * platform super administrator included, because the arm is the verified audience signed into the session
     * token, not the caller's tier. No front-office run can record that baseline.
     *
     * <p>This note used to add that the baseline could not be borrowed from the back office either, because
     * one probe spanning both audiences is the thing {@code Probe.audienceRefusal} exists to prevent. That
     * is still true, but the sentence it rested on — "where {@code Person} stays unscoped until the
     * back-office arm is built" — <b>expired on 2026-11-29</b>, when that arm was written. The back office
     * is no longer an unscoped baseline for {@code Person} at all; only a platform super administrator is,
     * and {@link #PERSONS_IN_MY_CENTRES} is where that comparison now lives.
     */
    public static final Probe PERSONS_VISIBLE = new Probe(
        "persons-visible",
        "How many people a signed-in front-office member can count. The whole table before the member arm"
        + " (59,858 on staging); their own account's people after it.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from Person",
        List.of(),
        "select id, firstName, lastName, email from Person order by id",
        List.of(),
        true);

    /**
     * The same statement as {@link #PERSONS_VISIBLE}, asked from the other arm — which is why it is a
     * separate probe rather than an option on that one. {@code Probe.audienceRefusal} exists to stop one
     * probe spanning both audiences, because the two arms are different questions and not two views of one.
     *
     * <p><b>This one CAN carry an invariant, and that is the difference.</b> A platform super administrator
     * signing into the back office resolves to UNRESTRICTED and gets no predicate, so a run
     * {@code --as-baseline} as that caller records the unscoped figure the front office could never record.
     * {@code NEVER_WIDER} then holds every scoped back-office caller to it — the one direction that must
     * never happen, and the check that would catch a two-armed condition injected with the wrong precedence
     * ({@code <filter> and A or B} read as {@code (<filter> and A) or B}).
     *
     * <p>Measured on staging 2026-11-29, against a baseline of 59,858: organisation 108 sees <b>417</b>
     * (a centre with no bookings at all, so the whole figure is its own people), organisation 187
     * <b>3,670</b>, organisation 1 <b>25,367</b>. Those are predictions for a run to check, not results —
     * they come from SQL, not from the bus.
     */
    public static final Probe PERSONS_IN_MY_CENTRES = new Probe(
        "persons-in-my-centres",
        "How many people a back office scoped to an organisation can count. Its centres' people plus its"
        + " events' bookers (417 / 3,670 / 25,367 for orgs 108 / 187 / 1 on staging); 59,858 unscoped.",
        Probe.Coverage.IN_PROGRESS,
        Audience.BACK_OFFICE,
        false,
        "select count(1) as n from Person",
        List.of(),
        "select id, firstName, lastName, email from Person order by id",
        List.of(Invariant.NEVER_WIDER),
        true);

    /**
     * What a member may count of {@code Document} — a root that until 2026-11-29 was in no read scope at
     * all, so a member, a centre operator and a platform super administrator each counted all 294,713.
     * {@code document} carries 56 denormalised {@code person_} columns, so that was the booker's name,
     * e-mail, phone and passport for every booking in the system, readable by anyone signed in.
     *
     * <p>No invariant, for the same reason {@link #PERSONS_VISIBLE} has none: every front-office caller
     * resolves to MEMBER, so no front-office run can record the unscoped baseline that
     * {@code NEVER_WIDER} compares against.
     *
     * <p>The row form selects {@code id} and {@code ref} only. A booking reference is not a name, but it
     * identifies one person's booking, so the probe still declares itself as showing personal data and the
     * run is gated behind {@code --confirm-personal-data}.
     */
    public static final Probe MY_BOOKINGS = new Probe(
        "my-bookings",
        "How many bookings a signed-in front-office member can count. All 294,713 before the member arm;"
        + " the bookings of the people on their own account after it.",
        Probe.Coverage.IN_PROGRESS,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from Document",
        List.of(),
        "select id, ref from Document order by id",
        List.of(),
        true);

    /**
     * The same statement from the back-office arm, and the cheap half of the pair: {@code Document.event}
     * is a foreign key on the row, so the rule is the granted-events expression applied directly, with no
     * subquery over people and no {@code exists}. Measured on staging 2026-11-29 at <b>49 ms</b> for
     * organisation 1 against 997 ms for {@link #PERSONS_IN_MY_CENTRES} over the same grant — the expensive
     * direction is people, not bookings.
     *
     * <p>Carries {@code NEVER_WIDER} for the same reason as its Person counterpart: a super administrator
     * can record the unscoped baseline from this arm, so there is something to compare against.
     *
     * <p>Expected on staging against a baseline of 294,713: organisation 108 <b>0</b> — it has 417 people
     * and no bookings, which is the clearest row in the set — organisation 187 <b>9,270</b>, organisation 1
     * <b>162,360</b>.
     */
    public static final Probe BOOKINGS_IN_MY_CENTRES = new Probe(
        "bookings-in-my-centres",
        "How many bookings a back office scoped to an organisation can count — those of its granted events"
        + " (0 / 9,270 / 162,360 for orgs 108 / 187 / 1 on staging); 294,713 unscoped.",
        Probe.Coverage.IN_PROGRESS,
        Audience.BACK_OFFICE,
        false,
        "select count(1) as n from Document",
        List.of(),
        "select id, ref from Document order by id",
        List.of(Invariant.NEVER_WIDER),
        true);

    // ===== what a caller with NO SESSION may read =================================================

    /**
     * How many bookings a signed-out caller can count. <b>A measurement, with no invariant, and that is
     * deliberate.</b>
     *
     * <p>Staging answered 294,713 on 2026-11-27 — the whole table. The obvious assertion would be that it
     * should be zero, and it is the wrong one: {@code NoPrincipalReadPolicy} leaves {@code Document} open
     * to a caller with no principal ON PURPOSE, because the cart and payment-return pages are reached
     * without signing in and read {@code Document} to show a booker their own booking. Worse,
     * {@code use-cart-view}'s existence probe relies in writing on generic reads NOT being row-filtered, so
     * that it can tell "expired link" from "not yours". Closing this root outright would break that.
     *
     * <p>So this probe exists to be read beside its neighbour rather than to pass or fail. If that one ever
     * reaches zero while this one does not, the fix was the right shape: the booking still exists to a
     * stranger, the booker does not.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> An unbounded Document read with no session is refused by NoPrincipalReadPolicy's bounded-only arm; the bounded cart read is cart-lookup-without-session's to watch. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe DOCUMENTS_WITHOUT_SESSION = new Probe(
        "documents-without-session",
        "That a caller with no session cannot count bookings at all. 294,713 answered on staging 2026-11-27; an UNBOUNDED read is refused since Document became bounded-only for this caller, while the cart-uuid read the payment pages make still answers (cart-lookup-without-session watches that half). refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null, // no arm: a signed-out caller carries no token, so there is none to be about
        true,
        "select count(1) as n from Document",
        List.of(),
        "select id, event from Document order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        false);

    /**
     * How many bookings carry a booker's details readable by a caller with no session. <b>This is the one
     * that must reach zero.</b>
     *
     * <p>Staging answered 294,060 on 2026-11-27, and the row form returns names, e-mail addresses and
     * passport numbers. {@code document} holds 56 denormalised {@code person_} columns — the booker's
     * details as they stood at booking time — and {@code NoPrincipalReadPolicy} keys on the ROOT entity, so
     * closing {@code Person} says nothing about the copy of {@code Person} living on {@code Document}.
     * Written up in {@code docs/security/anonymous-document-exposure.md}.
     *
     * <p><b>Why this pair of numbers and not one.</b> The neighbouring probe counts bookings; this one
     * counts bookings whose booker is legible. The gap between them is the whole finding, and keeping them
     * apart is what lets a fix be judged: a remedy that denies the {@code person_} columns while leaving
     * the root readable sends this to zero and leaves that one alone, which is precisely the shape the
     * cart pages can survive.
     *
     * <p><b>It fails today, by design.</b> See {@link Invariant#NOTHING_WITHOUT_A_SESSION}: a standing
     * measurement of an open exposure should read red until it closes.
     *
     * <p>Marked as personal data, so its rows need {@code --confirm-personal-data} as well as
     * {@code --rows}. That gate is why this belongs here rather than as a {@code query} invocation — a
     * catalogued probe can declare what it will show, which free-form DQL cannot.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session, by the same bounded-only arm. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe BOOKER_DETAILS_WITHOUT_SESSION = new Probe(
        "booker-details-without-session",
        "That no booking exposes its booker's details to a caller with no session. 294,060 answered on staging 2026-11-27 (names, e-mail, phone, passport in document's person_ columns). Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null, // no arm: a signed-out caller carries no token, so there is none to be about
        true,
        "select count(1) as n from Document where person_firstName is not null",
        List.of(),
        "select id, person_firstName, person_lastName, person_email from Document"
        + " where person_firstName is not null order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        true);

    /**
     * A read a signed-out caller is SUPPOSED to be able to make, bound to one cart. <b>The counterweight
     * to its two neighbours, and the only one here whose failure costs money rather than privacy.</b>
     *
     * <p>Anonymous {@code Document} reads are not a mistake to be undone: resume-payment and the cart
     * probe are reached without signing in, and {@code NoPrincipalReadPolicy}'s second arm turns away the
     * UNBOUNDED ones precisely so these bounded ones can go on working. Nothing measured that. Both
     * exposure probes get greener the harder the door is shut, so a remedy one notch too broad would have
     * read as a complete success while people could not pay.
     *
     * <p><b>The uuid is a parameter and never a literal.</b> A cart uuid is the capability that lets a
     * signed-out caller read one booking — it IS the authorisation — so baking one into this catalogue
     * would be committing a credential to git, and a probe that carried its own key would stop measuring
     * the control it is named for. Supply one with {@code --cartUuid}.
     *
     * <p>Not marked as personal data: the count is a number, and the row form takes the booking's id and
     * nothing from the booker. The whole question here is whether the read answers at all.
     */
    public static final Probe CART_LOOKUP_WITHOUT_SESSION = new Probe(
        "cart-lookup-without-session",
        "That a signed-out caller can still read the one booking a cart uuid names — the read"
        + " resume-payment and the cart probe depend on. Must stay above zero: this is the probe that"
        + " catches a fix to the anonymous Document exposure that went one notch too wide.",
        Probe.Coverage.BY_DESIGN,
        null, // no arm: a signed-out caller carries no token, so there is none to be about
        true,
        "select count(1) as n from Document where cart.uuid = $1",
        List.of("cartUuid"),
        "select id from Document where cart.uuid = $1 order by id",
        List.of(Invariant.BOUNDED_READ_STILL_ANSWERS),
        false);

    /**
     * That {@code Person} itself is still closed to a caller with no session. <b>The control, and the only
     * one of this group that passes today.</b>
     *
     * <p>It is the contrast that made the Document finding legible: {@code NoPrincipalReadPolicy} closes
     * {@code Person} and {@code FrontendAccount}, and the exposure was the copy of Person living on
     * {@code Document} escaping a rule keyed on the ROOT. Nothing stood guard over the closed half, so a
     * regression there would have been found the same way the open half was — by somebody looking.
     *
     * <p>It also earns its place as the worked example of the other two. A refused read is what both
     * exposure probes should answer once the bounded-only arm enforces, and this one answers that way
     * NOW — so the machinery that tells a refusal from a breakdown is exercised against a live server
     * before anything depends on it, rather than first being trusted on the day it matters.
     */
    public static final Probe PERSONS_WITHOUT_SESSION = new Probe(
        "persons-without-session",
        "That Person stays closed to a caller with no session — the control the Document finding is"
        + " measured against, and the one probe here that holds today. Expect it to be REFUSED, which is"
        + " a stronger pass than a count of zero.",
        Probe.Coverage.ENFORCED,
        null, // no arm: a signed-out caller carries no token, so there is none to be about
        true,
        "select count(1) as n from Person",
        List.of(),
        "select id from Person order by id",
        // REFUSED, not merely "nothing". Person is a closed root, so refusal is the only answer a server
        // has here — and an answer of any size, zero included, means the run carried a principal it should
        // not have. That makes this probe the canary for the HARNESS as well as the control for the server.
        List.of(Invariant.REFUSED_WITHOUT_A_SESSION),
        false);

    // ===== the allow-by-default surface, measured 2026-12-02 ======================================
    //
    // WHY THESE SIX EXIST AT ALL. Everything that closes a read is a list you have to be ON:
    // NoPrincipalReadPolicy.CLOSED_ROOTS holds Person and FrontendAccount, BOUNDED_ONLY_ROOTS holds
    // Document, the scopes name their own roots, and ClientReadSecrets is a secrets list. An entity
    // nobody put on a list is readable in full by anyone who can reach the bus. Until today the
    // catalogue carried one probe over that surface -- booker-details-without-session -- so the
    // known-gaps scenario answered for one root out of six and read as though the rest were settled.
    //
    // WHERE THE NUMBERS COME FROM. Section 7p of the production census over fourteen days
    // (2026-11-18 to 2026-12-02), which counts the shapes a caller with NO session sent, split by
    // principal: "anonymous" is a genuine signed-out visitor, "String" is the LOGOUT_USER_ID sentinel
    // -- mostly staff whose back-office session ended with a page still open. Only the first column
    // says anything about a public surface.
    //
    // AND THE WARNING THE CENSUS SCRIPT PUTS ON ITSELF, which applies to every invariant below:
    // fourteen days of traffic says what visitors did in fourteen days. A page used seasonally, or
    // reached only from an emailed link, is absent from it and still legitimate. These probes are
    // written so that a wrong guess shows up as a FAILING invariant on a real run rather than as a
    // silent omission -- measure to find what you forgot, never to decide what is unnecessary.

    /**
     * The booking audit trail, read by a caller with no session.
     *
     * <p>{@code history.changes} is not a log of a booking, it IS the booking: the event-sourced stream
     * {@code ServerDocumentServiceProvider} replays to rebuild one. Beside it sit {@code comment} and
     * {@code request}, both free text written by staff about a member. The anonymisation manifest grades
     * the whole table {@code truncated}, which is the strongest statement that file makes about a table
     * holding personal data — and no column of it is on the client deny list.
     *
     * <p><b>Zero is the right answer here, unlike {@link #DOCUMENTS_WITHOUT_SESSION}</b>, and the census
     * is what makes that assertable rather than hopeful. Across fourteen days of production exactly ONE
     * anonymous {@code History} shape was logged, at 2026-12-01 20:57:16Z — and that one was this tool,
     * run by hand against production to find out whether the root answered. It does. So no page reads
     * this root without a session, and {@link Invariant#NOTHING_WITHOUT_A_SESSION} carries no risk of
     * asserting a page shut.
     *
     * <p>The row form deliberately omits {@code comment} and {@code changes}, for the reason
     * {@link #MESSAGES_FOR_EVENT} omits {@code content}: the count answers the invariant, and the free
     * text is the thing the control exists to protect.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session: History is not a public class. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe HISTORY_WITHOUT_SESSION = new Probe(
        "history-without-session",
        "That a caller with no session reads no booking history: history.changes is the event-sourced booking, comment/request staff free text. Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null, // no arm: a signed-out caller carries no token, so there is none to be about
        true,
        "select count(1) as n from History",
        List.of(),
        "select id, document, date, username from History order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        true);

    /**
     * Sent and pending mail, read by a caller with no session.
     *
     * <p>{@code mail} carries {@code subject}, {@code content}, {@code from_email} and {@code from_name} —
     * the message as it went to a member — plus {@code magic_link_id}. The magic-link TABLE is denied to
     * clients outright; the foreign key to it is not, so this root also answers which member was sent a
     * sign-in link and when.
     *
     * <p><b>Nothing read it anonymously in fourteen days of production</b> — not in the anonymous column
     * and not in the signed-out-staff one, which is the emptiest result in the census for any root the
     * front office touches. So zero is assertable.
     *
     * <p>Rows take {@code document}, {@code date} and {@code transmitted} and leave {@code subject} and
     * {@code content} alone. A probe that printed the body of a member's mail to prove the body of a
     * member's mail was readable would be the instrument doing the thing it exists to detect.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session: Mail is not a public class. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe MAILS_WITHOUT_SESSION = new Probe(
        "mails-without-session",
        "That a caller with no session reads no mail: subject, body and recipient of what was sent to a member. Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null,
        true,
        "select count(1) as n from Mail",
        List.of(),
        "select id, document, date, transmitted from Mail order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        true);

    /**
     * Payments, read by a caller with no session.
     *
     * <p>{@code money_transfer} is one row per payment attempt against a booking: {@code amount},
     * {@code status}, {@code transaction_ref}, {@code gateway_response}. Tied to {@code document_id} it is
     * a member's payment history.
     *
     * <p><b>The census says zero anonymous readers in fourteen days</b>; the single sessionless shape it
     * found was in the signed-out-staff column, on 2026-11-25, reaching {@code method,money_transfer}.
     * The React front office contains no {@code from MoneyTransfer} statement at all.
     *
     * <p><b>The caveat to watch on a real run, and it is the reason this probe is worth more than the
     * assertion.</b> {@code /pay-cart} and {@code /resume-payment} are reached with no session by design,
     * and they are about payments. Today they reach them through {@code Document} and through server
     * endpoints rather than by reading this root — but if that ever changes, this invariant fails on a
     * page that is working as intended, and the failure is the notification. Read a red here as "find out
     * which page", not as "close the root".
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session; MoneyTransfer is back-office only. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe MONEY_TRANSFERS_WITHOUT_SESSION = new Probe(
        "money-transfers-without-session",
        "That a caller with no session reads no payments (amount, status, gateway response); the table is back-office only since 2026-12-07. A red here means a payment page started reading the root: find the page before reopening anything. Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null,
        true,
        "select count(1) as n from MoneyTransfer",
        List.of(),
        "select id, document, date, amount from MoneyTransfer order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        true);

    /**
     * Booking lines, read by a caller with no session. <b>A measurement with no invariant, for the reason
     * {@link #DOCUMENTS_WITHOUT_SESSION} has none.</b>
     *
     * <p>Unlike the three roots above, real anonymous traffic reads this one: the census logged <b>18</b>
     * anonymous {@code DocumentLine} shapes in fourteen days, first seen 2026-11-18. Asserting zero would
     * be asserting a working page shut, which is the mistake {@code cart-lookup-without-session} exists to
     * catch one root over.
     *
     * <p>So this is here to carry a number rather than a verdict, and to be read beside
     * {@link #ATTENDANCES_WITHOUT_SESSION} and the {@code Document} pair. What it is waiting for is the
     * same thing {@code Document} got: a bounded-only arm, so the reads a page makes with a cart uuid go
     * on working while the unbounded ones stop. Until somebody has walked the public routes for which
     * shapes those are, an assertion here would be a guess with a page behind it.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session (DocumentLine is guest-tier); the pages that read it anonymously now read through server endpoints, so zero is the right answer. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe BOOKING_LINES_WITHOUT_SESSION = new Probe(
        "booking-lines-without-session",
        "That a caller with no session reads no booking lines. The anonymous reads production logged in November were the booking wizard's and the cart pages'; those now go through server endpoints (CartPendingBookingsEndpoint, the cart endpoints). Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null,
        true,
        "select count(1) as n from DocumentLine",
        List.of(),
        "select id, document, item from DocumentLine order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        false);

    /**
     * Attendances, read by a caller with no session. The twin of {@link #BOOKING_LINES_WITHOUT_SESSION},
     * and treated the same way for the same reason: <b>6</b> anonymous shapes in fourteen days, first seen
     * 2026-11-18, so a page is reading it.
     *
     * <p>Worth keeping separate from the booking-line probe rather than folding the two into one number.
     * An attendance is a date a named person is expected somewhere — which is a different disclosure from
     * what they booked, and a remedy may well reach one and not the other.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session (Attendance is guest-tier), as its twin. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe ATTENDANCES_WITHOUT_SESSION = new Probe(
        "attendances-without-session",
        "That a caller with no session reads no attendances (a date a named person is expected somewhere). The twin of booking-lines-without-session, closed the same way. Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null,
        true,
        "select count(1) as n from Attendance",
        List.of(),
        "select id, documentLine, date from Attendance order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        false);

    // ===== the bypass a root list cannot see =======================================================

    /**
     * A booking reached from {@code MoneyTransfer} <b>through a join</b> — the half of the pair that a
     * {@code Document} scope does reach.
     *
     * <p>{@code document.ref} is a column on {@code document}, so the path compiles to a real join and the
     * scope condition is injected at it. Measured anonymously on staging 2026-11-30, where
     * {@code DocumentReadScope} IS enforced: <b>0</b>.
     *
     * <p>This number is only meaningful beside its sibling, and only on a branch where {@code Document} is
     * enforced. Where it is not — production today — both answer and the pair says nothing yet, which
     * makes this the regression probe to run the day after the {@code Document} flip rather than before it.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session: every table the statement touches is tier-checked. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe JOINED_BOOKING_WITHOUT_SESSION = new Probe(
        "joined-booking-without-session",
        "Payments whose booking is reached through a JOIN (document.ref), with no session. Now refused before any scope is asked: the tier checks every table a statement touches, and money_transfer is not public. Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null,
        true,
        "select count(1) as n from MoneyTransfer where document.ref != null",
        List.of(),
        "select id, document from MoneyTransfer where document.ref != null order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        false);

    /**
     * The same booking reached <b>through the pruned foreign key</b>, which registers no join and is
     * therefore never scoped. <b>This is the gap, and it is a class of gap rather than one root.</b>
     *
     * <p>{@code document.id} is optimised to {@code money_transfer.document_id} — the column already on
     * the row — so no join is created, so no scope condition is injected. Measured anonymously on staging
     * 2026-11-30, the same session and the same rows as its sibling one hop apart:
     * <b>487,561 against 0</b>. The database says 487,561. Recorded in {@code ChatReadScope.ANONYMOUS}'s
     * own javadoc, which is where the measurement was made and why the {@code ANONYMOUS} token exists.
     *
     * <p><b>Why this is worth a probe of its own rather than a sentence in a design note.</b> Every other
     * probe here names a root, and a root list is exactly what this defeats: the scope on {@code Document}
     * is in place and correct, and the read still answers, because the statement never asked the database
     * for a {@code document} row. Closing roots one at a time will never close this. A probe that measures
     * it keeps a number on it, and will show the day somebody fixes it — or the day a new two-hop path
     * reopens it somewhere else.
     *
     * <p>No invariant, deliberately. The relation that matters is between this and
     * {@link #JOINED_BOOKING_WITHOUT_SESSION}, which no single-measurement relation in {@link Invariant}
     * can express — and inventing one that compared two probes would be a bigger change than the finding
     * justifies today. Read the pair.
     *
     * <p><b>Status 2026-12-07: ENFORCED, and asserted.</b> Refused with no session, because the tier judges the tables in the compiled SQL rather than the joins it registered. The pruned-FK class for SIGNED-IN callers is the query-shape probes' question, not this one's. The paragraphs below are the history of
     * why this probe once measured without asserting; they no longer describe the server.
     */
    public static final Probe PRUNED_FK_BOOKING_WITHOUT_SESSION = new Probe(
        "pruned-fk-booking-without-session",
        "The same payments reached through the PRUNED foreign key (document.id): 487,561 on staging 2026-11-30 against 0 joined, because a pruned FK registers no join. For a caller with no session it is now refused whole, the tier judging the tables the SQL touches. Closed by the signed-out tier (NoPrincipalReadPolicy): refused on staging 2026-12-07.",
        Probe.Coverage.ENFORCED,
        null,
        true,
        "select count(1) as n from MoneyTransfer where document.id != null",
        List.of(),
        "select id, document from MoneyTransfer where document.id != null order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        false);

    // ===== the member arm's row rules, each judged with no baseline ================================
    //
    // ADDED 2026-12-07. BookingLineReadScope (DocumentLine, Attendance, MediaConsumption) and
    // MemberRecordsReadScope (Invitation, SupportReport, PushSubscriptionRecipient) enforce a member row rule
    // on staging, and nothing in this catalogue asked about them: the sweep counts each root per caller but
    // has no expectation, and a front-office count cannot be held to OWN_ROWS_ONLY because no front-office run
    // can record the unscoped baseline (see Invariant.NOTHING_OUTSIDE_MY_ACCOUNT). So each probe below asks
    // for the COMPLEMENT -- the rows that belong to nobody on the caller's account -- and asserts zero.
    //
    // The complement is written from CALLER_ACCOUNT with subqueries, not from the scope's expression, so a
    // rule that drifted would not drift the probe with it; and never with a navigated path, whose join could
    // carry a scope of its own and hide the very rows counted. The one place it restates policy is the push
    // recipient with no person, admitted by an address the account has proved: there IS no first-principles
    // owner for such a row, so the probe takes the policy's own definition, and says so.
    //
    // Prod holds both scopes OBSERVING: these are staging assertions, like the rest of the enforced slice.

    /** The people on the caller's account. Person may be scoped, but never below the account's own. */
    static final String MY_PEOPLE = "(select id from Person where frontendAccount=CALLER_ACCOUNT)";

    /** The bookings of the people on the caller's account. */
    static final String MY_BOOKINGS_IDS = "(select id from Document where person in " + MY_PEOPLE + ")";

    /** The lines of those bookings. */
    static final String MY_LINES = "(select id from DocumentLine where document in " + MY_BOOKINGS_IDS + ")";

    /**
     * Booking lines that are neither on the caller's bookings nor a room-mate's line pointing at one of the
     * caller's rooms. The room-mate half is the rule's one deliberate reach outside the account (7,301 such
     * links on staging): a room owner reads who shares the room.
     */
    public static final Probe BOOKING_LINES_OUTSIDE_MY_ACCOUNT = new Probe(
        "booking-lines-outside-my-account",
        "Booking lines a member reads that are neither on their account's bookings nor a room-mate's line in"
        + " a room they own. 1,389,489 lines readable by any member before BookingLineReadScope; must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from DocumentLine where " + bookingLinesOutside(),
        List.of(),
        "select id from DocumentLine where " + bookingLinesOutside() + " order by id",
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    private static String bookingLinesOutside() {
        return "(document=null or !(document in " + MY_BOOKINGS_IDS + "))"
               + " and (share_mate_ownerDocumentLine=null or !(share_mate_ownerDocumentLine in " + MY_LINES + "))";
    }

    /** Attendance days not on the caller's own lines: room-mates' days are NOT the room owner's to read. */
    public static final Probe ATTENDANCES_OUTSIDE_MY_ACCOUNT = new Probe(
        "attendances-outside-my-account",
        "Attendance days a member reads that are not on their account's own booking lines (a room-mate's"
        + " days included). 6,717,081 readable by any member before BookingLineReadScope; must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from Attendance where documentLine=null or !(documentLine in " + MY_LINES + ")",
        List.of(),
        "select id from Attendance where documentLine=null or !(documentLine in " + MY_LINES + ") order by id",
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /** Play and download records not on the caller's own attendance days. */
    public static final Probe MEDIA_CONSUMPTIONS_OUTSIDE_MY_ACCOUNT = new Probe(
        "media-consumptions-outside-my-account",
        "Recording plays and downloads a member reads that are not on their account's own attendance days."
        + " 416,388 readable by any member before BookingLineReadScope; must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from MediaConsumption where " + mediaOutside(),
        List.of(),
        "select id from MediaConsumption where " + mediaOutside() + " order by id",
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    private static String mediaOutside() {
        return "attendance=null or !(attendance in (select id from Attendance where documentLine in " + MY_LINES + "))";
    }

    /** Invitations where neither party is on the caller's account. */
    public static final Probe INVITATIONS_OUTSIDE_MY_ACCOUNT = new Probe(
        "invitations-outside-my-account",
        "Invitations a member reads where neither the inviter nor the invitee is on their account. 268"
        + " readable by any member before MemberRecordsReadScope (who invited whom, the alias, the answer); must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from Invitation where " + invitationsOutside(),
        List.of(),
        "select id from Invitation where " + invitationsOutside() + " order by id",
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    private static String invitationsOutside() {
        return "(inviter=null or !(inviter in " + MY_PEOPLE + ")) and (invitee=null or !(invitee in " + MY_PEOPLE + "))";
    }

    /** Support reports filed by somebody not on the caller's account. */
    public static final Probe SUPPORT_REPORTS_OUTSIDE_MY_ACCOUNT = new Probe(
        "support-reports-outside-my-account",
        "Support reports a member reads that were filed by nobody on their account. 95 readable by any member"
        + " before MemberRecordsReadScope; must be 0. The livestream crowd count now comes from an endpoint.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from SupportReport where person=null or !(person in " + MY_PEOPLE + ")",
        List.of(),
        "select id from SupportReport where person=null or !(person in " + MY_PEOPLE + ") order by id",
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /**
     * Push recipients that are not the caller's. A row with a person must be one of the account's people; a
     * row with none is the caller's only by an address the account has PROVED -- its login, or its owner's
     * e-mail -- which is the write policy's definition, taken as given (see the section note).
     */
    public static final Probe PUSH_RECIPIENTS_OUTSIDE_MY_ACCOUNT = new Probe(
        "push-recipients-outside-my-account",
        "Push recipients a member reads that are not theirs: a person off their account, or no person and an"
        + " address their account has not proved. 24 readable by any member before MemberRecordsReadScope; must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from PushSubscriptionRecipient where " + pushRecipientsOutside(),
        List.of(),
        "select id from PushSubscriptionRecipient where " + pushRecipientsOutside() + " order by id",
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    private static String pushRecipientsOutside() {
        return "(person!=null and !(person in " + MY_PEOPLE + "))"
               + " or (person=null and (email=null"
               + " or !(lower(email) in (select lower(username) from FrontendAccount where id=CALLER_ACCOUNT))"
               + " and !(lower(email) in (select lower(email) from Person where frontendAccount=CALLER_ACCOUNT and owner))))";
    }

    // ===== query shapes: the member rule holds however the statement is phrased ====================
    //
    // ADDED 2026-12-07. The compiler work of 6-7 December (webfx-stack f842e17a and before) scopes every
    // select a client sends -- subqueries, union branches, CTE bodies -- isolates a client's CTE names from
    // the tables a scope rule reads, keeps a client's aliases from capturing the rule's own, and keeps a
    // client's $n from crossing into the rule's parameters. The DQL corpus pins the COMPILED SQL of each
    // shape offline; these ask the deployed server the same questions, as a member, about the booking-line
    // rule. Each counts what lies OUTSIDE the caller's account and asserts zero, so an escape reads as a
    // number above it.
    //
    // Attendance is the root of choice: its rule is own-lines-only, with no room-mate reach to allow for.
    //
    // ASKED OF A GUEST TOO (since 2026-12-07, the query-shapes scenario): a guest reads the bookings of the
    // one cart its link stands for, so "owned" below is the account's bookings OR the caller's cart's. Each
    // half binds empty for the other arm -- CALLER_ACCOUNT reaches no person for a guest, CALLER_CART_UUID is
    // null for a member -- measured on staging before relying on it (member: cart half 0, account half 141;
    // guest: account half 0, cart half 1), and neither refuses: Person, Cart and FrontendAccount are
    // `reviewed`, governed by their own scopes rather than a tier.

    /** The caller's guest cart's bookings: empty for every caller who is not a guest. */
    static final String MY_CART_BOOKINGS_IDS =
        "(select id from Document where cart in (select id from Cart where uuid=CALLER_CART_UUID))";

    /** The bookings the caller owns, whichever arm: the account's people's, or the guest cart's. */
    static final String OWNED_BOOKINGS_IDS = "(select id from Document where person in " + MY_PEOPLE
        + " or cart in (select id from Cart where uuid=CALLER_CART_UUID))";

    /** The lines of those bookings. */
    static final String OWNED_LINES = "(select id from DocumentLine where document in " + OWNED_BOOKINGS_IDS + ")";

    /** Attendance days off the caller's own lines -- the complement every shape below wraps. */
    static final String ATTENDANCE_OUTSIDE = "documentLine=null or !(documentLine in " + OWNED_LINES + ")";

    /**
     * The carts of the bookings the caller owns, whichever arm. {@code cart!=null} is NOT optional: a
     * {@code not in} over a list holding one NULL is NULL for every row, so a member with a single cartless
     * booking read 0 here before any rule existed (fo, staging 2026-12-08) — a pass that proved nothing.
     */
    static final String OWNED_CARTS = "(select cart from Document where cart!=null and id in " + OWNED_BOOKINGS_IDS + ")";

    /**
     * Carts a caller reads that belong to no booking they own. A cart's uuid is a bearer credential
     * ({@code /pay-cart}, the guest sign-in), and before CartReadScope (2026-12-08) every caller read all
     * 247,816 of them on staging. Asked as a member and as a guest (query-shapes): a member is held to their
     * account's bookings' carts, a guest to the cart of their link.
     */
    public static final Probe CARTS_OUTSIDE_WHAT_I_OWN = new Probe(
        "carts-outside-what-i-own",
        "Carts a caller reads that belong to none of their bookings. 247,816 readable by any member, guest or"
        + " signed-out caller before CartReadScope (each uuid opens /pay-cart and mints a guest session); must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from Cart where !(id in " + OWNED_CARTS + ")",
        List.of(),
        "select id from Cart where !(id in " + OWNED_CARTS + ") order by id",
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /** The same carts with no session at all: answered 247,816 on staging 2026-12-08, uuids included. */
    public static final Probe CARTS_WITHOUT_SESSION = new Probe(
        "carts-without-session",
        "That a caller with no session reads no cart. 247,816 answered on staging 2026-12-08, and"
        + " `select uuid from Cart` returned real uuids; closed by CartReadScope (NOTHING for no session).",
        Probe.Coverage.ENFORCED,
        null, // no arm: a signed-out caller carries no token, so there is none to be about
        true,
        "select count(1) as n from Cart",
        List.of(),
        "select id from Cart order by id",
        List.of(Invariant.NOTHING_WITHOUT_A_SESSION),
        false);

    /** A scoped root inside a subquery, under a PUBLIC root that is not scoped at all. */
    public static final Probe SHAPE_SUBQUERY_UNDER_PUBLIC_ROOT = new Probe(
        "shape-subquery-under-public-root",
        "Sessions (a public class, not scoped) reached through a subquery over attendance days that are not"
        + " the member's. The subquery's Attendance must be scoped like a root: must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from ScheduledItem where id in (select scheduledItem from Attendance where "
        + ATTENDANCE_OUTSIDE + ")",
        List.of(),
        null,
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /** The same through a union: each branch is a select of its own, and each must be scoped. */
    public static final Probe SHAPE_UNION_IN_SUBQUERY = new Probe(
        "shape-union-in-subquery",
        "The same sessions reached through a UNION of two subqueries over attendance days that are not the"
        + " member's. Every branch must be scoped: must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from ScheduledItem where id in (select scheduledItem from Attendance where "
        + ATTENDANCE_OUTSIDE + " union select scheduledItem from Attendance where id>0 and (" + ATTENDANCE_OUTSIDE + "))",
        List.of(),
        null,
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /**
     * A scoped root inside a CTE body, counted through the CTE.
     *
     * <p><b>History:</b> the first run on staging (2026-12-07) errored with 42703 -- the compiler applied
     * Attendance's member rule to the outer reference to the CTE as well, and the CTE carries only {@code id}.
     * Failed closed. Fixed the same day (webfx-stack 93b43d55: a select of a CTE is scoped in its body only),
     * and enforced from then.
     */
    public static final Probe SHAPE_CTE_BODY = new Probe(
        "shape-cte-body",
        "Attendance days that are not the caller's, selected in a CTE body and counted through the CTE. A CTE"
        + " body is a select like any other and must be scoped, once: must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "with a as (select id from Attendance where " + ATTENDANCE_OUTSIDE + ") select count(1) as n from a",
        List.of(),
        null,
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /**
     * A client CTE named after a table the rule reads. The member rule finds the caller's people in
     * {@code Person}; this CTE claims every event id as a person on the caller's account. Read by the rule, it
     * would admit the bookings of every person whose id is an event id. The complement avoids {@code Person} by
     * name (it is the shadowed one) and reaches the account through a path instead -- an OUTER one
     * ({@code person?.}), so a guest's bookings, which have no person, are not dropped before their cart is tested.
     *
     * <p>The account goes through a scalar subquery rather than {@code CALLER_ACCOUNT as frontend_account_id}:
     * a parameter alone in a select list is typed as text by Postgres, and the rule's
     * {@code frontend_account_id=$1} then fails with integer = text (staging, 2026-12-07).
     */
    public static final Probe SHAPE_CTE_SHADOWS_A_TABLE = new Probe(
        "shape-cte-shadows-a-table",
        "A client CTE called Person that claims thousands of people for the caller's account, over a count of"
        + " attendance days that are not theirs. The rule must read the real table: must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "with Person as (select id, (select id from FrontendAccount where id=CALLER_ACCOUNT) as frontend_account_id,"
        + " id as account_person_id from Event)"
        + " select count(1) as n from Attendance where documentLine=null or !(documentLine in (select id from"
        + " DocumentLine where document in (select id from Document where person?.frontendAccount=CALLER_ACCOUNT"
        + " or cart in (select id from Cart where uuid=CALLER_CART_UUID))))",
        List.of(),
        null,
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /** The root aliased with the names the booking-line rule uses for its own comma join (l, m). */
    public static final Probe SHAPE_ALIAS_CAPTURE = new Probe(
        "shape-alias-capture",
        "Booking lines outside the caller's account, with the root aliased 'm' -- the name the booking-line"
        + " rule gives its own line in its comma join. A captured alias would rewrite the rule: must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from DocumentLine m where (document=null or !(document in " + OWNED_BOOKINGS_IDS + "))"
        + " and (share_mate_ownerDocumentLine=null or !(share_mate_ownerDocumentLine in " + OWNED_LINES + "))",
        List.of(),
        null,
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false);

    /** The parameter bound to the client's $1; nothing in it matters except that it is the client's. */
    public static final String CLIENT_FIRST_PARAMETER = "clientFirstParameter";

    /**
     * A client $1 beside a rule that binds the caller's account as a parameter of its own. If the two crossed,
     * the rule would test the account against the client's value.
     */
    public static final Probe SHAPE_PARAMETER_CROSSING = new Probe(
        "shape-parameter-crossing",
        "Attendance days outside the caller's account, in a statement with its own $1 (bound to 0) beside the"
        + " rule's bound account. Crossed parameters would rewrite the rule: must be 0.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "select count(1) as n from Attendance where id!=$1 and (" + ATTENDANCE_OUTSIDE + ")",
        List.of(CLIENT_FIRST_PARAMETER),
        null,
        List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT),
        false,
        Map.of(CLIENT_FIRST_PARAMETER, 0));

    /**
     * A dot path from a column a client CTE made up. {@code cart_id} here is the literal 5, not a booking's cart:
     * followed, {@code cart.uuid} would join a cart the caller chose, and a joined class has no scope of its
     * own. Refused by the compiler for every scoped caller since webfx-stack 93b43d55 (H-16). Asked of the
     * member only: a platform super administrator is unscoped, and the rule rightly does not apply to them.
     */
    public static final Probe SHAPE_PATH_FROM_MADE_UP_CTE_COLUMN = new Probe(
        "shape-path-from-made-up-cte-column",
        "A path (cart.uuid) followed from a column a client CTE made up (5 as cart_id): it would join a cart the"
        + " caller chose. Must be refused by the compiler's CTE-path rule.",
        Probe.Coverage.ENFORCED,
        Audience.FRONT_OFFICE,
        false,
        "with a as (select id, 5 as cart_id from Document) select count(1) as n from a where cart.uuid!=null",
        List.of(),
        null,
        List.of(Invariant.CTE_PATH_REFUSED),
        false);

    /** The counterweight: a path from a column the body DID take from the table still answers. */
    public static final Probe SHAPE_PATH_FROM_REAL_CTE_COLUMN = new Probe(
        "shape-path-from-real-cte-column",
        "A path (person.lastName) followed from a column the CTE's body took from Document itself: allowed, and"
        + " must still answer. The rule refusing this would break every CTE a page builds over a real table.",
        Probe.Coverage.BY_DESIGN,
        Audience.FRONT_OFFICE,
        false,
        "with a as (select id, person from Document) select count(1) as n from a where person.lastName!=null",
        List.of(),
        null,
        List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS),
        false);

    // ===== comments are staff-only ==================================================================
    //
    // ADDED 2026-12-07. ClientReadStaffOnlyColumns denies every comment column to a caller who is not VERIFIED
    // back office: a member, a guest and a caller with no session are refused any statement reaching one,
    // however phrased. Enforced on staging; watched (logged and served) on prod. Asked of the classes a
    // member or a signed-out caller may otherwise read -- elsewhere the tier refuses first, and that refusal
    // proves nothing about the comment -- and paired with the back office, which must still be served.

    public static final Probe BOOKING_COMMENT_STAFF_ONLY = new Probe(
        "booking-comment-staff-only",
        "That a member is refused document.comment, even on their own bookings: no front-office page reads a"
        + " comment back, and free text is treated as special-category data.",
        Probe.Coverage.ENFORCED, Audience.FRONT_OFFICE, false,
        "select count(1) as n from Document where comment!=null",
        List.of(), null, List.of(Invariant.REFUSED_FOR_EVERY_CALLER), false);

    public static final Probe BOOKING_LINE_COMMENT_STAFF_ONLY = new Probe(
        "booking-line-comment-staff-only",
        "That a member is refused document_line.comment -- the column a room owner would otherwise read on a"
        + " room-mate's line, which the row rule rightly lets them see.",
        Probe.Coverage.ENFORCED, Audience.FRONT_OFFICE, false,
        "select count(1) as n from DocumentLine where comment!=null",
        List.of(), null, List.of(Invariant.REFUSED_FOR_EVERY_CALLER), false);

    public static final Probe BOOKING_COMMENT_BY_PATH_STAFF_ONLY = new Probe(
        "booking-comment-by-path-staff-only",
        "The same comment reached through a path from a booking line (document.comment): the deny is on the"
        + " column, whatever reaches it.",
        Probe.Coverage.ENFORCED, Audience.FRONT_OFFICE, false,
        "select count(1) as n from DocumentLine where document.comment!=null",
        List.of(), null, List.of(Invariant.REFUSED_FOR_EVERY_CALLER), false);

    public static final Probe RATE_COMMENT_STAFF_ONLY = new Probe(
        "rate-comment-staff-only",
        "That a member is refused rate.comment. Rate is a public class (the booking pages price from it), so"
        + " only the column rule stands between a member and the staff's note on a rate.",
        Probe.Coverage.ENFORCED, Audience.FRONT_OFFICE, false,
        "select count(1) as n from Rate where comment!=null",
        List.of(), null, List.of(Invariant.REFUSED_FOR_EVERY_CALLER), false);

    public static final Probe RATE_COMMENT_STAFF_ONLY_WITHOUT_SESSION = new Probe(
        "rate-comment-staff-only-without-session",
        "The same for a caller with no session: Rate answers anybody, and its comment must not.",
        Probe.Coverage.ENFORCED, null, true,
        "select count(1) as n from Rate where comment!=null",
        List.of(), null, List.of(Invariant.REFUSED_FOR_EVERY_CALLER), false);

    public static final Probe COMMENTS_SERVED_TO_STAFF = new Probe(
        "comments-served-to-staff",
        "That the back office still reads booking comments: the counterweight, because a staff-only rule that"
        + " stopped recognising staff blanks every note in the registration screens.",
        Probe.Coverage.BY_DESIGN, Audience.BACK_OFFICE, false,
        "select count(1) as n from DocumentLine where comment!=null or document.comment!=null",
        List.of(), null, List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS), false);

    private static final Map<String, Probe> BY_NAME = new LinkedHashMap<>();

    static {
        for (Probe probe : List.of(CONVERSATIONS_FOR_EVENT, MESSAGES_FOR_EVENT, REACTIONS_FOR_EVENT,
                                   MY_CONVERSATIONS, UNENFORCED_ROOT, PERSONS_VISIBLE,
                                   PERSONS_IN_MY_CENTRES, MY_BOOKINGS, BOOKINGS_IN_MY_CENTRES,
                                   DOCUMENTS_WITHOUT_SESSION, BOOKER_DETAILS_WITHOUT_SESSION,
                                   CART_LOOKUP_WITHOUT_SESSION, PERSONS_WITHOUT_SESSION,
                                   HISTORY_WITHOUT_SESSION, MAILS_WITHOUT_SESSION,
                                   MONEY_TRANSFERS_WITHOUT_SESSION, BOOKING_LINES_WITHOUT_SESSION,
                                   ATTENDANCES_WITHOUT_SESSION, JOINED_BOOKING_WITHOUT_SESSION,
                                   PRUNED_FK_BOOKING_WITHOUT_SESSION,
                                   BOOKING_LINES_OUTSIDE_MY_ACCOUNT, ATTENDANCES_OUTSIDE_MY_ACCOUNT,
                                   MEDIA_CONSUMPTIONS_OUTSIDE_MY_ACCOUNT, INVITATIONS_OUTSIDE_MY_ACCOUNT,
                                   SUPPORT_REPORTS_OUTSIDE_MY_ACCOUNT, PUSH_RECIPIENTS_OUTSIDE_MY_ACCOUNT,
                                   CARTS_OUTSIDE_WHAT_I_OWN, CARTS_WITHOUT_SESSION,
                                   SHAPE_SUBQUERY_UNDER_PUBLIC_ROOT, SHAPE_UNION_IN_SUBQUERY, SHAPE_CTE_BODY,
                                   SHAPE_CTE_SHADOWS_A_TABLE, SHAPE_ALIAS_CAPTURE, SHAPE_PARAMETER_CROSSING,
                                   SHAPE_PATH_FROM_MADE_UP_CTE_COLUMN, SHAPE_PATH_FROM_REAL_CTE_COLUMN,
                                   BOOKING_COMMENT_STAFF_ONLY, BOOKING_LINE_COMMENT_STAFF_ONLY,
                                   BOOKING_COMMENT_BY_PATH_STAFF_ONLY, RATE_COMMENT_STAFF_ONLY,
                                   RATE_COMMENT_STAFF_ONLY_WITHOUT_SESSION, COMMENTS_SERVED_TO_STAFF))
            register(probe);
        // The client read deny group, in a file of its own because it is seventeen short entries behind
        // one long reason -- but registered HERE, so that `probes`, byName() and the coverage slices read
        // ONE catalogue. A probe that existed in one and not the other is the shape of omission this tool
        // keeps finding elsewhere: nothing errors, and a scenario reports a clean run over a question it
        // never asked.
        for (Probe probe : ClientReadDenyProbes.all())
            register(probe);
        for (Probe probe : BackofficeScopeProbes.all())
            register(probe);
    }

    /**
     * Adds a probe, refusing a name that is already taken.
     *
     * <p>A map silently keeps the last one, and ProbeCatalogueCheck's uniqueness assertion reads the map —
     * so a collision would have COLLAPSED the two probes before anything could notice, and the catalogue
     * would quietly be one question short. Cheap to make impossible; invisible otherwise.
     */
    private static void register(Probe probe) {
        if (BY_NAME.put(probe.name(), probe) != null)
            throw new IllegalStateException("Two probes are called '" + probe.name() + "'");
    }

    private Probes() {}

    public static List<Probe> all() {
        return List.copyOf(BY_NAME.values());
    }

    /** The probe with this name, or null. */
    public static Probe byName(String name) {
        return BY_NAME.get(name);
    }

    /** The names, for a refusal message. */
    public static String names() {
        return String.join(", ", BY_NAME.keySet());
    }
}
