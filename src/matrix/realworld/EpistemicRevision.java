package matrix.realworld;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import matrix.causal.CausalRecord.RelationMode;
import matrix.causal.CausalRecord.Act;
import matrix.causal.CausalRecord.PerceptRef;
import matrix.causal.CausalRecord.PresentedClaim;
import matrix.causal.CausalRecord.Speech;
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

    void receive(MemoryTrace current) {
        MemoryTrace interpreted = open(revise(current));
        if (history.size() == MindState.MAX_HISTORY_V1) history.remove(0);
        history.add(interpreted);
    }

    private MemoryTrace revise(MemoryTrace current) {
        Speech speech = current.interpretation().presentedClaim().speech();
        if (speech.act() == Act.ASSERT) return current;
        PerceptRef target = speech.target().orElseThrow();
        MemoryTrace cited = null;
        int index = -1;
        for (int i = 0; i < history.size(); i++) {
            if (history.get(i).basis().equals(target)) {
                cited = history.get(i);
                index = i;
                break;
            }
        }
        if (cited == null) {
            for (Episode episode : active.values()) {
                cited = episode.anchor(target);
                if (cited != null) break;
            }
        }
        if (cited == null || cited.assertion().isEmpty()
                || !cited.interpretation().perceivedSource().equals(current.interpretation().perceivedSource())) return current;

        if (index >= 0) history.set(index, cited.withStatus(speech.act() == Act.WITHDRAW
                ? MindState.EpistemicStatus.PREMISE_WITHDRAWN : MindState.EpistemicStatus.MEMORY_RECONSOLIDATED));
        for (Episode episode : List.copyOf(active.values())) {
            if (episode.anchor(target) == null) continue;
            Event close = new Event(new EventId(current.id().revision(), events.size()), episode, Optional.of(current));
            EpistemicJournal.apply(active, close);
            events.add(close);
        }
        if (speech.act() == Act.WITHDRAW) return current;
        PresentedClaim old = cited.assertion().orElseThrow();
        PresentedClaim replacement = new PresentedClaim(old.claimClass(), old.claim(),
                speech.replacement().orElseThrow(), old.relation(), Speech.assertion());
        return new MemoryTrace(current.id(), current.basis(), current.interpretation(), Optional.of(replacement));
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
