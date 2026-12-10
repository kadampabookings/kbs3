package org.kadampabookings.kbs.cli.writescope;

import dev.webfx.stack.db.query.cli.StatementShape;
import dev.webfx.stack.orm.domainmodel.DomainClass;
import dev.webfx.stack.orm.domainmodel.DomainModel;
import one.modality.base.shared.services.domainmodel.ModalityDomainModelProvider;
import org.kadampabookings.kbs.cli.writescope.WriteProbe.Verb;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every statement the factory generates, put through the real parser against the real model.
 *
 * <h3>Why this parses instead of comparing strings</h3>
 *
 * <p>The factory writes DQL, and DQL's insert is not SQL's ({@code insert C set f=v}, no {@code into},
 * no {@code values}) and its delete has no {@code from}. A check that compared the generated text to
 * text written here would agree with whatever the factory did, including a syntax the server rejects —
 * the two strings would be wrong together. Parsing asks the thing that will actually read it.
 *
 * <p>It runs over EVERY class of the snapshot rather than a chosen few, because the sweep's whole point
 * is the tables nobody thought about, and a factory that quietly produced nothing for a third of them
 * would make a sweep that reported a clean run over a third less than it claimed.
 *
 * @author Claude Code
 */
public class WriteProbeFactoryCheck {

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

        List<DomainClass> classes = WriteProbeFactory.classesOf(model);
        section("The catalogue covers the model");
        check("every class of the snapshot is offered", classes.size() > 100);
        check("and they are in a stable order",
            classes.get(0).getName().compareTo(classes.get(classes.size() - 1).getName()) < 0);
        check("asking twice gives the same list",
            WriteProbeFactory.classesOf(model).get(5).getName().equals(classes.get(5).getName()));

        section("Every generated statement parses, and parses as what it claims");
        Map<Verb, Integer> built = new LinkedHashMap<>(), refused = new LinkedHashMap<>();
        List<String> unparsed = new ArrayList<>(), mislabelled = new ArrayList<>(), unpoisonable = new ArrayList<>();
        for (DomainClass domainClass : classes) {
            for (Verb verb : Verb.values()) {
                WriteProbe probe = WriteProbeFactory.probeFor(domainClass, verb, 1);
                if (probe == null) {
                    refused.merge(verb, 1, Integer::sum);
                    // A class with no probe must SAY why -- a silent null is the shape of a sweep that
                    // skipped a table and reported a clean run.
                    if (WriteProbeFactory.refusalFor(domainClass, verb) == null)
                        mislabelled.add(domainClass.getName() + "/" + verb + " (no probe and no reason)");
                    continue;
                }
                built.merge(verb, 1, Integer::sum);
                if (probe.refusal() != null)
                    unpoisonable.add(probe.name() + ": " + probe.refusal());
                StatementShape.Shape shape;
                try {
                    shape = StatementShape.shapeOf(model.parseStatement(probe.statement()));
                } catch (Throwable e) {
                    unparsed.add(probe.statement() + " -> " + e);
                    continue;
                }
                if (shape == null || !shape.fromParser())
                    unparsed.add(probe.statement() + " -> the parser did not recognise it");
                else if (!domainClass.getName().equals(shape.entity())
                         || !verb.name().equals(shape.verb().name()))
                    mislabelled.add(probe.statement() + " -> parsed as " + shape.verb() + " " + shape.entity());
            }
        }
        for (Verb verb : Verb.values())
            System.out.println("  .. " + verb + ": " + built.getOrDefault(verb, 0) + " probes, "
                               + refused.getOrDefault(verb, 0) + " classes declined");
        check("every generated statement parses", unparsed.isEmpty());
        if (!unparsed.isEmpty())
            unparsed.stream().limit(5).forEach(s -> System.out.println("       " + s));
        check("and each parses as the verb and entity it claims", mislabelled.isEmpty());
        if (!mislabelled.isEmpty())
            mislabelled.stream().limit(5).forEach(s -> System.out.println("       " + s));
        // The guarantee the whole design rests on: a probe that exists can be undone.
        check("EVERY probe the factory builds can be poisoned", unpoisonable.isEmpty());
        if (!unpoisonable.isEmpty())
            unpoisonable.stream().limit(5).forEach(s -> System.out.println("       " + s));

        section("Coverage is real, not nominal");
        // A ratio tuned until it passes asserts nothing. What matters is that every class WITHOUT a
        // probe lacks one for a reason that can be read and checked against the model -- so that is
        // what is asserted, and the declined classes are named so a reader can judge them.
        // Every table here keys on an integer id, and the companion carries its poison by REPEATING
        // the id condition rather than naming another column -- so a delete can always be probed.
        // That is not cosmetic: eleven classes have no other whole-number column at all, among them
        // MagicLink and PushSubscription, which are exactly where write authorization is interesting.
        check("delete reaches every class", refused.getOrDefault(Verb.DELETE, 0) == 0);
        for (String awkward : new String[]{"MagicLink", "PushSubscription", "Currency", "BookingForm"}) {
            DomainClass domainClass = model.getClass(awkward);
            WriteProbe probe = domainClass == null ? null
                : WriteProbeFactory.probeFor(domainClass, Verb.DELETE, 1);
            check("  " + awkward + " can be probed though it has no other number column",
                probe != null && probe.refusal() == null
                && probe.companionStatement().endsWith(" and id=$2"));
        }
        List<String> wrongly = new ArrayList<>();
        for (DomainClass domainClass : classes)
            for (Verb verb : Verb.values())
                if (WriteProbeFactory.probeFor(domainClass, verb, 1) == null) {
                    boolean hasNumber = false, hasText = false;
                    for (dev.webfx.stack.orm.domainmodel.DomainField field : domainClass.getFields()) {
                        if (field == null || field.getName() == null || "id".equals(field.getName())
                            || field == domainClass.getIdField()
                            || !field.isPersistent() || field.getSqlColumnName() == null)
                            continue;
                        dev.webfx.extras.type.Type type;
                        try { type = field.getType(); } catch (Throwable e) { continue; }
                        if (type == null)
                            continue;
                        if (field.getForeignClass() != null || dev.webfx.extras.type.Types.isNumberType(type))
                            hasNumber = true;
                        else if (dev.webfx.extras.type.Types.isStringType(type))
                            hasText = true;
                    }
                    // An insert needs any settable column; an update needs a text one; a delete needs
                    // nothing at all, so a declined delete is always wrong.
                    if (verb == Verb.DELETE || (verb == Verb.INSERT && (hasNumber || hasText))
                        || (verb == Verb.UPDATE && hasText))
                        wrongly.add(domainClass.getName() + "/" + verb);
                }
        check("no class is declined that in fact has a usable column", wrongly.isEmpty());
        if (!wrongly.isEmpty())
            wrongly.stream().limit(8).forEach(c -> System.out.println("       " + c));
        System.out.println("  .. declined for insert: " + namesDeclining(classes, Verb.INSERT));
        System.out.println("  .. declined for update: " + namesDeclining(classes, Verb.UPDATE));

        section("The shape of each verb");
        WriteProbe update = WriteProbeFactory.probeFor(model.getClass("Event"), Verb.UPDATE, 2044);
        // THE REVIEW'S FINDING, PINNED AGAINST THE REAL MODEL. The probe must send the REAL id --
        // targetIdOf reads it from the parameter row, and a poisoned one made the eight enforced
        // entities answer REFUSED to an authorized caller and five others answer ALLOWED to a refusal.
        check("an update's probe sends the real id, unpoisoned",
            update.refusal() == null
            && Integer.valueOf(2044).equals(update.parameters()[1])
            && !WriteProbe.POISON.equals(update.parameters()[0]));
        check("and its companion is that statement plus one more condition",
            update.companionStatement().startsWith(update.statement())
            && update.companionStatement().substring(update.statement().length()).startsWith(" and "));
        check("which keeps the id and carries the poison after it",
            Integer.valueOf(2044).equals(update.companionParameters()[1])
            && WriteProbe.POISON.equals(update.companionParameters()[2]));
        check("and sets the marker, not a real-looking value",
            WriteProbeFactory.MARKER.equals(update.parameters()[0]));
        check("and names the column it asked about",
            update.name().startsWith("Event update ") && update.name().length() > "Event update ".length());
        WriteProbe delete = WriteProbeFactory.probeFor(model.getClass("Event"), Verb.DELETE, 2044);
        check("a delete's companion also only adds a conjunct",
            delete.companionStatement().startsWith(delete.statement())
            && Integer.valueOf(2044).equals(delete.companionParameters()[0])
            && WriteProbe.POISON.equals(delete.companionParameters()[1]));
        check("a delete has no set clause", !delete.statement().contains(" set "));
        check("and no SQL 'from'", !delete.statement().contains(" from "));
        WriteProbe insert = WriteProbeFactory.probeFor(model.getClass("Document"), Verb.INSERT, 7);
        check("an insert uses DQL's form, not SQL's",
            insert.statement().startsWith("insert Document set ")
            && !insert.statement().contains("into") && !insert.statement().contains("values"));
        // An insert has no where, so the conjunction trick is unavailable. The poison goes into `id`,
        // the one field neither the written-value lookups nor the field-level operation rules name --
        // and the probe's own written value stays exactly what a real caller would send.
        check("an insert's companion adds id, leaving the written value alone",
            insert.companionStatement().startsWith(insert.statement())
            && insert.companionStatement().endsWith(", id=$2")
            && Integer.valueOf(7).equals(insert.companionParameters()[0])
            && WriteProbe.POISON.equals(insert.companionParameters()[1]));
        check("and every probe the factory builds can actually be asked",
            insert.refusal() == null && delete.refusal() == null && update.refusal() == null);

        section("A refusal explains itself");
        int explained = 0, declined = 0;
        for (DomainClass domainClass : classes)
            for (Verb verb : Verb.values())
                if (WriteProbeFactory.probeFor(domainClass, verb, 1) == null) {
                    declined++;
                    String why = WriteProbeFactory.refusalFor(domainClass, verb);
                    if (why != null && why.length() > 40)
                        explained++;
                }
        check("every declined class has a reason worth reading", declined == explained);
        check("an unknown class is declined, not crashed",
            WriteProbeFactory.probeFor(null, Verb.DELETE, 1) == null
            && WriteProbeFactory.refusalFor(null, Verb.DELETE) != null);

        finish();
    }

    private static String namesDeclining(List<DomainClass> classes, Verb verb) {
        StringBuilder sb = new StringBuilder();
        for (DomainClass domainClass : classes)
            if (WriteProbeFactory.probeFor(domainClass, verb, 1) == null)
                sb.append(sb.length() == 0 ? "" : ", ").append(domainClass.getName());
        return sb.length() == 0 ? "(none)" : sb.toString();
    }

    private static void finish() {
        System.out.println();
        System.out.println("WriteProbeFactoryCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }
}
