package matrix.realworld;

import java.util.List;
import java.util.Objects;
import java.util.TreeMap;
import matrix.causal.CausalRecord.Subject;
import matrix.causal.PerceptInputs.MindInput;

/** Pure phase calculation. Every supplied resident's post-mind survives even when no proposal issues. */
public final class IntentPhase {
    public record Transition(MindState prior, MindInput input) {
        public Transition {
            if (!prior.subject().equals(input.subject())) throw new IllegalArgumentException("foreign mind input");
        }
    }

    private final List<IssuedIntent.Step> rows;

    private IntentPhase(List<IssuedIntent.Step> rows) { this.rows = List.copyOf(rows); }

    public List<IssuedIntent.Step> rows() { return rows; }

    public List<IssuedIntent> proposals() {
        return rows.stream().flatMap(row -> row.proposal().stream()).toList();
    }

    public static IntentPhase batch(long tick, List<Transition> transitions) {
        if (tick < 0) throw new IllegalArgumentException("negative phase tick");
        var unique = new TreeMap<Subject, Transition>();
        for (Transition transition : transitions) {
            Objects.requireNonNull(transition);
            if (transition.input.tick() != tick) throw new IllegalArgumentException("foreign phase tick");
            var previous = unique.putIfAbsent(transition.prior.subject(), transition);
            if (previous != null && !previous.equals(transition))
                throw new IllegalArgumentException("conflicting resident transition");
        }
        return new IntentPhase(unique.values().stream()
                .map(pair -> IssuedIntent.step(pair.prior, pair.input)).toList());
    }
}
