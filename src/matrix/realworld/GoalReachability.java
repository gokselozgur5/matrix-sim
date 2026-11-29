package matrix.realworld;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext;
import matrix.realworld.GoalOptions.*;
import matrix.realworld.Motivation.*;
import static matrix.realworld.Motivation.*;

final class GoalReachability {
    private record Candidate(GoalKey key, ValueKey value, List<PerceptRef> basis, Presence presence) {}

    static GoalOptions from(MindState mind) {
        long now = horizon(mind.motivation().clock());
        var needs = new TreeSet<NeedKey>();
        var candidates = new TreeMap<GoalKey, Candidate>();
        var relationships = new TreeMap<ValueKey, Row>();
        for (var trace : mind.history()) {
            if (original(trace) && context(trace) instanceof PresentedContext.Notice notice
                    && notice.addressee().equals(mind.subject()) && notice.slot() >= now)
                needs.add(new Attend(trace.basis()));
        }
        for (Row row : mind.motivation().rows()) {
            if (row.key() instanceof Reciprocity) {
                relationships.put(row.key(), row);
            } else {
                var notice = (PresentedContext.Notice) context(row.first());
                Attend need = new Attend(row.first().basis());
                needs.add(need);
                GoalKey key = new GoalKey(need);
                var presence = new Presence(notice.place(), notice.slot(), row.first().basis());
                candidates.put(key, new Candidate(key, row.key(), List.of(row.first().basis(), row.second().basis()), presence));
            }
        }
        for (var episode : mind.journal().active()) {
            var earlier = episode.earlier();
            var current = episode.current();
            Principal speaker = current.interpretation().perceivedSource();
            if (!(context(earlier) instanceof PresentedContext.Presence assurance)
                    || !(context(current) instanceof PresentedContext.Presence request)
                    || assurance.kind() != PresentedContext.Kind.MANAGE_UNAIDED
                    || request.kind() != PresentedContext.Kind.REQUEST_PRESENCE
                    || !assurance.addressee().equals(mind.subject()) || !request.addressee().equals(mind.subject())
                    || !assurance.place().equals(request.place()) || assurance.slot() != request.slot()
                    || request.slot() < now || speaker.kind() != PrincipalKind.HUMAN
                    || speaker.key().equals(mind.subject().key()) || !speaker.equals(earlier.interpretation().perceivedSource()))
                continue;
            var need = new AnswerRequest(episode.opened());
            needs.add(need);
            Row row = relationships.get(new Reciprocity(speaker));
            if (row == null) continue;
            GoalKey key = new GoalKey(need);
            var presence = new Presence(request.place(), request.slot(), current.basis());
            candidates.put(key, new Candidate(key, row.key(),
                    List.of(earlier.basis(), current.basis(), row.first().basis(), row.second().basis()), presence));
        }

        var goals = new ArrayList<Goal>();
        for (Candidate candidate : candidates.values()) {
            var reserved = candidate.presence;
            var costs = new ArrayList<Cost>();
            costs.add(new ReservePresence(reserved));
            for (Candidate other : candidates.values()) {
                if (other.presence.slot() == reserved.slot() && !other.presence.place().equals(reserved.place()))
                    costs.add(new CompetingPresence(reserved, other.key, other.presence));
            }
            goals.add(new Goal(candidate.key, candidate.value, candidate.basis, costs));
        }
        return new GoalOptions(List.copyOf(needs), goals);
    }

    private GoalReachability() {}
}
