package org.kadampabookings.kbs.cli.ui;

import dev.webfx.platform.boot.spi.impl.ApplicationModuleBooterManager;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * What a check of the WINDOW needs that an ordinary check does not: a JavaFX toolkit, and a process that
 * has booted far enough to hold the domain model.
 *
 * <h3>Not a check</h3>
 *
 * <p>The name ends in {@code Support}, deliberately. {@code scripts/checks/read-scope-ui/run.sh} runs every
 * compiled class whose name ends in {@code Check}, which is how a check written in a new package cannot be
 * forgotten; a helper that ended in {@code Check} would be "run" as an empty one and counted among the
 * passes. {@code SessionCacheCheckSupport} next door is named for the same reason.
 *
 * <h3>Headless, and why it is Monocle rather than a flag</h3>
 *
 * <p>JavaFX 25 ships no headless glass platform — there is no {@code com/sun/glass/ui/headless} in the jar
 * and {@code -Dglass.platform=Headless} dies at toolkit startup. {@code org.testfx:openjfx-monocle:21.0.2}
 * supplies one in pure Java, selected by two system properties the runner passes and nothing here names, so
 * no pom and no module declaration is touched by it. When the forks move to JavaFX 26 (JDK-8324941), the
 * migration is to drop Monocle from the runner and pass {@code -Dglass.platform=headless}; nothing in this
 * file changes. The whole of it is in {@code docs/guides/headless-javafx-checks.md}.
 *
 * <h3>Boot before the toolkit</h3>
 *
 * <p>{@link ApplicationModuleBooterManager#initialize()} runs the MODULE booters and not the application
 * jobs — so it costs about 6 ms, registers the serial codecs, and does not start the CLI's own job, which
 * would take the process and want a command line. Without it the model loads, knows nothing, and
 * {@code DomainClass} lists come back EMPTY rather than failing: a check would then assert happily about
 * zero roots.
 *
 * @author Claude Code
 */
public final class WindowCheckSupport {

    private WindowCheckSupport() {}

    private static int passed, failed;

    /** One assertion, reported either way, because a check that only speaks when it fails hides its scope. */
    public static void check(String why, boolean ok) {
        if (ok)
            passed++;
        else
            failed++;
        System.out.println((ok ? "  ok   " : "  FAIL ") + why);
    }

    /** A heading, so a failure can be read back to the question it belongs to. */
    public static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    /** A body that may throw, because almost everything a window check touches declares something. */
    public interface Body {
        void run() throws Exception;
    }

    /**
     * Takes the application-launch booter out of the boot before it can run.
     *
     * <p>THE SUITE'S FLAKE, and it was a real one: roughly one JVM in forty wedged before printing a
     * single assertion, so about a third of full runs lost a check — a different check each time, which
     * is what kept it looking like a bad check rather than a bad harness.
     *
     * <p>Two things were starting the JavaFX toolkit in the same process. {@code initialize()} boots
     * every registered module, and {@code WebFxKitLauncherModuleBooter} — boot level
     * APPLICATION_LAUNCH_LEVEL — answers by spawning a thread that calls {@code Application.launch()},
     * the real application, which nothing here wants. The checks start the toolkit themselves on the
     * line below. Whoever lost the race left the launcher parked on {@code LauncherImpl}'s latch with
     * the FX thread idle and nothing to wake it: a thread dump at 25s showed exactly that, two latches
     * waiting and an application thread with an empty queue.
     *
     * <p>So the booter is removed rather than raced. A check harness has no business launching the
     * application, and nothing in these checks touches {@code WebFxKitLauncher}.
     *
     * <p>Loudly, if the field is ever renamed. The alternative is a harness that quietly goes back to
     * losing a check in every third run, which took a 25-second SIGQUIT and forty JVMs to find once.
     */
    private static void dropApplicationLaunchBooter() {
        String owner = "dev.webfx.platform.boot.spi.impl.ApplicationModuleBooterManager";
        try {
            java.lang.reflect.Field field = Class.forName(owner).getDeclaredField("moduleBooters");
            field.setAccessible(true);
            List<?> booters = (List<?>) field.get(null);
            boolean removed = booters.removeIf(booter ->
                booter instanceof dev.webfx.platform.boot.spi.ApplicationModuleBooter named
                && "webfx-kit-launcher".equals(named.getModuleName()));
            if (!removed)
                throw new IllegalStateException(
                    "no webfx-kit-launcher booter to remove — if WebFX stopped registering it the"
                    + " guard can go, but check first that nothing launches the application behind"
                    + " these checks, because that is what used to hang one JVM in forty");
        } catch (ReflectiveOperationException | ClassCastException cannot) {
            throw new IllegalStateException(
                "could not reach " + owner + ".moduleBooters to drop the application-launch booter."
                + " Until it is reachable again these checks race WebFX for the toolkit and roughly"
                + " one JVM in forty hangs before printing anything", cannot);
        }
    }

    /**
     * Boots, starts the toolkit, runs the body ON the FX application thread, and exits with the tally.
     *
     * <p>Exits the process itself: {@code Platform.startup} leaves a non-daemon FX thread, so a check that
     * simply returned from {@code main} would hang the suite rather than report it.
     */
    public static void run(String name, Body body) {
        ApplicationModuleBooterManager.setBootLogging(false);
        dropApplicationLaunchBooter();
        ApplicationModuleBooterManager.initialize();
        CountDownLatch up = new CountDownLatch(1);
        Platform.startup(up::countDown);
        int exit;
        try {
            up.await();
            CountDownLatch done = new CountDownLatch(1);
            Platform.runLater(() -> {
                try {
                    body.run();
                } catch (Throwable broke) {
                    broke.printStackTrace();
                    failed++;
                } finally {
                    done.countDown();
                }
            });
            done.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            failed++;
        } finally {
            System.out.println();
            System.out.println(name + ": " + passed + " passed, " + failed + " failed");
            exit = failed > 0 ? 1 : 0;
            Platform.exit();
        }
        System.exit(exit);
    }

    // ---------------------------------------------------------------- reading the scene graph

    /**
     * Whether two marks were drawn from the same SVG paths — how a check tells a padlock from a circle,
     * and an OPEN padlock from a shut one.
     *
     * <p>Shape and colour are two separate statements in {@code VisibilityMark} (the shape is what the
     * declaration says, the colour whether the measurement agrees), so a check that compared only colours
     * would pass on a window that drew one glyph for everything.
     */
    public static boolean sameShape(Node a, Node b) {
        return svgOf(a).equals(svgOf(b));
    }

    /**
     * The colour a glyph was DRAWN in — the stroke of its first path.
     *
     * <p>Stroke and not fill: {@code Icons} outlines everything here and leaves the fill null, so a
     * check reading {@code getFill} would read null off a correctly coloured icon and off a wrong one
     * alike.
     */
    public static javafx.scene.paint.Paint inkOf(Node node) {
        List<javafx.scene.shape.SVGPath> paths = new ArrayList<>();
        collectPaths(node, paths);
        return paths.isEmpty() ? null : paths.get(0).getStroke();
    }

    private static void collectPaths(Node node, List<javafx.scene.shape.SVGPath> into) {
        if (node instanceof javafx.scene.shape.SVGPath path)
            into.add(path);
        if (node instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable())
                collectPaths(child, into);
    }

    /** Every SVG path inside a node, in draw order. */
    public static List<String> svgOf(Node node) {
        List<String> paths = new ArrayList<>();
        collect(node, paths);
        return paths;
    }

    private static void collect(Node node, List<String> into) {
        if (node instanceof javafx.scene.shape.SVGPath path)
            into.add(path.getContent());
        if (node instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable())
                collect(child, into);
    }


    /**
     * Whether a clip of this width would cut BETWEEN two letters rather than through one.
     *
     * <p>Measured here from scratch, with a ruler of this check's own, so that it says nothing about
     * HOW the window arrived at the width — only whether the width it arrived at falls where a letter
     * ends. A clip is a rectangle and knows nothing about letters; left at an arbitrary edge it slices
     * the straddling glyph down the middle, and half a letter reads as a different letter
     * ({@code bookedCount} as {@code bookec}, a {@code B} as an {@code E}).
     *
     * <p>True when the width lands past the last piece, or in the gap between two of them.
     */
    public static boolean betweenLetters(javafx.scene.layout.HBox words, double stop) {
        for (Node child : words.getChildren()) {
            javafx.geometry.Bounds where = child.getBoundsInParent();
            if (where.getMaxX() <= stop + 0.3)
                continue;                       // this piece is shown whole
            if (where.getMinX() >= stop - 0.3)
                return true;                    // and this one is not shown at all
            if (!(child instanceof javafx.scene.text.Text written))
                return false;                   // a piece that is not letters, cut in half
            javafx.scene.text.Text ruler = new javafx.scene.text.Text();
            ruler.setFont(written.getFont());
            String said = written.getText();
            for (int letters = 0; letters <= said.length(); letters++) {
                ruler.setText(said.substring(0, letters));
                if (Math.abs(where.getMinX() + ruler.getLayoutBounds().getWidth() - stop) < 0.3)
                    return true;
            }
            return false;
        }
        return true;
    }


    /**
     * Whether a cut at this width kept everything that would have fitted inside that edge.
     *
     * <p>The companion to {@link #betweenLetters}, and the half that says the cut is not merely LEGAL
     * but RIGHT. Landing on a letter's end is satisfied just as well by showing nothing at all, or by
     * dropping a whole piece the moment one of its letters will not fit — both of which hide text
     * there was room for, and a mutation run found that both passed a check which only asked about
     * the boundary.
     *
     * <p>Asked as a property rather than by working the answer out a second way: is there ANY letter's
     * end after the cut and still inside the edge? If there is, more would have fitted.
     */
    public static boolean nothingMoreFits(javafx.scene.layout.HBox words, double stop, double edge) {
        javafx.scene.text.Text ruler = new javafx.scene.text.Text();
        for (Node child : words.getChildren()) {
            javafx.geometry.Bounds where = child.getBoundsInParent();
            if (where.getMinX() > edge + 0.3)
                break;
            if (!(child instanceof javafx.scene.text.Text written)) {
                if (where.getMaxX() > stop + 0.3 && where.getMaxX() <= edge + 0.3)
                    return false;
                continue;
            }
            ruler.setFont(written.getFont());
            String said = written.getText();
            for (int letters = 1; letters <= said.length(); letters++) {
                ruler.setText(said.substring(0, letters));
                double ends = where.getMinX() + ruler.getLayoutBounds().getWidth();
                if (ends > stop + 0.3 && ends <= edge + 0.3)
                    return false;
            }
        }
        return true;
    }

    /**
     * The row of coloured words inside a painted header or a group cell.
     *
     * <p>NOT THE GRAPHIC ITSELF since 2026-12-17, and not only for headers since 2027-01-02: both are
     * handed to the control wrapped in a {@code CutToFit}, which holds them to the room there is and
     * draws the cut mark over the end. A check that reads the graphic's own children finds that mark
     * and no words at all — which is exactly how four checks failed when group cells were wrapped.
     * Given the words themselves it returns them, so a caller need not know which it has.
     */
    public static javafx.scene.layout.HBox wordsIn(Node graphic) {
        if (graphic instanceof javafx.scene.layout.HBox words)
            return words;
        return graphic == null ? null : firstChild(graphic, WindowCheckSupport::wordsIn);
    }

    /** The caller selector, found by the one item only it holds rather than by position. */
    public static ComboBox<?> callerCombo(Node node) {
        if (node instanceof ComboBox<?> box)
            for (Object item : box.getItems())
                if (KbsCliUiApplication.VISITOR_ITEM.equals(item))
                    return box;
        return firstChild(node, child -> callerCombo(child));
    }

    /** The editable server box — the only editable combo in the window. */
    public static ComboBox<?> serverCombo(Node node, ComboBox<?> notThis) {
        if (node instanceof ComboBox<?> box && box != notThis && box.isEditable())
            return box;
        return firstChild(node, child -> serverCombo(child, notThis));
    }

    /** The list of domain classes, found by what its items ARE. */
    public static ListView<?> classList(Node node) {
        if (node instanceof ListView<?> list)
            for (Object item : list.getItems())
                if (item instanceof dev.webfx.stack.orm.domainmodel.DomainClass)
                    return list;
        return firstChild(node, child -> classList(child));
    }

    /** The legend under the class list, found by what it says. */
    public static Label legend(Node node) {
        if (node instanceof Label label && label.getText() != null
            && label.getText().contains(" of ") && label.getText().contains("judged for"))
            return label;
        return firstChild(node, child -> legend(child));
    }

    private interface Finder<T> {
        T in(Node node);
    }

    private static <T> T firstChild(Node node, Finder<T> finder) {
        if (node instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable()) {
                T found = finder.in(child);
                if (found != null)
                    return found;
            }
        return null;
    }

    // ---------------------------------------------------------------- reaching into the window

    /** A private field of the application, because what is being checked is what it SHOWS, not its API. */
    public static Object field(Object on, String name) throws Exception {
        java.lang.reflect.Field field = on.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(on);
    }

    /**
     * A private method of the application, for the state a check cannot read off a field.
     *
     * <p>The cause is unwrapped on the way out: everything inside the window arrives as an
     * InvocationTargetException otherwise, and a check that reported that would be naming the
     * reflection rather than the thing that broke.
     */
    public static Object call(Object on, String name, Object... args) throws Exception {
        for (java.lang.reflect.Method method : on.getClass().getDeclaredMethods())
            if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                method.setAccessible(true);
                try {
                    return method.invoke(on, args);
                } catch (java.lang.reflect.InvocationTargetException wrapped) {
                    Throwable cause = wrapped.getCause();
                    throw cause instanceof Exception ? (Exception) cause : new RuntimeException(cause);
                }
            }
        throw new NoSuchMethodException(name + "/" + args.length + " on " + on.getClass().getSimpleName());
    }

    /**
     * A private STATIC of a window class — the marks and column indexes a check must not re-spell.
     *
     * <p>Read rather than copied: a check that wrote "✖" of its own would keep passing on the day
     * somebody changed the glyph, which is the one thing it is there to notice.
     */
    public static Object staticField(Class<?> on, String name) throws Exception {
        java.lang.reflect.Field field = on.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    /** Hands a panel the answers a run would have measured, so a check needs no server. */
    public static void set(Object on, String name, Object value) throws Exception {
        java.lang.reflect.Field field = on.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(on, value);
    }
}
