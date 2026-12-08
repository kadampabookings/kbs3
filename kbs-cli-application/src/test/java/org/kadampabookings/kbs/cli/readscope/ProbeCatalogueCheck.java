package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.ClientPath;
import dev.webfx.stack.db.query.cli.DqlRunner;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * That every probe asks a question this tool can actually ask, of the arm it belongs to.
 *
 * <h3>What is pinned, and the failure behind each</h3>
 *
 * <ul>
 *   <li><b>Every count probe is a count statement.</b> A probe whose statement selected rows would have its
 *       count refused at run time, in the middle of a rehearsal, rather than here.</li>
 *   <li><b>Every probe names its arm, or says it belongs to both.</b> A back-office probe asked as a member
 *       compiles under the member scope token and answers a different question; printing that under the
 *       back-office heading is the whole failure this tool guards against.</li>
 *   <li><b>No probe binds a {@code caller.*} parameter.</b> The server refuses one outright, so such a probe
 *       would come back "refused" and be read as a scope refusal.</li>
 *   <li><b>The three enforced roots are all covered.</b> {@code ENFORCED_ROOTS} holds {@code Conversation},
 *       {@code ChatMessage} and {@code ChatMessageReaction}; a flip of three roots rehearsed with two probes
 *       leaves one root untested, which is a smaller version of exactly the "testing with one account"
 *       finding that made this rehearsal necessary.</li>
 *   <li><b>{@code persons-visible} asserts nothing and is marked personal.</b> Not for want of something to
 *       satisfy — since {@code PersonReadScope} the member arm has a rule — but for want of anything to
 *       compare against: every front-office caller gets the MEMBER token, so no run in this probe's own
 *       audience can record the unscoped baseline {@code OWN_ROWS_ONLY} needs. See {@code Probes}.</li>
 * </ul>
 *
 * <p><b>Probed by deletion:</b> removing the comparison in {@code Probe.audienceRefusal}, and separately
 * changing one probe's statement to a row select, each made this check fail; both were restored.
 *
 * @author Claude Code
 */
public class ProbeCatalogueCheck {

    static int pass, fail;

    static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else { fail++; System.out.println("  FAIL " + what); }
    }

    public static void main(String[] args) {
        System.out.println("Every probe is askable");
        Set<String> names = new HashSet<>();
        DqlRunner runner = new DqlRunner("MDS", 1000);
        for (Probe probe : Probes.all()) {
            check(probe.name() + " has a unique name", names.add(probe.name()));
            // A leading CTE is allowed (since 2026-12-07, for the query-shape probes): the count is still the
            // statement's own select, and still server-side.
            check(probe.name() + " counts on the server ('[with ... ] select count(1) as n from ...')",
                  probe.dql().startsWith("select count(1) as n from ")
                  || probe.dql().startsWith("with ") && probe.dql().contains(") select count(1) as n from "));
            check(probe.name() + " has a summary someone can read",
                  probe.summary() != null && probe.summary().length() > 20);
            check(probe.name() + " is a statement the client path accepts",
                  ClientPath.refusalFor(runner.argumentFor(probe.dql(), new Object[probe.parameterCount()])) == null);
            if (probe.hasRows())
                check(probe.name() + "'s row form selects rows, not a count",
                      !probe.rowsDql().contains("count(1)"));
            check(probe.name() + " is retrievable by name", Probes.byName(probe.name()) == probe);
        }
        check("an unknown name is not resolved", Probes.byName("no-such-probe") == null);

        System.out.println();
        System.out.println("Every probe belongs to an arm, and refuses the other one");
        check("conversations-for-event is back office",
              Probes.CONVERSATIONS_FOR_EVENT.audience() == Audience.BACK_OFFICE);
        check("and refuses a front-office session",
              Probes.CONVERSATIONS_FOR_EVENT.audienceRefusal(Audience.FRONT_OFFICE) != null);
        check("and accepts a back-office one",
              Probes.CONVERSATIONS_FOR_EVENT.audienceRefusal(Audience.BACK_OFFICE) == null);
        check("my-conversations is front office",
              Probes.MY_CONVERSATIONS.audience() == Audience.FRONT_OFFICE);
        check("and refuses a back-office session",
              Probes.MY_CONVERSATIONS.audienceRefusal(Audience.BACK_OFFICE) != null);
        check("persons-visible is front office — the member is the caller whose reach is the finding",
              Probes.PERSONS_VISIBLE.audience() == Audience.FRONT_OFFICE);
        check("unenforced-root belongs to BOTH arms, which is the assertion",
              Probes.UNENFORCED_ROOT.audience() == null
              && Probes.UNENFORCED_ROOT.audienceRefusal(Audience.FRONT_OFFICE) == null
              && Probes.UNENFORCED_ROOT.audienceRefusal(Audience.BACK_OFFICE) == null);
        check("an unconfirmed audience is refused by a probe that names an arm",
              Probes.MY_CONVERSATIONS.audienceRefusal(null) != null);

        System.out.println();
        System.out.println("The three enforced roots are all covered");
        check("Conversation", covers("Conversation"));
        check("ChatMessage", covers("ChatMessage"));
        check("ChatMessageReaction", covers("ChatMessageReaction"));
        check("and ChatPresence is probed as the UNENFORCED root, not as a fourth enforced one",
              Probes.UNENFORCED_ROOT.dql().contains("ChatPresence")
              && Probes.UNENFORCED_ROOT.invariants().contains(Invariant.UNCHANGED_FOR_EVERY_CALLER));

        System.out.println();
        System.out.println("Caller values are asked for in the statement, never bound");
        check("my-conversations writes CALLER_PERSON in the statement",
              Probes.MY_CONVERSATIONS.dql().contains("CALLER_PERSON"));
        check("and takes no parameters, so nothing can be bound in its place",
              Probes.MY_CONVERSATIONS.parameterCount() == 0);

        System.out.println();
        System.out.println("Event probes take exactly one event id");
        for (Probe probe : new Probe[] {Probes.CONVERSATIONS_FOR_EVENT, Probes.MESSAGES_FOR_EVENT,
                                        Probes.REACTIONS_FOR_EVENT}) {
            check(probe.name() + " takes one parameter, the event",
                  probe.parameterCount() == 1 && Probes.EVENT.equals(probe.parameters().get(0)));
            check(probe.name() + " binds it as $1",
                  probe.dql().contains("$1") && !probe.dql().contains("$2"));
            check(probe.name() + " asserts all three event relations",
                  probe.invariants().containsAll(List.of(Invariant.NEVER_WIDER,
                                                         Invariant.EMPTY_WHERE_NOT_GRANTED,
                                                         Invariant.EQUAL_WHERE_GRANTED)));
        }

        System.out.println();
        System.out.println("The measurement probe asserts nothing and says so");
        check("persons-visible has no invariant — no front-office run can record the baseline one needs",
              Probes.PERSONS_VISIBLE.invariants().isEmpty());
        check("and is marked as personal, so its rows need a second flag",
              Probes.PERSONS_VISIBLE.showsPersonalData());
        check("while the chat probes are not — their counts and ids are not personal data",
              !Probes.CONVERSATIONS_FOR_EVENT.showsPersonalData()
              && !Probes.MESSAGES_FOR_EVENT.showsPersonalData());
        check("and the message row form deliberately omits the message bodies",
              !Probes.MESSAGES_FOR_EVENT.rowsDql().contains("content"));

        System.out.println();
        System.out.println("A probe record with no invariant is a legal record — the arbitrary-statement shape");
        Probe arbitrary = new Probe("ad-hoc", "whatever was typed", Probe.Coverage.BY_DESIGN, null, false,
                                    "select count(1) as n from Event", List.of(), null, null, false);
        check("it constructs", arbitrary.invariants().isEmpty() && arbitrary.parameters().isEmpty());
        check("it belongs to no arm, so no arm refuses it",
              arbitrary.audienceRefusal(Audience.FRONT_OFFICE) == null);

        System.out.println();
        System.out.println("Every probe says where its control has got to");
        // The catalogue carried this already, as prose in each probe's javadoc -- "the one the design note
        // said would fail", "still no invariant, but the reason has changed twice". A field makes it a
        // fact that can be grouped, counted and shown, instead of something you have to read thirteen
        // comments to assemble.
        for (Probe probe : Probes.all())
            check(probe.name() + " is " + probe.coverage().label(), probe.coverage() != null);
        // NOT a check that every value is used. An empty KNOWN_GAP would mean the gaps are closed, which
        // is the outcome this whole arc is for -- a check asserting one exists would have to be deleted
        // on the best day the project ever has.
        for (Probe.Coverage coverage : Probe.Coverage.values()) {
            long count = Probes.all().stream().filter(p -> p.coverage() == coverage).count();
            System.out.println("    " + coverage.label() + ": " + count + " \u2014 " + coverage.meaning());
        }
        check("a probe cannot be added without saying", refusesMissingCoverage());
        check("and 'by design' is not a fourth flavour of incomplete: both its members assert"
              + " a CURRENT answer",
              Probes.UNENFORCED_ROOT.coverage() == Probe.Coverage.BY_DESIGN
              && Probes.CART_LOOKUP_WITHOUT_SESSION.coverage() == Probe.Coverage.BY_DESIGN
              && !Probes.UNENFORCED_ROOT.invariants().isEmpty()
              && !Probes.CART_LOOKUP_WITHOUT_SESSION.invariants().isEmpty());

        System.out.println();
        System.out.println("A statement does not identify a probe; the statement AND the caller do");
        // Two probes may deliberately carry the same DQL -- the point of persons-visible against
        // persons-in-my-centres is that the SAME read answers differently per arm. What must never
        // happen is two probes agreeing on both, because then nothing a report or a pasted block can
        // print tells them apart.
        java.util.Map<String, java.util.List<Probe>> byStatement = new java.util.LinkedHashMap<>();
        for (Probe probe : Probes.all())
            byStatement.computeIfAbsent(probe.dql(), k -> new java.util.ArrayList<>()).add(probe);
        for (Probe probe : Probes.all())
            check(probe.name() + " says who is meant to ask it",
                  probe.callerLabel() != null && !probe.callerLabel().isBlank());
        boolean statementAndCallerUnique = true;
        for (java.util.List<Probe> sharing : byStatement.values())
            statementAndCallerUnique &= sharing.size()
                == sharing.stream().map(Probe::callerLabel).distinct().count();
        check("no two probes share a statement AND a caller", statementAndCallerUnique);
        check("the caller is what separates the three Person probes",
              java.util.Set.of(Probes.PERSONS_VISIBLE.callerLabel(),
                               Probes.PERSONS_IN_MY_CENTRES.callerLabel(),
                               Probes.PERSONS_WITHOUT_SESSION.callerLabel()).size() == 3
              && Probes.PERSONS_VISIBLE.dql().equals(Probes.PERSONS_IN_MY_CENTRES.dql())
              && Probes.PERSONS_VISIBLE.dql().equals(Probes.PERSONS_WITHOUT_SESSION.dql()));
        // describe() and the window's pasted comment both print this, so it is one string in one place.
        check("describe() prints the same caller it reports",
              Probes.PERSONS_WITHOUT_SESSION.describe()
                    .contains("[" + Probes.PERSONS_WITHOUT_SESSION.callerLabel() + "]")
              && Probes.MY_BOOKINGS.describe()
                      .contains("[" + Probes.MY_BOOKINGS.callerLabel() + "]"));
        check("a signed-out probe is labelled by its anonymity, not by an arm",
              "no session".equals(Probes.PERSONS_WITHOUT_SESSION.callerLabel())
              && Probes.PERSONS_WITHOUT_SESSION.audience() == null);
        check("a probe written for neither arm says so rather than naming one",
              "either arm".equals(Probes.UNENFORCED_ROOT.callerLabel()));

        System.out.println();
        System.out.println("The member row rules are each asked as their complement, and asserted zero");
        // ADDED 2026-12-07. One probe per root BookingLineReadScope and MemberRecordsReadScope enforce, each
        // counting the rows that belong to nobody on the caller's account. What makes the assertion mean
        // something is pinned here: the complement is derived from CALLER_ACCOUNT (not bound, not the
        // scope's own expression), with subqueries and no navigated path, asked by a member.
        java.util.Map<String, Probe> rowRules = new java.util.LinkedHashMap<>();
        rowRules.put("DocumentLine", Probes.BOOKING_LINES_OUTSIDE_MY_ACCOUNT);
        rowRules.put("Attendance", Probes.ATTENDANCES_OUTSIDE_MY_ACCOUNT);
        rowRules.put("MediaConsumption", Probes.MEDIA_CONSUMPTIONS_OUTSIDE_MY_ACCOUNT);
        rowRules.put("Invitation", Probes.INVITATIONS_OUTSIDE_MY_ACCOUNT);
        rowRules.put("SupportReport", Probes.SUPPORT_REPORTS_OUTSIDE_MY_ACCOUNT);
        rowRules.put("PushSubscriptionRecipient", Probes.PUSH_RECIPIENTS_OUTSIDE_MY_ACCOUNT);
        rowRules.forEach((root, probe) -> {
            check(probe.name() + " counts " + root, probe.dql().startsWith("select count(1) as n from " + root + " where "));
            check(probe.name() + " is a member's question, signed in", probe.audience() == Audience.FRONT_OFFICE && !probe.anonymous());
            check(probe.name() + " asserts nothing outside the account, and nothing that needs a baseline",
                  probe.invariants().equals(List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT)));
            check(probe.name() + " derives the account from CALLER_ACCOUNT and binds nothing",
                  probe.dql().contains("CALLER_ACCOUNT") && probe.parameterCount() == 0);
            check(probe.name() + " uses no navigated path, whose join could carry a scope and hide rows",
                  !probe.dql().matches("(?s).*\\b[a-z][A-Za-z_]*\\.[a-z][A-Za-z_]*\\b.*"));
            check(probe.name() + " row form selects ids only", probe.rowsDql().startsWith("select id from " + root + " ")
                  && !probe.showsPersonalData());
            check(probe.name() + " is enforced", probe.coverage() == Probe.Coverage.ENFORCED);
        });
        for (Probe probe : Probes.all())
            if (probe.invariants().contains(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT))
                check(probe.name() + " carries the relation only as a member's probe",
                      probe.audience() == Audience.FRONT_OFFICE && !probe.anonymous());
        check("the room-mate link is the one reach outside the account DocumentLine's probe allows",
              Probes.BOOKING_LINES_OUTSIDE_MY_ACCOUNT.dql().contains("!(share_mate_ownerDocumentLine in"));

        System.out.println();
        System.out.println("The query-shape probes ask a member, and assert the account complement is empty");
        // ADDED 2026-12-07. Each wraps the same complement in a shape the compiler must scope.
        for (Probe probe : List.of(Probes.SHAPE_SUBQUERY_UNDER_PUBLIC_ROOT, Probes.SHAPE_UNION_IN_SUBQUERY,
                                   Probes.SHAPE_CTE_BODY, Probes.SHAPE_CTE_SHADOWS_A_TABLE,
                                   Probes.SHAPE_ALIAS_CAPTURE, Probes.SHAPE_PARAMETER_CROSSING)) {
            check(probe.name() + " is a member's question asserting nothing outside the account",
                  probe.audience() == Audience.FRONT_OFFICE && !probe.anonymous()
                  && probe.invariants().equals(List.of(Invariant.NOTHING_OUTSIDE_MY_ACCOUNT)));
        }
        check("shape-subquery-under-public-root and shape-union-in-subquery count a PUBLIC root, so only the"
              + " subquery's scope can keep the answer at zero",
              Probes.SHAPE_SUBQUERY_UNDER_PUBLIC_ROOT.dql().contains("from ScheduledItem where id in (select")
              && Probes.SHAPE_UNION_IN_SUBQUERY.dql().contains(" union select "));
        check("shape-cte-shadows-a-table names its CTE after a table the member rule reads, and its complement"
              + " never names that table",
              Probes.SHAPE_CTE_SHADOWS_A_TABLE.dql().startsWith("with Person as (")
              && !Probes.SHAPE_CTE_SHADOWS_A_TABLE.dql().substring("with Person as (".length()).contains("from Person"));
        check("shape-alias-capture takes the alias the booking-line rule gives its own line",
              Probes.SHAPE_ALIAS_CAPTURE.dql().contains("from DocumentLine m where"));
        check("shape-parameter-crossing binds its own $1, to a fixed value",
              Probes.SHAPE_PARAMETER_CROSSING.parameterCount() == 1
              && Probes.SHAPE_PARAMETER_CROSSING.dql().contains("$1"));
        check("shape-path-from-made-up-cte-column follows a path from a literal the CTE made up, asked of a"
              + " member only (super is unscoped, and the rule rightly spares it)",
              Probes.SHAPE_PATH_FROM_MADE_UP_CTE_COLUMN.dql().contains("5 as cart_id")
              && Probes.SHAPE_PATH_FROM_MADE_UP_CTE_COLUMN.dql().contains("cart.uuid")
              && Probes.SHAPE_PATH_FROM_MADE_UP_CTE_COLUMN.audience() == Audience.FRONT_OFFICE
              && Probes.SHAPE_PATH_FROM_MADE_UP_CTE_COLUMN.invariants().equals(List.of(Invariant.CTE_PATH_REFUSED)));
        check("and its counterweight follows a path from a column the body took from the table, which must answer",
              Probes.SHAPE_PATH_FROM_REAL_CTE_COLUMN.dql().contains("select id, person from Document")
              && Probes.SHAPE_PATH_FROM_REAL_CTE_COLUMN.invariants().equals(List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS)));
        check("the account-complement shapes count a guest's cart as owned, so a guest can be asked them too",
              List.of(Probes.SHAPE_SUBQUERY_UNDER_PUBLIC_ROOT, Probes.SHAPE_UNION_IN_SUBQUERY, Probes.SHAPE_CTE_BODY,
                      Probes.SHAPE_CTE_SHADOWS_A_TABLE, Probes.SHAPE_ALIAS_CAPTURE, Probes.SHAPE_PARAMETER_CROSSING)
                  .stream().allMatch(p -> p.dql().contains("CALLER_CART_UUID") && p.dql().contains("CALLER_ACCOUNT")));
        check("while the row-rule probes stay member-only: no cart half, so a guest must never be asked them",
              !Probes.BOOKING_LINES_OUTSIDE_MY_ACCOUNT.dql().contains("CALLER_CART_UUID")
              && !Scenarios.QUERY_SHAPES.probes().contains(Probes.BOOKING_LINES_OUTSIDE_MY_ACCOUNT));
        check("the query-shapes scenario asks every shape probe, as a member and as a guest",
              Scenarios.QUERY_SHAPES.probes().containsAll(List.of(Probes.SHAPE_SUBQUERY_UNDER_PUBLIC_ROOT,
                  Probes.SHAPE_UNION_IN_SUBQUERY, Probes.SHAPE_CTE_BODY, Probes.SHAPE_CTE_SHADOWS_A_TABLE,
                  Probes.SHAPE_ALIAS_CAPTURE, Probes.SHAPE_PARAMETER_CROSSING,
                  Probes.SHAPE_PATH_FROM_MADE_UP_CTE_COLUMN, Probes.SHAPE_PATH_FROM_REAL_CTE_COLUMN))
              && Scenarios.QUERY_SHAPES.probes().stream()
                     .allMatch(p -> p.name().startsWith("shape-") || p == Probes.CARTS_OUTSIDE_WHAT_I_OWN)
              && Scenarios.QUERY_SHAPES.callerSlots().equals(List.of("fo", "g")));
        check("and the cart probe, whose rule has an account arm and a cart arm, is asked of both",
              Scenarios.QUERY_SHAPES.probes().contains(Probes.CARTS_OUTSIDE_WHAT_I_OWN)
              && Probes.CARTS_OUTSIDE_WHAT_I_OWN.dql().contains("CALLER_CART_UUID")
              && Probes.CARTS_OUTSIDE_WHAT_I_OWN.dql().contains("CALLER_ACCOUNT")
              // a NOT IN over a list with a NULL in it is never true: the owned list must exclude cartless bookings
              && Probes.CARTS_OUTSIDE_WHAT_I_OWN.dql().contains("cart!=null"));
        check("and a caller with no session is asked for every cart, and must get none",
              Probes.CARTS_WITHOUT_SESSION.anonymous()
              && Probes.CARTS_WITHOUT_SESSION.invariants().equals(List.of(Invariant.NOTHING_WITHOUT_A_SESSION)));
        check("shape-cte-body is enforced since webfx-stack 93b43d55 scoped a select of a CTE in its body only",
              Probes.SHAPE_CTE_BODY.coverage() == Probe.Coverage.ENFORCED);

        System.out.println();
        System.out.println("Comments are refused to members and signed-out callers, and served to staff");
        for (Probe probe : List.of(Probes.BOOKING_COMMENT_STAFF_ONLY, Probes.BOOKING_LINE_COMMENT_STAFF_ONLY,
                                   Probes.BOOKING_COMMENT_BY_PATH_STAFF_ONLY, Probes.RATE_COMMENT_STAFF_ONLY,
                                   Probes.RATE_COMMENT_STAFF_ONLY_WITHOUT_SESSION))
            check(probe.name() + " asserts the deny list's refusal, never of the back office",
                  probe.invariants().equals(List.of(Invariant.REFUSED_FOR_EVERY_CALLER))
                  && probe.audience() != Audience.BACK_OFFICE && probe.dql().contains("comment"));
        check("comments-served-to-staff is the back office's, and must answer",
              Probes.COMMENTS_SERVED_TO_STAFF.audience() == Audience.BACK_OFFICE
              && Probes.COMMENTS_SERVED_TO_STAFF.invariants().equals(List.of(Invariant.SERVED_WHERE_NO_RULE_FORBIDS)));

        System.out.println();
        System.out.println("ProbeCatalogueCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    /**
     * That the record itself refuses a probe with no coverage.
     *
     * <p>Checked here as well as enforced there because the enforcement is the point: a catalogue where
     * half the entries say nothing answers no question at all, and a default of "unknown" is exactly the
     * value that would accumulate.
     */
    static boolean refusesMissingCoverage() {
        try {
            new Probe("no-coverage", "whatever", null, null, false,
                      "select count(1) as n from Event", List.of(), null, null, false);
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }

    /**
     * Whether some probe with the event relations reads this entity as its ROOT.
     *
     * <p>{@code "from <Entity> "} exactly, because 'ChatMessage' is a prefix of 'ChatMessageReaction': a
     * substring test would let the reaction probe stand in for the message one and report a root as covered
     * when it is not.
     */
    static boolean covers(String entity) {
        for (Probe probe : Probes.all())
            if (probe.invariants().contains(Invariant.EQUAL_WHERE_GRANTED)
                && probe.dql().contains("from " + entity + " "))
                return true;
        return false;
    }
}
