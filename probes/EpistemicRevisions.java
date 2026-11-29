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

    private static MindState noise(MindState state, int count) {
        for (int i = 0; i < count; i++) state = step(state, PresentedClaim.legacyUnclassified());
        return state;
    }

    private static MindState pairs(MindState state, int count) {
        for (int i = 0; i < count; i++) state = step(state, say("pair-" + i, "a"), say("pair-" + i, "b"));
        return state;
    }

    private static void capacity(MindState start) {
        var full = pairs(start, 32);
        var one = step(full, say("new", "a"), say("new", "b"));
        check(one.journal().equals(full.journal()) && one.overflow() == MindState.Overflow.CAPACITY_BLOCKED
                && one.history().get(63).interpretation().status() == MindState.EpistemicStatus.CAPACITY_BLOCKED,
                "32 plus one retains every original episode and records refusal");
        var partial = pairs(start, 30);
        var setup = step(partial, say("door", "a"), say("door", "b"));
        var two = step(setup, say("door", "c"));
        check(two.journal().equals(setup.journal()) && two.overflow() == MindState.Overflow.CAPACITY_BLOCKED,
                "31 plus two refuses the whole new set");
        var with31 = pairs(start, 31);
        long tick = with31.revision() + 1;
        var ab = step(with31, say("door", "a"), say("door", "b"), say("door", "a"));
        var blocked = step(ab, revise(ref(tick, 0), "c"));
        var events = blocked.journal().events();
        var close = events.get(events.size() - 1);
        check(blocked.journal().active().size() == 31 && close.revision().isPresent()
                && close.episode().earlier().basis().equals(ref(tick, 0))
                && blocked.overflow() == MindState.Overflow.CAPACITY_BLOCKED
                && blocked.history().stream().anyMatch(t -> t.basis().equals(ref(tick, 0))
                        && t.interpretation().status() == MindState.EpistemicStatus.MEMORY_RECONSOLIDATED),
                "blocked replacement preserves its CLOSE and exact retirement");
    }

    private static void pressure() {
        var a = step(birth(), say("door", "a"));
        var last = noise(a, 63);
        var open = step(last, say("door", "b"), PresentedClaim.legacyUnclassified());
        check(open.journal().active().size() == 1 && open.journal().active().get(0).earlier().basis().equals(ref(1, 0)),
                "about-to-be-evicted anchor remains available");
        check(step(last, PresentedClaim.legacyUnclassified(), say("door", "b")).journal().active().isEmpty(),
                "prior receipt in the same batch can evict before OPEN");
        var forgotten = noise(open, 65);
        check(forgotten.journal().equals(open.journal()), "carried episode survives entire narrative eviction");
        var withdrawn = step(forgotten, revise(ref(1, 0), null));
        check(withdrawn.journal().active().isEmpty() && withdrawn.history().stream().noneMatch(t -> t.basis().equals(ref(1, 0))),
                "carried withdrawal lands without resurrecting its target");
        check(step(birth(), PresentedClaim.structured("door", "a"), say("door", "b"),
                PresentedClaim.legacyUnclassified()).journal().events().isEmpty(), "opaque difference and legacy stay narrative");
    }

    private static void revisionCases() {
        var state = step(birth(), say("door", "a"), say("door", "b"), say("door", "c"));
        check(state.journal().active().size() == 3, "one claim has three independent pairs");
        var wrong = deliver(state, new Principal(PrincipalKind.HUMAN, "alias"), revise(ref(1, 0), null));
        check(wrong.journal().equals(state.journal()), "different claimed source cannot retire");
        var withdrawn = step(wrong, revise(ref(1, 0), null));
        var events = withdrawn.journal().events();
        check(events.size() == 5 && withdrawn.journal().active().equals(List.of(events.get(2).episode())),
                "exactly two closes preserve b/c");
        for (int i = 0; i < 2; i++) {
            var close = events.get(3 + i);
            check(close.episode().equals(events.get(i).episode())
                    && close.disposition() == EpistemicJournal.Disposition.PROVISIONALLY_SETTLED
                    && close.revision().orElseThrow().basis().equals(ref(3, 0))
                    && close.revision().get().interpretation().presentedClaim().speech().target().get().equals(ref(1, 0)),
                    "ordered accountable close " + i);
        }
        check(withdrawn.history().get(0).interpretation().status() == MindState.EpistemicStatus.PREMISE_WITHDRAWN
                && step(withdrawn, say("door", "b")).journal().equals(withdrawn.journal()), "retirement excludes future opens");
        var ab = step(birth(), say("door", "a"), say("door", "b"));
        var toB = step(ab, revise(ref(1, 0), "b"));
        check(toB.journal().active().isEmpty() && toB.journal().events().size() == 2, "A-to-B closes only");
        var toC = step(ab, revise(ref(1, 0), "c"));
        var bc = toC.journal().active().get(0);
        check(toC.history().get(0).interpretation().status() == MindState.EpistemicStatus.MEMORY_RECONSOLIDATED
                && bc.relation().equals(new EpistemicJournal.Relation(new ClaimKey("door"), new ClaimPosition("b"), new ClaimPosition("c")))
                && bc.current().basis().equals(ref(2, 0)), "A-to-C opens fresh B/C");
        check(step(toC, revise(ref(2, 0), null)).journal().active().isEmpty(), "replacement can itself be retired");
    }

    public static void main(String[] args) {
        if (args.length != 0) System.exit(Probes.Outcome.REFUSED.code());
        var state = step(birth(), say("door", "a"), say("door", "a"), say("door", "b"));
        var only = state.journal().active().get(0);
        check(only.earlier().basis().equals(ref(1, 1)) && only.current().basis().equals(ref(1, 2)), "newest same-input anchor");
        check(step(state, say("door", "a")).journal().equals(state.journal()), "repeat retains original anchors");
        check(step(state) == state, "empty input is the exact prior value");
        revisionCases();
        pressure();
        capacity(birth());
        Probes.leave("VERDICT EPISTEMIC_REVISIONS_HELD cases=" + cases, true);
    }
}
