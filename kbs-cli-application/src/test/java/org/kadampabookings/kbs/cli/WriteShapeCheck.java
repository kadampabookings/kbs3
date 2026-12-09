package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.StatementShape;
import dev.webfx.stack.db.query.cli.StatementShape.Shape;
import dev.webfx.stack.db.query.cli.StatementShape.Verb;
import dev.webfx.stack.db.query.cli.WritePreview;
import dev.webfx.stack.orm.domainmodel.DomainModel;
import one.modality.base.shared.services.domainmodel.ModalityDomainModelProvider;

/**
 * A write taken apart by the real parser, and the read that lists the rows it would change.
 *
 * <h3>Why this one needs the model and the sibling check does not</h3>
 *
 * <p>{@code StatementShapeCheck} in {@code webfx-stack-db-query-cli} covers the half that works without a
 * model — the first-word fallback, and the rewrite built from a shape given to it. Everything here needs
 * the snapshot: whether {@code Document} resolves, how a where round-trips, and above all <b>which
 * {@code $n} a where actually binds</b>, which is a question about the parsed expression and not about
 * its text. The model loads in this module because the codecs that decode the snapshot are booted first.
 *
 * <h3>The case the whole preview exists for</h3>
 *
 * <p>A range, a subquery and a disjunction are each refused by the server as naming no rows — measured on
 * 2026-12-09 against the real rules, not read off the code. The preview is what turns one of those into a
 * statement the server will take: the condition is run as a read, the ids come back, and the write is
 * sent bound to exactly those ids. So the three refused shapes are checked here as the ones that must
 * produce a usable probe, rather than as curiosities.
 *
 * <p>None of this is enforcement and none of it is reported to the server. The server classifies the
 * statement it receives, from the statement.
 *
 * @author Claude Code
 */
public final class WriteShapeCheck {

    private static int pass, fail;
    private static DomainModel model;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        model = new ModalityDomainModelProvider().loadDomainModel(
            one.modality.base.shared.services.datasourcemodel.ModalityDataSourceModelProvider
                .MODALITY_DATA_SOURCE_ID).result();
        check("the domain model snapshot loaded", model != null);
        if (model == null) {
            finish();
            return;
        }

        section("A write taken apart");
        Shape update = shape("update Document set confirmed=true where event=2044");
        check("the verb is read from the parse, not from the first word", update.verb() == Verb.UPDATE);
        check("and it says so", update.fromParser());
        check("the entity", "Document".equals(update.entity()));
        check("no alias where none was written", update.alias() == null);
        check("the set clause", "confirmed=true".equals(update.setClause()));
        check("the where", "event=2044".equals(update.where()));

        Shape aliased = shape("update Document d set d.confirmed=true where d.event=2044 and d.cancelled=false");
        check("an alias is kept", "d".equals(aliased.alias()));
        check("and target() writes it back where a statement needs it",
              "Document d".equals(aliased.target()));
        check("a two-part where round-trips whole",
              "d.event=2044 and d.cancelled=false".equals(aliased.where()));

        Shape delete = shape("delete Document where ref>100");
        check("a delete is a delete", delete.verb() == Verb.DELETE);
        check("and carries no set clause", delete.setClause() == null);

        Shape insert = shape("insert Document set event=2044, ref=1");
        check("an insert is an insert", insert.verb() == Verb.INSERT);
        check("and has no where to name rows with", insert.where() == null);

        Shape unbounded = shape("update Document set confirmed=true");
        check("an update with no where keeps a NULL where, not 'true'", unbounded.where() == null);

        Shape read = shape("select id from Document where event=2044");
        check("a select is a read", read.verb() == Verb.SELECT);
        check("and is not taken apart, because nothing asks a read these questions",
              read.entity() == null && read.where() == null);
        check("a CTE query is a read too",
              shape("with d as (select id from Document) select id from d").verb() == Verb.SELECT);

        section("The probe, on the three shapes the server refuses as naming no rows");
        // Each of these passes bindsAnyRows' test for NOTHING: a range is not an equality, a subquery is
        // not a value list, a disjunction is neither. Measured 2026-12-09 by running the real policies.
        check("a range yields a probe",
              "select id from Document where ref>100".equals(probe("delete Document where ref>100")));
        check("a subquery yields a probe, carried whole",
              "select id from Document where id in (select document from DocumentLine where id=5)"
                  .equals(probe("delete Document where id in (select document from DocumentLine where id=5)")));
        check("a disjunction yields a probe",
              "select id from Document where ref>100 or ref<10"
                  .equals(probe("update Document set confirmed=true where ref>100 or ref<10")));
        check("and so does an ordinary bounded write, which did not need one",
              "select id from Document where event=2044"
                  .equals(probe("update Document set confirmed=true where event=2044")));

        section("Positional values: an index into one array, which has to arrive whole");
        WritePreview.Probe numberedFirst = probeOf("update Document set ref=$2 where event=$1",
                                                   new Object[]{2044, 7}, null);
        check("a where numbered from $1 can be probed", numberedFirst.isRunnable());
        check("and is given exactly the values it binds, no more",
              numberedFirst.parameters().length == 1
              && Integer.valueOf(2044).equals(numberedFirst.parameters()[0]));
        WritePreview.Probe gapped = probeOf("update Document set ref=$1 where event=$2",
                                            new Object[]{7, 2044}, null);
        check("a where that binds $2 while $1 is bound elsewhere cannot be probed",
              !gapped.isRunnable());
        check("and the refusal names the value it binds", gapped.refusal().contains("$2"));
        check("and says what to do about it rather than only what is wrong",
              gapped.refusal().contains("number the where's values $1 upwards"));
        WritePreview.Probe both = probeOf("update Document set confirmed=true where event=$1 and ref=$2",
                                          new Object[]{2044, 7}, null);
        check("a where binding both is given both", both.isRunnable()
              && both.parameters().length == 2);
        WritePreview.Probe short_ = probeOf("update Document set confirmed=true where event=$1 and ref=$2",
                                            new Object[]{2044}, null);
        check("a where binding more values than were supplied is refused", !short_.isRunnable());
        // A subquery's values are the where's values, because the probe carries the subquery with it. Miss
        // them and the probe is sent short of a value it binds -- which fails at the server rather than
        // here, and fails on the statement that was going to decide what gets written.
        WritePreview.Probe inSubquery = probeOf(
            "delete Document where id in (select document from DocumentLine where id=$1)",
            new Object[]{5}, null);
        check("a value bound inside a subquery counts as the where's",
              inSubquery.isRunnable() && inSubquery.parameters().length == 1);

        section("Named values travel by name, so the probe may carry them all");
        WritePreview.Probe named = probeOf("update Document set confirmed=true where event=:ev",
                                           new Object[]{2044}, new String[]{"ev"});
        check("a named where can be probed", named.isRunnable());
        check("the name is passed through", named.names() != null && named.names().length == 1);
        check("with its value", named.parameters().length == 1
              && Integer.valueOf(2044).equals(named.parameters()[0]));
        // The shape a set clause most often has: its own $1, and the where named. The probe must take the
        // named value and NOT the set clause's positional one, which it does not bind.
        WritePreview.Probe mixed = probeOf("update Document set ref=$1 where event=:ev",
                                           new Object[]{7, 2044}, new String[]{"ev"});
        check("a positional set clause beside a named where is probed on the named value alone",
              mixed.isRunnable() && mixed.parameters().length == 1
              && Integer.valueOf(2044).equals(mixed.parameters()[0]));

        section("A '$2' inside a literal is text, which is why the parse is asked and not the text");
        // The assertion that makes collecting from the expression tree worth it rather than scanning the
        // where's characters: a scanner sees $2, concludes the where binds it, and refuses a statement
        // that binds nothing at all.
        WritePreview.Probe literal = probeOf("update Document set confirmed=true where request='costs $2'",
                                             new Object[0], null);
        check("a where whose only '$2' is inside a string binds nothing", literal.isRunnable());
        check("and is run with no values", literal.parameters().length == 0);

        section("Bound to the rows that were listed");
        String bounded = WritePreview.boundTo(shape("delete Document where ref>100"),
                                              java.util.List.of("11", "12", "13"));
        check("the refused shape becomes one that names its rows",
              "delete Document where id in (11, 12, 13)".equals(bounded));
        check("and the bounded statement parses, so it is a statement and not a string",
              parses(bounded));
        String boundedUpdate = WritePreview.boundTo(
            shape("update Document d set d.confirmed=true where d.ref>100 or d.ref<10"),
            java.util.List.of("11"));
        check("an update keeps its set clause and its alias",
              "update Document d set d.confirmed=true where id in (11)".equals(boundedUpdate));
        check("and parses too", parses(boundedUpdate));

        section("The rewrite is offered only when the where accounts for EVERY value bound");
        // THE REWRITE CAN CREATE THE VERY GAP THE PROBE REFUSES. A runnable probe says the where binds
        // $1..$k with nothing missing; it says nothing about the set clause. Replace that where by an id
        // list and a set clause binding $2 is left referring to $2 alone -- with the array still having
        // to arrive whole up to index 2, so $1 is supplied and used by nothing, which postgres cannot
        // type. Renumbering it would mean editing DQL as text, and `set note='costs $2'` is why this
        // file exists. So the rewrite is withheld and the operator is told to write the values in.
        Shape setBinds = shape("update Document set confirmed=$2 where ref>$1");
        check("the PROBE is happy: the where binds $1 and nothing is missing from it",
              WritePreview.probeFor(setBinds, new Object[]{1, true}, null).isRunnable());
        String withheld = WritePreview.rewriteRefusal(setBinds, new Object[]{1, true}, null);
        check("but the rewrite is withheld: " + withheld, withheld != null);
        check("and it says where the other value is, which is what the operator has to move: " + withheld,
              withheld != null && withheld.contains("set clause"));
        check("a write whose values are ALL in its where may be rewritten",
              WritePreview.rewriteRefusal(shape("update Document set confirmed=true where ref>$1"),
                                          new Object[]{100}, null) == null);
        check("and so may one that binds nothing at all",
              WritePreview.rewriteRefusal(shape("delete Document where ref>100"),
                                          new Object[0], null) == null);
        check("two in the where and two supplied is still all of them",
              WritePreview.rewriteRefusal(shape("delete Document where ref>$1 and ref<$2"),
                                          new Object[]{10, 100}, null) == null);
        // UNPROBED, and said so rather than left looking covered: `bind` asks QueryParameters.ofWrite
        // rather than .of for a write, and the two answer the SAME count and the same problem -- the
        // difference is that .of tries a select compiler first and logs a red parse error for a
        // statement that is valid. There is no behaviour to assert, so there is no mutant to catch.
        check("a statement with no where at all has nothing to re-aim",
              WritePreview.rewriteRefusal(shape("update Document set confirmed=true"),
                                          new Object[0], null) != null);

        finish();
    }

    private static Shape shape(String dql) {
        return StatementShape.shapeOf(model.parseStatement(dql));
    }

    private static WritePreview.Probe probeOf(String dql, Object[] parameters, String[] names) {
        return WritePreview.probeFor(shape(dql), parameters, names);
    }

    private static String probe(String dql) {
        WritePreview.Probe probe = WritePreview.probeFor(shape(dql), new Object[0], null);
        return probe.isRunnable() ? probe.statement() : "REFUSED: " + probe.refusal();
    }

    private static boolean parses(String dql) {
        try {
            return dql != null && model.parseStatement(dql) != null;
        } catch (RuntimeException notDql) {
            return false;
        }
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }

    private static void finish() {
        System.out.println();
        System.out.println("WriteShapeCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
