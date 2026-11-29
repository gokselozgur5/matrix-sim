package matrix.realworld;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import matrix.causal.CausalRecord.RelationMode;
import matrix.realworld.EpistemicJournal.*;
import matrix.realworld.MindState.MemoryTrace;

/** Working state for exactly one ordered input; published together when reduction succeeds. */
final class EpistemicRevision {
    final ArrayList<MemoryTrace> history;
    final ArrayList<Event> events = new ArrayList<>();
    final TreeMap<Relation, Episode> active = new TreeMap<>();
    MindState.Overflow overflow = MindState.Overflow.NONE;

    EpistemicRevision(MindState prior) {
        history = new ArrayList<>(prior.history());
        for (Episode episode : prior.journal().active()) active.put(episode.relation(), episode);
    }

    private MemoryTrace open(MemoryTrace current) {
        var assertion = current.assertion();
        if (assertion.isEmpty() || assertion.get().relation() != RelationMode.EXCLUSIVE_ALTERNATIVES) return current;
        TreeMap<Relation, MemoryTrace> candidates = new TreeMap<>();
        for (MemoryTrace earlier : history) {
            var other = earlier.assertion();
            if (other.isEmpty() || other.get().relation() != RelationMode.EXCLUSIVE_ALTERNATIVES
                    || !other.get().claim().equals(assertion.get().claim())
                    || other.get().position().equals(assertion.get().position())) continue;
            Relation key = Relation.between(earlier, current);
            if (!active.containsKey(key)) candidates.put(key, earlier);
        }
        if (candidates.size() > EpistemicJournal.MAX_ACTIVE - active.size()) {
            overflow = MindState.Overflow.CAPACITY_BLOCKED;
            return current.withStatus(MindState.EpistemicStatus.CAPACITY_BLOCKED);
        }
        for (MemoryTrace earlier : candidates.values()) {
            EventId id = new EventId(current.id().revision(), events.size());
            Episode episode = new Episode(id, earlier, current);
            Event event = new Event(id, episode, Optional.empty());
            EpistemicJournal.apply(active, event);
            events.add(event);
        }
        return current;
    }
}
