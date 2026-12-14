package org.kadampabookings.kbs.cli.writescope;

import org.kadampabookings.kbs.cli.readscope.Probe.Coverage;

import java.util.List;

/**
 * That every write shape says what KIND of expectation it carries, and that the kinds are the right
 * ones.
 *
 * <h3>What this is really guarding</h3>
 *
 * <p>Not the enum — that a field exists is the compiler's business. What is asserted here is the
 * RULING: which of these ten writes is a control and which is a deliberate permission. The eleventh
 * shape somebody adds will take a coverage because the record demands one, and will take the wrong one
 * as easily as the right one, because {@code ENFORCED} is what the eight above it say and copying the
 * line above is how shapes get written. So the two by-design shapes are named here. Adding a shape
 * that needs no session, and not saying so, fails this check rather than passing quietly as a control
 * that happens never to refuse anybody.
 *
 * <p>The refusals are asserted too. A record that declares a rule and never enforces it is a comment
 * with extra syntax, and the KNOWN_GAP rule in particular exists for a value nothing currently uses —
 * which is exactly the kind of guard that is written, never run, and wrong when it finally matters.
 *
 * @author Claude Code
 */
public class WriteShapeCoverageCheck {

    private static int pass, fail;

    /** The only writes here that a caller with NO session may make. Everything else is a control. */
    private static final List<String> BY_DESIGN =
        List.of("error, no person at all", "push subscription, no person");

    public static void main(String[] args) {
        List<WriteShapes.Shape> shapes = WriteShapes.forCaller(121, 139, 226, 227, 31, 32);
        check("the shapes were built — otherwise every assertion below is vacuous", !shapes.isEmpty());
        if (shapes.isEmpty()) {
            report();
            return;
        }

        section("Every shape carries a position");
        for (WriteShapes.Shape shape : shapes)
            check("'" + shape.name() + "' is " + shape.coverage().label(), shape.coverage() != null);

        section("And it is the right one");
        for (WriteShapes.Shape shape : shapes) {
            boolean deliberate = BY_DESIGN.contains(shape.name());
            check("'" + shape.name() + "' is " + (deliberate ? "by design — it needs no session"
                                                             : "an ownership control"),
                  shape.coverage() == (deliberate ? Coverage.BY_DESIGN : Coverage.ENFORCED));
        }
        check("and a by-design shape is one that EXPECTS to be allowed — a deliberate refusal would"
              + " be a control, not a permission",
              shapes.stream().filter(s -> s.coverage() == Coverage.BY_DESIGN)
                    .allMatch(WriteShapes.Shape::expectAllowed));

        section("Both halves of an ownership pair are the same kind of thing");
        // A rule that refuses the legitimate write is as much a finding as one that allows the
        // illegitimate one. Splitting a pair across two coverages would say otherwise.
        for (WriteShapes.Shape shape : shapes) {
            if (!shape.name().contains("ANOTHER"))
                continue;
            String ownHalf = shape.name().replace("ANOTHER ", "own ");
            WriteShapes.Shape own = shapes.stream()
                .filter(s -> s.name().equals(ownHalf)).findFirst().orElse(null);
            check("'" + shape.name() + "' and its own half agree about what they are",
                  own != null && own.coverage() == shape.coverage());
        }

        section("The record refuses a declaration that contradicts itself");
        WriteProbe borrowed = shapes.get(0).probe();
        rejects("a shape with no coverage at all",
                () -> new WriteShapes.Shape("no coverage", borrowed, true, null, "why"));
        rejects("a shape marked UNREVIEWED, which belongs to what a sweep generated",
                () -> new WriteShapes.Shape("unreviewed", borrowed, true, Coverage.UNREVIEWED, "why"));
        rejects("a KNOWN GAP that expects to be refused, which is not a gap",
                () -> new WriteShapes.Shape("shut gap", borrowed, false, Coverage.KNOWN_GAP, "why"));
        check("while a known gap that expects to be ALLOWED is exactly what the value is for",
              new WriteShapes.Shape("open gap", borrowed, true, Coverage.KNOWN_GAP, "why")
                  .coverage() == Coverage.KNOWN_GAP);

        report();
    }

    private static void rejects(String what, Runnable build) {
        try {
            build.run();
            check(what + " is refused", false);
        } catch (IllegalArgumentException expected) {
            check(what + " is refused: " + expected.getMessage(), true);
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
        System.out.println("\nWriteShapeCoverageCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
