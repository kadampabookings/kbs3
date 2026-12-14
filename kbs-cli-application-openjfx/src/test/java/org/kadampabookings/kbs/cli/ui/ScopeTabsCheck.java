package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * That the Scope view's two tabs are one view, and not two tools wearing a tab bar.
 *
 * <h3>The three things a tabbed panel gets wrong</h3>
 *
 * <p><b>The toggle.</b> The rail's one button closes the view it is pointing at, and it is given a
 * panel NAME: chooseTool closes only when that name is the one showing. A hard-coded "probes" would
 * switch a reader off the Write tab instead of closing, so the button would never close the thing it
 * was lit for. Asserted through the field the handler actually reads.
 *
 * <p><b>The restore.</b> The remembered panel name doubles as the remembered tab, which is what let
 * this change add nothing to the saved layout. If a saved "write" opened the Read tab, the operator's
 * last view would quietly be lost and nothing would say so.
 *
 * <p><b>The look.</b> The Read tab sends counts; the Write tab attempts REAL WRITES. They were
 * separate tools with separate icons and are now a few pixels apart. The write run's own confirmation
 * is still the gate — this asserts only that the two are not interchangeable at a glance, because a
 * check that stopped at "both tabs exist" would pass on the version of this that makes them identical.
 *
 * @author Claude Code
 */
public class ScopeTabsCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("ScopeTabsCheck", ScopeTabsCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Object held = WindowCheckSupport.field(app, "scopeTabs");
        check("the window built a Scope view", held instanceof TabPane);
        if (!(held instanceof TabPane tabs))
            return;
        check("with exactly two tabs — read and write, and nothing else: " + tabs.getTabs().size(),
              tabs.getTabs().size() == 2);
        Tab read = tabs.getTabs().get(0), write = tabs.getTabs().get(1);
        check("Read comes first, being the half that only counts: " + read.getText(),
              "Read".equals(read.getText()));
        check("and Write second: " + write.getText(), "Write".equals(write.getText()));

        section("Neither tab can be closed");
        // A closed tab is a view the operator cannot get back without finding the saved layout.
        check("the pane refuses closing altogether",
              tabs.getTabClosingPolicy() == TabPane.TabClosingPolicy.UNAVAILABLE);
        check("and neither tab offers it", !read.isClosable() && !write.isClosable());

        section("Each tab holds the panel it says it does");
        check("Read holds the probes panel",
              read.getContent() == WindowCheckSupport.field(app, "probesPanel"));
        check("Write holds the write panel",
              write.getContent() == WindowCheckSupport.field(app, "writePanel"));

        section("The remembered panel name IS the tab, which is why the layout gained no new key");
        check("the Read tab carries the name a layout saves for it: " + read.getUserData(),
              "probes".equals(read.getUserData()));
        check("and the Write tab its own: " + write.getUserData(),
              "write".equals(write.getUserData()));

        section("Each tab wears its own half, and the two are not the same shape");
        // The first attempt gave a flask to Write alone. The flask is this window's ANALYZE mark, so it
        // said nothing about writing, and a tab with no mark beside one with a mark is not a pair.
        check("the Read tab carries a mark", read.getGraphic() != null);
        check("the Write tab carries one too — a pair, not an odd one out", write.getGraphic() != null);
        if (read.getGraphic() == null || write.getGraphic() == null)
            return;
        java.util.List<String> readGlyph = WindowCheckSupport.svgOf(read.getGraphic());
        java.util.List<String> writeGlyph = WindowCheckSupport.svgOf(write.getGraphic());
        check("they are drawn from different paths, so the tabs cannot be told apart only by their text",
              !readGlyph.isEmpty() && !writeGlyph.isEmpty() && !readGlyph.equals(writeGlyph));
        // Named shapes, not merely different ones: "different" passes on two wrong glyphs.
        check("Read is the eye — the pupil it is drawn around",
              readGlyph.stream().anyMatch(d -> d.replace(" ", "").contains("a330116")));
        check("Write is the pen, whose line is the stroke it leaves",
              writeGlyph.stream().anyMatch(d -> d.replace(" ", "").contains("M1220h9")));
        check("and neither is the conical flask that used to sit there",
              WindowCheckSupport.svgOf(Icons.flask(14)).stream()
                  .noneMatch(f -> readGlyph.contains(f) || writeGlyph.contains(f)));

        section("Asking for either half gives the one view, with that half chosen");
        check("the write panel resolves to the tab pane",
              WindowCheckSupport.call(app, "panelFor", "write") == tabs);
        check("and chooses the Write tab",
              tabs.getSelectionModel().getSelectedItem() == write);
        check("the read panel resolves to the same pane",
              WindowCheckSupport.call(app, "panelFor", "probes") == tabs);
        check("and chooses the Read tab",
              tabs.getSelectionModel().getSelectedItem() == read);

        section("The rail's one button closes the tab that is open, not a fixed one");
        check("pointed at Read while Read is showing: " + WindowCheckSupport.field(app, "openScopeTab"),
              "probes".equals(WindowCheckSupport.field(app, "openScopeTab")));
        WindowCheckSupport.call(app, "panelFor", "write");
        check("and it follows the operator to Write: " + WindowCheckSupport.field(app, "openScopeTab"),
              "write".equals(WindowCheckSupport.field(app, "openScopeTab")));

        section("Choosing a tab by hand is a change of panel, and is remembered as one");
        // What the listener is for. Without it the title keeps saying Read scope over the write
        // shapes, and the next start reopens whichever half was last reached from the rail.
        tabs.getSelectionModel().select(read);
        check("selecting Read says so: " + WindowCheckSupport.field(app, "openPanel"),
              "probes".equals(WindowCheckSupport.field(app, "openPanel")));
        tabs.getSelectionModel().select(write);
        check("selecting Write says so: " + WindowCheckSupport.field(app, "openPanel"),
              "write".equals(WindowCheckSupport.field(app, "openPanel")));
        check("and the title follows, rather than naming the half nobody is looking at",
              "Write scope".equals(((javafx.scene.control.Label)
                  WindowCheckSupport.field(app, "panelTitle")).getText()));

        section("The title still names each half the way the rail used to");
        check("Read scope",
              "Read scope".equals(WindowCheckSupport.call(app, "titleOfPanel", "probes")));
        check("Write scope",
              "Write scope".equals(WindowCheckSupport.call(app, "titleOfPanel", "write")));
        check("and an unrecognised name from an older layout still opens something",
              WindowCheckSupport.call(app, "panelFor", "no-such-panel") != null);
    }
}
