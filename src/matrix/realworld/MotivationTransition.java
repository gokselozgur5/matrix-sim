package matrix.realworld;

import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext;
import matrix.realworld.MindState.MemoryTrace;
import matrix.realworld.Motivation.*;
import static matrix.realworld.Motivation.*;

/** Provisional acquisitions survive in-batch evictions, withdrawals and capacity settlement. */
final class MotivationTransition {
    private final TreeMap<ValueKey, Row> retained = new TreeMap<>();
    private final TreeMap<ValueKey, Row> proposed = new TreeMap<>();
    private Optional<MemoryTrace> clock;

    MotivationTransition(Motivation prior) {
        for (Row row : prior.rows()) retained.put(row.key(), row);
        clock = prior.clock();
    }

    void receive(List<MemoryTrace> history, MemoryTrace current) {
        var target = current.interpretation().presentedClaim().speech().target();
        if (target.isPresent()) {
            if (!target.get().subject().equals(current.basis().subject())
                    || target.get().id().compareTo(current.basis().id()) >= 0) return;
            Principal source = current.interpretation().perceivedSource();
            removeRetired(retained, target.get(), source);
            removeRetired(proposed, target.get(), source);
        } else if (context(current) instanceof PresentedContext.Clock sample && firstPerson(current)) {
            if (sample.reading() <= horizon(clock)) return;
            clock = Optional.of(current);
            removeExpired(retained);
            removeExpired(proposed);
        } else if (context(current) instanceof PresentedContext.Ack || context(current) instanceof PresentedContext.Help) {
            for (int i = history.size() - 1; i >= 0; i--) {
                MemoryTrace partner = history.get(i);
                if (!original(partner) || expired(partner)) continue;
                ValueKey key = match(partner, current);
                if (key == null) continue;
                if (!retained.containsKey(key) && !proposed.containsKey(key))
                    proposed.put(key, new Row(partner, current));
                return;
            }
        }
    }

    private boolean expired(MemoryTrace trace) {
        return context(trace) instanceof PresentedContext.Notice notice && horizon(clock) > notice.slot();
    }

    private void removeExpired(TreeMap<ValueKey, Row> rows) {
        for (Row row : List.copyOf(rows.values())) if (expired(row.first())) rows.remove(row.key());
    }

    private static void removeRetired(TreeMap<ValueKey, Row> rows, PerceptRef target, Principal source) {
        for (Row row : List.copyOf(rows.values())) if (retires(row, target, source)) rows.remove(row.key());
    }

    private static boolean retires(Row row, PerceptRef target, Principal source) {
        return targets(row.first(), target, source) || targets(row.second(), target, source);
    }

    static boolean targets(MemoryTrace trace, PerceptRef target, Principal source) {
        return trace.basis().equals(target) && trace.interpretation().perceivedSource().equals(source);
    }

    Motivation finish() {
        boolean fits = proposed.size() <= Motivation.CAPACITY - retained.size();
        if (fits) retained.putAll(proposed);
        return new Motivation(List.copyOf(retained.values()), clock,
                fits ? MindState.Overflow.NONE : MindState.Overflow.CAPACITY_BLOCKED);
    }
}
