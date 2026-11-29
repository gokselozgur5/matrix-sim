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

    private static final String MIND_CAPABILITIES = """
            matrix.causal.CausalId.Choice#Choice(long,int) | sequence() | tick()
            matrix.causal.CausalId.Intent#Intent(long,int) | sequence() | tick()
            matrix.causal.CausalId.Percept#Percept(long,int) | sequence() | tick()
            matrix.causal.CausalRecord.IntentTerms#IntentTerms(matrix.causal.CausalId.Intent,matrix.causal.CausalId.Choice,matrix.causal.CausalRecord.Subject,matrix.causal.CausalRecord.Symbol,matrix.causal.CausalRecord.Symbol,matrix.causal.CausalRecord.Principal,java.util.List<matrix.causal.CausalRecord.PerceptRef>,java.util.List<matrix.causal.CausalRecord.MemoryRef>)
            matrix.causal.CausalRecord.MemoryRef#MemoryRef(matrix.causal.CausalRecord.Subject,long,int) | compareTo(matrix.causal.CausalRecord.MemoryRef) | revision() | sequence() | subject()
            matrix.causal.CausalRecord.PerceptRef#PerceptRef(matrix.causal.CausalRecord.Subject,matrix.causal.CausalId.Percept) | compareTo(matrix.causal.CausalRecord.PerceptRef) | id() | subject()
            matrix.causal.CausalRecord.Principal#Principal(matrix.causal.CausalRecord.PrincipalKind,matrix.causal.CausalRecord.Symbol) | equals(java.lang.Object) | key() | kind()
            matrix.causal.CausalRecord.PrincipalKind#PLACE
            matrix.causal.CausalRecord.Subject#Subject(matrix.causal.CausalRecord.Symbol) | equals(java.lang.Object) | key()
            matrix.causal.CausalRecord.Symbol#Symbol(java.lang.String) | value()
            matrix.causal.PerceptInputs.MindInput#subject() | tick()
            matrix.realworld.EpistemicJournal#active()
            matrix.realworld.EpistemicJournal.Episode#current() | earlier()
            matrix.realworld.EpistemicJournal.EventId#revision() | sequence()
            matrix.realworld.GoalOptions#goals()
            matrix.realworld.GoalOptions.AnswerRequest#opening()
            matrix.realworld.GoalOptions.CompetingPresence#CompetingPresence(matrix.realworld.GoalOptions.Presence,matrix.realworld.GoalOptions.GoalKey,matrix.realworld.GoalOptions.Presence)
            matrix.realworld.GoalOptions.Goal#basis() | costs() | key() | value()
            matrix.realworld.GoalOptions.GoalKey#equals(java.lang.Object) | need()
            matrix.realworld.GoalOptions.Presence#place() | slot()
            matrix.realworld.GoalOptions.ReservePresence#reserved()
            matrix.realworld.MindReducer#reduce(matrix.realworld.MindState,matrix.causal.PerceptInputs.MindInput)
            matrix.realworld.MindState#canonicalBytes() | goalOptions() | history() | journal() | motivation() | revision() | subject()
            matrix.realworld.MindState.MemoryTrace#basis() | id()
            matrix.realworld.Motivation#clock() | horizon(java.util.Optional<matrix.realworld.MindState.MemoryTrace>) | rows()
            matrix.realworld.Motivation.Row#first() | key() | second()
            """;

    private static final String JDK_CAPABILITIES = """
            Array#length
            java.lang.Byte#toUnsignedInt(byte)
            java.lang.IllegalArgumentException#IllegalArgumentException(java.lang.String) | IllegalArgumentException(java.lang.String,java.lang.Throwable)
            java.lang.IllegalStateException#IllegalStateException(java.lang.String,java.lang.Throwable)
            java.lang.Long#MAX_VALUE
            java.lang.Object#Object() | equals(java.lang.Object)
            java.lang.Record#Record()
            java.lang.String#String(byte[],java.nio.charset.Charset) | getBytes(java.nio.charset.Charset) | matches(java.lang.String)
            java.nio.Buffer#hasRemaining() | position() | remaining()
            java.nio.ByteBuffer#allocate(int) | array() | get() | get(byte[]) | getInt() | getLong() | put(byte) | put(byte[]) | putInt(int) | putLong(long) | wrap(byte[])
            java.nio.charset.StandardCharsets#US_ASCII
            java.security.MessageDigest#digest(byte[]) | getInstance(java.lang.String) | update(byte[])
            java.util.ArrayList#ArrayList(int) | add(E)
            java.util.Arrays#copyOf(byte[],int) | equals(byte[],byte[]) | hashCode(byte[])
            java.util.Collection#stream()
            java.util.HashSet#HashSet() | HashSet(java.util.Collection<? extends E>) | add(E) | size()
            java.util.HexFormat#formatHex(byte[]) | of() | parseHex(java.lang.CharSequence)
            java.util.List#<E>copyOf(java.util.Collection<? extends E>) | <E>of() | <E>of(E,E) | <E>of(E,E,E,E) | contains(java.lang.Object) | get(int) | indexOf(java.lang.Object) | isEmpty() | size()
            java.util.Objects#<T>requireNonNull(T)
            java.util.Optional#<T>empty() | <T>of(T) | <U>map(java.util.function.Function<? super T,? extends U>) | <X>orElseThrow(java.util.function.Supplier<? extends X>) | orElseThrow() | stream()
            java.util.Set#addAll(java.util.Collection<? extends E>)
            java.util.TreeMap#TreeMap() | get(java.lang.Object) | put(K,V) | putIfAbsent(K,V) | values()
            java.util.TreeSet#TreeSet(java.util.Collection<? extends E>) | add(E) | addAll(java.util.Collection<? extends E>)
            java.util.stream.Stream#<R>flatMap(java.util.function.Function<? super T,? extends java.util.stream.Stream<? extends R>>) | <R>map(java.util.function.Function<? super T,? extends R>) | anyMatch(java.util.function.Predicate<? super T>) | filter(java.util.function.Predicate<? super T>) | toList()
            """;

    private static Set<String> roster(String groups) {
        var allowed = new HashSet<String>();
        for (String row : groups.lines().toList()) {
            int separator = row.indexOf('#') + 1;
            String owner = row.substring(0, separator);
            for (String member : row.substring(separator).split(" \\| ")) allowed.add(owner + member);
        }
        return allowed;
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
                private void capability() {
                    var element = trees.getElement(getCurrentPath());
                    if (element == null || !(element.getEnclosingElement() instanceof javax.lang.model.element.TypeElement owner)) return;
                    var kind = element.getKind();
                    if (!(element instanceof javax.lang.model.element.ExecutableElement) && !kind.isField()) return;
                    String name = owner.getQualifiedName().toString();
                    if (element.getSimpleName().contentEquals("this") || element.getSimpleName().contentEquals("super")) return;
                    for (String source : POLICY) {
                        String internal = "matrix." + source.replace('/', '.');
                        if (name.equals(internal) || name.startsWith(internal + ".")) return;
                    }
                    facts.add(name + "#" + element);
                }
                public Void visitIdentifier(com.sun.source.tree.IdentifierTree node, Void u) {
                    capability(); return super.visitIdentifier(node, u);
                }
                public Void visitMemberSelect(com.sun.source.tree.MemberSelectTree node, Void u) {
                    capability(); return super.visitMemberSelect(node, u);
                }
                public Void visitMemberReference(com.sun.source.tree.MemberReferenceTree node, Void u) {
                    capability(); return super.visitMemberReference(node, u);
                }
                public Void visitMethod(com.sun.source.tree.MethodTree node, Void u) {
                    var modifiers = node.getModifiers().getFlags();
                    if (modifiers.contains(javax.lang.model.element.Modifier.NATIVE)
                            || modifiers.contains(javax.lang.model.element.Modifier.SYNCHRONIZED))
                        facts.add("uninspectable-method:" + node.getName());
                    return super.visitMethod(node, u);
                }
                public Void visitAssert(com.sun.source.tree.AssertTree node, Void u) {
                    facts.add("runtime-assertion-mode"); return super.visitAssert(node, u);
                }
                public Void visitSynchronized(com.sun.source.tree.SynchronizedTree node, Void u) {
                    facts.add("shared-monitor"); return super.visitSynchronized(node, u);
                }
                public Void visitVariable(com.sun.source.tree.VariableTree node, Void u) {
                    var element = trees.getElement(getCurrentPath());
                    if (element instanceof javax.lang.model.element.VariableElement field && field.getKind().isField()
                            && field.getModifiers().contains(javax.lang.model.element.Modifier.STATIC)
                            && field.getConstantValue() == null) facts.add("ambient-static:" + field);
                    return super.visitVariable(node, u);
                }
                public Void visitNewClass(com.sun.source.tree.NewClassTree node, Void unused) {
                    capability();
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
                "public boolean matrix.realworld.IssuedIntent.equals(java.lang.Object)",
                "public byte[] matrix.realworld.IssuedIntent.canonicalBytes()",
                "public int matrix.realworld.IssuedIntent.hashCode()",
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
        var baseline = sourceFacts(null, null);
        var jdk = baseline.stream().filter(f -> f.startsWith("java.") || f.startsWith("Array#"))
                .collect(java.util.stream.Collectors.toSet());
        check(jdk.equals(roster(JDK_CAPABILITIES)), "exact JDK departure capabilities");
        var expected = roster(MIND_CAPABILITIES);
        expected.addAll(jdk);
        expected.addAll(permitted);
        check(baseline.equals(expected), "only reviewed visible inputs, value operations and decision constructors");
        check(!sourceFacts("public IntentPacket packet()", "static IssuedIntent bypass(IntentPacket p) { return new IssuedIntent(p); } public IntentPacket packet()")
                .equals(baseline), "compiled same-package raw constructor bypass");
        String anchor = "MindState post = MindReducer.reduce(prior, input);";
        for (String added : List.of("System.nanoTime();", "((matrix.core.World)null).tick();",
                "IssuedIntent.class.getDeclaredConstructors();",
                "java.lang.Class.forName(\"matrix.core.World\");")) {
            String statement = added.contains("forName") ? "try { " + added
                    + " } catch (ClassNotFoundException ignored) {} " : added;
            check(!sourceFacts(anchor, statement + anchor).equals(baseline), "compiled changed capability " + added);
        }
        caller("return IssuedIntent.step(m,i).proposal();", true);
        caller("return new IssuedIntent(p);", false);
        caller("return IssuedIntent.step(g,i);", false);
        caller("return IssuedIntent.restoreIssued(t,m,i);", false);
        caller("return IntentPhase.batch(i.tick(),List.of(raw));", false);
        caller("return IntentPhase.batch(i.tick(),List.of(p));", false);
        caller("return new CausalRecord.IntentProposal(null,null,null,null,null,null,null,null);", false);
        Probes.leave("VERDICT INTENT_CUSTODY_HELD cases=" + cases + " cases_none=" + (cases == 0 ? 1 : 0), cases > 0);
    }
}
