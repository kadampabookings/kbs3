package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;

import java.util.ArrayList;
import java.util.List;

/**
 * One probe per entity in the domain model, so the question becomes "which roots are open?".
 *
 * <h3>Why a sweep and not more entries in the catalogue</h3>
 *
 * <p>{@link Probes} is thirty hand-written questions, and every one of them was written because somebody
 * already suspected the answer. That is the wrong shape for the failure this arc keeps finding. The five
 * roots discovered open in November — {@code History}, {@code Mail}, {@code MoneyTransfer},
 * {@code DocumentLine}, {@code Attendance} — were not probes that failed. They were roots nobody had
 * written a probe for, found by reading two weeks of production logs in December. The model knew all five
 * the whole time.
 *
 * <p>{@code select count(1) as n from <Entity>} for every entity, as every caller kind, is mechanical and
 * would have found all five in one run. It changes what the tool is for: from <i>is this root still
 * closed?</i> to <i>which roots are open?</i>
 *
 * <h3>Why these probes carry no invariant, and why that is not a gap</h3>
 *
 * <p>Because there is no answer to assert. Some roots are SUPPOSED to answer a caller with no session —
 * {@code Event}, {@code Organization} and {@code Site} are read by the public booking pages before anybody
 * signs in — so asserting zero across the model would assert working pages shut. That is not hypothetical:
 * it is the reason {@code documents-without-session} and {@code attendances-without-session} were written
 * to assert NOTHING, and the reason {@code invitation.token} cost five weeks.
 *
 * <p>A sweep's verdict comes from comparison instead: record what every root answered, re-run after a
 * flip, and report what MOVED. An invariant catches the relations somebody predicted; a diff catches the
 * ones nobody did — which is the gap on 11 November, when a number changed with nobody comparing. The
 * recording half lives beside the executable, in the front end that has a disk.
 *
 * <h3>Two probes per entity, because anonymity is a property of the probe</h3>
 *
 * <p>{@link Probe#anonymous} decides whether a step is asked with no session at all, so "every caller
 * kind" cannot be one probe asked several ways. Each entity therefore gets a signed-out probe and a
 * signed-in one, and the signed-in one is asked once per caller slot the scenario names.
 *
 * <h3>What a sweep costs, which is not nothing</h3>
 *
 * <p>139 entities against three callers plus anonymous is 556 counts, where the whole curated catalogue is
 * about thirty. Some are counts over millions of rows: {@code Attendance} answers 6,717,081 and
 * {@code DocumentLine} 1,389,489. Timed rather than estimated — the signed-out half alone is four to six
 * seconds against staging over three runs, so the full four-caller run is tens of seconds there. Production
 * holds more rows and, unlike staging, live booking traffic, and has not been timed. A run to start
 * deliberately, not a check to put in a loop. Two entities
 * sit on tables the deny list denies whole ({@code magic_link}, {@code gateway_parameter}): those are
 * refused, and each refusal writes a line into the production read-aspect census, which
 * {@code scripts/check-prod-logs-read-aspect.sh} section 2 reads. Two lines, not the deny scenario's
 * thirteen, and the same rule applies — record the run.
 *
 * @author Claude Code
 */
public final class EntitySweep {

    /**
     * What every generated probe's name begins with.
     *
     * <p>Namespaced so a generated name can never collide with a curated one. {@link Probes} refuses a
     * duplicate name and {@code ProbeCatalogueCheck} refuses two probes sharing a statement AND a caller —
     * and {@code persons-visible} is already {@code select count(1) as n from Person}, so a sweep that
     * named its probes after the entity alone would collide on the first entity anybody had thought about.
     */
    public static final String NAME_PREFIX = "sweep:";

    /** What a signed-out probe's name ends with, so the two halves of an entity read apart in a report. */
    public static final String ANONYMOUS_SUFFIX = "@nobody";

    private EntitySweep() {
    }

    /** The statement this sweep asks of one entity. Public because the recorded census is keyed by it. */
    public static String statementFor(String entity) {
        return "select count(1) as n from " + entity;
    }

    /** The probe name for one entity, asked by the given caller kind. */
    public static String probeName(String entity, boolean anonymous) {
        return NAME_PREFIX + entity + (anonymous ? ANONYMOUS_SUFFIX : "");
    }

    /** Whether this name was generated here rather than written by hand. */
    public static boolean isSweptName(String probeName) {
        return probeName != null && probeName.startsWith(NAME_PREFIX);
    }

    /** The entity a generated probe asks about, or null when the name is not one of ours. */
    public static String entityOf(String probeName) {
        if (!isSweptName(probeName))
            return null;
        String rest = probeName.substring(NAME_PREFIX.length());
        return rest.endsWith(ANONYMOUS_SUFFIX)
               ? rest.substring(0, rest.length() - ANONYMOUS_SUFFIX.length())
               : rest;
    }

    /**
     * One probe for one entity.
     *
     * <p>{@link Audience} is null — neither arm refuses it, because the question is about the root and not
     * about which app asks. {@code showsPersonalData} is false and {@code rowsDql} is null for every
     * generated probe without exception: a sweep is counts, and a generated statement that could project
     * columns would be a generated way to print 139 tables' worth of personal data behind one flag.
     */
    public static Probe probeFor(String entity, boolean anonymous) {
        if (entity == null || entity.isBlank())
            throw new IllegalArgumentException("A swept probe needs an entity name");
        return new Probe(probeName(entity, anonymous),
                         anonymous
                             ? "What a caller with NO SESSION reads of " + entity
                             : "What this caller reads of " + entity,
                         Probe.Coverage.UNREVIEWED,
                         null,
                         anonymous,
                         statementFor(entity),
                         List.of(),
                         null,
                         List.of(),
                         false);
    }

    /**
     * Every generated probe, in the model's own order, for the caller kinds asked for.
     *
     * @param entities       the entity names, as the domain model spells them
     * @param withAnonymous  include the signed-out probe for each entity
     * @param withCallers    include the signed-in probe for each entity
     */
    public static List<Probe> probes(List<String> entities, boolean withAnonymous, boolean withCallers) {
        if (entities == null || entities.isEmpty())
            throw new IllegalArgumentException("The model named no entity to sweep. The sweep reads the"
                + " model snapshot in this build, so an empty list means the model did not load rather"
                + " than that there is nothing to ask — and a sweep of nothing would report a clean run.");
        if (!withAnonymous && !withCallers)
            throw new IllegalArgumentException("A sweep with neither the signed-out nor the signed-in"
                                               + " probes would ask nothing at all");
        List<Probe> probes = new ArrayList<>();
        for (String entity : entities) {
            if (withAnonymous)
                probes.add(probeFor(entity, true));
            if (withCallers)
                probes.add(probeFor(entity, false));
        }
        return List.copyOf(probes);
    }

    /**
     * The scenario a sweep run is, built here and never registered in {@link Scenarios}.
     *
     * <p>Deliberately not a catalogue entry. {@link Scenarios} is built at class-initialisation, and the
     * domain model is read from the snapshot once the platform is up — so a static sweep would be built
     * from a model that had not loaded and would be silently EMPTY. An empty scenario is legal and reports
     * a clean run, which is the one failure shape this project has twice paid for. Building it at the
     * moment of the run means the model is either there or the refusal above fires.
     *
     * @param callerSlots the signed-in callers to ask as; may be empty when only the signed-out half is run
     */
    public static Scenario scenario(List<String> entities, List<String> callerSlots,
                                    boolean withAnonymous) {
        List<String> slots = callerSlots == null ? List.of() : List.copyOf(callerSlots);
        List<Probe> probes = probes(entities, withAnonymous, !slots.isEmpty());
        return new Scenario("sweep",
                            "Every entity in the model, counted as each caller — the census behind"
                            + " \"which roots are open?\". No invariants: the verdict is the diff against"
                            + " the recorded run.",
                            Scenario.Kind.RUN,
                            probes,
                            slots,
                            null,
                            null);
    }
}
