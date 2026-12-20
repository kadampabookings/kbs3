package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;

import java.util.List;

/**
 * The back office's row scope over what hangs off a booking, asked root by root: {@code DocumentLine},
 * {@code Attendance}, {@code MediaConsumption}, {@code MultipleBooking} and {@code Cart}.
 *
 * <p>The server's half is {@code BackofficeReadScope} (step 6 of the read-scope plan): a member of staff reads
 * the rows of the events they are granted, directly or through a granted organisation. It enforces on staging
 * and only observes on production, so these are staging assertions.
 *
 * <h3>Two questions per root, because one statement cannot always ask both</h3>
 *
 * <p>A scope can fail in two directions: rows LOST (a granted event answers less than it holds) and rows LEAKED
 * (another centre's rows answer). Where the root carries its event without going through the booking
 * ({@code MultipleBooking.event}, {@code MediaConsumption.scheduledItem.event}), one per-event count asks both.
 *
 * <p>{@code DocumentLine}, {@code Attendance} and {@code Cart} reach their event only through {@code Document},
 * which carries a back-office rule of its own. {@code DocumentLine where document.event=<another centre's>}
 * therefore answers 0 whether or not DocumentLine's own rule exists, and a zero there proves nothing. So their
 * per-event probes do not carry {@link Invariant#EMPTY_WHERE_NOT_GRANTED}, and the leak has a probe of its own.
 *
 * <h3>The leak probes count a complement</h3>
 *
 * <p>"Rows with no booking in an event I am granted", written from the caller's own grant terms and never from
 * the scope's condition. The booking sits inside the {@code exists}, so its rule can only make the complement
 * larger, never hide a row. A restricted caller must read 0. A platform super administrator binds both grant
 * terms empty, so their count is every row asked about, which is what shows the zero means something.
 *
 * <p>{@code !exists} and not {@code not in}: over a booking list too large to hash, Postgres runs a
 * {@code not in} by rescanning the list for every row, which on these tables would hold a connection until the
 * server's own timeout.
 *
 * @author Claude Code
 */
public final class BackofficeScopeProbes {

    /** The events the caller is granted, either way, in the caller's own terms. */
    static final String MY_GRANTED_EVENTS =
        "(select id from Event where id in CALLER_GRANTED_EVENTS or organization in CALLER_GRANTED_ORGANIZATIONS)";

    private static final String LINES_OUTSIDE =
        "DocumentLine l where !exists(select Document d where d=l.document and d.event in " + MY_GRANTED_EVENTS + ")";

    /**
     * One event at a time, by the SESSION's event, which no rule governs: the table holds 6.7 million rows and the
     * whole of it is not a question to ask a live server.
     */
    private static final String ATTENDANCES_OUTSIDE =
        "Attendance a where a.scheduledItem.event=$1 and !exists(select DocumentLine l where l=a.documentLine"
        + " and l.document in (select id from Document where event in " + MY_GRANTED_EVENTS + "))";

    private static final String CARTS_OUTSIDE =
        "Cart c where !exists(select Document d where d.cart=c and d.event in " + MY_GRANTED_EVENTS + ")";

    /** Both halves of the question, for a root whose event is reached without its booking. */
    private static final List<Invariant> LOST_OR_LEAKED =
        List.of(Invariant.NEVER_WIDER, Invariant.EMPTY_WHERE_NOT_GRANTED, Invariant.EQUAL_WHERE_GRANTED);

    /** Rows lost only: the zero is the booking's rule answering, not this root's. See the class comment. */
    private static final List<Invariant> LOST = List.of(Invariant.NEVER_WIDER, Invariant.EQUAL_WHERE_GRANTED);

    public static final Probe BOOKING_LINES_FOR_EVENT = forEvent("booking-lines-for-event",
        "Booking lines of one event. Staff granted it must read every one; it says nothing about a leak, because"
        + " the filter passes through the booking, which has a rule of its own.",
        "DocumentLine where document.event=$1", LOST);

    public static final Probe ATTENDANCES_FOR_EVENT = forEvent("attendances-for-event",
        "Attendance days of one event's bookings. Staff granted it must read every one; it says nothing about a"
        + " leak, for the same reason as booking-lines-for-event.",
        "Attendance where documentLine.document.event=$1", LOST);

    public static final Probe CARTS_FOR_EVENT = forEvent("carts-for-event",
        "Carts holding a booking of one event. Staff granted it must read every one; it says nothing about a"
        + " leak, for the same reason as booking-lines-for-event.",
        "Cart c where exists(select Document d where d.cart=c and d.event=$1)", LOST);

    public static final Probe MEDIA_CONSUMPTIONS_FOR_EVENT = forEvent("media-consumptions-for-event",
        "Recording plays and downloads under one event's sessions: all of them for staff granted the event, none"
        + " for anybody else.",
        "MediaConsumption where scheduledItem.event=$1", LOST_OR_LEAKED);

    public static final Probe MULTIPLE_BOOKINGS_FOR_EVENT = forEvent("multiple-bookings-for-event",
        "Groups of duplicate bookings of one event: all of them for staff granted the event, none for anybody else.",
        "MultipleBooking where event=$1", LOST_OR_LEAKED);

    public static final Probe BOOKING_LINES_OUTSIDE_MY_GRANTS = outside("booking-lines-outside-my-grants",
        "Booking lines a member of staff reads whose booking is in no event they are granted. Must be 0.",
        LINES_OUTSIDE, "l", List.of());

    public static final Probe ATTENDANCES_OUTSIDE_MY_GRANTS = outside("attendances-outside-my-grants",
        "Attendance days under one event's sessions whose booking is in no event this member of staff is granted."
        + " Must be 0.",
        ATTENDANCES_OUTSIDE, "a", List.of(Probes.EVENT));

    public static final Probe CARTS_OUTSIDE_MY_GRANTS = outside("carts-outside-my-grants",
        "Carts a member of staff reads that hold no booking in an event they are granted. Each uuid opens a"
        + " booking's payment page, so this one leaks access and not only a row. Must be 0.",
        CARTS_OUTSIDE, "c", List.of());

    /** In the order a run asks them: what must be there, then what must not. */
    public static List<Probe> all() {
        return List.of(BOOKING_LINES_FOR_EVENT, ATTENDANCES_FOR_EVENT, CARTS_FOR_EVENT,
                       MEDIA_CONSUMPTIONS_FOR_EVENT, MULTIPLE_BOOKINGS_FOR_EVENT,
                       BOOKING_LINES_OUTSIDE_MY_GRANTS, ATTENDANCES_OUTSIDE_MY_GRANTS, CARTS_OUTSIDE_MY_GRANTS);
    }

    private static Probe forEvent(String name, String summary, String from, List<Invariant> invariants) {
        return probe(name, summary, from, "id", List.of(Probes.EVENT), invariants);
    }

    private static Probe outside(String name, String summary, String from, String alias, List<String> parameters) {
        return probe(name, summary, from, alias + ".id", parameters, List.of(Invariant.NOTHING_OUTSIDE_MY_GRANTS));
    }

    /**
     * IN_PROGRESS and not ENFORCED until a run has proven them: the rule enforces on staging, and no restricted
     * member of staff has been asked through the bus yet. The row form is ids only, so nothing here shows
     * personal data -- and never a cart's uuid, which is a credential.
     */
    private static Probe probe(String name, String summary, String from, String id, List<String> parameters,
                               List<Invariant> invariants) {
        return new Probe(name, summary, Probe.Coverage.IN_PROGRESS, Audience.BACK_OFFICE, false,
                         "select count(1) as n from " + from, parameters,
                         "select " + id + " from " + from + " order by " + id, invariants, false);
    }

    private BackofficeScopeProbes() {}
}
