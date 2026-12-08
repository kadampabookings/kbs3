package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.DomainModelDescription.ColumnOfClass;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every COLUMN in the model, asked as one caller — the other half of {@link EntitySweep}.
 *
 * <h3>What it asks, and why one question per class rather than one per column</h3>
 *
 * <p>A deny is refused at COMPILE time, so a statement that merely NAMES a column is enough to measure
 * it. That makes the cheap question "may this caller read all forty of Organization's columns?" — one
 * statement, one round trip — and the expensive one only arises when the answer is no.
 *
 * <p>The answer to "no" carries no detail: {@code DqlClientQueryInspector} returns one fixed sentence,
 * <i>This query reads data a client may not</i>, and logs the column name on the SERVER, deliberately —
 * "the operator needs to know what was reached for, the client does not". So a failed batch cannot be
 * narrowed by excluding the named column; it has to be asked again. {@link #halve} is why that is
 * {@code k·log₂(f)} queries and not {@code f}: a class of 67 fields with one closed column costs seven
 * asks, not sixty-seven.
 *
 * <p>One query per column was the other design and it is worse than it looks: the inspector caches clean
 * statements in a 5,000-entry map and CLEARS THE WHOLE MAP when it fills, so 1,729 columns times four
 * callers would evict every real client's compiled statement on a live server.
 *
 * <h3>{@code where id = -1}, which is the GDPR decision in this feature</h3>
 *
 * <p>Not {@code limit 1}. This sweep selects every column of every table, so one row means a real
 * person's name, e-mail, comment and special-needs text crossing the bus and landing in whatever a front
 * end does with a result. {@code where id = -1} compiles — so the refusal is still proven, since it
 * happens before the database is reached — and returns nothing at all. Not the deny probes'
 * {@code count(1) … where col != null} either: that one is shaped to prove a WHERE clause reaches a
 * column, and it scans.
 *
 * <h3>Unlike the entity sweep, this one can ASSERT</h3>
 *
 * <p>{@link EntitySweep} deliberately carries no invariant, because the declaration does not say what
 * each tier must read and asserting "reads nothing" would assert working pages shut. For columns the
 * declaration is COMPLETE: {@link ColumnRules} says exactly which columns must be refused to which
 * caller, and every other column must answer. So a field sweep has a verdict on its first run, with no
 * census at all — a column refused that nothing denies is a screen about to break, and a column answered
 * that something denies is a control that has stopped working. The census only adds what CHANGED.
 *
 * <h3>What is left out, and each one is a finding avoided rather than a saving</h3>
 *
 * <ul>
 *   <li><b>Computed fields.</b> A field defined as an expression has no column, so no column rule can
 *       reach it — and some of them do not even parse ({@code Document}'s legacy {@code listing_*}
 *       reference an alias that exists only where they are used). A compile error there would read as a
 *       closed column.</li>
 *   <li><b>Watched columns.</b> Nine of them, and asking spends the instrument that decides their deny —
 *       {@link ColumnRules#WATCHED} says why at length.</li>
 *   <li><b>Classes the caller cannot read at all.</b> Where the tier refuses the root, every column of it
 *       is refused for the root's reason; a field query there re-measures the entity sweep one statement
 *       at a time and learns nothing about columns.</li>
 * </ul>
 *
 * @author Claude Code
 */
public final class FieldSweep {

    /** What a recorded answer is keyed by, kept apart from {@link EntitySweep#NAME_PREFIX}. */
    public static final String NAME_PREFIX = "fields:";

    /**
     * One column this sweep can ask about.
     *
     * @param foreign the class this field points at, or null. It matters because selecting a bare
     *                foreign key is NOT a plain column read — see {@link #keyOnlyStatementFor}
     */
    public record Column(String entity, String field, String table, String column, String foreign) {

        /** Without a foreign key, which is what most columns are and what every check writes. */
        public Column(String entity, String field, String table, String column) {
            this(entity, field, table, column, null);
        }

        /** Whether this field points at another class. */
        public boolean isForeignKey() {
            return foreign != null;
        }

        /** The declaration key, which is how every column rule names it. */
        public String key() {
            return table + "." + column;
        }

        @Override
        public String toString() {
            return entity + "." + field;
        }
    }

    /** What the declaration says this caller should get for one column. */
    public enum Expectation {

        /** Nothing names it, so it must answer — on every server. */
        OPEN,

        /** A flat deny names it, so it must be refused — on every server. */
        SHUT,

        /**
         * The staff-only rule names it and this caller is not staff, so the answer depends on WHICH
         * server: {@code ClientReadStaffOnlyColumns.ENFORCING} is true on staging and false on
         * production, where the same columns are only watched. Either answer is correct, so neither is
         * a finding — the measurement reports which state the server is in, and the census reports the
         * day it changes.
         *
         * <p>Asked only when the operator asks for it ({@code askStaffOnly}), because on a server that
         * only watches, every such read adds to the running total that decides the flip.
         */
        EITHER
    }

    /**
     * One ask: a statement over one class naming one or more of its columns.
     *
     * @param expectation what every column in this step should do — a step never mixes the two, because
     *                    a batch's refusal says only that SOMETHING in it was refused
     */
    public record Step(String entity, List<Column> columns, Expectation expectation) {

        public Step {
            columns = List.copyOf(columns);
        }

        public String dql() {
            return statementFor(entity, columns);
        }

        /** Whether this step asks about one column, so a refusal names it exactly. */
        public boolean single() {
            return columns.size() == 1;
        }

        /**
         * Whether a refusal of this step has to be narrowed to find out which column caused it.
         *
         * <p>Only an OPEN batch does. A batch of columns nothing names is refused because ONE of them
         * is — which one is the finding, and the server will not say, so the halving is the only way
         * down to a name.
         *
         * <p>A step that EXPECTS a refusal does not: every column in it is covered by one declaration
         * (a table denied whole), so "something in here was refused" and "all of these are refused by
         * that table's deny" are the same statement. Narrowing it would send one statement per column
         * to learn nothing — and each of those writes a line into the server's own refusal census,
         * which is a list somebody reads to find clients that still send denied columns.
         */
        public boolean narrowable() {
            return expectation == Expectation.OPEN && !single();
        }
    }

    /** How a step ended, in the vocabulary the census records. */
    public enum Answer {

        /** The server served it, so every column in the step is readable by this caller. */
        SERVED,

        /** The server refused it — for a batch, that is "something in here", not "all of these". */
        REFUSED,

        /**
         * The statement could not be compiled or run for a reason that is not a refusal: a column the
         * database does not have, a parse failure, a broken connection. Never folded into
         * {@link #REFUSED}, for the reason {@code ScenarioRunner} gives at length — a green instrument
         * over silence is the failure this arc was already misled by once.
         */
        BROKE
    }

    private FieldSweep() {
    }

    /**
     * The statement for one class and the columns of it being asked about.
     *
     * <p>{@code where id = -1} rather than a limit: see the class note. The id is named as the model
     * spells it rather than assumed, so a class whose primary key is not called {@code id} still
     * produces a statement that compiles.
     *
     * <p><b>A FOREIGN KEY IS NAMED AS {@code <field>.id}, NEVER BARE, AND THAT IS A SAFETY RULE AND
     * NOT A STYLE.</b> Selecting a key bare is compiled into the TARGET class's default foreign
     * fields, so the statement reaches columns that are not in this step at all — and the exclusions
     * this planner enforces are keyed on the columns it names. Two of them are defeated by that, and
     * both were found by a security review of this feature rather than by a run, because on an
     * ENFORCING server the expansion is refused and looks like a control working:
     *
     * <ul>
     *   <li>{@code MailAccount.smtpAccount} expands into {@code SmtpAccount}'s foreign fields,
     *       {@code icon,username + '@' + host} — and {@code smtp_account.username} is one of the
     *       nine WATCHED columns this tool must never read. The server's watch pass runs in
     *       {@code DqlClientQueryInspector.describe()}, BEFORE it decides whether to refuse, so the
     *       counter moves even for a caller whose statement is then refused.</li>
     *   <li>Sixteen keys expand onto a staff-only {@code comment}: eleven point at {@code Document},
     *       whose {@code <ident>} carries {@code noteIcon}; three at {@code ResourceConfiguration},
     *       whose foreign fields name {@code comment} outright; two at {@code DocumentLine}, which
     *       reaches {@code Document}'s in turn. On production those are WATCHED and not enforced, so
     *       a default run would have spent the very count the flip is waiting on — while its own
     *       output said the staff-only columns were held back.</li>
     * </ul>
     *
     * <p>The fix is the shape, not an analysis. A rule here that works out what the compiler will
     * expand is a rule that has to stay in step with the compiler for ever, and the first thing it
     * misses is silent. {@code <field>.id} names the key column and cannot expand, whatever the
     * target class carries, so the question asked is exactly the question the sweep is about: can
     * this caller read {@code conversation.document_id}. Whether they can read what it POINTS AT is
     * answered where it belongs — by sweeping {@code Document}'s own columns.
     */
    public static String statementFor(String entity, List<Column> columns) {
        if (columns == null || columns.isEmpty())
            throw new IllegalArgumentException("A field sweep step with no column would ask nothing"
                + " and report that nothing as served");
        List<String> names = new ArrayList<>();
        for (Column column : columns)
            names.add(nameInStatement(column));
        return "select " + String.join(",", names) + " from " + entity + " where id = -1";
    }

    /** How one column is spelled inside a statement: a foreign key by its key, everything else as it is. */
    public static String nameInStatement(Column column) {
        return column.isForeignKey() ? column.field() + ".id" : column.field();
    }

    /**
     * The statement that asks about ONE foreign key, by its key.
     *
     * <p>It exists because of a measurement. On staging, 2026-12-08, {@code select document from
     * Conversation} was refused to a caller with no session and nothing in the column rules names
     * {@code conversation.document_id} — so the sweep reported a finding over a control that was
     * working. A bare foreign key is compiled into the target class's {@code <ident>} fields, and
     * {@code Document}'s carry {@code noteIcon}, an expression over the staff-only {@code comment}.
     * {@code ClientReadStaffOnlyColumns} predicted exactly this in prose; the sweep walked into it on
     * its first real run, and asking {@code select document.id from Conversation} afterwards settled
     * it with the server: served, so the refusal lived in those identifier fields.
     *
     * <p>That follow-up is now the ONLY shape a key is ever asked in — see {@link #statementFor},
     * which explains what a bare key costs on a server where the expansion is merely watched. This
     * stayed because a single column is still asked about on its own when a batch narrows down to it.
     */
    public static String keyOnlyStatementFor(Column column) {
        return "select " + column.field() + ".id from " + column.entity() + " where id = -1";
    }

    /**
     * Whether a statement broke because the DATABASE does not have what the MODEL names.
     *
     * <p>Not the same thing as the tool breaking, and the difference is the whole of what the run is
     * worth: a dropped bus says nothing about anybody's read scope, and {@code 42703 column … does not
     * exist} says the model carries a field no client can ever read — which is a finding, and the
     * column-level form of the {@code Food} and {@code FoodGroup} fault the entity sweep found.
     *
     * <p>On the first staging run of this, 2026-12-08, it was three: {@code item.package},
     * {@code news.teacher_id} and {@code organization.terms_url_label_id}. None is in
     * {@code scripts/kbs-database-structure.sql} either, so they are absent from production too.
     *
     * <p>Matched on the SQLSTATE rather than on the sentence, because the sentence is the server's and
     * is not ours to depend on: {@code 42703} is an undefined column and {@code 42P01} an undefined
     * table.
     */
    public static boolean namesSomethingTheDatabaseLacks(String note) {
        return note != null && (note.contains("42703") || note.contains("42P01"));
    }

    /**
     * The SQL column Postgres said it does not have, out of the message it said it in, or null.
     *
     * <p>Needed because a batch takes every column in it down: the first staging run reported 68
     * columns absent where three were, and the other 65 had simply not been measured. The name is in
     * the message — {@code column t1.package does not exist} — so the one that failed can be told from
     * the ones that never got a chance, and those can be asked again without it.
     *
     * <p>The alias is dropped: {@code t1} is the compiler's, and it is not stable.
     */
    public static String columnTheDatabaseLacks(String note) {
        if (note == null)
            return null;
        java.util.regex.Matcher matcher = LACKED_COLUMN.matcher(note);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static final java.util.regex.Pattern LACKED_COLUMN = java.util.regex.Pattern.compile(
        "column\\s+(?:\\w+\\.)?(\\w+)\\s+does not exist");

    /** The same step without one column, for asking the rest after that one failed. */
    public static Step without(Step step, Column dropped) {
        List<Column> rest = new ArrayList<>(step.columns());
        rest.remove(dropped);
        return rest.isEmpty() ? null : new Step(step.entity(), rest, step.expectation());
    }

    /**
     * How a run says, once, that it named every foreign key by its key — because the shape is a
     * promise about what the run did NOT read, and a promise nobody is told about cannot be checked.
     */
    public static String foreignKeyShapeNote(int foreignKeys) {
        return foreignKeys + " foreign key(s) were asked as `<field>.id` rather than bare. Selecting a"
            + " key bare compiles into the target class's identifier fields, which reach columns this"
            + " run never names — among them the WATCHED smtp_account.username (through"
            + " MailAccount.smtpAccount) and sixteen keys that reach a staff-only comment. On a server"
            + " where those are watched and not enforced there is no refusal to notice, so the shape"
            + " is the protection rather than the answer. What a key POINTS AT is measured by sweeping"
            + " that class's own columns.";
    }

    /**
     * The columns this sweep asks about — persistent, named in SQL, not an id, not left out below.
     *
     * <p>Takes the model already flattened ({@link ColumnOfClass}) rather than a {@code DomainClass},
     * because this module declares no dependency on the domain model: its {@code module-info} is
     * WebFX-managed, and adding a module to it to carry four strings is the wrong trade. The describer
     * that both front ends already use does the flattening once.
     *
     * <p>The id is left out: every statement already names it in the WHERE clause, so a separate column
     * for it would measure the same thing twice, and no rule has ever named an id.
     *
     * @param staffCaller  whether this caller is a verified back office
     * @param askStaffOnly whether to ask about the staff-only columns as a caller who is not staff —
     *                     see {@link #skipped}, which is where the default refuses to
     */
    public static List<Column> sweepable(List<ColumnOfClass> fields, boolean staffCaller,
                                         boolean askStaffOnly) {
        List<Column> columns = new ArrayList<>();
        for (ColumnOfClass field : fields) {
            if (!field.stored() || field.isId())
                continue;
            if (skipOf(field, staffCaller, askStaffOnly) == null)
                columns.add(columnOf(field));
        }
        return columns;
    }

    /** Why a column the model holds is not asked about. */
    public enum Skip {

        /**
         * It is watched: served, and counted. Asking would add to the running total that decides its
         * deny — {@link ColumnRules#watchedColumns()} says what that cost. Never asked, by any caller.
         */
        WATCHED,

        /**
         * It is staff-only, this caller is not staff, and the run did not ask for it. The rule is a
         * TRIPWIRE: enforced on staging, only WATCHED on production, where each non-staff read adds to
         * the count somebody is waiting to see stay at zero before flipping it. So the default does not
         * ask, and {@code askStaffOnly} is how an operator says "this server enforces, measure it".
         */
        STAFF_ONLY_HELD_BACK,

        /**
         * Its NAME is a word the DQL grammar takes as a keyword, so no client can name it in a
         * statement at all — the parse fails before anything is sent.
         *
         * <p>{@code MultipleBooking.all} is the one in this model: {@code select all,… from
         * MultipleBooking} dies at column 8 with "Couldn't repair and continue parse", because
         * {@code "all"} is a terminal in {@code ExpressionLexer.flex} and the lexer has no quoting
         * form that would let an identifier win. Found by parsing every planned statement offline
         * against the real parser rather than by a run: a run would have reported the whole class as
         * one broken statement and said nothing about which column did it.
         *
         * <p>It is left out rather than sent, and it is NOT a finding about read scope: nothing is
         * refusing it. What it is, is a column no client can ever read, which is the same shape as
         * the four the database does not have — and like those, the fix is a model change.
         */
        UNNAMEABLE_IN_DQL
    }

    /** One column the plan left out, and why. */
    public record Skipped(Column column, Skip why) {

        public String describe() {
            switch (why) {
                case WATCHED:
                    return column + " — watched: reading it would add to the total that decides its"
                                  + " deny";
                case STAFF_ONLY_HELD_BACK:
                    return column + " — staff-only: on a server that only watches, reading it would"
                                  + " add to the total that decides the flip. --ask-staff-only to"
                                  + " measure it";
                default:
                    return column + " — `" + column.field() + "` is a DQL keyword, so no client can"
                                  + " name this column in a statement: the parse fails before"
                                  + " anything is sent. Not a refusal — a column nobody can read";
            }
        }
    }

    /**
     * The words {@code ExpressionLexer.flex} turns into terminals, so a field with one of these names
     * cannot be named in DQL by anybody.
     *
     * <p>Hard-copied, like {@link ColumnRules}'s two sets and for the same reason: this module
     * declares no dependency on the parser, and a lookup that guessed would be worse than one a check
     * holds against the declaring file. {@code FieldSweepCheck} reads the lexer and fails on a
     * difference in either direction, so a grammar that gains a keyword fails here rather than in a
     * run.
     */
    static final Set<String> DQL_KEYWORDS = Set.of(
        "all", "and", "any", "as", "asc", "delete", "desc", "distinct", "exists", "false", "first",
        "from", "having", "image", "in", "insert", "is", "last", "lateral", "like", "limit",
        "materialized", "not", "null", "nulls", "offset", "or", "select", "set", "this", "true",
        "union", "update", "where", "with");

    private static Skip skipOf(ColumnOfClass field, boolean staffCaller, boolean askStaffOnly) {
        // FIRST, because it is a property of the NAME and not of any rule: a column nobody can name
        // is not asked about whatever the rules say, and saying "watched" about it would be wrong.
        if (field.field() != null && DQL_KEYWORDS.contains(field.field().toLowerCase()))
            return Skip.UNNAMEABLE_IN_DQL;
        ColumnRules.Rule rule = ColumnRules.of(field.table(), field.column()).rule();
        if (rule == ColumnRules.Rule.WATCHED)
            return Skip.WATCHED;
        if (rule == ColumnRules.Rule.STAFF_ONLY && !staffCaller && !askStaffOnly)
            return Skip.STAFF_ONLY_HELD_BACK;
        return null;
    }

    /** Every column the plan leaves unasked, with its reason, in model order. */
    public static List<Skipped> skipped(List<ColumnOfClass> model, boolean staffCaller,
                                        boolean askStaffOnly) {
        List<Skipped> skipped = new ArrayList<>();
        for (ColumnOfClass field : model) {
            if (!field.stored() || field.isId())
                continue;
            Skip why = skipOf(field, staffCaller, askStaffOnly);
            if (why != null)
                skipped.add(new Skipped(columnOf(field), why));
        }
        return skipped;
    }

    private static Column columnOf(ColumnOfClass field) {
        return new Column(field.entity(), field.field(), field.table(), field.column(),
                          field.foreign());
    }

    /** The model's fields grouped by class, in the order the model gives them. */
    public static Map<String, List<ColumnOfClass>> byClass(List<ColumnOfClass> model) {
        Map<String, List<ColumnOfClass>> grouped = new LinkedHashMap<>();
        for (ColumnOfClass field : model)
            grouped.computeIfAbsent(field.entity(), name -> new ArrayList<>()).add(field);
        return grouped;
    }

    /** What one caller should get for one column. */
    public static Expectation expectationFor(Column column, boolean staffCaller) {
        ColumnRules.Verdict verdict = ColumnRules.of(column.table(), column.column());
        if (verdict.rule() == ColumnRules.Rule.DENIED)
            return Expectation.SHUT;
        if (verdict.rule() == ColumnRules.Rule.STAFF_ONLY && !staffCaller)
            return Expectation.EITHER;
        return Expectation.OPEN;
    }

    /**
     * The steps for one class: the columns expected open as ONE statement, and each column expected
     * shut as a statement of its own.
     *
     * <p>Separate because a batch's refusal is anonymous. Mixing one denied column into the batch of
     * forty would refuse the batch and prove nothing about the thirty-nine — and the denied column is
     * exactly the one whose answer somebody already knows and wants confirmed.
     */
    public static List<Step> stepsFor(String entity, List<ColumnOfClass> fields, boolean staffCaller,
                                      boolean askStaffOnly) {
        List<Step> steps = new ArrayList<>();
        List<Column> open = new ArrayList<>();
        // The columns expected SHUT, grouped by the DECLARATION that shuts them. A table denied whole
        // declares once and covers every column of it, so one statement measures the lot: a refusal
        // means that deny fired, and an answer means it did not, for all of them at once. Two columns
        // under two declarations can never share a statement -- a refusal would say "one of these" and
        // be recorded as "both of these", so a deny quietly removed from one would read as holding.
        Map<String, List<Column>> shutByDeclaration = new LinkedHashMap<>();
        List<Column> either = new ArrayList<>();
        for (Column column : sweepable(fields, staffCaller, askStaffOnly))
            switch (expectationFor(column, staffCaller)) {
                case OPEN -> open.add(column);
                case SHUT -> shutByDeclaration
                    .computeIfAbsent(ColumnRules.of(column.table(), column.column()).declaration(),
                                     declaration -> new ArrayList<>())
                    .add(column);
                case EITHER -> either.add(column);
            }
        if (!open.isEmpty())
            steps.add(new Step(entity, open, Expectation.OPEN));
        for (List<Column> underOneDeclaration : shutByDeclaration.values())
            steps.add(new Step(entity, underOneDeclaration, Expectation.SHUT));
        for (Column column : either)
            steps.add(new Step(entity, List.of(column), Expectation.EITHER));
        return steps;
    }

    /**
     * The two halves of a refused batch, for the next round of asking.
     *
     * <p>Bisection rather than one-by-one, and the refusal carrying no column name is what makes it the
     * only way: k closed columns out of f cost about {@code k·log₂(f)} asks. It is sound because the
     * rules are per column and independent — the compiler refuses as it resolves each field — so a half
     * that is served contains no closed column and needs no further asking.
     *
     * <p>A refusal can also be caused by a column NOT in the list: the staff-only rule reaches a comment
     * through a foreign key's default fields, so selecting a bare {@code document} is refused. The
     * halving still lands on the field that causes it, which is the field the operator has to change.
     */
    public static List<Step> halve(Step refused) {
        if (refused.single())
            return List.of();
        int middle = refused.columns().size() / 2;
        return List.of(
            new Step(refused.entity(), refused.columns().subList(0, middle), refused.expectation()),
            new Step(refused.entity(), refused.columns().subList(middle, refused.columns().size()),
                     refused.expectation()));
    }

    /**
     * The verdict for one column, once the asking has narrowed to it.
     *
     * @param expected what {@link ColumnRules} says this caller should get
     * @param actual   what the server did
     * @return null when the two agree, or the sentence naming the finding
     */
    public static String findingFor(Column column, Expectation expected, Answer actual,
                                    boolean staffCaller) {
        if (actual == Answer.BROKE || expected == Expectation.EITHER)
            // EITHER answer is correct for a staff-only column on SOME server, so neither is a finding
            // on its own. What it is instead is a reading of the tripwire, which `enforcementRead`
            // puts in words and the census turns into a finding the day it changes.
            return null;
        boolean refused = actual == Answer.REFUSED;
        if (expected == Expectation.SHUT && !refused) {
            ColumnRules.Verdict rule = ColumnRules.of(column.table(), column.column());
            return column + " was READ by " + who(staffCaller) + ", and " + rule.declaration()
                   + " is declared " + (rule.rule() == ColumnRules.Rule.STAFF_ONLY
                                        ? "staff-only" : "denied to every client")
                   + ". The rule is not holding on this server.";
        }
        if (expected == Expectation.OPEN && refused)
            return column + " was REFUSED to " + who(staffCaller)
                   + ", and nothing in this build declares it. Either a rule was added without this"
                   + " catalogue, or a screen reading it has stopped working.";
        return null;
    }

    /**
     * What a staff-only column's answer says about the server, which is not a finding but is the only
     * way to read {@code ClientReadStaffOnlyColumns.ENFORCING} from outside.
     *
     * @return null unless this was a staff-only column asked by a caller who is not staff
     */
    public static String enforcementRead(Column column, Expectation expected, Answer actual) {
        if (expected != Expectation.EITHER || actual == Answer.BROKE)
            return null;
        return actual == Answer.REFUSED
               ? column + " was refused, so this server ENFORCES the staff-only columns."
               : column + " was READ by a caller outside staff, so this server only WATCHES the"
                 + " staff-only columns — and this read has just added to the count that decides"
                 + " whether they can be enforced here.";
    }

    private static String who(boolean staffCaller) {
        return staffCaller ? "a verified back office" : "a caller outside staff";
    }

    /**
     * Every class worth asking about, in model order, with the columns each one would ask for.
     *
     * @param model     the model's fields, flattened
     * @param readable  the names of the classes this caller can read at all — the entity sweep's
     *                  answer. Empty means "ask every class", which is what a run with no census does.
     */
    public static Map<String, List<Step>> plan(List<ColumnOfClass> model, Set<String> readable,
                                               boolean staffCaller, boolean askStaffOnly) {
        Map<String, List<Step>> plan = new LinkedHashMap<>();
        for (Map.Entry<String, List<ColumnOfClass>> entry : byClass(model).entrySet()) {
            if (readable != null && !readable.isEmpty() && !readable.contains(entry.getKey()))
                continue;
            List<Step> steps = stepsFor(entry.getKey(), entry.getValue(), staffCaller, askStaffOnly);
            if (!steps.isEmpty())
                plan.put(entry.getKey(), steps);
        }
        return plan;
    }
}
