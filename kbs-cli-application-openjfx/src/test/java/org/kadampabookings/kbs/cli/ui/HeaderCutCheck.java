package org.kadampabookings.kbs.cli.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.lang.reflect.Method;
import java.util.List;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.call;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.field;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.wordsIn;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * A painted header stays inside its own column.
 *
 * <h3>Why this check exists</h3>
 *
 * <p>Because the window drew headers over one another for as long as it has painted them, and nothing
 * noticed until a read asked for enough fields at once. Reported by Bruno, 2026-12-17: a read of Person
 * on staging, twenty-six columns, and every name in the header row drawn through its neighbours —
 * {@code abcNames}, {@code accountPerson} and {@code accountPersonRevokedDate} in one smear.
 *
 * <p>The cause is an asymmetry that is easy to be wrong about, so it is measured rather than assumed
 * (HeaderProbe, 2026-12-17): JavaFX clips a table CELL itself, hanging a rectangle the width of the
 * column on every one, and a header made of plain TEXT truncates itself with an ellipsis. A header made
 * of NODES is neither clipped nor truncated by anything — it is drawn at the width of its own words,
 * centred, so it spills out of BOTH ends of its column. That is why this check asserts three separate
 * things about one header: that the box will go narrow, that what will not fit is clipped, and that the
 * cut says it is a cut.
 *
 * <p>The last of those is not decoration. {@code accountPerson} is a real field of Person and so is
 * {@code accountPersonRevokedDate}: a silent cut does not merely hide the rest of a name, it shows a
 * DIFFERENT name that the class really has, and nothing on screen says which one this column is.
 *
 * @author Claude Code
 */
public class HeaderCutCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("HeaderCutCheck", HeaderCutCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Method headerText = KbsCliUiApplication.class.getDeclaredMethod("headerText", String.class,
                                                                        String.class);
        headerText.setAccessible(true);

        section("1. A header asks for no more room than its column has");
        Region header = (Region) headerText.invoke(app, "accountPersonRevokedDate", null);
        HBox words = wordsIn(header);
        double natural = words.prefWidth(-1);
        check("the words do know how wide they would like to be: " + natural, natural > 60);
        // THE BUG, IN ONE LINE. An HBox will not go below the width of the words in it unless it is
        // told it may, so the box stayed `natural` wide whatever the column had become, and everything
        // in it was drawn there.
        check("but they will go as narrow as they are told", words.minWidth(-1) == 0);
        check("and so will the box around them", header.minWidth(-1) == 0);
        header.resize(60, 20);
        header.layout();
        check("told 60, the words are 60 wide: " + words.getWidth(),
              Math.abs(words.getWidth() - 60) < 1);

        section("2. What will not fit is clipped, and clipped to the column");
        Rectangle room = (Rectangle) words.getClip();
        check("the words are clipped at all", room != null);
        check("to no more than the column: " + room.getWidth(), room != null && room.getWidth() <= 60);
        check("and down the whole height of the header: " + (room == null ? "-" : room.getHeight()),
              room != null && room.getHeight() == header.getHeight());

        section("3. A cut name says it was cut");
        Text mark = mark(header);
        check("there is a mark, and it is shown", mark != null && mark.isVisible());
        // READ OFF A LABEL on both sides: what is being asserted is that the two readings of one answer
        // cut a header the same way, not that either of them uses any particular string.
        check("it is the mark a plain header would have used: " + (mark == null ? "-" : mark.getText()),
              mark != null && new Label().getEllipsisString().equals(mark.getText()));
        check("the two together still fit the column, so neither is drawn over the other",
              mark != null && room != null && room.getWidth() + mark.prefWidth(-1) <= 60.5);
        // HALF A LETTER IS A DIFFERENT LETTER. A clip is a rectangle and knows nothing about letters,
        // so at an arbitrary edge it slices the straddling glyph down the middle: `organization.name`
        // came out as `organizatic` and `bookedCount` as `bookec`, each reading as a name that exists.
        // Found by opening the window on 2027-01-02, not by this check, which is why it is here now.
        //
        // SWEPT, because whether any ONE width cuts mid-glyph is an accident of the name and the font:
        // written against 60 alone this passed on the broken build, 60 happening to fall where a
        // letter ended. The negative control underneath is what the sweep is for.
        int tried = 0, whole = 0, sliced = 0, flush = 0;
        for (double wide = 40; wide <= 180; wide += 3) {
            header.resize(wide, 20);
            header.layout();
            if (!mark.isVisible())
                continue;
            tried++;
            double stop = room.getWidth(), edge = wide - mark.prefWidth(-1);
            if (WindowCheckSupport.betweenLetters(words, stop)
                && WindowCheckSupport.nothingMoreFits(words, stop, edge))
                whole++;
            if (Math.abs(mark.getLayoutX() + mark.getTranslateX() - (words.getLayoutX() + stop)) < 1)
                flush++;
            if (!WindowCheckSupport.betweenLetters(words, edge))
                sliced++;
        }
        check("cut at " + tried + " widths, and at every one the clip lands where a letter ends"
              + " with nothing more that would have fitted: " + whole, tried > 20 && whole == tried);
        check("and at every one the mark begins where the clip stops: " + flush, flush == tried);
        check("while the edge it used to stop at would have sliced one at " + sliced + " of them",
              sliced > 0);
        header.resize(60, 20);
        header.layout();

        section("4. A cut name starts at its own beginning");
        // CENTRED, a name too long for its column loses its first letters as well as its last --
        // which is what the screenshot showed: names cut at both ends, running into each other.
        check("so the words range left while they are cut: " + words.getAlignment(),
              words.getAlignment() == Pos.CENTER_LEFT);

        section("5. A header that fits is left exactly as it was");
        header.resize(natural + 40, 20);
        header.layout();
        check("nothing is marked", mark != null && !mark.isVisible());
        check("nothing is clipped away: " + (room == null ? "-" : room.getWidth()),
              room != null && room.getWidth() >= natural);
        // A header sits in the middle of its column, painted or plain. The two readings differing here
        // would be a difference that has nothing to do with colour.
        check("and the words are back in the middle, where a header sits: " + words.getAlignment(),
              words.getAlignment() == Pos.CENTER);

        section("6. And in the window, with more columns than there is room for");
        Class<?> resultType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Class<?> viewType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView");
        Method show = KbsCliUiApplication.class.getDeclaredMethod("show", viewType, resultType);
        show.setAccessible(true);
        Object view = call(app, "targetView", false);
        // THE SHAPE OF THE READ THAT WAS REPORTED: one class, every field of it, in a window no wider
        // than it was. The names are Person's own, and two of them are the pair a silent cut confuses.
        String[] asked = {"id", "abcNames", "accountPerson", "accountPersonRevokedDate",
                          "addressDeprecatedDate", "admin1Name", "admin2Name", "birthdate",
                          "cityGeonameid", "cityLatitude", "cityLongitude", "cityName"};
        String[] row = new String[asked.length];
        java.util.Arrays.fill(row, "—");
        Object wide = resultType.getDeclaredMethod("withEntities", List.class).invoke(
            resultType.getDeclaredConstructor(String[].class, List.class, String.class)
                .newInstance(new Object[]{asked, List.<String[]>of(row), "a wide read"}),
            List.of());
        check("the fixture counts as a reading of fields, or nothing below is painted at all",
              (boolean) call(wide, "fieldHeaders"));
        show.invoke(app, view, wide);
        TableView<?> grid = (TableView<?>) field(view, "table");
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        grid.resize(420, 200);
        grid.applyCss();
        grid.layout();
        int cut = 0, spilling = 0, unclipped = 0;
        StringBuilder widths = new StringBuilder();
        for (Object each : grid.getColumns()) {
            TableColumn<?, ?> column = (TableColumn<?, ?>) each;
            HBox painted = wordsIn(column.getGraphic());
            if (painted == null) {
                spilling++;                      // a header with no words at all is a failure too
                continue;
            }
            widths.append((int) painted.getWidth()).append('/').append((int) column.getWidth()).append(' ');
            if (painted.getWidth() > column.getWidth() + 1)
                spilling++;
            Rectangle clip = (Rectangle) painted.getClip();
            if (clip == null || clip.getWidth() > column.getWidth() + 1)
                unclipped++;
            if (painted.prefWidth(-1) > painted.getWidth() + 0.5)
                cut++;
        }
        check("twelve columns in " + (int) grid.getWidth() + "px: most headers are cut (" + cut + ")",
              cut >= 6);
        check("and not one of them is drawn wider than the column it belongs to — " + widths,
              spilling == 0);
        check("each is clipped, and clipped no wider than its column", unclipped == 0);
    }

    /** The cut mark of a painted header: the one piece of it that is not one of the name's words. */
    private static Text mark(Node header) {
        HBox words = wordsIn(header);
        if (header instanceof Parent parent)
            for (Node child : parent.getChildrenUnmodifiable())
                if (child != words && child instanceof Text found)
                    return found;
        return null;
    }
}
