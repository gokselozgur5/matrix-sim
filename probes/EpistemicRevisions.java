import matrix.causal.CausalId.Percept;
import matrix.causal.CausalRecord.*;
import matrix.causal.PerceptInputs.MindInput;
import matrix.realworld.*;
import java.util.*;

public final class EpistemicRevisions {
    private static final Subject SUBJECT = new Subject("resident");
    private static final Principal SOURCE = new Principal(PrincipalKind.HUMAN, "speaker");
    private static int cases;

    private static PresentedClaim say(String key, String position) {
        return new PresentedClaim(ClaimClass.STRUCTURED, new ClaimKey(key), new ClaimPosition(position),
                RelationMode.EXCLUSIVE_ALTERNATIVES, Speech.assertion());
    }

    private static PresentedClaim revise(PerceptRef target, String replacement) {
        var act = replacement == null ? Act.WITHDRAW : Act.RECALL_CORRECTION;
        return new PresentedClaim(ClaimClass.STRUCTURED, new ClaimKey("message"), new ClaimPosition("reported"),
                RelationMode.UNSPECIFIED, new Speech(act, Optional.of(target),
                Optional.ofNullable(replacement).map(ClaimPosition::new)));
    }

    private static MindState deliver(MindState prior, Principal source, PresentedClaim... claims) {
        long tick = prior.revision() + 1;
        ArrayList<PerceptReceipt> receipts = new ArrayList<>();
        for (PresentedClaim claim : claims) {
            receipts.add(new PerceptReceipt(new Percept(tick, receipts.size()), SUBJECT, Channel.TEXT,
                    new Payload("visible"), claim, source, 333, Fidelity.PARTIAL));
        }
        return MindReducer.reduce(prior, new MindInput(tick, SUBJECT, receipts));
    }

    private static MindState step(MindState prior, PresentedClaim... claims) { return deliver(prior, SOURCE, claims); }
    private static MindState birth() { return MindState.initial(SUBJECT); }
    private static PerceptRef ref(long tick, int seq) { return new PerceptRef(SUBJECT, new Percept(tick, seq)); }
    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        cases++;
    }

    public static void main(String[] args) {
        if (args.length != 0) System.exit(Probes.Outcome.REFUSED.code());
        var state = step(birth(), say("door", "a"), say("door", "a"), say("door", "b"));
        var only = state.journal().active().get(0);
        check(only.earlier().basis().equals(ref(1, 1)) && only.current().basis().equals(ref(1, 2)), "newest same-input anchor");
        check(step(state, say("door", "a")).journal().equals(state.journal()), "repeat retains original anchors");
        check(step(state) == state, "empty input is the exact prior value");
        Probes.leave("VERDICT EPISTEMIC_REVISIONS_HELD cases=" + cases, true);
    }
}
