package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.QueryResult;
import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlEntityEdit;
import dev.webfx.stack.db.query.cli.DqlEntityTable;
import dev.webfx.stack.orm.datasourcemodel.service.DataSourceModelService;
import dev.webfx.stack.orm.domainmodel.DataSourceModel;
import org.kadampabookings.kbs.cli.config.KbsDataSource;

import java.util.List;

/**
 * What an edit session will and will not write.
 *
 * <p>The refusals matter more than the acceptances here. {@code Expression.setValue} has an empty
 * default body, so a column built on a function or a computed field takes a write and drops it in
 * silence — a window built on that would show an edited cell, submit nothing, and say nothing.
 *
 * @author Claude Code
 */
public final class DqlEntityEditCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        DataSourceModel model = DataSourceModelService.getDataSourceModel(KbsDataSource.ID);
        check("the domain model resolved — otherwise every assertion here is vacuous", model != null);
        if (model == null) {
            report();
            return;
        }

        section("What the database stores can be written; what it works out cannot");
        String statement = "select id,name,country.name,country.(id,name) from Organization";
        QueryResultBuilder sent = QueryResultBuilder.create(1, 5);
        sent.setValue(0, 0, 242);
        sent.setValue(0, 1, "A Centre");
        sent.setValue(0, 2, 77);
        sent.setValue(0, 3, 77);
        sent.setValue(0, 4, "United Kingdom");
        QueryResult rows = sent.build();
        DqlEntityTable.Table table = DqlEntityTable.of(KbsDataSource.ID, statement, rows, false);
        DqlEntityEdit edit = DqlEntityEdit.of(KbsDataSource.ID, statement, table);
        check("there is a session to edit in", edit != null);
        if (edit == null) {
            report();
            return;
        }
        check("a stored field is editable (name)", edit.editable(1));
        check("the key is not — it is what the update finds the row BY", !edit.editable(0));
        check("a group is not: there is no one field behind it", !edit.editable(3));
        check("a field across a link is, and writes to the thing it is on", edit.editable("country.name"));
        check("as is one two links out, which is how deep the graph gets opened",
              edit.editable("country.continent.name"));
        check("a link itself is not a value to type into", !edit.editable("country"));
        check("nor is a field nobody declared", !edit.editable("country.nope"));

        section("A refusal is a refusal, not a change nobody sent");
        DqlEntityEdit.Change onTheKey = edit.set(0, 0, "999");
        check("writing to the key is refused: " + onTheKey.problem(), !onTheKey.accepted());
        check("and says why in words a reader can act on",
              onTheKey.problem() != null && !onTheKey.problem().isEmpty());
        check("nothing is pending after a refusal — the silence is the bug being guarded against",
              !edit.hasChanges());

        section("A computed column is refused too");
        String computed = "select price_balance,ref from Document";
        QueryResultBuilder doc = QueryResultBuilder.create(1, 3);
        doc.setValue(0, 0, 164477);
        doc.setValue(0, 1, 0);
        doc.setValue(0, 2, 12345);
        DqlEntityTable.Table docs = DqlEntityTable.of(KbsDataSource.ID, computed, doc.build(), false);
        DqlEntityEdit docEdit = DqlEntityEdit.of(KbsDataSource.ID, computed, docs);
        check("there is a session for it", docEdit != null);
        if (docEdit != null) {
            check("price_balance is worked out, so it is not editable", !docEdit.editable(0));
            check("and writing to it is refused rather than dropped",
                  !docEdit.set(0, 0, "100").accepted() && !docEdit.hasChanges());
        }

        section("A change becomes a statement, and the statement is shown before it is sent");
        DqlEntityEdit.Change renamed = edit.set(0, 1, "B Centre");
        check("the change is taken: " + renamed.problem(), renamed.accepted());
        check("and reads back as what was stored: " + renamed.text(),
              "B Centre".equals(renamed.text()));
        check("the session now has something to send", edit.hasChanges());
        check("the cell now reads what was stored, without the answer underneath being touched",
              "B Centre".equals(edit.changedText(0, 1)));
        check("and its neighbour reads nothing of the sort", edit.changedText(0, 2) == null);
        check("the answer as READ is unchanged, which is what cancelling falls back to: "
              + table.cells()[0][1], "A Centre".equals(table.cells()[0][1]));
        List<String> preview = edit.preview();
        check("the preview holds one statement, not none and not several: " + preview.size(),
              preview.size() == 1);
        String only = preview.isEmpty() ? "" : preview.get(0);
        check("it is an update: " + firstLine(only), only.toLowerCase().startsWith("update"));
        check("of the table the row came from", only.toLowerCase().contains("organization"));
        check("carrying the typed value as a parameter, not spliced into the text",
              only.contains("B Centre") && only.contains("$1"));
        check("and the statement itself holds no value, only placeholders",
              !firstLine(only).contains("B Centre"));

        section("Cancel leaves the answer as it was read");
        edit.cancel();
        check("nothing is pending", !edit.hasChanges());
        check("no cell reads as changed", edit.changedText(0, 1) == null);
        check("and nothing is counted as waiting", edit.waitingCount() == 0);
        check("and the preview is empty", edit.preview().isEmpty());
        check("while the answer underneath still reads as it did: " + table.cells()[0][1],
              "A Centre".equals(table.cells()[0][1]));

        section("A value the field cannot hold is refused with a reason");
        String site = "select name,asksForPassport from Site";
        QueryResultBuilder sites = QueryResultBuilder.create(1, 3);
        sites.setValue(0, 0, 1671);
        sites.setValue(0, 1, "A Site");
        sites.setValue(0, 2, false);
        DqlEntityTable.Table siteTable = DqlEntityTable.of(KbsDataSource.ID, site, sites.build(), false);
        DqlEntityEdit siteEdit = DqlEntityEdit.of(KbsDataSource.ID, site, siteTable);
        check("there is a session for it", siteEdit != null);
        if (siteEdit != null) {
            DqlEntityEdit.Change nonsense = siteEdit.set(0, 1, "perhaps");
            check("a boolean will not take a word: " + nonsense.problem(), !nonsense.accepted());
            check("and the reason names what a boolean is",
                  nonsense.problem() != null && nonsense.problem().contains("true"));
            check("nothing pending after it", !siteEdit.hasChanges());
            check("while true is taken", siteEdit.set(0, 1, "true").accepted());
            check("as a boolean and not the word: " + siteEdit.preview().get(0),
                  siteEdit.preview().get(0).contains("true"));
        }

        section("An emptied cell clears the field rather than storing an empty string");
        DqlEntityEdit.Change cleared = edit.set(0, 1, "   ");
        check("it is taken", cleared.accepted());
        check("and reads as nothing: " + quoted(cleared.text()), "".equals(cleared.text()));
        check("the statement says null", edit.preview().get(0).contains("null"));

        section("A link that leads nowhere has nothing behind it to write to");
        // Dot.setValue does NOTHING when its left is null — the last silent no-op reachable here, and
        // the one that only shows up at runtime: the column is writable, this ROW is not.
        String linked = "select name,country.name from Organization";
        QueryResultBuilder noCountry = QueryResultBuilder.create(1, 4);
        noCountry.setValue(0, 0, 242);
        noCountry.setValue(0, 1, "A Centre");
        noCountry.setValue(0, 2, null);          // the join key: this organization has no country
        noCountry.setValue(0, 3, null);
        DqlEntityTable.Table orphan =
            DqlEntityTable.of(KbsDataSource.ID, linked, noCountry.build(), false);
        DqlEntityEdit orphanEdit = DqlEntityEdit.of(KbsDataSource.ID, linked, orphan);
        check("there is a session for it", orphanEdit != null);
        if (orphanEdit != null) {
            check("the COLUMN is writable — it is this row that is not",
                  orphanEdit.editable(1));
            DqlEntityEdit.Change nowhere = orphanEdit.set(0, 1, "Atlantis");
            check("and the write is refused: " + nowhere.problem(), !nowhere.accepted());
            check("naming the link that is empty",
                  nowhere.problem() != null && nowhere.problem().contains("country"));
            check("nothing is waiting", !orphanEdit.hasChanges() && orphanEdit.waitingCount() == 0);
            check("and the cell is not marked as changed", orphanEdit.changedText(0, 1) == null);
        }

        section("Two rows of one country are two views of ONE name");
        QueryResultBuilder shared = QueryResultBuilder.create(2, 4);
        shared.setValue(0, 0, 242); shared.setValue(0, 1, "A Centre");
        shared.setValue(0, 2, 77);  shared.setValue(0, 3, "United Kingdom");
        shared.setValue(1, 0, 156); shared.setValue(1, 1, "B Centre");
        shared.setValue(1, 2, 77);  shared.setValue(1, 3, "United Kingdom");
        DqlEntityTable.Table together =
            DqlEntityTable.of(KbsDataSource.ID, linked, shared.build(), false);
        DqlEntityEdit sharedEdit = DqlEntityEdit.of(KbsDataSource.ID, linked, together);
        check("there is a session for it", sharedEdit != null);
        if (sharedEdit != null) {
            check("the first row takes it", sharedEdit.set(0, 1, "Britain").accepted());
            check("and the second takes it too", sharedEdit.set(1, 1, "Albion").accepted());
            check("but it is ONE change, because it is one country: " + sharedEdit.waitingCount(),
                  sharedEdit.waitingCount() == 1);
            check("so both rows read the same name, which is what the database will hold: "
                  + sharedEdit.changedText(0, 1) + " / " + sharedEdit.changedText(1, 1),
                  "Albion".equals(sharedEdit.changedText(0, 1))
                  && "Albion".equals(sharedEdit.changedText(1, 1)));
            check("and one statement goes out, not two", sharedEdit.preview().size() == 1);
        }

        section("Writing back what is already there is not a change");
        QueryResultBuilder asIs = QueryResultBuilder.create(1, 3);
        asIs.setValue(0, 0, 242); asIs.setValue(0, 1, "A Centre"); asIs.setValue(0, 2, 51.5);
        String three = "select id,name,latitude from Organization";
        DqlEntityEdit quiet = DqlEntityEdit.of(KbsDataSource.ID, three,
            DqlEntityTable.of(KbsDataSource.ID, three, asIs.build(), false));
        check("there is a session for it", quiet != null);
        if (quiet != null) {
            // Opening a cell and pressing Enter sends the value straight back. It was being washed,
            // counted, and offered as a statement setting a column to what it already held.
            DqlEntityEdit.Change again = quiet.set(0, 1, "A Centre");
            check("it is taken, not refused: " + again.problem(), again.accepted());
            check("but nothing is waiting", !quiet.hasChanges() && quiet.waitingCount() == 0);
            check("the cell is not marked as changed", quiet.changedText(0, 1) == null);
            check("and there is no statement to send", quiet.preview().isEmpty());
            check("a number read back is the same number, whatever its Java type",
                  quiet.set(0, 2, "51.5").accepted() && quiet.waitingCount() == 0);

            check("a real change still counts", quiet.set(0, 1, "The Centre").accepted()
                  && quiet.waitingCount() == 1);
            DqlEntityEdit.Change back = quiet.set(0, 1, "A Centre");
            check("and typing it back takes it back: " + back.text(), back.accepted());
            check("nothing waits", quiet.waitingCount() == 0 && !quiet.hasChanges());
            check("the store forgot it too, so no statement would be sent",
                  quiet.preview().isEmpty());
            check("the cell reads the answer again", quiet.changedText(0, 1) == null);

            check("two changes, one taken back, leaves the other",
                  quiet.set(0, 1, "Second Try").accepted() && quiet.set(0, 2, "52.5").accepted()
                  && quiet.waitingCount() == 2);
            quiet.set(0, 2, "51.5");
            check("one waiting", quiet.waitingCount() == 1);
            check("and the one left is still there: " + quiet.changedText(0, 1),
                  "Second Try".equals(quiet.changedText(0, 1)));
            check("as one statement, which is the one still wanted",
                  quiet.preview().size() == 1 && quiet.preview().get(0).contains("name=$")
                  && !quiet.preview().get(0).contains("latitude"));
            quiet.cancel();
        }

        section("A preview numbers its placeholders, so a value can be matched to its column");
        QueryResultBuilder pair = QueryResultBuilder.create(1, 3);
        pair.setValue(0, 0, 242); pair.setValue(0, 1, "A Centre"); pair.setValue(0, 2, 51.5);
        DqlEntityEdit numbered = DqlEntityEdit.of(KbsDataSource.ID, three,
            DqlEntityTable.of(KbsDataSource.ID, three, pair.build(), false));
        check("there is a session for it", numbered != null);
        if (numbered != null) {
            numbered.set(0, 1, "The Centre");
            numbered.set(0, 2, "54.0");
            String one = numbered.preview().isEmpty() ? "" : numbered.preview().get(0);
            String head = one.split("\n")[0];
            check("the statement has no bare ? left to count: " + head, !head.contains("?"));
            check("its placeholders are numbered in the order they are bound: " + head,
                  head.indexOf("$1") < head.indexOf("$2") && head.indexOf("$2") < head.indexOf("$3"));
            check("one per value bound", head.contains("$3") && !head.contains("$4"));
            check("and the values below carry the same numbers: " + one.split("\n")[1],
                  one.contains("$1=") && one.contains("$2=") && one.contains("$3="));
            check("the key is still the last of them, as the where clause puts it",
                  one.contains("$3=242"));
            // AND IT IS THE STATEMENT ITSELF, not a spelling the preview puts over it. Generated
            // writes name their slots now, so what the server receives is what the dialog shows —
            // which is also what the SQL underneath has always used, generateParameterToken having
            // emitted $n for every dialect since before any of this.
            dev.webfx.stack.orm.entity.UpdateStore apart = dev.webfx.stack.orm.entity.UpdateStore
                .createAbove(DqlEntityTable.of(KbsDataSource.ID, three, pair.build(), false)
                             .entities().get(0).getStore());
            dev.webfx.stack.orm.entity.Entity writable = apart.updateEntity(
                DqlEntityTable.of(KbsDataSource.ID, three, pair.build(), false).entities().get(0));
            writable.setFieldValue("name", "The Centre");
            String onTheWire = apart.generateSubmitBatch().getArray()[0].getStatement();
            check("the statement sent is the numbered one: " + onTheWire,
                  onTheWire.contains("$1") && !onTheWire.contains("?"));
            numbered.cancel();
        }

        section("One statement for two rows says so, and names them");
        // The generator GROUPS changes that come out as the same statement, and hands it one batch
        // instead of a value per ?. Printed as $1 that read as a single value where there were four.
        QueryResultBuilder two = QueryResultBuilder.create(2, 2);
        two.setValue(0, 0, 242); two.setValue(0, 1, "A Centre");
        two.setValue(1, 0, 156); two.setValue(1, 1, "B Centre");
        String plain = "select name from Organization";
        DqlEntityEdit grouped =
            DqlEntityEdit.of(KbsDataSource.ID, plain,
                DqlEntityTable.of(KbsDataSource.ID, plain, two.build(), false));
        check("both rows take a new name",
              grouped.set(0, 0, "First").accepted() && grouped.set(1, 0, "Second").accepted());
        check("they are two changes, because they are two objects", grouped.waitingCount() == 2);
        check("sent as ONE statement", grouped.preview().size() == 1);
        String batched = grouped.preview().isEmpty() ? "" : grouped.preview().get(0);
        check("which says how many rows it carries: " + batched.replace("\n", " | "),
              batched.contains("2 rows"));
        check("and names each row's values", batched.contains("First, 242")
              && batched.contains("Second, 156"));
        check("without numbering them $1, which would not match the ?s",
              !batched.contains("$1=") && !batched.contains("Batch["));

        report();
    }

    private static String firstLine(String text) {
        int end = text.indexOf('\n');
        return end < 0 ? text : text.substring(0, end);
    }

    private static String quoted(String text) {
        return text == null ? "null" : "\"" + text + "\"";
    }

    private static void section(String title) {
        System.out.println("\n   ── " + title + " " + "─".repeat(Math.max(0, 76 - title.length())));
    }

    private static void check(String why, boolean ok) {
        if (ok) {
            pass++;
            System.out.println("  ok   " + why);
        } else {
            fail++;
            System.out.println("  FAIL " + why);
        }
    }

    private static void report() {
        System.out.println();
        System.out.println("DqlEntityEditCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
