import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import matrix.realworld.IssuedIntent;

/** External callers exercise the actual compiler boundary between transport data and issued proposals. */
public final class IntentCustody {
    private static int cases;

    private static void check(boolean ok, String reason) {
        cases++;
        if (!ok) throw new AssertionError(reason);
    }

    private static void caller(String body, boolean accepted) throws Exception {
        Path directory = Files.createTempDirectory("intent-caller-");
        Path source = directory.resolve("Caller.java");
        Files.writeString(source, "import matrix.realworld.*; import matrix.causal.*; import java.util.*; "
                + "class Caller { static Object call(MindState m, matrix.causal.PerceptInputs.MindInput i, IntentPacket p,"
                + " CausalRecord.IntentTerms t, GoalOptions.Goal g, CausalRecord raw) { " + body + " } }");
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, null)) {
            String runtime = Path.of(IssuedIntent.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
            var task = compiler.getTask(null, manager, diagnostics, List.of("--release", "17", "-proc:none",
                    "-classpath", runtime, "-sourcepath", "", "-d", directory.toString()), null,
                    manager.getJavaFileObjects(source.toFile()));
            check(task.call() == accepted, body);
        }
    }

    public static void main(String[] args) throws Exception {
        matrix.Streams.utf8();
        if (args.length != 0) {
            System.err.println("FATAL unknown argument: " + args[0]);
            System.exit(Probes.Outcome.REFUSED.code());
        }
        caller("return IssuedIntent.step(m,i).proposal();", true);
        caller("return new IssuedIntent(p);", false);
        caller("return IssuedIntent.step(g,i);", false);
        caller("return IssuedIntent.restoreIssued(t,m,i);", false);
        caller("return IntentPhase.batch(i.tick(),List.of(raw));", false);
        caller("return IntentPhase.batch(i.tick(),List.of(p));", false);
        caller("return new CausalRecord.IntentProposal(null,null,null,null,null,null,null,null);", false);
        Probes.leave("VERDICT INTENT_CUSTODY_HELD cases=" + cases + " cases_none=0", cases > 0);
    }
}
