package org.kadampabookings.kbs.cli.ui;

import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import org.kadampabookings.kbs.cli.config.ServerEnvironment;

import java.lang.reflect.Method;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * That the pad says which kind of server a statement would be sent to, in more than one way.
 *
 * <h3>What is being defended</h3>
 *
 * <p>The mark carries one fact -- which database a write lands in -- on three channels, and this
 * exists because two of them are easy to lose without noticing. The colour is the one everybody sees,
 * so it is the one that would survive a careless edit; the THICKNESS and the WORD are the two that
 * make the mark work for a reader who cannot tell the colours apart, and nothing on screen would look
 * wrong if either quietly stopped happening.
 *
 * <h3>The measurement, kept rather than described</h3>
 *
 * <p>The obvious colours -- the app's own success green and problem red -- measured 1.00:1 apart in
 * luminance in dark mode: identical brightness, so with the hue removed the two states were the same
 * picture. Red and green is already the worst axis for a safety distinction, a red-green deficiency
 * being the common one. The separation asserted below is the fix, and it is asserted rather than
 * written down because a later eye for a prettier green would put it straight back.
 *
 * @author Claude Code
 */
public class ServerMarkCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("ServerMarkCheck", ServerMarkCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        // The pad is built inside start(), which wants a Stage; the mark is reached on its own, with
        // the one control it writes into supplied here.
        Label serverLabel = new Label("server");
        WindowCheckSupport.set(app, "serverLabel", serverLabel);
        ComboBox<?> serverBox = (ComboBox<?>) WindowCheckSupport.field(app, "serverBox");
        Method mark = KbsCliUiApplication.class.getDeclaredMethod("styleServerMark");
        mark.setAccessible(true);

        section("The word says it, for a reader who has no colours at all");
        say(serverBox, "wss://staging.kadampabookings.org:443", mark, app);
        check("staging is named", "staging".equals(serverLabel.getText()));
        say(serverBox, "wss://kadampabookings.org:443", mark, app);
        check("production is named, in capitals", "PRODUCTION".equals(serverLabel.getText()));
        say(serverBox, "http://localhost:8080", mark, app);
        check("local is named, and is not called staging", "local".equals(serverLabel.getText()));
        say(serverBox, "", mark, app);
        check("an empty box says 'server' and is not shouted at",
              "server".equals(serverLabel.getText()) && serverLabel.getStyle().isEmpty());

        section("An unrecognised host is marked as production, which is the whole point");
        say(serverBox, "wss://a-host-nobody-listed.example.org", mark, app);
        check("it is named production", "PRODUCTION".equals(serverLabel.getText()));

        section("The frame draws it too, and production draws THICKER");
        say(serverBox, "wss://kadampabookings.org:443", mark, app);
        String production = frameOf(app);
        double productionWidth = widthOf(app);
        say(serverBox, "wss://staging.kadampabookings.org:443", mark, app);
        String staging = frameOf(app);
        double stagingWidth = widthOf(app);
        check("the two frames are different colours", !production.equals(staging));
        check("production is the thicker of the two", productionWidth > stagingWidth);
        say(serverBox, "", mark, app);
        check("an empty box gets the ordinary hairline, not a warning frame",
              frameOf(app).equals(Theme.hairline()));

        section("And they differ WITHOUT their hue, in both themes");
        // The channel that survives a red-green deficiency, measured rather than hoped for. 1.5:1 is
        // not a standard, it is the floor below which the pair that started this was found.
        for (boolean dark : new boolean[]{false, true}) {
            Theme.DARK.set(dark);
            double apart = contrast(Theme.serverFrame(ServerEnvironment.PRODUCTION),
                                    Theme.serverFrame(ServerEnvironment.STAGING));
            check((dark ? "dark" : "light") + ": production and staging are "
                  + String.format("%.2f", apart) + ":1 apart in luminance", apart >= 1.5);
            // Each must also be visible against the pad it surrounds -- 3:1 is the bar for something
            // that is not text, and a frame nobody can see carries nothing.
            String pad = dark ? "#2b2b2b" : "#ffffff";
            for (ServerEnvironment e : new ServerEnvironment[]{ServerEnvironment.PRODUCTION,
                                                               ServerEnvironment.STAGING,
                                                               ServerEnvironment.LOCAL}) {
                double onPad = contrast(Theme.serverFrame(e), pad);
                check((dark ? "dark" : "light") + ": the " + e.name().toLowerCase() + " frame is "
                      + String.format("%.2f", onPad) + ":1 against the pad", onPad >= 3);
            }
        }
        Theme.DARK.set(false);
    }

    private static void say(ComboBox<?> box, String server, Method mark, KbsCliUiApplication app)
            throws Exception {
        // The EDITOR, not the value: the box is editable, and a host being typed has not become the
        // value yet. The mark reads the same place, which is what this is confirming.
        box.getEditor().setText(server);
        mark.invoke(app);
    }

    private static String frameOf(KbsCliUiApplication app) throws Exception {
        String style = ((javafx.scene.Node) WindowCheckSupport.field(app, "statementBox")).getStyle();
        return between(style, "-fx-border-color:", ";");
    }

    private static double widthOf(KbsCliUiApplication app) throws Exception {
        String style = ((javafx.scene.Node) WindowCheckSupport.field(app, "statementBox")).getStyle();
        return Double.parseDouble(between(style, "-fx-border-width:", ";"));
    }

    private static String between(String style, String key, String end) {
        int from = style.indexOf(key);
        if (from < 0)
            return "";
        from += key.length();
        int to = style.indexOf(end, from);
        return (to < 0 ? style.substring(from) : style.substring(from, to)).trim();
    }

    /** WCAG relative luminance contrast, the same arithmetic the colours were chosen with. */
    private static double contrast(String a, String b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(String hex) {
        javafx.scene.paint.Color c = javafx.scene.paint.Color.web(hex);
        return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
    }

    private static double channel(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
