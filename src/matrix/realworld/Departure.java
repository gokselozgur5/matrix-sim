package matrix.realworld;

import java.util.List;
import java.util.Optional;
import matrix.realworld.GoalOptions.*;
import static matrix.realworld.Motivation.horizon;

/** The selected due reservation and the older appointments it explicitly interrupts. */
record Departure(Goal selected, List<Goal> displaced) {
    static Optional<Departure> choose(MindState prior, MindState post) {
        var clock = post.motivation().clock();
        long slot = horizon(clock);
        if (slot <= horizon(prior.motivation().clock())) return Optional.empty();
        if (!post.history().contains(clock.orElseThrow())) return Optional.empty();
        var due = post.goalOptions().goals().stream().filter(g -> presence(g).slot() == slot).toList();
        if (due.size() == 1) return Optional.of(new Departure(due.get(0), List.of()));
        var assistance = due.stream().filter(g -> g.key().need() instanceof AnswerRequest).toList();
        if (assistance.size() != 1) return Optional.empty();

        Goal help = assistance.get(0);
        long opened = ((AnswerRequest) help.key().need()).opening().revision();
        var appointments = due.stream().filter(g -> !g.key().equals(help.key())).toList();
        for (Goal other : appointments) {
            boolean cited = help.costs().contains(new CompetingPresence(presence(help), other.key(), presence(other)));
            boolean earlierAgreement = post.motivation().rows().stream().anyMatch(row ->
                    row.key().equals(other.value()) && row.key() instanceof Motivation.Agreement
                            && row.second().id().revision() < opened);
            if (!cited || !earlierAgreement) return Optional.empty();
        }
        return Optional.of(new Departure(help, appointments));
    }

    static Presence presence(Goal goal) {
        return ((ReservePresence) goal.costs().get(0)).reserved();
    }
}
