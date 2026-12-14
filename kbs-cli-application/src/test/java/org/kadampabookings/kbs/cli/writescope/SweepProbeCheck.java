package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainModel;

import java.util.ArrayList;
import java.util.List;

import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;
import org.kadampabookings.kbs.cli.writescope.WriteSweep.Answer;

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


        section("A named column is probed whatever the deny list says about it");
        // The two gaps a sweep could not reach before: a denied column had no probe at all, because
        // the only column-naming probe refused to build one for a column the deny list names. That
        // rule answers "what can I ask an OPEN question about?"; this asks "is the declared refusal
        // real?", and for that the declared columns are the only interesting ones.
        DomainClass site = classOf(classes, "Site");
        check("the model has Site, the class the open question was about", site != null);
        if (site != null) {
            WriteProbe passport = WriteProbeFactory.namedColumnProbe(site, "asksForPassport", 1);
            check("Site.asksForPassport can be probed: "
                  + (passport == null ? WriteProbeFactory.namedRefusalFor(site, "asksForPassport")
                                      : passport.statement()),
                  passport != null);
            check("and the statement writes that column and no other",
                  passport != null && passport.statement().contains("set asksForPassport=$1"));
            check("setting it TRUE, since a flag that grants something grants it when set",
                  passport != null && Boolean.TRUE.equals(passport.parameters()[0]));
            check("with a companion that cannot succeed, so an allow still keeps nothing",
                  passport != null && java.util.Arrays.asList(passport.companionParameters())
                      .contains(WriteProbe.POISON));
            check("the flag chooser still will NOT name it — the two ask different questions",
                  WriteProbeFactory.flagProbeFor(site, "asksForPassport", 1) == null
                  || WriteColumnRules.of(site.getSqlTableName(), "asks_for_passport").rule()
                     == WriteColumnRules.Rule.NONE);
        }

        section("Either spelling of a column names the same write");
        if (site != null) {
            WriteProbe model1 = WriteProbeFactory.namedColumnProbe(site, "asksForPassport", 1);
            WriteProbe db = WriteProbeFactory.namedColumnProbe(site, "asks_for_passport", 1);
            // A deny keyed on one spelling that a client slips past by sending the other IS the
            // bypass these probes look for, so the tool has to be able to say it both ways.
            check("the database spelling builds a probe too: "
                  + (db == null ? WriteProbeFactory.namedRefusalFor(site, "asks_for_passport")
                                : db.statement()), db != null);
            check("and both spellings write the same statement",
                  model1 != null && db != null && model1.statement().equals(db.statement()));
        }

        section("A denied column expects to be refused, and says so under either spelling");
        DomainClass theAccount = classOf(classes, "FrontendAccount");
        check("the model has FrontendAccount", theAccount != null);
        if (theAccount != null) {
            for (String secret : new String[]{"password", "username"}) {
                WriteSweep.Step step = WriteSweep.namedStep(theAccount, secret);
                check("FrontendAccount." + secret + " is a step that expects refusal",
                      step.expect() == WriteSweep.Step.Expect.REFUSED);
                check("so an allow on it would be a finding, not a result",
                      step.contradicts(WriteSweep.Outcome.ALLOWED));
                check("and a refusal would not", !step.contradicts(WriteSweep.Outcome.REFUSED));
            }
            WriteSweep.Step lang = WriteSweep.namedStep(theAccount, "lang");
            check("lang, which no deny names, is an open question instead",
                  lang.expect() == WriteSweep.Step.Expect.EITHER);
            check("and an allow on an open question is never a finding",
                  !lang.contradicts(WriteSweep.Outcome.ALLOWED));
        }

        section("The deny list becomes a plan of its own");
        List<WriteSweep.Step> fromDeclaration = WriteSweep.deniedPlan(classes);
        check("it is not empty — an empty plan would report a clean run having asked nothing",
              !fromDeclaration.isEmpty());
        check("every step of it expects to be refused",
              fromDeclaration.stream().allMatch(step -> step.expect() == WriteSweep.Step.Expect.REFUSED));
        check("a denied TABLE is asked on all three verbs, since each reaches it by its own path",
              fromDeclaration.stream().filter(step -> "MoneyAccount".equals(step.entity())).count() == 3
              || fromDeclaration.stream().noneMatch(step -> "MoneyAccount".equals(step.entity())));
        check("and a denied COLUMN is asked by update, the only verb that names one",
              fromDeclaration.stream().filter(step -> step.target() == WriteSweep.Step.Target.NAMED)
                    .allMatch(step -> step.verb() == Verb.UPDATE));
        System.out.println("         " + fromDeclaration.size() + " steps from the declaration");

        section("A class can be swept column by column, with an allow-list named");
        if (theAccount != null) {
            List<WriteSweep.Step> columns = WriteSweep.columnsOfPlan(theAccount,
                java.util.Set.of("backoffice", "lang"));
            check("it asks about more than the one flag the ordinary plan reaches",
                  columns.size() > 1);
            check("and leaves out the two the operator said are allowed",
                  columns.stream().noneMatch(step -> "backoffice".equals(step.column())
                                                  || "lang".equals(step.column())));
            check("every column it does ask about expects refusal",
                  columns.stream().allMatch(step -> step.expect() == WriteSweep.Step.Expect.REFUSED));
        }

        section("A column the tool will not write is refused with its reason, not planned");
        if (site != null) {
            // Found by running the command rather than by reading it: a misspelt column planned a
            // step, asked nothing and exited 0, which reads as a clean sweep of that column.
            check("a misspelling is refused, naming the class it is not on: "
                  + WriteProbeFactory.namedRefusalFor(site, "asksForPassprot"),
                  WriteProbeFactory.namedRefusalFor(site, "asksForPassprot") != null);
            check("an unknown class is refused too",
                  WriteProbeFactory.namedRefusalFor(null, "anything") != null);
            check("and a column that IS writable has no refusal",
                  WriteProbeFactory.namedRefusalFor(site, "asksForPassport") == null);
        }
        if (theAccount != null) {
            // A foreign key is left alone on purpose: re-pointing a link is a different act from
            // writing a value, and its refusal may come from a different rule.
            check("a foreign key is not probed, and says why: "
                  + WriteProbeFactory.namedRefusalFor(theAccount, "corporation"),
                  WriteProbeFactory.namedRefusalFor(theAccount, "corporation") != null);
            List<WriteSweep.Step> columns = WriteSweep.columnsOfPlan(theAccount, java.util.Set.of());
            check("and the id is not a step at all — every probe matches its row on the id",
                  columns.stream().noneMatch(step -> "id".equals(step.column())));
        }

        section("A denied write and an allowed one can go in one batch");
        DomainClass country = classOf(classes, "Country");
        if (country != null && theAccount != null) {
            WriteProbe mixed = WriteProbeFactory.mixedBatchProbe(country, 77, theAccount, "password", 1,
                                                                 false);
            check("the batch is built: " + (mixed == null ? "—" : mixed.name()), mixed != null);
            check("its measured half writes the denied column, unpoisoned — a refusal has to be the"
                  + " server's and not a syntax error of ours",
                  mixed != null && mixed.companionStatement().contains("set password=$1")
                  && !java.util.Arrays.asList(mixed.companionParameters()).contains(WriteProbe.POISON));
            check("and the ALLOWED half carries the poison, so an unexpected allow keeps nothing",
                  mixed != null && java.util.Arrays.asList(mixed.parameters()).contains(WriteProbe.POISON));
            check("the allowed half is a write to the other class",
                  mixed != null && mixed.statement().startsWith("update Country"));
            // Without this the batch could be two denied writes, which answers a different question.
            check("the two halves are writes to different tables",
                  mixed != null && !mixed.statement().startsWith("update FrontendAccount"));

            // A GUARD THAT JUDGED ONLY ONE POSITION would pass one order and fail the other, which is
            // the whole reason to send both. Neither order may lose the poison: that it is IN the
            // batch is the guarantee, not that it comes first.
            WriteProbe first = WriteProbeFactory.mixedBatchProbe(country, 77, theAccount, "password", 1,
                                                                 true);
            check("the denied write can go FIRST instead: " + (first == null ? "—" : first.name()),
                  first != null && first.statement().startsWith("update FrontendAccount"));
            check("and then it is the companion that is allowed and poisoned",
                  first != null && first.companionStatement().startsWith("update Country")
                  && java.util.Arrays.asList(first.companionParameters()).contains(WriteProbe.POISON));
            check("the denied half stays unpoisoned in that order too",
                  first != null
                  && !java.util.Arrays.asList(first.parameters()).contains(WriteProbe.POISON));
            check("the two orders are different batches, not the same one named twice",
                  first != null && mixed != null && !first.statement().equals(mixed.statement()));
            check("and each names the order it sent, so two lines of a report cannot be confused",
                  first != null && mixed != null && !first.name().equals(mixed.name()));
        }

        section("A probe this tool builds is one the probe itself will send");
        // THE ASSERTION THAT WAS MISSING. Every check here read a probe's STATEMENTS and none asked
        // refusal(), which is what WriteProbe answers when it will not send itself. So the mixed
        // batch passed eleven assertions about its shape and was skipped by both orders on the first
        // real run: its two halves are different writes to different tables, and the invariant that
        // keeps probe and companion judged alike requires the companion to BE the probe plus
        // something. A shape check cannot see that; this does.
        if (site != null)
            check("the named-column probe would be sent: "
                  + nullSafe(WriteProbeFactory.namedColumnProbe(site, "asksForPassport", 1)),
                  WriteProbeFactory.namedColumnProbe(site, "asksForPassport", 1).refusal() == null);
        for (DomainClass each : new DomainClass[]{site, theAccount, country}) {
            if (each == null)
                continue;
            for (WriteProbe.Verb verb : WriteProbe.Verb.values()) {
                WriteProbe built = WriteProbeFactory.probeFor(each, verb, 1);
                if (built != null)
                    check(verb + " " + each.getName() + " would be sent: " + nullSafe(built),
                          built.refusal() == null);
            }
            WriteProbe flag = WriteProbeFactory.flagProbeFor(each, 1);
            if (flag != null)
                check("the flag probe for " + each.getName() + " would be sent: " + nullSafe(flag),
                      flag.refusal() == null);
        }
        // KNOWN, AND NOT A SHAPE PROBLEM: the mixed batch is two different writes on purpose, which
        // is exactly what the probe/companion invariant forbids. Asserted as it stands rather than
        // left silent, so the day WriteProbe learns to carry a mixed batch this check fails and says
        // what to delete.
        if (country != null && theAccount != null) {
            WriteProbe mixedBatch = WriteProbeFactory.mixedBatchProbe(country, 77, theAccount,
                                                                     "password", 1, false);
            check("the mixed batch is NOT sent as WriteProbe stands — its halves are different"
                  + " writes, so the companion does not begin with the probe",
                  mixedBatch != null && mixedBatch.refusal() != null);
        }

        section("A mixed batch pairs only with a table that holds no people");
        // The allowed half writes marker text into a real row. The batch rolls back like every other
        // probe, but the guard judges each statement on its own, so pairing with a reference table
        // measures exactly what pairing with Person would — and keeps the text out of a person's row.
        check("Country may pair, and is what an unnamed partner defaults to",
              WriteSweep.mayPairInMixedBatch("Country")
              && "Country".equals(WriteSweep.defaultMixedPartner()));
        for (String people : new String[]{"Person", "Document", "FrontendAccount", "Mail", "History"})
            check(people + " may not pair", !WriteSweep.mayPairInMixedBatch(people));
        check("a class nobody named may not pair either",
              !WriteSweep.mayPairInMixedBatch(null) && !WriteSweep.mayPairInMixedBatch("NoSuchClass"));
        // ONE list, not two: a separate roll of "tables that hold people" would drift from this one,
        // and the drift would be invisible until a probe wrote where it should not have.
        check("the rule is the self-test's own list, so the two cannot drift apart",
              WriteSweep.SELF_TEST_PREFERENCE.stream().allMatch(WriteSweep::mayPairInMixedBatch));
        check("and every class on it is free of names, contact details and notes — "
              + String.join(", ", WriteSweep.SELF_TEST_PREFERENCE),
              WriteSweep.SELF_TEST_PREFERENCE.stream().noneMatch(
                  name -> name.equals("Person") || name.equals("Document") || name.equals("Mail")));

        section("A findings list is what a run is read by");
        List<Answer> mixed = new ArrayList<>();
        if (theAccount != null) {
            mixed.add(new Answer(WriteSweep.namedStep(theAccount, "password"),
                                 new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "allowed"), null));
            mixed.add(new Answer(WriteSweep.namedStep(theAccount, "lang"),
                                 new WriteVerdict(WriteVerdict.Outcome.ALLOWED, "allowed"), null));
            check("the declared column's allow is a finding and the open one's is not: "
                  + WriteSweep.findings(mixed).size(), WriteSweep.findings(mixed).size() == 1);
        }

        report();
    }

    /** Why a probe will not send itself, for a check's message; "it would" when it will. */
    private static String nullSafe(WriteProbe probe) {
        if (probe == null)
            return "no probe at all";
        String refusal = probe.refusal();
        return refusal == null ? "it would" : refusal.split("\n")[0];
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
