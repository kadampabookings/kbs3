package org.kadampabookings.kbs.cli;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The row-id memo handed to the census when the rollback demonstration is delegated to another caller.
 *
 * <p>The sweep aims each probe at "the first row this caller can see" and memoises those ids. Sharing
 * that memo across two different callers is the quiet way to corrupt a census: the measured caller
 * would be aimed at rows the DEMONSTRATOR could see, which on a row-scoped table is another person's
 * record. Every such probe would be refused for the wrong reason -- row scope, recorded as a write
 * refusal -- and the sweep would be sending writes at a stranger's row while reporting a clean result.
 *
 * @author Claude Code
 */
public class CensusRowMemoCheck {

    private static int pass, fail;

    public static void main(String[] args) {
        System.out.println();
        System.out.println("One caller does both: the memo is reused, so each table is read once");
        Map<String, Integer> shared = new LinkedHashMap<>();
        shared.put("Country", 1);
        Map<String, Integer> same = KbsCli.censusRowMemo(shared, true);
        check("the census gets the very same map", same == shared);
        check("and keeps what the self-test already read", same.get("Country") == 1);

        System.out.println();
        System.out.println("Delegated: the census starts blank and reads its own rows");
        Map<String, Integer> demonstrators = new LinkedHashMap<>();
        demonstrators.put("Document", 574);   // a row the DEMONSTRATOR could see
        demonstrators.put("Person", 121);
        Map<String, Integer> census = KbsCli.censusRowMemo(demonstrators, false);
        // THE POINT: not one id crosses. A single leaked id aims a write at someone else's row.
        check("the census gets a DIFFERENT map", census != demonstrators);
        check("holding no rows at all", census.isEmpty());
        check("no Document id crosses", !census.containsKey("Document"));
        check("no Person id crosses", !census.containsKey("Person"));

        System.out.println();
        System.out.println("What it must not break");
        check("the demonstrator's own memo is left intact",
            demonstrators.get("Document") == 574 && demonstrators.size() == 2);
        // The census fills its memo as it goes; that must not write back into the demonstrator's.
        census.put("Document", 998);
        check("filling the census memo does not touch the demonstrator's",
            demonstrators.get("Document") == 574);
        check("an empty self-test memo delegates to an empty one too",
            KbsCli.censusRowMemo(new LinkedHashMap<>(), false).isEmpty());

        System.out.println();
        System.out.println("CensusRowMemoCheck: " + pass + " passed, " + fail + " failed");
        if (fail > 0)
            System.exit(1);
    }

    private static void check(String what, boolean ok) {
        if (ok) { pass++; System.out.println("  ok   " + what); }
        else    { fail++; System.out.println("  FAIL " + what); }
    }
}
