package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.DomainModelDescription;
import dev.webfx.stack.db.query.cli.DomainModelDescription.ColumnOfClass;
import dev.webfx.stack.orm.domainmodel.DomainModel;
import one.modality.base.shared.services.domainmodel.ModalityDomainModelProvider;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The field sweep's plan, over the REAL domain model rather than a fixture.
 *
 * <p>{@link FieldSweepCheck} builds its own model, which is the right shape for pinning how the
 * planner behaves and the wrong one for asking what this build would actually send: a fixture carries
 * the classes somebody thought of. Two defects got through that way, and neither could have been found
 * in a fixture, because the fixture had no {@code MailAccount} in it.
 *
 * <p>Both were the same mistake. Selecting a foreign key BARE is compiled into the target class's
 * default foreign fields, so a statement reaches columns the planner never named — and the exclusions
 * are keyed on the columns it names. {@code MailAccount.smtpAccount} expands into {@code SmtpAccount}'s
 * {@code icon,username + '@' + host}, and {@code smtp_account.username} is one of the nine WATCHED
 * columns this tool promises never to read; sixteen more keys reach a staff-only {@code comment}. On a
 * server where those rules are merely watched there is no refusal to notice, so nothing in a run would
 * have said so — the tool would simply have spent the counts somebody is waiting to see stay still.
 *
 * <p>So the assertions here are over the whole plan and every flag combination, and they are about
 * what a statement SAYS rather than what it is answered. A key named as {@code <field>.id} cannot
 * expand whatever the target carries, which is why the shape is the protection and no rule in the tool
 * has to predict the compiler.
 *
 * @author Claude Code
 */
public final class FieldSweepModelCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(
            java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        Object dsId = one.modality.base.shared.services.datasourcemodel
            .ModalityDataSourceModelProvider.MODALITY_DATA_SOURCE_ID;
        DomainModel dm = new ModalityDomainModelProvider().loadDomainModel(dsId).result();
        check("the domain model snapshot loaded", dm != null);
        if (dm == null) {
            finish();
            return;
        }
        List<ColumnOfClass> model = DomainModelDescription.columnsOf(dsId);
        check("and it carries columns — " + model.size(), model.size() > 500);

        section("The path that defeated the watched-column exclusion is really in this model");
        // Named, so a model change that removes it fails this check rather than quietly retiring the
        // case. SmtpAccount's FOREIGN_FIELDS is `icon,username + '@' + host` (KBS2 system.script,
        // CLASS 58), and smtp_account.username is ClientReadSecrets.observeColumn.
        ColumnOfClass smtpAccount = model.stream()
            .filter(c -> "MailAccount".equals(c.entity()) && "smtpAccount".equals(c.field()))
            .findFirst().orElse(null);
        check("MailAccount.smtpAccount exists and is a foreign key to SmtpAccount",
              smtpAccount != null && "SmtpAccount".equals(smtpAccount.foreign()));
        check("smtp_account.username is watched, so reading it costs a count somebody reads",
              ColumnRules.watchedColumns().contains("smtp_account.username"));
        check("and the sweep does mean to ask about that key — it is not excluded by something else",
              FieldSweep.sweepable(model, false, false).stream()
                  .anyMatch(c -> "MailAccount.smtpAccount".equals(c.toString())));

        section("No statement this build would send names a foreign key bare");
        // THE ASSERTION THAT WOULD HAVE CAUGHT BOTH. Over the whole plan, every caller kind and every
        // flag -- not one column somebody picked.
        int keys = 0;
        for (boolean staff : List.of(false, true))
            for (boolean askStaffOnly : List.of(false, true)) {
                Set<String> bare = new TreeSet<>();
                int counted = 0;
                for (Map.Entry<String, List<FieldSweep.Step>> each
                     : FieldSweep.plan(model, null, staff, askStaffOnly).entrySet())
                    for (FieldSweep.Step step : each.getValue())
                        for (FieldSweep.Column column : step.columns())
                            if (column.isForeignKey()) {
                                counted++;
                                if (!step.dql().contains(column.field() + ".id"))
                                    bare.add(column.toString());
                            }
                keys = Math.max(keys, counted);
                check("staff=" + staff + " askStaffOnly=" + askStaffOnly + ": none of " + counted
                      + " foreign key(s) is named bare — " + bare, bare.isEmpty());
            }
        check("and there really are keys to get wrong — " + keys, keys > 100);

        section("No statement names a WATCHED column, by any caller, under any flag");
        for (boolean staff : List.of(false, true))
            for (boolean askStaffOnly : List.of(false, true)) {
                Set<String> reached = new TreeSet<>();
                for (Map.Entry<String, List<FieldSweep.Step>> each
                     : FieldSweep.plan(model, null, staff, askStaffOnly).entrySet())
                    for (FieldSweep.Step step : each.getValue())
                        for (FieldSweep.Column column : step.columns())
                            if (ColumnRules.watchedColumns().contains(column.key()))
                                reached.add(column.toString());
                check("staff=" + staff + " askStaffOnly=" + askStaffOnly + ": none named — " + reached,
                      reached.isEmpty());
            }

        section("The staff-only columns are named only when the run was told to ask them");
        for (boolean staff : List.of(false, true)) {
            Set<String> held = namedStaffOnly(model, staff, false);
            check("staff=" + staff + " by default: none named — " + held,
                  staff || held.isEmpty());
        }
        check("a verified back office names them, because for that caller the rule does not apply",
              !namedStaffOnly(model, true, false).isEmpty());
        check("and --ask-staff-only names them for a caller who is not staff, which is the opt-in",
              !namedStaffOnly(model, false, true).isEmpty());

        section("Every statement still returns no row");
        int statements = 0;
        for (Map.Entry<String, List<FieldSweep.Step>> each
             : FieldSweep.plan(model, null, false, false).entrySet())
            for (FieldSweep.Step step : each.getValue()) {
                statements++;
                String dql = step.dql();
                // `contains("limit")` would be wrong, and was: Filter.limitClause is a column, so a
                // substring test calls a correct statement a finding. The keyword is what matters.
                if (!dql.endsWith(" where id = -1") || dql.matches("(?s).*\\blimit\\s.*")) {
                    check(dql + " — asks for no row", false);
                    break;
                }
            }
        check(statements + " statement(s), every one of them `where id = -1`", statements > 0);

        section("And every one of them PARSES — the new key shape, asked of the real parser");
        // A SHAPE CHANGE HAS TO BE RUN, and this window could not: the tool's cached session had
        // expired and signing in is the operator's own password. The next best thing is not a
        // reading of the grammar -- it is the grammar. dm.parseStatement is the same parser the
        // client uses before it sends, so a statement that parses here is one the server receives.
        // `select document.id from Conversation where id = -1` was separately SERVED by staging on
        // 2026-12-08, so the shape is known good on the wire for a single key; what is proved here
        // is that it holds for all 120 statements, keys mixed in beside plain columns.
        int parsed = 0;
        for (Map.Entry<String, List<FieldSweep.Step>> each
             : FieldSweep.plan(model, null, false, false).entrySet())
            for (FieldSweep.Step step : each.getValue()) {
                if (!parses(dm, step.dql()))
                    check(step.dql() + " — parses", false);
                else
                    parsed++;
            }
        check(parsed + " statement(s) parsed against the real domain model", parsed == statements);
        check("and the parser would have said so otherwise",
              !parses(dm, "select fieldNobodyDeclared.id from Document where id = -1"));

        finish();
    }

    private static boolean parses(DomainModel dm, String dql) {
        try {
            return dm.parseStatement(dql) != null;
        } catch (RuntimeException e) {
            System.out.println("         " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return false;
        }
    }

    private static Set<String> namedStaffOnly(List<ColumnOfClass> model, boolean staff,
                                              boolean askStaffOnly) {
        Set<String> named = new TreeSet<>();
        for (Map.Entry<String, List<FieldSweep.Step>> each
             : FieldSweep.plan(model, null, staff, askStaffOnly).entrySet())
            for (FieldSweep.Step step : each.getValue())
                for (FieldSweep.Column column : step.columns())
                    if (ColumnRules.staffOnlyColumns().contains(column.key()))
                        named.add(column.toString());
        return named;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static void check(String what, boolean ok) {
        if (ok) {
            pass++;
            System.out.println("  ok   " + what);
        } else {
            fail++;
            System.out.println("  FAIL " + what);
        }
    }

    private static void finish() {
        System.out.println();
        System.out.println((fail == 0 ? "✓ " : "✗ ") + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private FieldSweepModelCheck() {
    }
}
