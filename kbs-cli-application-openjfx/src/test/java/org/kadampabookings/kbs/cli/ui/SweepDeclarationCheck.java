package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.set;

/**
 * The Sweep panel's declaration block: the same two verdicts the terminal prints, in a list.
 *
 * <p>The answers are HANDED IN rather than measured. A run needs a server, a session and a quarter of an
 * hour; what is being checked is the reporting — that a given set of answers becomes the right findings,
 * that a half nobody swept says so instead of reading clean, and that a root the sweep never reached is
 * named rather than counted as shut. All three are statements about this code and none about a server.
 *
 * @author Claude Code
 */
public final class SweepDeclarationCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("SweepDeclarationCheck", SweepDeclarationCheck::checks);
    }

    /**
     * Two classes the bundled declaration says NO client may read, taken FROM the declaration rather
     * than written down here.
     *
     * <p>They used to be written down: Tag and Metrics. Both were deprecated classes, both were pruned
     * out of the domain model on 2026-12-05, both lost their declaration row in the same change, and
     * this check failed four assertions about a UI that had not changed at all. The `none` tier is the
     * most removal-prone tier in the file by construction -- it is the one whose members nothing reads
     * -- so a fixture naming a member of it is a fixture with an expiry date.
     *
     * <p>THREE are taken, not two: the last section needs a `none` root of its OWN, one the answers never
     * mention, so that it is neither answered nor refused. That was Driver until 2026-12-05, when its class
     * was marked deprecated in KBS2 and left the model -- which is this same lesson arriving a third time
     * inside one day.
     */
    private static final List<String> NONE_ROOTS = noneRoots();

    private static List<String> noneRoots() {
        VisibilityDeclaration declaration = VisibilityDeclaration.bundled();
        List<String> none = new ArrayList<>();
        for (String className : new java.util.TreeSet<>(declaration.declaredClasses()))
            if (declaration.entryFor(className).read() == VisibilityDeclaration.Audience.NONE)
                none.add(className);
        if (none.size() < 3)
            throw new IllegalStateException("the bundled declaration holds " + none.size() + " class(es)"
                + " declared `none`, and this check needs three. If the tier has genuinely emptied, the"
                + " sections below are about a situation that can no longer arise and they should go,"
                + " rather than be pointed at a different tier.");
        return List.of(none.get(0), none.get(1), none.get(2));
    }

    private static SweepCensus.Answer counted(long n) {
        return SweepCensus.Answer.counted(n, 1L);
    }

    private static SweepCensus.Answer refused() {
        return SweepCensus.Answer.unanswered("refused:client_read_denied", 1L);
    }

    @SuppressWarnings("unchecked")
    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        app.start(new Stage());

        section("Both halves swept: the findings, by name");
        String lines = judge(app, both());
        check("the signed-out violations are listed by name",
              lines.contains("Letter") && lines.contains("declared back-office"));
        check("a public root that was REFUSED gets its own heading, not 'closed'",
              lines.contains("Organization")
              && lines.contains("public pages reading them do not work"));
        check("a client reading a root it is outside is its own section",
              lines.contains("OUTSIDE the root's audience") && lines.contains(NONE_ROOTS.get(0)));
        check("ZERO IS STILL SERVED — " + NONE_ROOTS.get(0) + " answered 0 and is a finding",
              lines.contains(NONE_ROOTS.get(0) + " — declared none"));
        check("and the finding is per CALLER, so one root can appear once per slot that read it",
              lines.contains("which bo is outside") && lines.contains("which fo is outside"));
        check("a reviewed root is in neither list", !lines.contains("Person"));
        check("a clean section is SAID rather than omitted",
              lines.contains("0 class(es) in the model have NO ROW"));

        Label note = (Label) field(app, "sweepDeclaredNote");
        check("the note counts what was not a finding: " + note.getText(),
              note.getText().contains("declared public and answered")
              && note.getText().contains("refused one that may not"));
        check("and, with no arm on file, says that is why the wider tiers were not judged",
              note.getText().contains("NO ARM was recorded"));
        check("and repeats that zero is an answer",
              note.getText().contains("count of zero is still an answer"));

        section("The SAME answers with the arms confirmed: more is judged, and it says so");
        set(app, "sweptArms", Map.of("fo", org.kadampabookings.kbs.cli.readscope
                                              .VisibilityDeclaration.Arm.FRONT_OFFICE,
                                     "bo", org.kadampabookings.kbs.cli.readscope
                                              .VisibilityDeclaration.Arm.BACK_OFFICE));
        String armed = judge(app, both());
        // Letter is declared `bo` in the bundled declaration and `fo` read it. Armless that is not
        // judged at all; with the arm confirmed it is the finding the lattice makes it.
        check("a bo-declared root answered by a confirmed front office is now a finding: "
              + firstLineAbout(armed, "Letter"),
              armed.contains("Letter") && armed.contains("fo (fo)"));
        check("and the note no longer blames a missing arm",
              !((Label) field(app, "sweepDeclaredNote")).getText().contains("NO ARM was recorded"));
        check("while the none/server tier reads the same either way — it never needed an arm",
              armed.contains(NONE_ROOTS.get(0) + " — declared none"));
        set(app, "sweptArms", Map.of());

        section("A root in the judged tier that nothing asked is named, not counted as shut");
        // The third `none` root is declared `none` and the only signed-in answers here are for OTHER
        // roots, so it neither answered nor refused any client. It used to fall out of both tallies with
        // nothing naming it, which made a sweep's own gap read exactly like a control working.
        Map<String, SweepCensus.Answer> gap = both();
        gap.remove(SweepCensus.keyFor("sweep:" + NONE_ROOTS.get(2), "bo"));
        String withAGap = judge(app, gap);
        check("the root the sweep never asked about is named: "
              + firstLineAbout(withAGap, NONE_ROOTS.get(2)),
              withAGap.contains("neither answered nor refused")
              && withAGap.contains(NONE_ROOTS.get(2)));
        check("and it is NOT counted among the roots that refused every caller that asked",
              !((Label) field(app, "sweepDeclaredNote")).getText()
                  .contains("1 root(s) that no client may read refused"));

        section("A half nobody swept says so, rather than reading clean");
        Map<String, SweepCensus.Answer> signedInOnly = new LinkedHashMap<>();
        both().forEach((key, answer) -> {
            if (!key.contains("@nobody"))
                signedInOnly.put(key, answer);
        });
        String oneHalf = judge(app, signedInOnly);
        check("the signed-out half is reported as NOT JUDGED: " + firstLineAbout(oneHalf, "signed-out"),
              oneHalf.contains("the signed-out caller was not swept"));
        check("and the signed-out sections are not printed as zeroes",
              !oneHalf.contains("0 root(s) answered a caller with no session"));

        Map<String, SweepCensus.Answer> anonOnly = new LinkedHashMap<>();
        both().forEach((key, answer) -> {
            if (key.contains("@nobody"))
                anonOnly.put(key, answer);
        });
        String otherHalf = judge(app, anonOnly);
        check("and the other way round: " + firstLineAbout(otherHalf, "signed-in"),
              otherHalf.contains("no signed-in caller was swept"));
        check("so a signed-out-only run never claims the client tier is clean",
              !otherHalf.contains("0 root(s) that NO CLIENT may read"));
    }

    /** One run's answers: both halves, a violation and a control of each kind. */
    private static Map<String, SweepCensus.Answer> both() {
        Map<String, SweepCensus.Answer> answers = new LinkedHashMap<>();
        answers.put(SweepCensus.keyFor("sweep:Letter@nobody", "nobody"), counted(27281));
        answers.put(SweepCensus.keyFor("sweep:Event@nobody", "nobody"), counted(5210));
        answers.put(SweepCensus.keyFor("sweep:Organization@nobody", "nobody"), refused());
        answers.put(SweepCensus.keyFor("sweep:Person@nobody", "nobody"), refused());
        answers.put(SweepCensus.keyFor("sweep:" + NONE_ROOTS.get(0) + "@nobody", "nobody"), counted(0));
        answers.put(SweepCensus.keyFor("sweep:" + NONE_ROOTS.get(0), "bo"), counted(0));
        answers.put(SweepCensus.keyFor("sweep:" + NONE_ROOTS.get(0), "fo"), counted(0));
        answers.put(SweepCensus.keyFor("sweep:" + NONE_ROOTS.get(1), "bo"), counted(82746));
        answers.put(SweepCensus.keyFor("sweep:Letter", "fo"), counted(27281));
        answers.put(SweepCensus.keyFor("sweep:" + NONE_ROOTS.get(2), "bo"), refused());
        return answers;
    }

    /** Hands the panel these answers and returns every line it then shows. */
    @SuppressWarnings("unchecked")
    private static String judge(KbsCliUiApplication app, Map<String, SweepCensus.Answer> answers)
            throws Exception {
        Map<String, SweepCensus.Answer> swept =
            (Map<String, SweepCensus.Answer>) field(app, "sweptAnswers");
        swept.clear();
        swept.putAll(answers);
        set(app, "sweptEntities", java.util.Set.of("Letter", "Event", "Organization", "Person",
                                                   NONE_ROOTS.get(0), NONE_ROOTS.get(1),
                                                   NONE_ROOTS.get(2)));
        set(app, "sweptHost", "staging");
        java.lang.reflect.Method show = KbsCliUiApplication.class
            .getDeclaredMethod("showSweepDeclaration", boolean.class);
        show.setAccessible(true);
        show.invoke(app, false);
        ListView<?> declared = (ListView<?>) field(app, "sweepDeclared");
        List<String> lines = new ArrayList<>();
        declared.getItems().forEach(item -> lines.add(String.valueOf(item)));
        return String.join("\n", lines);
    }

    /** The first line mentioning a word, so a failure prints what the panel actually said. */
    private static String firstLineAbout(String lines, String word) {
        for (String line : lines.split("\n"))
            if (line.contains(word))
                return line.strip();
        return "(no line mentions " + word + ")";
    }
}
