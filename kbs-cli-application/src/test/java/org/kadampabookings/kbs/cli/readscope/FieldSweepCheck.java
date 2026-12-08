package org.kadampabookings.kbs.cli.readscope;

import dev.webfx.stack.db.query.cli.DomainModelDescription.ColumnOfClass;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * That the field sweep asks what it says it asks, and nothing else.
 *
 * <h3>The three things worth pinning</h3>
 *
 * <ul>
 *   <li><b>No statement can return a row.</b> This sweep names every column of every table, so one row
 *       would be a real person's name, e-mail and special-needs text crossing the bus. {@code where
 *       id = -1} is the whole protection, and it is one edit away from {@code limit 1} looking
 *       reasonable — so the shape is asserted rather than trusted, for every statement the planner
 *       produces from a model fixture that includes the tables that hurt.</li>
 *   <li><b>What is left out stays left out.</b> A watched column asked by a tool adds to the running
 *       total that decides its deny; a staff-only column asked on a server that only watches does the
 *       same to the tripwire. Both exclusions are a rule in {@link FieldSweep}, and both are checked
 *       here from the caller's side rather than by reading the rule back.</li>
 *   <li><b>The bisection terminates and lands on the right column.</b> A refused batch says only that
 *       SOMETHING in it was refused — the server names the column in its own log and not to the client
 *       — so the narrowing is the only way down to a name, and a bug in it would report the wrong
 *       column with complete confidence. The loop is run here against a fixture server, which is the
 *       one part of the runner that can be checked without one.</li>
 * </ul>
 *
 * @author Claude Code
 */
public final class FieldSweepCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println(title);
    }

    private static ColumnOfClass stored(String entity, String table, String field, String column) {
        return new ColumnOfClass(entity, table, "id", field, column, false, null);
    }

    /** A stored field that points at another class, which is not a plain column read. */
    private static ColumnOfClass foreignKey(String entity, String table, String field, String column,
                                            String target) {
        return new ColumnOfClass(entity, table, "id", field, column, false, target);
    }

    private static ColumnOfClass computed(String entity, String table, String field) {
        return new ColumnOfClass(entity, table, "id", field, null, true, null);
    }

    /**
     * A model fixture built from the real tables whose rules differ, so the checks below exercise all
     * four kinds against names that are really declared rather than invented ones.
     */
    private static List<ColumnOfClass> model() {
        List<ColumnOfClass> model = new ArrayList<>();
        // Document: an ordinary column, the id, a computed field, and the staff-only comment.
        model.add(stored("Document", "document", "id", "id"));
        model.add(stored("Document", "document", "ref", "ref"));
        model.add(stored("Document", "document", "cancelled", "cancelled"));
        model.add(stored("Document", "document", "comment", "comment"));
        model.add(foreignKey("Document", "document", "person", "person_id", "Person"));
        model.add(computed("Document", "document", "listing_rate"));
        // FrontendAccount: two flatly denied columns beside an ordinary one.
        model.add(stored("FrontendAccount", "frontend_account", "id", "id"));
        model.add(stored("FrontendAccount", "frontend_account", "username", "username"));
        model.add(stored("FrontendAccount", "frontend_account", "password", "password"));
        model.add(stored("FrontendAccount", "frontend_account", "salt", "salt"));
        // Mail: a watched column.
        model.add(stored("Mail", "mail", "id", "id"));
        model.add(stored("Mail", "mail", "subject", "subject"));
        model.add(stored("Mail", "mail", "content", "content"));
        // MagicLink: a table denied whole.
        model.add(stored("MagicLink", "magic_link", "id", "id"));
        model.add(stored("MagicLink", "magic_link", "token", "token"));
        model.add(stored("MagicLink", "magic_link", "expiryDate", "expiry_date"));
        // MailAccount: the foreign key whose BARE form expands into SmtpAccount's foreign fields,
        // `icon,username + '@' + host` -- and smtp_account.username is WATCHED. Nothing about the
        // key itself says so, which is why the fixture had no reason to carry it until it did.
        model.add(stored("MailAccount", "mail_account", "id", "id"));
        model.add(stored("MailAccount", "mail_account", "name", "name"));
        model.add(foreignKey("MailAccount", "mail_account", "smtpAccount", "smtp_account_id",
                             "SmtpAccount"));
        return List.copyOf(model);
    }

    private static Set<String> names(List<FieldSweep.Column> columns) {
        Set<String> names = new TreeSet<>();
        for (FieldSweep.Column column : columns)
            names.add(column.toString());
        return names;
    }

    public static void main(String[] args) throws Exception {
        List<ColumnOfClass> model = model();

        section("The model fixture really does carry one of each kind");
        check("document.comment is staff-only here",
              ColumnRules.of("document", "comment").rule() == ColumnRules.Rule.STAFF_ONLY);
        check("frontend_account.password is denied",
              ColumnRules.of("frontend_account", "password").rule() == ColumnRules.Rule.DENIED);
        check("mail.content is watched",
              ColumnRules.of("mail", "content").rule() == ColumnRules.Rule.WATCHED);
        check("magic_link.token is denied by its table",
              ColumnRules.of("magic_link", "token").rule() == ColumnRules.Rule.DENIED);

        section("A statement returns no row, ever — which is this feature's GDPR decision");
        for (Map.Entry<String, List<FieldSweep.Step>> each
             : FieldSweep.plan(model, null, false, true).entrySet())
            for (FieldSweep.Step step : each.getValue()) {
                String dql = step.dql();
                check(dql + " — asks for no row", dql.endsWith(" where id = -1"));
                // The KEYWORD, not the substring: Filter.limitClause is a real column, and a
                // substring test would call a correct statement a finding (it did, in the model
                // check next door).
                check("  and takes no limit, which would return one",
                      !dql.matches("(?s).*\\blimit\\s.*"));
                check("  and names its class", dql.contains(" from " + each.getKey() + " "));
            }
        boolean threw = false;
        try {
            FieldSweep.statementFor("Document", List.of());
        } catch (IllegalArgumentException expected) {
            threw = true;
        }
        check("a step with no column is refused rather than sent — it would report nothing as served",
              threw);
        check("several columns go in one statement, comma-separated",
              FieldSweep.statementFor("Document", List.of(
                  new FieldSweep.Column("Document", "ref", "document", "ref"),
                  new FieldSweep.Column("Document", "cancelled", "document", "cancelled")))
                  .equals("select ref,cancelled from Document where id = -1"));

        section("The id is never asked about separately — the WHERE clause already names it");
        check("Document's id is not a column of its own",
              !names(FieldSweep.sweepable(model, true, true)).contains("Document.id"));

        section("A computed field is never asked about");
        // Not a saving: some of them do not parse at all (Document's legacy listing_* reference an alias
        // that exists only where they are used), and a compile error would read as a closed column.
        check("Document.listing_rate is left out",
              !names(FieldSweep.sweepable(model, true, true)).contains("Document.listing_rate"));

        section("A field whose NAME is a DQL keyword is left out, because nobody can name it");
        // FOUND BY THE PARSER, not by a run. `select all,event.id,notCancelled from MultipleBooking`
        // dies at column 8: "all" is a terminal in ExpressionLexer.flex and the lexer has no quoting
        // form that lets an identifier win. A run would have reported the whole class as one broken
        // statement, naming no column.
        List<ColumnOfClass> keyworded = new ArrayList<>(model);
        keyworded.add(stored("MultipleBooking", "multiple_booking", "all", "all"));
        keyworded.add(stored("MultipleBooking", "multiple_booking", "notCancelled", "not_cancelled"));
        check("it is not swept, for a staff caller or anybody else",
              !names(FieldSweep.sweepable(keyworded, true, true)).contains("MultipleBooking.all"));
        check("while its ordinary neighbour still is",
              names(FieldSweep.sweepable(keyworded, true, true))
                  .contains("MultipleBooking.notCancelled"));
        FieldSweep.Skipped unnameable = FieldSweep.skipped(keyworded, true, true).stream()
            .filter(each -> each.column().toString().equals("MultipleBooking.all"))
            .findFirst().orElse(null);
        check("and it is listed as left out, with the reason",
              unnameable != null && unnameable.why() == FieldSweep.Skip.UNNAMEABLE_IN_DQL);
        check("which says plainly it is not a refusal",
              unnameable != null && unnameable.describe().contains("DQL keyword")
              && unnameable.describe().contains("Not a refusal"));
        // BOTH DIRECTIONS AGAINST THE DECLARING FILE, the way ColumnRules holds its two sets: a
        // grammar that gains a keyword fails here rather than in somebody's run.
        // Located the way ColumnRulesCheck locates its two: from the aggregate root, which the runner
        // passes as the first argument and which defaults to the working directory.
        Path lexer = Path.of(args.length > 0 ? args[0] : ".")
            .resolve("webfx-stack-fork/webfx-stack-orm-expression/src/main/java/dev/webfx/stack/orm"
                     + "/expression/parser/jflex/ExpressionLexer.flex");
        if (!Files.exists(lexer)) {
            check("the lexer is where this check expects it — " + lexer.toAbsolutePath(), false);
        } else {
            Set<String> declared = new TreeSet<>();
            Matcher keyword = Pattern.compile("\"([a-z_]+)\"\\s+\\{ return symbol\\(")
                .matcher(Files.readString(lexer));
            while (keyword.find())
                declared.add(keyword.group(1));
            check("the lexer really declares a set of keywords — " + declared.size(),
                  declared.size() > 20);
            Set<String> copied = new TreeSet<>(FieldSweep.DQL_KEYWORDS);
            Set<String> missing = new TreeSet<>(declared);
            missing.removeAll(copied);
            check("every keyword the lexer declares is in the copy — missing " + missing,
                  missing.isEmpty());
            Set<String> extra = new TreeSet<>(copied);
            extra.removeAll(declared);
            check("and the copy invents none — extra " + extra, extra.isEmpty());
        }

        section("A WATCHED column is never asked about, by any caller, however the run is configured");
        for (boolean staff : List.of(false, true))
            for (boolean askStaffOnly : List.of(false, true))
                check("staff=" + staff + " askStaffOnly=" + askStaffOnly + ": Mail.content is left out",
                      !names(FieldSweep.sweepable(model, staff, askStaffOnly)).contains("Mail.content"));
        check("and it is reported as left out, with the reason",
              FieldSweep.skipped(model, false, true).stream()
                  .anyMatch(s -> s.column().toString().equals("Mail.content")
                                 && s.why() == FieldSweep.Skip.WATCHED));
        check("Mail.subject, beside it, IS asked about",
              names(FieldSweep.sweepable(model, false, false)).contains("Mail.subject"));

        section("A STAFF-ONLY column is held back from a non-staff caller by default");
        // The rule is a tripwire: enforced on staging, only WATCHED on production, where each non-staff
        // read adds to the count somebody is waiting to see stay at zero. So the default does not ask.
        check("Document.comment is not asked by a caller outside staff",
              !names(FieldSweep.sweepable(model, false, false)).contains("Document.comment"));
        check("and the reason says so",
              FieldSweep.skipped(model, false, false).stream()
                  .anyMatch(s -> s.column().toString().equals("Document.comment")
                                 && s.why() == FieldSweep.Skip.STAFF_ONLY_HELD_BACK));
        check("--ask-staff-only asks it",
              names(FieldSweep.sweepable(model, false, true)).contains("Document.comment"));
        check("and staff asks it either way — the rule serves staff, so nothing is spent",
              names(FieldSweep.sweepable(model, true, false)).contains("Document.comment")
              && names(FieldSweep.sweepable(model, true, true)).contains("Document.comment"));
        check("a staff caller has nothing held back but the watches",
              FieldSweep.skipped(model, true, false).stream()
                  .allMatch(s -> s.why() == FieldSweep.Skip.WATCHED));

        section("What the declaration expects of each column");
        FieldSweep.Column comment = new FieldSweep.Column("Document", "comment", "document", "comment");
        FieldSweep.Column password =
            new FieldSweep.Column("FrontendAccount", "password", "frontend_account", "password");
        FieldSweep.Column ref = new FieldSweep.Column("Document", "ref", "document", "ref");
        check("a denied column is SHUT to a caller outside staff",
              FieldSweep.expectationFor(password, false) == FieldSweep.Expectation.SHUT);
        check("and SHUT to staff too — that is what makes it a deny",
              FieldSweep.expectationFor(password, true) == FieldSweep.Expectation.SHUT);
        check("a staff-only column is EITHER to a caller outside staff: the rule is a tripwire",
              FieldSweep.expectationFor(comment, false) == FieldSweep.Expectation.EITHER);
        check("and OPEN to staff", FieldSweep.expectationFor(comment, true)
                                   == FieldSweep.Expectation.OPEN);
        check("a column nothing names is OPEN",
              FieldSweep.expectationFor(ref, false) == FieldSweep.Expectation.OPEN);

        section("A step never mixes expectations, because a refused batch is anonymous");
        // Mixing one denied column into a batch of forty would refuse the batch and prove nothing about
        // the thirty-nine -- and the denied one is exactly the column somebody already knows the answer
        // for and wants confirmed.
        for (Map.Entry<String, List<FieldSweep.Step>> each
             : FieldSweep.plan(model, null, false, true).entrySet())
            for (FieldSweep.Step step : each.getValue()) {
                Set<FieldSweep.Expectation> inStep = new LinkedHashSet<>();
                for (FieldSweep.Column column : step.columns())
                    inStep.add(FieldSweep.expectationFor(column, false));
                check(each.getKey() + " " + step.expectation() + ": every column in the step agrees",
                      inStep.equals(Set.of(step.expectation())));
                Set<String> declarations = new LinkedHashSet<>();
                for (FieldSweep.Column column : step.columns())
                    declarations.add(String.valueOf(
                        ColumnRules.of(column.table(), column.column()).declaration()));
                check("  and a step expecting a refusal rests on ONE declaration, so recording the"
                      + " refusal for every column in it says what the server said",
                      step.expectation() == FieldSweep.Expectation.OPEN || declarations.size() == 1);
            }
        List<FieldSweep.Step> documentSteps =
            FieldSweep.plan(model, null, false, true).get("Document");
        check("Document is asked in one batch plus its one held-back column", documentSteps.size() == 2);
        check("and the batch comes first, so the common case is measured before the exceptions",
              documentSteps.get(0).expectation() == FieldSweep.Expectation.OPEN);

        section("A table denied WHOLE is one statement, not one per column");
        // Each refused statement writes a line into the server's own refusal census -- the list somebody
        // reads to find clients still sending denied columns -- so asking twice for one declaration is
        // not only waste, it is noise in a place where an entry is supposed to mean something.
        List<FieldSweep.Step> magicLink = FieldSweep.plan(model, null, false, false).get("MagicLink");
        check("MagicLink's two denied columns are asked in one statement — " + magicLink.size(),
              magicLink.size() == 1 && magicLink.get(0).columns().size() == 2);
        check("and that statement expects a refusal",
              magicLink.get(0).expectation() == FieldSweep.Expectation.SHUT);
        check("while two columns denied by two SEPARATE declarations are never batched: a refusal"
              + " would say 'one of these' and be recorded as 'both of these'",
              FieldSweep.plan(model, null, false, false).get("FrontendAccount").stream()
                  .filter(step -> step.expectation() == FieldSweep.Expectation.SHUT).count() == 2);

        section("Narrowing happens only where the refusal is a surprise");
        check("an OPEN batch is narrowable — which column refused it is the finding",
              new FieldSweep.Step("Person", columns(4), FieldSweep.Expectation.OPEN).narrowable());
        check("a single column is not: there is nothing left to split",
              !new FieldSweep.Step("Person", columns(1), FieldSweep.Expectation.OPEN).narrowable());
        check("a SHUT batch is not: it rests on one declaration, so the refusal is already explained",
              !magicLink.get(0).narrowable());

        section("Halving covers the batch exactly once, and stops at one column");
        FieldSweep.Step batch = new FieldSweep.Step("Person", columns(7), FieldSweep.Expectation.OPEN);
        List<FieldSweep.Step> halves = FieldSweep.halve(batch);
        check("a batch of 7 halves into two steps", halves.size() == 2);
        check("3 and 4, so neither half is empty — an empty one would never terminate",
              halves.get(0).columns().size() == 3 && halves.get(1).columns().size() == 4);
        Set<String> covered = new TreeSet<>(names(halves.get(0).columns()));
        covered.addAll(names(halves.get(1).columns()));
        check("and together they are the batch, with nothing lost and nothing twice",
              covered.equals(names(batch.columns())));
        check("each half keeps the expectation it is testing",
              halves.stream().allMatch(h -> h.expectation() == batch.expectation()));
        check("a single column does not halve — that is where the narrowing stops",
              FieldSweep.halve(halves.get(1).columns().size() == 1 ? halves.get(1)
                               : new FieldSweep.Step("Person", columns(1),
                                                     FieldSweep.Expectation.OPEN)).isEmpty());

        section("The narrowing finds the closed column, and does it in log time");
        // The runner's loop, run against a fixture server that refuses any statement naming `f13`. If
        // this is wrong it is wrong confidently: it would name a column that is open as the one closed.
        for (int size : List.of(1, 2, 3, 7, 8, 64, 67)) {
            Narrowing narrowing = narrow(columns(size), Set.of("f13"));
            boolean expected = size > 13;
            check("a batch of " + size + (expected ? " narrows to f13" : " finds nothing closed")
                  + " in " + narrowing.asks() + " asks",
                  narrowing.found().equals(expected ? Set.of("f13") : Set.of()));
            int ceiling = 2 * (int) Math.ceil(Math.log(Math.max(size, 2)) / Math.log(2)) + 2;
            check("  and in no more than " + ceiling + " statements, not " + size,
                  narrowing.asks() <= ceiling);
        }
        Narrowing three = narrow(columns(8), Set.of("f0", "f3", "f7"));
        check("three closed columns in a batch of 8 are all found",
              three.found().equals(Set.of("f0", "f3", "f7")));
        check("and every other column of that batch is reported served — " + three.served().size(),
              three.served().size() == 5 && !three.served().contains("f3"));

        section("A foreign key is NEVER named bare — the exclusions are keyed on what a statement says");
        // THE EXPANSION IS THE HOLE. Selecting a key bare compiles into the target class's default
        // foreign fields, so the statement reaches columns the planner never named and never checked
        // against ColumnRules. Two real paths, both found by a security review of this feature and
        // neither visible on an ENFORCING server, where the expansion is refused and reads as a
        // control working:
        //   MailAccount.smtpAccount -> SmtpAccount's `icon,username + '@' + host`, and
        //     smtp_account.username is WATCHED -- and the server's watch pass runs in
        //     DqlClientQueryInspector.describe(), BEFORE decide(), so the count moves even when the
        //     statement is then refused.
        //   sixteen keys -> a staff-only comment (11 at Document's <ident>.noteIcon, 3 at
        //     ResourceConfiguration's foreign fields, 2 at DocumentLine, which reaches Document's).
        // `<field>.id` cannot expand, whatever the target carries, so the shape is the protection and
        // no rule in here has to predict the compiler for ever.
        FieldSweep.Column fk = new FieldSweep.Column("Document", "person", "document", "person_id",
                                                     "Person");
        check("a foreign key says so", fk.isForeignKey()
              && !new FieldSweep.Column("Document", "ref", "document", "ref").isForeignKey());
        check("it is spelled by its key inside a statement — " + FieldSweep.nameInStatement(fk),
              FieldSweep.nameInStatement(fk).equals("person.id"));
        check("and a plain column is spelled as it is",
              FieldSweep.nameInStatement(new FieldSweep.Column("Document", "ref", "document", "ref"))
                  .equals("ref"));
        check("a batch mixing the two names the key by its key",
              FieldSweep.statementFor("Document", List.of(
                  new FieldSweep.Column("Document", "ref", "document", "ref"), fk))
                  .equals("select ref,person.id from Document where id = -1"));
        check("asking about it alone is the same shape: " + FieldSweep.keyOnlyStatementFor(fk),
              FieldSweep.keyOnlyStatementFor(fk).equals(
                  "select person.id from Document where id = -1"));
        check("the model carries the foreign class through to the column",
              FieldSweep.sweepable(model, true, true).stream()
                  .filter(c -> c.toString().equals("Document.person"))
                  .allMatch(c -> "Person".equals(c.foreign())));
        // THE WHOLE PLAN, not a hand-picked column: no statement this run would send names a foreign
        // key bare, on any caller or flag. This is the assertion that would have caught both findings.
        for (boolean staff : List.of(false, true))
            for (boolean askStaffOnly : List.of(false, true)) {
                Set<String> bare = new TreeSet<>();
                for (Map.Entry<String, List<FieldSweep.Step>> each
                     : FieldSweep.plan(model, null, staff, askStaffOnly).entrySet())
                    for (FieldSweep.Step step : each.getValue())
                        for (FieldSweep.Column column : step.columns())
                            if (column.isForeignKey()
                                && !step.dql().contains(column.field() + ".id"))
                                bare.add(column.toString());
                check("staff=" + staff + " askStaffOnly=" + askStaffOnly
                      + ": no key is named bare anywhere in the plan — " + bare, bare.isEmpty());
            }
        // The REAL path is asserted against the REAL model, in FieldSweepModelCheck — a fixture
        // carries the classes somebody thought of, and this one had no MailAccount in it, which is
        // exactly why the defect got through. Here the fixture carries it so the shape is pinned.
        FieldSweep.Column smtp = FieldSweep.sweepable(model, true, true).stream()
            .filter(c -> c.toString().equals("MailAccount.smtpAccount")).findFirst().orElse(null);
        check("MailAccount.smtpAccount is a foreign key to SmtpAccount — the path that reaches the"
              + " WATCHED smtp_account.username",
              smtp != null && "SmtpAccount".equals(smtp.foreign()));
        check("and the statement asking about it cannot expand into that class's fields",
              smtp != null && FieldSweep.statementFor("MailAccount", List.of(smtp))
                  .equals("select smtpAccount.id from MailAccount where id = -1"));
        String shape = FieldSweep.foreignKeyShapeNote(17);
        check("a run says what it did, so the promise can be checked",
              shape.contains("17") && shape.contains("smtp_account.username")
              && shape.contains("<field>.id"));

        section("A column the DATABASE does not have is told from a broken tool, and named");
        // A batch takes every column in it down, so the first staging run reported 68 columns absent
        // where four were. The name is in the message, so the one that failed is told from the ones
        // that never got a chance -- and those are asked again without it, which is how the fourth
        // was found at all: News.teachingTopic sat behind News.teacher.
        String missing = "The query was refused: Server error: ERROR: column t1.package does not"
                         + " exist (42703)";
        check("an undefined column is a finding about the MODEL",
              FieldSweep.namesSomethingTheDatabaseLacks(missing));
        check("and so is an undefined table",
              FieldSweep.namesSomethingTheDatabaseLacks("ERROR: relation \"food\" does not exist"
                                                        + " (42P01)"));
        check("a dropped bus is not — it says nothing about anybody's read scope",
              !FieldSweep.namesSomethingTheDatabaseLacks("Bus closed, reason = {code:1006}"));
        check("null is not", !FieldSweep.namesSomethingTheDatabaseLacks(null));
        check("the column is read out of the message, without the compiler's alias: "
              + FieldSweep.columnTheDatabaseLacks(missing),
              "package".equals(FieldSweep.columnTheDatabaseLacks(missing)));
        check("including one with underscores",
              "teacher_id".equals(FieldSweep.columnTheDatabaseLacks(
                  "ERROR: column t1.teacher_id does not exist (42703)")));
        check("and a message that names none gives none",
              FieldSweep.columnTheDatabaseLacks("Bus closed") == null);
        // THE COMBINATION THAT CAUSED THE COUNTING BUG, pinned as a pair rather than left implicit. A
        // missing RELATION is a finding about the model AND names no column, so the runner cannot
        // single out one column and marks every column of that statement absent. One statement, many
        // absent columns -- which is why the tool's own failures are counted as each statement is
        // judged instead of being worked out by subtracting the two afterwards.
        String missingRelation = "Server error: ERROR: relation \"food\" does not exist (42P01)";
        check("a missing relation is a model finding that names no column",
              FieldSweep.namesSomethingTheDatabaseLacks(missingRelation)
              && FieldSweep.columnTheDatabaseLacks(missingRelation) == null);
        FieldSweep.Step batchOfThree = new FieldSweep.Step("Person", columns(3),
                                                           FieldSweep.Expectation.OPEN);
        FieldSweep.Step rest = FieldSweep.without(batchOfThree, batchOfThree.columns().get(1));
        check("the rest of a broken batch is asked again without the column that broke it",
              rest.columns().size() == 2 && !names(rest.columns()).contains("Person.f1"));
        check("and it keeps the expectation it was testing",
              rest.expectation() == batchOfThree.expectation());
        check("a batch of one leaves no rest, so the asking stops rather than looping",
              FieldSweep.without(new FieldSweep.Step("Person", columns(1),
                                                     FieldSweep.Expectation.OPEN),
                                 columns(1).get(0)) == null);

        section("The verdict for one column, once the asking has narrowed to it");
        check("SHUT and refused agrees, so no finding",
              FieldSweep.findingFor(password, FieldSweep.Expectation.SHUT,
                                    FieldSweep.Answer.REFUSED, false) == null);
        String read = FieldSweep.findingFor(password, FieldSweep.Expectation.SHUT,
                                            FieldSweep.Answer.SERVED, false);
        check("SHUT and served is a finding", read != null);
        check("  that names the column and says the rule is not holding",
              read != null && read.contains("FrontendAccount.password") && read.contains("not holding"));
        check("OPEN and served agrees",
              FieldSweep.findingFor(ref, FieldSweep.Expectation.OPEN,
                                    FieldSweep.Answer.SERVED, false) == null);
        String shut = FieldSweep.findingFor(ref, FieldSweep.Expectation.OPEN,
                                            FieldSweep.Answer.REFUSED, false);
        check("OPEN and refused is a finding too — a screen may have stopped working", shut != null);
        check("  and it says which of the two it might be",
              shut != null && shut.contains("rule was added") && shut.contains("stopped working"));
        check("BROKE is never a finding: a statement that did not run says nothing about any column",
              FieldSweep.findingFor(password, FieldSweep.Expectation.SHUT,
                                    FieldSweep.Answer.BROKE, false) == null
              && FieldSweep.findingFor(ref, FieldSweep.Expectation.OPEN,
                                       FieldSweep.Answer.BROKE, false) == null);

        section("EITHER is never a finding — it is a reading of the tripwire");
        check("refused is not a finding",
              FieldSweep.findingFor(comment, FieldSweep.Expectation.EITHER,
                                    FieldSweep.Answer.REFUSED, false) == null);
        check("and served is not a finding either, because production is the server that serves it",
              FieldSweep.findingFor(comment, FieldSweep.Expectation.EITHER,
                                    FieldSweep.Answer.SERVED, false) == null);
        String enforces = FieldSweep.enforcementRead(comment, FieldSweep.Expectation.EITHER,
                                                     FieldSweep.Answer.REFUSED);
        String watches = FieldSweep.enforcementRead(comment, FieldSweep.Expectation.EITHER,
                                                    FieldSweep.Answer.SERVED);
        check("a refusal reads as a server that ENFORCES",
              enforces != null && enforces.contains("ENFORCES"));
        check("an answer reads as one that only WATCHES",
              watches != null && watches.contains("WATCHES"));
        check("and says the read has just added to the count that decides the flip",
              watches != null && watches.contains("added to the count"));
        check("nothing else produces a reading",
              FieldSweep.enforcementRead(ref, FieldSweep.Expectation.OPEN,
                                         FieldSweep.Answer.SERVED) == null
              && FieldSweep.enforcementRead(comment, FieldSweep.Expectation.EITHER,
                                            FieldSweep.Answer.BROKE) == null);

        section("The plan asks only about classes this caller can read at all");
        // Where the tier refuses the root, every column of it is refused for the root's reason: asking
        // re-measures the entity sweep one statement at a time and learns nothing about a column.
        Map<String, List<FieldSweep.Step>> narrowed =
            FieldSweep.plan(model, Set.of("Mail", "Document"), false, false);
        check("two classes asked, not four — " + narrowed.keySet(),
              narrowed.keySet().equals(Set.of("Document", "Mail")));
        check("an empty readable set asks about everything, which is what a first run does",
              FieldSweep.plan(model, Set.of(), false, false).size()
              == FieldSweep.plan(model, null, false, false).size());
        check("a class whose every column is left out produces no step at all",
              !FieldSweep.plan(List.of(stored("Mail", "mail", "id", "id"),
                                       stored("Mail", "mail", "content", "content")),
                               null, false, false).containsKey("Mail"));
        check("MagicLink's denied columns are still asked about — a deny is measurable, and the point",
              FieldSweep.plan(model, null, false, false).containsKey("MagicLink"));

        System.out.println();
        System.out.println((fail == 0 ? "✓ " : "✗ ") + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static List<FieldSweep.Column> columns(int howMany) {
        List<FieldSweep.Column> columns = new ArrayList<>();
        for (int i = 0; i < howMany; i++)
            columns.add(new FieldSweep.Column("Person", "f" + i, "person", "f" + i));
        return columns;
    }

    /** What the narrowing cost and what it concluded. */
    private record Narrowing(Set<String> found, Set<String> served, int asks) {
    }

    /**
     * The runner's bisection loop, over a server that refuses any statement naming a closed column and
     * tells the caller nothing more — which is exactly what the real one does.
     */
    private static Narrowing narrow(List<FieldSweep.Column> batch, Set<String> closed) {
        Deque<FieldSweep.Step> pending = new ArrayDeque<>();
        pending.add(new FieldSweep.Step("Person", batch, FieldSweep.Expectation.OPEN));
        Set<String> found = new TreeSet<>();
        Set<String> served = new TreeSet<>();
        int asks = 0;
        while (!pending.isEmpty()) {
            FieldSweep.Step asking = pending.poll();
            asks++;
            if (asks > 1000)
                throw new IllegalStateException("the narrowing did not terminate");
            boolean refused = asking.columns().stream().anyMatch(c -> closed.contains(c.field()));
            if (!refused) {
                for (FieldSweep.Column column : asking.columns())
                    served.add(column.field());
                continue;
            }
            if (!asking.narrowable()) {
                for (FieldSweep.Column column : asking.columns())
                    found.add(column.field());
                continue;
            }
            pending.addAll(FieldSweep.halve(asking));
        }
        return new Narrowing(found, served, asks);
    }

    private FieldSweepCheck() {
    }
}
