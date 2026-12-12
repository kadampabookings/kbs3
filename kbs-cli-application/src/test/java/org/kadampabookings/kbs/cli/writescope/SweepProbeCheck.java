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
