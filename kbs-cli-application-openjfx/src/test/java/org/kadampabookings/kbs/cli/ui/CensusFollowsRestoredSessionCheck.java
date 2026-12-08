package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.SessionCache;
import javafx.scene.control.ComboBox;
import javafx.stage.Stage;

import java.nio.file.Path;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * On a restart, the session the window restores is the one "marks for" shows, when the census has it.
 *
 * <p>The startup case on its own, because it is the one the switch-driven check cannot reach: the picker
 * restores the last session BEFORE the Domain panel is built and before the census for its host is read,
 * so a match applied once is spent against an empty census. That is what happened the first time.
 *
 * <p>The session is written into the runner's temporary {@code conf} with a dummy token (nothing presents
 * it; no check connects) and removed again at the end, so the checks after this one start with no
 * session, as they expect.
 *
 * @author Claude Code
 */
public final class CensusFollowsRestoredSessionCheck {

    private static final String HOST = "wss://staging.kadampabookings.org";

    public static void main(String[] args) {
        WindowCheckSupport.run("CensusFollowsRestoredSessionCheck", CensusFollowsRestoredSessionCheck::checks);
    }

    private static void checks() throws Exception {
        SessionCache cache = new SessionCache(Path.of("conf"));
        cache.store("bo", new SessionCache.Entry("not-a-token", "bo@example.org", Audience.BACK_OFFICE, HOST,
                                                 System.currentTimeMillis()));
        cache.makeCurrent("bo");
        try {
            KbsCliUiApplication app = new KbsCliUiApplication();
            Stage stage = new Stage();
            app.start(stage);

            section("The restored session's marks are the ones shown");
            @SuppressWarnings("unchecked")
            ComboBox<String> census = (ComboBox<String>) WindowCheckSupport.callerCombo(stage.getScene().getRoot());
            check("the Domain panel has a caller selector", census != null);
            if (census == null)
                return;
            check("the window came up as bo: " + WindowCheckSupport.field(app, "selectedSlot"),
                  "bo".equals(WindowCheckSupport.field(app, "selectedSlot")));
            check("the census for its host holds bo: " + census.getItems(), census.getItems().contains("bo"));
            check("and 'marks for' shows bo, not the visitor: " + census.getValue(), "bo".equals(census.getValue()));
        } finally {
            cache.clear("bo");
        }
    }
}
