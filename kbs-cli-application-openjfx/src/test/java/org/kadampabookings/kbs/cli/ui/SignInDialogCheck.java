package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.ServerEndpoint;
import org.kadampabookings.kbs.cli.config.ServerEnvironment;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.Region;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * Every paragraph in the sign-in dialog is readable to its last word.
 *
 * <h3>What was wrong, and why it is worth a check rather than four edits</h3>
 *
 * <p>A JavaFX {@link Label} does not wrap. Four of this dialog's paragraphs were therefore one line
 * each, cut at the dialog's edge with an ellipsis, and the cut landed in the middle of the sentence
 * that mattered: the browser tab ended at "including an account with a second factor, which no
 * password in this window could re…", which is the sentence telling somebody they are on the wrong
 * tab. Two of the four are WARNINGS — a second factor cannot be answered on the password tab, and
 * the guest tab is the one path in this tool that causes a write to a database — and a warning that
 * ends in "…" has been read by nobody.
 *
 * <p>So the assertions are not "these four labels wrap". They are <b>every</b> label in this dialog
 * carrying a sentence wraps, found by walking the scene graph, so the next paragraph somebody adds
 * with a plain {@code new Label} fails here instead of being quietly clipped on screen. The walk goes
 * through the tabs' content and the guest box too, which are not descendants of the root until they
 * are selected — the three places a paragraph can hide.
 *
 * <p>And then it MEASURES, because every value can be right over text nobody can read: the dialog is
 * shown, laid out, and asked what it actually drew. That is the assertion the progress bar taught —
 * twenty-three green checks over a bar at height zero — and it earned its place again here. Wrapping
 * the password tab's warning made it two lines, and the tab pane had reserved one: a {@link Label} that
 * wraps answers {@code prefHeight(-1)} with its SINGLE-LINE height, which is the first thing any
 * container asks, so the content region cut the second line in half. Twenty-eight assertions were green
 * over it and a screenshot was not.
 *
 * @author Claude Code
 */
public final class SignInDialogCheck {

    /** The paragraph from the user's screenshot, cut at "re…" before this change. */
    private static final String BROWSER_PARAGRAPH =
        "Nothing is typed here. Open the link, enter the code, and approve it as the person whose"
        + " session you want — including an account whose second factor is a passkey, which no password"
        + " in this window can reach.";

    /**
     * No longer a warning that it cannot be done: the password tab answers a code since 2026-12-15, so the
     * paragraph says where the code is asked for and what is still beyond it. Pinned by its words for the
     * same reason as the other three -- a paragraph quietly dropped must fail here, not merely count lower.
     */
    private static final String SECOND_FACTOR_PARAGRAPH =
        "An account that answers with an authenticator code is asked for one here, on this same"
        + " connection — the held login belongs to this attempt and no other. A passkey still needs the"
        + " browser tab: no Java client can produce an assertion for one.";

    /**
     * The browser tab's read-only notice, which is the loudest thing on that tab on purpose: it is the
     * route a super administrator is pushed towards, and the one whose session cannot write.
     */
    private static final String READ_ONLY_NOTICE =
        "READ-ONLY. A session approved here can never write. The server registers a device-approved"
        + " principal as restricted, and every write — client DML, documents, a credential change — is"
        + " refused at the last point before SQL. To sign in as somebody who can write, use the Password"
        + " tab.";

    private static final String WRITE_WARNING =
        "ALONE IN THIS TOOL, THIS CAN WRITE: the server mints and attaches a booking-access link when"
        + " the cart has none. Staging, not production. The address it belongs to is never shown or"
        + " logged.";

    private static final String GUEST_PARAGRAPH =
        "The identity a booking's cart link buys: neither a signed-in person nor nobody. The read"
        + " rules govern \"a caller who is nobody\", and a guest is not that, so what one may read is"
        + " a question nothing else here can ask.";

    /**
     * Longer than this and a label is a sentence, not a field name.
     *
     * <p>The dialog's longest field name is "Cart uuid (from the booking's link)" at 34 characters, and
     * its shortest paragraph is 157. Sixty sits in a gap four times as wide as the threshold needs to
     * be, so this does not have to be re-tuned when somebody labels a field.
     */
    private static final int A_SENTENCE = 60;

    public static void main(String[] args) {
        WindowCheckSupport.run("SignInDialogCheck", SignInDialogCheck::checks);
    }

    /** Every Label under one node, for an assertion about a single tab rather than the whole dialog. */
    private static List<Label> labelsUnder(javafx.scene.Node node) {
        List<Label> found = new ArrayList<>();
        collect(node, found);
        return found;
    }

    private static void checks() throws Exception {
        Stage owner = new Stage();
        owner.setScene(new javafx.scene.Scene(new javafx.scene.layout.StackPane(), 100, 100));
        owner.show();
        SignInDialog dialog = new SignInDialog(owner, new ServerEndpoint("kbs-staging.kadampa.net", 443, true),
                                               token -> { }, url -> { });
        Stage stage = (Stage) field(dialog, "stage");
        dialog.show();
        Parent root = stage.getScene().getRoot();

        section("The dialog wears the colour of the server it is about to hand a credential to");
        // THE SAME THREE CHANNELS AS THE PAD -- colour, the frame's THICKNESS, and the word -- because
        // this is where the credential for that server is typed, which is a worse moment to be wrong
        // about which server than the moment of running a statement.
        //
        // THIS DIALOG IS ON PRODUCTION, and that is not a slip in the fixture: kbs-staging.kadampa.net
        // is not the host ServerEnvironment recognises as staging, and everything it does not
        // recognise it calls production on purpose. The fixture demonstrates the fail-safe rather than
        // working around it.
        Label word = (Label) root.lookup("#server-word");
        javafx.scene.layout.VBox band = (javafx.scene.layout.VBox) root.lookup("#server-band");
        check("the dialog names the kind of server, in words", word != null
              && word.getText().equals(ServerEnvironment.PRODUCTION.label()));
        check("an unrecognised host is called production, not guessed at",
              ServerEnvironment.of("kbs-staging.kadampa.net") == ServerEnvironment.PRODUCTION);
        check("and the band is painted in the production colour", band != null
              && band.getStyle().contains(Theme.serverFrame(ServerEnvironment.PRODUCTION)));

        // WHAT THE DIALOG ACTUALLY DRAWS, measured. The first version painted the word in the FRAME
        // colour on a 12% wash -- and the wash is that same colour, so the word was 2.36:1 against
        // the surface it stood on, which is what Bruno saw. The frame colour is tuned to be seen AS
        // a frame against a panel; as text it fails bold at this size in two of six combinations.
        javafx.scene.layout.VBox panel = (javafx.scene.layout.VBox) band.getChildren().get(0);
        check("the word is a chip, not coloured text",
              word.getStyle().contains("-fx-background-color: "
                                       + Theme.serverFill(ServerEnvironment.PRODUCTION))
              && word.getStyle().contains("-fx-text-fill: " + Theme.serverFillInk()));
        check("and that pair reads, at " + String.format("%.2f", ServerMarkCheck.contrast(
                  Theme.serverFillInk(), Theme.serverFill(ServerEnvironment.PRODUCTION))) + ":1",
              ServerMarkCheck.contrast(Theme.serverFillInk(),
                                       Theme.serverFill(ServerEnvironment.PRODUCTION)) >= 4.5);
        // AND NOTHING STANDS ON THE BAND. The wash is 12%: painted straight onto the band it let the
        // band's colour through and the whole header came out solid green. An opaque layer under it
        // is what keeps every ink in this box on the surface it was measured against.
        check("the panel paints an opaque surface beneath the wash",
              panel.getStyle().contains("-fx-background-color: -fx-background,"));
        for (boolean darkNow : new boolean[]{false, true}) {
            Theme.DARK.set(darkNow);
            String surface = darkNow ? "#3c3f41" : "#f4f4f4";   // the themes' own panel colours
            double onWash = ServerMarkCheck.contrast(Theme.mutedOnServerPanel(),
                ServerMarkCheck.over(Theme.serverFrame(ServerEnvironment.PRODUCTION), surface, 0.12));
            check((darkNow ? "dark" : "light") + ": the URL reads on the washed panel, at "
                  + String.format("%.2f", onWash) + ":1", onWash >= 4.5);
        }
        Theme.DARK.set(false);

        // A SECOND DIALOG, on the host that IS staging, because one colour on its own proves nothing:
        // what matters is that the two differ, and differ by thickness as well as hue.
        SignInDialog safe = new SignInDialog(owner,
            new ServerEndpoint("staging.kadampabookings.org", 443, true), token -> { }, url -> { });
        Parent safeRoot = ((Stage) field(safe, "stage")).getScene().getRoot();
        Label safeWord = (Label) safeRoot.lookup("#server-word");
        javafx.scene.layout.VBox safeBand = (javafx.scene.layout.VBox) safeRoot.lookup("#server-band");
        check("staging says staging", safeWord != null
              && safeWord.getText().equals(ServerEnvironment.STAGING.label()));
        check("in a different colour from production",
              safeBand != null && safeBand.getStyle().contains(Theme.serverFrame(ServerEnvironment.STAGING))
              && !Theme.serverFrame(ServerEnvironment.STAGING)
                      .equals(Theme.serverFrame(ServerEnvironment.PRODUCTION)));
        // THE CHANNEL THAT SURVIVES COLOUR BLINDNESS, which is the whole reason it exists: red and
        // green is the worst available axis for a safety distinction to rest on alone.
        check("and production draws the thicker frame of the two",
              band.getPadding().getTop() > safeBand.getPadding().getTop());

        section("Password is the first tab, and so the one the dialog opens on");
        // THE ORDER IS A DECISION, not an accident of how the constructor reads. Password went first on
        // 2026-12-16 because it is the tab actually used -- accounts with no second factor, and staging.
        // It had been second on purpose, for a reason that still holds (a PasswordField's String cannot
        // be wiped), so this is a trade and not a correction, and a trade nobody recorded is one that
        // quietly reverts. Nothing asserted the order before this.
        TabPane methods = tabsOf(root);   // the house helper, which throws rather than return null
        check("the dialog offers exactly the two credential methods", methods.getTabs().size() == 2);
        check("Password is first, where the hand goes",
              methods.getTabs().get(0).getText().equals("Password"));
        check("and the browser approval is second, not gone",
              methods.getTabs().get(1).getText().equals("Approve in a browser"));
        // THE CONSEQUENCE, stated as its own check because it is the part that is easy to miss: first
        // means selected, so this window now opens on the method that can write.
        // BY NAME, NOT BY INDEX. Written as getTabs().get(0) this passed whichever tab was first --
        // JavaFX selects the first one either way -- so it asserted nothing at all. The reverted-order
        // probe is what showed it up, by staying green while the order it was meant to pin went back.
        check("so the dialog opens on Password",
              "Password".equals(methods.getSelectionModel().getSelectedItem().getText()));
        // AND THE CAUTION DID NOT MOVE WITH IT. Position cannot say "this one cannot write"; the tab
        // says so itself, and that sentence is the only thing carrying it now.
        // FOUND BY NAME for the same reason, and a better one: this caution must hold whatever the order
        // is, so an assertion that moves when the tabs move is testing the wrong thing.
        javafx.scene.control.Tab approvalTab = methods.getTabs().stream()
            .filter(tab -> "Approve in a browser".equals(tab.getText())).findFirst().orElse(null);
        check("the browser tab still says in words that its session can never write",
              approvalTab != null && labelsUnder(approvalTab.getContent()).stream()
                  .anyMatch(l -> l.getText() != null && l.getText().contains("never write")));

        section("The rule, over every paragraph the dialog can show");
        // Not "the four I fixed": the walk is the point. A fifth paragraph added next year is covered
        // by this without anybody adding an assertion for it.
        List<Label> all = new ArrayList<>();
        collect(root, all);
        ComboBox<?> audience = (ComboBox<?>) field(dialog, "audience");
        selectLast(audience);                       // swaps the guest box into the method area
        collect(root, all);
        selectFirst(audience);
        check("the walk reached all three places a paragraph hides — the common box, both tabs and the"
              + " guest box: " + all.size() + " labels", all.size() >= 12);

        List<Label> sentences = new ArrayList<>();
        for (Label label : all)
            if (text(label).length() > A_SENTENCE)
                sentences.add(label);
        // FIVE since 2026-12-15, when the browser tab gained its read-only notice. The number is pinned
        // rather than derived so that a paragraph ADDED without being named below fails here — the named
        // checks catch one that is dropped, and this catches one that arrives unwatched.
        check("it found every paragraph: " + sentences.size() + " of them", sentences.size() == 5);
        for (Label sentence : sentences) {
            check("wraps: " + head(sentence), sentence.isWrapText());
            // The other half, and not belt and braces: a VBox short of room shrinks its children
            // towards their minimum, and a Region's minimum is zero. Wrapping makes a paragraph THREE
            // lines where it was one, which is exactly when a dialog of fixed height runs out -- so
            // without this, wrapping the text is what would hide it.
            check("and holds its height open against a squeeze: " + head(sentence),
                  sentence.getMinHeight() == Region.USE_PREF_SIZE);
        }

        section("The five by name, so a paragraph silently dropped is a failure and not a smaller count");
        check("the browser tab's — the one in the screenshot", wraps(all, BROWSER_PARAGRAPH));
        check("and its read-only notice, which is the reason that tab needs reading before it is used",
              wraps(all, READ_ONLY_NOTICE));
        check("the password tab's second-factor paragraph", wraps(all, SECOND_FACTOR_PARAGRAPH));
        check("the guest tab's 'this can write' WARNING", wraps(all, WRITE_WARNING));
        check("and what a guest is", wraps(all, GUEST_PARAGRAPH));
        check("the server line wraps too, because a long host is the same clipping with no sentence"
              + " to blame: " + head(find(all, "Signing in to ")),
              find(all, "Signing in to ").isWrapText());

        section("A field name is NOT dragged into this — the rule has to leave something out");
        // A rule that wrapped every label would be a rule nobody could violate, and would also wrap
        // "Sign in as" into two lines the first time a dialog got narrow.
        Label fieldName = find(all, "Sign in as");
        check("'Sign in as' is still a plain label", !fieldName.isWrapText());

        section("And it is actually DRAWN on more than one line");
        stage.getScene().getRoot().snapshot(null, null);     // forces CSS and a layout pass
        Label browser = find(all, "Nothing is typed here.");
        Label oneLine = find(all, "Sign in as");
        check("there is a layout to measure", browser.getWidth() > 0 && oneLine.getHeight() > 0);
        check("the paragraph is taller than a single-line label in the same dialog — it is wrapping"
              + " rather than merely permitted to: " + browser.getHeight() + " vs " + oneLine.getHeight(),
              browser.getHeight() > oneLine.getHeight() * 1.8);
        check("and it fits inside the dialog rather than running past its edge: " + browser.getWidth()
              + " in " + stage.getScene().getWidth(),
              browser.getWidth() <= stage.getScene().getWidth());

        section("The ellipsis is gone — the thing the screenshot showed");
        // What a Label DRAWS when it will not wrap and has no room is a TRUNCATED string, and the skin
        // puts that truncated string on the Text node rather than on the Label. So asking the Text node
        // what it holds is asking the dialog what the operator can actually read.
        Text drawn = drawnTextOf(browser);
        check("the check can reach what was drawn", drawn != null);
        if (drawn != null) {
            // getEllipsisString() and not "…": the character a Label truncates WITH is the platform's,
            // and on this one it is three full stops. Probed — against the literal, a label with the
            // wrapping taken away passed this while drawing a sentence that stopped mid-word.
            check("no ellipsis in it: …" + tail(drawn.getText()),
                  !drawn.getText().contains(browser.getEllipsisString()));
            check("and it is the whole sentence, to its last word",
                  BROWSER_PARAGRAPH.equals(drawn.getText()));
        }

        section("NOTHING CLIPS THEM — the assertion a screenshot had to find");
        // Wrapping a paragraph is only half of showing it, and the other half is not the label's own
        // height: a Label reports ONE LINE as its preferred height when asked without a width, which is
        // what every container asks first. Measured, on this dialog's own font: prefHeight(-1) = 17,
        // prefHeight(560) = 34, and neither maxWidth nor prefWidth changes the first number. So a TabPane
        // reserved one line for a two-line warning and cut the second in half — the password tab's
        // "this will fail at the login rather than do something subtle" was a sentence ending in a row of
        // half-letters. Every value above was green over it.
        //
        // So this asks the one question those values cannot: does anything between the paragraph and the
        // window cut it off? Only an ancestor with a CLIP can — a VBox that overflows draws over its
        // neighbour, which is ugly and not invisible — and a TabPane's content area has one.
        selectFirst(audience);
        for (int tab = 0; tab < tabsOf(root).getTabs().size(); tab++) {
            tabsOf(root).getSelectionModel().select(tab);
            stage.getScene().getRoot().snapshot(null, null);
            for (Label sentence : onScreenSentences(root)) {
                String cut = clippedBy(sentence, stage.getScene());
                // Every paragraph in the graph, under every tab selection, and not just the selected
                // tab's own: selecting a tab re-lays out both content regions, so a warning can be cut
                // by a layout its own tab never shows.
                check("whole with the " + tabsOf(root).getTabs().get(tab).getText() + " tab open: "
                      + head(sentence) + (cut == null ? "" : " — " + cut), cut == null);
            }
        }
        selectLast(audience);
        stage.getScene().getRoot().snapshot(null, null);
        for (Label sentence : onScreenSentences(root)) {
            String cut = clippedBy(sentence, stage.getScene());
            check("whole with the guest box showing: " + head(sentence)
                  + (cut == null ? "" : " — " + cut), cut == null);
        }
        selectFirst(audience);
        stage.getScene().getRoot().snapshot(null, null);

        section("A dialog short of room clips the window, not the warning");
        // WHERE THE MINIMUM HEIGHT EARNS ITS LINE, and it took finding: inside the tab pane a squeeze
        // cannot flatten a paragraph, because a TabPane CLIPS its content rather than compressing it —
        // which is the fault the section above measures. The guest box sits in a plain VBox with no clip
        // anywhere above it, so there a box short of room does shrink its children towards their minimum,
        // and a Region's minimum is zero. Probed: removing setMinHeight from prose() fails the two
        // assertions below, and against the browser tab at any height it failed none of them.
        selectLast(audience);
        // resize() on the root rather than setHeight() on the stage: under Monocle a stage's height does
        // not reach the scene, so a check that asked the window to shrink measured nothing at all.
        javafx.scene.layout.Region shell = (javafx.scene.layout.Region) root;
        shell.resize(shell.getWidth(), 240);
        shell.layout();
        Label write = find(all, "ALONE IN THIS TOOL");
        check("the WRITE warning keeps its full height in a shell 220px shorter: " + write.getHeight()
              + " needs " + write.prefHeight(write.getWidth()),
              write.getHeight() >= write.prefHeight(write.getWidth()) - 0.5);
        Text squeezed = drawnTextOf(write);
        check("and still draws every word of it",
              squeezed != null && WRITE_WARNING.equals(squeezed.getText()));
        selectFirst(audience);

        section("NOR WHEN THE SECOND-FACTOR ROW IS SHOWING — the state the sweep above cannot reach");
        // The sweep above measures every state the dialog could be put into before today, and this was not
        // one of them: the row only appears while a login is held, which needs a server. Rendering it to a
        // PNG showed the paragraph under the row cut in half -- a TabPane clips its content rather than
        // compressing it, so two new controls push the sentence past the edge instead of pushing the
        // window taller. Hence sizeToScene() where the row is shown, and hence this.
        selectFirst(audience);
        tabsOf(root).getSelectionModel().select(1);              // the Password tab, where the row lives
        javafx.scene.layout.VBox owedBox = (javafx.scene.layout.VBox) field(dialog, "factorBox");
        Label owedPrompt = (Label) field(dialog, "factorPrompt");
        // The longest thing the dialog can put there: the real sentence, with a real username in it.
        owedPrompt.setText("The password was accepted; nothing has been minted yet. Open the authenticator"
            + " app for a.long.name@kadampabookings.org and type the current code — 5 attempts, and this"
            + " login is held for about 5 minutes.");
        owedBox.setVisible(true);
        stage.sizeToScene();
        stage.getScene().getRoot().snapshot(null, null);
        for (Label sentence : onScreenSentences(root)) {
            String cut = clippedBy(sentence, stage.getScene());
            check("whole while a code is being asked for: " + head(sentence)
                  + (cut == null ? "" : " — " + cut), cut == null);
        }
        owedBox.setVisible(false);
        owedPrompt.setText("");
        stage.sizeToScene();

        section("The second factor's row: absent until it is owed, and it leaves no gap meanwhile");
        javafx.scene.layout.VBox factorBox = (javafx.scene.layout.VBox) field(dialog, "factorBox");
        javafx.scene.control.PasswordField factorCode =
            (javafx.scene.control.PasswordField) field(dialog, "factorCode");
        javafx.scene.control.Button submitCode =
            (javafx.scene.control.Button) field(dialog, "submitCode");
        @SuppressWarnings("unchecked")
        java.util.concurrent.BlockingQueue<char[]> codes =
            (java.util.concurrent.BlockingQueue<char[]>) field(dialog, "typedCodes");
        check("it starts hidden — a login that owes nothing shows nothing", !factorBox.isVisible());
        // The half that a 'visible' check alone would miss: a hidden node that is still MANAGED keeps its
        // gap, so the tab would carry a blank strip where the code will go for every login that never
        // needs one.
        check("and unmanaged with it, so there is no blank strip in the tab", !factorBox.isManaged());
        factorBox.setVisible(true);
        check("managed follows visible, rather than being set in two places that can disagree",
              factorBox.isManaged());
        factorBox.setVisible(false);

        section("What the Submit button hands to the thread waiting on it");
        codes.clear();
        factorCode.setText("");
        submitCode.fire();
        check("a blank field sends nothing — an empty answer would spend one of five attempts",
              codes.isEmpty());
        factorCode.setText("111111");
        submitCode.fire();
        check("a code is handed over", codes.size() == 1);
        check("and the field is emptied, so it is not left on screen", factorCode.getText().isEmpty());
        // THE ONE THAT MATTERS, and the reason the queue holds one rather than many: a second click while
        // an answer is in flight must be dropped, not queued behind it. Queued, two clicks on the same six
        // digits would spend two of the five attempts -- and the second would always be refused, because
        // the server consumes the entry the first one matched.
        factorCode.setText("222222");
        submitCode.fire();
        check("a second code sent while one is in flight is DROPPED, not queued", codes.size() == 1);
        char[] waiting = codes.poll();
        check("and it is the FIRST that survived, not the last to arrive",
              waiting != null && new String(waiting).equals("111111"));

        section("Nothing typed is left behind when the row goes away");
        factorCode.setText("333333");
        submitCode.fire();
        check("a code is waiting again", codes.size() == 1);
        invoke(dialog, "hideSecondFactor");
        check("hiding the row empties the queue", codes.isEmpty());
        check("the field is empty with it", factorCode.getText().isEmpty());
        check("and the row is hidden", !factorBox.isVisible());
    }

    /** Calls a private no-argument method of the dialog, the way {@link #field} reads a private field. */
    private static void invoke(SignInDialog dialog, String method) throws Exception {
        java.lang.reflect.Method m = SignInDialog.class.getDeclaredMethod(method);
        m.setAccessible(true);
        m.invoke(dialog);
    }

    // ------------------------------------------------------------------ walking the dialog

    /**
     * Whatever cuts this label off between it and the window, or null when nothing does.
     *
     * <p>Walks the label's bounds up the scene graph one parent at a time, and at each one asks whether
     * that parent holds a clip the bounds now fall outside of. A clip is the only thing that can hide
     * part of a node silently: a container the node overflows draws it anyway, over whatever is next.
     * The window's own edge is the last clip, and it is checked separately because the scene has none.
     */
    private static String clippedBy(Label label, javafx.scene.Scene scene) {
        Node node = label;
        Bounds bounds = label.getBoundsInLocal();
        while (node.getParent() != null) {
            bounds = node.localToParent(bounds);
            node = node.getParent();
            Node clip = node.getClip();
            if (clip != null && !holds(clip.getBoundsInParent(), bounds))
                return node.getClass().getSimpleName() + " cuts it: " + box(bounds) + " outside "
                       + box(clip.getBoundsInParent());
        }
        Bounds inScene = label.localToScene(label.getBoundsInLocal());
        if (inScene.getMaxY() > scene.getHeight() + 0.5 || inScene.getMaxX() > scene.getWidth() + 0.5)
            return "it runs past the window's edge: " + box(inScene);
        return null;
    }

    /** Half a pixel of slack, because a layout snaps to whole ones and a clip does not. */
    private static boolean holds(Bounds outer, Bounds inner) {
        return inner.getMinX() >= outer.getMinX() - 0.5 && inner.getMaxX() <= outer.getMaxX() + 0.5
               && inner.getMinY() >= outer.getMinY() - 0.5 && inner.getMaxY() <= outer.getMaxY() + 0.5;
    }

    private static String box(Bounds bounds) {
        return "y " + Math.round(bounds.getMinY()) + "–" + Math.round(bounds.getMaxY());
    }

    /** The paragraphs that are actually in the scene graph right now, tab selection and all. */
    private static List<Label> onScreenSentences(Parent root) {
        List<Label> showing = new ArrayList<>();
        onScreen(root, showing);
        List<Label> sentences = new ArrayList<>();
        for (Label label : showing)
            if (text(label).length() > A_SENTENCE)
                sentences.add(label);
        return sentences;
    }

    private static void onScreen(Node node, List<Label> into) {
        if (node instanceof Label label && !into.contains(label))
            into.add(label);
        if (node instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable())
                onScreen(child, into);
    }

    private static TabPane tabsOf(Parent root) {
        TabPane found = firstTabPane(root);
        if (found == null)
            throw new AssertionError("the dialog has no tab pane");
        return found;
    }

    private static TabPane firstTabPane(Node node) {
        if (node instanceof TabPane tabs)
            return tabs;
        if (node instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable()) {
                TabPane found = firstTabPane(child);
                if (found != null)
                    return found;
            }
        return null;
    }

    /** Every label under a node, including the content of tabs that are not the selected one.
     *
     * <p>A {@link TabPane} holds its unselected tabs' content outside the scene graph, so a plain
     * descendant walk sees the browser tab and misses the password tab — which is where one of the two
     * warnings lives. Called twice, once per setting of the audience picker, because the guest box
     * replaces the whole tab pane rather than sitting beside it.
     */
    private static void collect(Node node, List<Label> into) {
        if (node instanceof Label label && !into.contains(label))
            into.add(label);
        if (node instanceof TabPane tabs)
            for (Tab tab : tabs.getTabs())
                if (tab.getContent() != null)
                    collect(tab.getContent(), into);
        if (node instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable())
                collect(child, into);
    }

    /** What a Label's skin actually put on screen, truncation and all. */
    private static Text drawnTextOf(Label label) {
        for (Node child : label.getChildrenUnmodifiable())
            if (child instanceof Text text)
                return text;
        return null;
    }

    private static boolean wraps(List<Label> all, String paragraph) {
        for (Label label : all)
            if (paragraph.equals(text(label)))
                return label.isWrapText();
        return false;
    }

    private static Label find(List<Label> all, String startingWith) {
        for (Label label : all)
            if (text(label).startsWith(startingWith))
                return label;
        throw new AssertionError("no label starting with " + startingWith);
    }

    private static String text(Label label) {
        return label.getText() == null ? "" : label.getText();
    }

    private static String head(Label label) {
        String text = text(label);
        return text.length() <= 46 ? text : text.substring(0, 46) + "…";
    }

    private static String tail(String text) {
        return text.length() <= 30 ? text : text.substring(text.length() - 30);
    }

    @SuppressWarnings("unchecked")
    private static void selectLast(ComboBox<?> box) {
        ((ComboBox<Object>) box).setValue(box.getItems().get(box.getItems().size() - 1));
    }

    @SuppressWarnings("unchecked")
    private static void selectFirst(ComboBox<?> box) {
        ((ComboBox<Object>) box).setValue(box.getItems().get(0));
    }

    private static Object field(Object on, String name) throws Exception {
        Field f = on.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(on);
    }
}
