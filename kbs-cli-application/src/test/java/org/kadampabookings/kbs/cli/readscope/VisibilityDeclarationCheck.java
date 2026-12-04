package org.kadampabookings.kbs.cli.readscope;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Set;

/**
 * That the declaration says something about every class, and that it cannot quietly say nothing.
 *
 * <h3>What is worth checking about a declaration</h3>
 *
 * <p>Not the judgements in it — whether {@code Letter} is really back-office is a question for a person,
 * and a check that asserted it would be asserting one person's opinion into the build. What is worth
 * checking is the properties that make the file usable at all, and every one of them is a way the file
 * could be WRONG WITHOUT ANYBODY NOTICING: a class with no row (so the sweep judges nothing and says
 * nothing), a vocabulary typo (so a row means something other than what it reads as), a duplicate row (so
 * which answer wins depends on parse order), and an empty or missing file (so every root reports as
 * undeclared, or the whole join silently does not happen).
 *
 * <p>That last one is the reason this file exists at all. The declaration's value is entirely in being
 * complete; a half-loaded one does not fail, it just stops finding things.
 *
 * @author Claude Code
 */
public class VisibilityDeclarationCheck {

    static int pass, fail;

    public static void main(String[] args) throws IOException {

        VisibilityDeclaration bundled = VisibilityDeclaration.bundled();

        section("The bundled declaration loads, and is not empty");
        // THE failure this guards: getResourceAsStream returns null for a resource the build did not copy,
        // and a parse of nothing would be a declaration of nothing -- every root UNDECLARED, or, if that
        // were ever softened, every root unjudged and the run clean.
        check("it is present in this build", bundled != null);
        check("and carries rows", bundled.size() > 0);
        check("enough of them to be the model rather than a sample", bundled.size() >= 100);

        section("Every class it names is named once, and every column is a known word");
        // Both are already enforced by parse(); asserted here against the REAL file so that a hand edit
        // that introduces either is caught by the suite rather than by somebody's next sweep.
        check("no class is declared twice", bundled.size() == bundled.declaredClasses().size());
        check("every row read back has a read audience",
              bundled.declaredClasses().stream().allMatch(c -> bundled.entryFor(c).read() != null));
        // THE RULE A `write` COLUMN BROKE: it was carried and never validated, so it accepted a typo
        // silently in a file whose whole value is being trustworthy. Every column that survives is checked.
        check("and a bounded value, from its own vocabulary",
              bundled.declaredClasses().stream().allMatch(c -> bundled.entryFor(c).bounded() != null));
        check("the bounded column is actually used rather than defaulted everywhere",
              bundled.declaredClasses().stream()
                     .anyMatch(c -> bundled.entryFor(c).bounded() != VisibilityDeclaration.Bounded.NO));
        // WAS TAUTOLOGICAL: it compared iterator().next() with stream().findFirst() on the same set,
        // which is the same element by definition and would hold for any collection in any order. File
        // order is what makes a diff of this file readable, so it is worth an assertion that can fail.
        VisibilityDeclaration ordered = parse("Zebra\tbo\t-\tlast in the alphabet, first in the file\n"
                                              + "Alpha\tbo\t-\tfirst in the alphabet, second here\n");
        check("the classes come back in FILE order, not sorted",
              List.copyOf(ordered.declaredClasses()).equals(List.of("Zebra", "Alpha")));

        section("A class the model holds and the file does not is reported, not swallowed");
        // The Food/FoodGroup shape, and the one case the sweep refuses on. It must be ASKABLE without a
        // model: undeclared() takes the names, so a check can pose the question with two strings.
        check("a class with no row is undeclared",
              bundled.undeclared(List.of("NotAClassAnybodyDeclared")).contains("NotAClassAnybodyDeclared"));
        check("a class with a row is not",
              bundled.undeclared(bundled.declaredClasses()).isEmpty());
        check("and a row for a class the model dropped reads as stale, which is NOT the same finding",
              bundled.stale(Set.of()).size() == bundled.size());

        section("Only the signed-out answer is judged");
        VisibilityDeclaration tiny = parse("""
            # a comment line
            class\tread\tbounded\tnote
            Open\tpublic\t-\tread by the booking pages
            Shut\tbo\t-\tback office
            Theirs\treviewed\t-\tits own scope governs
            Keyed\tpublic\ttoken\tread by a single-use token only
            """);
        check("declared public and it answered: allowed",
              tiny.verdictFor("Open", true) == VisibilityDeclaration.Verdict.ALLOWED);
        check("declared bo and it answered a signed-out caller: VIOLATES",
              tiny.verdictFor("Shut", true) == VisibilityDeclaration.Verdict.VIOLATES);
        check("declared bo and it was refused: closed",
              tiny.verdictFor("Shut", false) == VisibilityDeclaration.Verdict.CLOSED);
        // THE FOLD THAT HID A BREAKAGE: a refusal used to be CLOSED whatever the declaration said, so a
        // root declared PUBLIC that the server turned away printed as "declared narrower and refused" --
        // the control working. It is the opposite finding: a public booking page that has lost its read.
        check("declared public and REFUSED is not 'closed', it is the opposite finding",
              tiny.verdictFor("Open", false) == VisibilityDeclaration.Verdict.REFUSED_THOUGH_PUBLIC);
        check("and the two refusal verdicts are distinct",
              VisibilityDeclaration.Verdict.CLOSED
              != VisibilityDeclaration.Verdict.REFUSED_THOUGH_PUBLIC);
        // 'reviewed' is not a hole. Document, Person and FrontendAccount are governed by scopes this file
        // cannot restate, and a verdict here would be a second opinion that could disagree with the rule.
        check("declared reviewed: not judged either way, answered or not",
              tiny.verdictFor("Theirs", true) == VisibilityDeclaration.Verdict.NOT_JUDGED
              && tiny.verdictFor("Theirs", false) == VisibilityDeclaration.Verdict.NOT_JUDGED);
        check("a class with no row at all: undeclared, never allowed",
              tiny.verdictFor("Unheard", true) == VisibilityDeclaration.Verdict.UNDECLARED);
        // Carried, not judged: a bounded root answering an UNBOUNDED count is the question, not the
        // answer, and the sweep's probes are all unbounded counts. Recorded so the next arm has it.
        check("bounded is read back as declared, and does not change the verdict",
              tiny.entryFor("Keyed").bounded() == VisibilityDeclaration.Bounded.TOKEN
              && tiny.verdictFor("Keyed", true) == VisibilityDeclaration.Verdict.ALLOWED);

        section("A file that cannot be trusted is refused rather than half-read");
        check("no rows at all is refused", refuses(() -> parse("# nothing but a comment\n")));
        check("and the refusal says an empty one would find nothing",
              because(() -> parse("#\n")).contains("every sweep as finding nothing"));
        check("a word that is not an audience is refused",
              refuses(() -> parse("X\tbackoffice\t-\tnot the vocabulary")));
        check("and the refusal lists the vocabulary",
              because(() -> parse("X\tbackoffice\t-\t")).contains("public, g, fo, bo, super"));
        check("a word that is not a bounded value is refused, which the old write column never was",
              refuses(() -> parse("X\tbo\tsort-of\tnot the vocabulary")));
        check("and that refusal names its own vocabulary",
              because(() -> parse("X\tbo\tsort-of\t")).contains("-, yes, token"));
        check("the same class twice is refused",
              refuses(() -> parse("X\tbo\t-\tone\nX\tfo\t-\ttwo")));
        check("a row missing its columns is refused", refuses(() -> parse("X\tbo")));
        check("a row carrying the RETIRED write column is refused rather than silently misread -- its old\n"
              + "              third column was `?`, which is not a bounded value",
              refuses(() -> parse("X\tbo\t?\t-\tthe old five-column shape")));
        check("a row with no class name is refused", refuses(() -> parse("\tbo\t-\t")));

        section("The header and comments are not rows");
        VisibilityDeclaration headed = parse("class\tread\tbounded\tnote\nReal\tbo\t-\t");
        check("the header line is skipped by name, not by position", headed.size() == 1);
        check("and the one real row is there", headed.entryFor("Real") != null);
        check("a class legitimately called 'class' would still be a row -- so the header is matched"
              + " on column 0 alone and that is a known, accepted collision",
              headed.entryFor("class") == null);

        System.out.println();
        System.out.println("VisibilityDeclarationCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    static VisibilityDeclaration parse(String text) {
        try {
            return VisibilityDeclaration.parse(new StringReader(text));
        } catch (IOException impossible) { // a StringReader does not fail
            throw new IllegalStateException(impossible);
        }
    }

    static boolean refuses(Runnable what) {
        try {
            what.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }

    static String because(Runnable what) {
        try {
            what.run();
            return "";
        } catch (IllegalArgumentException expected) {
            return String.valueOf(expected.getMessage());
        }
    }

    static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    static void check(String why, boolean ok) {
        if (ok) pass++; else fail++;
        System.out.println((ok ? "  ok   " : "  FAIL ") + why);
    }
}
