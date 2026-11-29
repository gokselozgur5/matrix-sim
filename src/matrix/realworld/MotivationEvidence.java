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
            if (event.revision().isPresent()) evidence.remember(event.revision().get());
        }
        if (motivation.clock().isPresent()) evidence.remember(motivation.clock().get());
        long horizon = horizon(motivation.clock());
        for (var row : motivation.rows()) {
            if (context(row.first()) instanceof PresentedContext.Notice notice && notice.slot() < horizon)
                throw new IllegalArgumentException("expired acquired appointment");
            for (MemoryTrace basis : List.of(row.first(), row.second())) {
                evidence.remember(basis);
                for (MemoryTrace later : narrative) {
                    if (later.basis().equals(basis.basis()) && !original(later))
                        throw new IllegalArgumentException("retired acquisition basis");
                    var target = later.interpretation().presentedClaim().speech().target();
                    if (later.id().compareTo(basis.id()) > 0 && target.isPresent()
                            && MotivationTransition.targets(basis, target.get(), later.interpretation().perceivedSource()))
                        throw new IllegalArgumentException("acquired basis has a visible retirement");
                }
            }
        }
        for (MemoryTrace trace : evidence.percepts.values()) {
            if (!trace.id().subject().equals(subject) || !trace.basis().subject().equals(subject)
                    || trace.id().revision() > revision) throw new IllegalArgumentException("evidence outside mind");
            if (context(trace) instanceof PresentedContext.Clock sample && firstPerson(trace)
                    && (sample.reading() > horizon || sample.reading() == horizon
                    && trace.id().compareTo(motivation.clock().orElseThrow().id()) < 0))
                throw new IllegalArgumentException("perceived clock disagrees with surviving observations");
        }
    }

    private MotivationEvidence() {}
}
