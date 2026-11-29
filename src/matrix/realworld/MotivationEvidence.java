package matrix.realworld;

import java.util.List;
import java.util.TreeMap;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext;
import matrix.realworld.MindState.MemoryTrace;
import static matrix.realworld.Motivation.*;

/** Cross-check surviving copies even when the original narrative has been evicted. */
final class MotivationEvidence {
    private final TreeMap<PerceptRef, MemoryTrace> percepts = new TreeMap<>();
    private final TreeMap<MemoryRef, PerceptRef> memories = new TreeMap<>();

    private void remember(MemoryTrace trace) {
        MemoryTrace previous = percepts.putIfAbsent(trace.basis(), trace);
        if (previous != null) previous.checkCopy(trace, true);
        PerceptRef basis = memories.putIfAbsent(trace.id(), trace.basis());
        if (basis != null && !basis.equals(trace.basis())) throw new IllegalArgumentException("conflicting memory identity");
    }

    private void episode(EpistemicJournal.Episode episode) {
        remember(episode.earlier());
        remember(episode.current());
    }

    static void check(Subject subject, long revision, List<MemoryTrace> narrative,
                      EpistemicJournal journal, Motivation motivation) {
        var evidence = new MotivationEvidence();
        for (MemoryTrace trace : narrative) evidence.remember(trace);
        for (var episode : journal.checkpoint().active()) evidence.episode(episode);
        for (var event : journal.events()) {
            evidence.episode(event.episode());
            event.revision().ifPresent(evidence::remember);
        }
        motivation.clock().ifPresent(evidence::remember);
        for (var row : motivation.rows()) {
            for (MemoryTrace basis : List.of(row.first(), row.second())) {
                evidence.remember(basis);
            }
        }
        for (MemoryTrace trace : evidence.percepts.values()) {
            if (!trace.id().subject().equals(subject) || !trace.basis().subject().equals(subject)
                    || trace.id().revision() > revision) throw new IllegalArgumentException("evidence outside mind");
        }
    }

    private MotivationEvidence() {}
}
