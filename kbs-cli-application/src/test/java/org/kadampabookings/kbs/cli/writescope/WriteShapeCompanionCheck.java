package org.kadampabookings.kbs.cli.writescope;

import java.util.List;

/**
 * The second companion form: the same write, with one value the database cannot store.
 *
 * <p>Written after the first real-shape run reported FOUR of this system's member write rules as broken
 * — including an error report a member filed against their own person. None of them was. The companion
 * was appending {@code id} to the write, and every member rule accepts an exact field set and refuses
 * anything else, so the companion was refused as "reports with fields the front office does not set",
 * the batch went with it, and a write a member may really make was recorded as forbidden.
 *
 * <p>The lesson is narrow and worth keeping: the additive companion is safe only while no rule reads the
 * SHAPE of a write. These rules do. So a companion may repeat the statement exactly and spoil one value
 * instead — and that value must belong to a field no policy reads, or the two writes are judged apart.
 *
 * @author Claude Code
 */
public class WriteShapeCompanionCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        System.out.println();
        System.out.println("The real shapes build, and their companions are accepted");
        List<WriteShapes.Shape> shapes = WriteShapes.forCaller(121, 139, 22620, 15960, 2, 1);
        check("every declared shape is built", shapes.size() == 10);
        // A caller who is in no conversation loses the positive chat half and nothing else.
        check("and the own-conversation shape drops out when there is none",
            WriteShapes.forCaller(121, 139, 22620, 15960, null, 1).size() == 9);
        for (WriteShapes.Shape shape : shapes) {
            String refusal = shape.probe().refusal();
            check("accepted: " + shape.name(), refusal == null);
            if (refusal != null)
                System.out.println("       " + refusal);
        }

        System.out.println();
        System.out.println("The companion keeps the FIELD SET identical — the whole point");
        for (WriteShapes.Shape shape : shapes)
            check("same statement text: " + shape.name(),
                shape.probe().companionStatement().equals(shape.probe().statement()));

        System.out.println();
        System.out.println("What the form refuses");
        // Nothing changed: the write would SUCCEED and commit.
        check("a companion identical in every value is refused",
            probe("insert Error set route=$1", new Object[]{"/booking"},
                  "insert Error set route=$1", new Object[]{"/booking"}) != null);
        // Changed, but to something storable: it would also commit.
        check("a companion whose change is storable is refused",
            probe("insert Error set route=$1", new Object[]{"/booking"},
                  "insert Error set route=$1", new Object[]{"/elsewhere"}) != null);
        // Two changes: one of them may be a value a policy judges.
        check("a companion differing in two values is refused",
            probe("insert Error set route=$1, userAgent=$2", new Object[]{"/booking", "ua"},
                  "insert Error set route=$1, userAgent=$2",
                  new Object[]{WriteProbe.OVERFLOW, WriteProbe.OVERFLOW}) != null);
        check("a companion with a different parameter count is refused",
            probe("insert Error set route=$1", new Object[]{"/booking"},
                  "insert Error set route=$1", new Object[]{WriteProbe.OVERFLOW, "x"}) != null);

        System.out.println();
        System.out.println("A companion may never spoil a field the ENTITY'S OWN rule reads");
        // Found the hard way, twice. The six generic names are not the whole story: ChatWritePolicy
        // checks `kind` against MEMBER_MESSAGE_KINDS, so a spoiled kind was refused as "posts a kind
        // of message only staff post" -- and a member posting in their own conversation was reported
        // as forbidden. The guard has to know each rule's own fields, not just the generic ones.
        check("refuses to spoil ChatMessage's kind", rejected("ChatMessage", "kind"));
        check("refuses to spoil ChatMessage's conversation", rejected("ChatMessage", "conversation"));
        check("refuses to spoil PushSubscription's endpoint", rejected("PushSubscription", "endpoint"));
        check("refuses to spoil MediaConsumption's scheduledItem",
            rejected("MediaConsumption", "scheduledItem"));
        // ...while a field no rule reads is still available, or nothing could be spoiled at all.
        check("still allows ChatMessage's replyTo", !rejected("ChatMessage", "replyTo"));
        check("a field another entity's rule reads is free here",
            !rejected("Error", "kind"));

        System.out.println();
        System.out.println("A companion may never spoil a value the policies read");
        // THE REGRESSION GUARD: these six names are what every policy looks up in a write's values.
        for (String judged : List.of("attendance", "mail", "person", "role", "status", "userPerson"))
            check("refuses to spoil '" + judged + "'", spoilingIsRejected(judged));

        System.out.println();
        System.out.println("The census's additive companion still works");
        check("probe plus a poisoned id is still accepted",
            probe("delete Country where id=$1", new Object[]{1},
                  "delete Country where id=$1 and id=$2",
                  new Object[]{1, WriteProbe.POISON}) == null);

        System.out.println();
        System.out.println("WriteShapeCompanionCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    /** Whether WriteShapes refuses to build a companion that spoils the named field. */
    private static boolean spoilingIsRejected(String field) {
        return rejected("Error", field);
    }

    /** Whether the guard refuses to spoil this entity's field. */
    private static boolean rejected(String entity, String field) {
        try {
            WriteShapes.spoil(entity, field, WriteProbe.OVERFLOW, field + "=$1", new Object[]{"x"});
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }

    private static String probe(String statement, Object[] parameters,
                                String companion, Object[] companionParameters) {
        return new WriteProbe("check", "Error", WriteProbe.Verb.INSERT,
            statement, parameters, companion, companionParameters).refusal();
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }
}
