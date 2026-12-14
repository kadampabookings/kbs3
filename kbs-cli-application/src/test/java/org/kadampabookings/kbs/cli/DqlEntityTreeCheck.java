package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.db.query.cli.DqlEntityTree;
import dev.webfx.stack.orm.datasourcemodel.service.DataSourceModelService;
import dev.webfx.stack.orm.domainmodel.DataSourceModel;
import org.kadampabookings.kbs.cli.config.KbsDataSource;

import java.util.List;

/**
 * The answer walked as a graph: what the tree shows, and what it refuses to pretend.
 *
 * <h3>The fixture is the shape the compiler really produces</h3>
 *
 * <p>Measured, not imagined. {@code select id,name,country.name from Organization} compiles to
 * {@code select t1.id, t1.name, t1.country_id, j2.name from organization as t1 left join country j2},
 * so the row is FOUR columns and the third is a foreign key nobody selected — the join needs it, and
 * the compiler maps it back onto the near entity. That is why a dotted path is navigable at all, and
 * a fixture of the wrong width would be testing the mapper's behaviour when asked for a column that
 * is not there, which is a different question.
 *
 * <h3>What is actually at stake</h3>
 *
 * <p>Three states a reader must be able to tell apart, and only one of them is a value:
 * a field the query LOADED and found empty, a field it loaded and found filled, and a field it never
 * fetched. The third has no line in the tree. If it drew blank instead, the tree would be saying the
 * database holds nothing there — a claim this codebase has made by accident before, and the reason
 * {@code DqlEntityTable.cellValue} is written the way it is.
 *
 * @author Claude Code
 */
public final class DqlEntityTreeCheck {

    private static int pass, fail;

    private static final String STATEMENT = "select id,name,country.name from Organization";

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        DataSourceModel model = DataSourceModelService.getDataSourceModel(KbsDataSource.ID);
        // Without this nothing below means anything: of() returns null for an unresolved model and
        // every assertion would be about an empty list.
        check("the domain model resolved — otherwise every assertion here is vacuous", model != null);
        if (model == null) {
            report();
            return;
        }

        QueryResultBuilder sent = QueryResultBuilder.create(2, 4);
        sent.setValue(0, 0, 242);                    // t1.id
        sent.setValue(0, 1, "A Centre");             // t1.name
        sent.setValue(0, 2, 77);                     // t1.country_id — never selected, always sent
        sent.setValue(0, 3, "United Kingdom");       // j2.name
        sent.setValue(1, 0, 232);                    // a row whose country is null, which is the
        sent.setValue(1, 1, "Another Centre");       // case that separates 'empty' from 'not fetched'
        DqlEntityTable.Table table = DqlEntityTable.of(KbsDataSource.ID, STATEMENT, sent.build(), false);
        check("the result maps to entities at all", table != null && table.entities() != null);
        if (table == null || table.entities() == null) {
            report();
            return;
        }

        List<DqlEntityTree.Node> rows = DqlEntityTree.rootsOf(table);
        System.out.println("\n--- One line per row, opening onto the object its cells were drawn from");
        check("two rows, two lines", rows.size() == 2);
        DqlEntityTree.Node first = rows.get(0);
        check("a row is named by its class and key: " + first.label(),
              "Organization 242".equals(first.label()));
        // Its name is on the left, so the right says what is INSIDE it instead -- the one thing a
        // collapsed line otherwise hides. Only the scalars: leaving the links out is what stops a
        // preview from needing a preview.
        check("and previews itself on the right: " + first.value(),
              "name: 'A Centre'".equals(first.value()));
        check("it knows it is a row, not a field", first.row() && !first.link());
        check("and it opens", first.expandable());

        System.out.println("\n--- Under a row: every field the query loaded, and only those");
        List<DqlEntityTree.Node> fields = first.children();
        // WHAT IT HOLDS, THEN WHAT IT POINTS AT. The top of the list answers "what is this row" and
        // the bottom "what is it attached to" -- the two questions anybody opens a row to ask.
        check("plain fields first, foreign ones after: " + labels(fields),
              "name, country".equals(labels(fields)));
        // THE ROW'S IDENTITY IS NOT A FIELD. The primary key arrives by its own column index, outside
        // the column mappings, so it is never 'loaded' — and showing it as a child would put the row's
        // name underneath the row, where a reader would take it for an attribute of something else.
        check("the id is the row's name, not a field beneath it", !labels(fields).contains("id"));

        System.out.println("\n--- A field nobody asked for is marked as such");
        DqlEntityTree.Node name = fields.get(0);
        DqlEntityTree.Node country = fields.get(1);
        check("only the foreign one reads as a link", country.link() && !name.link());
        // WHAT IT IS, AND WHAT IS INSIDE IT, kept apart. The name belongs beside the field that
        // leads to it, so the value column can say only what the far end holds.
        check("it names what it points at: " + country.target(),
              "Country 77".equals(country.target()));
        check("and previews what is inside it: " + country.value(),
              "name: 'United Kingdom'".equals(country.value()));
        check("a line that points nowhere names nothing", name.target().isEmpty());
        // 'France' and France answer different questions when the value is 0, null or empty, and a
        // preview is exactly where there is no room to say which.
        check("a string is quoted inside a preview", "'United Kingdom'".equals(
            country.children().get(0).preview()));
        check("the statement named `name`", name.asked());
        // The whole point of the mark. `country` was never selected; the join needed the foreign key
        // and the compiler mapped it home. The same mechanism carries a class's display group, which
        // is how special-category fields reach a client that only asked for a name.
        check("`country` arrived unasked, and says so", !country.asked());
        check("it is still a real link", country.expandable());

        System.out.println("\n--- Following a link is a lookup in the store, never a query");
        List<DqlEntityTree.Node> ofCountry = country.children();
        check("the foreign entity holds exactly what the path fetched: " + labels(ofCountry),
              "name".equals(labels(ofCountry)));
        check("its value came through the join: " + ofCountry.get(0).value(),
              "United Kingdom".equals(ofCountry.get(0).value()));
        check("and the statement named it, by its dotted path",
              ofCountry.get(0).asked() && "country.name".equals(ofCountry.get(0).path()));

        System.out.println("\n--- Loaded-and-empty is NOT the same as never-fetched");
        List<DqlEntityTree.Node> second = rows.get(1).children();
        // The mapper sets a null foreign key on the near entity (the column is there, the answer is
        // empty) but SKIPS every column reached through that join. So `country` is a line saying null,
        // and `country.name` has no line at all. Drawn the same way, a reader would conclude the
        // country has no name.
        check("a null foreign key is loaded and empty: " + labels(second),
              "name, country".equals(labels(second)));
        DqlEntityTree.Node missing = second.get(1);
        check("it reads as empty, not as a value", missing.empty() && "null".equals(missing.value()));
        check("a link that leads nowhere does not open", !missing.expandable());
        check("nor does it read as a link", !missing.link());
        check("and the field behind it is absent, not blank", ofCountry.size() == 1
              && missing.children().isEmpty());

        System.out.println("\n--- A link the query never followed shows no arrow");
        // MEASURED, not imagined: `select id,organization from Event` compiles to
        // t1.id, t1.organization_id, j2.id, j2.type_id, j2.name -- a bare foreign key always joins and
        // pulls the foreign class's DISPLAY GROUP. That group names Organization.type, so the mapper
        // creates an OrganizationType purely to be the far end of a link and sets nothing on it. An
        // arrow there would open onto an empty object, which is the one thing an object browser must
        // not do: it would read as "this type has no fields" rather than "nobody fetched them".
        QueryResultBuilder viaDisplayGroup = QueryResultBuilder.create(1, 5);
        viaDisplayGroup.setValue(0, 0, 2000);       // t1.id
        viaDisplayGroup.setValue(0, 1, 242);        // t1.organization_id
        viaDisplayGroup.setValue(0, 2, 242);        // j2.id
        viaDisplayGroup.setValue(0, 3, 7);          // j2.type_id — nobody asked for this
        viaDisplayGroup.setValue(0, 4, "A Centre"); // j2.name
        DqlEntityTable.Table deep = DqlEntityTable.of(KbsDataSource.ID,
            "select id,organization from Event", viaDisplayGroup.build(), false);
        check("the two-hop fixture maps", deep != null && deep.entities() != null);
        List<DqlEntityTree.Node> event = DqlEntityTree.rootsOf(deep).get(0).children();
        check("the event holds its organization: " + labels(event), "organization".equals(labels(event)));
        List<DqlEntityTree.Node> organization = event.get(0).children();
        // The display group's own fields, none of them named by the statement. This is the tree making
        // visible what no other view in this window shows: a select that fetched more than it asked for.
        check("the display group came too, unasked: " + labels(organization),
              "name, type".equals(labels(organization))
              && organization.stream().noneMatch(DqlEntityTree.Node::asked));
        // The group sends j2.id as well, and it is NOT a line here: a primary key is an entity's
        // identity and never enters its field map, so it is the far end's name rather than something
        // hanging off it -- the same rule that keeps a row's own id out of the row's children.
        check("a key is still an identity, even arriving through a join",
              !labels(organization).contains("id"));
        DqlEntityTree.Node type = organization.get(1);
        check("the far end is named beside the field: " + type.target(),
              "OrganizationType 7".equals(type.target()));
        // Named, but with nothing to preview -- the mapper created it only to be the far end of a link.
        check("and has nothing to show inside it", type.value().isEmpty());
        check("but it opens onto nothing, so it does not open", !type.expandable());
        check("and it is not empty either — it is a link", !type.empty());

        System.out.println("\n--- A preview that would run past its column is cut");
        QueryResultBuilder wide = QueryResultBuilder.create(1, 7);
        wide.setValue(0, 0, 18);
        wide.setValue(0, 1, "Akshobya Kadampa Buddhist Centre - Calgary");
        wide.setValue(0, 2, "1234 Kensington Road Northwest");
        wide.setValue(0, 3, "T2N 3P6");
        wide.setValue(0, 4, "Calgary");
        wide.setValue(0, 5, "+1 403 555 0100");
        DqlEntityTable.Table many = DqlEntityTable.of(KbsDataSource.ID,
            "select id,name,street,postCode,cityName,phone from Organization", wide.build(), false);
        check("the wide fixture maps", many != null && many.entities() != null);
        DqlEntityTree.Node wideRow = DqlEntityTree.rootsOf(many).get(0);
        check("it holds more than fits", wideRow.scalars().size() > wideRow.previewed().size());
        check("so the preview says it was cut: " + wideRow.value(), wideRow.value().endsWith(", …"));
        // ONE LIST, TWO RENDERINGS. Everything the preview names is a field this object really holds,
        // in the order the tree would open them -- not a separate formatting of its own that could
        // drift from what a click reveals.
        check("and everything in it is a field of this object",
              wideRow.previewed().stream().allMatch(node -> wideRow.scalars().contains(node)));

        report();
    }

    private static String labels(List<DqlEntityTree.Node> nodes) {
        return nodes.stream().map(DqlEntityTree.Node::label).reduce((a, b) -> a + ", " + b).orElse("");
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }

    private static void report() {
        System.out.println();
        System.out.println("DqlEntityTreeCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
