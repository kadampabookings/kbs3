package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.SlotNames;

import java.util.List;
import java.util.Map;

/**
 * That a scenario works out what it would ask, and says what it would not ask and why.
 *
 * <h3>Why the plan is a separate thing to check</h3>
 *
 * <p>This is the half of a run that can be checked at all. Executing one needs a server, three signed-in
 * sessions and a minute; deciding WHICH probe is asked as WHICH caller needs none of those, and it is
 * where the mistakes that matter live — a probe silently dropped because no slot holds its arm would
 * make a scenario report a clean run over a question it never asked.
 *
 * <p><b>Probed by deletion:</b> removing the arm refusal, the missing-parameter skip, the no-session
 * check and the baseline-first ordering each made this check fail; all four restored.
 *
 * @author Claude Code
 */
public class ScenarioPlanCheck {

    static int pass, fail;

    private static final String BO = Audience.BACK_OFFICE.tokenCode();
    private static final String FO = Audience.FRONT_OFFICE.tokenCode();

    /** Every slot signed in, each holding the arm its name suggests. */
    private static final Map<String, Audience> ALL_SIGNED_IN = Map.of(
        BO, Audience.BACK_OFFICE, FO, Audience.FRONT_OFFICE,
        SlotNames.SUPER, Audience.BACK_OFFICE);

    public static void main(String[] args) {

        section("A probe is asked only as a caller whose arm accepts it");
        List<ScenarioPlan.Step> enforced =
            ScenarioPlan.of(Scenarios.ENFORCED, ALL_SIGNED_IN, Map.of(Probes.EVENT, 1857));
        check("the front-office member probe is asked as fo",
              asked(enforced, "my-conversations", FO));
        check("and NOT as a back-office slot — the arm refuses it",
              skipped(enforced, "my-conversations", BO));
        check("a back-office probe is asked as bo",
              asked(enforced, "conversations-for-event", BO));
        check("and skipped for fo", skipped(enforced, "conversations-for-event", FO));
        check("every skip says why", enforced.stream()
              .filter(ScenarioPlan.Step::skipped)
              .allMatch(step -> step.skip() != null && step.skip().length() > 10));

        section("A probe with no value to bind is skipped, not failed");
        // The event belongs to the run, not to the catalogue, so a scenario over the chat roots asked
        // without one is three skips -- each naming the parameter -- rather than three errors.
        List<ScenarioPlan.Step> noEvent = ScenarioPlan.of(Scenarios.ENFORCED, ALL_SIGNED_IN, Map.of());
        check("the chat probes are skipped", skipped(noEvent, "conversations-for-event", BO));
        check("and the skip names the parameter",
              reasonFor(noEvent, "conversations-for-event", BO).contains("eventId"));
        check("while a probe needing nothing is still asked",
              asked(noEvent, "my-conversations", FO));

        section("A slot nobody signed into is a skip naming that slot");
        List<ScenarioPlan.Step> partly = ScenarioPlan.of(Scenarios.ENFORCED,
            Map.of(BO, Audience.BACK_OFFICE), Map.of(Probes.EVENT, 1857));
        check("the signed-in one is asked", asked(partly, "conversations-for-event", BO));
        check("the absent one is skipped and named",
              reasonFor(partly, "my-conversations", FO).contains("'" + FO + "'"));

        section("The slot's NAME does not decide its arm — the session does");
        // A slot called fo holding a back-office session is caught here, before a run spends a round
        // trip earning a refusal the plan could have predicted.
        List<ScenarioPlan.Step> misnamed = ScenarioPlan.of(Scenarios.ENFORCED,
            Map.of(FO, Audience.BACK_OFFICE), Map.of(Probes.EVENT, 1857));
        check("a front-office probe in a back-office session is skipped",
              skipped(misnamed, "my-conversations", FO));
        check("and the reason is the arm, not the slot",
              reasonFor(misnamed, "my-conversations", FO).contains("arm"));

        section("A skip carries its KIND, so a report can tell noise from news");
        // The window hides arm mismatches and shows everything else. That decision rests on the kind
        // rather than on the wording of the message, so rephrasing a message cannot silently start
        // hiding a probe somebody meant to ask.
        check("a wrong-arm skip is the catalogue's shape",
              find(enforced, "my-conversations", BO).reason() == ScenarioPlan.Reason.WRONG_ARM);
        check("and says so without being read",
              find(enforced, "my-conversations", BO).structural());
        check("a missing value is NOT the catalogue's shape — it is this run's",
              find(noEvent, "conversations-for-event", BO).reason() == ScenarioPlan.Reason.NO_VALUE
              && !find(noEvent, "conversations-for-event", BO).structural());
        check("nor is a slot nobody signed into",
              find(partly, "my-conversations", FO).reason() == ScenarioPlan.Reason.NO_SESSION
              && !find(partly, "my-conversations", FO).structural());
        check("asked and skipped agree with the kind",
              enforced.stream().allMatch(step ->
                  step.skipped() == (step.reason() != ScenarioPlan.Reason.ASKED)));
        check("both kinds can occur in one plan, so hiding one hides neither the other nor its probe",
              ScenarioPlan.structural(noEvent) > 0
              && noEvent.stream().filter(ScenarioPlan.Step::skipped)
                        .anyMatch(step -> !step.structural()));

        section("A skipped BASELINE is never hidden, whatever the reason");
        // The derived scenarios take ONE back-office slot as the baseline for both arms, so every
        // front-office probe in them loses its baseline to an arm mismatch. Treated as the catalogue's
        // shape and hidden, that turned "the regression suite: all of these are supposed to pass" into a
        // report that asserted nothing at all about the front-office arm and still exited zero.
        ScenarioPlan.Step frontOfficeBaseline = find(enforced, "my-conversations", SlotNames.SUPER);
        check("the front-office probe's baseline step is skipped as an arm mismatch",
              frontOfficeBaseline != null && frontOfficeBaseline.baseline()
              && frontOfficeBaseline.reason() == ScenarioPlan.Reason.WRONG_ARM);
        check("but it is NOT structural, so no report may hide it",
              frontOfficeBaseline != null && !frontOfficeBaseline.structural());
        check("while the same mismatch on a non-baseline caller still is",
              find(enforced, "my-conversations", BO).structural());
        check("no step that is counted as structural is a baseline",
              enforced.stream().filter(ScenarioPlan.Step::structural)
                      .noneMatch(ScenarioPlan.Step::baseline));

        section("The baseline is measured first, or nothing can be compared to it");
        int firstBaseline = indexOf(enforced, "conversations-for-event", SlotNames.SUPER);
        int thenOthers = indexOf(enforced, "conversations-for-event", BO);
        check("the baseline step comes before the callers it is a baseline for",
              firstBaseline >= 0 && thenOthers >= 0 && firstBaseline < thenOthers);
        check("and only the baseline slot is marked as one",
              enforced.stream().filter(ScenarioPlan.Step::baseline)
                      .allMatch(step -> SlotNames.SUPER.equals(step.caller())));

        section("A probe asked with NO session takes one step and no baseline");
        List<ScenarioPlan.Step> none = ScenarioPlan.of(Scenarios.NO_SESSION, Map.of(),
                                                       Map.of("cartUuid", "x"));
        check("one step per anonymous probe",
              none.size() == Scenarios.NO_SESSION.probes().size());
        check("asked as nobody", none.stream().allMatch(step -> step.caller() == null));
        check("which a report can still name", none.get(0).callerLabel().equals("no session"));
        check("and none of them is a baseline",
              none.stream().noneMatch(ScenarioPlan.Step::baseline));
        check("the cart probe is asked, because its uuid was supplied",
              none.stream().anyMatch(s -> s.probe().name().equals("cart-lookup-without-session")
                                          && !s.skipped()));
        check("and is skipped when it is not",
              ScenarioPlan.of(Scenarios.NO_SESSION, Map.of(), Map.of()).stream()
                  .anyMatch(s -> s.probe().name().equals("cart-lookup-without-session") && s.skipped()));

        section("Counting what a run would actually do");
        check("askable counts only the steps that ask",
              ScenarioPlan.askable(noEvent) < noEvent.size()
              && ScenarioPlan.askable(none) == none.size());
        check("structural counts a subset of the skips, never a step that was asked",
              ScenarioPlan.structural(enforced) > 0
              && ScenarioPlan.structural(enforced)
                 <= enforced.size() - ScenarioPlan.askable(enforced));
        check("and nothing is structural where no probe refuses an arm",
              ScenarioPlan.structural(none) == 0);
        check("an empty scenario plans nothing rather than throwing",
              ScenarioPlan.of(new Scenario("empty", "A summary long enough for the readability check.",
                  Scenario.Kind.RUN, List.of(), List.of(), null, null), ALL_SIGNED_IN, Map.of())
                  .isEmpty());

        System.out.println();
        System.out.println("ScenarioPlanCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static ScenarioPlan.Step find(List<ScenarioPlan.Step> steps, String probe, String caller) {
        for (ScenarioPlan.Step step : steps)
            if (step.probe().name().equals(probe) && java.util.Objects.equals(step.caller(), caller))
                return step;
        return null;
    }

    private static int indexOf(List<ScenarioPlan.Step> steps, String probe, String caller) {
        for (int i = 0; i < steps.size(); i++)
            if (steps.get(i).probe().name().equals(probe)
                && java.util.Objects.equals(steps.get(i).caller(), caller))
                return i;
        return -1;
    }

    private static boolean asked(List<ScenarioPlan.Step> steps, String probe, String caller) {
        ScenarioPlan.Step step = find(steps, probe, caller);
        return step != null && !step.skipped();
    }

    private static boolean skipped(List<ScenarioPlan.Step> steps, String probe, String caller) {
        ScenarioPlan.Step step = find(steps, probe, caller);
        return step != null && step.skipped();
    }

    private static String reasonFor(List<ScenarioPlan.Step> steps, String probe, String caller) {
        ScenarioPlan.Step step = find(steps, probe, caller);
        return step == null || step.skip() == null ? "" : step.skip();
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }
}
