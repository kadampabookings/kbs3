package org.kadampabookings.kbs.cli.readscope;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A {@code call} written in the editor, read into an endpoint and its arguments.
 *
 * <h3>Why the editor has a verb that is not DQL</h3>
 *
 * <p>The window's question is always the same one: what does THIS caller get back. For a select the
 * editor answers it with everything that makes an answer worth having -- a tab that can be pinned, a
 * Rerun that repeats the same question as a different caller, a strip that says what was bound. A bus
 * call answered the same question and had none of it: six clicks in a dialog, a blob of text, nothing
 * to pin and nothing to compare. {@code call claimable-bookings('audio')} puts the second kind of
 * question in the place built for the first.
 *
 * <h3>THE FENCE IS A NAME, NEVER AN ADDRESS</h3>
 *
 * <p>{@link #of} resolves through {@link Endpoints#byName}, which reads {@link Endpoints#ENDPOINTS} --
 * the four this tool may send -- and nothing else. It is deliberately not reachable by typing an
 * address: the server declares 122 operations and 23 of them write, and a verb that took
 * {@code kbs/service/…} would turn a read-scope instrument into a bus client with all of them behind
 * it, past every confirmation the editor applies to a write, since those are keyed on the shape of a
 * DQL statement and a call has none. An address is refused by saying so, not by failing to resolve.
 *
 * <h3>A CREDENTIAL IS NEVER A LITERAL</h3>
 *
 * <p>{@code cart-pending-bookings} takes the cart uuid, which is not a parameter: it is the whole of a
 * guest's claim to those bookings. The editor writes what it runs down -- {@code StatementHistory}
 * stores the statement AND its bound values in {@code conf/statement-history.tsv}, the strip shows
 * them, Rerun replays them -- so a uuid typed between quotes would be on disk in two files and on
 * screen in a tab label. Written as {@code :cartUuid} it is asked for at a masked field, used once,
 * and kept nowhere; written as {@code 'abc-123'} it is refused here, before anything is sent.
 *
 * @param name     what was written after the verb, whether or not it names anything
 * @param endpoint the one it names, or null when {@link #refusal} says why there is none
 * @param slots    one per argument the endpoint takes, in the endpoint's own order
 * @param asksDialog whether it was written bare -- {@code call claimable-bookings} -- so every value
 *                 is to be asked for, which is the editor's spelling of the drill-down's Call button
 * @param refusal  why this must not be sent, in words for the status line, or null when it may be
 *
 * @author Claude Code
 */
public record CallCommand(String name, Endpoints.Endpoint endpoint, List<Slot> slots,
                          boolean asksDialog, String refusal) {

    /**
     * One argument as it was written: a value, or a name standing in for one.
     *
     * <p>Both are held as text. What a bus call wants is decided by {@link Endpoints#typed} at the
     * moment of sending, so that {@code 42} is the number the server binds and not the string "42" --
     * and so that a value typed into a dialog and a value written between quotes travel identically.
     */
    public record Slot(String literal, String parameter) {

        /**
         * Whether this value is still to be asked for.
         *
         * <p>Asked of the LITERAL and not of the spelling, because a slot written bare -- the whole of
         * {@code call cart-pending-bookings} -- has a value to ask for and no {@code :name} to ask it
         * by. Reading the spelling instead left the bare form claiming it needed nothing, which it
         * answered by sending four nulls to a payload builder that NPEs on them.
         */
        public boolean isParameter() {
            return literal == null;
        }

        static Slot ofLiteral(String value) {
            return new Slot(value, null);
        }

        static Slot ofParameter(String spelling) {
            return new Slot(null, spelling);
        }
    }

    /** The verb, matched whole: "calling" and "callable" are not calls. */
    private static final String VERB = "call";

    /**
     * Reads a statement as a call, or answers that it is not one.
     *
     * <p>Null means DQL -- the editor carries on to the compiler exactly as before. A non-null result
     * with a {@link #refusal} means it IS a call and must not be sent, which is a different thing from
     * not being one: the first is said on the status line, the second would be a parse error about a
     * select nobody wrote.
     */
    public static CallCommand of(String statement) {
        if (statement == null)
            return null;
        String text = statement.strip();
        if (text.length() < VERB.length()
            || !text.substring(0, VERB.length()).toLowerCase(Locale.ROOT).equals(VERB))
            return null;
        if (text.length() > VERB.length() && !Character.isWhitespace(text.charAt(VERB.length())))
            return null;   // "callable" is not "call", and neither is "calling"
        String rest = text.substring(VERB.length()).strip();
        while (rest.endsWith(";"))
            rest = rest.substring(0, rest.length() - 1).strip();
        if (rest.isEmpty())
            return refused("", "call needs the name of an operation. " + theAllowed());

        int open = rest.indexOf('(');
        if (open < 0)
            return named(rest, null);
        if (!rest.endsWith(")"))
            return refused(rest.substring(0, open).strip(),
                           "the arguments are not closed: a call is name(value, …) or just the name");
        return named(rest.substring(0, open).strip(), rest.substring(open + 1, rest.length() - 1));
    }

    /** Resolves the name through the allow-list, then reads the arguments against what it takes. */
    private static CallCommand named(String name, String inside) {
        if (name.isEmpty())
            return refused(name, "call needs the name of an operation. " + theAllowed());
        if (name.indexOf('/') >= 0)
            // THE REFUSAL SAYS WHAT IS NOT ON OFFER, because an address that simply failed to resolve
            // would read as a typo and invite another go at spelling it.
            return refused(name, "call takes the NAME of an operation, never a bus address — this tool"
                                 + " sends four of the server's operations and reaches no others. "
                                 + theAllowed());
        Endpoints.Endpoint endpoint = Endpoints.byName(name);
        if (endpoint == null)
            return refused(name, "there is no operation called \"" + name + "\" that this tool may"
                                 + " send. " + theAllowed());

        List<Endpoints.Argument> wanted = Endpoints.argumentsOf(endpoint);
        if (inside == null) {
            // BARE: every value is to be asked for. The same dialog, the same labels and the same
            // masked field as the drill-down's button, with a tab under the answer afterwards.
            List<Slot> asked = new ArrayList<>();
            for (Endpoints.Argument ignored : wanted)
                asked.add(Slot.ofParameter(null));
            return new CallCommand(name, endpoint, List.copyOf(asked), true, null);
        }

        List<String> written = split(inside);
        if (written == null)
            return refused(name, "a quoted value is not closed");
        if (written.size() == 1 && written.get(0).isBlank() && wanted.isEmpty())
            written = List.of();
        if (written.size() != wanted.size())
            return refused(name, name + " takes " + count(wanted.size()) + ", and "
                                 + (written.size() == 1 ? "1 was given" : written.size() + " were given")
                                 + spelling(wanted));

        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < written.size(); i++) {
            String word = written.get(i).strip();
            Endpoints.Argument argument = wanted.get(i);
            if (word.isEmpty())
                return refused(name, "argument " + (i + 1) + " (" + argument.label() + ") is empty —"
                                     + " write '' for an empty value, so an omission cannot look like one");
            if (word.startsWith(":")) {
                if (!word.substring(1).matches("[A-Za-z][A-Za-z0-9_]*"))
                    return refused(name, "\"" + word + "\" is not a name a value can be asked for by");
                slots.add(Slot.ofParameter(word));
                continue;
            }
            String literal = word;
            if (word.length() >= 2 && word.startsWith("'") && word.endsWith("'"))
                literal = word.substring(1, word.length() - 1);
            else if (word.indexOf('\'') >= 0)
                return refused(name, "a quote inside argument " + (i + 1) + " — quote the whole value"
                                     + " or none of it");
            if (argument.secret())
                // THE ONE REFUSAL THIS VERB EXISTS TO MAKE. See the class note: the editor records what
                // it runs, by design, and this value must not be recorded anywhere.
                return refused(name, argument.label() + " is a credential, not a parameter, so it"
                                     + " cannot be written into a statement the editor saves and"
                                     + " repeats. Write :" + suggest(argument) + " and it will be asked"
                                     + " for at a masked field, used once and kept nowhere.");
            slots.add(Slot.ofLiteral(literal));
        }
        return new CallCommand(name, endpoint, List.copyOf(slots), false, null);
    }

    /** Whether any value this call binds is a credential, which decides what the window may keep. */
    public boolean bindsSecret() {
        if (endpoint == null)
            return false;
        List<Endpoints.Argument> wanted = Endpoints.argumentsOf(endpoint);
        for (int i = 0; i < wanted.size() && i < slots.size(); i++)
            if (wanted.get(i).secret())
                return true;
        return false;
    }

    /** The slots a dialog has to ask for, in order: the named ones, or all of them when written bare. */
    public List<Integer> asked() {
        List<Integer> asked = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++)
            if (slots.get(i).isParameter())
                asked.add(i);
        return asked;
    }

    /**
     * The endpoint's arguments in slot order, with the asked-for ones filled from what was typed.
     *
     * @param typed one value per {@link #asked()} entry, in the same order
     */
    public List<String> values(String[] typed) {
        List<String> values = new ArrayList<>();
        int next = 0;
        for (Slot slot : slots)
            values.add(slot.isParameter() ? (typed == null || next >= typed.length ? "" : typed[next++])
                                          : slot.literal());
        return values;
    }

    private static String suggest(Endpoints.Argument argument) {
        String[] words = argument.label().split("\\s+");
        StringBuilder name = new StringBuilder(words[0].toLowerCase(Locale.ROOT));
        for (int i = 1; i < words.length; i++)
            name.append(Character.toUpperCase(words[i].charAt(0)))
                .append(words[i].substring(1).toLowerCase(Locale.ROOT));
        return name.toString();
    }

    private static String spelling(List<Endpoints.Argument> wanted) {
        if (wanted.isEmpty())
            return "";
        StringBuilder sb = new StringBuilder(": ");
        for (int i = 0; i < wanted.size(); i++)
            sb.append(i == 0 ? "" : ", ").append(wanted.get(i).label());
        return sb.toString();
    }

    private static String count(int many) {
        return many == 1 ? "1 argument" : many + " arguments";
    }

    /**
     * The allow-list, named in every refusal, because a fence that cannot be seen cannot be worked with.
     *
     * <p>It was called {@code theFour} while there were four. The text always came from
     * {@link Endpoints#ENDPOINTS} and so stayed right when the fifth arrived; only the name went stale,
     * which is the argument for not counting them in a name.
     */
    private static String theAllowed() {
        StringBuilder sb = new StringBuilder("This tool sends: ");
        for (int i = 0; i < Endpoints.ENDPOINTS.size(); i++)
            sb.append(i == 0 ? "" : ", ").append(Endpoints.ENDPOINTS.get(i).name());
        return sb.append('.').toString();
    }

    private static CallCommand refused(String name, String why) {
        return new CallCommand(name, null, List.of(), false, why);
    }

    /**
     * The arguments as written, split on the commas BETWEEN them.
     *
     * <p>A quoted value is one value however many commas it holds -- which is not a nicety: the cart
     * endpoint's fourth argument is a list of document ids spelled {@code '1,2,3'}, so a splitter that
     * did not know about quotes would read one call of four arguments as one of six.
     *
     * @return null when a quote is left open, which must be said rather than guessed at
     */
    private static List<String> split(String inside) {
        List<String> parts = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < inside.length(); i++) {
            char c = inside.charAt(i);
            if (c == '\'')
                quoted = !quoted;
            if (c == ',' && !quoted) {
                parts.add(word.toString());
                word.setLength(0);
                continue;
            }
            word.append(c);
        }
        if (quoted)
            return null;
        parts.add(word.toString());
        return parts;
    }
}
