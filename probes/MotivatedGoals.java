import java.util.*;
import matrix.causal.CausalId.Percept;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext;
import matrix.causal.PresentedContext.*;
import matrix.realworld.*;

public final class MotivatedGoals {
    private static final Subject SUBJECT = new Subject("resident");
    private static final Principal SELF = new Principal(PrincipalKind.HUMAN, SUBJECT.key());
    private static final Principal WORK = new Principal(PrincipalKind.INSTITUTION, "work");
    private static final Principal OFFICE = new Principal(PrincipalKind.PLACE, "office");
    private record Seen(Principal speaker, Channel channel, PresentedClaim claim, PresentedContext context) {}
    private static Optional<ReceiptAudit> project(long tick, int sequence, Seen seen, Principal actual, boolean occluded) {
        Payload shown = new Payload("visible");
        var truth = new TruthEntry(tick, sequence, SELF, new Fact(new Symbol("fixture"), shown), actual);
        boolean full = actual.equals(seen.speaker);
        var attempt = new DeliveryAttempt(tick, sequence, SUBJECT, seen.channel, actual, seen.speaker, truth,
                occluded ? Fidelity.NONE : full ? Fidelity.FULL : Fidelity.PARTIAL,
                occluded ? DeliveryOutcome.OCCLUDED : full ? DeliveryOutcome.DELIVERED : DeliveryOutcome.DEGRADED,
                occluded ? Optional.empty() : Optional.of(shown), DeliveryRule.CONNECTED_RESIDENT_SELF_V1,
                AuthorityClass.UNESTABLISHED, ConsentClass.UNESTABLISHED, occluded ? DisclosureClass.NOT_PRESENTED
                : full ? DisclosureClass.AUDIT_MATCHED : DisclosureClass.AUDIT_DIVERGED,
                ConstraintClass.NO_EVIDENCE, ObligationClass.NONE_CITED);
        var presentation = new matrix.causal.PerceptReceipts.Presentation(new Percept(tick, sequence), 0, seen.claim, seen.context);
        return matrix.causal.PerceptReceipts.project(attempt, occluded ? Optional.empty() : Optional.of(presentation));
    }

    private static MindState step(MindState prior, Seen... seen) {
        long tick = prior.revision() + 1;
        var audit = new ArrayList<ReceiptAudit>();
        for (int i = 0; i < seen.length; i++) audit.add(project(tick, i, seen[i], seen[i].speaker, false).orElseThrow());
        return MindReducer.reduce(prior, matrix.causal.PerceptInputs.allocate(tick, SUBJECT, audit).input());
    }
    private static PerceptRef ref(long tick) { return new PerceptRef(SUBJECT, new Percept(tick, 0)); }
    private static MindState birth() { return MindState.initial(SUBJECT); }
    public static void main(String[] args) {
        var claim = PresentedClaim.structured("work", "notice");
        var start = step(birth(), new Seen(WORK, Channel.TEXT, claim, new Notice(SUBJECT, WORK, OFFICE, 6)));
        var accepted = step(start, new Seen(SELF, Channel.INTERNAL, claim, new Ack(ref(1))));
        Probes.leave("VERDICT ACKNOWLEDGED_APPOINTMENT", accepted.goalOptions().goals().size() == 1);
    }
}
