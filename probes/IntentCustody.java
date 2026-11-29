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

    private static final List<String> POLICY = List.of("causal/IntentPurpose", "causal/IntentPacket",
            "causal/IntentPacketCodec", "realworld/Departure", "realworld/DepartureEvidence", "realworld/DeparturePacket",
            "realworld/IssuedIntent", "realworld/IntentPhase");

    private static Set<String> sourceFacts(String original, String replacement) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var files = new ArrayList<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, null)) {
            for (String name : POLICY) {
                Path path = Path.of("src/matrix", name + ".java");
                String source = Files.readString(path);
                if (original != null && name.equals("realworld/IssuedIntent")) {
                    if (source.indexOf(original) < 0 || source.indexOf(original) != source.lastIndexOf(original))
                        throw new AssertionError("mutant anchor");
                    source = source.replace(original, replacement);
                }
                String content = source;
                files.add(new SimpleJavaFileObject(path.toUri(), JavaFileObject.Kind.SOURCE) {
                    public CharSequence getCharContent(boolean ignoreEncodingErrors) { return content; }
                });
            }
            String runtime = Path.of(IssuedIntent.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
            var task = (com.sun.source.util.JavacTask) compiler.getTask(null, manager, diagnostics,
                    List.of("--release", "17", "-proc:none", "-sourcepath", "", "-classpath", runtime), null, files);
            var units = new ArrayList<com.sun.source.tree.CompilationUnitTree>();
            task.parse().forEach(units::add);
            task.analyze();
            if (diagnostics.getDiagnostics().stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR))
                throw new AssertionError("uncompiled custody witness " + diagnostics.getDiagnostics());
            var facts = new TreeSet<String>();
            var trees = com.sun.source.util.Trees.instance(task);
            for (var unit : units) new com.sun.source.util.TreePathScanner<Void, Void>() {
                public Void visitNewClass(com.sun.source.tree.NewClassTree node, Void unused) {
                    var constructor = trees.getElement(getCurrentPath());
                    if (constructor.getEnclosingElement().toString().equals("matrix.realworld.IssuedIntent")) {
                        var enclosing = getCurrentPath();
                        while (!(enclosing.getLeaf() instanceof com.sun.source.tree.MethodTree)) enclosing = enclosing.getParentPath();
                        facts.add("issuer:" + trees.getElement(enclosing));
                    }
                    return super.visitNewClass(node, unused);
                }
            }.scan(unit, null);
            return facts;
        }
    }

    private static void privateDoors() {
        for (var type : List.of(IssuedIntent.class, IssuedIntent.Step.class, matrix.realworld.IntentPhase.class)) {
            check(Arrays.stream(type.getDeclaredConstructors())
                    .allMatch(c -> java.lang.reflect.Modifier.isPrivate(c.getModifiers())), "private " + type);
        }
        var publicMethods = Arrays.stream(IssuedIntent.class.getDeclaredMethods())
                .filter(m -> java.lang.reflect.Modifier.isPublic(m.getModifiers()))
                .map(java.lang.reflect.Method::toGenericString).sorted().toList();
        check(publicMethods.equals(List.of(
                "public byte[] matrix.realworld.IssuedIntent.canonicalBytes()",
                "public matrix.causal.IntentPacket matrix.realworld.IssuedIntent.packet()",
                "public static matrix.realworld.IssuedIntent matrix.realworld.IssuedIntent.restoreIssued(byte[],matrix.realworld.MindState,matrix.causal.PerceptInputs$MindInput)",
                "public static matrix.realworld.IssuedIntent$Step matrix.realworld.IssuedIntent.step(matrix.realworld.MindState,matrix.causal.PerceptInputs$MindInput)")),
                "issuance API roster");
    }

    public static void main(String[] args) throws Exception {
        matrix.Streams.utf8();
        if (args.length != 0) {
            System.err.println("FATAL unknown argument: " + args[0]);
            System.exit(Probes.Outcome.REFUSED.code());
        }
        privateDoors();
        var permitted = Set.of("issuer:step(matrix.realworld.MindState,matrix.causal.PerceptInputs.MindInput)");
        check(sourceFacts(null, null).equals(permitted), "only the actual decision constructs an issued value");
        check(!sourceFacts("public IntentPacket packet()", "static IssuedIntent bypass(IntentPacket p) { return new IssuedIntent(p); } public IntentPacket packet()")
                .equals(permitted), "compiled same-package raw constructor bypass");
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
