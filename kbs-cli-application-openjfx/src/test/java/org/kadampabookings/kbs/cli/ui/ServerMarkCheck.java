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
        // The band the pad sits in, which in the window wraps the editor. Supplied here for the same
        // reason the label is: start() builds them, and start() wants a Stage.
        javafx.scene.layout.StackPane band = new javafx.scene.layout.StackPane();
        WindowCheckSupport.set(app, "serverBand", band);
        javafx.scene.layout.VBox panel = new javafx.scene.layout.VBox();
        WindowCheckSupport.set(app, "serverPanel", panel);
        Label caret = new Label("Ln 1, Col 1");
        WindowCheckSupport.set(app, "caretPosition", caret);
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

        section("The band draws it too, and production draws WIDER");
        say(serverBox, "wss://kadampabookings.org:443", mark, app);
        String production = frameOf(app);
        double productionWidth = widthOf(app);
        say(serverBox, "wss://staging.kadampabookings.org:443", mark, app);
        String staging = frameOf(app);
        double stagingWidth = widthOf(app);
        check("the two bands are different colours", !production.equals(staging));
        check("production is the wider of the two", productionWidth > stagingWidth);
        say(serverBox, "", mark, app);
        check("an empty box gets the ordinary hairline, not a warning band",
              frameOf(app).equals(Theme.hairline()));
        // The band is a MARGIN: the editor sits inside it. If the editor ever carried the colour
        // itself the text's measured contrast ratios would be measuring the wrong background.
        check("the editor itself is left unpainted, so nothing is drawn behind the text",
              !((javafx.scene.Node) WindowCheckSupport.field(app, "statementBox")).getStyle()
                  .contains("-fx-background-color"));
        check("and the band holds the editor, rather than sitting beside it",
              band.getChildren().isEmpty() || band.getChildren().get(0)
                  == WindowCheckSupport.field(app, "statementBox"));

        section("The whole pad takes the wash, not just the band");
        say(serverBox, "wss://kadampabookings.org:443", mark, app);
        check("the pad is washed", panel.getStyle().contains("rgba("));
        String washed = panel.getStyle();
        say(serverBox, "wss://staging.kadampabookings.org:443", mark, app);
        check("and a different server washes it differently", !panel.getStyle().equals(washed));
        say(serverBox, "", mark, app);
        check("an empty box leaves the pad alone",
              panel.getStyle().contains("transparent"));

        section("The text standing ON the wash still reads");
        // The constraint that set the wash's strength. The dark panel's ordinary muted ink is 4.63:1
        // on the bare panel, so a wash obvious enough to be worth having takes the caret line under
        // 4.5:1 -- 3.73:1 under staging. Asserted against the composited wash, in both themes, because
        // this is the number a later "let's make it a bit stronger" would quietly break.
        for (boolean dark : new boolean[]{false, true}) {
            Theme.DARK.set(dark);
            String base = dark ? "#3c3f41" : "#f4f4f4";     // the themes' own panel colours
            check((dark ? "dark" : "light") + ": the caret line reads on the bare pad",
                  contrast(Theme.mutedOnServerPanel(), base) >= 4.5);
            for (ServerEnvironment e : new ServerEnvironment[]{ServerEnvironment.PRODUCTION,
                                                               ServerEnvironment.STAGING,
                                                               ServerEnvironment.LOCAL}) {
                double onWash = contrast(Theme.mutedOnServerPanel(), over(Theme.serverFrame(e), base, 0.12));
                check((dark ? "dark" : "light") + ": the caret line reads on the "
                      + e.name().toLowerCase() + " wash, at " + String.format("%.2f", onWash) + ":1",
                      onWash >= 4.5);
            }
            check((dark ? "dark" : "light") + ": the wash is the band's own colour, not a second red",
                  Theme.serverPanel(ServerEnvironment.PRODUCTION)
                      .contains(rgbOf(Theme.serverFrame(ServerEnvironment.PRODUCTION))));
        }
        Theme.DARK.set(false);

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
        javafx.scene.layout.StackPane band =
            (javafx.scene.layout.StackPane) WindowCheckSupport.field(app, "serverBand");
        return between(band.getStyle(), "-fx-background-color:", ";");
    }

    /** How much of the band shows round the editor, which is its padding. */
    private static double widthOf(KbsCliUiApplication app) throws Exception {
        javafx.scene.layout.StackPane band =
            (javafx.scene.layout.StackPane) WindowCheckSupport.field(app, "serverBand");
        return band.getPadding().getTop();
    }

    private static String between(String style, String key, String end) {
        int from = style.indexOf(key);
        if (from < 0)
            return "";
        from += key.length();
        int to = style.indexOf(end, from);
        return (to < 0 ? style.substring(from) : style.substring(from, to)).trim();
    }

    /** The colour an alpha wash actually becomes once it is composited over the panel behind it. */
    private static String over(String wash, String base, double alpha) {
        javafx.scene.paint.Color w = javafx.scene.paint.Color.web(wash), b = javafx.scene.paint.Color.web(base);
        return String.format("#%02X%02X%02X",
            Math.round((w.getRed() * alpha + b.getRed() * (1 - alpha)) * 255),
            Math.round((w.getGreen() * alpha + b.getGreen() * (1 - alpha)) * 255),
            Math.round((w.getBlue() * alpha + b.getBlue() * (1 - alpha)) * 255));
    }

    private static String rgbOf(String hex) {
        javafx.scene.paint.Color c = javafx.scene.paint.Color.web(hex);
        return String.format("%d, %d, %d", Math.round(c.getRed() * 255),
            Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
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
