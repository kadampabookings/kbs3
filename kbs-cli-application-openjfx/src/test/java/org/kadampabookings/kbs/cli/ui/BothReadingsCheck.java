package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlResult;
import dev.webfx.stack.db.query.QueryResultBuilder;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

import java.lang.reflect.Method;

import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.check;
import static org.kadampabookings.kbs.cli.ui.WindowCheckSupport.section;

/**
 * Both readings of one answer: that every path builds them, and that the toggle follows.
 *
 * <h3>Why this check exists</h3>
 *
 * <p>Because the pair was added to the signed-in path and the anonymous one was left as it was, so
 * the Raw toggle was dead for every read with no session -- on the tier this window exists to probe,
 * and the one where what the server actually SENT is most worth seeing. Nothing failed; the button
 * was simply grey, which looks like a button with nothing to offer.
 *
 * <p>So the two paths share one builder now, and what is asserted here is the builder's promises:
 * a mappable answer has two readings and an unmappable one has exactly one, both notes say who
 * asked, and the toggle is live when and only when there is something to swap to.
 *
 * @author Claude Code
 */
public class BothReadingsCheck {

    public static void main(String[] args) {
        WindowCheckSupport.run("BothReadingsCheck", BothReadingsCheck::checks);
    }

    private static void checks() throws Exception {
        KbsCliUiApplication app = new KbsCliUiApplication();
        Stage stage = new Stage();
        app.start(stage);
        stage.show();

        Class<?> resultType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$Result");
        Class<?> viewType = Class.forName("org.kadampabookings.kbs.cli.ui.KbsCliUiApplication$ResultView");
        Method both = KbsCliUiApplication.class.getDeclaredMethod("bothReadings", DqlResult.class, String.class,
            DqlEntityTable.Table.class, boolean.class, String.class);
        both.setAccessible(true);
        Method show = KbsCliUiApplication.class.getDeclaredMethod("show", viewType, resultType);
        show.setAccessible(true);

        QueryResultBuilder rows = QueryResultBuilder.create(2, new String[]{"id", "name"});
        rows.setValue(0, 0, 1);
        rows.setValue(0, 1, "Akanishta Centre");
        rows.setValue(1, 0, 2);
        rows.setValue(1, 1, "Atisha Centre");
        DqlResult answer = new DqlResult(rows.build());

        section("An answer nothing can map has ONE reading, and says it is the raw one");
        Object alone = both.invoke(app, answer, "select id,name from Organization", null, false, ", read with NO session");
        check("it is marked as the raw reading", (boolean) call(alone, "rawReading"));
        // An aggregate is not an entity. There is nothing to toggle to, and the toggle has to say so
        // rather than offer a swap that would redraw the same rows.
        check("and carries no alternate to swap to", call(alone, "alternate") == null);
        check("the note says who asked: " + call(alone, "note"),
              ((String) call(alone, "note")).contains("read with NO session"));
        check("and that it is the raw result set",
              ((String) call(alone, "note")).contains("raw result set"));

        section("An answer that maps has TWO, paired both ways");
        DqlEntityTable.Table entities = DqlEntityTable.of(
            org.kadampabookings.kbs.cli.config.KbsDataSource.ID,
            "select id,name from Organization", rows.build(), false);
        // IF THIS IS NULL THE SECTION PROVES NOTHING, so it is asserted rather than branched on: a
        // check that quietly takes the other path when its fixture fails is a check that passes.
        check("the model maps this statement, so there is a second reading to pair", entities != null);
        Object paired = both.invoke(app, answer, "select id,name from Organization", entities, false, ", read with NO session");
        check("the one on top is NOT the raw reading", !(boolean) call(paired, "rawReading"));
        Object alternate = call(paired, "alternate");
        check("it carries the raw one as its alternate", alternate != null);
        check("and THAT one is marked raw", (boolean) call(alternate, "rawReading"));
        // BOTH notes, because the toggle swaps which is on screen and a row count that forgot who
        // asked is a number somebody will misattribute to the caller in the header.
        check("both notes say who asked",
              ((String) call(paired, "note")).contains("read with NO session")
              && ((String) call(alternate, "note")).contains("read with NO session"));
        check("the client reading says so in its note: " + call(paired, "note"),
              ((String) call(paired, "note")).contains("as a client draws them"));

        section("The DQL-runtime stamp reaches both, a mode that changes compilation not being invisible");
        Object stamped = both.invoke(app, answer, "select id,name from Organization", entities, true, "");
        check("the client reading is stamped",
              ((String) call(stamped, "note")).contains("DQL runtime"));
        check("and so is the raw one",
              ((String) call(call(stamped, "alternate"), "note")).contains("DQL runtime"));
        check("a run that claims nothing says nothing",
              !((String) call(paired, "note")).contains("DQL runtime"));

        section("The toggle is live when there is something to swap to, and dead when there is not");
        javafx.scene.control.CheckMenuItem raw =
            (javafx.scene.control.CheckMenuItem) WindowCheckSupport.field(app, "rawReadingItem");
        ToggleButton drawn = (ToggleButton) WindowCheckSupport.field(app, "tableShape");
        Object view = WindowCheckSupport.call(app, "targetView", false);
        show.invoke(app, view, paired);
        check("a paired answer offers the raw reading", !raw.isDisable() && !drawn.isDisabled());
        show.invoke(app, view, alone);
        // The same tab, now showing an answer with one reading: the pair travels with the result, so
        // a tab cannot inherit a second reading from whatever it held before.
        // SHAPE AND READING ARE SEPARATE NOW. A grid is still a grid when it is the raw one, so the
        // Table segment stays live; what goes dead is the tick, because there is no other reading to
        // tick TO. Ticked and dead together is the honest pair: this is what you are looking at, and
        // there is nothing else to look at.
        check("an answer with one reading keeps its grid", !drawn.isDisabled());
        check("and the tick says so while offering nothing", raw.isDisable() && raw.isSelected());
    }

    private static Object call(Object record, String component) throws Exception {
        Method accessor = record.getClass().getDeclaredMethod(component);
        accessor.setAccessible(true);
        return accessor.invoke(record);
    }
}
