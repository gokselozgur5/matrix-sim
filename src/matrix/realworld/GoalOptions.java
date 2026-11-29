package matrix.realworld;

import java.util.List;
import java.util.Objects;
import matrix.causal.CausalRecord.*;
import matrix.realworld.EpistemicJournal.EventId;
import matrix.realworld.Motivation.ValueKey;

/** Mind-owned alternatives; presence costs describe anticipated competition for the resident's time. */
public record GoalOptions(List<NeedKey> needs, List<Goal> goals) {
    public GoalOptions {
        needs = List.copyOf(needs);
        goals = List.copyOf(goals);
    }

    public sealed interface NeedKey extends Comparable<NeedKey> permits Attend, AnswerRequest {
        default int compareTo(NeedKey other) {
            if (this instanceof Attend a) return other instanceof Attend b ? a.notice.compareTo(b.notice) : -1;
            return other instanceof AnswerRequest b ? ((AnswerRequest) this).opening.compareTo(b.opening) : 1;
        }
    }
    public record Attend(PerceptRef notice) implements NeedKey {
        public Attend { Objects.requireNonNull(notice); }
    }
    public record AnswerRequest(EventId opening) implements NeedKey {
        public AnswerRequest { Objects.requireNonNull(opening); }
    }

    public enum GoalKind { KEEP_APPOINTMENT, ANSWER_IN_PERSON }
    public record GoalKey(NeedKey need) implements Comparable<GoalKey> {
        public GoalKey { Objects.requireNonNull(need); }
        public GoalKind kind() { return need instanceof Attend ? GoalKind.KEEP_APPOINTMENT : GoalKind.ANSWER_IN_PERSON; }
        public int compareTo(GoalKey other) { return need.compareTo(other.need); }
    }

    public record Presence(Principal place, long slot, PerceptRef basis) {}
    public sealed interface Cost permits ReservePresence, CompetingPresence {}
    public record ReservePresence(Presence reserved) implements Cost {}
    public record CompetingPresence(Presence reserved, GoalKey other, Presence competing) implements Cost {}
    public record Goal(GoalKey key, ValueKey value, List<PerceptRef> basis, List<Cost> costs) {
        public Goal {
            basis = List.copyOf(basis);
            costs = List.copyOf(costs);
        }
    }
}
