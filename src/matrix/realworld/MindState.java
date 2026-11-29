package matrix.realworld;

import matrix.causal.CausalRecord.Payload;
import matrix.causal.CausalRecord.PerceptRef;
import matrix.causal.CausalRecord.Subject;
import matrix.causal.CausalRecord.MemoryRef;
import matrix.causal.CausalRecord.Channel;
import matrix.causal.CausalRecord.ClaimClass;
import matrix.causal.CausalRecord.ClaimKey;
import matrix.causal.CausalRecord.ClaimPosition;
import matrix.causal.CausalRecord.Fidelity;
import matrix.causal.CausalRecord.Principal;
import matrix.causal.CausalRecord.PrincipalKind;
import matrix.causal.CausalRecord.PresentedClaim;
import matrix.causal.CausalId.Percept;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import matrix.causal.PresentedContext;
import matrix.causal.CausalRecord.Act;
import matrix.causal.CausalRecord.RelationMode;
import matrix.causal.CausalRecord.Speech;

/** The bounded, immutable lived history owned by one persistent Human. */
public record MindState(Subject subject, long revision, List<MemoryTrace> history,
                        Overflow overflow, EpistemicJournal journal, Motivation motivation) {
    public MindState(Subject subject, long revision, List<MemoryTrace> history,
                     Overflow overflow, EpistemicJournal journal) {
        this(subject, revision, history, overflow, journal, Motivation.empty());
    }
    public enum Overflow { NONE, CAPACITY_BLOCKED }
    private static final int EPISTEMIC_POLICY = 1;

    public MindState(Subject subject, long revision, List<MemoryTrace> history) {
        this(subject, revision, history, Overflow.NONE, EpistemicJournal.empty());
    }

    public static final int MAX_HISTORY_V1 = 64;
    private static final int SCHEMA_V5 = 5;

    /** V1 deliberately records an unresolved visible presentation, not a truth verdict. */
    public record InterpretationV1(Channel channel, Payload presentedContent,
                                   Principal perceivedSource,
                                   int uncertaintyBasisPoints,
                                   Fidelity presentedFidelity,
                                   EpistemicStatus status,
                                   PresentedClaim presentedClaim, PresentedContext context) {
        public InterpretationV1(Channel channel, Payload presentedContent, Principal perceivedSource,
                                int uncertaintyBasisPoints, Fidelity presentedFidelity, EpistemicStatus status,
                                PresentedClaim presentedClaim) {
            this(channel, presentedContent, perceivedSource, uncertaintyBasisPoints, presentedFidelity,
                    status, presentedClaim, PresentedContext.NONE);
        }

        public InterpretationV1 {
            Objects.requireNonNull(context, "interpretation context").checkClaim(presentedClaim);
            Objects.requireNonNull(channel, "interpretation channel");
            Objects.requireNonNull(presentedContent, "interpretation content");
            Objects.requireNonNull(perceivedSource, "interpretation perceived source");
            if (uncertaintyBasisPoints < 0 || uncertaintyBasisPoints > 10_000) {
                throw new IllegalArgumentException(
                        "interpretation uncertainty must be within 0..10000 basis points");
            }
            Objects.requireNonNull(presentedFidelity, "interpretation presented fidelity");
            Objects.requireNonNull(status, "interpretation epistemic status");
            Objects.requireNonNull(presentedClaim, "interpretation presented claim");
        }
    }

    /** V1 makes no true, false, believed, deceptive or persuasive classification. */
    public enum EpistemicStatus {
        UNRESOLVED, PREMISE_WITHDRAWN, MEMORY_RECONSOLIDATED, CAPACITY_BLOCKED
    }

    /** A visible occurrence and the unresolved presentation retained from it. */
    public record MemoryTrace(MemoryRef id, PerceptRef basis,
                              InterpretationV1 interpretation, Optional<PresentedClaim> replacementAssertion) {
        public MemoryTrace(MemoryRef id, PerceptRef basis, InterpretationV1 interpretation) {
            this(id, basis, interpretation, Optional.empty());
        }

        public MemoryTrace {
            Objects.requireNonNull(replacementAssertion, "interpreted replacement");
            if (replacementAssertion.isPresent()) {
                PresentedClaim asserted = replacementAssertion.get();
                PresentedClaim received = interpretation.presentedClaim();
                if (received.speech().act() != Act.RECALL_CORRECTION
                        || !received.speech().target().orElseThrow().subject().equals(basis.subject())
                        || received.speech().target().get().id().compareTo(basis.id()) >= 0
                        || !received.speech().replacement().orElseThrow().equals(asserted.position())
                        || !asserted.relatable() || asserted.speech().act() != Act.ASSERT) {
                    throw new IllegalArgumentException("invalid interpreted replacement");
                }
            }
            Objects.requireNonNull(id, "memory identity");
            Objects.requireNonNull(basis, "memory percept basis");
            Objects.requireNonNull(interpretation, "memory interpretation");
        }

        Optional<PresentedClaim> assertion() {
            EpistemicStatus status = interpretation.status();
            if (status == EpistemicStatus.PREMISE_WITHDRAWN || status == EpistemicStatus.MEMORY_RECONSOLIDATED) {
                return Optional.empty();
            }
            return originalAssertion();
        }

        Optional<PresentedClaim> originalAssertion() {
            PresentedClaim received = interpretation.presentedClaim();
            return received.speech().act() == Act.ASSERT && received.relatable()
                    ? Optional.of(received) : replacementAssertion;
        }

        void checkCopy(MemoryTrace carried, boolean rawCause) {
            if (!id.equals(carried.id()) || !basis.equals(carried.basis())
                    || !withStatus(carried.interpretation().status()).interpretation().equals(carried.interpretation())
                    || !rawCause && !replacementAssertion.equals(carried.replacementAssertion())) {
                throw new IllegalArgumentException("conflicting copies of one visible occurrence");
            }
        }

        void checkRetirement(MemoryTrace cause, MemoryTrace retainedCause) {
            var speech = cause.interpretation().presentedClaim().speech();
            EpistemicStatus required = speech.act() == Act.WITHDRAW
                    ? EpistemicStatus.PREMISE_WITHDRAWN : EpistemicStatus.MEMORY_RECONSOLIDATED;
            if (interpretation.status() != required) throw new IllegalArgumentException("retained premise lacks its retirement");
            checkReplacement(this, retainedCause);
        }

        static void checkReplacement(MemoryTrace target, MemoryTrace cause) {
            if (cause == null || cause.interpretation().presentedClaim().speech().act() != Act.RECALL_CORRECTION) return;
            var anchor = target.originalAssertion();
            var replacement = cause.replacementAssertion();
            if (anchor.isEmpty() || replacement.isEmpty()
                    || !target.interpretation().perceivedSource().equals(cause.interpretation().perceivedSource())
                    || anchor.get().claimClass() != replacement.get().claimClass()
                    || !anchor.get().claim().equals(replacement.get().claim()) || anchor.get().relation() != replacement.get().relation()) {
                throw new IllegalArgumentException("replacement disagrees with its cited assertion");
            }
        }

        MemoryTrace withStatus(EpistemicStatus status) {
            InterpretationV1 old = interpretation;
            return new MemoryTrace(id, basis, new InterpretationV1(old.channel(), old.presentedContent(),
                    old.perceivedSource(), old.uncertaintyBasisPoints(), old.presentedFidelity(),
                    status, old.presentedClaim(), old.context()), replacementAssertion);
        }
    }

    public MindState {
        Objects.requireNonNull(subject, "mind subject");
        Objects.requireNonNull(overflow, "mind overflow");
        Objects.requireNonNull(journal, "mind journal");
        for (var episode : journal.checkpoint().active()) {
            if (!episode.current().basis().subject().equals(subject)) throw new IllegalArgumentException("foreign checkpoint");
        }
        if (journal.checkpoint().lastFolded().isPresent()
                && journal.checkpoint().lastFolded().get().revision() > revision) {
            throw new IllegalArgumentException("checkpoint exceeds mind revision");
        }
        for (var event : journal.events()) {
            if (event.id().revision() > revision || !event.episode().current().basis().subject().equals(subject)) {
                throw new IllegalArgumentException("journal outside mind scope");
            }
        }
        if (revision < 0) throw new IllegalArgumentException("mind revision must be nonnegative");
        Objects.requireNonNull(history, "mind history");
        if (history.size() > MAX_HISTORY_V1) {
            throw new IllegalArgumentException("mind history exceeds V1 bound");
        }
        history = List.copyOf(history);
        MemoryRef previous = null;
        Percept previousBasis = null;
        for (MemoryTrace trace : history) {
            Objects.requireNonNull(trace, "mind history trace");
            if (!trace.basis().subject().equals(subject)) {
                throw new IllegalArgumentException("memory basis belongs to another subject");
            }
            if (!trace.id().subject().equals(subject)) {
                throw new IllegalArgumentException("memory identity belongs to another subject");
            }
            if (trace.id().revision() > revision) {
                throw new IllegalArgumentException("memory identity is newer than mind revision");
            }
            if (previous != null && previous.compareTo(trace.id()) >= 0) {
                throw new IllegalArgumentException("memory identities must be unique and ordered");
            }
            if (previousBasis != null && previousBasis.compareTo(trace.basis().id()) > 0) {
                throw new IllegalArgumentException("memory percept bases must not move backward");
            }
            previous = trace.id();
            previousBasis = trace.basis().id();
        }
        Objects.requireNonNull(motivation, "resident motivation");
        EpistemicRevision.checkGenesis(revision, history, overflow, journal, motivation);
        MotivationEvidence.check(subject, revision, history, journal, motivation);
        var retained = validateRetainedActions(history);
        if (!journal.events().isEmpty()) {
            TreeMap<PerceptRef, MemoryTrace> copies = new TreeMap<>(retained);
            for (var episode : journal.checkpoint().active()) checkBases(copies, episode);
            for (var event : journal.events()) checkBases(copies, event.episode());
            for (MemoryTrace copy : copies.values()) {
                if (copy.replacementAssertion().isEmpty()) continue;
                var target = copy.interpretation().presentedClaim().speech().target().orElseThrow();
                var premise = copies.get(target);
                if (premise != null) MemoryTrace.checkReplacement(premise, copy);
            }
            TreeMap<PerceptRef, MemoryTrace> rawCauses = new TreeMap<>();
            for (var event : journal.events()) {
                if (event.revision().isEmpty()) continue;
                var cause = event.revision().get();
                var witness = copies.get(cause.basis());
                MemoryTrace copy = witness != null ? witness : rawCauses.putIfAbsent(cause.basis(), cause);
                if (copy != null) copy.checkCopy(cause, true);
                var target = cause.interpretation().presentedClaim().speech().target().orElseThrow();
                var premise = retained.get(target);
                if (premise != null) premise.checkRetirement(cause, witness);
                else MemoryTrace.checkReplacement(event.episode().anchor(target), witness);
            }
            for (var episode : journal.active()) {
                for (MemoryTrace action : history) {
                    var speech = action.interpretation().presentedClaim().speech();
                    if (speech.target().isEmpty()) continue;
                    var anchor = episode.anchor(speech.target().get());
                    if (anchor != null && action.id().compareTo(anchor.id()) > 0
                            && anchor.interpretation().perceivedSource().equals(action.interpretation().perceivedSource())) {
                        throw new IllegalArgumentException("active premise already retired by retained action");
                    }
                }
            }
        }
    }

    private static TreeMap<PerceptRef, MemoryTrace> validateRetainedActions(List<MemoryTrace> history) {
        TreeMap<PerceptRef, MemoryTrace> retained = new TreeMap<>();
        TreeSet<PerceptRef> retired = new TreeSet<>();
        for (MemoryTrace trace : history) {
            Speech speech = trace.interpretation().presentedClaim().speech();
            if (speech.target().isPresent()) {
                PerceptRef target = speech.target().get();
                MemoryTrace premise = retained.get(target);
                if (premise != null) {
                    if (premise.originalAssertion().isPresent()
                            && premise.interpretation().perceivedSource().equals(trace.interpretation().perceivedSource())
                            && retired.add(target)) {
                        premise.checkRetirement(trace, trace);
                    } else if (trace.replacementAssertion().isPresent()) {
                        throw new IllegalArgumentException("replacement lacks a matching available target");
                    }
                }
            }
            retained.put(trace.basis(), trace);
        }
        for (MemoryTrace trace : history) {
            var status = trace.interpretation().status();
            if ((status == EpistemicStatus.PREMISE_WITHDRAWN || status == EpistemicStatus.MEMORY_RECONSOLIDATED)
                    && !retired.contains(trace.basis())) throw new IllegalArgumentException("retired narrative premise lacks a cause");
        }
        return retained;
    }

    private static void checkBases(TreeMap<PerceptRef, MemoryTrace> copies, EpistemicJournal.Episode episode) {
        for (MemoryTrace carried : List.of(episode.earlier(), episode.current())) {
            MemoryTrace visible = copies.putIfAbsent(carried.basis(), carried);
            if (visible != null) visible.checkCopy(carried, false);
        }
    }

    /** Derive every situated alternative from this sealed resident value. */
    public GoalOptions goalOptions() { return GoalReachability.from(this); }

    /** Birth has identity but no fabricated experience. */
    public static MindState initial(Subject subject) {
        return new MindState(subject, 0, List.of());
    }

    /**
     * Reconstructs exactly one value written by {@link #canonicalBytes()}.
     *
     * <p>This is deliberately a V5 value codec, not a Human or world restore
     * operation. It neither migrates earlier schemas nor accepts fields that
     * a future MindState may add. Every decoded component passes through the
     * same causal-value and MindState constructors as an in-memory value.
     */
    public static MindState fromCanonicalBytes(byte[] canonical) {
        Reader in = new Reader(Objects.requireNonNull(canonical, "canonical mind bytes"));
        int schema = in.readInt("schema");
        if (schema != SCHEMA_V5) {
            throw new IllegalArgumentException("unsupported MindState schema: " + schema);
        }

        Subject subject = new Subject(in.readSymbol("mind subject"));
        long revision = in.readLong("mind revision");
        int count = in.readInt("history count");
        if (count < 0 || count > MAX_HISTORY_V1) {
            throw new IllegalArgumentException("mind history count outside V1 bound: " + count);
        }

        ArrayList<MemoryTrace> history = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            history.add(readTrace(in));
        }
        if (in.readInt("epistemic policy") != EPISTEMIC_POLICY) throw new IllegalArgumentException("unknown epistemic policy");
        Overflow overflow = in.readEnum(Overflow.class, "overflow");
        EpistemicJournal journal = EpistemicCodec.readJournal(in);
        Motivation motivation = MotivationCodec.read(in);
        in.requireEnd();
        return new MindState(subject, revision, history, overflow, journal, motivation);
    }

    /** Exact schema-versioned bytes; each call returns a fresh array. */
    public byte[] canonicalBytes() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeInt(out, SCHEMA_V5);
        writeWord(out, subject.key().value());
        writeLong(out, revision);
        writeInt(out, history.size());
        for (MemoryTrace trace : history) {
            writeTrace(out, trace);
        }
        writeInt(out, EPISTEMIC_POLICY);
        writeWord(out, overflow.name());
        EpistemicCodec.writeJournal(out, journal);
        MotivationCodec.write(out, motivation);
        return out.toByteArray();
    }

    static MemoryTrace readTrace(Reader in) {
        Subject memorySubject = new Subject(in.readSymbol("memory subject"));
        long memoryRevision = in.readLong("memory revision");
        int memorySequence = in.readInt("memory sequence");
        Subject basisSubject = new Subject(in.readSymbol("basis subject"));
        long perceptTick = in.readLong("percept tick");
        int perceptSequence = in.readInt("percept sequence");

        Channel channel = in.readEnum(Channel.class, "channel");
        Payload content = new Payload(in.readPayload("presented content"));
        PrincipalKind principalKind = in.readEnum(PrincipalKind.class,
                "perceived principal kind");
        Principal perceivedSource = new Principal(principalKind,
                in.readSymbol("perceived principal key"));
        int uncertainty = in.readInt("uncertainty basis points");
        Fidelity fidelity = in.readEnum(Fidelity.class, "presented fidelity");
        EpistemicStatus status = in.readEnum(EpistemicStatus.class,
                "epistemic status");
        PresentedClaim claim = readClaim(in);
        Optional<PresentedClaim> replacement = in.readFlag("interpreted replacement")
                ? Optional.of(readClaim(in)) : Optional.empty();

        return new MemoryTrace(
                new MemoryRef(memorySubject, memoryRevision, memorySequence),
                new PerceptRef(basisSubject,
                        new Percept(perceptTick, perceptSequence)),
                new InterpretationV1(channel, content, perceivedSource,
                        uncertainty, fidelity, status, claim, ContextCodec.read(in)), replacement);
    }

    static void writeTrace(ByteArrayOutputStream out, MemoryTrace trace) {
        writeWord(out, trace.id().subject().key().value());
        writeLong(out, trace.id().revision());
        writeInt(out, trace.id().sequence());
        writeWord(out, trace.basis().subject().key().value());
        writeLong(out, trace.basis().id().tick());
        writeInt(out, trace.basis().id().sequence());
        InterpretationV1 interpretation = trace.interpretation();
        writeWord(out, interpretation.channel().name());
        writeWord(out, interpretation.presentedContent().text());
        writeWord(out, interpretation.perceivedSource().kind().name());
        writeWord(out, interpretation.perceivedSource().key().value());
        writeInt(out, interpretation.uncertaintyBasisPoints());
        writeWord(out, interpretation.presentedFidelity().name());
        writeWord(out, interpretation.status().name());
        writeClaim(out, interpretation.presentedClaim());
        writeInt(out, trace.replacementAssertion().isPresent() ? 1 : 0);
        if (trace.replacementAssertion().isPresent()) writeClaim(out, trace.replacementAssertion().get());
        ContextCodec.write(out, interpretation.context());
    }

    private static PresentedClaim readClaim(Reader in) {
        ClaimClass type = in.readEnum(ClaimClass.class, "claim class");
        ClaimKey key = new ClaimKey(in.readSymbol("claim key"));
        ClaimPosition position = new ClaimPosition(in.readSymbol("claim position"));
        RelationMode relation = in.readEnum(RelationMode.class, "relation mode");
        Act act = in.readEnum(Act.class, "speech act");
        Optional<PerceptRef> target = act == Act.ASSERT ? Optional.empty() : Optional.of(
                new PerceptRef(new Subject(in.readSymbol("target subject")),
                        new Percept(in.readLong("target tick"), in.readInt("target sequence"))));
        Optional<ClaimPosition> replacement = act == Act.RECALL_CORRECTION
                ? Optional.of(new ClaimPosition(in.readSymbol("replacement position"))) : Optional.empty();
        return new PresentedClaim(type, key, position, relation, new Speech(act, target, replacement));
    }

    private static void writeClaim(ByteArrayOutputStream out, PresentedClaim claim) {
        writeWord(out, claim.claimClass().name());
        writeWord(out, claim.claim().key().value());
        writeWord(out, claim.position().key().value());
        writeWord(out, claim.relation().name());
        writeWord(out, claim.speech().act().name());
        if (claim.speech().target().isPresent()) {
            PerceptRef target = claim.speech().target().get();
            writeWord(out, target.subject().key().value());
            writeLong(out, target.id().tick());
            writeInt(out, target.id().sequence());
        }
        if (claim.speech().replacement().isPresent()) {
            writeWord(out, claim.speech().replacement().get().key().value());
        }
    }

    static void writeWord(ByteArrayOutputStream out, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeInt(out, bytes.length);
        out.writeBytes(bytes);
    }

    static void writeInt(ByteArrayOutputStream out, int value) {
        out.write(value >>> 24); out.write(value >>> 16); out.write(value >>> 8); out.write(value);
    }

    static void writeLong(ByteArrayOutputStream out, long value) {
        writeInt(out, (int) (value >>> 32)); writeInt(out, (int) value);
    }

    /** A bounded, forward-only reader for the closed V5 frame. */
    static final class Reader {
        private static final int MAX_SYMBOL_BYTES = 64;
        // Payload permits 4,096 UTF-16 units; three UTF-8 bytes per unit is its maximum.
        private static final int MAX_PAYLOAD_BYTES = 3 * 4096;
        private static final int MAX_ENUM_BYTES = 64;

        private final byte[] source;
        private int cursor;

        private Reader(byte[] source) {
            this.source = source;
        }

        String readCommitment() {
            requireRemaining(32, "SHA-256 prefix");
            String hex = java.util.HexFormat.of().formatHex(source, cursor, cursor + 32);
            cursor += 32;
            return hex;
        }

        boolean readFlag(String field) {
            int value = readInt(field);
            if (value != 0 && value != 1) throw new IllegalArgumentException("invalid " + field);
            return value == 1;
        }

        int readInt(String field) {
            requireRemaining(Integer.BYTES, field);
            int value = (Byte.toUnsignedInt(source[cursor]) << 24)
                    | (Byte.toUnsignedInt(source[cursor + 1]) << 16)
                    | (Byte.toUnsignedInt(source[cursor + 2]) << 8)
                    | Byte.toUnsignedInt(source[cursor + 3]);
            cursor += Integer.BYTES;
            return value;
        }

        long readLong(String field) {
            long high = Integer.toUnsignedLong(readInt(field));
            long low = Integer.toUnsignedLong(readInt(field));
            return (high << 32) | low;
        }

        String readSymbol(String field) {
            return readWord(MAX_SYMBOL_BYTES, field);
        }

        private String readPayload(String field) {
            return readWord(MAX_PAYLOAD_BYTES, field);
        }

        <E extends Enum<E>> E readEnum(Class<E> type, String field) {
            String name = readWord(MAX_ENUM_BYTES, field);
            try {
                return Enum.valueOf(type, name);
            } catch (IllegalArgumentException unknown) {
                throw new IllegalArgumentException("unknown " + field + ": " + name, unknown);
            }
        }

        private String readWord(int maximum, String field) {
            int length = readInt(field + " length");
            if (length < 0 || length > maximum) {
                throw new IllegalArgumentException(field + " byte length outside bound: " + length);
            }
            requireRemaining(length, field);
            try {
                String value = StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(source, cursor, length))
                        .toString();
                cursor += length;
                return value;
            } catch (CharacterCodingException malformed) {
                throw new IllegalArgumentException(field + " is not strict UTF-8", malformed);
            }
        }

        private void requireRemaining(int needed, String field) {
            if (needed < 0 || needed > source.length - cursor) {
                throw new IllegalArgumentException("truncated " + field);
            }
        }

        private void requireEnd() {
            if (cursor != source.length) {
                throw new IllegalArgumentException(
                        "trailing bytes after MindState V4: " + (source.length - cursor));
            }
        }
    }
}
