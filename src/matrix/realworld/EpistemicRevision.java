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
        this(prior.history(), prior.journal().active());
    }

    private EpistemicRevision(List<MemoryTrace> narrative, List<Episode> episodes) {
        history = new ArrayList<>(narrative);
        for (Episode episode : episodes) active.put(episode.relation(), episode);
    }

    /** Only a complete sequence from birth can attest the entire value from narrative bytes. */
    static void checkGenesis(long revision, List<MemoryTrace> history, MindState.Overflow overflow, EpistemicJournal journal, Motivation expected) {
        if (history.isEmpty()) {
            if (!expected.equals(Motivation.empty())) throw new IllegalArgumentException("birth contains acquired motivation");
            return;
        }
        long group = 0;
        int sequence = 0;
        long tick = -1;
        for (MemoryTrace trace : history) {
            if (trace.id().revision() != group) {
                if (trace.id().revision() != group + 1 || trace.basis().id().tick() <= tick) return;
                group = trace.id().revision();
                sequence = 0;
                tick = trace.basis().id().tick();
            }
            if (trace.id().sequence() != sequence || trace.basis().id().sequence() != sequence
                    || trace.basis().id().tick() != tick) return;
            sequence++;
        }
        if (group != revision) return;

        EpistemicJournal replayed = EpistemicJournal.empty();
        MotivationTransition motivation = new MotivationTransition(Motivation.empty());
        EpistemicRevision working = new EpistemicRevision(List.of(), List.of());
        for (MemoryTrace trace : history) {
            if (trace.id().sequence() == 0) {
                replayed = replayed.append(working.events);
                motivation = new MotivationTransition(motivation.finish());
                working.events.clear();
                working.overflow = MindState.Overflow.NONE;
            }
            var raw = trace.withStatus(MindState.EpistemicStatus.UNRESOLVED);
            var occurrence = new MemoryTrace(raw.id(), raw.basis(), raw.interpretation());
            motivation.receive(working.history, occurrence);
            working.receive(occurrence);
        }
        if (!motivation.finish().equals(expected)) throw new IllegalArgumentException("acquisition disagrees with genesis");
        if (!working.history.equals(history) || working.overflow != overflow || !replayed.append(working.events).equals(journal)) {
            throw new IllegalArgumentException("epistemic state disagrees with complete genesis evidence");
        }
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
