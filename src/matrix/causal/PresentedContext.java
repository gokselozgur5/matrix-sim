package matrix.causal;

import java.util.Comparator;
import java.util.Objects;
import matrix.causal.CausalRecord.*;

/** Flat, bounded content that a speaker can present to a resident. */
public sealed interface PresentedContext extends Comparable<PresentedContext> {
    enum Kind { NONE, WORK_NOTICE, ACK_NOTICE, HELP_EXPERIENCE, MANAGE_UNAIDED, REQUEST_PRESENCE, CLOCK_READING }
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

    record Help(Principal giver, Principal receiver) implements PresentedContext {
        public Help {
            requireKind(giver, PrincipalKind.HUMAN);
            requireKind(receiver, PrincipalKind.HUMAN);
            if (giver.equals(receiver)) throw new IllegalArgumentException("help requires distinct participants");
        }
        public Kind kind() { return Kind.HELP_EXPERIENCE; }
    }

    record Presence(Kind kind, Subject addressee, Principal place, long slot) implements PresentedContext {
        public Presence {
            if (kind != Kind.MANAGE_UNAIDED && kind != Kind.REQUEST_PRESENCE)
                throw new IllegalArgumentException("invalid presence presentation");
            Objects.requireNonNull(addressee);
            requireSiteSlot(place, slot);
        }
    }

    record Clock(long reading) implements PresentedContext {
        public Clock {
            if (reading < 0) throw new IllegalArgumentException("negative displayed time");
        }
        public Kind kind() { return Kind.CLOCK_READING; }
    }

    private static void requireSiteSlot(Principal place, long slot) {
        requireKind(place, PrincipalKind.PLACE);
        if (slot < 0 || slot == Long.MAX_VALUE) throw new IllegalArgumentException("slot out of range");
    }

    private static void requireKind(Principal principal, PrincipalKind kind) {
        if (principal.kind() != kind) throw new IllegalArgumentException("wrong presented principal kind");
    }

    default void checkClaim(PresentedClaim claim) {
        if (kind() == Kind.NONE) return;
        RelationMode mode = this instanceof Presence ? RelationMode.EXCLUSIVE_ALTERNATIVES : RelationMode.UNSPECIFIED;
        if (!claim.relatable() || claim.speech().act() != Act.ASSERT || claim.relation() != mode)
            throw new IllegalArgumentException("context requires a compatible original assertion");
    }

    @Override default int compareTo(PresentedContext other) {
        int rank = kind().compareTo(other.kind());
        if (rank != 0) return rank;
        if (this instanceof Notice notice)
            return Comparator.comparing(Notice::addressee).thenComparing(Notice::workplace)
                    .thenComparing(Notice::place).thenComparingLong(Notice::slot).compare(notice, (Notice) other);
        if (this instanceof Ack ack) return ack.notice.compareTo(((Ack) other).notice);
        if (this instanceof Help help)
            return Comparator.comparing(Help::giver).thenComparing(Help::receiver).compare(help, (Help) other);
        if (this instanceof Presence presence)
            return Comparator.comparing(Presence::addressee).thenComparing(Presence::place)
                    .thenComparingLong(Presence::slot).compare(presence, (Presence) other);
        if (this instanceof Clock clock) return Long.compare(clock.reading, ((Clock) other).reading);
        return 0;
    }
}
