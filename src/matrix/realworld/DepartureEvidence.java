package matrix.realworld;

import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import matrix.causal.CausalRecord.PerceptRef;
import matrix.causal.IntentPacket;
import matrix.realworld.GoalOptions.Goal;

/** Joins original percept and memory identities only for roles used in this decision. */
final class DepartureEvidence {
    private final List<PerceptRef> keys;
    final List<IntentPacket.Occurrence> table;

    DepartureEvidence(MindState post, Departure decision) {
        var clock = post.motivation().clock().orElseThrow();
        var wanted = new TreeSet<>(decision.selected().basis());
        wanted.add(clock.basis());
        for (Goal goal : decision.displaced()) wanted.addAll(goal.basis());
        var present = new TreeMap<PerceptRef, MindState.MemoryTrace>();
        present.put(clock.basis(), clock);
        for (var row : post.motivation().rows()) {
            present.put(row.first().basis(), row.first());
            present.put(row.second().basis(), row.second());
        }
        for (var episode : post.journal().active()) {
            present.put(episode.earlier().basis(), episode.earlier());
            present.put(episode.current().basis(), episode.current());
        }
        keys = List.copyOf(wanted);
        table = keys.stream().map(ref -> new IntentPacket.Occurrence(ref, present.get(ref).id())).toList();
    }

    int index(PerceptRef key) { return keys.indexOf(key); }
}
