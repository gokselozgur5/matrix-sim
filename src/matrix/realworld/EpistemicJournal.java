package matrix.realworld;

import java.util.Objects;
import java.util.Optional;
import matrix.causal.CausalRecord.PerceptRef;
import matrix.causal.CausalRecord.ClaimKey;
import matrix.causal.CausalRecord.ClaimPosition;
import matrix.causal.CausalRecord.RelationMode;
import matrix.realworld.MindState.MemoryTrace;

/** The bounded account of binary tensions and the revisions that closed them. */
public final class EpistemicJournal {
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
            var left = earlier.assertion().orElseThrow(() -> new IllegalArgumentException("missing earlier assertion"));
            var right = current.assertion().orElseThrow(() -> new IllegalArgumentException("missing current assertion"));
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
                var target = speech.target().orElseThrow(() -> new IllegalArgumentException("uncited revision"));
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

    private EpistemicJournal() {}
}
