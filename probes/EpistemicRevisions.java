import matrix.causal.CausalId.Percept;
import matrix.causal.CausalRecord.*;
import matrix.causal.PerceptInputs.MindInput;
import matrix.realworld.*;
import java.util.*;
import java.nio.file.Files;
import java.nio.file.Path;

public final class EpistemicRevisions {
    private static final Subject SUBJECT = new Subject("resident");
    private static final Principal SOURCE = new Principal(PrincipalKind.HUMAN, "speaker");
    private static int cases;
    private static int killed;

    private static PresentedClaim say(String key, String position) {
        return new PresentedClaim(ClaimClass.STRUCTURED, new ClaimKey(key), new ClaimPosition(position),
                RelationMode.EXCLUSIVE_ALTERNATIVES, Speech.assertion());
    }

    private static PresentedClaim revise(PerceptRef target, String replacement) {
        var act = replacement == null ? Act.WITHDRAW : Act.RECALL_CORRECTION;
        return new PresentedClaim(ClaimClass.STRUCTURED, new ClaimKey("message"), new ClaimPosition("reported"),
                RelationMode.UNSPECIFIED, new Speech(act, Optional.of(target),
                Optional.ofNullable(replacement).map(ClaimPosition::new)));
    }

    private static MindState deliver(MindState prior, Principal source, PresentedClaim... claims) {
        return deliver(prior, source, new Payload("visible"), claims);
    }

    private static MindState deliver(MindState prior, Principal source, Payload payload, PresentedClaim... claims) {
        long tick = prior.revision() + 1;
        ArrayList<PerceptReceipt> receipts = new ArrayList<>();
        for (PresentedClaim claim : claims) {
            receipts.add(new PerceptReceipt(new Percept(tick, receipts.size()), SUBJECT, Channel.TEXT,
                    payload, claim, source, 333, Fidelity.PARTIAL));
        }
        return MindReducer.reduce(prior, new MindInput(tick, SUBJECT, receipts));
    }

    private static MindState step(MindState prior, PresentedClaim... claims) { return deliver(prior, SOURCE, claims); }
    private static MindState birth() { return MindState.initial(SUBJECT); }
    private static PerceptRef ref(long tick, int seq) { return new PerceptRef(SUBJECT, new Percept(tick, seq)); }
    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        cases++;
    }

    private static MindState noise(MindState state, int count) {
        for (int i = 0; i < count; i++) state = step(state, PresentedClaim.legacyUnclassified());
        return state;
    }

    private static MindState pairs(MindState state, int count) {
        for (int i = 0; i < count; i++) state = step(state, say("pair-" + i, "a"), say("pair-" + i, "b"));
        return state;
    }

    private static void refused(Runnable action, String name) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { cases++; return; }
        throw new AssertionError(name);
    }

    private static MindState cycles(int count) { return cycles(birth(), count); }

    private static MindState cycles(MindState state, int count) {
        for (int i = 0; i < count; i++) {
            state = step(state, say("cycle-" + i, "a"), say("cycle-" + i, "b"));
            state = step(state, revise(ref(state.revision(), 0), null));
        }
        return state;
    }

    private static void boundedBytes() {
        var large = new Payload("\u0800".repeat(4096));
        var state = birth();
        int steady = 0;
        for (int cycle = 0; cycle < 132; cycle++) {
            state = deliver(state, SOURCE, large, say("repeated", "a"), say("repeated", "b"));
            state = deliver(state, SOURCE, large, revise(ref(state.revision(), 0), null));
            if (cycle == 67) steady = state.canonicalBytes().length;
        }
        byte[] bytes = state.canonicalBytes();
        check(bytes.length == steady && bytes.length < 8_000_000
                && Arrays.equals(bytes, MindState.fromCanonicalBytes(bytes).canonicalBytes()), "maximum payload lineage reaches bounded size");
    }

    private static final int EMPTY_MOTIVATION_BYTES = 5 * Integer.BYTES;

    private static void commitment(MindState full, MindState folded) throws Exception {
        var open = step(birth(), say("cycle-0", "a"), say("cycle-0", "b"));
        byte[] frame = open.canonicalBytes();
        int end = frame.length - EMPTY_MOTIVATION_BYTES;
        byte[] firstEvent = Arrays.copyOfRange(frame, end - eventBytes(open.journal().events().get(0)), end);
        var hash = java.security.MessageDigest.getInstance("SHA-256");
        hash.update("matrix-sim/epistemic-prefix/1/fold".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        hash.update(HexFormat.of().parseHex(full.journal().checkpoint().commitment()));
        check(HexFormat.of().formatHex(hash.digest(firstEvent)).equals(folded.journal().checkpoint().commitment()),
                "commitment binds exact oldest event bytes");
    }

    private static int traceBytes(MindState.MemoryTrace trace) {
        return new MindState(SUBJECT, trace.id().revision(), List.of(trace)).canonicalBytes().length
                - birth().canonicalBytes().length;
    }

    private static int eventBytes(EpistemicJournal.Event event) {
        int bytes = 4 + 12 + traceBytes(event.episode().earlier()) + traceBytes(event.episode().current());
        return event.revision().isEmpty() ? bytes : bytes + 12 + traceBytes(event.revision().get());
    }

    private static void retiredBeforeOpen() {
        var first = noise(birth(), 65);
        var a = step(first, say("door", "a"));
        var withdrawn = step(a, revise(ref(a.revision(), 0), null));
        var later = step(withdrawn, say("door", "b"));
        var identity = new EpistemicJournal.EventId(later.revision(), 0);
        var forged = new EpistemicJournal.Episode(identity, a.history().get(63), later.history().get(63));
        var journal = new EpistemicJournal(later.journal().checkpoint(),
                List.of(new EpistemicJournal.Event(identity, forged, Optional.empty())));
        refused(() -> new MindState(SUBJECT, later.revision(), later.history(), later.overflow(), journal),
                "OPEN uses a premise already withdrawn before its opposite arrived");
    }

    private static void genesisEvidence() {
        var ab = step(birth(), say("door", "a"), say("door", "b"));
        refused(() -> new MindState(SUBJECT, ab.revision(), ab.history()), "complete genesis evidence requires its OPEN");
        var raw = step(birth(), revise(ref(0, 0), "a"));
        var trace = raw.history().get(0);
        refused(() -> new MindState(SUBJECT, raw.revision(), List.of(new MindState.MemoryTrace(trace.id(),
                trace.basis(), trace.interpretation(), Optional.of(say("bank", "a"))))), "complete genesis refutes absent target");
    }

    private static void impossibleTarget() {
        for (var target : List.of(ref(1, 0), ref(2, 0), new PerceptRef(new Subject("other"), new Percept(0, 0)))) {
            var raw = step(birth(), revise(target, "c"));
            var trace = raw.history().get(0);
            check(raw.equals(MindState.fromCanonicalBytes(raw.canonicalBytes())), "raw unavailable citation remains narrative");
            refused(() -> new MindState(SUBJECT, raw.revision(), List.of(new MindState.MemoryTrace(trace.id(),
                    trace.basis(), trace.interpretation(), Optional.of(say("bank", "c"))))),
                    "interpreted correction requires a prior same-subject occurrence");
        }
    }

    private static void carriedReplacement() {
        var crowded = step(birth(), say("door", "a"), say("door", "b"), say("door", "c"));
        var settled = noise(step(crowded, revise(ref(1, 0), "b")), 65);
        check(settled.journal().active().size() == 1 && settled.equals(MindState.fromCanonicalBytes(settled.canonicalBytes())),
                "evicted multi-CLOSE correction with no replacement OPEN keeps only raw causes");
        var prior = step(birth(), say("door", "a"), say("door", "b"), say("bank", "b"));
        var corrected = step(prior, revise(ref(1, 0), "c"));
        var state = noise(corrected, 65);
        var events = new ArrayList<>(state.journal().events());
        var opened = events.get(2);
        var original = opened.episode().current();
        var altered = new MindState.MemoryTrace(original.id(), original.basis(), original.interpretation(), Optional.of(say("bank", "c")));
        var bank = new EpistemicJournal.Episode(opened.id(), prior.history().get(2), altered);
        events.set(2, new EpistemicJournal.Event(opened.id(), bank, Optional.empty()));
        refused(() -> new MindState(SUBJECT, state.revision(), state.history(), state.overflow(),
                new EpistemicJournal(state.journal().checkpoint(), events)), "carried correction inherits its carried target claim");
    }

    private static void carriedCopies() {
        var abc = noise(step(birth(), say("door", "a"), say("door", "b"), say("door", "c")), 65);
        var events = new ArrayList<>(abc.journal().events());
        var ac = events.get(1).episode();
        var original = ac.earlier();
        var old = original.interpretation();
        var altered = new MindState.InterpretationV1(old.channel(), old.presentedContent(), Principal.unknown(),
                old.uncertaintyBasisPoints(), old.presentedFidelity(), old.status(), old.presentedClaim());
        var forged = new EpistemicJournal.Episode(ac.opened(), new MindState.MemoryTrace(original.id(), original.basis(), altered), ac.current());
        events.set(1, new EpistemicJournal.Event(ac.opened(), forged, Optional.empty()));
        refused(() -> new MindState(SUBJECT, abc.revision(), abc.history(), abc.overflow(),
                new EpistemicJournal(abc.journal().checkpoint(), events)), "distinct sources on the same carried assertion");
        var withdrawn = step(step(birth(), say("door", "a"), say("door", "b")), revise(ref(1, 0), null));
        refused(() -> new MindState(SUBJECT, withdrawn.revision(), withdrawn.history(), withdrawn.overflow(),
                new EpistemicJournal(withdrawn.journal().checkpoint(), withdrawn.journal().events().subList(0, 1))),
                "retained matching withdrawal with its only CLOSE omitted");
    }

    private static void siblingClosures() {
        var abc = step(birth(), say("door", "a"), say("door", "b"), say("door", "c"));
        var state = noise(step(abc, revise(ref(1, 0), null)), 65);
        var journal = state.journal();
        var events = journal.events();
        refused(() -> new EpistemicJournal(journal.checkpoint(), events.subList(0, 4)), "retired target still active after sibling CLOSE");
        byte[] bytes = state.canonicalBytes();
        int end = bytes.length - EMPTY_MOTIVATION_BYTES;
        int countAt = end - 4;
        for (var event : events) countAt -= eventBytes(event);
        java.nio.ByteBuffer.wrap(bytes).putInt(countAt, 4);
        int removed = eventBytes(events.get(4));
        byte[] forged = Arrays.copyOf(bytes, bytes.length - removed);
        System.arraycopy(bytes, end, forged, end - removed, EMPTY_MOTIVATION_BYTES);
        refused(() -> MindState.fromCanonicalBytes(forged), "decoder refuses omitted sibling even after narrative eviction");
    }

    private static void residentContradictions() {
        var ab = step(birth(), say("door", "a"), say("door", "b"));
        var withdrawn = step(ab, revise(ref(1, 0), null));
        var history = new ArrayList<>(withdrawn.history());
        history.set(0, ab.history().get(0));
        refused(() -> new MindState(SUBJECT, withdrawn.revision(), history, withdrawn.overflow(), withdrawn.journal()),
                "retained CLOSE requires retained target retirement");
        byte[] forged = replaceFirstWord(withdrawn.canonicalBytes(), "PREMISE_WITHDRAWN", "UNRESOLVED");
        refused(() -> MindState.fromCanonicalBytes(forged), "decoder refuses restored retired premise");

        var corrected = step(ab, revise(ref(1, 0), "c"));
        var wrong = new ArrayList<>(corrected.history());
        var correction = wrong.get(2);
        wrong.set(2, new MindState.MemoryTrace(correction.id(), correction.basis(), correction.interpretation(),
                Optional.of(say("bank", "c"))));
        refused(() -> new MindState(SUBJECT, corrected.revision(), wrong, corrected.overflow(), corrected.journal()),
                "correction keeps its cited claim key");
        byte[] bytes = corrected.canonicalBytes();
        int key = nthWord(bytes, "door", 3);
        System.arraycopy("bank".getBytes(java.nio.charset.StandardCharsets.US_ASCII), 0, bytes, key, 4);
        refused(() -> MindState.fromCanonicalBytes(bytes), "decoder refuses altered replacement key");

        var narrative = step(step(birth(), say("door", "a")), revise(ref(1, 0), "c"));
        var unopposed = new ArrayList<>(narrative.history());
        var action = unopposed.get(1);
        unopposed.set(1, new MindState.MemoryTrace(action.id(), action.basis(), action.interpretation(), Optional.of(say("bank", "c"))));
        refused(() -> new MindState(SUBJECT, narrative.revision(), unopposed), "narrative-only corrected claim changed");
        byte[] fabricated = narrative.canonicalBytes();
        System.arraycopy("bank".getBytes(java.nio.charset.StandardCharsets.US_ASCII), 0, fabricated, nthWord(fabricated, "door", 2), 4);
        refused(() -> MindState.fromCanonicalBytes(fabricated), "decoder refuses narrative-only changed correction");
    }

    private static int nthWord(byte[] bytes, String word, int occurrence) {
        byte[] needle = word.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        for (int i = 4; i + needle.length <= bytes.length; i++) {
            if (java.nio.ByteBuffer.wrap(bytes).getInt(i - 4) == needle.length
                    && Arrays.equals(bytes, i, i + needle.length, needle, 0, needle.length) && --occurrence == 0) return i;
        }
        throw new AssertionError("word missing: " + word);
    }

    private static byte[] replaceFirstWord(byte[] bytes, String old, String replacement) {
        int at = nthWord(bytes, old, 1);
        var out = new java.io.ByteArrayOutputStream();
        out.write(bytes, 0, at - 4);
        out.writeBytes(java.nio.ByteBuffer.allocate(4).putInt(replacement.length()).array());
        out.writeBytes(replacement.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        out.write(bytes, at + old.length(), bytes.length - at - old.length());
        return out.toByteArray();
    }

    private static void framesAndOrdering() {
        var empty = birth().canonicalBytes();
        int journalEnd = empty.length - EMPTY_MOTIVATION_BYTES;
        for (int offset : new int[]{journalEnd - 8, journalEnd - 4}) {
            int bound = offset == journalEnd - 8 ? 32 : 128;
            for (int value : new int[]{-1, bound + 1, Integer.MAX_VALUE}) {
                byte[] bad = empty.clone();
                java.nio.ByteBuffer.wrap(bad).putInt(offset, value);
                refused(() -> MindState.fromCanonicalBytes(bad), "hostile count " + value);
            }
        }
        var start = cycles(62);
        var abc = step(start, say("many", "a"), say("many", "b"), say("many", "c"));
        check(abc.journal().events().size() == 127, "three active pairs before journal boundary");
        var changed = step(abc, revise(ref(abc.revision(), 0), "d"));
        var journal = changed.journal();
        var tail = journal.events().subList(124, 128);
        check(journal.events().size() == 128 && journal.checkpoint().lastFolded().get().equals(abc.journal().events().get(2).id())
                && tail.get(0).revision().isPresent() && tail.get(1).revision().isPresent()
                && tail.get(2).revision().isEmpty() && tail.get(3).revision().isEmpty()
                && journal.active().size() == 3, "one correction folds three events while closing before opening");
        var repeated = step(birth(), say("same", "a"), say("same", "b"), revise(ref(1, 0), null), say("same", "a"));
        var events = new ArrayList<>(repeated.journal().events());
        var fresh = events.get(2).episode();
        var reused = new EpistemicJournal.Episode(events.get(0).id(), fresh.earlier(), fresh.current());
        events.set(2, new EpistemicJournal.Event(reused.opened(), reused, Optional.empty()));
        refused(() -> new EpistemicJournal(repeated.journal().checkpoint(), events), "closed identity with fresh, chronological bases");
    }

    private static MindState balancedPrefix(String firstClaim) {
        var state = step(birth(), say(firstClaim, "a"), say(firstClaim, "b"));
        return cycles(step(state, revise(ref(1, 0), null)), 64);
    }

    private static void compact() throws Exception {
        var full = cycles(64);
        var suffix = full.journal().events();
        check(suffix.size() == 128 && full.journal().active().isEmpty(), "128 events before first fold");
        var next = step(full, say("next", "a"), say("next", "b"));
        var journal = next.journal();
        var first = suffix.get(0);
        check(journal.events().size() == 128 && journal.events().get(0).equals(suffix.get(1))
                && journal.checkpoint().lastFolded().get().equals(first.id())
                && journal.checkpoint().active().equals(List.of(first.episode()))
                && !journal.checkpoint().commitment().equals(full.journal().checkpoint().commitment())
                && journal.active().equals(List.of(journal.events().get(127).episode())), "129 folds the oldest OPEN only");
        commitment(full, next);
        var restored = MindState.fromCanonicalBytes(next.canonicalBytes());
        var correction = revise(ref(next.revision(), 0), "b");
        var after = step(next, correction);
        check(next.equals(restored) && Arrays.equals(next.canonicalBytes(), restored.canonicalBytes())
                && Arrays.equals(after.canonicalBytes(), step(restored, correction).canonicalBytes()), "compacted V4 equal next correction");
        check(after.journal().checkpoint().active().isEmpty() && after.journal().active().isEmpty()
                && after.journal().checkpoint().lastFolded().get().equals(suffix.get(1).id()), "130 folds matching CLOSE");
        refused(() -> new EpistemicJournal(full.journal().checkpoint(), suffix.subList(1, 128)), "missing OPEN");
        var omitted = new EpistemicJournal(full.journal().checkpoint(), suffix.subList(2, 128));
        check(omitted.active().equals(full.journal().active()) && !Arrays.equals(full.canonicalBytes(),
                new MindState(SUBJECT, full.revision(), full.history(), full.overflow(), omitted).canonicalBytes()), "balanced omission changes canonical bytes");
        var reused = new ArrayList<>(suffix.subList(0, 2));
        reused.add(first);
        refused(() -> new EpistemicJournal(full.journal().checkpoint(), reused), "closed identity cannot reopen");
        capacity(full);
        var left = balancedPrefix("left");
        var right = balancedPrefix("right");
        check(left.history().equals(right.history()) && left.journal().events().equals(right.journal().events())
                && left.journal().active().equals(right.journal().active())
                && !left.journal().checkpoint().commitment().equals(right.journal().checkpoint().commitment())
                && !Arrays.equals(left.canonicalBytes(), right.canonicalBytes()), "different balanced folded evidence survives in commitment");
    }

    private static void capacity(MindState start) {
        var full = pairs(start, 32);
        var one = step(full, say("new", "a"), say("new", "b"));
        check(one.journal().equals(full.journal()) && one.overflow() == MindState.Overflow.CAPACITY_BLOCKED
                && one.history().get(63).interpretation().status() == MindState.EpistemicStatus.CAPACITY_BLOCKED,
                "32 plus one retains every original episode and records refusal");
        var partial = pairs(start, 30);
        var setup = step(partial, say("door", "a"), say("door", "b"));
        var two = step(setup, say("door", "c"));
        check(two.journal().equals(setup.journal()) && two.overflow() == MindState.Overflow.CAPACITY_BLOCKED,
                "31 plus two refuses the whole new set");
        var with31 = pairs(start, 31);
        long tick = with31.revision() + 1;
        var ab = step(with31, say("door", "a"), say("door", "b"), say("door", "a"));
        var blocked = step(ab, revise(ref(tick, 0), "c"));
        var events = blocked.journal().events();
        var close = events.get(events.size() - 1);
        check(blocked.journal().active().size() == 31 && close.revision().isPresent()
                && close.episode().earlier().basis().equals(ref(tick, 0))
                && blocked.overflow() == MindState.Overflow.CAPACITY_BLOCKED
                && blocked.history().stream().anyMatch(t -> t.basis().equals(ref(tick, 0))
                        && t.interpretation().status() == MindState.EpistemicStatus.MEMORY_RECONSOLIDATED),
                "blocked replacement preserves its CLOSE and exact retirement");
    }

    private static void pressure() {
        var a = step(birth(), say("door", "a"));
        var last = noise(a, 63);
        var open = step(last, say("door", "b"), PresentedClaim.legacyUnclassified());
        check(open.journal().active().size() == 1 && open.journal().active().get(0).earlier().basis().equals(ref(1, 0)),
                "about-to-be-evicted anchor remains available");
        check(step(last, PresentedClaim.legacyUnclassified(), say("door", "b")).journal().active().isEmpty(),
                "prior receipt in the same batch can evict before OPEN");
        var forgotten = noise(open, 65);
        check(forgotten.journal().equals(open.journal()), "carried episode survives entire narrative eviction");
        var withdrawn = step(forgotten, revise(ref(1, 0), null));
        check(withdrawn.journal().active().isEmpty() && withdrawn.history().stream().noneMatch(t -> t.basis().equals(ref(1, 0))),
                "carried withdrawal lands without resurrecting its target");
        check(step(birth(), PresentedClaim.structured("door", "a"), say("door", "b"),
                PresentedClaim.legacyUnclassified()).journal().events().isEmpty(), "opaque difference and legacy stay narrative");
    }

    private static void revisionCases() {
        var state = step(birth(), say("door", "a"), say("door", "b"), say("door", "c"));
        check(state.journal().active().size() == 3, "one claim has three independent pairs");
        var wrong = deliver(state, new Principal(PrincipalKind.HUMAN, "alias"), revise(ref(1, 0), null));
        check(wrong.journal().equals(state.journal()), "different claimed source cannot retire");
        var withdrawn = step(wrong, revise(ref(1, 0), null));
        var events = withdrawn.journal().events();
        check(events.size() == 5 && withdrawn.journal().active().equals(List.of(events.get(2).episode())),
                "exactly two closes preserve b/c");
        for (int i = 0; i < 2; i++) {
            var close = events.get(3 + i);
            check(close.episode().equals(events.get(i).episode())
                    && close.disposition() == EpistemicJournal.Disposition.PROVISIONALLY_SETTLED
                    && close.revision().orElseThrow().basis().equals(ref(3, 0))
                    && close.revision().get().interpretation().presentedClaim().speech().target().get().equals(ref(1, 0)),
                    "ordered accountable close " + i);
        }
        check(withdrawn.history().get(0).interpretation().status() == MindState.EpistemicStatus.PREMISE_WITHDRAWN
                && step(withdrawn, say("door", "b")).journal().equals(withdrawn.journal()), "retirement excludes future opens");
        var ab = step(birth(), say("door", "a"), say("door", "b"));
        var toB = step(ab, revise(ref(1, 0), "b"));
        check(toB.journal().active().isEmpty() && toB.journal().events().size() == 2, "A-to-B closes only");
        var toC = step(ab, revise(ref(1, 0), "c"));
        check(toC.journal().active().size() == 1, "A-to-C opens fresh B/C");
        var bc = toC.journal().active().get(0);
        check(toC.history().get(0).interpretation().status() == MindState.EpistemicStatus.MEMORY_RECONSOLIDATED
                && bc.relation().equals(new EpistemicJournal.Relation(new ClaimKey("door"), new ClaimPosition("b"), new ClaimPosition("c")))
                && bc.current().basis().equals(ref(2, 0)), "A-to-C opens fresh B/C");
        check(step(toC, revise(ref(2, 0), null)).journal().active().isEmpty(), "replacement can itself be retired");
    }

    private static void contract() throws Exception {
        check(PresentedClaims.visibleRevisionContract(), "visible grammar and hidden audit twins");
        var state = step(birth(), say("door", "a"), say("door", "a"), say("door", "b"));
        var only = state.journal().active().get(0);
        check(only.earlier().basis().equals(ref(1, 1)) && only.current().basis().equals(ref(1, 2)), "newest same-input anchor");
        check(step(state, say("door", "a")).journal().equals(state.journal()), "repeat retains original anchors");
        check(step(state) == state, "empty input is the exact prior value");
        revisionCases();
        pressure();
        capacity(birth());
        compact();
        framesAndOrdering();
        residentContradictions();
        siblingClosures();
        carriedCopies();
        carriedReplacement();
        impossibleTarget();
        genesisEvidence();
        retiredBeforeOpen();
        boundedBytes();
    }

    private static void mutant(String source, String old, String replacement, String failure) throws Exception {
        Path original = Path.of("src/matrix/" + source + ".java");
        String production = Files.readString(original);
        if (production.indexOf(old) < 0 || production.indexOf(old) != production.lastIndexOf(old)) {
            throw new AssertionError("ambiguous mutation in " + source + ": " + old);
        }
        Path dir = Files.createTempDirectory("epistemic-mutant-");
        try {
            Path edited = dir.resolve(original.getFileName());
            Files.writeString(edited, production.replace(old, replacement));
            String cp = System.getProperty("java.class.path");
            var compile = new ArrayList<>(List.of("--release", "17", "-encoding", "UTF-8", "-cp", cp,
                    "-d", dir.toString(), edited.toString()));
            if (source.equals("realworld/EpistemicJournal")) {
                // javac inlines the numeric bounds into both consumers.
                compile.add(original.resolveSibling("EpistemicRevision.java").toString());
                compile.add(original.resolveSibling("EpistemicCodec.java").toString());
            }
            int built = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, compile.toArray(String[]::new));
            if (built != 0) throw new AssertionError("mutant did not compile: " + old);
            Process child = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-cp", dir + java.io.File.pathSeparator + cp, "EpistemicRevisions", "--contract")
                    .redirectErrorStream(true).start();
            String output = new String(child.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            if (child.waitFor() == 0 || !output.contains(failure)) {
                throw new AssertionError("mutant escaped " + failure + ": " + output);
            }
            killed++;
            System.out.println("EPISTEMIC_MUTANT_RED " + failure);
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private static void mutations() throws Exception {
        String revision = "realworld/EpistemicRevision";
        mutant(revision, "candidates.put(key, earlier)", "candidates.putIfAbsent(key, earlier)", "newest same-input anchor");
        mutant(revision, "MemoryTrace interpreted = open(revise(current));", "if (history.size() == MindState.MAX_HISTORY_V1) history.remove(0); MemoryTrace interpreted = open(revise(current));",
                "about-to-be-evicted anchor");
        mutant(revision, "if (cited == null) {", "if (cited == null && history.isEmpty()) {", "active premise already retired by retained action");
        mutant(revision, "return new MemoryTrace(current.id(), current.basis(), current.interpretation(), Optional.of(replacement));",
                "return current;", "replacement disagrees with its cited assertion");
        mutant(revision, "if (index >= 0) history.set", "if (index > 0) history.set", "retained premise lacks its retirement");
        mutant(revision, "!cited.interpretation().perceivedSource().equals(current.interpretation().perceivedSource())",
                "false", "revision cannot settle this episode");
        mutant(revision, "events.add(close);", "if (episode.opened().sequence() != 0) events.add(close);", "revision omitted a sibling CLOSE");
        mutant(revision, "if (candidates.size() > EpistemicJournal.MAX_ACTIVE - active.size()) {",
                "if (candidates.size() == 2 && active.size() == 31) candidates.pollLastEntry(); if (candidates.size() > EpistemicJournal.MAX_ACTIVE - active.size()) {",
                "31 plus two refuses the whole new set");
        mutant(revision, "PerceptRef target = speech.target().orElseThrow();",
                "if (active.size() == 32 && speech.act() == Act.RECALL_CORRECTION) return current; PerceptRef target = speech.target().orElseThrow();",
                "retained premise lacks its retirement");
        String journal = "realworld/EpistemicJournal";
        mutant(journal, "int MAX_ACTIVE = 32", "int MAX_ACTIVE = 33", "32 plus one retains");
        mutant(journal, "int MAX_EVENTS = 128", "int MAX_EVENTS = 129", "129 folds the oldest OPEN");
        mutant(journal, "commitPrefix(folded.commitment(), oldest)", "commitPrefix(folded.commitment(), event)", "commitment binds exact oldest event bytes");
        mutant(journal, "digest.digest(frame.toByteArray())", "digest.digest(new byte[0])", "commitment binds exact oldest event bytes");
        mutant(journal, "if (!event.episode().equals(active.remove(key)))", "if (active.remove(key) != null && false)",
                "missing OPEN");
        mutant(journal, "previous != null && previous.compareTo(id) >= 0\n                    || id.sequence() != (previous != null && previous.revision() == id.revision()\n                    ? Math.addExact(previous.sequence(), 1) : 0)",
                "previous != null && id.revision() < previous.revision()", "closed identity with fresh");
        mutant("realworld/MindReducer", "if (input.receipts().isEmpty()) return prior;", "if (input.receipts().isEmpty()) return MindState.initial(prior.subject());", "empty input is the exact prior value");
        mutant("realworld/EpistemicCodec", "for (Event event : journal.events()) writeEvent(out, event);",
                "for (Event event : journal.events()) if (event.revision().isEmpty()) writeEvent(out, event);", "invalid event identity");
        mutant("causal/PerceptReceipts", "visible.presentedClaim(),",
                "new CausalRecord.PresentedClaim(visible.presentedClaim().claimClass(), new CausalRecord.ClaimKey(attempt.actualSource().key()), visible.presentedClaim().position(), visible.presentedClaim().relation(), visible.presentedClaim().speech()),",
                "visible grammar and hidden audit twins");
        mutant("causal/PerceptInputs", "left.presentedClaim().speech().compareTo(right.presentedClaim().speech())",
                "0", "visible grammar and hidden audit twins");
    }

    public static void main(String[] args) throws Exception {
        matrix.Streams.utf8();
        if (args.length != 0 && !(args.length == 1 && args[0].equals("--contract"))) {
            System.err.println("FATAL unknown argument: " + args[0]);
            System.exit(Probes.Outcome.REFUSED.code());
        }
        contract();
        if (args.length == 0) mutations();
        Probes.leave("VERDICT EPISTEMIC_REVISIONS_HELD cases=" + cases + " cases_none=" + (cases == 0 ? 1 : 0) + " mutants=" + killed,
                cases > 0 && (args.length == 1 || killed == 19));
    }
}
