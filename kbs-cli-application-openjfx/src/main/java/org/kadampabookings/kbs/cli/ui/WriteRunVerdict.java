package org.kadampabookings.kbs.cli.ui;

/**
 * What a finished write run says, and therefore what colour the status bar is.
 *
 * <p>The window chooses the colour from the sentence's first character — {@code styleStatus} reads it,
 * nothing else — so the mark IS the verdict and the words only explain it.
 *
 * <h3>The three states, and the two that are easy to get wrong</h3>
 *
 * <p>The read sweep learned both of these, and the write side inherits them pointing the other way:
 *
 * <ul>
 *   <li><b>Green must not mean "nothing was allowed."</b> This is the trap the write side actually
 *       walked into. The member census came back 0 allowed, 137 refused — and 170 steps NOT MEASURED,
 *       because the sweep must read a row before it can aim a write and the read scope refused it. A
 *       bar reading "nothing got through" would have been true of the 137 and silent about the 170,
 *       and the better the read scope gets, the blinder the write sweep is. Unmeasured steps keep the
 *       bar out of green, always.</li>
 *   <li><b>Red must not mean "something was allowed."</b> The back office is supposed to write: 205 of
 *       its 307 steps are allowed and that is the system working. A bar red on every back-office run
 *       is a bar nobody reads, which is the same failure the read side names for its 82 standing
 *       findings.</li>
 * </ul>
 *
 * <p>What IS red is a write that LANDED. {@code committed} is the one outcome this whole instrument
 * exists to prevent — every probe carries a companion that must fail, so a commit means the companion
 * did not and a real row is sitting on a real server. It outranks every other signal in the sentence,
 * because it is the only one that needs somebody to go and look now.
 *
 * @author Claude Code
 */
final class WriteRunVerdict {

    /** Mirrors the window's own marks; {@code styleStatus} switches on exactly these. */
    static final String PROBLEM = "✖", SUCCESS = "✓";

    private WriteRunVerdict() {
    }

    /**
     * The sentence for a census — {@code write-sweep}, which declares no expectations.
     *
     * <p>A census cannot be judged step by step: nothing here knows that the back office SHOULD be
     * able to update an event. So it reports what it measured and what it could not, and only the
     * faults are red.
     *
     * @param noRow steps with no row this caller could see, so nothing to aim at — UNMEASURED
     */
    static String census(String caller, int allowed, int refused, int noRow,
                         int committed, int toolFailures, boolean stopped) {
        if (committed > 0)
            return PROBLEM + " " + committed + (committed == 1 ? " write COMMITTED" : " writes COMMITTED")
                + " as " + caller + " — a probe's companion did not fail and the row is still there."
                + " Find it before anything else.";
        if (stopped)
            return PROBLEM + " The census stopped before the end, so what it did not reach is unknown.";
        if (toolFailures > 0)
            return PROBLEM + " " + toolFailures + " step" + (toolFailures == 1 ? "" : "s")
                + " could not be asked at all, so this run measured less than it lists.";
        int measured = allowed + refused;
        if (measured == 0)
            return "Nothing measured as " + caller + ": no step had a row to aim at.";
        if (noRow > 0)
            // NOT green. See the class javadoc: this is the member census, and the silence is the point.
            return noRow + " of " + (measured + noRow) + " steps had no row to aim at and were NOT"
                + " measured — as " + caller + ", " + allowed + " allowed, " + refused + " refused.";
        return SUCCESS + " All " + measured + " steps measured as " + caller + " — " + allowed
            + " allowed, " + refused + " refused, nothing committed.";
    }

    /**
     * The sentence for a run across several callers.
     *
     * <p>The same two traps as a single run, with one more: a run that asked three callers and judged
     * none of them — all back-office, so every answer a reading — must not look like a clean sweep.
     * It is reported as what it is, with the count of what was actually judged leading.
     *
     * @param judged    shapes asked as a caller these rules are written about, and matched
     * @param readings  shapes asked as a caller they are not written about, so judged as neither
     */
    static String across(int callers, int judged, int mismatched, int notRun, int readings,
                         int committed) {
        String as = callers == 1 ? "" : " across " + callers + " callers";
        if (committed > 0)
            return PROBLEM + " " + committed + (committed == 1 ? " write COMMITTED" : " writes COMMITTED")
                + as + " — the row is still there. Find it before anything else.";
        if (mismatched > 0)
            return PROBLEM + " " + mismatched + " of " + (judged + mismatched) + " judged shapes did"
                + " not do what the rule says" + as + " — a rule has changed, or the probe is wrong.";
        if (judged == 0 && readings > 0)
            return readings + " shapes asked" + as + ", and NONE was judged: these declare what a"
                + " MEMBER may write, and no front-office caller was among them.";
        if (judged + readings == 0)
            return "Nothing was asked" + as + ": no shape had an id to aim at.";
        if (notRun > 0)
            return judged + " shapes as designed" + as + ", but " + notRun + " not run for want of an"
                + " id — so this says nothing about " + (notRun == 1 ? "it" : "them") + "."
                + (readings > 0 ? "  " + readings + " more were readings, not verdicts." : "");
        return SUCCESS + " All " + judged + " judged shapes as designed" + as
            + " — own allowed, others refused, nothing committed."
            + (readings > 0 ? "  " + readings + " more were readings, not verdicts." : "");
    }

    /**
     * The sentence for shapes asked as a caller they were never written about.
     *
     * <p>{@code WriteShapes} says what it is in its first line: the writes a MEMBER legitimately makes.
     * Asked as a back-office caller, three of them come back allowed — and that is the back office
     * working, not a rule failing. The fields sweep settled this for columns already: a staff-only
     * column asked by a caller outside staff is never a verdict, it is a reading. Same here, and for
     * the same reason — a bar that reports four failures every time somebody runs it as staff is a bar
     * that gets ignored on the run where the four mean something.
     */
    static String notAMember(String caller, int asked, String audience, int committed) {
        if (committed > 0)
            return PROBLEM + " " + committed + (committed == 1 ? " write COMMITTED" : " writes COMMITTED")
                + " as " + caller + " — the row is still there. Find it before anything else.";
        return asked + " shapes asked as " + caller + ", a " + audience + " caller — and these declare"
            + " what a MEMBER may write, so none of these answers is a verdict. Sign in a front-office"
            + " slot to have them judged.";
    }

    /**
     * The sentence for the real shapes — {@code write-shapes}, which DOES declare what it expects.
     *
     * <p>Here a verdict is possible, because each shape says in advance whether the rule should allow
     * it. A mismatch is red and names itself: it is either a rule that has stopped working or a probe
     * that is wrong, and both need looking at. Twice so far it has been the probe.
     *
     * @param notRun shapes left out because an id was not given, or the caller had no such row
     */
    static String shapes(String caller, int matched, int mismatched, int notRun, int committed) {
        if (committed > 0)
            return PROBLEM + " " + committed + (committed == 1 ? " write COMMITTED" : " writes COMMITTED")
                + " as " + caller + " — the row is still there. Find it before anything else.";
        if (mismatched > 0)
            return PROBLEM + " " + mismatched + " of " + (matched + mismatched) + " shapes did not do"
                + " what the rule says, as " + caller + " — a rule has changed, or the probe is wrong.";
        if (matched == 0)
            return "No shape could be built for " + caller + ": none of the ids it needed was available.";
        if (notRun > 0)
            // Same rule as the census: a half nobody ran is not a half that passed.
            return matched + " shapes as designed as " + caller + ", but " + notRun + " not run for"
                + " want of an id — so this says nothing about " + (notRun == 1 ? "it" : "them") + ".";
        return SUCCESS + " All " + matched + " shapes as designed as " + caller
            + " — own allowed, others refused, nothing committed.";
    }
}
