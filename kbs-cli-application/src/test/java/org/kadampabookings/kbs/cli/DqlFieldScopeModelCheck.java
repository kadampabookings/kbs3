package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.cli.DqlColouring;
import org.kadampabookings.kbs.cli.config.KbsDataSource;
import dev.webfx.stack.db.query.cli.DqlColouring.Span;
import dev.webfx.stack.db.query.cli.DqlColouring.Vocabulary;

/**
 * That the REAL domain model answers the scoped colourer the way the fixtures say it does.
 *
 * <h3>Why this exists next to DqlFieldScopeCheck</h3>
 *
 * <p>That one writes its schema out by hand, so its cases say what they mean and cannot drift. It
 * proves the logic. It cannot prove the thing the logic rests on: that {@code getFieldSilently} is
 * keyed by the name DQL writes, and that {@code getForeignClass} returns null for a field that is not
 * a foreign key instead of throwing. Both were established by probing the real model before any of
 * this was written, and a probe is a thing you did once — this is the same questions asked on every
 * run, of the model the window will really use.
 *
 * <p><b>That there is a schema at all</b> is asserted first. Without one every statement falls back to
 * the flat vocabulary and colours exactly as it did before: no failure, no error, just the bug back.
 * That is the shape of the 2026-10-30 declaration outage, where the thing that stopped happening
 * stopped announcing itself at the same moment.
 *
 * @author Claude Code
 */
public class DqlFieldScopeModelCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        dev.webfx.platform.reflect.RArray.injectJavaArrayNewInstanceMethod(java.lang.reflect.Array::newInstance);
        new dev.webfx.stack.com.serial.SerialCodecModuleBooter().bootModule();
        Vocabulary words = Vocabulary.of(KbsDataSource.ID);

        check("the model loaded — otherwise every assertion here is vacuous", !words.classNames().isEmpty());
        check("and it built a SCHEMA, not just a flat list of every field name", words.schema() != null);
        if (words.classNames().isEmpty() || words.schema() == null) {
            report();
            return;
        }

        section("The statement that started this, against the real model");
        paints("`name` is not a field of AllocationRule, so it is not drawn as one",
               "select name from AllocationRule where active", words,
               "KKKKKK .... KKKK CCCCCCCCCCCCCC KKKKK FFFFFF");

        section("A field that IS its class's is unaffected");
        paints("Person has firstName", "select firstName from Person", words,
               "KKKKKK FFFFFFFFF KKKK CCCCCC");

        section("A foreign key is followed, which is the half a flat list could never do");
        paints("site on DocumentLine points at Site, and Site has a name",
               "select site.name from DocumentLine", words,
               "KKKKKK FFFF.FFFF KKKK CCCCCCCCCCCC");
        check("and the model says so directly: DocumentLine.site → Site",
              "Site".equals(words.schema().targetOf("DocumentLine", "site")));
        check("while a plain column points nowhere, and says so instead of throwing",
              words.schema().targetOf("DocumentLine", "siteOrd") == null);

        section("The statement from the window, with its `.( … )` group");
        // THE REPORTED CASE, against the real model and not a fixture. `continent.name` came out white
        // beside an amber `name` -- and the amber was the misleading half: Organization has a `name`
        // of its own, so the group resolved against the ROOT and the first item passed by coincidence.
        // Both are Country's. If this line ever goes plain again, the group scope has been lost.
        paints("every name inside the group is Country's, not Organization's",
               "select country.(name, continent.name) from Organization", words,
               "KKKKKK FFFFFFF..FFFF. FFFFFFFFF.FFFF. KKKK CCCCCCCCCCCC");
        check("because the model really does hop that way: Organization.country → Country",
              "Country".equals(words.schema().targetOf("Organization", "country")));
        check("and Country.continent → Continent",
              "Continent".equals(words.schema().targetOf("Country", "continent")));
        check("while Organization has no `continent` of its own, which is what made it visible",
              !words.schema().hasField("Organization", "continent"));

        section("The real model does not make the colourer bolder than it is");
        check("a subquery is still two scopes",
              DqlColouring.rootClassOf("select (select count(1) from AllocationRule) from Book", words) == null);

        report();
    }

    private static void paints(String what, String line, Vocabulary words, String expected) {
        String actual = mask(line, words, DqlColouring.rootClassOf(line, words));
        check(what + "\n     " + line + "\n     " + actual
              + (actual.equals(expected) ? "" : "\n     " + expected + "  ← expected"),
              actual.equals(expected));
    }

    private static String mask(String line, Vocabulary words, String rootClass) {
        char[] out = new char[line.length()];
        for (int i = 0; i < out.length; i++)
            out[i] = line.charAt(i) == ' ' ? ' ' : '.';
        for (Span span : DqlColouring.spans(line, words, false, rootClass)) {
            char c = switch (span.kind()) {
                case KEYWORD -> 'K';
                case CLASS -> 'C';
                case FIELD -> 'F';
                case PARAMETER -> 'P';
                case COMMENT -> '#';
            };
            for (int i = span.start(); i < span.end(); i++)
                out[i] = c;
        }
        return new String(out);
    }

    private static void section(String title) {
        System.out.println("\n" + title);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void report() {
        System.out.println("\nDqlFieldScopeModelCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }
}
