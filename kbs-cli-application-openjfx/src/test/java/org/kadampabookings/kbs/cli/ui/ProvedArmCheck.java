package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.SessionCache;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import org.kadampabookings.kbs.cli.readscope.SweepCensus;
import org.kadampabookings.kbs.cli.readscope.VisibilityDeclaration;

import java.lang.reflect.Constructor;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * On a host nobody has swept, the Domain panel marks for the caller this window is signed in as, at the
 * arm that window's own session proves.
 *
 * <h3>The production window that painted half the model red</h3>
 *
 * <p>Reported by Bruno, 2026-12-17: signed in as a back-office super administrator on production, 57 of
 * 109 classes drew the refused mark, while the same build on staging drew four. The marks were right
 * about the caller they were for and the caller was wrong. The selector's items were built from the
 * census alone, production had never been swept, so the only name in the list was the visitor — and a
 * visitor reads the 39 {@code public} roots and nothing else. The editor in the same window, which asks
 * the session picker rather than the selector, coloured none of them: the two controls disagreeing is
 * what the bug looked like from outside.
 *
 * <p>So the fix has two halves and this checks both. The signed-in caller is always among the items,
 * swept or not; and where nothing was recorded for them, the arm comes from the token this window is
 * holding, because {@code Arm.codeForSession} is the same rule a sweep applies to the same token. An arm
 * is what lets anything above {@code none}/{@code server} be judged, so without the second half the
 * panel would name the right caller and then decline to say anything about them.
 *
 * <p>The seeded census covers only staging, so pointing the header at production is this run's "a host
 * nobody has swept". The slots are built here rather than signed in for, as in the check next door.
 *
 * @author Claude Code
 */
public final class ProvedArmCheck {

    private static final String PRODUCTION = "wss://kadampabookings.org:443";
    private static final String STAGING = "wss://staging.kadampabookings.org";

    public static void main(String[] args) {
        WindowCheckSupport.run("ProvedArmCheck", ProvedArmCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);

        @SuppressWarnings("unchecked")
        ComboBox<String> census = (ComboBox<String>) WindowCheckSupport.callerCombo(stage.getScene().getRoot());
        @SuppressWarnings("unchecked")
        ComboBox<Object> picker = (ComboBox<Object>) WindowCheckSupport.field(app, "slotPicker");
        Label legend = (Label) WindowCheckSupport.field(app, "censusLegend");
        check("the Domain panel has a caller selector", census != null);
        check("the header has a session picker", picker != null);
        check("and the panel has its legend", legend != null);
        if (census == null || picker == null || legend == null)
            return;

        Object anonymous = WindowCheckSupport.staticField(KbsCliUiApplication.class, "ANONYMOUS");
        Object superProd = slot("super-prod", Audience.BACK_OFFICE, PRODUCTION);
        // `fo` ON THE SWEPT HOST, because it is the one caller the seeded census holds answers for and no
        // arm: the pair below can then show exactly where the fallback starts and stops.
        Object foOnStaging = slot("fo", Audience.FRONT_OFFICE, STAGING);
        picker.getItems().setAll(anonymous, superProd, foOnStaging);

        section("A host nobody has swept still knows who the window is");
        picker.setValue(superProd);
        check("the selector offers the signed-in caller: " + census.getItems(),
              census.getItems().contains("super-prod"));
        check("and shows them rather than the visitor: " + census.getValue(),
              "super-prod".equals(census.getValue()));

        section("The arm comes from the session, so the marks are that caller's real tier");
        check("the arm is read off this window's own token: " + WindowCheckSupport.call(app, "provedArm", "super-prod"),
              VisibilityDeclaration.Arm.BACK_OFFICE == WindowCheckSupport.call(app, "provedArm", "super-prod"));
        check("and it is what an unmeasured pair is judged by",
              VisibilityDeclaration.Arm.BACK_OFFICE
              == WindowCheckSupport.call(app, "censusArmFor", "super-prod", null));
        check("a back-office root is open to them: AllocationRule",
              VisibilityMark.Access.OPEN == accessOf(app, "AllocationRule", "super-prod"));
        check("so is one declared for a guest: Attendance",
              VisibilityMark.Access.OPEN == accessOf(app, "Attendance", "super-prod"));
        // THE FOUR THAT ARE RED FOR ANYBODY. `server` is above every arm, so this is the one mark the
        // bug and the fix agree on -- and the reason the fix is not simply "stop painting red".
        check("but a server-only root is shut to them too: Channel",
              VisibilityMark.Access.SHUT == accessOf(app, "Channel", "super-prod"));

        section("Which is the whole difference from the visitor the panel used to show");
        check("AllocationRule was shut to a caller with no session",
              VisibilityMark.Access.SHUT == accessOf(app, "AllocationRule", null));
        check("and Attendance with it", VisibilityMark.Access.SHUT == accessOf(app, "Attendance", null));

        section("The legend says the caller, the arm, and where the arm came from");
        String said = legend.getText();
        check("it names the caller and the arm: " + said, said.contains("super-prod (bo)"));
        check("it says the arm was proved by this window's session, not by a sweep",
              said.contains("this window's own session") && said.contains("rather than by a sweep"));
        check("and that nothing here has been swept to compare it with",
              said.contains("nothing has been swept here"));
        check("so it no longer claims only none and server are decided",
              !said.contains("only `none` and `server`"));

        section("Three conditions, each of them load-bearing");
        check("the visitor has no arm to prove", WindowCheckSupport.call(app, "provedArm", (Object) null) == null);
        check("no other slot's token is in hand: a caller this window is not signed in as",
              WindowCheckSupport.call(app, "provedArm", "somebody-else") == null);
        // A SLOT SIGNED IN TO ONE SERVER PROVES NOTHING ABOUT ANOTHER. The header is pointed elsewhere
        // while the session stays where it is, which is exactly what typing a host does.
        @SuppressWarnings("unchecked")
        ComboBox<String> serverBox = (ComboBox<String>) WindowCheckSupport.serverCombo(stage.getScene().getRoot(), census);
        serverBox.setValue(STAGING);
        check("and a session on another host proves nothing about this one",
              WindowCheckSupport.call(app, "provedArm", "super-prod") == null);
        serverBox.setValue(PRODUCTION);
        check("back on its own host it proves it again",
              VisibilityDeclaration.Arm.BACK_OFFICE == WindowCheckSupport.call(app, "provedArm", "super-prod"));

        section("A measurement is never re-judged by a token taken afterwards");
        // THE LINE THE FALLBACK MUST NOT CROSS. An answer the recorded arm may not judge was taken by a
        // caller on some other arm, and what this window holds now says nothing about who asked then --
        // SweepCensus.armApplies is the rule and this only fills in where there is no answer at all.
        SweepCensus.Answer measured = SweepCensus.Answer.counted(5210, 1796381608490L);
        check("this window's own token does not judge a measurement it was not there for",
              WindowCheckSupport.call(app, "censusArmFor", "super-prod", measured) == null);

        section("And on a host that HAS been swept, the recorded arm keeps its job");
        picker.setValue(foOnStaging);
        check("the recorded arm judges what it was recorded beside: bo",
              VisibilityDeclaration.Arm.BACK_OFFICE
              == WindowCheckSupport.call(app, "censusArmFor", "bo", measured));
        // THE PAIR THAT SHOWS THE LINE. `fo` was swept with no arm recorded, so what it measured stays
        // unjudged -- that is the census's own rule and this change does not touch it. What was NOT
        // measured is a different question, and the session answers that one.
        check("a caller the census recorded no arm for stays unjudged where it measured something",
              WindowCheckSupport.call(app, "censusArmFor", "fo", measured) == null);
        check("but a root nothing measured is now judged by the arm this session proves",
              VisibilityDeclaration.Arm.FRONT_OFFICE
              == WindowCheckSupport.call(app, "censusArmFor", "fo", null));
        // `super` was proved a back office AFTER its Event count was taken, which is the one case the
        // census stamps exist for. The fallback must leave it exactly where it was: unjudged.
        check("and an answer older than the arm beside it stays unjudged",
              WindowCheckSupport.call(app, "censusArmFor", "super", measured) == null);
    }

    /** What the panel would draw for one class as one caller. */
    private static VisibilityMark.Access accessOf(KbsCliUiApplication app, String className, String caller)
            throws Exception {
        VisibilityMark.Mark mark = (VisibilityMark.Mark) WindowCheckSupport.call(app, "classMarkFor",
                                                                                 className, caller);
        return mark == null ? null : mark.access();
    }

    /** A live slot on one host, wrapped as the window's own private Caller record. */
    private static Object slot(String name, Audience audience, String host) throws Exception {
        SessionCache.Entry entry = new SessionCache.Entry("not-a-token", name + "@example.org", audience, host,
                                                          System.currentTimeMillis());
        SessionCache.Identity identity = new SessionCache.Identity(entry.username(), audience, host,
                                                                   entry.storedAtMillis());
        SessionCache.Slot slot = new SessionCache.Slot(name, false, entry, identity);
        Class<?> callerClass = Class.forName(KbsCliUiApplication.class.getName() + "$Caller");
        Class<?> kindClass = Class.forName(KbsCliUiApplication.class.getName() + "$Kind");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object kindSlot = Enum.valueOf((Class) kindClass, "SLOT");
        Constructor<?> constructor = callerClass.getDeclaredConstructor(String.class, SessionCache.Slot.class,
                                                                        boolean.class, kindClass);
        constructor.setAccessible(true);
        return constructor.newInstance(name, slot, false, kindSlot);
    }
}
