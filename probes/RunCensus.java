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
        Set<String> declared = new LinkedHashSet<>();
        for (String raw : Files.readAllLines(bench, StandardCharsets.UTF_8)) {
            Matcher d = NO_VERDICT_DECL.matcher(raw);
            if (d.find()) {
                declared.add(d.group(1));
            }
        }
        List<Probes.BenchRow> table = Probes.benchRows(bench);
        Set<String> runClasses = new LinkedHashSet<>();
        for (Probes.BenchRow row : table) {
            if ("run".equals(row.verb())) {
                runClasses.add(row.probe());
            }
        }
        long undeclared = runClasses.stream().filter(c -> !declared.contains(c)).count();
        boolean held = undeclared == 0 && !table.isEmpty();
        Probes.leave("VERDICT " + (held ? "EVERY_RUN_ROW_SAYS_WHY" : "RUN_ROW_UNDECLARED")
                + " undeclared=" + undeclared + " table_none=" + (table.isEmpty() ? 1 : 0), held);
    }
}
