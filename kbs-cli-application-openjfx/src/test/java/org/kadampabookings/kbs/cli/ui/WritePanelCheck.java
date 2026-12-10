package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import dev.webfx.stack.db.query.cli.Audience;
import org.kadampabookings.kbs.cli.writescope.WriteShapes;
import org.kadampabookings.kbs.cli.writescope.WriteVerdict;
import dev.webfx.stack.db.query.cli.SessionCache;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * The write panel, opened for real.
 *
 * <p>The property worth a check is not how the panel looks: it is that the button which SENDS REAL
 * STATEMENTS cannot be pressed until the window knows who it would run as and where. The command line
 * refuses that by making the operator name a slot and type {@code --confirm-writes}; a panel has a
 * button sitting under the pointer, and the only thing standing in its way is this wiring.
 *
 * <p>The checks run in a working directory with no {@code conf}, so no slot holds a session — which is
 * exactly the state a first-time reader opens the panel in, and the one where a live Run button would
 * be worst.
 *
 * @author Claude Code
 */
public final class WritePanelCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("WritePanelCheck", WritePanelCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Method build = KbsCliUiApplication.class.getDeclaredMethod("buildWritePanel");
        build.setAccessible(true);
        javafx.scene.Node panel = (javafx.scene.Node) build.invoke(app);

        section("The panel opens, and is a panel of the window like the others");
        check("it builds", panel != null);
        Method titleOf = KbsCliUiApplication.class.getDeclaredMethod("titleOfPanel", String.class);
        titleOf.setAccessible(true);
        check("the tool is titled Write scope", "Write scope".equals(titleOf.invoke(app, "write")));
        check("and the sweep's title is untouched beside it",
            "Sweep".equals(titleOf.invoke(app, "sweep")));

        section("With no session held, the button that writes CANNOT be pressed");
        Button run = (Button) WindowCheckSupport.field(app, "writeRunShapes");
        Label refusal = (Label) WindowCheckSupport.field(app, "writeRefusal");
        ComboBox<?> caller = (ComboBox<?>) WindowCheckSupport.field(app, "writeCaller");
        check("no caller is offered, because no slot holds one", caller.getItems().isEmpty());
        check("Run is disabled", run.isDisable());
        // Silence here would read as "nothing to do". The reader must be told what is missing.
        check("and the panel says why rather than going quiet: " + refusal.getText(),
            refusal.getText() != null && !refusal.getText().isBlank());
        check("naming what to do about it",
            refusal.getText().contains("Choose the caller") || refusal.getText().contains("Sign in"));
        check("the button says it will ask before it sends",
            run.getText().endsWith("…"));

        section("A typed id that is not a number is ABSENT, not zero and not a guess");
        Method idIn = KbsCliUiApplication.class.getDeclaredMethod("writeIdIn", TextField.class);
        idIn.setAccessible(true);
        TextField box = new TextField();
        check("an empty box is absent", idIn.invoke(null, box) == null);
        box.setText("  ");
        check("whitespace is absent", idIn.invoke(null, box) == null);
        box.setText(" 28528 ");
        check("a number is read, spaces and all",
            Integer.valueOf(28528).equals(idIn.invoke(null, box)));
        // The run then reports that half as NOT RUN, which is the honest answer. What must never
        // happen is a typo becoming an id: every id here is somebody's row.
        box.setText("28k28");
        check("a typo is absent, never a number near it", idIn.invoke(null, box) == null);
        box.setText("-1");
        check("a negative is still read as typed, not swallowed",
            Integer.valueOf(-1).equals(idIn.invoke(null, box)));

        section("The panel tells the reader what a blank id costs");
        Label note = noteOf(panel);
        check("the note is there", note != null);
        check("and says a left-out half is reported as not run, not as a pass",
            note.getText().contains("not run") && note.getText().contains("not as a pass"));
        check("and says the ids are typed because they cannot be discovered",
            note.getText().contains("never guessed"));
        check("and says the companion is what makes this safe",
            note.getText().contains("CANNOT succeed"));

        section("The caller list is re-read, not decided once at startup");
        // The bug this pins: the list was built in buildWritePanel and never again, so signing in as
        // 'fo' with the panel already open left it offering nothing. The sweep panel carries listeners
        // for the same reason, and its comment says why -- a panel that keeps what it worked out when
        // the window opened is a panel that is wrong for the rest of the run.
        java.nio.file.Path conf = java.nio.file.Path.of("conf");
        SessionCache cache = new SessionCache(conf);
        cache.store("fo", new SessionCache.Entry("token-for-the-check", "someone@kbs-check.invalid",
            Audience.FRONT_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        Method refresh = KbsCliUiApplication.class.getDeclaredMethod("refreshWriteCallers");
        refresh.setAccessible(true);
        refresh.invoke(app);
        check("a slot that appeared AFTER the panel was built is offered",
            caller.getItems().contains("fo"));
        check("and it is chosen, so Run is not left waiting on a pick that has one option",
            "fo".equals(caller.getValue()));
        check("Run is live now that a caller is held", !run.isDisable());
        check("and the line says who and where rather than why not: " + refusal.getText(),
            refusal.getText().contains("someone@kbs-check.invalid")
            && refusal.getText().contains("staging.kadampabookings.org"));
        cache.clear("fo");
        refresh.invoke(app);
        check("a slot that signed out stops being offered", !caller.getItems().contains("fo"));
        check("and Run goes back to disabled", run.isDisable());


        section("One run at a time, because they sign in on the same connection");
        // The window's own mutex. Two threads calling CallerSession.restore on one connection is the
        // identity leak its comments name -- and a WRITE answered as the other run's caller is worse
        // than a count, because what it leaves behind is attributed to this caller.
        cache.store("fo", new SessionCache.Entry("token-for-the-check", "someone@kbs-check.invalid",
            Audience.FRONT_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        refresh.invoke(app);
        check("with a caller held and nothing else running, Run is live", !run.isDisable());
        Method sync = KbsCliUiApplication.class.getDeclaredMethod("syncWritePanel");
        sync.setAccessible(true);
        WindowCheckSupport.set(app, "sweepRunning", true);
        sync.invoke(app);
        check("a sweep in flight takes Run away", run.isDisable());
        check("and the panel says why, naming the shared connection: " + refusal.getText(),
            refusal.getText().contains("same connection"));
        WindowCheckSupport.set(app, "sweepRunning", false);
        WindowCheckSupport.set(app, "scenarioRunning", true);
        sync.invoke(app);
        check("a scenario in flight takes it away too", run.isDisable());
        WindowCheckSupport.set(app, "scenarioRunning", false);
        sync.invoke(app);
        check("and it comes back when the connection is free again", !run.isDisable());
        cache.clear("fo");
        refresh.invoke(app);

        section("A half nobody ran is counted, and the bar is kept out of green");
        // The bug a real run found. With the three id fields empty the panel built six shapes, ran
        // six, and reported six of six -- green, and the sentence read "others refused" when no
        // "other" shape had been sent. The baseline had been computed from the SAME missing ids, so
        // the four halves nobody ran were invisible to the arithmetic that was meant to catch them.
        List<WriteShapes.Shape> full = WriteShapes.forCaller(1, 2, 3, 4, 5, 6);
        List<WriteShapes.Shape> ownOnly = WriteShapes.forCaller(1, null, 3, null, 5, null);
        List<String> missing = KbsCliUiApplication.writeShapesNotRun(full, ownOnly);
        check("the run with no other ids leaves halves uncovered: " + missing.size(),
            !missing.isEmpty());
        check("and they are named, so the list says which: " + missing,
            missing.stream().allMatch(name -> name != null && !name.isBlank()));
        check("every named one really is absent from what ran",
            ownOnly.stream().noneMatch(shape -> missing.contains(shape.name())));
        // The whole point: this count is what the verdict reads.
        String said = WriteRunVerdict.shapes("someone", ownOnly.size(), 0, missing.size(), 0);
        check("so the bar is NOT green: " + said, !said.startsWith(WriteRunVerdict.SUCCESS));
        check("and it does not claim the others were refused",
            !said.contains("others refused"));
        check("a run that covered everything leaves nothing out",
            KbsCliUiApplication.writeShapesNotRun(full, full).isEmpty());
        check("and only then is the bar green",
            WriteRunVerdict.shapes("someone", full.size(), 0, 0, 0)
                .startsWith(WriteRunVerdict.SUCCESS));

        section("The row's own verdict, which is what the cell colours itself from");
        WriteShapes.Shape allowedShape = full.stream().filter(WriteShapes.Shape::expectAllowed)
            .findFirst().orElseThrow();
        WriteShapes.Shape refusedShape = full.stream().filter(shape -> !shape.expectAllowed())
            .findFirst().orElseThrow();
        String asDesigned = KbsCliUiApplication.writeVerdictOf(allowedShape,
            new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "fine"));
        check("a shape that did what the rule says is green: " + asDesigned,
            asDesigned.startsWith("\u2713"));
        check("and it carries the reason, so the row explains itself",
            asDesigned.contains(allowedShape.why()));
        String wrongWay = KbsCliUiApplication.writeVerdictOf(refusedShape,
            new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "it went through"));
        check("a shape the rule should have refused is a problem: " + wrongWay,
            wrongWay.startsWith("\u2716"));
        check("and it says which way round it was expected",
            wrongWay.contains("expected refused"));
        // ALLOWED_BUT_BROKEN still means AUTHORIZED. The probe's own statement failed afterwards,
        // which says nothing about the rule -- reading it as a refusal would invent a finding.
        String broken = KbsCliUiApplication.writeVerdictOf(allowedShape,
            new WriteVerdict(WriteVerdict.Outcome.ALLOWED_BUT_BROKEN, "22P02"));
        check("authorized-then-broken is still as designed for a shape that expects allowed: " + broken,
            broken.startsWith("\u2713"));
        // The one that must never read as a pass, whatever the shape expected.
        String landed = KbsCliUiApplication.writeVerdictOf(allowedShape,
            new WriteVerdict(WriteVerdict.Outcome.COMMITTED, "the batch succeeded"));
        check("a write that COMMITTED is a problem even where the shape expected allowed: " + landed,
            landed.startsWith("\u2716"));
        check("and it says the row is still there", landed.contains("still there"));
        String never = KbsCliUiApplication.writeVerdictOf(allowedShape, null);
        check("a shape that was never sent is UNJUDGED, not green: " + never,
            !never.startsWith("\u2713") && !never.startsWith("\u2716"));
        check("and says the rule was never asked", never.contains("never asked"));
        check("the verdict column is found by name, so reordering cannot lie",
            KbsCliUiApplication.WRITE_VERDICT_COLUMN
                == List.of(KbsCliUiApplication.WRITE_COLUMNS).indexOf("against the rule"));
        check("and the columns name what a reader needs: the shape, who asked, and the answer",
            List.of(KbsCliUiApplication.WRITE_COLUMNS).containsAll(
                List.of("shape", "caller", "answer")));

        section("Asked as a caller these shapes were not written about, an answer is a READING");
        // A real run found this. Ten member shapes asked as a back-office caller reported FOUR
        // failures -- three of them the back office doing exactly what it exists to do, writing in
        // somebody else's name. The fields sweep settled the same question for columns: a rule that is
        // correct both ways for this caller gets a reading, never a verdict.
        WriteVerdict wentThrough = new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "it went through");
        String asStaff = KbsCliUiApplication.writeVerdictOf(refusedShape, wentThrough, false);
        check("a shape the MEMBER rule would refuse is not a failure for a staff caller: " + asStaff,
            !asStaff.startsWith("\u2716"));
        check("nor is it a pass", !asStaff.startsWith("\u2713"));
        check("and it says why it is neither", asStaff.contains("declares what a MEMBER may write"));
        check("while still reporting what actually happened", asStaff.contains("allowed"));
        // The exception: a commit is a commit whoever ran it.
        String staffCommitted = KbsCliUiApplication.writeVerdictOf(refusedShape,
            new WriteVerdict(WriteVerdict.Outcome.COMMITTED, "the batch succeeded"), false);
        check("but a COMMITTED write is still a problem for any caller: " + staffCommitted,
            staffCommitted.startsWith("\u2716"));
        check("the same shape IS judged for a member caller",
            KbsCliUiApplication.writeVerdictOf(refusedShape, wentThrough, true).startsWith("\u2716"));

        section("And the bar for such a run is neither green nor red");
        String reading = WriteRunVerdict.notAMember("someone@example.invalid", 10, "back-office", 0);
        check("it is plain: " + reading,
            !reading.startsWith(WriteRunVerdict.SUCCESS) && !reading.startsWith(WriteRunVerdict.PROBLEM));
        check("it says none of the answers is a verdict", reading.contains("none of these answers"));
        check("it names the audience that was asked", reading.contains("back-office"));
        check("and says what to do to have them judged", reading.contains("front-office slot"));
        check("a commit still turns it red",
            WriteRunVerdict.notAMember("someone@example.invalid", 10, "back-office", 1)
                .startsWith(WriteRunVerdict.PROBLEM));

        section("Dark mode: a muted label keeps the LIGHT theme's grey unless the pass reaches it");
        // Measured at 1.42:1 on the dark background, per restyleChrome's own comment. The miss has
        // happened twice now -- the sweep's findings list, then this panel -- so the check is generic:
        // it asks EVERY label the window holds, not the two this panel added.
        boolean wasDark = Theme.DARK.get();
        Theme.DARK.set(false);
        String lightMuted = Theme.muted();
        Method build2 = KbsCliUiApplication.class.getDeclaredMethod("buildWritePanel");
        build2.setAccessible(true);
        build2.invoke(app);                       // built while LIGHT, as a dark startup does
        Theme.DARK.set(true);
        Method restyle = KbsCliUiApplication.class.getDeclaredMethod("restyleMutedLabels");
        restyle.setAccessible(true);
        try {
            restyle.invoke(app);
            List<String> stale = new ArrayList<>();
            for (java.lang.reflect.Field f : KbsCliUiApplication.class.getDeclaredFields()) {
                if (!Label.class.isAssignableFrom(f.getType()))
                    continue;
                f.setAccessible(true);
                Object value = f.get(app);
                if (value instanceof Label label && label.getStyle() != null
                    && label.getStyle().contains(lightMuted))
                    stale.add(f.getName());
            }
            check("no label is left in the other theme's grey after the pass: " + stale, stale.isEmpty());
        } finally {
            Theme.DARK.set(wasDark);
        }
    }

    /** The longest label in the panel: its explanation. */
    private static Label noteOf(javafx.scene.Node panel) {
        Label longest = null;
        for (javafx.scene.Node node : ((javafx.scene.Parent) panel).getChildrenUnmodifiable())
            if (node instanceof Label label
                && (longest == null || label.getText().length() > longest.getText().length()))
                longest = label;
        return longest;
    }
}
