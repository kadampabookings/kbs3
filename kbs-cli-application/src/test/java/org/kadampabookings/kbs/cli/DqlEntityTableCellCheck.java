package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.QueryResult;
import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.orm.domainmodel.DataSourceModel;
import dev.webfx.stack.orm.datasourcemodel.service.DataSourceModelService;
import dev.webfx.stack.orm.dql.sqlcompiler.sql.SqlCompiled;
import dev.webfx.stack.orm.entity.Entity;
import dev.webfx.stack.orm.entity.EntityList;
import dev.webfx.stack.orm.entity.EntityStore;
import dev.webfx.stack.orm.entity.query_result_to_entities.QueryResultToEntitiesMapper;
import dev.webfx.stack.orm.expression.Expression;
import dev.webfx.stack.orm.expression.terms.Select;
import org.kadampabookings.kbs.cli.config.KbsDataSource;

/**
 * A computed field draws the value, whichever end of the wire computed it.
 *
 * <h3>The bug this exists for</h3>
 *
 * <p>{@code select price_balance from Document limit 1} drew an EMPTY cell, while the same rows shown raw
 * held the answer: {@code 164477 | 0}. Told the client has no DQL runtime, the server compiles the field
 * into {@code t1.price_net-t1.price_deposit as price_balance} and sends the answer; the mapping puts it on
 * the entity; and the table then threw it away by recomputing the expression from terminals that were
 * never fetched. Turn the DQL runtime ON and the same statement drew 0, because then the terminals ARE
 * what arrives — so the feature that made the second mode reachable is what made the first one's failure
 * visible.
 *
 * <p>It drew correctly whenever the statement happened to select the terminals too, which is why this
 * survived: {@code select siteOrd from DocumentLine} was blank and {@code select siteOrd, site.ord ...}
 * was not, and the difference looks like noise until you know what to look for.
 *
 * <h3>Why the fixtures are shaped like this</h3>
 *
 * <p>Two columns in one mode and three in the other, because that is what each mode actually sends — the
 * two-column row is the one measured on staging. A fixture of the wrong width would not test the rule, it
 * would test the mapper's behaviour when asked for a column that is not there, which is a different
 * question and one that already has its own answer (a warning, and nulls).
 *
 * @author Claude Code
 */
public final class DqlEntityTableCellCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        DataSourceModel model = DataSourceModelService.getDataSourceModel(KbsDataSource.ID);
        // Without this nothing below means anything: of() returns null for an unresolved model, every
        // assertion would read "no table", and a check that reported that as a pass would be worse than
        // no check. The two boot lines above are what make it resolve.
        check("the domain model resolved — otherwise every assertion here is vacuous", model != null);
        if (model == null) {
            report();
            return;
        }

        String statement = "select price_balance from Document limit 1";

        section("The server computed it (no DQL runtime — this tool's ordinary mode)");
        // The row the server actually sent for this statement, read off staging as super: id, then the
        // computed balance.
        QueryResult sent = row(164477, 0);
        String drawn = cell(DqlEntityTable.of(KbsDataSource.ID, statement, sent, false));
        check("the cell holds what the server worked out: " + quoted(drawn), "0".equals(drawn));
        // The premise, demonstrated rather than asserted from memory: the entity cannot work this field
        // out, and the table must therefore not ask it to.
        check("while evaluating the expression on the entity yields nothing, which is what drew the blank",
            evaluated(model, statement, sent, true) == null);

        section("The client would have to compute it (DQL runtime claimed)");
        // Same statement, the other shape: id and the two terminals, 120 - 45.
        QueryResult terminals = row(164477, 120, 45);
        String computed = cell(DqlEntityTable.of(KbsDataSource.ID, statement, terminals, true));
        check("the cell holds what the entity works out: " + quoted(computed), "75".equals(computed));
        // Compared as text, not as Integer: what evaluate() returns here is a number of whatever type
        // the arithmetic produced, and pinning that type would be asserting something this check does
        // not care about and does not own.
        Object worked = evaluated(model, statement, terminals, false);
        check("and here the expression IS evaluable, so the fallback is doing the work: "
              + worked + " (" + (worked == null ? "null" : worked.getClass().getSimpleName()) + ")",
            "75".equals(String.valueOf(worked)));

        section("An identity is named, not spelled out by a debugger");
        // ID[Organization:242] is EntityId's own toString. It reached the grid, the CLI's printed
        // table and the delimited export, while the explorer two inches away said `Organization 242`
        // about the SAME object -- one window with two spellings for one thing.
        String ids = "select id,name from Organization limit 1";
        QueryResult organization = row(242, "A Centre");
        DqlEntityTable.Table named = DqlEntityTable.of(KbsDataSource.ID, ids, organization, false);
        check("the identity reads as a person reads it: " + quoted(named.cells()[0][0]),
            "Organization 242".equals(named.cells()[0][0]));
        check("and nothing of EntityId's own spelling survives",
            !named.cells()[0][0].contains("ID[") && !named.cells()[0][0].contains(":"));
        check("a value beside it is untouched: " + quoted(named.cells()[0][1]),
            "A Centre".equals(named.cells()[0][1]));

        section("Which cells those are is recorded, not left to be guessed from the text");
        // `Organization 242` is a perfectly ordinary thing for a text column to hold, so a reader that
        // recognised identities by their shape would be identifying a thing by what it resembles.
        check("the identity is marked as one", named.isReference(0, 0));
        check("and the name beside it is not", !named.isReference(0, 1));
        check("out of range answers false rather than throwing, as everything here does",
            !named.isReference(9, 0) && !named.isReference(0, 9) && !named.isReference(-1, -1));
        check("a table built without marks says no cell names anything",
            !new DqlEntityTable.Table(named.headers(), named.cells()).isReference(0, 0));

        section("A group is several values in one cell");
        // The compiler asks the database for the terms it needs, not for the field list: this group's
        // two members arrive in columns 2 and 4, with the join keys that reach them in 1 and 3. Both
        // facts were measured, and both bit — a fixture built on the field list put the members
        // nowhere, and one that left the keys empty had no Country to read a name off, so the group
        // came back empty while the statement and the code were both right.
        QueryResultBuilder spread = QueryResultBuilder.create(1, 5);
        spread.setValue(0, 0, 242);
        spread.setValue(0, 1, 77);                  // the country this organization is in
        spread.setValue(0, 2, "United Kingdom");
        spread.setValue(0, 3, 5);                   // the continent that country is in
        spread.setValue(0, 4, "Europe");
        DqlEntityTable.Table grouped = DqlEntityTable.of(KbsDataSource.ID,
            "select id,country.(name, continent.name) from Organization", spread.build(), false);
        check("the table read as entities at all", grouped != null);
        DqlEntityTable.Value group = grouped == null ? null : grouped.value(0, 1);
        check("the group is marked as one", group != null
              && group.kind() == DqlEntityTable.Value.Kind.GROUP);
        check("and reads as its members, joined: " + quoted(group == null ? null : group.text()),
              group != null && "United Kingdom · Europe".equals(group.text()));
        check("nothing of an array's own spelling survives",
              group != null && !group.text().contains("[L") && !group.text().contains("@"));
        check("each member is kept, with its own kind",
              group != null && group.parts() != null && group.parts().length == 2
              && "United Kingdom".equals(group.parts()[0].text())
              && "Europe".equals(group.parts()[1].text()));
        check("a group is not an identity and not a number",
              grouped != null && !grouped.isReference(0, 1) && !grouped.isNumber(0, 1));

        section("A member inside a group keeps its own kind");
        QueryResultBuilder inner = QueryResultBuilder.create(1, 5);
        inner.setValue(0, 0, 242);
        inner.setValue(0, 1, "A Centre");
        inner.setValue(0, 2, 77);
        inner.setValue(0, 3, 77);
        inner.setValue(0, 4, "United Kingdom");
        DqlEntityTable.Table withId = DqlEntityTable.of(KbsDataSource.ID,
            "select name,country.(id, name) from Organization", inner.build(), false);
        DqlEntityTable.Value mixed = withId == null ? null : withId.value(0, 1);
        check("the identity member is named as an identity: "
              + quoted(mixed == null || mixed.parts() == null ? null : mixed.parts()[0].text()),
              mixed != null && mixed.parts() != null
              && mixed.parts()[0].kind() == DqlEntityTable.Value.Kind.IDENTITY
              && "Country 77".equals(mixed.parts()[0].text()));
        check("while the name beside it is an ordinary value",
              mixed != null && mixed.parts()[1].kind() == DqlEntityTable.Value.Kind.OTHER);
        check("and the cell reads as both: " + quoted(mixed == null ? null : mixed.text()),
              mixed != null && "Country 77 · United Kingdom".equals(mixed.text()));

        section("An absent member is left out, not punctuated in");
        QueryResultBuilder sparse = QueryResultBuilder.create(1, 3);
        sparse.setValue(0, 0, 242);
        sparse.setValue(0, 1, 77);
        sparse.setValue(0, 2, "United Kingdom");
        DqlEntityTable.Table partial = DqlEntityTable.of(KbsDataSource.ID,
            "select id,country.(name, continent.name) from Organization", sparse.build(), false);
        DqlEntityTable.Value oneOf = partial == null ? null : partial.value(0, 1);
        // A country with no continent recorded must not read "United Kingdom · ".
        check("no dangling separator: " + quoted(oneOf == null ? null : oneOf.text()),
              oneOf != null && "United Kingdom".equals(oneOf.text()));
        check("but the absent member is still recorded, so its absence is knowable",
              oneOf != null && oneOf.parts() != null && oneOf.parts().length == 2
              && oneOf.parts()[1].text().isEmpty());
        check("and the printed cell says the same as the value",
              partial != null && "United Kingdom".equals(partial.cells()[0][1]));

        section("A table is still a table");
        DqlEntityTable.Table table = DqlEntityTable.of(KbsDataSource.ID, statement, sent, false);
        check("one column, headed by what was asked for",
            table != null && table.headers().length == 1 && "price_balance".equals(table.headers()[0]));
        check("and one row of it", table != null && table.cells().length == 1);
        report();
    }

    /** The value the entity can work out on its own, which is what the table used to draw. */
    private static Object evaluated(DataSourceModel model, String statement, QueryResult result,
                                    boolean compileExpressions) {
        Select<?> select = model.parseSelect(statement);
        SqlCompiled compiled = model.compileSelect(select, compileExpressions);
        EntityList<Entity> entities = QueryResultToEntitiesMapper.mapQueryResultToEntities(
            result, compiled.getQueryMapping(), EntityStore.create(model), "check");
        Expression<?> field = select.getFields().getExpressions()[0];
        return entities.isEmpty() ? null : entities.get(0).evaluate((Expression) field);
    }

    private static QueryResult row(Object... values) {
        QueryResultBuilder builder = QueryResultBuilder.create(1, values.length);
        for (int c = 0; c < values.length; c++)
            builder.setValue(0, c, values[c]);
        return builder.build();
    }

    private static String cell(DqlEntityTable.Table table) {
        return table == null || table.cells().length == 0 ? null : table.cells()[0][0];
    }

    private static String quoted(String value) {
        return value == null ? "(no table)" : "\"" + value + "\"";
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }

    private static void report() {
        System.out.println();
        System.out.println("DqlEntityTableCellCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
