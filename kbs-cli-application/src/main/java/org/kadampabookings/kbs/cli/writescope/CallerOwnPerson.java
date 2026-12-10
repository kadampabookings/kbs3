package org.kadampabookings.kbs.cli.writescope;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * The person a caller IS, read from the session token it already holds.
 *
 * <h3>Why not "the first row it can read"</h3>
 *
 * <p>The write sweep needs the caller's own person to aim the halves that say "a member writes this
 * about THEMSELVES". It used to take the first row the caller could read — {@code select id from Person
 * order by id limit 1} — on the grounds that a row-scoped read returns only your own row.
 *
 * <p>That is a claim about the SCOPE, not about reading, and it holds for exactly one arm. A member is
 * row-scoped to itself, so it was right by accident. A back-office caller reads everybody, so it
 * returned the lowest id in the table — a stranger — and every probe aimed at them was labelled "own
 * person". A guest reads the cart's person, which is not its own either.
 *
 * <p>So ask the session instead of the data. The token the caller signed in with carries the principal
 * it asserts, and {@code ModalityUserPrincipal} names the person. That is the same thing the server
 * itself consults — {@code BackofficeTierReadPolicy} resolves the caller's person with
 * {@code ModalityUserPrincipal.getUserPersonId(...)} — so the tool and the rule now agree about who the
 * caller is instead of inferring it from what came back.
 *
 * <h3>What this is NOT</h3>
 *
 * <p>Reading one's own token is not a privilege. The server re-derives the principal from the signature
 * on every call and refuses anything this caller may not do; a token edited here would buy nothing but a
 * refusal. The value is only used to AIM a probe, never to claim an authorization.
 *
 * <p>It names the person and nothing else. A caller's own attendance or conversation is not in the
 * token, so those halves still need a scoped read — and for an arm that reads more than its own rows,
 * they stay unmeasured rather than aimed at a stranger.
 *
 * <p>A GUEST has no own person at all: its token asserts a {@code ModalityGuestPrincipal}, which holds a
 * cart, not a person. "There is none" is a different answer from "it could not be discovered", and the
 * sweep says which.
 *
 * <h3>Why it reads the payload by hand</h3>
 *
 * <p>The platform's JSON parser is not visible to this module, and making it visible means a
 * {@code webfx.xml} dependency and a {@code webfx update} — a regeneration this repository has been
 * bitten by often enough to have a section about it. That is too much machinery for one integer.
 *
 * <p>So {@link #topLevelValue} reads the one field it wants, and it is NOT a JSON parser: it tracks
 * string literals and nesting depth so a key quoted inside a value, or buried in a nested object, is
 * not mistaken for the field, and it returns null — never a guess — for anything else. Every caller of
 * it treats null as "unknown", which the sweep reports as not run with a reason.
 *
 * @author Claude Code
 */
public final class CallerOwnPerson {

    /** The token's payload ends at the first separator, exactly as the audience claim is read. */
    private static final char SEPARATOR = '.';
    private static final String CODEC_KEY = "$codec";
    private static final String MEMBER_PRINCIPAL = "ModalityUserPrincipal";
    private static final String GUEST_PRINCIPAL = "ModalityGuestPrincipal";
    private static final String PERSON_KEY = "userPersonId";

    /**
     * Where a caller's own attendance is, given the person its session names.
     *
     * <p>Three hops — and a dotted path has meant something far worse than a join before. {@code select
     * documentLine.document.id from Attendance} once compiled to seventeen columns including Document's
     * {@code special_needs}, {@code comment} and {@code request}: members' health and accessibility
     * notes, read in order to count rows ({@code DqlForeignFieldsCheck}). So this one was compiled
     * against the server's own model before being written down, and it gives
     * {@code select t1.id from attendance as t1 join document_line j2 on j2.id=t1.document_line_id join
     * document j3 on j3.id=j2.document_id where j3.person_id=$1} — one column, two joins, no display
     * fields. Checked, not assumed.
     *
     * <p>Inner joins, which is right here: an attendance whose line or document is missing is not this
     * person's attendance.
     */
    public static final String OWN_ATTENDANCE =
        "select id from Attendance where documentLine.document.person=$1 order by id limit 1";

    /**
     * Where a caller's own conversation is.
     *
     * <p>{@code viewerPerson} is the member-sense owner — the person the conversation is ABOUT — which
     * is what the shape means by "their own support conversation". A staff caller is the assignee of
     * conversations that are emphatically not its own in that sense, and writing into one of those is
     * the thing the ANOTHER half is for.
     */
    public static final String OWN_CONVERSATION =
        "select id from Conversation where viewerPerson=$1 order by id limit 1";

    private CallerOwnPerson() {}

    /** The caller's own person id, or null when the token does not name one — {@link #whyNot} says why. */
    public static Integer of(String token) {
        return read(token).personId();
    }

    /**
     * Why this token names no person, as a sentence for a not-run row, or null when it names one.
     *
     * <p>Every branch says something a reader can act on. "Not run" with no reason is the one outcome
     * this tool must never produce: it reads as a pass.
     */
    public static String whyNot(String token) {
        return read(token).why();
    }

    /** Exactly one of the two is set. */
    private record Read(Integer personId, String why) {}

    private static Read read(String token) {
        if (token == null || token.isBlank())
            return new Read(null, "this caller holds no token, so there is nobody to be");
        int firstSeparator = token.indexOf(SEPARATOR);
        if (firstSeparator <= 0)
            return new Read(null, "this caller's token is not token-shaped, so who it asserts cannot"
                + " be read");
        String payload;
        try {
            payload = new String(Base64.getUrlDecoder().decode(token.substring(0, firstSeparator)),
                                 StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            return new Read(null, "this caller's token does not decode, so who it asserts cannot be read");
        }
        String principal = unquoted(topLevelValue(payload, CODEC_KEY));
        if (GUEST_PRINCIPAL.equals(principal))
            return new Read(null, "a guest is not a person — its session asserts a cart, so there is no"
                + " own person for a write to be about");
        if (principal != null && !MEMBER_PRINCIPAL.equals(principal))
            return new Read(null, "this caller's session asserts a " + principal + ", which names no"
                + " person");
        Integer personId = asInteger(topLevelValue(payload, PERSON_KEY));
        if (personId == null)
            return new Read(null, "this caller's session names no person, so the OWN halves have"
                + " nothing to be about");
        return new Read(personId, null);
    }

    /**
     * The raw text of a TOP-LEVEL key's value, or null when the object does not plainly have one.
     *
     * <p>Not a JSON parser. It walks the payload tracking string literals (escapes included) and nesting
     * depth, so {@code {"note":"userPersonId:999"}} and {@code {"inner":{"userPersonId":999}}} both
     * yield null for {@code userPersonId} — the first is text that merely looks like the field, the
     * second is somebody else's field. A key that appears twice at the top level yields null too: an
     * ambiguous payload is not an answer.
     */
    private static String topLevelValue(String payload, String key) {
        String found = null;
        int depth = 0;
        boolean inString = false, escaped = false;
        int stringStart = -1;
        for (int i = 0; i < payload.length(); i++) {
            char c = payload.charAt(i);
            if (inString) {
                if (escaped)
                    escaped = false;
                else if (c == '\\')
                    escaped = true;
                else if (c == '"') {
                    inString = false;
                    // A key is a string at depth 1 whose next non-blank character is a colon.
                    if (depth == 1) {
                        int after = skipBlanks(payload, i + 1);
                        if (after < payload.length() && payload.charAt(after) == ':'
                            && key.equals(payload.substring(stringStart + 1, i))) {
                            if (found != null)
                                return null; // said twice, so it says nothing
                            int valueStart = skipBlanks(payload, after + 1);
                            int valueEnd = endOfValue(payload, valueStart);
                            if (valueEnd < 0)
                                return null;
                            found = payload.substring(valueStart, valueEnd).strip();
                            i = valueEnd - 1;
                        }
                    }
                }
                continue;
            }
            if (c == '"') {
                inString = true;
                stringStart = i;
            } else if (c == '{' || c == '[')
                depth++;
            else if (c == '}' || c == ']')
                depth--;
        }
        return inString || depth != 0 ? null : found;
    }

    private static int skipBlanks(String text, int from) {
        int i = from;
        while (i < text.length() && Character.isWhitespace(text.charAt(i)))
            i++;
        return i;
    }

    /** Where a top-level value ends: the comma or brace that closes it, skipping over nested structure. */
    private static int endOfValue(String text, int from) {
        int depth = 0;
        boolean inString = false, escaped = false;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                if (escaped)
                    escaped = false;
                else if (c == '\\')
                    escaped = true;
                else if (c == '"')
                    inString = false;
                continue;
            }
            if (c == '"')
                inString = true;
            else if (c == '{' || c == '[')
                depth++;
            else if (c == '}' || c == ']') {
                if (depth == 0)
                    return i;
                depth--;
            } else if (c == ',' && depth == 0)
                return i;
        }
        return -1;
    }

    /** The contents of a quoted value, or null when it is not a plain quoted string. */
    private static String unquoted(String raw) {
        return raw != null && raw.length() >= 2 && raw.charAt(0) == '"' && raw.endsWith("\"")
            ? raw.substring(1, raw.length() - 1) : null;
    }

    /** A plain integer value, or null for anything else — {@code null}, a string, a decimal. */
    private static Integer asInteger(String raw) {
        if (raw == null || raw.isEmpty())
            return null;
        try {
            return Integer.valueOf(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
