package org.kadampabookings.kbs.cli.readscope;

import org.kadampabookings.kbs.cli.readscope.Invariant.Measurement;
import org.kadampabookings.kbs.cli.readscope.Invariant.Verdict;

/**
 * That each relation says yes only when it should, no when it should, and "not evaluated" when it cannot tell.
 *
 * <h3>The three outcomes, and why the third is as important as the second</h3>
 *
 * <p>An invariant that cannot be evaluated — no baseline, or nobody said whether the caller is granted the
 * event — must say so, loudly, rather than defaulting either way. Defaulting to "holds" is a rehearsal that
 * passes having asserted nothing, which is the shape of instrument this arc has already been misled by: on 20
 * November a probe that could not see its own subject reported zero and was believed, at a cost of three days
 * and two censuses. Defaulting to "violated" is an instrument that fails for the wrong reason, which is how a
 * check stops being run.
 *
 * <h3>Each relation's real failure</h3>
 *
 * <ul>
 *   <li>{@code NEVER_WIDER} — a scope that widened a read. The only direction that must never happen.</li>
 *   <li>{@code EMPTY_WHERE_NOT_GRANTED} — the scope is not restricting. The half the UI rehearsal cannot
 *       ask, because the event picker will not offer an event the operator does not hold.</li>
 *   <li>{@code EQUAL_WHERE_GRANTED} — 11 November: 249 conversations to 0.</li>
 *   <li>{@code OWN_ROWS_ONLY} — the member arm reading the whole table.</li>
 *   <li>{@code UNCHANGED_FOR_EVERY_CALLER} — enforcement leaking past the roots it names.</li>
 *   <li>{@code REFUSED_FOR_EVERY_CALLER} — a column deny that is not reaching clients. It fails on an
 *       ANSWER of any size, zero included, because a deny is a refusal at compile time.</li>
 *   <li>{@code SERVED_WHERE_NO_RULE_FORBIDS} — a declaration that reaches further than it says, which is
 *       an outage rather than a leak and therefore invisible to every relation above.</li>
 * </ul>
 *
 * <h3>WHICH refusal, which is the half a boolean cannot carry</h3>
 *
 * <p>Three sentences refuse a client read and they mean different things. Two of the three turn up at a
 * deny probe looking like success — a lapsed session refusing a closed root, and the guard refusing every
 * query on a server because nothing can check them — so the relations that assert a refusal take the
 * REASON and answer "not proven" for the wrong one. The assertions below are mostly about that: a probe
 * that goes green when the server is least able to answer is worse than no probe.
 *
 * <p><b>Probed by deletion:</b> each relation's comparison was removed in turn and this check failed each
 * time; all were restored. Removing the null-baseline guards turned four checks into NullPointerExceptions
 * rather than failures — also a fail, and the reason those guards come first.
 *
 * @author Claude Code
 */
public class InvariantCheck {

    static int pass, fail;

    static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else { fail++; System.out.println("  FAIL " + what); }
    }

    /** Whether building this throws — the point being that some shapes must not be constructible. */
    static boolean refuses(Runnable build) {
        try {
            build.run();
            return false;
        } catch (IllegalArgumentException refused) {
            return true;
        }
    }

    static Measurement measurement(long scoped, Long unscoped, Boolean reachable) {
        return new Measurement("a-probe", "a-caller", scoped, unscoped, reachable);
    }

    static boolean holds(Invariant invariant, Measurement measurement) {
        return invariant.evaluate(measurement).outcome() == Verdict.Outcome.HOLDS;
    }

    static boolean violated(Invariant invariant, Measurement measurement) {
        return invariant.evaluate(measurement).violated();
    }

    static boolean notEvaluated(Invariant invariant, Measurement measurement) {
        return invariant.evaluate(measurement).outcome() == Verdict.Outcome.NOT_EVALUATED;
    }

    public static void main(String[] args) {
        System.out.println("scoped <= unscoped — the direction that must never happen");
        check("fewer than unscoped holds", holds(Invariant.NEVER_WIDER, measurement(133, 249L, null)));
        check("equal to unscoped holds", holds(Invariant.NEVER_WIDER, measurement(249, 249L, null)));
        check("zero holds", holds(Invariant.NEVER_WIDER, measurement(0, 249L, null)));
        check("MORE than unscoped is a violation", violated(Invariant.NEVER_WIDER, measurement(250, 249L, null)));
        check("one more is a violation — not a rounding allowance",
              violated(Invariant.NEVER_WIDER, measurement(1, 0L, null)));
        check("without a baseline it is NOT evaluated, rather than assumed",
              notEvaluated(Invariant.NEVER_WIDER, measurement(133, null, null)));
        check("and the explanation tells the operator how to record one",
              Invariant.NEVER_WIDER.evaluate(measurement(133, null, null)).detail().contains("--as-baseline"));

        System.out.println();
        System.out.println("scoped = 0 where no grant reaches the event — the half the UI cannot ask");
        check("zero for an unreachable event holds",
              holds(Invariant.EMPTY_WHERE_NOT_GRANTED, measurement(0, 249L, false)));
        check("ANY row for an unreachable event is a violation",
              violated(Invariant.EMPTY_WHERE_NOT_GRANTED, measurement(1, 249L, false)));
        check("and the message says the scope is not restricting",
              Invariant.EMPTY_WHERE_NOT_GRANTED.evaluate(measurement(1, 249L, false)).detail()
                  .contains("not restricting"));
        check("it does not apply to a reachable event",
              notEvaluated(Invariant.EMPTY_WHERE_NOT_GRANTED, measurement(133, 249L, true)));
        check("and it does not apply when nobody said whether the event is reachable",
              notEvaluated(Invariant.EMPTY_WHERE_NOT_GRANTED, measurement(133, 249L, null)));
        check("it needs no baseline — zero is zero",
              holds(Invariant.EMPTY_WHERE_NOT_GRANTED, measurement(0, null, false)));

        System.out.println();
        System.out.println("scoped = unscoped where the caller IS granted — the 11 November failure");
        check("equal holds", holds(Invariant.EQUAL_WHERE_GRANTED, measurement(133, 133L, true)));
        check("SHORT is a violation", violated(Invariant.EQUAL_WHERE_GRANTED, measurement(132, 133L, true)));
        check("EMPTY is a violation — this is the 249-to-0 case",
              violated(Invariant.EQUAL_WHERE_GRANTED, measurement(0, 249L, true)));
        check("and the message names 11 November, so the reader knows what they are looking at",
              Invariant.EQUAL_WHERE_GRANTED.evaluate(measurement(0, 249L, true)).detail()
                  .contains("11 November"));
        check("it does not apply to an unreachable event",
              notEvaluated(Invariant.EQUAL_WHERE_GRANTED, measurement(0, 249L, false)));
        check("without a baseline it is NOT evaluated",
              notEvaluated(Invariant.EQUAL_WHERE_GRANTED, measurement(133, null, true)));
        check("an event with no conversations at all still holds at 0 = 0",
              holds(Invariant.EQUAL_WHERE_GRANTED, measurement(0, 0L, true)));

        System.out.println();
        System.out.println("a member reads their own rows and no others");
        check("one of many holds", holds(Invariant.OWN_ROWS_ONLY, measurement(1, 249L, null)));
        check("reading the WHOLE table is a violation — a scope that returns everything is not a scope",
              violated(Invariant.OWN_ROWS_ONLY, measurement(249, 249L, null)));
        check("reading more than the whole table is a violation",
              violated(Invariant.OWN_ROWS_ONLY, measurement(250, 249L, null)));
        check("reading none holds — a member with no conversations is not a failure",
              holds(Invariant.OWN_ROWS_ONLY, measurement(0, 249L, null)));
        check("an empty table does not read as 'the member saw everything'",
              holds(Invariant.OWN_ROWS_ONLY, measurement(0, 0L, null)));
        check("without a baseline it is NOT evaluated",
              notEvaluated(Invariant.OWN_ROWS_ONLY, measurement(1, null, null)));

        System.out.println();
        System.out.println("an unenforced root answers the same for every caller");
        check("equal holds", holds(Invariant.UNCHANGED_FOR_EVERY_CALLER, measurement(12, 12L, null)));
        check("any difference is a violation, in either direction",
              violated(Invariant.UNCHANGED_FOR_EVERY_CALLER, measurement(11, 12L, null))
              && violated(Invariant.UNCHANGED_FOR_EVERY_CALLER, measurement(13, 12L, null)));
        check("and the message says enforcement has reached an entity outside ENFORCED_ROOTS",
              Invariant.UNCHANGED_FOR_EVERY_CALLER.evaluate(measurement(11, 12L, null)).detail()
                  .contains("ENFORCED_ROOTS"));
        check("without a baseline it is NOT evaluated",
              notEvaluated(Invariant.UNCHANGED_FOR_EVERY_CALLER, measurement(12, null, null)));

        System.out.println();
        System.out.println("Every relation states itself, and a verdict reads as one line");
        for (Invariant invariant : Invariant.values()) {
            check(invariant.name() + " states its relation in words",
                  invariant.statement() != null && !invariant.statement().isBlank());
            Verdict verdict = invariant.evaluate(measurement(0, null, null));
            check(invariant.name() + " never throws on a measurement with nothing in it", verdict != null);
            check(invariant.name() + "'s verdict prints its relation and its detail",
                  verdict.describe().contains(invariant.statement()) && verdict.describe().contains("—"));
        }
        check("a not-evaluated verdict is marked, not blank — silence is the failure this arc was misled by",
              Invariant.NEVER_WIDER.evaluate(measurement(0, null, null)).describe().contains("??"));
        check("a violation is marked FAIL",
              Invariant.NEVER_WIDER.evaluate(measurement(1, 0L, null)).describe().contains("FAIL"));

        System.out.println();
        System.out.println("A REFUSAL IS NOT A COUNT: nothing judges a read that never ran");
        // The property ScenarioRunner got wrong. A refusal was passed as scopedCount 0 with the
        // baseline still attached, and the four relations that compare numbers judged it: one called it
        // a pass, one raised a scope alarm. These assert the two halves -- that a refusal is never
        // judged, and that a measurement claiming otherwise cannot be built at all.
        for (Invariant invariant : Invariant.values())
            check(invariant.name() + " answers a refusal rather than throwing on it",
                  invariant.evaluate(Measurement.refused("a-probe", "a-caller")) != null);
        // NOT every relation: a refusal is a real answer to some of them, and BOUNDED_READ_STILL_ANSWERS
        // is the one whose whole point is that a refusal is the failure -- "the symptom in production is
        // people unable to pay". The property is about the relations that compare a count to a baseline,
        // which have no way to tell an invented zero from a measured one.
        check("a refusal IS the violation for the bounded anonymous read",
              violated(Invariant.BOUNDED_READ_STILL_ANSWERS, Measurement.refused("p", "c")));
        check("the relations that compare to a baseline decline to judge a refusal",
              notEvaluated(Invariant.NEVER_WIDER, Measurement.refused("p", "c"))
              && notEvaluated(Invariant.OWN_ROWS_ONLY, Measurement.refused("p", "c"))
              && notEvaluated(Invariant.UNCHANGED_FOR_EVERY_CALLER, Measurement.refused("p", "c")));
        check("a refusal cannot be dressed up as a count of zero",
              refuses(() -> new Measurement("p", "c", 0, 1204L, null, true)));
        check("nor as a count of zero with no baseline",
              refuses(() -> new Measurement("p", "c", 0, null, null, true)));
        check("while the factory's own shape is accepted",
              Measurement.refused("p", "c").refused()
              && Measurement.refused("p", "c").unscopedCount() == null);
        check("and an ordinary measurement of zero is untouched",
              holds(Invariant.NEVER_WIDER, measurement(0, 10L, null)));

        System.out.println();
        System.out.println("A COLUMN DENY: refused, by the deny list, whoever asked");
        Measurement byTheDenyList = Measurement.refused("p", "c", ReadPolicy.Refusal.CLIENT_READ_DENIED);
        Measurement noSession = Measurement.refused("p", "c", ReadPolicy.Refusal.NO_SESSION);
        Measurement uncheckable = Measurement.refused("p", "c", ReadPolicy.Refusal.UNCHECKABLE);
        check("the deny list's own refusal is the pass",
              holds(Invariant.REFUSED_FOR_EVERY_CALLER, byTheDenyList));
        // The failure this relation is for: declare() stopped running on 2026-10-30 and production found
        // out. An answer of ANY size means the statement compiled, so zero is not a weaker pass.
        check("an answer is the violation, however large",
              violated(Invariant.REFUSED_FOR_EVERY_CALLER, measurement(59714, null, null)));
        check("and an answer of ZERO is the same violation — a deny refuses at compile time",
              violated(Invariant.REFUSED_FOR_EVERY_CALLER, measurement(0, null, null)));
        check("a no-session refusal proves nothing: these probes are asked by a signed-in caller",
              notEvaluated(Invariant.REFUSED_FOR_EVERY_CALLER, noSession));
        check("and says to suspect the run",
              Invariant.REFUSED_FOR_EVERY_CALLER.evaluate(noSession).detail().contains("run"));
        // The inversion worth the line: the guard refuses everything it cannot check, so this refusal
        // is greenest exactly when the server is answering nothing at all.
        check("nor does the guard's fail-closed refusal",
              notEvaluated(Invariant.REFUSED_FOR_EVERY_CALLER, uncheckable));
        check("nor a refusal nobody recorded a reason for",
              notEvaluated(Invariant.REFUSED_FOR_EVERY_CALLER, Measurement.refused("p", "c")));

        System.out.println();
        System.out.println("AND THE PAIR: a read no rule forbids must still answer");
        check("an answer is the pass, whatever it counts",
              holds(Invariant.SERVED_WHERE_NO_RULE_FORBIDS, measurement(0, null, null))
              && holds(Invariant.SERVED_WHERE_NO_RULE_FORBIDS, measurement(1204, null, null)));
        check("a deny-list refusal is the violation — a declaration reaching further than it says",
              violated(Invariant.SERVED_WHERE_NO_RULE_FORBIDS, byTheDenyList));
        check("a no-session refusal is not: that is a run with no session, not a rule gone wide",
              notEvaluated(Invariant.SERVED_WHERE_NO_RULE_FORBIDS, noSession));
        check("and neither is the guard's",
              notEvaluated(Invariant.SERVED_WHERE_NO_RULE_FORBIDS, uncheckable));

        System.out.println();
        System.out.println("The closed-root canary no longer accepts a refusal from somewhere else");
        // It used to accept any refusal at all, which was safe while there was only one. With three, a
        // Person read refused by the deny list or by the guard would have read as proof that the root is
        // still closed -- evidence about something else entirely, under this probe's heading.
        check("the no-session policy's refusal is still the pass",
              holds(Invariant.REFUSED_WITHOUT_A_SESSION, noSession));
        check("and an unrecorded refusal still is, for the paths that cannot say",
              holds(Invariant.REFUSED_WITHOUT_A_SESSION, Measurement.refused("p", "c")));
        check("but a deny-list refusal says nothing about this root",
              notEvaluated(Invariant.REFUSED_WITHOUT_A_SESSION, byTheDenyList));
        check("and neither does the guard's",
              notEvaluated(Invariant.REFUSED_WITHOUT_A_SESSION, uncheckable));
        check("an ANSWER is still the violation it always was",
              violated(Invariant.REFUSED_WITHOUT_A_SESSION, measurement(0, null, null)));

        System.out.println();
        System.out.println("Nor does the EXPOSURE probe go green because the server stopped answering");
        // The four probes carrying this relation stand red over an open hole: booker-details, history,
        // mails and money-transfers without a session. Accepting the guard's refusal would flip all four
        // to HOLDS on a server answering nothing at all -- read as "the exposure is closed", which is the
        // inversion the whole arc exists to prevent. It is the same correction as the canary above, in
        // the opposite direction, and it was missed when that one was made.
        check("a statement the guard could not check is NOT evidence that nothing was read",
              notEvaluated(Invariant.NOTHING_WITHOUT_A_SESSION, uncheckable));
        check("and the detail sends the operator at the server rather than at the root",
              Invariant.NOTHING_WITHOUT_A_SESSION.evaluate(uncheckable).detail().contains("enforcement"));
        check("the no-session refusal IS the stronger pass, as it always was",
              holds(Invariant.NOTHING_WITHOUT_A_SESSION, noSession));
        check("so is a deny-list refusal -- a rule about this data, and the caller got none of it",
              holds(Invariant.NOTHING_WITHOUT_A_SESSION, byTheDenyList));
        check("and an unrecorded refusal stays the pass the two-argument factory expresses",
              holds(Invariant.NOTHING_WITHOUT_A_SESSION, Measurement.refused("p", "c")));
        check("a count of 0 holds it, and a count above 0 violates it, untouched",
              holds(Invariant.NOTHING_WITHOUT_A_SESSION, measurement(0, null, null))
              && violated(Invariant.NOTHING_WITHOUT_A_SESSION, measurement(487_561, null, null)));

        System.out.println();
        System.out.println("A reason belongs to a refusal, and nowhere else");
        check("an answered read cannot carry one",
              refuses(() -> new Measurement("p", "c", 3, null, null, false,
                                            ReadPolicy.Refusal.CLIENT_READ_DENIED)));
        check("while a refusal with no reason is still buildable — some paths cannot say",
              Measurement.refused("p", "c").refusal() == null);
        check("and the factory carries the one it was given",
              byTheDenyList.refusal() == ReadPolicy.Refusal.CLIENT_READ_DENIED);

        System.out.println();
        System.out.println("Which relations need an unscoped baseline, stated rather than inferred");
        check("the four that compare counts do",
              Invariant.NEVER_WIDER.needsUnscopedBaseline()
              && Invariant.EQUAL_WHERE_GRANTED.needsUnscopedBaseline()
              && Invariant.OWN_ROWS_ONLY.needsUnscopedBaseline()
              && Invariant.UNCHANGED_FOR_EVERY_CALLER.needsUnscopedBaseline());
        check("and the ones that assert a refusal or a zero do not",
              !Invariant.REFUSED_FOR_EVERY_CALLER.needsUnscopedBaseline()
              && !Invariant.SERVED_WHERE_NO_RULE_FORBIDS.needsUnscopedBaseline()
              && !Invariant.NOTHING_WITHOUT_A_SESSION.needsUnscopedBaseline()
              && !Invariant.REFUSED_WITHOUT_A_SESSION.needsUnscopedBaseline()
              && !Invariant.BOUNDED_READ_STILL_ANSWERS.needsUnscopedBaseline()
              && !Invariant.EMPTY_WHERE_NOT_GRANTED.needsUnscopedBaseline()
              && !Invariant.NOTHING_OUTSIDE_MY_ACCOUNT.needsUnscopedBaseline()
              && !Invariant.CTE_PATH_REFUSED.needsUnscopedBaseline());

        System.out.println();
        System.out.println("A path from a made-up CTE column is refused by the compiler's rule, and only that proves it");
        // ADDED 2026-12-07 with webfx-stack 93b43d55 (H-16).
        Invariant ctePath = Invariant.CTE_PATH_REFUSED;
        check("the compiler's CTE-path refusal holds",
              ctePath.evaluate(Measurement.refused("p", "fo", ReadPolicy.Refusal.CTE_PATH)).outcome() == Verdict.Outcome.HOLDS);
        check("an answer, zero included, is the escape",
              ctePath.evaluate(new Measurement("p", "fo", 0, null, null)).violated()
              && ctePath.evaluate(new Measurement("p", "fo", 5, null, null)).violated());
        check("any other refusal proves nothing about the rule",
              ctePath.evaluate(Measurement.refused("p", "fo", ReadPolicy.Refusal.FRONT_OFFICE_TIER)).outcome() == Verdict.Outcome.NOT_EVALUATED
              && ctePath.evaluate(Measurement.refused("p", "fo", ReadPolicy.Refusal.CLIENT_READ_DENIED)).outcome() == Verdict.Outcome.NOT_EVALUATED
              && ctePath.evaluate(Measurement.refused("p", "fo")).outcome() == Verdict.Outcome.NOT_EVALUATED);

        System.out.println();
        System.out.println("A member reads nothing outside their account: zero holds, a refusal is not a pass");
        // ADDED 2026-12-07 with the member row-rule probes. The mirror of NOTHING_WITHOUT_A_SESSION in the
        // one place it must differ: a member MAY read these classes, so a refusal is a broken page, not the
        // property, and must not go green.
        Invariant outside = Invariant.NOTHING_OUTSIDE_MY_ACCOUNT;
        check("0 holds, with no baseline",
              outside.evaluate(new Measurement("p", "fo", 0, null, null)).outcome() == Verdict.Outcome.HOLDS);
        check("1 is violated",
              outside.evaluate(new Measurement("p", "fo", 1, null, null)).violated());
        check("1,389,489 is violated — what any member read before the rule",
              outside.evaluate(new Measurement("p", "fo", 1_389_489, null, null)).violated());
        check("a baseline, if one were attached, changes nothing",
              outside.evaluate(new Measurement("p", "fo", 0, 1_389_489L, null)).outcome() == Verdict.Outcome.HOLDS);
        check("a refusal is reported unevaluated, never green",
              outside.evaluate(Measurement.refused("p", "fo", ReadPolicy.Refusal.CLIENT_READ_DENIED))
                  .outcome() == Verdict.Outcome.NOT_EVALUATED
              && outside.evaluate(Measurement.refused("p", "fo")).outcome() == Verdict.Outcome.NOT_EVALUATED);

        System.out.println();
        System.out.println("InvariantCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
