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
        // JUDGED SINCE 2026-12-07. The sweep's probes are unbounded counts and TokenBoundReadPolicy refuses
        // exactly those, so a token-bound root refusing one is the rule working. Judged as plain public,
        // the first enforced sweep reported both volunteer pages as broken.
        check("bounded is read back as declared",
              tiny.entryFor("Keyed").bounded() == VisibilityDeclaration.Bounded.TOKEN);
        check("a token-bound root refusing an unbound count to a signed-out caller: closed, not broken",
              tiny.verdictFor("Keyed", false) == VisibilityDeclaration.Verdict.CLOSED);
        check("and answering one: VIOLATES — the token rule is not reaching it",
              tiny.verdictFor("Keyed", true) == VisibilityDeclaration.Verdict.VIOLATES);
        check("the same for a front-office caller: refused is closed, answered is served",
              tiny.clientVerdictFor("Keyed", false, VisibilityDeclaration.Arm.FRONT_OFFICE)
                  == VisibilityDeclaration.ClientVerdict.CLOSED_TO_CLIENTS
              && tiny.clientVerdictFor("Keyed", true, VisibilityDeclaration.Arm.FRONT_OFFICE)
                  == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("the back office is exempt from the token rule, so it is judged as public",
              tiny.clientVerdictFor("Keyed", true, VisibilityDeclaration.Arm.BACK_OFFICE)
                  == VisibilityDeclaration.ClientVerdict.ALLOWED_TO_A_CLIENT);

        section("With NO arm recorded: the one tier that needs no audience, and nothing else");
        // THE GAP THIS CLOSES: the sweep asked every root as every signed-in slot from its first run and
        // recorded every answer, and judged none of them -- so a root declared readable by NOTHING that
        // answered a member's session produced no verdict and no line. 33 of 33 on the December census.
        VisibilityDeclaration tiers = parse("""
            class\tread\tbounded\tnote
            Nobodys\tnone\t-\tnothing in KBS3 reads it
            Serverly\tserver\t-\tthe server reads it on a caller's behalf
            Backish\tbo\t-\tthe back office
            Openly\tpublic\t-\tthe booking pages
            Guestly\tg\t-\ta booking's cart link
            Memberly\tfo\t-\tthe signed-in member's pages
            Platformly\tsuper\t-\tplatform administrators only
            Theirs\treviewed\t-\tits own scope governs
            """);
        check("declared none and a client read it: served, which is the finding",
              tiers.clientVerdictFor("Nobodys", true)
              == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("declared server is the same finding -- both say NO CLIENT, and the sweep asks as clients",
              tiers.clientVerdictFor("Serverly", true)
              == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("declared none and every client refused: closed",
              tiers.clientVerdictFor("Nobodys", false)
              == VisibilityDeclaration.ClientVerdict.CLOSED_TO_CLIENTS);
        // The line between what an armless census can carry and what it cannot. `bo` answering a
        // front-office session IS a finding -- see the next section -- but saying so needs the ARM, and
        // a census recorded before arms were written into it has none. Narrower, never wrong.
        check("declared bo and a client read it: NOT judged without an arm, whatever that client was",
              tiers.clientVerdictFor("Backish", true)
              == VisibilityDeclaration.ClientVerdict.NOT_JUDGED);
        check("nor is public, nor reviewed",
              tiers.clientVerdictFor("Openly", true)
              == VisibilityDeclaration.ClientVerdict.NOT_JUDGED
              && tiers.clientVerdictFor("Theirs", false)
                 == VisibilityDeclaration.ClientVerdict.NOT_JUDGED);
        check("a class with no row is undeclared here as well, never 'closed'",
              tiers.clientVerdictFor("Unheard", false)
              == VisibilityDeclaration.ClientVerdict.UNDECLARED);
        // THE TWO METHODS MUST NOT BE INTERCHANGEABLE, and this is the row that proves it: the same
        // class, the same answer, two different verdicts, because they judge two different callers.
        // Reusing Verdict for the signed-in half would have made `bo` answering a member read VIOLATES
        // -- the right finding on the wrong warrant, asserted from a slot name nobody verified.
        check("the same root and the same answer get different verdicts from the two methods",
              tiers.verdictFor("Backish", true) == VisibilityDeclaration.Verdict.VIOLATES
              && tiers.clientVerdictFor("Backish", true)
                 == VisibilityDeclaration.ClientVerdict.NOT_JUDGED);

        section("With the arm confirmed: the chain decides, and the one cell it cannot");
        VisibilityDeclaration.Arm fo = VisibilityDeclaration.Arm.FRONT_OFFICE;
        VisibilityDeclaration.Arm bo = VisibilityDeclaration.Arm.BACK_OFFICE;
        check("the two arm codes are the ones the server signs into a token",
              fo.code().equals("fo") && bo.code().equals("bo")
              && VisibilityDeclaration.Arm.ofCode("bo") == bo
              && VisibilityDeclaration.Arm.ofCode("super") == null
              && VisibilityDeclaration.Arm.ofCode(null) == null);
        check("declared bo, answered a front office: the caller is OUTSIDE, so it is the finding",
              tiers.clientVerdictFor("Backish", true, fo)
              == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("declared bo, answered a back office: inside, so as declared",
              tiers.clientVerdictFor("Backish", true, bo)
              == VisibilityDeclaration.ClientVerdict.ALLOWED_TO_A_CLIENT);
        check("declared bo, REFUSED to a back office: inside and refused, so the page does not work",
              tiers.clientVerdictFor("Backish", false, bo)
              == VisibilityDeclaration.ClientVerdict.REFUSED_THOUGH_PERMITTED);
        check("declared bo, refused to a front office: outside and refused, the control holding",
              tiers.clientVerdictFor("Backish", false, fo)
              == VisibilityDeclaration.ClientVerdict.CLOSED_TO_CLIENTS);
        // THE PAIR THAT MUST NOT FOLD TOGETHER, one tier in from REFUSED_THOUGH_PUBLIC/CLOSED. One
        // refusal is a control doing its job and the other is a staff screen that cannot read its own
        // table; the arm is the only thing that tells them apart.
        check("so ONE root's two refusals are opposite verdicts, decided only by the arm",
              tiers.clientVerdictFor("Backish", false, bo)
              != tiers.clientVerdictFor("Backish", false, fo));
        check("a wider root is satisfied by any arm: public answered a front office is as declared",
              tiers.clientVerdictFor("Openly", true, fo)
              == VisibilityDeclaration.ClientVerdict.ALLOWED_TO_A_CLIENT
              && tiers.clientVerdictFor("Openly", true, bo)
                 == VisibilityDeclaration.ClientVerdict.ALLOWED_TO_A_CLIENT);
        check("none and server are above every arm, so they judge the same with one and without",
              tiers.clientVerdictFor("Nobodys", true, bo)
              == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT
              && tiers.clientVerdictFor("Serverly", true, fo)
                 == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("reviewed is judged by nothing, arm or no arm",
              tiers.clientVerdictFor("Theirs", true, bo)
              == VisibilityDeclaration.ClientVerdict.NOT_JUDGED);
        // THE ONE UNDECIDABLE CELL. A back-office token says back office; whether that session is also
        // a platform administrator is not in it, so either verdict would be a statement about the slot
        // name somebody typed. A front-office arm on the same root IS decidable, because fo is below
        // super whatever else is true -- and losing that was the cost of the old blanket NOT_JUDGED.
        check("declared super asked by a BACK OFFICE: not judged, because the token does not say",
              tiers.clientVerdictFor("Platformly", true, bo)
              == VisibilityDeclaration.ClientVerdict.NOT_JUDGED
              && tiers.clientVerdictFor("Platformly", false, bo)
                 == VisibilityDeclaration.ClientVerdict.NOT_JUDGED);
        check("declared super answered a FRONT office: judged, and it is the finding",
              tiers.clientVerdictFor("Platformly", true, fo)
              == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("declared super refused to a front office: judged, and it is the control",
              tiers.clientVerdictFor("Platformly", false, fo)
              == VisibilityDeclaration.ClientVerdict.CLOSED_TO_CLIENTS);
        check("judgesClients is DERIVED from clientVerdictFor rather than restating the tiers",
              tiers.judgesClients("Backish", fo) && tiers.judgesClients("Backish", bo)
              && !tiers.judgesClients("Backish", null)
              && tiers.judgesClients("Nobodys", null)
              && !tiers.judgesClients("Platformly", bo) && tiers.judgesClients("Platformly", fo)
              && !tiers.judgesClients("Theirs", fo) && !tiers.judgesClients("Unheard", fo));

        section("A guest is its own arm: a cart-link session is judged at the g tier, not as a member");
        // ADDED 2026-12-07 with the guest slot. A guest's token is signed `fo`, so judged by its token a guest
        // was a member, and every fo class GuestTierReadPolicy correctly refuses read as "refused though
        // permitted" on every run -- the instrument reporting the control as the fault.
        VisibilityDeclaration.Arm g = VisibilityDeclaration.Arm.GUEST;
        check("the guest arm's code is g and it reaches the g tier",
              g.code().equals("g") && VisibilityDeclaration.Arm.ofCode("g") == g
              && g.reaches() == VisibilityDeclaration.Audience.GUEST);
        check("a front-office session cached as the guest is the guest arm",
              VisibilityDeclaration.Arm.codeForSession("fo", VisibilityDeclaration.Arm.GUEST_USERNAME).equals("g"));
        check("a member's front-office session is not, and neither is a back-office one under that name",
              VisibilityDeclaration.Arm.codeForSession("fo", "someone@example.invalid").equals("fo")
              && VisibilityDeclaration.Arm.codeForSession("bo", VisibilityDeclaration.Arm.GUEST_USERNAME).equals("bo")
              && VisibilityDeclaration.Arm.codeForSession(null, VisibilityDeclaration.Arm.GUEST_USERNAME) == null);
        check("declared fo, refused to a guest: outside, the guest tier holding -- not a broken page",
              tiers.clientVerdictFor("Memberly", false, g) == VisibilityDeclaration.ClientVerdict.CLOSED_TO_CLIENTS);
        check("declared fo, answered a guest: the finding",
              tiers.clientVerdictFor("Memberly", true, g) == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("while the same refusal to a MEMBER is the page not working",
              tiers.clientVerdictFor("Memberly", false, fo) == VisibilityDeclaration.ClientVerdict.REFUSED_THOUGH_PERMITTED);
        check("declared g, answered a guest: as declared; refused: the page not working",
              tiers.clientVerdictFor("Guestly", true, g) == VisibilityDeclaration.ClientVerdict.ALLOWED_TO_A_CLIENT
              && tiers.clientVerdictFor("Guestly", false, g) == VisibilityDeclaration.ClientVerdict.REFUSED_THOUGH_PERMITTED);
        check("public is inside the guest tier",
              tiers.clientVerdictFor("Openly", true, g) == VisibilityDeclaration.ClientVerdict.ALLOWED_TO_A_CLIENT);
        check("bo and super answered a guest: findings, judged (unlike super asked by a back office)",
              tiers.clientVerdictFor("Backish", true, g) == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT
              && tiers.clientVerdictFor("Platformly", true, g) == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);
        check("and a token-bound root binds a guest as it binds a member",
              tiny.clientVerdictFor("Keyed", false, g) == VisibilityDeclaration.ClientVerdict.CLOSED_TO_CLIENTS
              && tiny.clientVerdictFor("Keyed", true, g) == VisibilityDeclaration.ClientVerdict.SERVED_TO_A_CLIENT);

        section("The audience order IS the lattice, so the next tier can rest on it");
        // Declared in the javadoc as public < g < fo < bo < super < server, and read off the ordinals by
        // anything that judges a wider tier later. A reordering that looked like tidying would silently
        // invert it, which is exactly the shape of thing this file's other checks exist for.
        check("public is the widest",
              VisibilityDeclaration.Audience.PUBLIC.ordinal()
              < VisibilityDeclaration.Audience.GUEST.ordinal());
        check("and the chain runs g < fo < bo < super < server",
              VisibilityDeclaration.Audience.GUEST.ordinal()
              < VisibilityDeclaration.Audience.FRONT_OFFICE.ordinal()
              && VisibilityDeclaration.Audience.FRONT_OFFICE.ordinal()
                 < VisibilityDeclaration.Audience.BACK_OFFICE.ordinal()
              && VisibilityDeclaration.Audience.BACK_OFFICE.ordinal()
                 < VisibilityDeclaration.Audience.SUPER.ordinal()
              && VisibilityDeclaration.Audience.SUPER.ordinal()
                 < VisibilityDeclaration.Audience.SERVER.ordinal());
        check("none and reviewed sit outside it, after every tier that is in it",
              VisibilityDeclaration.Audience.NONE.ordinal()
              > VisibilityDeclaration.Audience.SERVER.ordinal()
              && VisibilityDeclaration.Audience.REVIEWED.ordinal()
                 > VisibilityDeclaration.Audience.NONE.ordinal());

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
