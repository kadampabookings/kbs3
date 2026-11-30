package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.Audience;
import dev.webfx.stack.db.query.cli.CallerSession;
import dev.webfx.stack.db.query.cli.ClientRuntime;
import dev.webfx.stack.db.query.cli.DeviceLoginApproval;
import dev.webfx.stack.db.query.cli.DeviceLoginTicket;
import dev.webfx.stack.db.query.cli.ServerEndpoint;
import dev.webfx.stack.db.query.cli.SessionCache;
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

    private final Stage stage = new Stage();

    /**
     * The server, settled before this opened.
     *
     * <p>It used to be a field here, which made three places able to answer "which server" and left the
     * anonymous caller — which has no dialog — unable to answer it at all. The window's header owns it
     * now; this just signs in where it says.
     */
    private final ServerEndpoint server;
    private final ComboBox<Audience> audience = new ComboBox<>();
    private final TextField slot = new TextField("default");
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
        audience.getItems().addAll(Audience.FRONT_OFFICE, Audience.BACK_OFFICE);
        audience.setValue(Audience.BACK_OFFICE);
        message.setWrapText(true);
        message.setMaxWidth(560);

        TabPane methods = new TabPane(browserTab(), passwordTab(), guestTab());
        methods.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        VBox common = new VBox(6,
            new Label("Signing in to " + server.describe()),
            labelled("Arm", audience),
            labelled("Cache as slot", slot));

        VBox root = new VBox(10, common, methods, message);
        root.setPadding(new Insets(12));
        stage.setTitle("Sign in");
        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setScene(new Scene(root, 620, 460));
        stage.setOnHidden(e -> abandoned = true);
    }

    void show() {
        stage.show();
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
            Audience arm = audience.getValue();
            String slotName = slot.getText().trim();
            ServerEndpoint endpoint = endpoint();
            if (endpoint == null)
                return;
            String problem = SessionCache.slotNameProblem(slotName);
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
                        slotName, arm, waitMillis);
                    if (session == null)
                        throw new IllegalStateException("Nothing was approved. The request has expired —"
                                                        + " ask for a new code.");
                    SessionCache.Entry entry = SignIn.accept(session, slotName, arm, endpoint, TIMEOUT_MILLIS);
                    store(slotName, entry);
                } catch (Exception failure) {
                    fail(failure);
                    Platform.runLater(() -> start.setDisable(false));
                }
            });
        });
        VBox box = new VBox(8,
            new Label("Nothing is typed here. Open the link, enter the code, and approve it as the person"
                      + " whose session you want — including an account with a second factor, which no"
                      + " password in this window could reach."),
            new HBox(8, start, copyLink, copyCode),
            link, code, hedge);
        box.setPadding(new Insets(10));
        return new Tab("Approve in a browser", box);
    }

    private Tab passwordTab() {
        TextField username = new TextField();
        PasswordField secret = new PasswordField();
        Button sendCode = new Button("Email a code instead");
        Button signIn = new Button("Sign in");
        Label secretLabel = new Label("Password");
        boolean[] usingCode = {false};

        sendCode.setOnAction(e -> {
            ServerEndpoint endpoint = endpoint();
            if (endpoint == null || username.getText().isBlank()) {
                message.setText("✖ A username is needed before a code can be sent to it.");
                return;
            }
            Audience arm = audience.getValue();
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
            String problem = SessionCache.slotNameProblem(slotName);
            if (name.isEmpty() || secret.getText().isEmpty() || problem != null) {
                message.setText("✖ " + (problem != null ? problem : "A username and a secret are needed."));
                return;
            }
            Audience arm = audience.getValue();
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
            new Label("A second factor cannot be answered here. An account that has one must use the"
                      + " browser tab; this will fail at the login rather than do something subtle."));
        box.setPadding(new Insets(10));
        return new Tab("Password", box);
    }

    private Tab guestTab() {
        PasswordField cart = new PasswordField();
        Button signIn = new Button("Redeem the cart link");
        signIn.setOnAction(e -> {
            ServerEndpoint endpoint = endpoint();
            if (endpoint == null)
                return;
            String slotName = slot.getText().trim();
            String problem = SessionCache.slotNameProblem(slotName);
            if (cart.getText().isBlank() || problem != null) {
                message.setText("✖ " + (problem != null ? problem : "A cart uuid is needed."));
                return;
            }
            Audience arm = audience.getValue();
            char[] uuid = cart.getText().toCharArray();
            cart.clear();
            signIn.setDisable(true);
            run(() -> {
                try (ClientRuntime runtime = KbsCliUiVariablesResolver.connect(endpoint, TIMEOUT_MILLIS)) {
                    String before = CallerSession.currentToken();
                    CallerSession.callWithAudience(new AuthenticateWithCartCredentials(new String(uuid)),
                                                   arm, TIMEOUT_MILLIS, "Redeeming a cart link");
                    CallerSession session = CallerSession.awaitPushedSession("guest", arm, TIMEOUT_MILLIS,
                                                                             before);
                    if (session == null)
                        throw new IllegalStateException("The cart link was accepted but no session arrived."
                            + " The gateway pushes it to this run's address, so this is a delivery failure"
                            + " rather than a refusal.");
                    store(slotName, SignIn.accept(session, "guest", arm, endpoint, TIMEOUT_MILLIS));
                } catch (Exception failure) {
                    fail(failure);
                } finally {
                    Arrays.fill(uuid, '\0');
                    Platform.runLater(() -> signIn.setDisable(false));
                }
            });
        });
        VBox box = new VBox(8,
            new Label("The identity a booking's cart link buys: neither a signed-in person nor nobody. The"
                      + " read rules govern \"a caller who is nobody\", and a guest is not that, so what one"
                      + " may read is a question nothing else here can ask."),
            labelled("Cart uuid (from the booking's link)", cart),
            signIn,
            new Label("ALONE IN THIS TOOL, THIS CAN WRITE: the server mints and attaches a booking-access"
                      + " link when the cart has none. Staging, not production. The address it belongs to is"
                      + " never shown or logged."));
        box.setPadding(new Insets(10));
        return new Tab("Guest (cart link)", box);
    }

    /** One place that touches the clipboard, so both buttons behave the same way. */
    private static void copyToClipboard(String text) {
        if (text == null || text.isBlank())
            return;
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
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

    private static VBox labelled(String text, javafx.scene.Node field) {
        return new VBox(4, new Label(text), field);
    }
}
