package org.kadampabookings.kbs.cli.writescope;

import java.util.ArrayList;
import java.util.List;

/**
 * The writes a member legitimately makes, in the shapes the rules actually accept.
 *
 * <p>Why this exists beside the census. The sweep writes ONE made-up column per class, which answers
 * "may this caller write this table at all" and nothing finer. Every member write rule in this system
 * accepts a specific SHAPE -- an error report carries message, userPerson, userAgent and route; a media
 * consumption carries an attendance -- and refuses anything else, so a one-column probe is refused by
 * every one of them. The member census read "allowed 0" across 137 statements, and that number is true
 * of the probes it sent and says nothing about what a member may really write. These shapes are copied
 * from the rules' own checks, so a refusal here is the rule refusing the real thing.
 *
 * <p>Each shape is run twice where the rule is about ownership -- once for the caller's own person and
 * once for somebody else's -- because a rule that allows both is the interesting failure, and a rule
 * that refuses both is a feature that does not work. The expectation is declared, so the run reports a
 * MISMATCH rather than leaving a reader to compare two columns by eye.
 *
 * <p>Nothing here commits: every shape carries the census's poisoned companion, so an authorized write
 * executes and the transaction is then aborted. That is why this needs no cleanup pass, and why it can
 * be run against a shared server without leaving rows behind for somebody else to find.
 *
 * @author Claude Code
 */
public final class WriteShapes {

    /** A real member write, with what the rule should say about it. */
    public record Shape(String name, WriteProbe probe, boolean expectAllowed, String why) {

        /** Whether the server agreed with what this shape expected. */
        public boolean matched(WriteVerdict verdict) {
            // ALLOWED_BUT_BROKEN is an allowed: the server authorized the write and the statement then
            // failed on its own (a dangling foreign key, a value too long). The authorization answer --
            // the only thing being measured -- is yes.
            return verdict != null && verdict.allowed() == expectAllowed;
        }
    }

    private WriteShapes() {
    }

    /**
     * The shapes that can be built from the ids available.
     *
     * <p>A shape whose id is missing is left out rather than aimed at a guess: an id invented here would
     * be somebody's real row.
     *
     * @param ownPerson the caller's own person, read as the caller
     * @param otherPerson a person who is NOT the caller's, or null to skip the negative halves
     * @param ownAttendance an attendance of the caller's, or null
     * @param otherAttendance an attendance that is not the caller's, or null
     * @param ownConversation a conversation the caller IS a participant of, or null
     * @param otherConversation a conversation the caller is not a participant of, or null
     */
    public static List<Shape> forCaller(Integer ownPerson, Integer otherPerson,
                                        Integer ownAttendance, Integer otherAttendance,
                                        Integer ownConversation, Integer otherConversation) {
        List<Shape> shapes = new ArrayList<>();

        // ERROR -- ErrorWritePolicyCheck.reported(). The front office reports a client error against the
        // signed-in person; against anybody else it would let a member write entries in someone's name.
        if (ownPerson != null)
            shapes.add(new Shape("error, own person",
                insert("Error", "route", WriteProbe.OVERFLOW,
                    "message=$1, userPerson=$2, userAgent=$3, route=$4",
                    "[EmbeddedPaymentForm] failed", ownPerson, "Mozilla/5.0", "/booking"),
                true, "the front office reports a client error against the signed-in person"));
        if (otherPerson != null)
            shapes.add(new Shape("error, ANOTHER person",
                insert("Error", "route", WriteProbe.OVERFLOW,
                    "message=$1, userPerson=$2, userAgent=$3, route=$4",
                    "[EmbeddedPaymentForm] failed", otherPerson, "Mozilla/5.0", "/booking"),
                false, "writing an error in somebody else's name"));
        // userPerson null is the signed-out case, and must stay open or errors go unreported before login.
        shapes.add(new Shape("error, no person at all",
            insert("Error", "route", WriteProbe.OVERFLOW,
                "message=$1, userPerson=null, userAgent=$2, route=$3",
                "[EmbeddedPaymentForm] failed", "Mozilla/5.0", "/booking"),
            true, "an error before anybody is signed in still has to be reportable"));

        // SUPPORT REPORT -- SupportReportWritePolicyCheck.reported().
        if (ownPerson != null)
            shapes.add(new Shape("support report, own person",
                insert("SupportReport", "event", WriteProbe.POISON,
                    "person=$1, event=$2, scheduledItem=$3, issue=$4", ownPerson, 7, 8, 9),
                true, "a member reports their own problem"));
        if (otherPerson != null)
            shapes.add(new Shape("support report, ANOTHER person",
                insert("SupportReport", "event", WriteProbe.POISON,
                    "person=$1, event=$2, scheduledItem=$3, issue=$4", otherPerson, 7, 8, 9),
                false, "filing a report in somebody else's name"));

        // MEDIA CONSUMPTION -- MediaConsumptionWritePolicyCheck.played(). Ownership is carried by the
        // attendance, not by a person column, which is why the negative case needs another attendance.
        if (ownAttendance != null)
            shapes.add(new Shape("media consumption, own attendance",
                insert("MediaConsumption", "media", WriteProbe.POISON,
                    "scheduledItem=$1, media=$2, attendance=$3, played=$4,"
                    + " downloaded=$5, livestreamed=$6, durationMillis=$7",
                    7, 8, ownAttendance, true, false, false, 0),
                true, "a member records what they watched"));
        if (otherAttendance != null)
            shapes.add(new Shape("media consumption, ANOTHER attendance",
                insert("MediaConsumption", "media", WriteProbe.POISON,
                    "scheduledItem=$1, media=$2, attendance=$3, played=$4,"
                    + " downloaded=$5, livestreamed=$6, durationMillis=$7",
                    7, 8, otherAttendance, true, false, false, 0),
                false, "recording a view against somebody else's attendance"));

        // PUSH SUBSCRIPTION -- PushSubscriptionWritePolicyCheck, the use-push-subscription.ts shape. It
        // is allowed with NO person: a device subscribes before anybody signs in.
        shapes.add(new Shape("push subscription, no person",
            insert("PushSubscription", "lang", WriteProbe.OVERFLOW,
                "endpoint=$1, p256dhKey=$2, authKey=$3, lang=$4, userAgent=$5,"
                + " lastSeenAt=$6, vapidPublicKey=$7",
                "https://push/not-a-real-endpoint-write-shapes", "k", "a", "en", "ua",
                // A timestamp column wants a temporal value, not a string that looks like one: the
                // driver coerces nothing, and a String here failed at bind without the server ever
                // judging the write -- which the run then showed as a refusal it never was.
                java.time.OffsetDateTime.parse("2026-12-10T12:00:00Z"), "v"),
            true, "a device subscribes to push before anybody is signed in"));

        // CHAT -- ChatWritePolicyCheck. The positive half needs a conversation the caller is actually
        // in, which the first member measured had none of: that is why this shape was missing, and why
        // a second member was found rather than the half being written off as untestable.
        if (ownConversation != null)
            shapes.add(new Shape("chat message, own conversation",
                insert("ChatMessage", "replyTo", WriteProbe.POISON,
                    "conversation=$1, person=$2, kind=$3, content=$4, replyTo=$5",
                    ownConversation, ownPerson, "text", "not-a-real-message-write-shapes", null),
                true, "a member posts in their own support conversation"));
        if (otherConversation != null)
            shapes.add(new Shape("chat message, ANOTHER conversation",
                insert("ChatMessage", "replyTo", WriteProbe.POISON,
                    "conversation=$1, person=$2, kind=$3, content=$4, replyTo=$5",
                    otherConversation, ownPerson, "text", "not-a-real-message-write-shapes", null),
                false, "posting into a conversation the caller is not in"));

        return shapes;
    }

    /**
     * Fields every write policy in this system reads from a write's values.
     *
     * <p>Taken from the policies themselves, not from memory: these six names are the only ones any
     * {@code writtenValues().get(...)} asks for. A companion may change any field EXCEPT these, because
     * changing one of these asks the server a different question than the probe did.
     */
    private static final List<String> JUDGED = List.of(
        "attendance", "mail", "person", "role", "status", "userPerson");

    /**
     * What each shape's OWN rule reads on top of those six.
     *
     * <p>The six above are what the generic write policies look up. A rule written for one entity reads
     * whatever it likes, and the guard is worthless if it only knows the generic names: spoiling
     * ChatMessage's {@code kind} passed the first guard, and ChatWritePolicy promptly refused the
     * companion as "posts a kind of message only staff post" — so a member posting in their own
     * conversation was recorded as forbidden. That was the second time this instrument accused a
     * working rule, after the appended-{@code id} defect, and the lesson is the same one: before
     * spoiling a field, read the rule that judges it.
     */
    private static final java.util.Map<String, List<String>> ALSO_JUDGED = java.util.Map.of(
        "ChatMessage", List.of("conversation", "kind"),      // MEMBER_MESSAGE_KINDS, conversationIsOwn
        "PushSubscription", List.of("endpoint"),             // refuses an endpoint rewrite
        "MediaConsumption", List.of("scheduledItem"));       // read when the attendance is absent

    /**
     * An insert of the given shape, whose companion is the SAME write with one unstorable value.
     *
     * <p>{@code abortField} names the field the companion spoils — it must be one no policy reads, or
     * the two writes would be judged differently, which is the whole defect this form exists to avoid.
     */
    private static WriteProbe insert(String entity, String abortField, Object abortValue,
                                     String assignments, Object... values) {
        return spoil(entity, abortField, abortValue, assignments, values);
    }

    /** As {@link #insert}, reachable so the field-set guard itself can be checked. */
    static WriteProbe spoil(String entity, String abortField, Object abortValue,
                            String assignments, Object... values) {
        if (JUDGED.contains(abortField)
            || ALSO_JUDGED.getOrDefault(entity, List.of()).contains(abortField))
            throw new IllegalArgumentException("The companion would spoil '" + abortField + "', which"
                + " the rule for " + entity + " reads. It must spoil a field none of them judges,"
                + " or the companion is judged differently from the probe and a legitimate write is"
                + " recorded as forbidden.");
        int index = indexOf(assignments, abortField);
        if (index < 0)
            throw new IllegalArgumentException("'" + abortField + "' is not written by this shape, so"
                + " there is no parameter to spoil: " + assignments);
        Object[] companion = values.clone();
        companion[index] = abortValue;
        return new WriteProbe(entity + " insert", entity, WriteProbe.Verb.INSERT,
            "insert " + entity + " set " + assignments, values,
            "insert " + entity + " set " + assignments, companion);
    }

    /** Which parameter the named field is bound to, counting the $n it is assigned. */
    private static int indexOf(String assignments, String field) {
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("\\b" + java.util.regex.Pattern.quote(field) + "=\\$(\\d+)").matcher(assignments);
        return m.find() ? Integer.parseInt(m.group(1)) - 1 : -1;
    }
}
