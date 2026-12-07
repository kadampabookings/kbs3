package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.DeviceLoginApproval;
import dev.webfx.stack.db.query.cli.DeviceLoginTicket;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
import dev.webfx.stack.db.query.cli.SlotNames;
import dev.webfx.stack.db.query.cli.SignIn;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import org.kadampabookings.kbs.cli.config.KbsDataSource;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.function.Consumer;

import one.modality.crm.shared.services.authn.AuthenticateWithCartCredentials;
import one.modality.crm.shared.services.authn.RequestDeviceLoginCredentials;

/**
 * Signing in without going to the terminal — the three ways that mint a session.
 *
 * <h3>Why the window needed this at all</h3>
 *
 * <p>Until now the window could only use what {@code scripts/kbs signin} had already put in the cache,
 * which made it a viewer onto the terminal's work rather than a tool. Replacing DBeaver means somebody
 * opens this and signs in, without being told to open a prompt first.
 *
 * <h3>Each way, and what it costs</h3>
 *
 * <ul>
 *   <li><b>Approve in a browser</b> — the one to prefer. No password is typed into this window at all:
 *       the operator authenticates where their factor lives, and the server pushes the session here. It
 *       is the only way in for an account with a second factor enrolled.</li>
 *   <li><b>Password</b> — for accounts with no factor, and for staging. It is the weaker path HERE and
 *       deliberately second: a JavaFX {@link PasswordField} hands back an immutable String, so unlike the
 *       terminal's {@code char[]} the password cannot be wiped and lives in the heap until the garbage
 *       collector gets to it. The characters are copied into a {@code char[]} and that copy IS cleared,
 *       which is worth doing and is not the same as the terminal's guarantee.</li>
 *   <li><b>Guest</b> — a cart uuid, read into a password field because it mints a session and must not sit
 *       in a screenshot or a log. It is the one path in this tool that can cause a write (the server
 *       attaches a booking-access link when the cart has none), which is why it says so on the tab.</li>
 * </ul>
 *
 * <h3>Anonymous is not here, because it is not a sign-in</h3>
 *
 * <p>The signed-out visitor has no session to mint and nothing to cache. It is an entry in the caller
 * picker instead — see {@code KbsCliUiApplication}.
 *
 * @author Claude Code
 */
final class SignInDialog {

    private static final long TIMEOUT_MILLIS = 30_000;

    /**
     * What a guest session is recorded as — the same word the terminal uses, and NEVER the email the cart
     * link belongs to. {@link SlotNames#GUEST} is the drawer it goes in; this is the name on it.
     */
    private static final String GUEST_LABEL = "guest";

    private final Stage stage = new Stage();

    /**
     * The server, settled before this opened.
     *
     * <p>It used to be a field here, which made three places able to answer "which server" and left the
     * anonymous caller — which has no dialog — unable to answer it at all. The window's header owns it
     * now; this just signs in where it says.
     */
    private final ServerEndpoint server;
    /**
     * One line of the "Sign in as" picker: an arm, and what a session opened on it should be called.
     *
     * <p><b>Not quite an audience picker</b>, which is why it is not labelled one. Three entries name an
     * arm; {@code super} adds a claim about the account and {@code guest} names a caller the arm does not
     * describe. A guest still HAS an arm — the cart page's front-office one, which is carried and sent —
     * but calling the control "Audience" with {@code guest} in it would be a category error.
     *
     * <p>One thing the window gives up for that: a BACK-OFFICE guest, which {@code guestLogin} keeps on
     * purpose because the server does not enforce the arm for guests. {@code kbs guest --audience
     * back-office} still reaches it.
     *
     * <p><b>Labelled with the CLI's own option value</b> — {@code back-office}, not {@code BACK_OFFICE}.
     * The picker used to render {@link Audience} itself, so it showed the Java constant's name, which is
     * nowhere in the documentation and is not what anybody types after {@code --audience}. Taken from
     * {@link Audience#optionValue()} rather than written out, so the two cannot drift.
     *
     * <p><b>And with the slot it will fill</b> — {@code front-office (fo)}, {@code back-office (bo)},
     * {@code back-office (super)} — which turns the picker into the one place the convention is visible
     * before it is used. The parenthetical is {@link SlotNames#suggested} rather than three written-out
     * strings, so no entry can advertise a drawer the code would not actually name.
     *
     * <p>The third entry is a shortcut for typing {@code super} in the slot field, and nothing more: see
     * {@link SlotNames} on why that stays the operator's claim.
     *
     * <p>It goes stale in one harmless way: type your own slot name and the parenthetical still shows the
     * suggestion. Left alone deliberately — a label that rewrites itself from another field is worse than
     * one that stands still, and the field it would be contradicting is immediately below it.
     */
    private record AudienceChoice(Audience audience, SlotNames.Purpose purpose, String label) {

        static AudienceChoice of(Audience audience, SlotNames.Purpose purpose) {
            // A guest is named for what it IS, not for the arm it happens to hold: the entry reads exactly
            // what the session will be recorded as. The arm is still carried, and still sent.
            String what = purpose == SlotNames.Purpose.GUEST_SESSION ? GUEST_LABEL : audience.optionValue();
            return new AudienceChoice(audience, purpose,
                                      what + " (" + SlotNames.suggested(audience, purpose) + ")");
        }

        @Override
        public String toString() {
            return label;   // what the ComboBox renders, in the absence of a cell factory
        }
    }

    private final ComboBox<AudienceChoice> audience = new ComboBox<>();
    private final TextField slot = new TextField();

    /**
     * Whether the operator has typed in the slot field.
     *
     * <p>Two things turn on it, and both mirror what {@code --as} does in the terminal. The tool stops
     * filling the field once somebody has made it theirs, so switching arm or tab cannot overwrite a name
     * they chose; and a name they chose may replace whatever is in that slot, while one the tool filled in
     * may not — "an unqualified signin cannot overwrite an identity you did not name" is the same guarantee
     * on both front ends.
     */
    private boolean slotTyped;

    /**
     * Whether the slot name was PUT there by {@link #resume}, rather than typed.
     *
     * <p>{@link #slotTyped} fuses two things that a resumed sign-in has to separate: "stop filling this
     * field for me", which a resume does want, and "I chose this name, so taking the slot is my business",
     * which it must not claim. A resumed name came from the cache, so the occupancy check still has to
     * run — otherwise a slot that went grey here and was signed into from the terminal in the meantime
     * would be overwritten without a word, which is exactly what that check exists to stop.
     */
    private boolean slotRemembered;

    /**
     * The password tab's username, held here so {@link #resume} can fill it.
     *
     * <p>A field rather than a local for one reason, and it is worth stating because the rest of the tab
     * is built locally: the dialog is constructed before the caller knows whether it is resuming, so the
     * fill happens afterwards and needs something to reach.
     */
    private final TextField username = new TextField();
    private final Label message = new Label();
    private final Consumer<String> onSignedIn;

    /**
     * How to open a link in the operator's own browser.
     *
     * <p>Passed in rather than reached for: opening one needs {@code HostServices}, which belongs to the
     * {@code Application} and not to a dialog. A {@link Hyperlink} does NOTHING on its own — it is a
     * button that looks like a link — so without this the whole browser-approval flow ended at a URL
     * somebody had to retype while a five-minute code ran down.
     */
    private final Consumer<String> openInBrowser;

    /** Set when the operator closes or cancels, so a wait that finishes afterwards stores nothing. */
    private volatile boolean abandoned;

    SignInDialog(Stage owner, ServerEndpoint server, Consumer<String> onSignedIn,
                 Consumer<String> openInBrowser) {
        this.onSignedIn = onSignedIn;
        this.openInBrowser = openInBrowser;
        this.server = server;
        // MOST USED FIRST, and therefore the default: this tool exists to be driven by somebody holding a
        // super-administrator session. No front-office super user — an administrator works in the back
        // office, and an entry nobody would pick is an entry somebody picks by accident.
        //
        // A 'super' default cannot cost anything, which is why it can be the default at all: the name is a
        // hint, the server decides on every call, and a 'super' slot holding an ordinary account gets the
        // ordinary refusal rather than any authority it did not have.
        audience.getItems().addAll(
            AudienceChoice.of(Audience.BACK_OFFICE, SlotNames.Purpose.SUPER_ADMINISTRATOR),
            AudienceChoice.of(Audience.BACK_OFFICE, SlotNames.Purpose.ORDINARY),
            AudienceChoice.of(Audience.FRONT_OFFICE, SlotNames.Purpose.ORDINARY),
            AudienceChoice.of(Audience.FRONT_OFFICE, SlotNames.Purpose.GUEST_SESSION));
        audience.setValue(audience.getItems().get(0));
        message.setWrapText(true);
        message.setMaxWidth(560);
        // The same minimum the prose labels take: this one is where a refusal lands, and a refusal
        // squeezed to no height by a dialog short of room is a sign-in that failed silently.
        message.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);

        // The two CREDENTIAL methods. A cart link is not one of them — it is a whole caller, which is why
        // it left this bar for the picker above: "guest" answers "signing in as what", and the tabs answer
        // "with what", which are different questions that shared one control for as long as there were
        // three tabs.
        TabPane methods = new TabPane(browserTab(), passwordTab());
        methods.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox guest = guestBox();
        VBox methodArea = new VBox();
        // BOTH, and the outer one below: a VBox hands its spare height only to a child that asks, so
        // setting this on the method area alone left the tab pane at its own preferred height inside a
        // box that had grown. Measured that way round — the content region stayed 178 high for a 185-high
        // warning, and the check went on failing.
        VBox.setVgrow(methods, Priority.ALWAYS);
        VBox.setVgrow(guest, Priority.ALWAYS);

        // The slot follows the picker — 'super', 'bo', 'fo', 'g' — until somebody types, and then it is
        // theirs. Registered before the first fill so that fill clears the flag its own setText raises.
        slot.textProperty().addListener((o, was, now) -> {
            slotTyped = true;
            // A keystroke in the field makes the name theirs, whatever put it there first. resume() sets
            // the mark back AFTER its own setText, so the two cannot fight.
            slotRemembered = false;
        });
        Runnable followPicker = () -> {
            fillSlot(SlotNames.suggested(arm(), purpose()));
            methodArea.getChildren().setAll(purpose() == SlotNames.Purpose.GUEST_SESSION ? guest : methods);
        };
        audience.valueProperty().addListener((o, was, now) -> followPicker.run());
        followPicker.run();

        VBox common = new VBox(6,
            prose("Signing in to " + server.describe()),
            labelled("Sign in as", audience),
            labelled("Cache as slot", slot));

        VBox root = new VBox(10, common, methodArea, message);
        // THE METHOD AREA TAKES THE SLACK, and this is not spacing — it is what keeps the password tab's
        // warning on screen. A Label that wraps reports ONE LINE as its preferred height when asked
        // without a width, which is the first thing every container asks: measured on this dialog's font,
        // prefHeight(-1) is 17 and prefHeight(560) is 34, and neither maxWidth nor prefWidth moves the
        // first number. So the TabPane reserved one line for a two-line warning and its content region
        // cut the second one in half. The dialog had a hundred spare pixels below all of it; this is what
        // hands them to the box that needs them. SignInDialogCheck measures the clip rather than the
        // reservation, so the next paragraph that outgrows its box fails there instead of on screen.
        VBox.setVgrow(methodArea, Priority.ALWAYS);
        root.setPadding(new Insets(12));
        stage.setTitle("Sign in");
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setScene(new Scene(root, 620, 460));
        Theme.applyOnce(stage.getScene());
        stage.setOnHidden(e -> abandoned = true);
    }

    void show() {
        stage.show();
    }

    /**
     * Fills the dialog in from a slot whose token has expired, so signing in again is one secret rather
     * than a form.
     *
     * <p>Three things the cache already knows, and not one of them a credential: the arm, the slot name
     * and the username. The password, the emailed code and the browser approval are untouched — the whole
     * value of this is that it removes typing and removes nothing else.
     *
     * <p>Called between construction and {@link #show}, because the arm has to be set before the slot
     * name: changing the picker fills the slot field with its own suggestion, so a name put there first
     * would be overwritten by the listener a moment later.
     */
    void resume(String slotName, SessionCache.Identity identity) {
        if (identity == null)
            return;
        // The arm is stored; the PURPOSE is not, and the slot name is the only trace of it. Matching the
        // name recovers 'super' as a super-administrator sign-in and 'g' as a guest; a name the operator
        // invented matches nothing and falls back to the first entry on the right arm, which is the same
        // default a fresh dialog offers.
        audience.getItems().stream()
            .filter(choice -> choice.audience() == identity.audience()
                              && SlotNames.suggested(choice.audience(), choice.purpose()).equals(slotName))
            .findFirst()
            .or(() -> audience.getItems().stream()
                .filter(choice -> choice.audience() == identity.audience()).findFirst())
            .ifPresent(audience::setValue);
        slot.setText(slotName);
        slotTyped = true;        // so switching the arm does not rename the slot being resumed
        slotRemembered = true;   // but the occupancy check still runs -- see the field
        if (identity.username() != null)
            username.setText(identity.username());
        message.setText("Signing back in as " + identity.username() + " in '" + slotName
                        + "'. Its session expired; nothing but the name was kept.");
    }

    // ------------------------------------------------------------------ the three ways in

    private Tab browserTab() {
        Label code = new Label();
        code.setStyle("-fx-font-size: 22; -fx-font-weight: bold");
        Hyperlink link = new Hyperlink();
        link.setVisible(false);
        link.setOnAction(event -> {
            if (link.getText() == null || link.getText().isBlank())
                return;
            openInBrowser.accept(link.getText());
            // Said out loud because showDocument reports nothing: it hands the URL to the desktop and
            // returns whether or not a browser ever appears. An operator watching a five-minute code run
            // down should not be left wondering whether the click did anything.
            message.setText("Opened " + link.getText() + " in your browser. If nothing appeared, use Copy"
                            + " link and paste it there — the code below is still waiting.");
        });
        Label hedge = new Label();
        hedge.setWrapText(true);
        hedge.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        hedge.setMaxWidth(560);
        Button start = new Button("Request a code");
        Button copyLink = new Button("Copy link");
        copyLink.setVisible(false);
        copyLink.setOnAction(e -> {
            copyToClipboard(link.getText());
            message.setText("Link copied. Open it, type the code, and approve as the person whose session"
                            + " you want.");
        });
        /*
         * A BUTTON, NOT AUTOMATIC. Putting the code on the clipboard the moment it arrives would be the
         * convenient thing and the wrong one: the clipboard is shared, this same window copies query
         * results onto it, and somebody who had just copied a result and then asked for a device login
         * would lose it without ever seeing why. A copy somebody asked for cannot surprise them.
         */
        Button copyCode = new Button("Copy code");
        copyCode.setVisible(false);
        copyCode.setOnAction(e -> {
            copyToClipboard(code.getText());
            message.setText("Code copied. Paste it into the approval page and approve as the person whose"
                            + " session you want.");
        });
        start.setOnAction(e -> {
            Audience arm = arm();
            String slotName = slot.getText().trim();
            ServerEndpoint endpoint = endpoint();
            if (endpoint == null)
                return;
            String label = deviceLabel(slotName);
            String problem = slotProblem(slotName, label, arm, endpoint);
            if (problem != null) {
                message.setText("✖ " + problem);
                return;
            }
            start.setDisable(true);
            message.setText("Asking the server for a code…");
            run(() -> {
                try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, TIMEOUT_MILLIS)) {
                    Object reply = CallerSession.callWithAudience(
                        new RequestDeviceLoginCredentials(arm.backofficeFlag()), arm, TIMEOUT_MILLIS,
                        "Requesting a device login");
                    DeviceLoginTicket ticket = DeviceLoginTicket.parse(reply);
                    if (ticket == null)
                        throw new IllegalStateException("The server did not answer with a device-login code."
                            + " Is this build's device-login gateway deployed there?");
                    DeviceLoginApproval.Link approval = DeviceLoginApproval.of(endpoint, null);
                    Platform.runLater(() -> {
                        link.setText(approval.url());
                        link.setVisible(true);
                        copyLink.setVisible(true);
                        copyCode.setVisible(true);
                        code.setText(ticket.code());
                        hedge.setText(approval.explanation() == null ? "" : approval.explanation());
                        message.setText("Waiting up to " + ticket.expiresInSeconds() / 60
                            + " minutes for somebody to approve it. The code is this request's own — one"
                            + " from anywhere else will not approve it. Close this window to give up.");
                    });
                    long waitMillis = (ticket.expiresInSeconds() + 10) * 1000L;
                    CallerSession session = CallerSession.awaitPushedSession(
                        label, arm, waitMillis);
                    if (session == null)
                        throw new IllegalStateException("Nothing was approved. The request has expired —"
                                                        + " ask for a new code.");
                    SessionCache.Entry entry = SignIn.accept(session, label, arm, endpoint, TIMEOUT_MILLIS);
                    store(slotName, entry);
                } catch (Exception failure) {
                    fail(failure);
                    Platform.runLater(() -> start.setDisable(false));
                }
            });
        });
        VBox box = new VBox(8,
            prose("Nothing is typed here. Open the link, enter the code, and approve it as the person"
                  + " whose session you want — including an account with a second factor, which no"
                  + " password in this window could reach."),
            new HBox(8, start, copyLink, copyCode),
            link, code, hedge);
        box.setPadding(new Insets(10));
        return new Tab("Approve in a browser", box);
    }

    private Tab passwordTab() {
        PasswordField secret = new PasswordField();
        Button sendCode = new Button("Email a code instead");
        Button signIn = new Button("Sign in");
        Label secretLabel = new Label("Password");
        boolean[] usingCode = {false};

        // Enter submits, because this is a form with a password in it and reaching for the mouse after
        // typing one is the thing nobody does.
        //
        // Plainly true and worth writing down, because the obvious worry is the other tab: a default
        // button is a SCENE accelerator, so the fear is that Enter on "Approve in a browser" would fire
        // this hidden button and ask for a password that is not there. It cannot. ButtonSkin's runnable
        // fires only when the button is in a scene, is not disabled, and NodeHelper.isTreeVisible, and
        // TabPaneSkin's content region does setVisible(tab.isSelected()) -- so a tab that is not showing
        // takes its default button out of play. Checked in the OpenJFX 25 sources rather than assumed,
        // which is why there is no binding to the tab's selectedProperty here: it would be a second
        // mechanism doing what the first already does.
        //
        // The disabled check is the other half, and it is load-bearing: the handler below disables this
        // while a sign-in is in flight, so a second Enter cannot submit the same password twice.
        signIn.setDefaultButton(true);

        sendCode.setOnAction(e -> {
            ServerEndpoint endpoint = endpoint();
            if (endpoint == null || username.getText().isBlank()) {
                message.setText("✖ A username is needed before a code can be sent to it.");
                return;
            }
            Audience arm = arm();
            sendCode.setDisable(true);
            run(() -> {
                try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, TIMEOUT_MILLIS)) {
                    SignIn.sendVerificationCode(username.getText().trim(), endpoint, arm, TIMEOUT_MILLIS);
                    Platform.runLater(() -> {
                        usingCode[0] = true;
                        secretLabel.setText("Verification code");
                        secret.clear();
                        message.setText("A code was sent. THIS window must redeem it: the server ties a code"
                            + " to the run that asked for it, so one requested here cannot be used anywhere"
                            + " else. Type it below while this stays open.");
                    });
                } catch (Exception failure) {
                    fail(failure);
                } finally {
                    Platform.runLater(() -> sendCode.setDisable(false));
                }
            });
        });

        signIn.setOnAction(e -> {
            ServerEndpoint endpoint = endpoint();
            if (endpoint == null)
                return;
            String name = username.getText().trim();
            String slotName = slot.getText().trim();
            Audience arm = arm();
            String problem = slotProblem(slotName, name, arm, endpoint);
            if (name.isEmpty() || secret.getText().isEmpty() || problem != null) {
                message.setText("✖ " + (problem != null ? problem : "A username and a secret are needed."));
                return;
            }
            boolean code = usingCode[0];
            // Copied into a char[] so that THIS copy can be cleared. The String the field holds cannot be,
            // which is the honest cost of a password box and is why the browser tab is first.
            char[] typed = secret.getText().toCharArray();
            secret.clear();
            signIn.setDisable(true);
            run(() -> {
                try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, TIMEOUT_MILLIS)) {
                    SessionCache.Entry entry =
                        SignIn.withPassword(name, typed, code, arm, endpoint, TIMEOUT_MILLIS);
                    store(slotName, entry);
                } catch (Exception failure) {
                    fail(failure);
                } finally {
                    Arrays.fill(typed, '\0');
                    Platform.runLater(() -> signIn.setDisable(false));
                }
            });
        });

        VBox box = new VBox(8,
            labelled("Username", username),
            new HBox(8, new VBox(4, secretLabel, secret), new VBox(4, new Label(" "), sendCode)),
            signIn,
            prose("A second factor cannot be answered here. An account that has one must use the"
                  + " browser tab; this will fail at the login rather than do something subtle."));
        box.setPadding(new Insets(10));
        return new Tab("Password", box);
    }

    private VBox guestBox() {
        PasswordField cart = new PasswordField();
        Button signIn = new Button("Redeem the cart link");

        // Enter submits here too -- one field, one button, and no reason for this to be the one form in
        // the window where the key does nothing.
        //
        // TWO DEFAULT BUTTONS IN ONE SCENE, which is worth a word because ENTER is a single accelerator
        // slot. They are never in the scene together: the picker swaps this box and the TabPane in and out
        // of methodArea, so exactly one of them has a scene at any moment, and ButtonSkin registers and
        // deregisters on that scene change. The swap order cannot matter either -- deregistering removes
        // the accelerator only when it is still the removing skin's OWN runnable, so whichever goes second
        // cannot take the other's registration away.
        //
        // AND THIS ONE CAN WRITE, unlike anything else in this tool -- see the warning under the field.
        // What stops a stray Enter from redeeming anything is the blank check in the handler, not the
        // button machinery: with the field empty it refuses locally and nothing leaves the process. That
        // check is now load-bearing for the keyboard as well as for the mouse.
        signIn.setDefaultButton(true);

        signIn.setOnAction(e -> {
            ServerEndpoint endpoint = endpoint();
            if (endpoint == null)
                return;
            String slotName = slot.getText().trim();
            Audience arm = arm();
            String problem = slotProblem(slotName, GUEST_LABEL, arm, endpoint);
            if (cart.getText().isBlank() || problem != null) {
                message.setText("✖ " + (problem != null ? problem : "A cart uuid is needed."));
                return;
            }
            char[] uuid = cart.getText().toCharArray();
            cart.clear();
            signIn.setDisable(true);
            run(() -> {
                try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, TIMEOUT_MILLIS)) {
                    String before = CallerSession.currentToken();
                    CallerSession.callWithAudience(new AuthenticateWithCartCredentials(new String(uuid)),
                                                   arm, TIMEOUT_MILLIS, "Redeeming a cart link");
                    CallerSession session = CallerSession.awaitPushedSession(GUEST_LABEL, arm, TIMEOUT_MILLIS,
                                                                             before);
                    if (session == null)
                        throw new IllegalStateException("The cart link was accepted but no session arrived."
                            + " The gateway pushes it to this run's address, so this is a delivery failure"
                            + " rather than a refusal.");
                    store(slotName, SignIn.accept(session, GUEST_LABEL, arm, endpoint, TIMEOUT_MILLIS));
                } catch (Exception failure) {
                    fail(failure);
                } finally {
                    Arrays.fill(uuid, '\0');
                    Platform.runLater(() -> signIn.setDisable(false));
                }
            });
        });
        VBox box = new VBox(8,
            prose("The identity a booking's cart link buys: neither a signed-in person nor nobody. The"
                  + " read rules govern \"a caller who is nobody\", and a guest is not that, so what one"
                  + " may read is a question nothing else here can ask."),
            labelled("Cart uuid (from the booking's link)", cart),
            signIn,
            prose("ALONE IN THIS TOOL, THIS CAN WRITE: the server mints and attaches a booking-access"
                  + " link when the cart has none. Staging, not production. The address it belongs to is"
                  + " never shown or logged."));
        box.setPadding(new Insets(10));
        return box;
    }

    /** One place that touches the clipboard, so both buttons behave the same way. */
    private static void copyToClipboard(String text) {
        if (text == null || text.isBlank())
            return;
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }

    // ------------------------------------------------------------------ the slot

    /** The arm the picker is on. One place, so the three handlers cannot disagree about it. */
    private Audience arm() {
        return audience.getValue().audience();
    }

    /**
     * What the picker says this sign-in is for.
     *
     * <p>One control answers it now. While the guest was a tab, this had to reconcile two controls that
     * could disagree — a cart link redeemed under "back-office (super)" is a guest, not an administrator —
     * and a rule like that is only ever as reliable as the next person who reads it.
     */
    private SlotNames.Purpose purpose() {
        return audience.getValue().purpose();
    }

    /** Puts the suggested name in the field, unless the operator has made the field theirs. */
    private void fillSlot(String suggestion) {
        if (slotTyped)
            return;
        slot.setText(suggestion);
        slotTyped = false;   // the text listener fired on that setText; this undoes it
        slotRemembered = false;
    }

    /**
     * Why this sign-in cannot go in that slot, or null when it can.
     *
     * <p>Both halves of the same question: whether the name is usable at all, and whether taking it would
     * end somebody else's session. The second applies only to a name the tool filled in — see
     * {@link #slotTyped}.
     *
     * @param username what the slot will record afterwards, which is what the occupancy check compares
     */
    private String slotProblem(String slotName, String username, Audience arm, ServerEndpoint endpoint) {
        String problem = SessionCache.slotNameProblem(slotName);
        if (problem != null)
            return problem;
        if (slotTyped && !slotRemembered)
            return null;
        try {
            SessionCache.Entry held =
                new SessionCache(Path.of("conf")).load(System.currentTimeMillis(), slotName);
            String taken = SlotNames.occupantProblem(slotName, held, username, arm, endpoint.describe());
            return taken == null ? null : taken + ". Type another name above, or sign that session out first.";
        } catch (Exception e) {
            // FAIL CLOSED, which is what the terminal does by letting the IOException out of slotToWrite.
            // The one case SessionCache throws on rather than returning null is an OVER-PERMISSIVE file —
            // it refuses to read a world-readable token cache instead of quietly using it — and that is
            // exactly the moment an unchecked write could end somebody else's session. Said out loud, so
            // the operator fixes the file rather than wondering why the button does nothing.
            return "The session cache could not be read, so this cannot tell whether '" + slotName
                   + "' is free: " + (e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    /**
     * What a device login records as the caller.
     *
     * <p>The slot name serves when the operator chose it — having gone to the trouble of calling this
     * identity {@code org-1}, nobody wants it recorded as "(approved in a browser)". A name the TOOL filled
     * in has earned nothing of the sort: a caller label reading {@code bo} would say only what the arm
     * beside it already says, and the picker would read {@code bo · bo}.
     */
    private String deviceLabel(String slotName) {
        return slotTyped && !slotRemembered ? slotName : "(approved in a browser)";
    }

    // ------------------------------------------------------------------ the shared ending

    private void store(String slotName, SessionCache.Entry entry) {
        if (abandoned)
            return;   // the operator closed this; a session arriving late is not one they still want cached
        try {
            new SessionCache(Path.of("conf")).store(slotName, entry);
        } catch (Exception e) {
            fail(e);
            return;
        }
        Platform.runLater(() -> {
            onSignedIn.accept(slotName);
            stage.close();
        });
    }

    private void fail(Exception e) {
        Platform.runLater(() -> message.setText("✖ " + (e.getMessage() == null ? e.toString() : e.getMessage())));
    }

    /** The server this dialog was opened for. Kept as a method so the call sites read as they did. */
    private ServerEndpoint endpoint() {
        return server;
    }

    /** Off the UI thread: every one of these blocks on the bus. */
    private void run(Runnable work) {
        Thread thread = new Thread(work, "kbs-ui-signin");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * A sentence, rather than a line — every paragraph in this dialog goes through here.
     *
     * <p>A JavaFX {@link Label} does not wrap by default, so each of these was one line clipped at the
     * dialog's edge with an ellipsis. Two of them are WARNINGS — that a second factor cannot be answered
     * on the password tab, and that the guest tab is the one path in this tool that can cause a write —
     * and a warning that ends in "…" has been read by nobody. The browser tab's was cut at "including an
     * account with a second factor, which no password in this window could reach", which is the sentence
     * that tells somebody they are on the wrong tab.
     *
     * <p>A method and not four {@code setWrapText(true)} calls, for the reason {@code labelled} beside it
     * is one: the next paragraph somebody adds here inherits the behaviour instead of having to remember
     * it. {@code SignInDialogCheck} asks the scene graph the same question, so a plain {@code new Label}
     * carrying prose fails rather than being quietly clipped.
     *
     * <p>{@code USE_PREF_SIZE} as the minimum height is the other half, and it is not belt and braces: a
     * VBox short of room shrinks its children towards their minimum, and a Region's minimum is zero.
     * Wrapping makes a paragraph two lines where it was one, which is when a dialog of fixed height runs
     * out — so without this, wrapping the text is what would hide it. Measured in the guest box, which
     * is the one that sits in a plain VBox: at a shell height of 240 the warning flattens from 34 to 17
     * and loses its second line. Inside the tab pane the same squeeze does something different and
     * worse, which {@code VBox.setVgrow} below is for.
     */
    private static Label prose(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        return label;
    }

    private static VBox labelled(String text, javafx.scene.Node field) {
        return new VBox(4, new Label(text), field);
    }
}
