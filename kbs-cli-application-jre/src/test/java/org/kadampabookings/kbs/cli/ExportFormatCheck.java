package org.kadampabookings.kbs.cli;

import dev.webfx.stack.db.query.QueryResultBuilder;
import dev.webfx.stack.db.query.cli.DqlResult;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

/**
 * That {@code --format csv} prints the rows and NOTHING else.
 *
 * <h3>The property worth protecting</h3>
 *
 * <p>The whole point of the format is {@code kbs query … --format csv > centres.csv}. Every other line
 * this tool is fond of printing — the row count, the note about DQL prepending ids, the warning that a
 * row count is not a count — would land in that file, and a spreadsheet would read each of them as a
 * row. They are all useful on a screen and all wrong in a file, so this fixes the output exactly: header
 * line, data lines, nothing more.
 *
 * <p>It is checked by capturing stdout around the real method rather than by reading the code, because
 * the way this breaks is somebody adding a helpful line somewhere upstream.
 *
 * @author Claude Code
 */
public final class ExportFormatCheck {

    private static int pass, fail;

    public static void main(String[] args) throws Exception {
        QueryResultBuilder builder = QueryResultBuilder.create(2, new String[]{"id", "name"});
        builder.setValue(0, 0, 1);
        builder.setValue(0, 1, "Centre, Cheltenham");
        builder.setValue(1, 0, 2);
        builder.setValue(1, 1, "Centre Osaka");
        DqlResult result = new DqlResult(builder.build());

        Method printResult = KbsCli.class.getDeclaredMethod("printResult", DqlResult.class, String.class,
            boolean.class, boolean.class, int.class, String.class);
        printResult.setAccessible(true);

        String csv = capture(() -> printResult.invoke(null, result, "select name from Organization",
            false, true, 0, "csv"));
        System.out.println("csv output was:");
        System.out.println(csv.replace("\n", "\\n\n"));

        check("the header line is first", csv.startsWith("name\n"));
        check("a value holding a comma is quoted", csv.contains("\"Centre, Cheltenham\""));
        // Four parts, not three: every line is terminated, so the split leaves a trailing empty one.
        check("exactly a header and two rows, each terminated", csv.split("\n", -1).length == 4);
        check("no row count reached the file", !csv.contains("row"));
        check("no note about ids reached the file", !csv.toLowerCase().contains("id column"));
        check("nothing is parenthesised, which every note here is", !csv.contains("("));

        String tsv = capture(() -> printResult.invoke(null, result, "select name from Organization",
            false, true, 0, "tsv"));
        check("tsv does not quote a comma", tsv.contains("Centre, Cheltenham") && !tsv.contains("\""));

        String grid = capture(() -> printResult.invoke(null, result, "select name from Organization",
            false, true, 0, "grid"));
        check("the grid still says how many rows there were", grid.contains("row"));
        check("and the grid is what changes, not the export", !grid.equals(csv));

        System.out.println();
        System.out.println("ExportFormatCheck: " + pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    private interface Body {
        void run() throws Exception;
    }

    /** Runs it with stdout redirected, and gives back what it printed. */
    private static String capture(Body body) throws Exception {
        PrintStream real = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
        try {
            body.run();
        } finally {
            System.setOut(real);
        }
        return captured.toString(StandardCharsets.UTF_8);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (ok) pass++; else fail++;
    }
}
