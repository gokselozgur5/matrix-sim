package matrix.causal;

import java.util.Comparator;
import java.util.Objects;
import matrix.causal.CausalRecord.*;

/** Flat, bounded content that a speaker can present to a resident. */
public sealed interface PresentedContext extends Comparable<PresentedContext> {
    enum Kind { NONE, WORK_NOTICE, ACK_NOTICE }
    Kind kind();

    record None() implements PresentedContext {
        public Kind kind() { return Kind.NONE; }
    }
    None NONE = new None();

    record Notice(Subject addressee, Principal workplace, Principal place, long slot) implements PresentedContext {
        public Notice {
            Objects.requireNonNull(addressee);
            requireKind(workplace, PrincipalKind.INSTITUTION);
            requireSiteSlot(place, slot);
        }
        public Kind kind() { return Kind.WORK_NOTICE; }
    }

    record Ack(PerceptRef notice) implements PresentedContext {
        public Ack { Objects.requireNonNull(notice); }
        public Kind kind() { return Kind.ACK_NOTICE; }
    }

    private static void requireSiteSlot(Principal place, long slot) {
        requireKind(place, PrincipalKind.PLACE);
        if (slot < 0 || slot == Long.MAX_VALUE) throw new IllegalArgumentException("slot out of range");
    }

    private static void requireKind(Principal principal, PrincipalKind kind) {
        if (principal.kind() != kind) throw new IllegalArgumentException("wrong presented principal kind");
    }

    @Override default int compareTo(PresentedContext other) {
        int rank = kind().compareTo(other.kind());
        if (rank != 0) return rank;
        if (this instanceof Notice notice)
            return Comparator.comparing(Notice::addressee).thenComparing(Notice::workplace)
                    .thenComparing(Notice::place).thenComparingLong(Notice::slot).compare(notice, (Notice) other);
        if (this instanceof Ack ack) return ack.notice.compareTo(((Ack) other).notice);
        return 0;
    }
}
