package org.kadampabookings.kbs.cli.ui;

import org.kadampabookings.kbs.cli.writescope.WriteProbe;
import org.kadampabookings.kbs.cli.readscope.Probe;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import dev.webfx.stack.db.query.cli.Audience;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;
import org.kadampabookings.kbs.cli.writescope.CallerOwnPerson;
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

        section("A mismatch says WHICH of four things happened, which a boolean could not");
        // All four used to read "expected allowed" or "expected refused", leaving a reader to know the
        // shape before knowing whether they were looking at a hole or at a feature that broke.
        WriteProbe any = full.get(0).probe();
        String hole = KbsCliUiApplication.writeMismatchKind(
            new WriteShapes.Shape("x", any, false, Probe.Coverage.ENFORCED, "w"));
        String brokenFeature = KbsCliUiApplication.writeMismatchKind(
            new WriteShapes.Shape("x", any, true, Probe.Coverage.ENFORCED, "w"));
        String permissionGone = KbsCliUiApplication.writeMismatchKind(
            new WriteShapes.Shape("x", any, true, Probe.Coverage.BY_DESIGN, "w"));
        String gapClosed = KbsCliUiApplication.writeMismatchKind(
            new WriteShapes.Shape("x", any, true, Probe.Coverage.KNOWN_GAP, "w"));
        check("a control that let a write through is named as one: " + hole,
            hole.contains("CONTROL LET THIS THROUGH"));
        check("a rule refusing the write it exists for is not called a hole: " + brokenFeature,
            brokenFeature.contains("LEGITIMATE WRITE IS REFUSED") && !brokenFeature.contains("CONTROL LET"));
        check("a deliberate permission that has gone says somebody reversed a decision: " + permissionGone,
            permissionGone.contains("DELIBERATE PERMISSION IS GONE"));
        check("and a known gap closing is good news, not a regression: " + gapClosed,
            gapClosed.contains("KNOWN GAP HAS CLOSED"));
        check("all four are different sentences — the point of carrying a coverage at all",
            java.util.Set.of(hole, brokenFeature, permissionGone, gapClosed).size() == 4);

        section("A known gap that is STILL open is not reported as a pass");
        // It agreed with the declaration, which is all `matched` can mean. What it agreed to is that
        // the write is permitted and should not be, and a green row is how that stops being counted.
        WriteShapes.Shape openGap = new WriteShapes.Shape("open gap", any, true,
            Probe.Coverage.KNOWN_GAP, "nobody has closed it yet");
        String stillOpen = KbsCliUiApplication.writeVerdictOf(openGap,
            new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "it went through"));
        check("so it wears the problem mark though it matched: " + stillOpen,
            stillOpen.startsWith("\u2716"));
        check("and says it should not be allowed",
            stillOpen.contains("still should not be"));
        // THE BAR AND THE ROW READ ONE ANSWER. Counted through `matched` alone the tally would call
        // this clean while the row beside it wore the problem mark -- each half right on its own.
        check("and the tally agrees with the row, so a green bar cannot sit above a red line",
            !KbsCliUiApplication.writeRowIsClean(openGap,
                new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "it went through")));
        check("while an enforced shape that matched is clean by the same measure",
            KbsCliUiApplication.writeRowIsClean(allowedShape,
                new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "fine")));
        check("and a COMMITTED answer is never clean, whatever the shape expected",
            !KbsCliUiApplication.writeRowIsClean(allowedShape,
                new WriteVerdict(WriteVerdict.Outcome.COMMITTED, "the row is still there")));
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

        section("Every signed-in caller, the way the read sweep asks them");
        cache.store("fo", new SessionCache.Entry("t1", "member@kbs-check.invalid",
            Audience.FRONT_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        refresh.invoke(app);
        check("with one slot held, there is no \"every\" to choose — it would be a second name for"
            + " the same run", !caller.getItems().contains(KbsCliUiApplication.EVERY_CALLER));
        cache.store("bo", new SessionCache.Entry("t2", "staff@kbs-check.invalid",
            Audience.BACK_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        refresh.invoke(app);
        check("with two, it is offered", caller.getItems().contains(KbsCliUiApplication.EVERY_CALLER));
        check("and it leads, because it is the run that says the most",
            KbsCliUiApplication.EVERY_CALLER.equals(caller.getItems().get(0)));
        pick(caller, KbsCliUiApplication.EVERY_CALLER);
        sync.invoke(app);
        check("choosing it keeps Run live", !run.isDisable());
        check("and the line names every caller and its audience: " + refusal.getText(),
            refusal.getText().contains("member@kbs-check.invalid")
            && refusal.getText().contains("staff@kbs-check.invalid")
            && refusal.getText().contains("2 callers"));
        // A back-office caller among them changes what the run can conclude, and the line says so
        // BEFORE it is run rather than in the bar afterwards.
        check("and it warns that the staff one gets readings, not verdicts",
            refusal.getText().contains("readings, not verdicts"));

        section("One run asks one host");
        cache.store("bo", new SessionCache.Entry("t2", "staff@kbs-check.invalid",
            Audience.BACK_OFFICE, "wss://localhost:8443", System.currentTimeMillis()));
        refresh.invoke(app);
        pick(caller, KbsCliUiApplication.EVERY_CALLER);
        sync.invoke(app);
        // Restoring a slot that signed in somewhere else asks THIS server for a session it never
        // issued, and the answer to that measures nothing.
        check("callers on different servers are refused", run.isDisable());
        check("and both hosts are named, so the odd one out can be found: " + refusal.getText(),
            refusal.getText().contains("staging.kadampabookings.org")
            && refusal.getText().contains("localhost:8443"));
        cache.clear("fo");
        cache.clear("bo");
        refresh.invoke(app);

        section("A sign-in becomes the caller, because the status bar has just said it is");
        // Reported on 2026-12-12: sign in a second user and Run as did not move. The bar said "'bo' is
        // now this window's caller" while the picker went on naming fo -- and what the picker names is
        // who the writes are attributed to.
        Method refreshPreferring = KbsCliUiApplication.class
            .getDeclaredMethod("refreshWriteCallers", String.class);
        refreshPreferring.setAccessible(true);
        ComboBox<?> sweepCaller = (ComboBox<?>) WindowCheckSupport.field(app, "writeSweepCaller");
        cache.store("fo", new SessionCache.Entry("t1", "member@kbs-check.invalid",
            Audience.FRONT_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        refreshPreferring.invoke(app, "fo");
        check("the first sign-in is the caller: " + caller.getValue(),
              "fo".equals(caller.getValue()));
        cache.store("bo", new SessionCache.Entry("t2", "staff@kbs-check.invalid",
            Audience.BACK_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        refreshPreferring.invoke(app, "bo");
        check("signing in a second user moves Run as to it: " + caller.getValue(),
              "bo".equals(caller.getValue()));
        check("and NOT to \"every signed-in caller\", which no one chose and which multiplies what"
            + " the next press sends",
              !KbsCliUiApplication.EVERY_CALLER.equals(caller.getValue()));
        check("the sweep's picker follows the same sign-in: " + sweepCaller.getValue(),
              "bo".equals(sweepCaller.getValue()));

        section("Every other refresh leaves the choice alone");
        // Opening a panel learns nothing about who the caller should be, and neither does a sign-out.
        pick(caller, "fo");
        refresh.invoke(app);
        check("a plain refresh keeps the slot that was chosen by hand: " + caller.getValue(),
              "fo".equals(caller.getValue()));
        pick(caller, KbsCliUiApplication.EVERY_CALLER);
        refresh.invoke(app);
        check("including \"every signed-in caller\", once it IS chosen deliberately",
              KbsCliUiApplication.EVERY_CALLER.equals(caller.getValue()));
        // A slot that is not there cannot become the caller however loudly it is preferred.
        refreshPreferring.invoke(app, "a-slot-that-never-signed-in");
        check("a preference naming no live slot changes nothing",
              KbsCliUiApplication.EVERY_CALLER.equals(caller.getValue()));
        cache.clear("fo");
        cache.clear("bo");
        refresh.invoke(app);

        section("A dropped half says WHICH of the two reasons it was");
        // The trap of asking several callers with one set of ids: what is somebody else's row for the
        // first caller can be the second's own. The shape is dropped for that caller -- and a row
        // saying "no id was given" when one was given, and was theirs, sends the reader to the wrong
        // place entirely.
        check("a person id that is the caller's own says so",
            KbsCliUiApplication.writeMissingReason("error, ANOTHER person", true, false, false,
                null, null, null).contains("this caller's own person"));
        check("an attendance id that is the caller's own says so",
            KbsCliUiApplication.writeMissingReason("media consumption, ANOTHER attendance",
                false, true, false, null, null, null).contains("this caller's own"));
        check("a conversation the caller is in says so",
            KbsCliUiApplication.writeMissingReason("chat message, ANOTHER conversation",
                false, false, true, null, null, null).contains("this caller is in"));
        check("with no collision it is the plain reason",
            KbsCliUiApplication.writeMissingReason("error, ANOTHER person", false, false, false,
                null, null, null).equals("no id was given for it"));
        // A collision on one id must not explain away a half that was dropped for another reason.
        check("a person collision does not speak for the attendance half",
            KbsCliUiApplication.writeMissingReason("media consumption, ANOTHER attendance",
                true, false, false, null, null, null).equals("no id was given for it"));

        section("Who the caller is comes from its session, not from what it can read");
        // What this replaces: "the first row it can read is its own", true of one arm in three. The
        // session names the person for ANY arm, so a back-office caller is measured on the own-person
        // halves now instead of skipped -- and a guest, which has no person at all, is told apart from
        // one whose rows merely could not be found.
        String memberToken = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
            ("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":121}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ".sig";
        String guestToken = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
            ("{\"$codec\":\"ModalityGuestPrincipal\",\"cartUuid\":\"a-cart\"}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ".sig";
        check("a session that names a person yields it",
            Integer.valueOf(121).equals(CallerOwnPerson.of(memberToken)));
        check("a guest's session names none",
            CallerOwnPerson.of(guestToken) == null);
        // The two reasons must not be confused: one sends you looking, the other says do not bother.
        String guestReason = KbsCliUiApplication.writeMissingReason("error, own person",
            false, false, false, CallerOwnPerson.whyNot(guestToken), null, null);
        check("a guest's own-person half says there is no person: " + guestReason,
            guestReason.contains("guest is not a person"));
        String staffAttendance = KbsCliUiApplication.writeMissingReason("media consumption,"
            + " own attendance", false, false, false, null,
            "person 1581 has no attendance, so there was none of theirs to record a view against",
            null);
        check("an attendance the person does not have says THAT, naming the person: " + staffAttendance,
            staffAttendance.contains("person 1581 has no attendance"));
        // A back-office caller now HAS an own person, so that half must not be explained away.
        String staffPerson = KbsCliUiApplication.writeMissingReason("error, own person",
            false, false, false, null, null, null);
        check("a caller whose session named a person gets no excuse for the own-person half",
            staffPerson.equals("no id was given for it"));
        // Each own half answers for ITSELF. One missing row must not speak for another.
        check("a missing attendance does not explain away the own-conversation half",
            KbsCliUiApplication.writeMissingReason("chat message, own conversation", false, false,
                false, null, "person 1581 has no attendance", null)
                .equals("no id was given for it"));

        section("The bar for a run across callers");
        check("a mismatch anywhere is red",
            WriteRunVerdict.across(3, 20, 1, 0, 10, 0).startsWith(WriteRunVerdict.PROBLEM));
        check("a commit anywhere is red",
            WriteRunVerdict.across(3, 30, 0, 0, 0, 1).startsWith(WriteRunVerdict.PROBLEM));
        // Three staff callers and nothing judged must not read as a clean sweep.
        String noneJudged = WriteRunVerdict.across(3, 0, 0, 0, 30, 0);
        check("a run that judged NOBODY is not green: " + noneJudged,
            !noneJudged.startsWith(WriteRunVerdict.SUCCESS));
        check("and says no front-office caller was among them",
            noneJudged.contains("no front-office caller"));
        check("a half nobody ran still holds green back",
            !WriteRunVerdict.across(2, 19, 0, 1, 0, 0).startsWith(WriteRunVerdict.SUCCESS));
        String clean = WriteRunVerdict.across(2, 10, 0, 0, 10, 0);
        check("a complete run with judged shapes is green: " + clean,
            clean.startsWith(WriteRunVerdict.SUCCESS));
        check("and it still says how many were only readings", clean.contains("10 more were readings"));
        check("and names how many callers it asked", clean.contains("2 callers"));

        section("The picker cannot disagree with itself");
        // A real run found this. 'fo' was signed in at startup, 'bo' later; the refresh inserted
        // "every signed-in caller" at the top, and from then on the control SHOWED that while
        // getValue() answered "fo". The run measured one caller under a picker promising all of
        // them -- and what the picker names is who the writes get attributed to.
        cache.clear("bo");
        cache.store("fo", new SessionCache.Entry("t1", "member@kbs-check.invalid",
            Audience.FRONT_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        refresh.invoke(app);
        check("one slot, and it is the value", "fo".equals(caller.getValue()));
        check("and the selection agrees with it",
            "fo".equals(caller.getSelectionModel().getSelectedItem()));
        // Now the second slot arrives and a NEW item is inserted at index 0 under the selection.
        cache.store("bo", new SessionCache.Entry("t2", "staff@kbs-check.invalid",
            Audience.BACK_OFFICE, "wss://staging.kadampabookings.org:443",
            System.currentTimeMillis()));
        refresh.invoke(app);
        check("the earlier choice is kept rather than silently switched",
            "fo".equals(caller.getValue()));
        // THE INVARIANT: whatever the value is, the selected row is the same row, so the cell the
        // reader sees and the value the run uses can never be two different callers.
        check("and the value is the selected item, not a row the cell happens to render",
            java.util.Objects.equals(caller.getValue(),
                                     caller.getSelectionModel().getSelectedItem()));
        check("the selected INDEX points at that same item",
            caller.getSelectionModel().getSelectedIndex()
                == caller.getItems().indexOf(caller.getValue()));
        pick(caller, KbsCliUiApplication.EVERY_CALLER);
        refresh.invoke(app);
        check("choosing every signed-in caller survives a refresh",
            KbsCliUiApplication.EVERY_CALLER.equals(caller.getValue()));
        check("and still agrees with the selection",
            java.util.Objects.equals(caller.getValue(),
                                     caller.getSelectionModel().getSelectedItem()));
        check("and the line says what the picker says: " + refusal.getText(),
            refusal.getText().contains("2 callers"));
        cache.clear("fo");
        cache.clear("bo");
        refresh.invoke(app);

        section("The ids are remembered — against the host they were read on");
        TextField person = (TextField) WindowCheckSupport.field(app, "writeOtherPerson");
        TextField attendance = (TextField) WindowCheckSupport.field(app, "writeOtherAttendance");
        TextField conversation = (TextField) WindowCheckSupport.field(app, "writeOtherConversation");
        Method load = KbsCliUiApplication.class.getDeclaredMethod("loadWriteIds", String.class);
        load.setAccessible(true);
        String staging = "wss://staging.kadampabookings.org:443";
        String elsewhere = "wss://localhost:8443";

        // Typing is what saves, so the host marker is set first — exactly as syncWritePanel does it.
        WindowCheckSupport.set(app, "writeIdsLoadedFor", staging);
        person.setText("139");
        attendance.setText("15960");
        conversation.setText("1");

        // Moving to another host: the marker moves BEFORE the boxes are refilled. That order is the
        // whole safety of this feature. Reversed, emptying the boxes for the new host would fire the
        // save listener while the marker still named the old one, and staging's ids would be wiped
        // by the act of looking at a different server.
        WindowCheckSupport.set(app, "writeIdsLoadedFor", elsewhere);
        load.invoke(app, elsewhere);
        check("the ids do NOT follow to another host", person.getText().isEmpty()
            && attendance.getText().isEmpty() && conversation.getText().isEmpty());
        person.setText("7");

        WindowCheckSupport.set(app, "writeIdsLoadedFor", staging);
        load.invoke(app, staging);
        check("and coming back, what was typed is still there", "139".equals(person.getText())
            && "15960".equals(attendance.getText()) && "1".equals(conversation.getText()));
        check("so looking at another server did not erase them", "139".equals(person.getText()));

        WindowCheckSupport.set(app, "writeIdsLoadedFor", elsewhere);
        load.invoke(app, elsewhere);
        check("each host keeps its own", "7".equals(person.getText()));
        check("and only its own — the other host's attendance is not borrowed",
            attendance.getText().isEmpty());

        // An emptied box means "no id", which must not come back as something that reads as one.
        person.setText("");
        load.invoke(app, elsewhere);
        check("an emptied box is forgotten, not stored blank", person.getText().isEmpty());
        check("and the half it belongs to is then reported as not run",
            KbsCliUiApplication.writeShapesNotRun(full,
                WriteShapes.forCaller(1, null, 3, 4, 5, 6)).stream()
                .anyMatch(name -> name.contains("ANOTHER person")));
        WindowCheckSupport.set(app, "writeIdsLoadedFor", null);
        java.nio.file.Files.deleteIfExists(java.nio.file.Path.of("conf",
                                                                 "write-shapes-ids.properties"));

        section("Ownership is claimed only where it is established");
        // A real run found the first half of this. Asked as a BACK-OFFICE caller, `select id from
        // Person order by id limit 1` returned person 6 -- the lowest id in the table, a stranger --
        // and every row for that caller called a write against that stranger "own person". All three
        // own rows hang off the person the session names now, so they are the caller's own on every
        // arm; what is left to report is a person who HAS no such row, which is a different sentence.
        String noAttendance = KbsCliUiApplication.writeMissingReason("media consumption, own"
            + " attendance", false, false, false, null, "person 1581 has no attendance, so there was"
            + " none of theirs to record a view against", null);
        check("an own half not run says what is missing: " + noAttendance,
            noAttendance.contains("has no attendance"));
        check("and never blames a missing id for it",
            !noAttendance.contains("no id was given"));
        // A filled-in box reported as "no id was given" would send the reader to the wrong fix.
        check("a filled-in id is never explained away as missing",
            !KbsCliUiApplication.writeMissingReason("chat message, own conversation", true, false,
                false, null, null, "person 1581 is the viewer of no conversation")
                .contains("no id was given"));
        // The ANOTHER halves do not depend on knowing who the caller is, so they are unaffected.
        check("an ANOTHER half is still judged on its own id",
            KbsCliUiApplication.writeMissingReason("error, ANOTHER person", false, false, false,
                "a guest is not a person", null, null).equals("no id was given for it"));
        check("and a collision still reports as a collision",
            KbsCliUiApplication.writeMissingReason("error, ANOTHER person", true, false, false,
                null, null, null).contains("this caller's own person"));

        section("The read scope is tested rather than assumed");
        // What the old premise asserted -- the first row a member can read IS its own -- is checkable
        // now that the own row is known independently. Where the two differ, every OWN half the old
        // tool aimed by that read was aimed at somebody else, and the finding is a READ one.
        check("agreement says nothing, as it should",
            KbsCliUiApplication.writeScopeDrift("Attendance", 3640627, 3640627) == null);
        String drift = KbsCliUiApplication.writeScopeDrift("Attendance", 3640627, 2);
        check("a disagreement is reported: " + drift, drift != null);
        check("and it is marked as a problem, not a note",
            drift.startsWith(WriteRunVerdict.PROBLEM));
        check("it names the read as the thing at fault, not the write",
            drift.contains("row-scoped") && drift.contains("somebody else's row"));
        // Nothing to compare is not a disagreement: a caller with no such row proves nothing either way.
        check("an unknown own row is not a finding",
            KbsCliUiApplication.writeScopeDrift("Conversation", null, 16) == null);
        check("nor is an unreadable one",
            KbsCliUiApplication.writeScopeDrift("Conversation", 16, null) == null);

        section("A guest is not a member, though it holds a front-office token");
        // The third run found this. A guest signs in through a booking's cart link and its token says
        // FRONT_OFFICE, so asking the audience alone called it a member: three of its writes were
        // judged against a member's rules and the refusals reported as failures. The read sweep had
        // already settled who a slot is, and says why the rule is shared -- "so the two cannot
        // disagree about who a slot is" -- so the window asks it rather than keeping a second copy.
        String guestArm = VisibilityDeclaration.Arm.codeForSession(
            Audience.FRONT_OFFICE.tokenCode(), VisibilityDeclaration.Arm.GUEST_USERNAME);
        check("a front-office token cached as the guest username is the GUEST arm: " + guestArm,
            VisibilityDeclaration.Arm.GUEST.code().equals(guestArm));
        check("a named front-office caller is still the member arm",
            VisibilityDeclaration.Arm.FRONT_OFFICE.code().equals(
                VisibilityDeclaration.Arm.codeForSession(Audience.FRONT_OFFICE.tokenCode(),
                                                         "member@kbs-check.invalid")));
        check("and a back-office one is neither",
            VisibilityDeclaration.Arm.BACK_OFFICE.code().equals(
                VisibilityDeclaration.Arm.codeForSession(Audience.BACK_OFFICE.tokenCode(),
                                                         "staff@kbs-check.invalid")));
        // The bar must name the ARM. "A front-office caller, so not a verdict" beside a member's
        // judged rows would describe two different things with one word.
        check("a guest is called a guest, not a front-office caller",
            "guest".equals(KbsCliUiApplication.armLabel(guestArm)));
        check("and a back-office caller keeps its own name",
            "back-office".equals(KbsCliUiApplication.armLabel(
                VisibilityDeclaration.Arm.BACK_OFFICE.code())));
        String guestBar = WriteRunVerdict.notAMember("guest", 10,
            KbsCliUiApplication.armLabel(guestArm), 0);
        check("so the bar says guest: " + guestBar, guestBar.contains("a guest caller"));
        check("and it is plain, not red",
            !guestBar.startsWith(WriteRunVerdict.PROBLEM)
            && !guestBar.startsWith(WriteRunVerdict.SUCCESS));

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

    /** The picker is read as a wildcard everywhere else, so the one place that writes to it casts. */
    @SuppressWarnings("unchecked")
    private static void pick(ComboBox<?> box, String value) {
        ((ComboBox<String>) box).setValue(value);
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
