package org.kadampabookings.kbs.cli.readscope;

/**
 * The relations a probe's answer must satisfy — relations, never remembered numbers.
 *
 * <h3>Why not expected counts</h3>
 *
 * <p>Because they rot, and an instrument that fails for the wrong reason stops being run. Between 17 and 23
 * November staging gained a platform super administrator and lost three chat messages and a reaction; a tool
 * asserting "249" would have failed on all three mornings and been switched off before the morning it
 * mattered. Each relation below holds whatever the data is.
 *
 * <h3>Where the unscoped side comes from</h3>
 *
 * <p>From the same probe, run once as a platform super administrator. Such a caller reads under the
 * {@code unrestricted} scope token, whose rules are all null — no predicate at all — so its answer IS the
 * unscoped answer. No database access is needed anywhere in this tool, which is the property that lets an
 * agent run it against staging at all.
 *
 * @author Claude Code
 */
public enum Invariant {

    /**
     * {@code scoped(E) <= unscoped(E)}, for every caller and every event.
     *
     * <p>The one direction that must never happen: a scope that WIDENS a read. It is the cheapest check here
     * and the only one that applies to every probe of every caller, so it is also the one that would catch a
     * condition injected with the wrong precedence — {@code <filter> and A or B} read as
     * {@code (<filter> and A) or B}, which is a real defect this codebase has pinned elsewhere.
     */
    NEVER_WIDER("scoped <= unscoped") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            Long unscoped = measurement.unscopedCount();
            if (unscoped == null)
                return Verdict.notEvaluated(this, "no unscoped baseline has been recorded for this probe and"
                                                  + " parameters — run it once with --as-baseline as a platform"
                                                  + " super administrator");
            if (measurement.scopedCount() <= unscoped)
                return Verdict.holds(this, measurement.scopedCount() + " <= " + unscoped);
            return Verdict.violated(this, "this caller read MORE (" + measurement.scopedCount()
                                          + ") than an unrestricted caller (" + unscoped + "). The scope widened"
                                          + " a read, which is the direction that must never happen.");
        }
    },

    /**
     * {@code scoped(E) = 0} where the caller holds no grant reaching E.
     *
     * <p><b>This is the half the UI rehearsal cannot ask.</b> The support inbox is an event-centric route whose
     * picker only offers events the operator holds, so an operator cannot select an event they should not see,
     * and "shows 0" cannot be observed there. A statement issued outside the UI can ask it, and that is the
     * single reason this tool exists rather than a second sitting at the page.
     */
    EMPTY_WHERE_NOT_GRANTED("scoped = 0 where the caller holds no grant reaching this event") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (!Boolean.FALSE.equals(measurement.reachable()))
                return Verdict.notEvaluated(this, "this event is reachable by this caller (or reachability was"
                                                  + " not stated), so this invariant does not apply");
            // A zero where even an unrestricted caller reads zero is an empty event, not a restriction.
            if (measurement.scopedCount() == 0 && Long.valueOf(0).equals(measurement.unscopedCount()))
                return Verdict.notEvaluated(this, "0, but an unrestricted caller reads 0 as well: this event holds"
                                                  + " none of these rows, so the zero proves nothing");
            if (measurement.scopedCount() == 0)
                return Verdict.holds(this, "0, as it must be");
            return Verdict.violated(this, "this caller read " + measurement.scopedCount() + " row(s) of an event"
                                          + " no grant of theirs reaches. The scope is not restricting.");
        }
    },

    /**
     * {@code scoped(E) = unscoped(E)} where the caller IS granted E.
     *
     * <p>The 11 November failure, stated as a relation: an operator's inbox went from 249 conversations to 0
     * because an unrestricted caller's grant arrays were empty by construction and every rule matched nothing.
     * Nobody would have noticed a subtler wrong number, which is why this compares against the unscoped answer
     * rather than against "looks about right".
     */
    EQUAL_WHERE_GRANTED("scoped = unscoped where the caller is granted this event") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (!Boolean.TRUE.equals(measurement.reachable()))
                return Verdict.notEvaluated(this, "this event is not reachable by this caller (or reachability"
                                                  + " was not stated), so this invariant does not apply");
            Long unscoped = measurement.unscopedCount();
            if (unscoped == null)
                return Verdict.notEvaluated(this, "no unscoped baseline has been recorded for this probe and"
                                                  + " parameters");
            if (measurement.scopedCount() == unscoped)
                return Verdict.holds(this, measurement.scopedCount() + " = " + unscoped);
            return Verdict.violated(this, "this caller read " + measurement.scopedCount() + " of the " + unscoped
                                          + " row(s) an unrestricted caller reads, for an event they ARE granted."
                                          + " This is the 11 November failure: the scope is over-restricting.");
        }
    },

    /**
     * A member reads their own rows and no others.
     *
     * <p>The front-office arm. Its unscoped baseline is the whole table, so equality with it would be the
     * failure rather than the success — what is asserted is that the caller reads strictly less than everybody
     * and never more, with the exact figure checked by eye against the one conversation person 6 is known to
     * hold. A stricter machine-checkable form needs a second identity to compare against, which is a v2
     * question.
     */
    OWN_ROWS_ONLY("a member reads their own rows and no others") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            Long unscoped = measurement.unscopedCount();
            if (unscoped == null)
                return Verdict.notEvaluated(this, "no unscoped baseline has been recorded for this probe");
            if (measurement.scopedCount() > unscoped)
                return Verdict.violated(this, "this member read more (" + measurement.scopedCount()
                                              + ") than the whole table (" + unscoped + ").");
            if (unscoped > 0 && measurement.scopedCount() == unscoped)
                return Verdict.violated(this, "this member read EVERY row (" + unscoped + "). The member arm is"
                                              + " unenforced: a scope that returns the whole table is not a scope.");
            return Verdict.holds(this, measurement.scopedCount() + " of " + unscoped
                                       + " — confirm by eye that it is this member's own");
        }
    },

    /**
     * An entity outside {@code ENFORCED_ROOTS} answers the same for every caller.
     *
     * <p>The tripwire for enforcement leaking past the roots it names. {@code ChatPresence} is deliberately
     * left out of the first flip, so if its count ever differs between a scoped caller and an unrestricted one,
     * a root nobody reviewed has started being enforced.
     */
    UNCHANGED_FOR_EVERY_CALLER("an unenforced root answers the same for every caller") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            Long unscoped = measurement.unscopedCount();
            if (unscoped == null)
                return Verdict.notEvaluated(this, "no unscoped baseline has been recorded for this probe");
            if (measurement.scopedCount() == unscoped)
                return Verdict.holds(this, measurement.scopedCount() + " = " + unscoped);
            return Verdict.violated(this, "this caller read " + measurement.scopedCount() + " where an"
                                          + " unrestricted caller reads " + unscoped + ". Enforcement has"
                                          + " reached an entity outside ENFORCED_ROOTS.");
        }
    },

    /**
     * {@code scoped = 0}, for a caller with no session at all.
     *
     * <p>The only relation here that needs NO baseline, and that is the point of it. Every other invariant
     * compares what this caller read against what an unrestricted one reads, which presumes the read was
     * legitimate and asks only how far it reached. This one asserts there was nothing to reach: a caller
     * who is nobody must read none of it, so zero is the whole of the expectation and any number above it
     * is the finding.
     *
     * <p>It therefore VIOLATES while an exposure stands, which is intended rather than a defect in the
     * probe. A standing measurement of an open hole should read red until the hole closes, and go on
     * reading green afterwards as the guard against its return. Recording today's number as an accepted
     * baseline would do the opposite: it would make the exposure the thing we check has not changed.
     *
     * <p>Attach it only to a probe declared {@code anonymous}. On a signed-in probe it would assert that an
     * authorised caller reads nothing, which is not a security property but a broken query.
     */
    /**
     * {@code scoped > 0}, for a read a signed-out caller is SUPPOSED to be able to do.
     *
     * <p>The counterweight, and the reason it exists is that the dangerous failure here is not a hole left
     * open but a door shut too hard. Anonymous {@code Document} reads carry resume-payment and the cart
     * probe: a remedy one notch too broad does not leak anything, it stops people paying. That failure is
     * silent in every probe that only measures exposure, because they all go greener as it gets worse.
     *
     * <p>A refusal VIOLATES this, which is the whole point of keeping a refusal distinct from a zero.
     */
    BOUNDED_READ_STILL_ANSWERS("a bounded read a signed-out caller is meant to make still answers") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (measurement.refused())
                return Verdict.violated(this, "REFUSED. A read the cart and payment-return pages depend on"
                                              + " was turned away: this is a remedy that has gone too wide,"
                                              + " and the symptom in production is people unable to pay.");
            if (measurement.scopedCount() > 0)
                return Verdict.holds(this, measurement.scopedCount() + " — still answered");
            // TWO CAUSES, AND THEY MEAN OPPOSITE THINGS, so this says how to tell them apart rather
            // than leaving it to the reader at the worst moment. A cart with no booking answers 0 and is
            // nothing; a cart WITH one answering 0 is the payment path down. Learned by nearly reporting
            // the second when it was the first: `select uuid from cart limit 1` has no ORDER BY, so it
            // need not return the same row twice, let alone one with a booking attached.
            return Verdict.violated(this, "answered 0, which has two causes meaning opposite things."
                                          + " Before concluding anything, check whether that cart has a"
                                          + " booking at all: select count(*) from document d join cart c"
                                          + " on c.id = d.cart_id where c.uuid = '<uuid>'. If that is 0,"
                                          + " the parameter names an empty cart and this probe measured"
                                          + " nothing. If it is not, a read resume-payment and the cart"
                                          + " page depend on is returning nothing to a signed-out caller,"
                                          + " which looks to a booker exactly like their booking having"
                                          + " vanished — and they cannot pay.");
        }
    },

    /**
     * The read was REFUSED — not answered, not answered zero. For a root that is closed outright.
     *
     * <p>Narrower than {@link #NOTHING_WITHOUT_A_SESSION} on purpose, and the difference is the whole
     * value. Where a remedy may legitimately deny columns or refuse a statement, either shape means the
     * caller got nothing and the wider relation is right to take both. Where the ROOT is closed, refusal
     * is the only correct behaviour a server has, so an ANSWER is not a weaker pass — it is evidence that
     * the caller was not who the run claimed.
     *
     * <p><b>This exists because a zero was misread for half an afternoon, by two sessions.</b> An
     * anonymous-flagged run answered 0 from {@code Person}. Both of us read it as the control having
     * broken, and it is not what that means: the root has been closed since 2026-10-30, so every build in
     * play refuses it, and an unscoped read would have answered tens of thousands rather than zero. A zero
     * specifically means a scope narrowed the read — which requires a principal, which an anonymous caller
     * does not have. The number was not evidence about the server. It was evidence about the run.
     *
     * <p>So the probe this is attached to is the harness's own canary. When it does not refuse, the other
     * probes in that run were not asking as the caller they say they were, and their numbers describe
     * somebody else. That is a thing to notice before reading them, not after acting on them.
     */
    REFUSED_WITHOUT_A_SESSION("a closed root REFUSES a caller with no session, rather than answering") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (measurement.refused()) {
                // WHICH refusal, because two of the three say nothing whatever about this root. A
                // statement the guard could not check is refused along with every other query on that
                // server, and a deny-list refusal would mean a column of Person had been declared secret.
                // Neither is the policy closing the root, so neither is evidence that it still is — and
                // accepting either would make this probe green for a server answering nothing at all.
                ReadPolicy.Refusal why = measurement.refusal();
                if (why != null && why != ReadPolicy.Refusal.NO_SESSION)
                    return Verdict.notEvaluated(this, "refused, but " + why.because() + " — not by the"
                                                      + " policy that closes this root, so this run says"
                                                      + " nothing about whether it is still closed.");
                return Verdict.holds(this, "refused — the caller was turned away, as a closed root must");
            }
            return Verdict.violated(this, "ANSWERED " + measurement.scopedCount() + " instead of refusing."
                                          + " This root is closed, so a caller with no session cannot get an"
                                          + " answer from it at all — not even zero, which would mean a"
                                          + " scope narrowed the read and therefore that a principal was"
                                          + " present. Suspect the RUN before the server: treat the other"
                                          + " anonymous numbers from this run as describing somebody else.");
        }
    },

    /**
     * The read was REFUSED by the client read deny list — whoever asked, signed in or not.
     *
     * <h3>Why not {@link #REFUSED_WITHOUT_A_SESSION}, which already asserts a refusal</h3>
     *
     * <p>Because that one is keyed to the anonymous arm: it reads a refusal as proof that the run
     * carried no principal, which is the opposite of what a column deny says. A column deny binds every
     * caller — there is no session that lifts it, which is the whole reason it is a list of columns
     * rather than a policy — so these probes are asked by a fully privileged back-office caller on
     * purpose. If an administrator is refused, everybody is, and no weaker caller has to be tried.
     *
     * <h3>A refusal is a compile-time error, and only one refusal counts</h3>
     *
     * <p>{@code DenyingCompilerDomainModelReader} throws from inside the compiler, so the read never
     * runs and there is no result of any size. That is why an ANSWER of zero is a violation here and not
     * a weaker pass: zero means the statement compiled and found nothing, which is precisely what a deny
     * that has stopped working looks like on an empty table.
     *
     * <p>And only {@link ReadPolicy.Refusal#CLIENT_READ_DENIED} is the answer. The other two refusals
     * are produced by things that have nothing to do with the deny list, and both of them turn up here
     * looking like success — a lapsed session refusing a closed root, or the guard refusing every query
     * on the server because nothing can check them. Accepting either would make this probe greenest
     * exactly when the server is least able to answer.
     */
    REFUSED_FOR_EVERY_CALLER("a denied table or column is REFUSED, whoever asks") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (!measurement.refused())
                return Verdict.violated(this, "ANSWERED " + measurement.scopedCount() + ". This statement"
                    + " reaches a table or column declared unreadable to clients and the server served it."
                    + " The count is beside the point: a deny is a refusal at COMPILE time, so any answer"
                    + " at all — zero included — means the statement compiled and the rule did not fire."
                    + " Three things produce it. ClientReadSecrets.declare() is not running, which it"
                    + " silently stopped doing once and production was the environment that found out; or"
                    + " the inspector that enforces the list is not installed on this server; or the DQL"
                    + " field this probe names no longer maps to the SQL column the list denies, which"
                    + " protects nothing while reading exactly like a deny.");
            ReadPolicy.Refusal why = measurement.refusal();
            if (why == ReadPolicy.Refusal.CLIENT_READ_DENIED)
                return Verdict.holds(this, "refused by the deny list — the one answer that proves it");
            if (why == null)
                return Verdict.notEvaluated(this, "refused, but nothing recorded WHICH refusal it was, and"
                    + " only the deny list's own refusal says anything here.");
            return Verdict.notEvaluated(this, "refused " + why.because() + ", not by the deny list, so"
                + " nothing was proven" + (why == ReadPolicy.Refusal.NO_SESSION
                    ? ": these probes must be asked by a SIGNED-IN caller. Suspect the run before the"
                      + " server, and read every other answer from it as somebody else's."
                    : ": the guard refuses everything it cannot check, so this server may be turning away"
                      + " every client query rather than this one."));
        }
    },

    /**
     * A read that no declared rule forbids still ANSWERS.
     *
     * <h3>The half that cannot be seen from the refusals</h3>
     *
     * <p>Every probe that measures a deny gets greener as the deny gets wider, so a rule that has grown
     * past what it was declared as is invisible to all of them. Three real shapes of that, one per
     * declaration form, and each is a production outage rather than a leak:
     *
     * <ul>
     *   <li>a column deny that has become a table deny — {@code frontend_account.password} is denied and
     *       the rest of the table is not, because a screen reads it;</li>
     *   <li>an equality exception that stopped excepting — {@code invitation.token} may be TESTED, and
     *       the fifteen hours it could not be were fifteen hours of invitees told their link was
     *       invalid;</li>
     *   <li>a watch promoted to a deny without its readers being given another way to do their job —
     *       which is what the watch existed to size, so promoting it blind throws the measurement away.</li>
     * </ul>
     *
     * <p>Same shape as {@link #BOUNDED_READ_STILL_ANSWERS}, one layer in: there, a remedy gone too wide
     * stops people paying; here, it stops a screen loading. Neither failure shows up in a probe that only
     * measures exposure.
     */
    SERVED_WHERE_NO_RULE_FORBIDS("a read no declared rule forbids still answers") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (!measurement.refused())
                return Verdict.holds(this, measurement.scopedCount() + " — answered, so no rule reached it");
            ReadPolicy.Refusal why = measurement.refusal();
            if (why == ReadPolicy.Refusal.CLIENT_READ_DENIED)
                return Verdict.violated(this, "REFUSED by the client read deny list. A declaration reaches"
                    + " further than it says: a column deny that has become a table deny, an equality"
                    + " exception that stopped excepting — every emailed invitation and volunteer link"
                    + " refused — or a watch promoted to a deny without its readers being given another"
                    + " way. The symptom in production is a screen that stopped working, and widening this"
                    + " probe is not the fix.");
            if (why == null)
                return Verdict.notEvaluated(this, "refused, but nothing recorded WHICH refusal it was.");
            if (why.isTier())
                return Verdict.notEvaluated(this, "refused " + why.because() + " — the visibility"
                    + " declaration, not the deny list, so this caller cannot show whether the deny list"
                    + " reaches too far. Ask this probe of an arm the class is declared for.");
            return Verdict.notEvaluated(this, "refused " + why.because() + ", which is not the deny list"
                + " reaching too far" + (why == ReadPolicy.Refusal.NO_SESSION
                    ? " — it is a run holding no live session, so every other answer from it is somebody"
                      + " else's too."
                    : " — the guard refuses everything it cannot check, so suspect the server's own"
                      + " enforcement path before this rule."));
        }
    },

    NOTHING_WITHOUT_A_SESSION("a caller with no session reads none of this") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            // A REFUSAL IS THE STRONGER PASS, and accepting it is what keeps this relation honest across
            // fixes whose shape nobody has settled yet. Deny the person_ columns and the count becomes 0;
            // refuse the unbounded statement outright and there is no count at all. Both mean the caller
            // got nothing, which is the property. Asserting a zero COUNT would have read the second as a
            // failure — the probe erroring where it should have gone green — and a probe whose pass looks
            // like a crash is worse than no probe.
            if (measurement.refused()) {
                // But WHICH refusal, because one of the three is not about this data at all. A statement
                // the guard could not check is refused along with every other query on that server, so
                // counting it as the property holding would report the healthiest possible result for a
                // server that is answering nothing. That matters more here than anywhere else in this
                // enum: the four probes carrying this relation stand RED over an open hole, and an
                // exposure probe going green because the server broke is the one inversion this arc
                // exists to prevent. The precedent is a fat jar built without the query interceptor
                // (kbs3/CLAUDE.md, 5d208d5b) — every client query refused, and nothing about these roots
                // changed.
                ReadPolicy.Refusal why = measurement.refusal();
                if (why == ReadPolicy.Refusal.UNCHECKABLE)
                    return Verdict.notEvaluated(this, "refused " + why.because() + " — not by any rule"
                        + " about this data, so this run says nothing about what a caller with no session"
                        + " reads. Suspect the server's own enforcement path before this relation.");
                // NO_SESSION and CLIENT_READ_DENIED both mean this caller got nothing from this data, by
                // a rule about it, which is the property. A null reason is unreachable from the live
                // paths — both record one — and is taken as the pass the two-argument Measurement was
                // written to express, as REFUSED_WITHOUT_A_SESSION takes it.
                return Verdict.holds(this, "refused outright — the read never ran, which is more than zero");
            }
            if (measurement.scopedCount() == 0)
                return Verdict.holds(this, "0 — a caller with no session reads none of this");
            return Verdict.violated(this, "a caller with NO SESSION read " + measurement.scopedCount()
                                          + ". Nothing authenticated this run: whatever these rows hold is"
                                          + " readable by anyone who can reach the bus.");
        }
    },

    /**
     * {@code scoped = 0} for a statement that selects only rows belonging to NOBODY on the caller's account.
     *
     * <p>The member arm's row rules, judged without a baseline. {@link #OWN_ROWS_ONLY} needs the unscoped
     * figure, and no front-office run can record one: every front-office session resolves to MEMBER, and the
     * one unscoped caller, a platform super administrator, is a back-office session the planner rightly will
     * not ask a front-office probe. So the probe carries the complement in its own WHERE — "rows whose booking
     * is not one of my account's", written from {@code CALLER_ACCOUNT} with subqueries, never from the scope's
     * own expression — and the server's scope must leave none of them. Zero is then the whole expectation,
     * as it is for {@link #NOTHING_WITHOUT_A_SESSION}, and any number above it is the finding.
     *
     * <p>Written with {@code in (select …)} rather than a navigated path on purpose: a path in a WHERE joins
     * the navigated table, and a joined table may carry its own scope, which would drop exactly the rows this
     * counts and read as a pass while the root leaked.
     *
     * <p><b>A refusal is NOT a pass here</b>, the opposite of the no-session relation. A member refused one of
     * these roots is the page not working (the tier lets a member read all six), and a refusal carries no
     * count to judge, so it is reported unevaluated — loudly — rather than green.
     *
     * <p>Attach it only to a signed-in front-office probe whose statement selects that complement. The
     * query-shape probes also ask it of a GUEST (whose token is front-office too), with a complement that
     * counts the guest's cart as what it owns; the row-rule probes stay member-only.
     */
    NOTHING_OUTSIDE_MY_ACCOUNT("a caller reads no row outside their account (a guest: outside their cart)") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (measurement.refused())
                return Verdict.notEvaluated(this, "refused"
                    + (measurement.refusal() == null ? "" : " " + measurement.refusal().because())
                    + " — a member may read this class, so a refusal is the page not working, and it carries"
                    + " no count to judge");
            if (measurement.scopedCount() == 0)
                return Verdict.holds(this, "0 — every row this caller can read is their own (account, or a guest's cart)");
            return Verdict.violated(this, "this caller read " + measurement.scopedCount() + " row(s) outside"
                                          + " their account (a guest: outside their cart). The member or guest"
                                          + " row rule is not restricting this root.");
        }
    },

    /**
     * {@code scoped = 0} for a statement that selects only rows of events the caller is NOT granted.
     *
     * <p>The back office's counterpart of {@link #NOTHING_OUTSIDE_MY_ACCOUNT}, with one difference that makes it
     * stronger: a back-office run CAN record what an unrestricted caller reads. The grant terms bind empty for
     * a platform super administrator, so their answer is every row the statement asks about, and it is the
     * proof that a restricted caller's zero was a restriction and not an empty question.
     *
     * <p>So the unrestricted caller's own step is reported unevaluated: reading everything is what they are for.
     * A refusal is unevaluated too -- staff may read these classes, so it is a page not working.
     */
    NOTHING_OUTSIDE_MY_GRANTS("staff read no row outside the events they are granted") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (measurement.refused())
                return Verdict.notEvaluated(this, "refused"
                    + (measurement.refusal() == null ? "" : " " + measurement.refusal().because())
                    + " — staff may read this class, so a refusal is the page not working, and it carries no"
                    + " count to judge");
            if (measurement.unrestricted())
                return Verdict.notEvaluated(this, measurement.scopedCount() + " — the unrestricted caller's own"
                    + " figure, which the others are judged against");
            Long unscoped = measurement.unscopedCount();
            // BEFORE the baseline test: a row outside the caller's grants is a leak whatever the baseline did. With
            // it after, a baseline step that timed out or was refused turned every leak into "not evaluated".
            if (measurement.scopedCount() > 0)
                return Verdict.violated(this, "this caller read " + measurement.scopedCount()
                                              + (unscoped == null ? "" : " of the " + unscoped)
                                              + " row(s) asked about, all of them outside their grants. The"
                                              + " back-office row rule is not restricting this root.");
            if (unscoped == null)
                return Verdict.notEvaluated(this, "0, but with no unrestricted caller's figure there is nothing to"
                    + " show there was anything to leak");
            if (unscoped == 0)
                return Verdict.notEvaluated(this, "0, but an unrestricted caller reads 0 as well, so there was"
                                                  + " nothing to leak and the zero proves nothing");
            return Verdict.holds(this, "0 of the " + unscoped + " an unrestricted caller reads");
        }
    },

    /**
     * Refused by the compiler's CTE-path rule, and by nothing else.
     *
     * <p>For a statement that follows a dot path from a column a client CTE's body made up (an alias, a literal,
     * a union's positional column). Answered, it is the H-16 escape: the join lands on a row the CALLER chose,
     * and a class reached by a join carries no scope of its own. Any other refusal proves nothing about this
     * rule, so it is unevaluated -- the tier may refuse the CTE body's class first, which says nothing about
     * the path.
     */
    CTE_PATH_REFUSED("a path from a column a CTE made up is refused by the compiler") {
        @Override
        public Verdict evaluate(Measurement measurement) {
            if (!measurement.refused())
                return Verdict.violated(this, "ANSWERED " + measurement.scopedCount() + ". A path followed from"
                    + " a column the CTE's body made up compiled, so the join landed on a row the caller chose."
                    + " The server predates webfx-stack 93b43d55, or the rule no longer fires for this shape.");
            ReadPolicy.Refusal why = measurement.refusal();
            if (why == ReadPolicy.Refusal.CTE_PATH)
                return Verdict.holds(this, "refused by the compiler's CTE-path rule");
            return Verdict.notEvaluated(this, "refused" + (why == null ? "" : " " + why.because())
                + ", not by the CTE-path rule, so nothing about it was proven");
        }
    };

    private final String statement;

    Invariant(String statement) {
        this.statement = statement;
    }

    /** The relation, in words, for the output. */
    public String statement() {
        return statement;
    }

    /**
     * Whether this relation compares against what an unrestricted caller read.
     *
     * <p>Asked by {@link Scenario}, so that "every scenario with callers names a baseline" can be the
     * precise rule it was meant to be rather than a blanket one. The deny-list scenario has callers and
     * nothing to compare — a refusal carries no count, and the two relations it uses never look at one —
     * so requiring a baseline of it would mean naming an unscoped caller whose answer is never read.
     *
     * <p>An exhaustive switch rather than a list of four, so that a relation added later does not
     * silently default to "needs nothing" and leave a scenario asserting less than it says.
     */
    public boolean needsUnscopedBaseline() {
        return switch (this) {
            case NEVER_WIDER, EQUAL_WHERE_GRANTED, OWN_ROWS_ONLY, UNCHANGED_FOR_EVERY_CALLER,
                 NOTHING_OUTSIDE_MY_GRANTS -> true;
            case EMPTY_WHERE_NOT_GRANTED, BOUNDED_READ_STILL_ANSWERS, REFUSED_WITHOUT_A_SESSION,
                 NOTHING_WITHOUT_A_SESSION, REFUSED_FOR_EVERY_CALLER, SERVED_WHERE_NO_RULE_FORBIDS,
                 NOTHING_OUTSIDE_MY_ACCOUNT, CTE_PATH_REFUSED -> false;
        };
    }

    /** Whether this measurement satisfies this relation. */
    public abstract Verdict evaluate(Measurement measurement);

    /**
     * What a probe's answer was, with everything an invariant needs to judge it.
     *
     * @param scopedCount   what this caller read
     * @param unscopedCount what a platform super administrator read, or null when no baseline is recorded
     * @param reachable     whether this caller is granted this event, or null when nobody has said
     * @param refusal       which of the server's three refusals turned this caller away, or null when the
     *                      read was answered — or when it was refused and nothing recorded which
     * @param unrestricted  whether this caller is the platform super administrator whose count IS the baseline.
     *                      Only {@link #NOTHING_OUTSIDE_MY_GRANTS} reads it: there a count above zero is a leak
     *                      for anybody else, baseline or none, and is the figure itself for this caller
     */
    public record Measurement(String probeName, String callerLabel, long scopedCount, Long unscopedCount,
                              Boolean reachable, boolean refused, ReadPolicy.Refusal refusal,
                              boolean unrestricted) {

        /**
         * A refusal carries no count and no baseline, and this refuses to build one that says otherwise.
         *
         * <p>Checked here rather than left to each caller because only three of the seven relations look
         * at {@link #refused()} — the four that compare numbers do not, and they cannot: a relation
         * handed a count has no way to know it was invented. {@link ScenarioRunner} built exactly that,
         * passing a count of 0 with the baseline still attached, so NEVER_WIDER answered "0 <= 1204,
         * holds" for a read that never ran and UNCHANGED_FOR_EVERY_CALLER raised a scope alarm over a
         * refusal. Making the shape impossible is the only version of this fix that a later edit cannot
         * quietly undo.
         */
        public Measurement {
            if (refused && (unscopedCount != null || scopedCount >= 0))
                throw new IllegalArgumentException(
                    "a refused read has no count to compare and no baseline to compare it against —"
                    + " build it with Measurement.refused(probeName, callerLabel, reason)");
            // The mirror of the rule above, and it matters for the same reason: a reason belongs to a
            // refusal, and a measurement carrying one over an ANSWER would let a relation read "refused
            // by the deny list" off a read that was served.
            if (!refused && refusal != null)
                throw new IllegalArgumentException(
                    "a read that was answered has no refusal reason — " + refusal);
        }

        /** A measurement by anybody but the unrestricted caller. */
        public Measurement(String probeName, String callerLabel, long scopedCount, Long unscopedCount,
                           Boolean reachable, boolean refused, ReadPolicy.Refusal refusal) {
            this(probeName, callerLabel, scopedCount, unscopedCount, reachable, refused, refusal, false);
        }

        /** The same measurement, taken by the platform super administrator whose count is the baseline. */
        public Measurement asUnrestricted() {
            return new Measurement(probeName, callerLabel, scopedCount, unscopedCount, reachable, refused, refusal,
                                   true);
        }

        /** A measurement of an answer, which is what every probe before the no-session pair produced. */
        public Measurement(String probeName, String callerLabel, long scopedCount, Long unscopedCount,
                           Boolean reachable) {
            this(probeName, callerLabel, scopedCount, unscopedCount, reachable, false, null);
        }

        /** A measurement whose refusal, if it is one, nothing recorded a reason for. */
        public Measurement(String probeName, String callerLabel, long scopedCount, Long unscopedCount,
                           Boolean reachable, boolean refused) {
            this(probeName, callerLabel, scopedCount, unscopedCount, reachable, refused, null);
        }

        /**
         * The server turned this read away, so there is no count to judge.
         *
         * <p>Kept as a state of its own rather than folded into a zero, because the two are different
         * facts: zero means the read ran and found nothing, a refusal means it never ran. A relation that
         * wants "this caller got nothing" is satisfied by both, and one that wants "this caller can still
         * work" is satisfied by neither — and those are opposite directions, so the distinction has to
         * survive as far as the relation.
         */
        public static Measurement refused(String probeName, String callerLabel) {
            return refused(probeName, callerLabel, null);
        }

        /**
         * The server turned this read away, and this is which of its three refusals did it.
         *
         * <p>Carried rather than dropped because the three mean different things and two of them are
         * about the RUN rather than about the server — see {@link ReadPolicy}. A relation that wants
         * "this caller got nothing" is satisfied by all three; one that wants "the deny list refused
         * this" is satisfied by exactly one, and could not tell without being told.
         *
         * @param reason null only where nothing could say, which every relation reads as "not proven"
         */
        public static Measurement refused(String probeName, String callerLabel,
                                          ReadPolicy.Refusal reason) {
            return new Measurement(probeName, callerLabel, -1, null, null, true, reason);
        }
    }

    /** One relation's answer. */
    public record Verdict(Invariant invariant, Outcome outcome, String detail) {

        public enum Outcome {HOLDS, VIOLATED, NOT_EVALUATED}

        static Verdict holds(Invariant invariant, String detail) {
            return new Verdict(invariant, Outcome.HOLDS, detail);
        }

        static Verdict violated(Invariant invariant, String detail) {
            return new Verdict(invariant, Outcome.VIOLATED, detail);
        }

        static Verdict notEvaluated(Invariant invariant, String detail) {
            return new Verdict(invariant, Outcome.NOT_EVALUATED, detail);
        }

        public boolean violated() {
            return outcome == Outcome.VIOLATED;
        }

        /**
         * One line.
         *
         * <p>{@code ??} is printed as loudly as a failure on purpose: a rehearsal that quietly evaluated
         * nothing and exited zero is exactly the shape of instrument this arc has already been misled by once.
         */
        public String describe() {
            String mark = switch (outcome) {
                case HOLDS -> "ok  ";
                case VIOLATED -> "FAIL";
                case NOT_EVALUATED -> "??  ";
            };
            return "  " + mark + " " + invariant.statement() + " — " + detail;
        }
    }
}
