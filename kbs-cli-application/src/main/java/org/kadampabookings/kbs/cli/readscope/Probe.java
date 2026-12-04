package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.Audience;

import java.util.List;
import java.util.Map;

/**
 * One question this tool knows how to ask, and what must be true of the answer.
 *
 * <h3>The shape, and where it departs from the design note</h3>
 *
 * <p>The note specified {@code {name, dql, params, invariant}} so that an arbitrary statement would later be
 * the same record with no invariant, and nothing would have to be restructured to let one in. That holds: an
 * arbitrary statement is this record with no invariants and no audience. Four differences, each forced by the
 * note's own content:
 *
 * <ul>
 *   <li><b>{@code invariants} is a list.</b> The note's table pairs three relations with one probe —
 *       {@code scoped <= unscoped} always, {@code = 0} where no grant reaches the event, {@code = unscoped}
 *       where one does. A single field would have meant choosing which of them to check.</li>
 *   <li><b>{@code audience} may be null</b>, meaning "either arm". The note's {@code unenforced-root} probe is
 *       listed as "both — must not change at a flip", and that is the point of it.</li>
 *   <li><b>{@code parameters}</b> names what the operator must supply, in {@code $1} order. It is the names,
 *       not the values: a probe is a question, and the event it is asked about belongs to the run.</li>
 *   <li><b>{@code rowsDql}</b>, because a count and the rows behind it are two statements. Deriving one from
 *       the other by rewriting a select list is the kind of string surgery that works until a probe has a join
 *       in it.</li>
 * </ul>
 *
 * <p>A fifth arrived with the client read deny probes: <b>{@code fixedParameters}</b>, values the
 * CATALOGUE binds rather than the run. One probe needs it. The equality exception on a capability column
 * can only be exercised against a BOUND parameter — {@code CapabilityColumnWalk} requires a
 * {@code ParameterReference} and refuses a literal — and the value that proves it must be one that matches
 * nothing. Left to the run, the instruction becomes "type a token here", and the obliging answer is a live
 * one in a shell history. So a fixed parameter is not a default a run may override: supplying one is
 * refused, and {@link #fixedParameterRefusal} says why.
 *
 * <h3>{@code showsPersonalData}</h3>
 *
 * <p>Not a prohibition, a speed bump — the note's words. Such a probe answers with counts unless {@code --rows}
 * is passed with {@code --confirm-personal-data}, so the instrument does not casually do at scale the thing it
 * exists to detect. A count of 59,714 where the invariant expects "the caller's own" makes the point without a
 * name on screen.
 *
 * @author Claude Code
 */
public record Probe(String name,
                    String summary,
                    Coverage coverage,
                    Audience audience,
                    boolean anonymous,
                    String dql,
                    List<String> parameters,
                    String rowsDql,
                    List<Invariant> invariants,
                    boolean showsPersonalData,
                    Map<String, Object> fixedParameters) {

    /**
     * A probe as everything before the deny-list group was written: every parameter supplied by the run.
     *
     * <p>Kept so that twenty existing entries did not have to gain an empty map each to say they have no
     * fixed values, which is a line of noise per probe for a fact their parameter list already tells you.
     */
    public Probe(String name, String summary, Coverage coverage, Audience audience, boolean anonymous,
                 String dql, List<String> parameters, String rowsDql, List<Invariant> invariants,
                 boolean showsPersonalData) {
        this(name, summary, coverage, audience, anonymous, dql, parameters, rowsDql, invariants,
             showsPersonalData, Map.of());
    }

    public Probe {
        parameters = parameters == null ? List.of() : List.copyOf(parameters);
        invariants = invariants == null ? List.of() : List.copyOf(invariants);
        fixedParameters = fixedParameters == null ? Map.of() : Map.copyOf(fixedParameters);
        // A fixed value for a placeholder the statement does not have binds nothing and would read, in
        // the catalogue, as a value being supplied.
        for (String fixed : fixedParameters.keySet())
            if (!parameters.contains(fixed))
                throw new IllegalArgumentException("Probe '" + name + "' fixes '" + fixed + "', which is"
                                                   + " not one of its parameters");
        // REFUSED rather than defaulted. A probe with no coverage is one nobody has said anything about,
        // and the harmless-looking default — "unknown" — is the one that would quietly accumulate: a
        // catalogue where half the entries say nothing answers no question at all. Making it a property
        // of the type means a probe added next year cannot skip it, which no check can promise.
        if (coverage == null)
            throw new IllegalArgumentException("Probe '" + name + "' must say what its coverage is");
    }

    /**
     * Where the control this probe measures has got to.
     *
     * <h3>Four, and the fourth is the one that was nearly missed</h3>
     *
     * <p>Three were asked for — covered, being worked on, known gap — and two of the thirteen probes fit
     * none of them. {@code unenforced-root} is deliberately OUTSIDE the enforced roots, and exists to
     * catch enforcement leaking somewhere nobody reviewed; {@code cart-lookup-without-session} must stay
     * ABOVE zero, and exists to catch a fix that went one notch too wide and stopped people paying.
     * Filing either under "gap" would invert what it is for, and a reader skimming for gaps to close
     * would find two entries whose correct state is the one they are in.
     *
     * <p>So {@link #BY_DESIGN} is not a fourth flavour of incomplete. It is the opposite: these answers
     * are right, and the probe is the alarm that they changed.
     */
    public enum Coverage {

        /** The control is in place, and this probe asserts it still holds. */
        ENFORCED("enforced", "the control is in place and this asserts it"),

        /** The control is being built, or is built and not yet proven by a run. */
        IN_PROGRESS("in progress", "being secured — measured, not yet settled"),

        /** Open, and known to be. The reason it is still open belongs in the probe's own comment. */
        KNOWN_GAP("known gap", "open, and known to be"),

        /** The answer is deliberate; this probe is the alarm for it changing. */
        BY_DESIGN("by design", "deliberate — this watches for it changing"),

        /**
         * Generated from the domain model, and nobody has ruled on it.
         *
         * <p>The only value a CURATED probe may not carry, and the only one the sweep ever carries. The
         * four above are positions somebody took; this one is the absence of a position, which is the
         * whole point of {@link EntitySweep} — it asks the roots nobody thought to write a probe for, and
         * the November findings (History, Mail, MoneyTransfer, DocumentLine, Attendance) were all of them.
         *
         * <p>So it carries NO invariant, and that is deliberate rather than unfinished. A swept root has
         * no expected answer: {@code Event} and {@code Organization} answer a caller with no session
         * because the public booking pages read them, and asserting zero across the model would assert a
         * working page shut — the mistake already recorded against {@code DocumentLine} and
         * {@code Attendance}. The verdict comes from the recorded census instead: see the sweep's diff.
         */
        UNREVIEWED("unreviewed", "generated from the model — nobody has ruled on this root");

        private final String label;
        private final String meaning;

        Coverage(String label, String meaning) {
            this.label = label;
            this.meaning = meaning;
        }

        /** Two words for a heading or a column. */
        public String label() {
            return label;
        }

        /** What the label means, for the one place that has room to say. */
        public String meaning() {
            return meaning;
        }
    }

    /** Whether this probe can show rows at all, as opposed to answering only with a count. */
    public boolean hasRows() {
        return rowsDql != null;
    }

    /** How many placeholders the statement binds, fixed ones included. */
    public int parameterCount() {
        return parameters.size();
    }

    /** Whether the catalogue binds this placeholder itself, so a run neither supplies nor may override it. */
    public boolean isFixed(String parameter) {
        return fixedParameters.containsKey(parameter);
    }

    /** The parameters a run must supply, which is the ones the catalogue does not fix. */
    public List<String> runSuppliedParameters() {
        return parameters.stream().filter(p -> !isFixed(p)).toList();
    }

    /**
     * Why a run may not supply a value for this parameter, or null when it may.
     *
     * <p>A refusal rather than a silent override, because the one fixed value in the catalogue is a
     * made-up capability token and the mistake worth refusing is somebody helpfully passing a real one.
     * It would prove nothing a made-up value does not — a parameter matching no row answers 0, and the
     * assertion is that the statement COMPILED and was served — and it would put a live token into a
     * shell history, which is the class of secret this whole tool exists to keep off operators' machines.
     */
    public String fixedParameterRefusal(String parameter) {
        if (!isFixed(parameter))
            return null;
        return "Probe '" + name + "' binds <" + parameter + "> itself, so a run cannot supply one. The"
               + " value is part of the question rather than of the run: it is deliberately a value that"
               + " matches nothing, which proves the statement compiles and is answered just as well as a"
               + " real one would — and a real capability token on a command line is a credential in a"
               + " shell history.";
    }

    /**
     * The values to bind, in {@code $1} order, taking each from the run unless the catalogue fixes it.
     *
     * @param runValues what this run supplies, by parameter name; a missing one binds null
     */
    public Object[] bindValues(Map<String, Object> runValues) {
        Map<String, Object> supplied = runValues == null ? Map.of() : runValues;
        Object[] values = new Object[parameters.size()];
        for (int i = 0; i < values.length; i++) {
            String parameter = parameters.get(i);
            values[i] = isFixed(parameter) ? fixedParameters.get(parameter) : supplied.get(parameter);
        }
        return values;
    }

    /**
     * Why this probe must not be asked by a run with(out) a session, or null when it may.
     *
     * <p>Kept apart from {@link #audienceRefusal} because it is a different question, asked earlier. An
     * arm is a property of a session's token; anonymity is the absence of a session altogether, so there is
     * no token to carry an arm and nothing to confirm. A probe written for a signed-out caller measures
     * what the server hands to anybody, and running it with a session would answer a different question
     * under the same name — which is the whole failure {@code audienceRefusal} exists to prevent, one
     * level further out.
     */
    public String anonymityRefusal(boolean runAnonymously) {
        if (anonymous == runAnonymously)
            return null;
        return anonymous
            ? "Probe '" + name + "' measures what a caller with NO session may read, so it must be run with"
              + " --anonymous. Asked with a session it would answer for that caller instead, under a name"
              + " that says otherwise."
            : "Probe '" + name + "' is written for a signed-in caller and --anonymous was given. With no"
              + " session there is no arm, no grant and no person for it to be about, so the number would"
              + " mean nothing the probe's name claims.";
    }

    /** Why this probe must not be asked under {@code actual}, or null when it may. */
    public String audienceRefusal(Audience actual) {
        if (audience == null || audience == actual)
            return null;
        return "Probe '" + name + "' belongs to the " + audience.optionValue() + " arm, and this session is a "
               + (actual == null ? "(unconfirmed)" : actual.optionValue()) + " one. Asking it here would"
               + " produce a number under the wrong heading: the scope token a read compiles under is chosen"
               + " by the session's audience, so the two arms are different questions, not two views of one.";
    }

    /**
     * Who this probe is meant to be asked by: {@code no session}, {@code either arm}, or the arm's own
     * option value.
     *
     * <p>Extracted from {@link #describe()} because two probes can carry the SAME statement and differ
     * only here. {@code select count(1) as n from Person} is {@code persons-visible} (front office),
     * {@code persons-in-my-centres} (back office) and {@code persons-without-session}; the same holds for
     * {@code Document} across {@code my-bookings}, {@code bookings-in-my-centres} and
     * {@code documents-without-session}. Anywhere those statements are shown or copied together, this is
     * the only thing that says why one of them appears twice -- and a copy of them run by hand answers as
     * ONE caller, so a reader with no caller in front of them would take two equal counts for agreement.
     */
    public String callerLabel() {
        return anonymous ? "no session" : audience == null ? "either arm" : audience.optionValue();
    }

    /** A one-line description for {@code probes} and the help text. */
    public String describe() {
        return name + "  [" + callerLabel() + "]"
               + "  (" + coverage.label() + ")"
               // Only the ones a run must supply are offered as placeholders. Printing a fixed one as
               // <name> would read as an operator's job, and the refusal they would then meet says the
               // opposite — see fixedParameterRefusal.
               + (runSuppliedParameters().isEmpty() ? ""
                  : " <" + String.join("> <", runSuppliedParameters()) + ">")
               + (parameters.size() == runSuppliedParameters().size() ? ""
                  : "  (binds " + String.join(", ", fixedParameters.keySet()) + " itself)")
               + (showsPersonalData ? "  (counts only unless --rows)" : "")
               + "\n    " + summary;
    }
}
