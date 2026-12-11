package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.stack.orm.domainmodel.DomainClass;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The demonstration that a write here really does roll back, run before any sweep is allowed to write.
 *
 * <h3>Why this is shared rather than copied</h3>
 *
 * <p>It is the one thing standing between a write census and a database full of probe rows. The sweep
 * executes real statements and relies on a poisoned companion to abort the transaction; if that stops
 * working, every step commits. So the question is asked ONCE, for real, before the first step — and
 * the answer is the licence to continue.
 *
 * <p>The command line asked it and the window did not, because the window had no sweep. Giving the
 * window its own copy would have been two demonstrations of one property, and the next precedent
 * learnt the hard way would be written into whichever copy the person was looking at. Both callers now
 * run this code, which is also why the hard-won comments below sit here and not in a command.
 *
 * <p>What it cannot do is prove the rollback for a caller it never wrote as. See the CLI's
 * {@code --self-test-as}: the demonstration may be delegated to a caller entitled to some write, and a
 * run that delegates says so in its own output.
 *
 * @author Claude Code
 */
public final class RollbackProof {

    /** The two reads a demonstration needs, so this does not have to know what runs them. */
    public interface Reader {

        /** The lowest id of a table this caller can see, or null when there is nothing to aim at. */
        Integer firstId(String entity);

        /** One column of one row, as text, or null when it could not be read back. */
        String readBack(String entity, String column, int id);
    }

    /** One class tried, and what trying it concluded — for whoever wants to show the attempts. */
    public record Attempt(String entity, String column, int row,
                          WriteSweepRunner.SelfTestResult result) {
        @Override
        public String toString() {
            return entity + "." + column + " on row " + row + " — " + result.conclusion();
        }
    }

    private RollbackProof() {
    }

    /**
     * The first id of a table, memoised — including the ABSENCE of one.
     *
     * <p>A read this caller is refused and an empty table are the same answer here: nothing to aim at.
     * They are told apart in the report by the note, not by failing the run.
     */
    public static Integer rowIdOf(String entity, Reader reader, Map<String, Integer> cache) {
        if (cache.containsKey(entity))
            return cache.get(entity);
        Integer id = reader.firstId(entity);
        cache.put(entity, id);
        return id;
    }

    /**
     * Writes once, reads the row back, and says whether the write is still there.
     *
     * @param classes the classes the sweep will measure
     * @param allClasses the WHOLE model, which the preference order is resolved against
     * @param firstRow the id memo, filled as it goes and reusable by the sweep that follows
     * @param say told about each class tried, in order
     */
    public static WriteSweepRunner.SelfTestResult demonstrate(
            List<DomainClass> classes, List<DomainClass> allClasses, Reader reader,
            WriteSweepRunner runner, Map<String, Integer> firstRow, Consumer<Attempt> say) {
        WriteSweepRunner.SelfTestResult last = null;
        // Reference tables first, then everything else -- see WriteSweep.SELF_TEST_PREFERENCE for why
        // the one probe that is MEANT to execute should not land on a person if it does not have to.
        // Resolved against the WHOLE model, not against what the run was narrowed to. Resolving it
        // against the filtered list meant 'write-sweep --only Person' left the preference empty and the
        // self-test wrote into a person's row and printed that row's id -- the single thing the
        // preference exists to prevent, defeated by the one flag most likely to be used with it.
        List<DomainClass> order = new ArrayList<>();
        for (String preferred : WriteSweep.SELF_TEST_PREFERENCE) {
            DomainClass domainClass = classOf(allClasses, preferred);
            if (domainClass != null)
                order.add(domainClass);
        }
        classes.forEach(domainClass -> { if (!order.contains(domainClass)) order.add(domainClass); });
        for (DomainClass domainClass : order) {
            String column = WriteProbeFactory.updateColumn(domainClass);
            if (column == null)
                continue;
            Integer id = rowIdOf(domainClass.getName(), reader, firstRow);
            if (id == null)
                continue;
            WriteProbe probe = WriteProbeFactory.probeFor(domainClass, WriteProbe.Verb.UPDATE, id);
            if (probe == null)
                continue;
            int row = id;
            WriteSweepRunner.SelfTestResult result = runner.selfTest(probe,
                () -> reader.readBack(domainClass.getName(), column, row));
            if (say != null)
                say.accept(new Attempt(domainClass.getName(), column, row, result));
            // STOP ON A COMMITTED PROBE, BEFORE TRYING ANOTHER CLASS. A committed verdict is not
            // allowed(), so selfTest reports NOT_DEMONSTRATED -- which otherwise reads as "this caller
            // could not write that one, try the next". It is the opposite: the write LANDED. Carrying
            // on would have committed one real write per class, across the whole model, and said
            // COMMITTED only in the summary once they had all landed.
            if (result.verdict() != null && result.verdict().mustStop())
                return result;
            // A CLASS THIS CALLER CANNOT READ CANNOT HOST THE SELF-TEST -- it is not an answer about
            // rollback, so keep looking. Aborting here stopped the whole fo sweep dead: the front
            // office is refused on the eighteen classes tried before it, then Document.comment could
            // not be read, and a run that had measured nothing reported a read refusal as its result.
            // Only when NOTHING was written, though: selfTest reports NOT_READ with a verdict attached
            // when the probe ALREADY EXECUTED and the read-back failed, and then whether it rolled back
            // is genuinely unknown, which must stop the run rather than move on.
            if (result.conclusion() == WriteSweepRunner.SelfTest.NOT_READ && result.verdict() == null) {
                last = result;
                continue;
            }
            if (result.conclusion() != WriteSweepRunner.SelfTest.NOT_DEMONSTRATED)
                return result;   // it executed, or the read-back failed after it: this is the answer
            last = result;
        }
        return last != null ? last : new WriteSweepRunner.SelfTestResult(
            WriteSweepRunner.SelfTest.NOT_DEMONSTRATED, null,
            "No class offered a row this caller could both see and write, so rollback was never"
            + " demonstrated and the sweep will not run.");
    }

    /** The class of that name among those given, or null. */
    public static DomainClass classOf(List<DomainClass> classes, String name) {
        for (DomainClass domainClass : classes)
            if (domainClass.getName().equals(name))
                return domainClass;
        return null;
    }
}
