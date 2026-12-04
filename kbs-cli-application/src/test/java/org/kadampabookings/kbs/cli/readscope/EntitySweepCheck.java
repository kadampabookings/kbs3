package org.kadampabookings.kbs.cli.readscope;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * That a generated probe is the same kind of thing as a written one, and cannot be mistaken for one.
 *
 * <h3>What is worth checking about generated code</h3>
 *
 * <p>Not the statement — {@code select count(1) as n from X} is one line and a reader can see it. What is
 * worth checking is everything the generation could get wrong AT SCALE, where one mistake is 139 mistakes
 * and none of them has a comment beside it saying what it meant.
 *
 * <p>Three in particular. A generated name that could collide with a curated one would make
 * {@link Probes} throw at class-initialisation on some future entity, which is a failure at a moment
 * nobody is looking. A generated probe that could show ROWS would be a generated way to print the whole
 * database behind one flag. And a generated probe that carried an invariant would assert an answer nobody
 * decided — the exact mistake of asserting a working page shut.
 *
 * @author Claude Code
 */
public class EntitySweepCheck {

    static int pass, fail;

    public static void main(String[] args) {

        List<Probe> both = EntitySweep.probes(List.of("Person", "Event", "History"), true, true);

        section("Every entity gets a signed-out probe and a signed-in one");
        check("three entities, both halves, six probes", both.size() == 6);
        check("half of them ask with no session",
              both.stream().filter(Probe::anonymous).count() == 3);
        check("and half with one",
              both.stream().filter(p -> !p.anonymous()).count() == 3);
        check("the two halves of one entity are told apart by name",
              !EntitySweep.probeName("Person", true).equals(EntitySweep.probeName("Person", false)));
        check("and carry the same statement, because it is the same question asked by somebody else",
              EntitySweep.probeFor("Person", true).dql()
                  .equals(EntitySweep.probeFor("Person", false).dql()));

        section("A generated name can never be a curated one");
        // Probes.register throws on a duplicate name and ProbeCatalogueCheck refuses two probes sharing a
        // statement AND a caller. persons-visible is ALREADY `select count(1) as n from Person`, so a
        // sweep that named its probes after the entity would collide on the first entity anybody had
        // thought about -- at class-initialisation, in whichever future run first touched the catalogue.
        Set<String> curated = Probes.all().stream().map(Probe::name).collect(Collectors.toSet());
        check("no generated name is a curated name",
              both.stream().map(Probe::name).noneMatch(curated::contains));
        check("every generated name is namespaced",
              both.stream().map(Probe::name).allMatch(EntitySweep::isSweptName));
        check("no curated name is",
              curated.stream().noneMatch(EntitySweep::isSweptName));
        check("and the entity reads back out of either half",
              "Person".equals(EntitySweep.entityOf(EntitySweep.probeName("Person", true)))
              && "Person".equals(EntitySweep.entityOf(EntitySweep.probeName("Person", false))));
        check("a name that is not ours reads back as nothing",
              EntitySweep.entityOf("persons-visible") == null
              && EntitySweep.entityOf(null) == null);

        section("A generated probe can show nothing but a count");
        // The one property that must hold for ALL of them without exception: 139 generated row-statements
        // behind --rows --confirm-personal-data would be a generated way to print every table in the
        // database, which is the thing this instrument exists to measure rather than to do.
        check("none has a row form", both.stream().noneMatch(Probe::hasRows));
        check("none declares personal data, because none can show any",
              both.stream().noneMatch(Probe::showsPersonalData));
        check("none takes a parameter, so nothing a run supplies reaches a generated statement",
              both.stream().allMatch(p -> p.parameters().isEmpty()));
        check("every statement is a count",
              both.stream().allMatch(p -> p.dql().startsWith("select count(1) as n from ")));
        check("and names its own entity and nothing else",
              EntitySweep.probeFor("History", true).dql().endsWith(" History"));

        section("A generated probe asserts nothing, which is the point");
        // Event, Organization and Site answer a caller with no session because the public booking pages
        // read them. An invariant here would assert them shut -- the mistake already recorded against
        // documents-without-session and attendances-without-session. The verdict is the census diff.
        check("no generated probe carries an invariant",
              both.stream().allMatch(p -> p.invariants().isEmpty()));
        check("every one is UNREVIEWED",
              both.stream().allMatch(p -> p.coverage() == Probe.Coverage.UNREVIEWED));
        check("and belongs to neither arm, because the question is about the root",
              both.stream().allMatch(p -> p.audience() == null));

        section("An empty model is refused rather than swept");
        // THE failure this refusal exists for: the model is read once the platform is up, and
        // DomainModelDescription.classes returns an EMPTY LIST rather than throwing when it cannot be
        // read. A sweep built from that would ask nothing and report a clean run -- the shape this
        // project has paid for twice (DeviceLoginApprovalUrlCheck, AnonymousQueryCheck).
        check("no entities is refused", refuses(() -> EntitySweep.probes(List.of(), true, true)));
        check("null is refused too", refuses(() -> EntitySweep.probes(null, true, true)));
        check("and the refusal says the model did not load, not that there is nothing to ask",
              because(() -> EntitySweep.probes(List.of(), true, true)).contains("did not load"));
        check("asking for neither half is refused",
              refuses(() -> EntitySweep.probes(List.of("Person"), false, false)));
        check("a probe with no entity is refused",
              refuses(() -> EntitySweep.probeFor("", true))
              && refuses(() -> EntitySweep.probeFor(null, true)));

        section("The scenario is a scenario, and asks what it was given");
        Scenario anonymousOnly = EntitySweep.scenario(List.of("Person", "Event"), List.of(), true);
        check("with no slots it is the signed-out half alone", anonymousOnly.probes().size() == 2);
        check("and every probe in it is anonymous, which is what lets it name no caller",
              anonymousOnly.probes().stream().allMatch(Probe::anonymous));
        Scenario both2 = EntitySweep.scenario(List.of("Person", "Event"), List.of("bo", "fo"), true);
        check("with slots it is both halves", both2.probes().size() == 4);
        check("and asks as each of them", both2.callerSlots().equals(List.of("bo", "fo")));
        check("it counts rather than analyses", both2.kind() == Scenario.Kind.RUN);
        check("it names no baseline, because nothing in it compares against one",
              both2.baselineSlot() == null
              && both2.probes().stream().flatMap(p -> p.invariants().stream())
                      .noneMatch(Invariant::needsUnscopedBaseline));
        check("and no administrator, which only an analysing scenario may have",
              both2.adminSlot() == null);
        check("signed-in only drops the anonymous half",
              EntitySweep.scenario(List.of("Person"), List.of("bo"), false).probes().size() == 1);

        section("It is NOT in the catalogue, and that is deliberate");
        // Scenarios is built at class-initialisation and the model is read later, so a registered sweep
        // would be built from a model that had not loaded -- silently empty, reporting a clean run.
        check("no scenario called 'sweep' is registered", Scenarios.byName("sweep") == null);
        check("and no registered scenario holds a generated probe",
              Scenarios.all().stream().flatMap(s -> s.probes().stream())
                       .noneMatch(p -> EntitySweep.isSweptName(p.name())));

        System.out.println();
        System.out.println("EntitySweepCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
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
