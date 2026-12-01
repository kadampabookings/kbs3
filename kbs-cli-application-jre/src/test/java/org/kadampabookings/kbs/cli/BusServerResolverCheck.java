package org.kadampabookings.kbs.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * That every executable of this tool can resolve the server it was asked for.
 *
 * <h3>The failure this exists for</h3>
 *
 * <p>{@code BUS_SERVER_HOST} and its two companions reach the configuration through a {@code
 * VariablesResolver} declared by the EXECUTABLE. The terminal declared one; the window did not, and
 * nothing said so. The configuration fell back to its built-in {@code localhost:80}, and the first query
 * anybody ran came back with "the bus configuration resolved to ws://localhost:80 but wss://… was asked
 * for" — a message about a substitution plugin, for a fault that was a missing line in a webfx.xml.
 *
 * <p>That guard is why nothing worse happened: without it the window would have dialled localhost and
 * reported whatever it found under the name of the host it was asked about. The guard works. What was
 * missing is anything that notices the provider is absent BEFORE somebody runs a query.
 *
 * <h3>Why the files rather than the running process</h3>
 *
 * <p>The window's executable carries the JavaFX kit, so this suite — which is headless — cannot boot it to
 * ask. What it can do is read what the build declares, which is where the omission actually lived. Both
 * ends are checked: the {@code webfx.xml} a person edits, and the {@code module-info.java} that
 * {@code webfx update} generates from it, because a declaration that has not been regenerated is as absent
 * at runtime as one that was never written.
 *
 * @author Claude Code
 */
public final class BusServerResolverCheck {

    private static final String SPI = "dev.webfx.platform.substitution.var.spi.VariablesResolver";

    private static int pass, fail;

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args.length > 0 ? args[0] : ".");

        System.out.println("Every executable declares a resolver for the bus's server variables");
        String terminalXml = read(root.resolve("kbs3/kbs-cli-application-jre/webfx.xml"));
        String windowXml = read(root.resolve("kbs3/kbs-cli-application-openjfx/webfx.xml"));
        check("the terminal's webfx.xml declares one", terminalXml.contains(SPI));
        check("the window's webfx.xml declares one", windowXml.contains(SPI));

        System.out.println();
        System.out.println("And webfx update has been run, so the declaration exists at runtime too");
        String terminalModule = read(root.resolve("kbs3/kbs-cli-application-jre/src/main/java/module-info.java"));
        String windowModule = read(root.resolve("kbs3/kbs-cli-application-openjfx/src/main/java/module-info.java"));
        check("the terminal's module-info provides it", terminalModule.contains("provides " + SPI));
        check("the window's module-info provides it", windowModule.contains("provides " + SPI));

        System.out.println();
        System.out.println("Each answers its own question");
        // Not one shared class, and that is deliberate rather than a duplication nobody got round to
        // removing: the terminal answers from --server and the CURRENT slot, memoised because a one-shot
        // command is about exactly one server; the window answers from the slot its picker holds, live,
        // because it outlives any one query. See KbsCliUiVariablesResolver for the longer version.
        check("the terminal's is KbsCliVariablesResolver",
              terminalXml.contains("org.kadampabookings.kbs.cli.KbsCliVariablesResolver"));
        check("the window's is KbsCliUiVariablesResolver",
              windowXml.contains("org.kadampabookings.kbs.cli.ui.KbsCliUiVariablesResolver"));

        System.out.println();
        System.out.println("BusServerResolverCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static String read(Path path) throws IOException {
        return Files.exists(path) ? Files.readString(path) : "";
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }
}
