package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The demonstration that licenses a write sweep, asked without a server.
 *
 * <h3>Why this is worth checking offline</h3>
 *
 * <p>Everything this guards happens against a real database, which is exactly why the guard itself
 * should not. Two of its three behaviours can be settled with no server at all, and they are the two
 * that would be noticed last if they broke:
 *
 * <p><b>It refuses by default.</b> A caller that can see no row anywhere demonstrates nothing, and the
 * sweep must not run. The failure mode is silent — a proof that returned "fine" on an empty answer
 * would license every step that follows.
 *
 * <p><b>It tries reference tables first.</b> The one probe that is MEANT to execute should not land on
 * a person if it does not have to. That order was already defeated once by {@code --only Person},
 * which emptied the preference and wrote into a person's row; the fix resolves the order against the
 * whole model, and nothing asserted it until now.
 *
 * @author Claude Code
 */
public class RollbackProofCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(
            java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        DomainModel model = new one.modality.base.shared.services.domainmodel
            .ModalityDomainModelProvider().loadDomainModel(
                org.kadampabookings.kbs.cli.config.KbsDataSource.ID).result();
        check("the domain model loaded — without it every assertion below is vacuous", model != null);
        if (model == null) {
            report();
            return;
        }
        List<DomainClass> classes = WriteProbeFactory.classesOf(model);
        check("and it offers classes to sweep: " + classes.size(), !classes.isEmpty());

        section("A caller that can see nothing demonstrates nothing");
        Asked asked = new Asked(null);
        // The sender is never reached: with no row to aim at, no probe is ever built. That is the
        // point — a proof that needed a server to say "no" could not say it here at all.
        WriteSweepRunner runner = new WriteSweepRunner((a, b, c, d) -> {
            throw new IllegalStateException("no probe should have been sent");
        });
        WriteSweepRunner.SelfTestResult result = RollbackProof.demonstrate(
            classes, classes, asked, runner, new LinkedHashMap<>(), null);
        check("the sweep is NOT licensed", !result.sweepMayRun());
        check("the conclusion says nothing was demonstrated: " + result.conclusion(),
              result.conclusion() == WriteSweepRunner.SelfTest.NOT_DEMONSTRATED);
        check("and it says why, in words that name the sweep's refusal to run: " + result.detail(),
              result.detail() != null && result.detail().contains("will not run"));

        section("The one probe meant to execute lands on a reference table if it can");
        List<String> wanted = new ArrayList<>();
        for (String preferred : WriteSweep.SELF_TEST_PREFERENCE)
            if (RollbackProof.classOf(classes, preferred) != null)
                wanted.add(preferred);
        check("the model has some of the preferred classes: " + wanted, !wanted.isEmpty());
        List<String> head = asked.order.subList(0, Math.min(wanted.size(), asked.order.size()));
        check("and they were asked FIRST, before anything else in the model: " + head,
              head.equals(wanted));
        check("a person is not among them",
              wanted.stream().noneMatch(name -> name.equals("Person")));

        section("An id nobody has is remembered as absent, not asked for again");
        // Absence is an answer. Re-asking it would be one refused read per step, and on a 307-step
        // plan that is 307 reads to learn the same thing.
        Asked counted = new Asked(null);
        Map<String, Integer> memo = new LinkedHashMap<>();
        RollbackProof.rowIdOf("Person", counted, memo);
        RollbackProof.rowIdOf("Person", counted, memo);
        RollbackProof.rowIdOf("Person", counted, memo);
        check("asked once for three lookups: " + counted.order.size(), counted.order.size() == 1);
        check("and the memo holds the absence itself, not an empty map",
              memo.containsKey("Person") && memo.get("Person") == null);

        report();
    }

    /** A reader that answers every table the same way and remembers the order it was asked. */
    private record Asked(Integer answer, List<String> order) implements RollbackProof.Reader {
        Asked(Integer answer) {
            this(answer, new ArrayList<>());
        }

        @Override
        public Integer firstId(String entity) {
            order.add(entity);
            return answer;
        }

        @Override
        public String readBack(String entity, String column, int id) {
            return null;
        }
    }

    private static void section(String title) {
        System.out.println("\n" + title);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void report() {
        System.out.println("\nRollbackProofCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
