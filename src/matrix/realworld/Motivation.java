package matrix.realworld;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext;
import matrix.realworld.MindState.MemoryTrace;

public final class Motivation {
    private Motivation() {}
    public sealed interface ValueKey extends Comparable<ValueKey> permits Agreement, Reciprocity {
        default int compareTo(ValueKey other) {
            if (this instanceof Agreement a) return other instanceof Agreement b ? a.notice.compareTo(b.notice) : -1;
            return other instanceof Reciprocity b ? ((Reciprocity) this).person.compareTo(b.person) : 1;
        }
    }
    public record Agreement(PerceptRef notice) implements ValueKey {
        public Agreement { Objects.requireNonNull(notice); }
    }
    public record Reciprocity(Principal person) implements ValueKey {
        public Reciprocity {
            if (person.kind() != PrincipalKind.HUMAN) throw new IllegalArgumentException("reciprocity needs a person");
        }
    }

    public record Row(MemoryTrace first, MemoryTrace second) {
        public Row {
            if (!original(first) || !original(second) || !first.basis().subject().equals(second.basis().subject())
                    || first.basis().compareTo(second.basis()) >= 0 || first.id().compareTo(second.id()) >= 0
                    || match(first, second) == null) throw new IllegalArgumentException("unsupported acquired row");
        }

        public ValueKey key() { return match(first, second); }
    }

    static PresentedContext context(MemoryTrace trace) { return trace.interpretation().context(); }

    static boolean original(MemoryTrace trace) {
        return trace.id().subject().equals(trace.basis().subject())
                && trace.interpretation().status() == MindState.EpistemicStatus.UNRESOLVED
                && trace.replacementAssertion().isEmpty();
    }

    static boolean firstPerson(MemoryTrace trace) {
        return trace.interpretation().channel() == Channel.INTERNAL
                && trace.interpretation().perceivedSource().equals(new Principal(PrincipalKind.HUMAN, trace.id().subject().key()));
    }

    static ValueKey match(MemoryTrace first, MemoryTrace second) {
        if (!firstPerson(second)) return null;
        if (context(first) instanceof PresentedContext.Notice notice && context(second) instanceof PresentedContext.Ack ack
                && notice.addressee().equals(second.id().subject()) && first.basis().equals(ack.notice()))
            return new Agreement(first.basis());
        if (context(first) instanceof PresentedContext.Help previous && context(second) instanceof PresentedContext.Help current
                && firstPerson(first) && previous.giver().equals(current.receiver()) && previous.receiver().equals(current.giver())) {
            Principal self = second.interpretation().perceivedSource();
            if (current.giver().equals(self)) return new Reciprocity(current.receiver());
            if (current.receiver().equals(self)) return new Reciprocity(current.giver());
        }
        return null;
    }

}
