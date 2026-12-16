package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
import javafx.scene.control.ComboBox;
import javafx.stage.Stage;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * A session the window cannot ask as says so in its own row.
 *
 * <p>THE PICKER MARKS RATHER THAN HIDES, and this is the third thing it marks: "(expired)" and
 * "(terminal's)" were the first two, and a slot minted on another server is the same kind of row --
 * listed, visibly unusual, and not quietly removed. Bruno asked whether such a slot should instead be
 * hidden once the bus is connected (2026-12-16): hiding loses the one thing the list is also for,
 * which is seeing what is cached, so a staging session vanishing the moment production connects reads
 * as expired and invites a pointless second sign-in.
 *
 * <p>Without the mark, Slot.describe() is name and username and nothing else, so two slots on two
 * servers were indistinguishable and the only way to find out was to select one and read a window
 * title truncated at "open a second...".
 *
 * <p>PINS A RUNTIME BY REFLECTION, which no other check does. ClientRuntime.pinnedEndpoint() is
 * otherwise set only by connecting, and a check must not. The instance carries a null bus -- only its
 * endpoint is ever read here -- and the static is put back by hand rather than through
 * stopReusingConnections(), which would close that half-built runtime.
 *
 * @author Claude Code
 */
public final class PickerRowCheck {

    private static final String STAGING = "wss://staging.kadampabookings.org";
    private static final String PRODUCTION = "wss://kadampabookings.org";
    private static final String OTHER_PRODUCTION = "wss://kadampabookings.net";

    public static void main(String[] args) {
        WindowCheckSupport.run("PickerRowCheck", PickerRowCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);

        @SuppressWarnings("unchecked")
        ComboBox<Object> picker = (ComboBox<Object>) WindowCheckSupport.field(app, "slotPicker");
        check("the header has a session picker", picker != null);
        if (picker == null)
            return;

        Object onStaging = slot("super", STAGING);
        Object onProduction = slot("super-prod", PRODUCTION);

        section("Nothing is marked while the window is connected to nothing");
        // THE HEADER IS NOT THE TEST. It is typed into, and a row that changed its wording mid-keystroke
        // would be worse than one that says nothing -- and before a connection, a slot elsewhere is not
        // unusable at all: signing in to it is what the picker is for.
        check("no pin, and the staging row says only who it is: " + text(picker, onStaging),
              !text(picker, onStaging).contains("("));

        section("Connected to production, the staging session says which server it belongs to");
        pin(PRODUCTION);
        try {
            String staging = text(picker, onStaging);
            check("the staging row names staging: " + staging, staging.contains("(staging)"));
            check("and still says who it is", staging.startsWith("super"));
            // THE ROW THAT CAN BE ASKED AS CARRIES NOTHING, or the mark would be decoration rather than
            // a difference: it is the odd one out that has to be visible, not every row.
            String production = text(picker, onProduction);
            check("the production row, which this window CAN ask as, is unmarked: " + production,
                  !production.contains("("));
        } finally {
            unpin();
        }

        section("A different host in the same environment is not called by that environment's name");
        // "(PRODUCTION)" on a row while connected to another production host would be true of the slot
        // and useless about the difference, which is the host and not the environment.
        pin(OTHER_PRODUCTION);
        try {
            String production = text(picker, onProduction);
            check("it is marked, since this window cannot ask as it: " + production,
                  production.contains("("));
            check("but as another server, not as PRODUCTION: " + production,
                  production.contains("(another server)"));
        } finally {
            unpin();
        }

        section("The mark goes when the pin does");
        check("unpinned, the staging row is plain again: " + text(picker, onStaging),
              !text(picker, onStaging).contains("("));
        check("and the pin really was put back", ClientRuntime.pinnedEndpoint() == null);
    }

    /** What the row actually shows: the converter both the list cells and the collapsed control read. */
    private static String text(ComboBox<Object> picker, Object caller) {
        return picker.getConverter().toString(caller);
    }

    /** By shape rather than by signature, so the bus type stays out of this check's imports. */
    private static void pin(String server) throws Exception {
        Constructor<?> constructor = null;
        for (Constructor<?> candidate : ClientRuntime.class.getDeclaredConstructors())
            if (candidate.getParameterCount() == 3)
                constructor = candidate;
        if (constructor == null)
            throw new IllegalStateException("ClientRuntime no longer has the (endpoint, dataSourceId, bus)"
                                            + " constructor this check pins through.");
        constructor.setAccessible(true);
        pinnedField().set(null, constructor.newInstance(ServerEndpoint.parse(server), null, null));
    }

    private static void unpin() throws Exception {
        pinnedField().set(null, null);
    }

    private static Field pinnedField() throws Exception {
        Field pinned = ClientRuntime.class.getDeclaredField("pinned");
        pinned.setAccessible(true);
        return pinned;
    }

    /** A live slot on the given host, wrapped as the window's own private Caller record. */
    private static Object slot(String name, String host) throws Exception {
        SessionCache.Entry entry = new SessionCache.Entry("not-a-token", name + "@example.org",
                                                          Audience.BACK_OFFICE, host, System.currentTimeMillis());
        SessionCache.Identity identity = new SessionCache.Identity(entry.username(), Audience.BACK_OFFICE, host,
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
