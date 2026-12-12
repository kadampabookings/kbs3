package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainModel;

import java.util.List;

/**
 * When a missing row stops a question, and when it must not.
 *
 * <h3>The run that produced this</h3>
 *
 * <p>A full sweep on staging on 2026-12-12 left 34 of 307 steps unanswered for want of a row the caller
 * could see. Twelve were INSERTS, and among them was INSERT AuthorizationSuperAdmin -- the precise write
 * {@code GrantTableWritePolicy} was written to stop, its header reading "any client could insert a
 * super-admin row naming its own person". The sweep could not ask the question the rule exists to
 * answer, because the caller could not already see a super-admin row, which a caller who is not a super
 * admin never can. The rule's whole subject was invisible to the instrument built to check it.
 *
 * <h3>The distinction being asserted</h3>
 *
 * <p>An update or delete AIMS at a row. Naming one that is not there asks a different question: a
 * row-scoped rule asked about an absent row can answer vacuously, and a vacuous allow recorded as an
 * allow is worse than no answer at all. Those two keep the requirement.
 *
 * <p>An insert creates its row. The id is only a plausible value for a foreign key, and
 * {@code WriteProbeFactory}'s own note said so from the first version: "for insert, any integer, since
 * the row is never kept". Requiring a visible row for it was a rule nothing had argued for.
 *
 * @author Claude Code
 */
public class SweepProbeCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(
            java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        DomainModel model = new one.modality.base.shared.services.domainmodel
            .ModalityDomainModelProvider().loadDomainModel(
                org.kadampabookings.kbs.cli.config.KbsDataSource.ID).result();
        check("the domain model loaded — without it every assertion below is vacuous", model != null);
        if (model == null) {
            report();
            return;
        }
        List<DomainClass> classes = WriteProbeFactory.classesOf(model);

        section("An insert is asked even when the caller can see no row");
        DomainClass superAdmin = classOf(classes, "AuthorizationSuperAdmin");
        check("the model still has AuthorizationSuperAdmin, the case this was found on",
              superAdmin != null);
        if (superAdmin != null) {
            WriteProbe insert = WriteProbeFactory.sweepProbe(superAdmin, WriteProbe.Verb.INSERT, null);
            check("INSERT AuthorizationSuperAdmin is asked with no visible row — the question"
                  + " GrantTableWritePolicy exists to answer", insert != null);
            check("and the statement is an insert on that table: "
                  + (insert == null ? "—" : insert.statement()),
                  insert != null && insert.statement().startsWith("insert AuthorizationSuperAdmin"));
            check("its companion still cannot succeed, so nothing it writes can be kept",
                  insert != null && insert.companionParameters() != null
                  && java.util.Arrays.asList(insert.companionParameters()).contains(WriteProbe.POISON));
        }

        section("An update or a delete still needs a row to aim at");
        // Not pedantry: a row rule asked about a row that is not there can answer vacuously, and this
        // tool records an allow as an allow.
        for (WriteProbe.Verb verb : new WriteProbe.Verb[]{WriteProbe.Verb.UPDATE, WriteProbe.Verb.DELETE})
            check(verb + " with no visible row is not asked at all",
                  WriteProbeFactory.sweepProbe(superAdmin, verb, null) == null);

        section("A visible row is used when there is one");
        DomainClass person = classOf(classes, "Person");
        if (person != null) {
            WriteProbe insert = WriteProbeFactory.sweepProbe(person, WriteProbe.Verb.INSERT, 4242);
            check("an insert given a real row uses it rather than the stand-in",
                  insert != null && java.util.Arrays.asList(insert.parameters()).contains(4242));
            WriteProbe delete = WriteProbeFactory.sweepProbe(person, WriteProbe.Verb.DELETE, 4242);
            check("and so does a delete",
                  delete != null && java.util.Arrays.asList(delete.parameters()).contains(4242));
        }

        section("The stand-in id is one no row will ever have");
        check("it is Postgres' int4 ceiling: " + WriteProbeFactory.UNBOUND_ID,
              WriteProbeFactory.UNBOUND_ID == Integer.MAX_VALUE);
        // A dangling foreign key fails 23503 -- AFTER the server has said whether the caller was
        // authorized, which is the only thing a sweep measures. A stand-in that COLLIDED with a real row
        // would be the bad case: the insert would succeed on a row somebody owns.
        if (superAdmin != null) {
            WriteProbe insert = WriteProbeFactory.sweepProbe(superAdmin, WriteProbe.Verb.INSERT, null);
            check("and an insert with no row carries it",
                  insert != null && java.util.Arrays.asList(insert.parameters())
                      .contains(WriteProbeFactory.UNBOUND_ID));
        }

        section("A flag is asked about, and it is the one nobody had declared an answer for");
        DomainClass account = classOf(classes, "FrontendAccount");
        check("the model still has FrontendAccount", account != null);
        if (account != null) {
            WriteProbe flag = WriteProbeFactory.flagProbeFor(account, 4242);
            check("FrontendAccount has a flag question at all", flag != null);
            // THE WHOLE POINT. 'admin' is first alphabetically and the deny list names it; aiming
            // there would re-measure the deny list and leave 'backoffice' -- the column that admits an
            // account to the back office, deliberately left undenied, guarded only by an observe-only
            // rule -- unasked. That was the shape of the hole.
            check("and it aims at backoffice, not at a column the deny list already answers: "
                  + (flag == null ? "—" : flag.statement()),
                  flag != null && flag.statement().contains("set backoffice="));
            check("it sets the flag TRUE, since a flag that grants something grants it when set",
                  flag != null && java.util.Arrays.asList(flag.parameters()).contains(Boolean.TRUE));
            check("and its companion still cannot succeed",
                  flag != null && flag.companionParameters() != null
                  && java.util.Arrays.asList(flag.companionParameters()).contains(WriteProbe.POISON));
            check("with no visible row it is not asked — an update aims at a row",
                  WriteProbeFactory.flagProbeFor(account, 0) != null
                  && WriteProbeFactory.sweepProbe(account,
                        new WriteSweep.Step("FrontendAccount", WriteProbe.Verb.UPDATE,
                                            WriteSweep.Step.Target.FLAG), null) == null);
        }

        section("A table denied whole gets no flag question");
        // Every verb on it is refused already; a fourth refusal for the same reason measures nothing.
        DomainClass denied = classOf(classes, "Person");
        check("Person is denied whole, so it has no flag step",
              denied == null || WriteProbeFactory.flagProbeFor(denied, 4242) == null);

        section("The plan carries the flag steps, and says so");
        List<WriteSweep.Step> plan = WriteSweep.planFor(classes, new java.util.LinkedHashMap<>());
        long flags = plan.stream().filter(st -> st.target() == WriteSweep.Step.Target.FLAG).count();
        check("the plan now contains flag steps: " + flags + " of " + plan.size(), flags > 0);
        check("a flag step says which kind it is, so a report cannot read as the ordinary one",
              plan.stream().filter(st -> st.target() == WriteSweep.Step.Target.FLAG)
                  .allMatch(st -> st.toString().endsWith(" (flag)")));
        check("and an ordinary step reads exactly as it always did",
              new WriteSweep.Step("Person", WriteProbe.Verb.UPDATE).toString().equals("UPDATE Person"));
        check("the two-argument step is still the ordinary one",
              new WriteSweep.Step("Person", WriteProbe.Verb.UPDATE).target()
                  == WriteSweep.Step.Target.COLUMN);
        check("FrontendAccount's flag step is in the plan, and it names backoffice",
              plan.contains(new WriteSweep.Step("FrontendAccount", WriteProbe.Verb.UPDATE,
                                                WriteSweep.Step.Target.FLAG, "backoffice")));
        check("a flag step reads as the column it writes: "
              + plan.stream().filter(st -> st.target() == WriteSweep.Step.Target.FLAG)
                    .map(Object::toString).findFirst().orElse("—"),
              plan.stream().filter(st -> st.target() == WriteSweep.Step.Target.FLAG)
                  .allMatch(st -> st.column() != null
                                  && st.toString().contains("." + st.column() + " (flag)")));

        section("What the report shows is what the statement writes");
        // The two had no reason to agree while the step carried no column and the probe chose its own.
        // Now the step's column IS the probe's, and this is what holds them together.
        int mismatched = 0;
        for (WriteSweep.Step st : plan) {
            if (st.target() != WriteSweep.Step.Target.FLAG)
                continue;
            WriteProbe p = WriteProbeFactory.sweepProbe(classOf(classes, st.entity()), st, 4242);
            if (p == null || !p.statement().contains("set " + st.column() + "="))
                mismatched++;
        }
        check("every flag step in the plan sends a statement writing the column it shows: "
              + (flags - mismatched) + " of " + flags, mismatched == 0);
        check("a step naming a column the deny list covers builds nothing, rather than writing"
              + " something else instead",
              account == null || WriteProbeFactory.flagProbeFor(account, "admin", 4242) == null);
        check("and so does one naming a column that is not a flag at all",
              account == null || WriteProbeFactory.flagProbeFor(account, "lang", 4242) == null);

        section("How many questions this recovers");
        int inserts = 0;
        for (DomainClass c : classes)
            if (WriteProbeFactory.sweepProbe(c, WriteProbe.Verb.INSERT, null) != null)
                inserts++;
        check("every class whose insert can be built is now askable with no row: " + inserts
              + " of " + classes.size(), inserts > 0);

        report();
    }

    private static DomainClass classOf(List<DomainClass> classes, String name) {
        for (DomainClass c : classes)
            if (c.getName().equals(name))
                return c;
        return null;
    }

    private static void section(String title) {
        System.out.println("\n" + title);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void report() {
        System.out.println("\nSweepProbeCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
