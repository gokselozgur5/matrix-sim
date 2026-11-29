package matrix.realworld;

import java.util.Objects;
import java.util.Optional;
import java.util.List;
import java.util.TreeMap;
import java.util.ArrayDeque;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import matrix.causal.CausalRecord.PerceptRef;
import matrix.causal.CausalRecord.ClaimKey;
import matrix.causal.CausalRecord.ClaimPosition;
import matrix.causal.CausalRecord.RelationMode;
import matrix.realworld.MindState.MemoryTrace;

/** The bounded account of binary tensions and the revisions that closed them. */
public record EpistemicJournal(Checkpoint checkpoint, List<Event> events) {
    public EpistemicJournal {
        Objects.requireNonNull(checkpoint, "epistemic checkpoint");
        events = List.copyOf(events);
        if (events.size() > MAX_EVENTS || checkpoint.lastFolded().isPresent() && events.size() != MAX_EVENTS) {
            throw new IllegalArgumentException("invalid retained event count");
        }
        replay(checkpoint, events, true);
    }

    public static EpistemicJournal empty() {
        return new EpistemicJournal(new Checkpoint(Optional.empty(), EMPTY_PREFIX, List.of()), List.of());
    }

    EpistemicJournal append(List<Event> appended) {
        if (appended.isEmpty()) return this;
        ArrayDeque<Event> retained = new ArrayDeque<>(events);
        Checkpoint folded = checkpoint;
        for (Event event : appended) {
            if (retained.size() == MAX_EVENTS) {
                Event oldest = retained.removeFirst();
                TreeMap<Relation, Episode> prefix = replay(folded, List.of(oldest), false);
                folded = new Checkpoint(Optional.of(oldest.id()), commitPrefix(folded.commitment(), oldest),
                        List.copyOf(prefix.values()));
            }
            retained.addLast(event);
        }
        return new EpistemicJournal(folded, List.copyOf(retained));
    }

    private static String commitPrefix(String commitment, Event event) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update("matrix-sim/epistemic-prefix/1/fold".getBytes(StandardCharsets.US_ASCII));
            digest.update(HexFormat.of().parseHex(commitment));
            ByteArrayOutputStream frame = new ByteArrayOutputStream();
            EpistemicCodec.writeEvent(frame, event);
            return HexFormat.of().formatHex(digest.digest(frame.toByteArray()));
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 unavailable", missing);
        }
    }

    public List<Episode> active() {
        return List.copyOf(replay(checkpoint, events, true).values());
    }

    private static TreeMap<Relation, Episode> replay(Checkpoint checkpoint, List<Event> events, boolean completeTail) {
        java.util.TreeSet<PerceptRef> retired = new java.util.TreeSet<>();
        TreeMap<Relation, Episode> active = new TreeMap<>();
        for (Episode episode : checkpoint.active()) active.put(episode.relation(), episode);
        EventId previous = checkpoint.lastFolded().orElse(null);
        Event last = null;
        for (Event event : events) {
            EventId id = event.id();
            if (previous != null && previous.compareTo(id) >= 0
                    || id.sequence() != (previous != null && previous.revision() == id.revision()
                    ? Math.addExact(previous.sequence(), 1) : 0)) {
                throw new IllegalArgumentException("out-of-order or missing epistemic event");
            }
            if (last != null) {
                var before = last.revision().orElse(last.episode().current()).id();
                var now = event.revision().orElse(event.episode().current()).id();
                int byReceipt = before.compareTo(now);
                if (byReceipt > 0 || byReceipt == 0 && (last.revision().isEmpty() && event.revision().isPresent()
                        || last.revision().isPresent() == event.revision().isPresent()
                        && last.episode().relation().compareTo(event.episode().relation()) >= 0)) {
                    throw new IllegalArgumentException("noncanonical receipt event order");
                }
            }
            if (last != null && last.revision().isPresent() && !last.revision().equals(event.revision())) {
                requireAllClosed(active, last);
            }
            if (event.revision().isPresent()) {
                retired.add(event.revision().get().interpretation().presentedClaim().speech().target().orElseThrow());
            } else if (retired.contains(event.episode().earlier().basis()) || retired.contains(event.episode().current().basis())) {
                throw new IllegalArgumentException("OPEN cites a retired premise");
            }
            apply(active, event);
            previous = id;
            last = event;
        }
        if (completeTail && last != null && last.revision().isPresent()) requireAllClosed(active, last);
        return active;
    }

    private static void requireAllClosed(TreeMap<Relation, Episode> active, Event close) {
        PerceptRef target = close.revision().orElseThrow().interpretation().presentedClaim().speech().target().orElseThrow();
        for (Episode episode : active.values()) {
            if (episode.anchor(target) != null) throw new IllegalArgumentException("revision omitted a sibling CLOSE");
        }
    }

    public static final int MAX_ACTIVE = 32;
    public static final int MAX_EVENTS = 128;

    public record EventId(long revision, int sequence) implements Comparable<EventId> {
        public EventId {
            if (revision <= 0 || sequence < 0) throw new IllegalArgumentException("invalid event identity");
        }

        @Override public int compareTo(EventId other) {
            int byRevision = Long.compare(revision, other.revision);
            return byRevision == 0 ? Integer.compare(sequence, other.sequence) : byRevision;
        }
    }

    public record Relation(ClaimKey claim, ClaimPosition low, ClaimPosition high)
            implements Comparable<Relation> {
        public Relation {
            Objects.requireNonNull(claim, "relation claim");
            if (low.compareTo(high) >= 0) throw new IllegalArgumentException("unordered alternatives");
        }

        static Relation between(MemoryTrace earlier, MemoryTrace current) {
            var earlierAssertion = earlier.assertion();
            var currentAssertion = current.assertion();
            if (earlierAssertion.isEmpty() || currentAssertion.isEmpty()) throw new IllegalArgumentException("missing opening assertion");
            var left = earlierAssertion.get();
            var right = currentAssertion.get();
            if (!left.claim().equals(right.claim()) || left.relation() != RelationMode.EXCLUSIVE_ALTERNATIVES
                    || right.relation() != RelationMode.EXCLUSIVE_ALTERNATIVES) {
                throw new IllegalArgumentException("unrelated presentations");
            }
            return left.position().compareTo(right.position()) < 0
                    ? new Relation(left.claim(), left.position(), right.position())
                    : new Relation(left.claim(), right.position(), left.position());
        }

        @Override public int compareTo(Relation other) {
            int order = claim.compareTo(other.claim);
            if (order == 0) order = low.compareTo(other.low);
            return order == 0 ? high.compareTo(other.high) : order;
        }
    }

    public record Episode(EventId opened, MemoryTrace earlier, MemoryTrace current) {
        public Episode {
            Relation.between(earlier, current);
            if (!earlier.basis().subject().equals(current.basis().subject())
                    || !earlier.id().subject().equals(earlier.basis().subject())
                    || !current.id().subject().equals(current.basis().subject())
                    || earlier.id().compareTo(current.id()) >= 0
                    || earlier.basis().compareTo(current.basis()) >= 0
                    || opened.revision() != current.id().revision()) {
                throw new IllegalArgumentException("invalid opening lineage");
            }
        }

        public Relation relation() { return Relation.between(earlier, current); }

        MemoryTrace anchor(PerceptRef target) {
            if (earlier.basis().equals(target)) return earlier;
            return current.basis().equals(target) ? current : null;
        }
    }

    public enum Disposition { OPEN, PROVISIONALLY_SETTLED }

    /** An OPEN carries both bases. Its paired CLOSE adds the exact received revision. */
    public record Event(EventId id, Episode episode, Optional<MemoryTrace> revision) {
        public Event {
            Objects.requireNonNull(revision, "revision basis");
            if (revision.isEmpty()) {
                if (!id.equals(episode.opened())) throw new IllegalArgumentException("OPEN identity mismatch");
            } else {
                MemoryTrace cause = revision.get();
                var speech = cause.interpretation().presentedClaim().speech();
                if (speech.target().isEmpty()) throw new IllegalArgumentException("uncited revision");
                var target = speech.target().get();
                MemoryTrace anchor = episode.anchor(target);
                if (anchor == null || id.compareTo(episode.opened()) <= 0
                        || cause.id().revision() != id.revision()
                        || !cause.id().subject().equals(target.subject()) || !cause.basis().subject().equals(target.subject())
                        || cause.basis().compareTo(episode.current().basis()) <= 0
                        || !cause.interpretation().perceivedSource().equals(anchor.interpretation().perceivedSource())) {
                    throw new IllegalArgumentException("revision cannot settle this episode");
                }
            }
        }

        public Disposition disposition() { return revision.isPresent() ? Disposition.PROVISIONALLY_SETTLED : Disposition.OPEN; }
    }

    /** The empty prefix and folded events have separate SHA-256 domains. */
    static final String EMPTY_PREFIX = "f8687d8dc368ba30d52fb285369b56b9b81460255d400f1c454a6b9498a0f6d7";

    public record Checkpoint(Optional<EventId> lastFolded, String commitment, List<Episode> active) {
        public Checkpoint {
            Objects.requireNonNull(lastFolded, "last folded event");
            if (commitment.length() != 64) throw new IllegalArgumentException("invalid prefix length");
            for (int i = 0; i < commitment.length(); i++) {
                char c = commitment.charAt(i);
                if ((c < '0' || c > '9') && (c < 'a' || c > 'f')) {
                    throw new IllegalArgumentException("invalid prefix commitment");
                }
            }
            active = List.copyOf(active);
            if (active.size() > MAX_ACTIVE || (lastFolded.isEmpty()
                    && (!active.isEmpty() || !EMPTY_PREFIX.equals(commitment)))) {
                throw new IllegalArgumentException("invalid checkpoint");
            }
            Relation last = null;
            for (Episode episode : active) {
                Relation key = episode.relation();
                if (last != null && last.compareTo(key) >= 0
                        || episode.opened().compareTo(lastFolded.orElseThrow()) > 0) {
                    throw new IllegalArgumentException("unordered or future checkpoint episode");
                }
                for (Episode prior : active) {
                    if (prior != episode && prior.opened().equals(episode.opened())) {
                        throw new IllegalArgumentException("reused checkpoint identity");
                    }
                }
                last = key;
            }
        }
    }

    static void apply(TreeMap<Relation, Episode> active, Event event) {
        Relation key = event.episode().relation();
        if (event.revision().isPresent()) {
            if (!event.episode().equals(active.remove(key))) throw new IllegalArgumentException("CLOSE without its OPEN");
        } else if (active.size() >= MAX_ACTIVE || active.putIfAbsent(key, event.episode()) != null) {
            throw new IllegalArgumentException("duplicate or overflowing OPEN");
        }
    }

}
