package org.kadampabookings.kbs.cli.ui;

import dev.webfx.stack.db.query.cli.DqlColouring;
import org.kadampabookings.kbs.cli.readscope.Endpoints;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The editor's second verb, in the editor's own colours.
 *
 * <h3>Why the DQL lexer cannot do this</h3>
 *
 * <p>{@link DqlColouring} works from the generated DQL lexer, which knows {@code select} and knows
 * nothing else; handed {@code call claimable-bookings('audio')} it finds no keyword, splits the name
 * at its hyphens into three identifiers, and paints {@code false} as a literal in the middle of an
 * argument list. The line comes out looking like a statement that half-parsed, which is exactly the
 * impression a verb that parses perfectly should not give. Adding the verb to the lexer instead would
 * mean teaching the DQL grammar about an operation list that is not DQL and is not even the server's.
 *
 * <h3>THE NAME LIGHTS UP ONLY WHEN IT IS ONE</h3>
 *
 * <p>An endpoint name is painted as a class when {@link Endpoints#byName} resolves it, and left plain
 * when it does not. That is the useful half of this: the allow-list is four names out of the server's
 * hundred and twenty-two, and the difference between a name this tool can send and one it cannot is
 * otherwise invisible until the statement is run and refused. Here it shows while it is being typed —
 * the same green the drill-down paints a callable row in, for the same reason.
 *
 * @author Claude Code
 */
final class CallColouring {

    private CallColouring() {
    }

    /**
     * The spans of a call line, or null when this line is not one and DQL should have it.
     *
     * <p>Null rather than an empty list, because empty is a real answer: a line that IS a call and
     * holds nothing worth colouring must not fall through to a lexer that would colour it wrongly.
     *
     * @param insideBlockComment whether an unclosed {@code /*} above has this line, in which case it
     *                           is comment text that happens to read like a call
     */
    static List<DqlColouring.Span> spans(String line, boolean insideBlockComment) {
        if (line == null || insideBlockComment)
            return null;
        int at = 0;
        while (at < line.length() && Character.isWhitespace(line.charAt(at)))
            at++;
        int verb = at;
        while (at < line.length() && Character.isLetter(line.charAt(at)))
            at++;
        // THE WHOLE WORD. Every letter is taken before comparing, so "callable" and "calling" are not
        // calls -- the same boundary the parser applies, and the two have to agree or a line would be
        // painted as something it will not run as.
        if (!line.substring(verb, at).toLowerCase(Locale.ROOT).equals("call"))
            return null;

        List<DqlColouring.Span> spans = new ArrayList<>();
        spans.add(new DqlColouring.Span(verb, at, DqlColouring.Kind.KEYWORD));
        while (at < line.length() && Character.isWhitespace(line.charAt(at)))
            at++;
        int name = at;
        while (at < line.length()
               && (Character.isLetterOrDigit(line.charAt(at)) || line.charAt(at) == '-'))
            at++;
        if (at > name && Endpoints.byName(line.substring(name, at)) != null)
            spans.add(new DqlColouring.Span(name, at, DqlColouring.Kind.CLASS));

        boolean quoted = false;
        while (at < line.length()) {
            char c = line.charAt(at);
            if (c == '\'') {
                quoted = !quoted;
                at++;
                continue;
            }
            if (quoted) {
                at++;
                continue;
            }
            // A TRAILING COMMENT IS STILL A COMMENT, and it is the one thing on a call line that the
            // operator may be using to say why the call is there. Everything after it is comment,
            // quotes included, so this ends the scan.
            if (line.startsWith("--", at) || line.startsWith("//", at)) {
                spans.add(new DqlColouring.Span(at, line.length(), DqlColouring.Kind.COMMENT));
                break;
            }
            if (c == ':') {
                int from = at++;
                while (at < line.length()
                       && (Character.isLetterOrDigit(line.charAt(at)) || line.charAt(at) == '_'))
                    at++;
                if (at > from + 1)
                    spans.add(new DqlColouring.Span(from, at, DqlColouring.Kind.PARAMETER));
                continue;
            }
            int word = wordAt(line, at, "true");
            if (word < 0)
                word = wordAt(line, at, "false");
            if (word > 0) {
                spans.add(new DqlColouring.Span(at, at + word, DqlColouring.Kind.KEYWORD));
                at += word;
                continue;
            }
            at++;
        }
        return spans;
    }

    /** The length of {@code word} when it starts here as a whole word, else -1. */
    private static int wordAt(String line, int at, String word) {
        if (!line.regionMatches(true, at, word, 0, word.length()))
            return -1;
        if (at > 0 && (Character.isLetterOrDigit(line.charAt(at - 1)) || line.charAt(at - 1) == '_'))
            return -1;
        int after = at + word.length();
        if (after < line.length()
            && (Character.isLetterOrDigit(line.charAt(after)) || line.charAt(after) == '_'))
            return -1;
        return word.length();
    }
}
