package org.kadampabookings.kbs.cli.writescope;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * What the sweep believes about who a caller is, fed payloads designed to fool it.
 *
 * <h3>What this is here for</h3>
 *
 * <p>The thing being replaced — "the first row this caller can read is its own" — was wrong for two of
 * three arms and nothing caught it, because the check and the code made the same assumption. So this
 * one does not ask the reader to agree that the scanner is right; it hands it payloads that would make
 * a careless reader wrong: the field quoted inside a string value, the field inside a nested object,
 * the field said twice, the field set to null.
 *
 * <p>The invariant that matters most is the last section's: a token either names a person or says why
 * it does not. "Not run" with no reason reads as a pass, and this tool's whole purpose is that it never
 * does that.
 *
 * @author Claude Code
 */
public final class CallerOwnPersonCheck {

    private static int pass, fail;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("— " + title);
    }

    /** A token is a base64url payload, a separator, and a signature this tool never looks at. */
    private static String token(String payload) {
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + ".not-a-real-signature";
    }

    public static void main(String[] args) {
        section("A member's token names the person the server would resolve");
        String member = token("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":121,"
            + "\"userAccountId\":88,\"$aud\":\"fo\",\"$tier\":\"long\"}");
        check("the person is read off the token: " + CallerOwnPerson.of(member),
            Integer.valueOf(121).equals(CallerOwnPerson.of(member)));
        check("and nothing is wrong, so there is no reason to print",
            CallerOwnPerson.whyNot(member) == null);
        String spaced = token("{ \"$codec\" : \"ModalityUserPrincipal\" , \"userPersonId\" : 42 }");
        check("whitespace between every token is still the same object",
            Integer.valueOf(42).equals(CallerOwnPerson.of(spaced)));
        String device = token("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":9,"
            + "\"deviceLogin\":true}");
        check("a device login is still that person",
            Integer.valueOf(9).equals(CallerOwnPerson.of(device)));

        section("Payloads built to fool it");
        // The field, quoted, inside somebody else's string value. An indexOf would take 999.
        String quoted = token("{\"$codec\":\"ModalityUserPrincipal\","
            + "\"note\":\"\\\"userPersonId\\\":999\",\"userPersonId\":7}");
        check("a key quoted inside a string value is text, not the field: " + CallerOwnPerson.of(quoted),
            Integer.valueOf(7).equals(CallerOwnPerson.of(quoted)));
        // Somebody else's field, one level down. Depth is the only thing telling them apart.
        String nested = token("{\"$codec\":\"ModalityUserPrincipal\",\"inner\":{\"userPersonId\":999}}");
        check("a nested object's field is not this object's field",
            CallerOwnPerson.of(nested) == null);
        check("and that is reported, not passed over in silence",
            CallerOwnPerson.whyNot(nested) != null);
        String twice = token("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":1,"
            + "\"userPersonId\":2}");
        check("a payload that says it twice says nothing — neither 1 nor 2 is an answer",
            CallerOwnPerson.of(twice) == null);
        String nullPerson = token("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":null}");
        check("an explicit null is no person", CallerOwnPerson.of(nullPerson) == null);
        String notANumber = token("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":\"121\"}");
        check("a quoted id is not an id — this tool aims real writes with it",
            CallerOwnPerson.of(notANumber) == null);
        String truncated = token("{\"$codec\":\"ModalityUserPrincipal\",\"userPersonId\":7");
        check("a payload that never closes is not read", CallerOwnPerson.of(truncated) == null);

        section("Callers that have no person, which is a different answer from 'unknown'");
        String guest = token("{\"$codec\":\"ModalityGuestPrincipal\",\"cartUuid\":\"a-cart-uuid\"}");
        check("a guest has none", CallerOwnPerson.of(guest) == null);
        check("and the reason says why rather than blaming the lookup: "
                + CallerOwnPerson.whyNot(guest),
            CallerOwnPerson.whyNot(guest).contains("guest is not a person"));
        String other = token("{\"$codec\":\"SomeOtherPrincipal\",\"userPersonId\":5}");
        check("an unfamiliar principal is named, not assumed to be a member",
            CallerOwnPerson.of(other) == null
            && CallerOwnPerson.whyNot(other).contains("SomeOtherPrincipal"));

        section("Nothing to read at all");
        check("no token", CallerOwnPerson.of(null) == null);
        check("not token-shaped", CallerOwnPerson.of("no-separator-here") == null);
        check("payload that is not base64", CallerOwnPerson.of("!!!not-base64!!!.sig") == null);
        check("payload that is not an object", CallerOwnPerson.of(token("[1,2,3]")) == null);

        section("The invariant: an unknown person always comes with a reason");
        // "Not run" with no reason reads as a pass. There must be no input that produces one.
        String[] every = {member, spaced, device, quoted, nested, twice, nullPerson, notANumber,
                          truncated, guest, other, null, "no-separator-here", "!!!not-base64!!!.sig",
                          token("[1,2,3]"), token(""), token("{}")};
        boolean everyOneAccountedFor = true;
        for (String each : every)
            if ((CallerOwnPerson.of(each) == null) != (CallerOwnPerson.whyNot(each) != null))
                everyOneAccountedFor = false;
        check("across " + every.length + " payloads, a person or a reason — never neither, never both",
            everyOneAccountedFor);

        System.out.println();
        System.out.println("CallerOwnPersonCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }
}
