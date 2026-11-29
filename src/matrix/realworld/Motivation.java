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

}
