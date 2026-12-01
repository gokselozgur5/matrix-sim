import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Probe: does every {@code run} row in {@code probes/bench.sh} declare why it is unjudged?
 */
public final class RunCensus {

    static final Pattern NO_VERDICT_DECL =
            Pattern.compile("^\\s*#\\s*NO_VERDICT\\s+([A-Za-z][A-Za-z0-9_]*)\\s*:\\s*\\S");
    private static final Pattern MALFORMED_DECL = Pattern.compile("^\\s*#\\s*NO_VERDICT\\b");
    private static final Pattern SHAPE_RUN = Pattern.compile("^\\s*run\\s+([A-Z][A-Za-z0-9_]*)\\b");

    public static void main(String[] args) throws Exception {
        matrix.Streams.utf8();
        if (args.length > 0 && args[0].startsWith("--")) {
            System.err.println("FATAL unknown flag: " + args[0]);
            System.exit(Probes.Outcome.REFUSED.code());
        }
        Path root = Path.of(args.length > 0 ? args[0] : ".");
        Path bench = root.resolve("probes/bench.sh");
        if (!Files.isReadable(bench)) {
            Probes.leave("VERDICT RUN_ROW_UNDECLARED undeclared=0 phantom=0 malformed=0"
                    + " reader_gap=0 rows_none=1 table_none=1", false);
        }
        int[] r = inspect(bench);
        boolean held = r[7] == 0 && r[8] == 0 && r[9] == 0 && r[10] == 0
                && r[5] == 0 && r[11] == 0 && r[12] == 0;
        Probes.leave("VERDICT " + (held ? "EVERY_RUN_ROW_SAYS_WHY" : "RUN_ROW_UNDECLARED")
                + " undeclared=" + r[7] + " phantom=" + r[8] + " malformed=" + r[9]
                + " reader_gap=" + r[10] + " rows_none=" + r[11] + " table_none=" + r[12], held);
    }

    static int[] inspect(Path bench) throws IOException {
        Set<String> declared = new LinkedHashSet<>();
        int declCount = 0, malformed = 0, shapeRows = 0;
        for (String raw : Files.readAllLines(bench, StandardCharsets.UTF_8)) {
            Matcher d = NO_VERDICT_DECL.matcher(raw);
            if (d.find()) {
                declared.add(d.group(1));
                declCount++;
            } else if (MALFORMED_DECL.matcher(raw).find()) {
                malformed++;
            }
            if (SHAPE_RUN.matcher(raw).find()) {
                shapeRows++;
            }
        }
        List<Probes.BenchRow> table = Probes.benchRows(bench);
        Set<String> runClasses = new LinkedHashSet<>();
        int runRows = 0, judgedRows = 0, judgedUnquoted = 0;
        for (Probes.BenchRow row : table) {
            if ("run".equals(row.verb())) {
                runRows++;
                runClasses.add(row.probe());
            } else if ("judge".equals(row.verb()) || "known".equals(row.verb())) {
                judgedRows++;
                if (!row.judged()) judgedUnquoted++;
            }
        }
        int undeclared = (int) runClasses.stream().filter(c -> !declared.contains(c)).count();
        int phantom = (int) declared.stream().filter(c -> !runClasses.contains(c)).count();
        int readerGap = Math.abs(runRows - shapeRows);
        int rowsNone = (runRows == 0 && judgedRows == 0) ? 1 : 0;
        int tableNone = table.isEmpty() ? 1 : 0;
        System.out.println("RUN_CENSUS run_rows=" + runRows + " run_classes=" + runClasses.size()
                + " declared=" + declCount + " declared_classes=" + declared.size()
                + " judged_rows=" + judgedRows + " judged_unquoted=" + judgedUnquoted
                + " shape_rows=" + shapeRows);
        return new int[]{runRows, runClasses.size(), declCount, declared.size(),
                judgedRows, judgedUnquoted, shapeRows, undeclared, phantom, malformed,
                readerGap, rowsNone, tableNone};
    }
}
