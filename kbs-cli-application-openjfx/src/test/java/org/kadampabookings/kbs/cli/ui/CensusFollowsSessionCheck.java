package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.SessionCache;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import java.lang.reflect.Constructor;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * Switching session in the header moves the Domain panel's "marks for" selector to the same caller —
 * whether or not a sweep has ever recorded one.
 *
 * <p>Drives the REAL application. The slots are built here rather than read from a session cache: the
 * runner's working directory has none, and a check must not sign in. Each slot is live (it has an entry)
 * because picking an expired one opens the sign-in dialog instead of switching. Its token is a dummy that
 * nothing ever presents.
 *
 * <p>The seeded staging census holds {@code bo}, {@code fo} and {@code super}, so {@code bo} and
 * {@code fo} are matches, and {@code nobody-swept} stands for a slot this census never saw.
 *
 * <p>UNSWEPT USED TO MEAN UNNAMEABLE, and the rule here was that such a slot left the selection where it
 * was. The reasoning was sound as far as it went — falling back to the visitor would have marked every
 * row "nothing recorded", which reads as a host nobody has swept — but it answered the wrong question.
 * On a host nobody HAD swept there was no third option: the list held the visitor alone, so a signed-in
 * back-office caller was marked by the anonymous tier and 57 of 109 classes drew red on production.
 * {@link ProvedArmCheck} is that bug; the rule here is now that the caller is named either way.
 *
 * @author Claude Code
 */
public final class CensusFollowsSessionCheck {

    private static final String HOST = "wss://staging.kadampabookings.org";

    public static void main(String[] args) {
        WindowCheckSupport.run("CensusFollowsSessionCheck", CensusFollowsSessionCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);

        @SuppressWarnings("unchecked")
        ComboBox<String> census = (ComboBox<String>) WindowCheckSupport.callerCombo(stage.getScene().getRoot());
        @SuppressWarnings("unchecked")
        ComboBox<Object> picker = (ComboBox<Object>) WindowCheckSupport.field(app, "slotPicker");
        check("the Domain panel has a caller selector", census != null);
        check("the header has a session picker", picker != null);
        if (census == null || picker == null)
            return;
        @SuppressWarnings("unchecked")
        ComboBox<String> serverBox = (ComboBox<String>) WindowCheckSupport.serverCombo(stage.getScene().getRoot(), census);
        serverBox.setValue(HOST);
        check("the seeded census offers bo and fo: " + census.getItems(),
              census.getItems().contains("bo") && census.getItems().contains("fo"));

        Object anonymous = WindowCheckSupport.staticField(KbsCliUiApplication.class, "ANONYMOUS");
        Object bo = slot("bo", Audience.BACK_OFFICE);
        Object fo = slot("fo", Audience.FRONT_OFFICE);
        Object unswept = slot("nobody-swept", Audience.BACK_OFFICE);
        picker.getItems().setAll(anonymous, bo, fo, unswept);

        section("Switching session moves the marks to that caller");
        picker.setValue(bo);
        check("switching to bo shows bo's marks: " + census.getValue(), "bo".equals(census.getValue()));
        picker.setValue(fo);
        check("switching to fo shows fo's marks: " + census.getValue(), "fo".equals(census.getValue()));
        picker.setValue(anonymous);
        check("switching to anonymous shows the visitor's marks: " + census.getValue(),
              KbsCliUiApplication.VISITOR_ITEM.equals(census.getValue()));

        section("A slot the census never swept as is named all the same");
        picker.setValue(fo);
        picker.setValue(unswept);
        check("the unswept slot joins the list: " + census.getItems(),
              census.getItems().contains("nobody-swept"));
        check("and the marks are for it, not for the caller before it: " + census.getValue(),
              "nobody-swept".equals(census.getValue()));
        // WHAT THE OLD RULE WAS PROTECTING, and it is still protected: the census column goes blank for
        // a caller nothing recorded, which must not read as a host nobody swept. It is the legend that
        // says which it is, so the only thing that would be wrong here is going quiet.
        Label legend = (Label) WindowCheckSupport.field(app, "censusLegend");
        check("the legend still names whom the marks are for: " + legend.getText(),
              legend.getText().contains("nobody-swept"));

        section("Re-listing the same session is not a switch");
        picker.setValue(bo);
        census.setValue("super"); // as if picked by hand
        Object boAgain = slot("bo", Audience.BACK_OFFICE); // what refreshSlots puts back as the list drops down
        picker.getItems().setAll(anonymous, boAgain, fo, unswept);
        picker.setValue(boAgain);
        check("a hand-picked 'super' survives the list re-reading bo: " + census.getValue(),
              "super".equals(census.getValue()));

        section("Nor does re-listing move the SERVER the operator typed");
        // THE SAME FAULT AS THE SECTION ABOVE, one control along, and it cost more. refreshSlots runs
        // every time the picker drops down, and it used to point the header at the selected slot's
        // server unconditionally -- so an operator who aimed the header at production and then opened
        // the picker to choose "Sign in..." had that undone before they could choose anything, and
        // the sign-in dialog named staging. A production password typed into a dialog that says
        // staging is a production password sent to staging. Reported by Bruno, 2026-12-16.
        String elsewhere = "wss://kadampabookings.org:443";
        serverBox.setValue(elsewhere);
        WindowCheckSupport.call(app, "pointHeaderAtCaller", false, bo);
        check("the header the operator typed survives the picker being opened: " + serverBox.getValue(),
              elsewhere.equals(serverBox.getValue()));
        // AND IT STILL FOLLOWS A REAL SWITCH, which is what the line is for: the startup restore puts
        // a session back, and the header has to name the server that session belongs to.
        WindowCheckSupport.call(app, "pointHeaderAtCaller", true, bo);
        check("but a genuine switch still points it at that session's own server: " + serverBox.getValue(),
              HOST.equals(serverBox.getValue()));
        // Anonymous has no server of its own, so it never moves the header either way.
        serverBox.setValue(elsewhere);
        WindowCheckSupport.call(app, "pointHeaderAtCaller", true, anonymous);
        check("and the visitor, who has no server, leaves it alone: " + serverBox.getValue(),
              elsewhere.equals(serverBox.getValue()));
    }

    /** A live slot on the seeded host, wrapped as the window's own private Caller record. */
    private static Object slot(String name, Audience audience) throws Exception {
        SessionCache.Entry entry = new SessionCache.Entry("not-a-token", name + "@example.org", audience, HOST,
                                                          System.currentTimeMillis());
        SessionCache.Identity identity = new SessionCache.Identity(entry.username(), audience, HOST,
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
