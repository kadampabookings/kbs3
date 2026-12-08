package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.orm.domainmodel.DomainModel;
import one.modality.base.shared.services.domainmodel.ModalityDomainModelProvider;

/**
 * Every probe's statement, and its row form, parses against the domain model the server loads.
 *
 * <p>ADDED 2026-12-07, after the six member row-rule probes reached staging written with {@code x not in (…)}:
 * DQL had no {@code not in} then (it gained one the same day, webfx-stack 93b43d55), the server refused all six with a parse error, and
 * the run reported "this tool broke" rather than a verdict. The other checks read a probe's text and never
 * parsed it, so nothing offline could have said so. This one asks the parser — the same snapshot and parser
 * the server compiles with — for every probe in the catalogue, so a statement the server cannot read fails
 * here rather than in a run against staging.
 *
 * <p>Parsing is not compiling: a field the model lacks is refused at parse time (the last assertion proves
 * the parser does refuse), but whether a client may read what the statement names is the server's question,
 * asked live.
 *
 * @author Claude Code
 */
public final class ProbeStatementParseCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        Object dsId = one.modality.base.shared.services.datasourcemodel.ModalityDataSourceModelProvider.MODALITY_DATA_SOURCE_ID;
        DomainModel dm = new ModalityDomainModelProvider().loadDomainModel(dsId).result();
        check("the domain model snapshot loaded", dm != null);
        if (dm == null) {
            finish();
            return;
        }
        System.out.println();
        System.out.println("Every probe's statement parses");
        for (Probe probe : Probes.all()) {
            check(probe.name() + " — its count", parses(dm, probe.dql()));
            if (probe.hasRows())
                check(probe.name() + " — its row form", parses(dm, probe.rowsDql()));
        }
        System.out.println();
        System.out.println("  (a stack trace below is the parser refusing the probes — expected)");
        // FLIPPED 2026-12-07: DQL gained `not in` (webfx-stack 93b43d55, a NotIn term), so the statement this
        // used to assert REFUSED now parses. What proves the loop above means something is the refusal below.
        check("'not in' parses since webfx-stack 93b43d55",
              parses(dm, "select count(1) as n from Document where id not in (select id from Document)"));
        check("the parser refuses a field the model does not have, so the loop above means something",
              !parses(dm, "select fieldNobodyDeclared from Document"));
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

    private static void finish() {
        System.out.println();
        System.out.println("ProbeStatementParseCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }
}
