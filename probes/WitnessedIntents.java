import java.util.*;
import matrix.causal.*;
import matrix.causal.PerceptInputs;
import matrix.causal.PresentedContext.Kind;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext.*;
import matrix.realworld.*;

/** The ordinary-day choice goes through projection, allocation and the phase that preserves post-minds. */
public final class WitnessedIntents {
    private static int cases;
    private static final Subject SUBJECT = MotivatedGoals.SUBJECT;

    private static PerceptInputs.MindInput input(long tick, MotivatedGoals.Seen... presentations) {
        var audits = new ArrayList<ReceiptAudit>();
        for (var shown : presentations)
            audits.add(MotivatedGoals.project(tick, audits.size(), shown, shown.speaker(), false).orElseThrow());
        return PerceptInputs.allocate(tick, SUBJECT, audits).input();
    }

    private static MotivatedGoals.Seen clock(long slot) {
        return MotivatedGoals.seen(MotivatedGoals.SELF, new Clock(slot));
    }

    private static final MotivatedGoals.Seen REQUEST = MotivatedGoals.appeal(Kind.REQUEST_PRESENCE);

    private static void check(boolean valid, String reason) {
        cases++;
        if (!valid) throw new AssertionError(reason);
    }

    private static void day() {
        var prior = MotivatedGoals.day(6);
        var withheld = MotivatedGoals.project(7, 0, REQUEST, REQUEST.speaker(), true).stream().toList();
        var quiet = IssuedIntent.step(prior, PerceptInputs.allocate(7, SUBJECT, withheld).input());
        var heard = IssuedIntent.step(prior, input(7, REQUEST));
        check(quiet.mind() == prior && quiet.proposal().isEmpty() && heard.proposal().isEmpty(), "request split");
        var cue = input(8, clock(6));
        var commute = IssuedIntent.step(quiet.mind(), cue).proposal().orElseThrow();
        var help = IssuedIntent.step(heard.mind(), cue).proposal().orElseThrow();
        check(commute.packet().target().equals(MotivatedGoals.OFFICE) && commute.packet().displaced().isEmpty(), "commute");
        check(help.packet().target().equals(MotivatedGoals.HOME) && help.packet().displaced().size() == 1, "detour");
    }

    private static void rolesAndRestore() {
        var prior = MotivatedGoals.step(MotivatedGoals.day(6), REQUEST);
        var cue = input(8, clock(6));
        var phase = IntentPhase.batch(8, List.of(new IntentPhase.Transition(prior, cue)));
        var intent = phase.proposals().get(0);
        var packet = intent.packet();
        var help = (IntentPurpose.Assistance) packet.purpose();
        var displaced = packet.displaced().get(0).appointment();
        var refs = packet.occurrences().stream().map(o -> o.percept().id().tick()).toList();
        check(refs.equals(List.of(2L, 3L, 4L, 5L, 6L, 7L, 8L)), "exact seven occurrences");
        check(help.basis().equals(List.of(4, 5, 2, 3)) && help.reservation() == help.request(), "help roles and cost");
        check(displaced.basis().equals(List.of(0, 1)) && displaced.reservation() == displaced.notice(), "agreement roles and cost");
        check(packet.clock() == 6 && packet.slot() == 6 && help.openingRevision() == 7, "clock and opening");
        check(packet.terms().actor().equals(SUBJECT) && packet.terms().requestedAct().value().equals("travel_to"),
                "neutral route terms");
        byte[] encoded = intent.canonicalBytes();
        check(IntentPacketCodec.decode(encoded).equals(packet), "exact wire roundtrip");
        var restored = IssuedIntent.restoreIssued(encoded, MindState.fromCanonicalBytes(prior.canonicalBytes()), cue);
        check(Arrays.equals(restored.canonicalBytes(), encoded), "contextual restore on recovered mind");
        check(intent.equals(restored) && intent.hashCode() == restored.hashCode()
                && List.of(intent).equals(List.of(restored)), "issued proposal value equality on replay");
        var observed = phase.rows().get(0).mind();
        byte[] before = observed.canonicalBytes();
        packet.terms().toString();
        intent.canonicalBytes()[0]++;
        prior.goalOptions();
        check(Arrays.equals(before, observed.canonicalBytes()) && observed.goalOptions().goals().size() == 2,
                "observer preserves mind and both alternatives");
        check(IssuedIntent.step(observed, input(9, clock(6))).proposal().isEmpty(), "equal reading cannot issue again");
        refused(() -> IssuedIntent.restoreIssued(encoded, observed, input(9, clock(6))), "stale decision");
    }

    private static void refused(Runnable attempt, String reason) {
        try { attempt.run(); }
        catch (IllegalArgumentException expected) { check(true, reason); return; }
        check(false, reason);
    }

    private static void hiddenTwins() {
        var prior = MotivatedGoals.day(6);
        byte[] first = null;
        ReceiptAudit previous = null;
        for (int twin = 0; twin < 2; twin++) {
            var actual = new Principal(PrincipalKind.MACHINE, "hidden-" + twin);
            var hidden = new Fact(new Symbol("truth"), new Payload("private-" + twin));
            var request = MotivatedGoals.project(7, twin, REQUEST, actual, false, hidden).orElseThrow();
            var departure = MotivatedGoals.project(8, twin, clock(6), actual, false, hidden).orElseThrow();
            var heard = IssuedIntent.step(prior, PerceptInputs.allocate(7, SUBJECT, List.of(request)).input()).mind();
            if (twin == 0) heard.goalOptions().toString();
            var cue = PerceptInputs.allocate(8, SUBJECT, List.of(departure)).input();
            byte[] decision = IntentPhase.batch(8, List.of(new IntentPhase.Transition(heard, cue)))
                    .proposals().get(0).canonicalBytes();
            if (first != null) {
                check(!previous.delivery().equals(departure.delivery()), "distinct audits");
                check(Arrays.equals(first, decision), "hidden origin, truth, sequence and observer twins");
            }
            first = decision;
            previous = departure;
        }
    }

    private static void clockDisputes() {
        var prior = MotivatedGoals.step(MotivatedGoals.day(6), MotivatedGoals.notice(7));
        prior = MotivatedGoals.step(prior, MotivatedGoals.ack(7));
        for (String replacement : new String[]{null, "different"}) {
            var action = MotivatedGoals.revision(MotivatedGoals.SELF, MotivatedGoals.ref(9), replacement);
            var sameSource = new MotivatedGoals.Seen(action.speaker(), Channel.INTERNAL, action.claim(), action.context());
            var cue = input(9, clock(6), sameSource);
            check(cue.receipts().get(0).context() instanceof Clock, "revision follows clock");
            var result = IssuedIntent.step(prior, cue);
            check(result.proposal().isEmpty() && result.mind().motivation().clock().orElseThrow().basis()
                    .equals(MotivatedGoals.ref(9)), "disputed clock advances historical horizon only");
            var repeat = IssuedIntent.step(result.mind(), input(10, clock(6)));
            check(repeat.proposal().isEmpty(), "equal clock cannot retry a disputed departure");
            check(IssuedIntent.step(repeat.mind(), input(11, clock(7))).proposal().isPresent(), "later slot still issues");
        }
        var speaker = new Principal(PrincipalKind.HUMAN, "zzz");
        var mismatch = MotivatedGoals.revision(speaker, MotivatedGoals.ref(9), null);
        var foreign = new MotivatedGoals.Seen(speaker, Channel.INTERNAL, mismatch.claim(), mismatch.context());
        check(IssuedIntent.step(prior, input(9, clock(6), foreign)).proposal().isPresent(), "foreign dispute");
    }

    private static void ambiguity() {
        var prior = MotivatedGoals.day(6);
        var assurance = MotivatedGoals.appeal(Kind.MANAGE_UNAIDED);
        var old = assurance.claim();
        var another = new PresentedClaim(old.claimClass(), old.claim(), new ClaimPosition("c"), old.relation(), old.speech());
        var two = MotivatedGoals.step(prior, new MotivatedGoals.Seen(assurance.speaker(),
                assurance.channel(), another, assurance.context()));
        var heard = MotivatedGoals.step(two, REQUEST);
        check(heard.goalOptions().goals().stream().filter(g -> g.key().need() instanceof GoalOptions.AnswerRequest)
                .count() == 2, "one request opens two eligible episodes");
        check(IssuedIntent.step(heard, input(9, clock(6))).proposal().isEmpty(), "same request and destination defer");
        var later = MotivatedGoals.step(prior, MotivatedGoals.notice(6));
        var tied = MotivatedGoals.step(later, REQUEST, MotivatedGoals.ack(7));
        check(IssuedIntent.step(tied, input(9, clock(6))).proposal().isEmpty(), "equal acquisition revision");
    }

    private static MindState converging(Principal first, Principal last) {
        var old = MotivatedGoals.step(MotivatedGoals.birth(), MotivatedGoals.seen(first, PresentedContext.NONE));
        var mind = MotivatedGoals.step(MotivatedGoals.step(old, MotivatedGoals.notice(6)), MotivatedGoals.ack(2));
        for (int i = 4; i <= 64; i++)
            mind = MotivatedGoals.step(mind, MotivatedGoals.seen(i == 64 ? last : MotivatedGoals.WORK, PresentedContext.NONE));
        return mind;
    }

    private static void convergence() {
        var left = converging(MotivatedGoals.WORK, MotivatedGoals.FRIEND);
        var right = converging(MotivatedGoals.FRIEND, MotivatedGoals.FRIEND);
        var survivor = converging(MotivatedGoals.FRIEND, MotivatedGoals.WORK);
        var cue = input(65, clock(6));
        var a = IssuedIntent.step(left, cue);
        var b = IssuedIntent.step(right, cue);
        byte[] packet = a.proposal().orElseThrow().canonicalBytes();
        check(!left.equals(right) && Arrays.equals(a.mind().canonicalBytes(), b.mind().canonicalBytes()), "eviction convergence");
        check(Arrays.equals(packet, IssuedIntent.restoreIssued(packet, right, cue).canonicalBytes()), "equal rederived bytes");
        refused(() -> IssuedIntent.restoreIssued(packet, survivor, cue), "surviving changed trace");
        var one = new IntentPhase.Transition(left, cue);
        var two = new IntentPhase.Transition(right, cue);
        refused(() -> IntentPhase.batch(65, List.of(one, two)), "conflicting pair even when decisions converge");
        check(IntentPhase.batch(65, List.of(one, one)).rows().size() == 1, "exact duplicate transition");
    }

    private static void provisionalActs() {
        var noticed = MotivatedGoals.step(MotivatedGoals.birth(), MotivatedGoals.notice(6));
        var transition = new IntentPhase.Transition(noticed, input(2, MotivatedGoals.ack(1)));
        var onlyAck = IntentPhase.batch(2, List.of(transition));
        check(onlyAck.rows().size() == 1 && onlyAck.proposals().isEmpty(), "ACK-only phase");
        var next = IssuedIntent.step(onlyAck.rows().get(0).mind(), input(3, clock(6)));
        check(next.proposal().isPresent() && IssuedIntent.step(noticed, input(3, clock(6))).proposal().isEmpty(),
                "updated mind enables next commute");
        var empty = IntentPhase.batch(4, List.of(new IntentPhase.Transition(next.mind(), input(4))));
        check(empty.rows().get(0).mind() == next.mind() && empty.proposals().isEmpty(), "empty-input resident remains");
        check(IntentPhase.batch(4, List.of()).rows().isEmpty(), "empty roster");
        refused(() -> IntentPhase.batch(3, List.of(transition)), "mismatched phase tick");
    }

    private static PerceptInputs.MindInput one(Subject resident, long tick, Principal source, PresentedContext context) {
        var receipt = new PerceptReceipt(new CausalId.Percept(tick, 0), resident, Channel.INTERNAL, new Payload("seen"),
                PresentedClaim.structured("report", "seen"), source, 0, Fidelity.FULL, context);
        return new PerceptInputs.MindInput(tick, resident, List.of(receipt));
    }

    private static IntentPhase.Transition resident(String name) {
        var subject = new Subject(name);
        var self = new Principal(PrincipalKind.HUMAN, name);
        var notice = one(subject, 1, MotivatedGoals.WORK, new Notice(subject, MotivatedGoals.WORK, MotivatedGoals.OFFICE, 6));
        var mind = MindReducer.reduce(MindState.initial(subject), notice);
        var ack = one(subject, 2, self, new Ack(notice.receipts().get(0).ref()));
        return new IntentPhase.Transition(MindReducer.reduce(mind, ack), one(subject, 3, self, new Clock(6)));
    }

    private static void scopedOrder() {
        var a = resident("a");
        var b = resident("b");
        var phase = IntentPhase.batch(3, List.of(b, a, b));
        var first = phase.proposals().get(0);
        var second = phase.proposals().get(1);
        var reverse = IntentPhase.batch(3, List.of(a, b));
        check(phase.rows().size() == 2 && phase.rows().get(0).mind().subject().equals(a.prior().subject()), "sorted minds");
        check(first.packet().id().equals(second.packet().id()) && first.packet().choice().equals(second.packet().choice())
                && first.packet().terms().compareTo(second.packet().terms()) < 0, "subject-scoped local zero IDs");
        for (int i = 0; i < 2; i++) check(Arrays.equals(phase.proposals().get(i).canonicalBytes(),
                reverse.proposals().get(i).canonicalBytes()), "order-independent phase bytes");
        refused(() -> IssuedIntent.restoreIssued(first.canonicalBytes(), b.prior(), b.input()), "foreign intent");
        refused(() -> new IntentPhase.Transition(a.prior(), b.input()), "foreign input");
    }

    private static IntentPacket resized(IntentPacket original, List<IntentPacket.Occurrence> table,
                                        int clock, IntentPurpose purpose, List<IntentPacket.Displaced> displaced) {
        return new IntentPacket(original.actor(), original.id(), original.choice(), original.revision(),
                original.stateCommitment(), original.slot(), original.target(), table, clock, purpose, displaced);
    }

    private static void forgedPossibilities() {
        var prior = MotivatedGoals.step(MotivatedGoals.day(6), REQUEST);
        var cue = input(8, clock(6));
        var chosen = IssuedIntent.step(prior, cue).proposal().orElseThrow().packet();
        var table = chosen.occurrences();
        var commute = new IntentPacket(SUBJECT, chosen.id(), chosen.choice(), chosen.revision(), chosen.stateCommitment(),
                6, MotivatedGoals.OFFICE, List.of(table.get(0), table.get(1), table.get(6)), 2,
                new IntentPurpose.Appointment(0, 1), List.of());
        byte[] forged = IntentPacketCodec.encode(commute);
        check(IntentPacketCodec.decode(forged).equals(commute), "well-shaped alternative for a genuinely reachable goal");
        refused(() -> IssuedIntent.restoreIssued(forged, prior, cue), "reachable alternative cannot choose itself");
        var h = (IntentPurpose.Assistance) chosen.purpose();
        var swapped = new IntentPurpose.Assistance(h.openingRevision(), h.openingSequence(), h.request(),
                h.assurance(), h.firstHelp(), h.secondHelp());
        var wrong = resized(chosen, table, chosen.clock(), swapped, chosen.displaced());
        refused(() -> IssuedIntent.restoreIssued(IntentPacketCodec.encode(wrong), prior, cue), "swapped role citations");
        var retired = MotivatedGoals.step(prior, MotivatedGoals.revision(MotivatedGoals.FRIEND, MotivatedGoals.ref(7), null));
        var changed = IssuedIntent.step(retired, input(9, clock(6)));
        check(changed.proposal().orElseThrow().packet().purpose() instanceof IntentPurpose.Appointment, "withdrawn request");
        refused(() -> IssuedIntent.restoreIssued(IntentPacketCodec.encode(chosen), retired, input(9, clock(6))), "retired basis");
    }

    private static void maximumFrame() {
        var mind = MotivatedGoals.day(6);
        for (int i = 1; i < IntentPacket.MAX_DISPLACED; i++) {
            mind = MotivatedGoals.step(mind, MotivatedGoals.notice(6));
            mind = MotivatedGoals.step(mind, MotivatedGoals.ack(mind.revision()));
        }
        var prior = MotivatedGoals.step(mind, REQUEST);
        var cue = input(prior.revision() + 1, clock(6));
        var issued = IssuedIntent.step(prior, cue).proposal().orElseThrow();
        var packet = issued.packet();
        check(packet.occurrences().size() == 67 && packet.displaced().size() == 31, "maximum role and cost table");
        check(packet.displaced().stream().allMatch(c -> c.place().equals(MotivatedGoals.OFFICE))
                && packet.purpose().reservation() == ((IntentPurpose.Assistance) packet.purpose()).request(),
                "all competing costs share the selected reservation");
        byte[] bytes = issued.canonicalBytes();
        check(bytes.length < IntentPacketCodec.MAX_BYTES && IntentPacketCodec.decode(bytes).equals(packet),
                "bounded maximum frame roundtrip");
        check(Arrays.equals(bytes, IssuedIntent.restoreIssued(bytes, prior, cue).canonicalBytes()), "maximum replay");
        refused(() -> IntentPacketCodec.decode(new byte[65537]), "oversized packet");
        refused(() -> IntentPacketCodec.decode(Arrays.copyOf(bytes, bytes.length + 1)), "trailing byte");
        for (int length = 0; length < bytes.length; length++) {
            byte[] cut = Arrays.copyOf(bytes, length);
            try { IntentPacketCodec.decode(cut); throw new AssertionError("truncation at " + length); }
            catch (IllegalArgumentException expected) { }
        }
        check(true, "every proper prefix rejected");
        var repeated = new ArrayList<>(packet.occurrences());
        repeated.set(1, repeated.get(0));
        refused(() -> resized(packet, repeated, packet.clock(), packet.purpose(), packet.displaced()), "duplicate occurrence");
        var missing = new ArrayList<>(packet.displaced());
        missing.remove(0);
        refused(() -> resized(packet, packet.occurrences(), packet.clock(), packet.purpose(), missing), "unused basis");
        Collections.reverse(missing);
        refused(() -> resized(packet, packet.occurrences(), packet.clock(), packet.purpose(), missing), "out-of-order costs");
        int count = 4 + 1 + SUBJECT.key().value().length() + 16 + 32 + 1 + 1 + packet.target().key().value().length() + 8;
        byte[] excessive = bytes.clone();
        excessive[count] = 68;
        refused(() -> IntentPacketCodec.decode(excessive), "occurrence count before allocation");
        byte[] badRole = bytes.clone();
        badRole[count + 1 + 24 * 67] = (byte) 200;
        refused(() -> IntentPacketCodec.decode(badRole), "clock index outside table");
    }

    private static void competition() {
        var early = MotivatedGoals.step(MotivatedGoals.day(6), MotivatedGoals.notice(6));
        var appointments = MotivatedGoals.step(early, MotivatedGoals.ack(7));
        check(IssuedIntent.step(appointments, input(9, clock(6))).proposal().isEmpty(), "two appointments defer");
        var help = MotivatedGoals.step(appointments, REQUEST);
        check(IssuedIntent.step(help, input(10, clock(6))).proposal().orElseThrow().packet().displaced().size() == 2,
                "one help episode cites every competing appointment");
        var compatible = MotivatedGoals.seen(MotivatedGoals.WORK, new Notice(SUBJECT, MotivatedGoals.WORK, MotivatedGoals.HOME, 6));
        var both = MotivatedGoals.step(MotivatedGoals.day(6), compatible);
        both = MotivatedGoals.step(MotivatedGoals.step(both, MotivatedGoals.ack(7)), REQUEST);
        check(both.goalOptions().goals().size() == 3 && IssuedIntent.step(both, input(10, clock(6))).proposal().isEmpty(),
                "an additional compatible appointment defeats interruption");
        var before = MotivatedGoals.step(MotivatedGoals.day(6), REQUEST);
        var after = MotivatedGoals.step(MotivatedGoals.step(before, MotivatedGoals.notice(6)), MotivatedGoals.ack(8));
        check(IssuedIntent.step(after, input(10, clock(6))).proposal().isEmpty(), "later agreement defeats interruption");
        check(IssuedIntent.step(after, input(10, clock(8))).proposal().isEmpty(), "jump past all due slots");
        var sole = MotivatedGoals.step(MotivatedGoals.day(9), REQUEST);
        check(IssuedIntent.step(sole, input(8, clock(6))).proposal().orElseThrow().packet().displaced().isEmpty(),
                "single help reservation issues without an invented cost");
    }

    public static void main(String[] args) {
        matrix.Streams.utf8();
        if (args.length != 0) {
            System.err.println("FATAL unknown argument: " + args[0]);
            System.exit(Probes.Outcome.REFUSED.code());
        }
        day();
        rolesAndRestore();
        hiddenTwins();
        clockDisputes();
        ambiguity();
        convergence();
        provisionalActs();
        scopedOrder();
        forgedPossibilities();
        maximumFrame();
        competition();
        Probes.leave("VERDICT WITNESSED_INTENTS_HELD cases=" + cases + " cases_none=" + (cases == 0 ? 1 : 0), cases > 0);
    }
}
