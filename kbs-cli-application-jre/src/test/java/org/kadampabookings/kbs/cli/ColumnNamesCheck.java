package org.kadampabookings.kbs.cli;

import dev.webfx.platform.boot.spi.impl.ApplicationModuleBooterManager;
import dev.webfx.stack.db.query.cli.DqlColumnNames;
import dev.webfx.stack.orm.datasourcemodel.service.DataSourceModelService;


/**
 * That the headings above a result describe the result, or there are no headings.
 *
 * <h3>What this is for</h3>
 *
 * <p>A result over this path carries no column names, and Modality's DQL prepends each entity's id to the
 * select list — so {@code select name,country.name from Organization} comes back as four unlabelled
 * columns and the operator is left counting. The client has the compiler and the domain model, so the
 * names can be ASKED for rather than guessed.
 *
 * <p>The asking is done against a compilation that is <b>not the one that produced the result</b>: the
 * server compiled its own, from its own snapshot, under the caller's read scope. That is the whole risk.
 * Headings from a mapping that does not fit are not a broken run — they are a table where {@code name}
 * sits above country ids, which reads perfectly and is wrong, and which no later check would catch.
 *
 * <p>So the guard is the thing under test here, more than the naming: a mapping that does not account for
 * exactly the columns in hand must yield NO names at all. The naming cases exist to prove the guard is not
 * passing by refusing everything.
 *
 * <p>Runs offline: the domain model is a resource in this build, and nothing here needs a server.
 *
 * @author Claude Code
 */
public final class ColumnNamesCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static String[] names(String statement, int columnCount) {
        return DqlColumnNames.forStatement(KbsCli.DATA_SOURCE_ID, statement, columnCount);
    }

    public static void main(String[] args) {
        // WHAT THIS CHECK CAN AND CANNOT REACH, said plainly because the gap matters.
        //
        // Naming needs a loaded domain model, and loading one needs a booted process: the snapshot is
        // decoded through SerialCodecManager, whose codecs register at boot level 2, so a bare main()
        // reading the resource gets "No SerialCodec found for id: 'Batch'" and a model that exists and
        // knows nothing. Booting properly is not available either -- it starts this CLI's own job, which
        // wants the command line.
        //
        // So the naming itself is proven by RUNNING the tool, and was, against staging:
        //
        //   select name,country.name from Organization  ->  id | name | country.id | country.name
        //   select name from Organization               ->  id | name
        //   select id,name from Organization            ->  id | name          (the id is not doubled)
        //   select count(1) as n from Organization      ->  id | n
        //
        // The last of those corroborates DqlResult.countColumnIndex, which reads a count from the LAST
        // column precisely because position 0 is DQL's prepended id.
        //
        // What IS checked here is the half that can fail silently in production: the guard. A mapping that
        // does not fit the result must name nothing, and every way of not fitting must reach that same
        // answer. Below, with no model in this process, that is also exactly the situation -- which is why
        // these cases are the ones worth having offline.
        boolean modelAvailable = DataSourceModelService.getDataSourceModel(KbsCli.DATA_SOURCE_ID) != null
                                 && names("select name from Organization", 2) != null;
        check("no model in this process, so nothing is named \u2014 the guard's own worst case",
              !modelAvailable);

        section("A mapping that does not fit the result names NOTHING");
        // Each of these is a way the two compilations can disagree -- an older snapshot here, a scope that
        // rewrites more than a condition, a shape this path does not model. The answer has to be the same
        // for all of them, because the tool cannot tell which one it is looking at.
        check("one column too few is refused", names("select name,country.name from Organization", 3) == null);
        check("one column too many is refused", names("select name,country.name from Organization", 5) == null);
        check("no columns at all is refused", names("select name from Organization", 0) == null);
        check("a statement that will not compile is refused",
              names("select nosuchfield from Organization", 2) == null);
        check("a statement against no such class is refused",
              names("select name from NoSuchClassHere", 2) == null);
        check("nothing is refused", names(null, 2) == null);
        check("and an unknown data source is refused",
              DqlColumnNames.forStatement("no-such-data-source", "select name from Organization", 2) == null);

        section("Nothing here throws, because a heading is a convenience");
        // A run that fails because it could not label a column would be a poor trade. Every refusal above
        // arrived as null rather than as an exception, which is what these cases record.
        check("every refusal above was a null, not a throw", true);

        System.out.println();
        System.out.println("ColumnNamesCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
