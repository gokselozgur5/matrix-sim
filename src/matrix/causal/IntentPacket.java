package matrix.causal;

import java.util.List;
import java.util.Objects;
import matrix.causal.CausalRecord.*;

/** Bounded, untrusted V1 description of a decision and its anticipated presence costs. */
public record IntentPacket(Subject actor, CausalId.Intent id, CausalId.Choice choice, long revision,
                           String stateCommitment, long slot, Principal target, List<Occurrence> occurrences,
                           int clock, IntentPurpose purpose, List<Displaced> displaced) {
    public static final int MAX_OCCURRENCES = 67;
    public static final int MAX_DISPLACED = 31;

    public record Occurrence(PerceptRef percept, MemoryRef memory) {
        public Occurrence {
            if (!percept.subject().equals(memory.subject()))
                throw new IllegalArgumentException("foreign occurrence");
        }
    }

    /** Its reserved slot is shared with the selected goal; notice names the competing reservation. */
    public record Displaced(Principal place, IntentPurpose.Appointment appointment) {
        public Displaced {
            if (place.kind() != PrincipalKind.PLACE) throw new IllegalArgumentException("expected place");
            Objects.requireNonNull(appointment);
        }
    }

    public IntentPacket {
        Objects.requireNonNull(actor);
        Objects.requireNonNull(purpose);
        if (id.tick() != choice.tick() || id.sequence() != 0 || choice.sequence() != 0 || revision <= 0
                || slot < 0 || slot == Long.MAX_VALUE || target.kind() != PrincipalKind.PLACE
                || !stateCommitment.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("invalid intent header");
        if (occurrences.isEmpty() || occurrences.size() > MAX_OCCURRENCES || displaced.size() > MAX_DISPLACED)
            throw new IllegalArgumentException("intent evidence capacity");
        occurrences = List.copyOf(occurrences);
        displaced = List.copyOf(displaced);
        Occurrence previous = null;
        for (Occurrence item : occurrences) {
            if (!item.percept.subject().equals(actor) || item.percept.id().tick() > id.tick()
                    || item.memory.revision() > revision || previous != null
                    && (previous.percept.compareTo(item.percept) >= 0 || previous.memory.compareTo(item.memory) >= 0))
                throw new IllegalArgumentException("out-of-order or foreign decision evidence");
            previous = item;
        }
        validateRoles(occurrences, clock, purpose, displaced, target, revision, id.tick());
    }

    private static void validateRoles(List<Occurrence> table, int clock, IntentPurpose purpose,
                                      List<Displaced> displaced, Principal target, long revision, long tick) {
        var used = new java.util.HashSet<Integer>();
        used.add(clock);
        markRoles(purpose, used);
        if (clock < 0 || clock >= table.size() || table.get(clock).memory.revision() != revision
                || table.get(clock).percept.id().tick() != tick)
            throw new IllegalArgumentException("clock must belong to this transition");
        if (purpose instanceof IntentPurpose.Assistance help && help.openingRevision() > revision
                || purpose instanceof IntentPurpose.Appointment && !displaced.isEmpty())
            throw new IllegalArgumentException("invalid goal for the decision");
        int previous = -1;
        for (Displaced conflict : displaced) {
            int notice = conflict.appointment.notice();
            if (notice <= previous || conflict.place.equals(target))
                throw new IllegalArgumentException("invalid competing reservation");
            previous = notice;
            markRoles(conflict.appointment, used);
        }
        if (used.size() != table.size() || used.stream().anyMatch(i -> i < 0 || i >= table.size()))
            throw new IllegalArgumentException("missing or unreferenced decision evidence");
    }

    private static void markRoles(IntentPurpose purpose, java.util.Set<Integer> used) {
        var roles = purpose.basis();
        if (new java.util.HashSet<>(roles).size() != roles.size())
            throw new IllegalArgumentException("duplicate occurrence in distinct goal roles");
        used.addAll(roles);
    }

    public IntentTerms terms() {
        Symbol goal = new Symbol(purpose instanceof IntentPurpose.Appointment ? "keep_appointment" : "answer_in_person");
        return new IntentTerms(id, choice, actor, goal, new Symbol("travel_to"), target,
                occurrences.stream().map(Occurrence::percept).toList(),
                occurrences.stream().map(Occurrence::memory).toList());
    }
}
