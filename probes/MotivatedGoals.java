import java.util.*;
import matrix.causal.CausalId.Percept;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext;
import matrix.causal.PresentedContext.*;
import matrix.realworld.*;

public final class MotivatedGoals {
    static final Subject SUBJECT = new Subject("resident");
    static final Principal SELF = new Principal(PrincipalKind.HUMAN, SUBJECT.key());
    static final Principal FRIEND = new Principal(PrincipalKind.HUMAN, "friend");
    static final Principal WORK = new Principal(PrincipalKind.INSTITUTION, "work");
    static final Principal OFFICE = new Principal(PrincipalKind.PLACE, "office");
    static final Principal HOME = new Principal(PrincipalKind.PLACE, "friend-home");
    private static int cases;

    record Seen(Principal speaker, Channel channel, PresentedClaim claim, PresentedContext context) {}

    static Seen seen(Principal speaker, PresentedContext context) {
        boolean presence = context instanceof PresentedContext.Presence;
        var claim = new PresentedClaim(ClaimClass.STRUCTURED, new ClaimKey("question"),
                new ClaimPosition(context.kind() == PresentedContext.Kind.MANAGE_UNAIDED ? "a" : "b"),
                presence ? RelationMode.EXCLUSIVE_ALTERNATIVES : RelationMode.UNSPECIFIED, Speech.assertion());
        return new Seen(speaker, speaker.equals(SELF) ? Channel.INTERNAL : Channel.TEXT, claim, context);
    }

    static Seen revision(Principal speaker, PerceptRef ref, String corrected) {
        var speech = new Speech(corrected == null ? Act.WITHDRAW : Act.RECALL_CORRECTION,
                Optional.of(ref), Optional.ofNullable(corrected).map(ClaimPosition::new));
        return new Seen(speaker, Channel.TEXT, new PresentedClaim(ClaimClass.STRUCTURED, new ClaimKey("revision"),
                new ClaimPosition("revision"), RelationMode.UNSPECIFIED, speech), PresentedContext.NONE);
    }

    static Optional<ReceiptAudit> project(long tick, int sequence, Seen seen, Principal actual, boolean occluded) {
        return project(tick, sequence, seen, actual, occluded, new Fact(new Symbol("fixture"), new Payload("visible")));
    }

    static Optional<ReceiptAudit> project(long tick, int sequence, Seen seen, Principal actual, boolean occluded,
                                         Fact hidden) {
        Payload shown = new Payload("visible");
        var truth = new TruthEntry(tick, sequence, SELF, hidden, actual);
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

    static MindState step(MindState prior, Seen... seen) {
        long tick = prior.revision() + 1;
        var audit = new ArrayList<ReceiptAudit>();
        for (int i = 0; i < seen.length; i++) audit.add(project(tick, i, seen[i], seen[i].speaker, false).orElseThrow());
        return MindReducer.reduce(prior, matrix.causal.PerceptInputs.allocate(tick, SUBJECT, audit).input());
    }

    static Seen notice(long slot) { return seen(WORK, new Notice(SUBJECT, WORK, OFFICE, slot)); }
    static Seen ack(long tick) { return seen(SELF, new Ack(ref(tick))); }
    static PerceptRef ref(long tick) { return new PerceptRef(SUBJECT, new Percept(tick, 0)); }
    static MindState birth() { return MindState.initial(SUBJECT); }
    static Seen appeal(PresentedContext.Kind kind) { return seen(FRIEND, new Presence(kind, SUBJECT, HOME, 6)); }
    static MindState day(long workSlot) {
        MindState mind = step(step(step(birth(), seen(SELF, new Clock(4))), notice(workSlot)), ack(2));
        mind = step(step(mind, seen(SELF, new Help(SELF, FRIEND))), seen(SELF, new Help(FRIEND, SELF)));
        return step(mind, appeal(PresentedContext.Kind.MANAGE_UNAIDED));
    }
    private static void check(boolean success, String why) {
        cases++;
        if (!success) throw new AssertionError(why);
    }

    private static void ordinaryDay() {
        var prior = day(6);
        var request = appeal(PresentedContext.Kind.REQUEST_PRESENCE);
        var withheld = project(7, 0, request, FRIEND, true).stream().toList();
        var occluded = MindReducer.reduce(prior, matrix.causal.PerceptInputs.allocate(7, SUBJECT, withheld).input());
        check(occluded == prior && occluded.goalOptions().goals().size() == 1, "occlusion preserves the commute");
        var delivered = step(prior, request);
        var goals = delivered.goalOptions().goals();
        check(goals.size() == 2 && goals.get(0).key().kind() == GoalOptions.GoalKind.KEEP_APPOINTMENT
                && goals.get(1).key().kind() == GoalOptions.GoalKind.ANSWER_IN_PERSON, "both alternatives");
        check(goals.get(0).basis().equals(List.of(ref(2), ref(3)))
                && goals.get(1).basis().equals(List.of(ref(6), ref(7), ref(4), ref(5))), "exact lived bases");
        for (var goal : goals) check(goal.costs().size() == 2
                && goal.costs().get(1) instanceof GoalOptions.CompetingPresence, "cited competing cost");
        var independent = step(day(8), request).goalOptions().goals();
        check(independent.size() == 2 && independent.stream().allMatch(g -> g.costs().size() == 1), "cost independence");
        check(step(day(6), request).equals(delivered), "identical branch replay");
    }

    private static MindState noise(MindState mind, int count) {
        for (int i = 0; i < count; i++) mind = step(mind, seen(WORK, PresentedContext.NONE));
        return mind;
    }

    private static void acquisitions() {
        var bare = step(birth(), notice(6));
        check(bare.goalOptions().needs().size() == 1 && bare.goalOptions().goals().isEmpty(), "unilateral notice");
        check(step(bare, seen(WORK, new Ack(ref(1)))).motivation().rows().isEmpty(), "external claimed agreement");
        var old = noise(bare, 64);
        check(step(old, ack(1)).goalOptions().needs().isEmpty(), "forgotten unacknowledged notice");
        var pending = noise(bare, 63);
        var withdraw = revision(WORK, ref(1), null);
        var lateInBatch = new Seen(WORK, Channel.INTERNAL, withdraw.claim, withdraw.context);
        var cancelled = step(pending, ack(1), lateInBatch);
        check(cancelled.history().get(62).interpretation().context() instanceof Ack
                && cancelled.history().get(63).interpretation().presentedClaim().speech().act() == Act.WITHDRAW,
                "ACK evicts oldest notice before exact withdrawal");
        check(cancelled.motivation().rows().isEmpty(), "withdrawal finds provisional evicted basis");
        Principal otherWork = new Principal(PrincipalKind.INSTITUTION, "other-work");
        check(step(pending, ack(1), new Seen(otherWork, Channel.INTERNAL, withdraw.claim, withdraw.context))
                .motivation().rows().size() == 1, "wrong source preserves pending agreement");
        var stillVisible = step(step(step(bare, ack(1)), withdraw), ack(1));
        check(stillVisible.motivation().rows().isEmpty(), "fresh ACK cannot revive a retired retained notice");
        var original = day(6);
        var evicted = noise(original, 65);
        check(evicted.motivation().equals(original.motivation())
                && evicted.goalOptions().equals(original.goalOptions()), "65 receipts preserve acquired values");
        var repeated = step(evicted, ack(2));
        check(repeated.motivation().rows().equals(evicted.motivation().rows()), "repeat cannot replace witnesses");
        var wrong = step(repeated, revision(FRIEND, ref(3), null));
        check(wrong.motivation().rows().equals(repeated.motivation().rows()), "wrong source preserves evicted basis");
        var restored = MindState.fromCanonicalBytes(evicted.canonicalBytes());
        check(Arrays.equals(restored.canonicalBytes(), evicted.canonicalBytes()), "exact evicted V5");
        var retired = step(evicted, revision(SELF, ref(3), "changed"));
        check(retired.goalOptions().goals().isEmpty() && retired.motivation().rows().size() == 1,
                "correction retires only dependent acquisition after eviction");
        check(step(restored, revision(SELF, ref(3), "changed")).equals(retired), "restored next correction");
        check(step(retired, ack(2)).goalOptions().goals().isEmpty(), "new ACK cannot use evicted old notice");
    }

    private static void expiryAndCapacity() {
        var prior = step(day(6), appeal(PresentedContext.Kind.REQUEST_PRESENCE));
        var retiredClock = step(noise(prior, 65), revision(SELF, ref(1), null));
        check(retiredClock.motivation().clock().equals(prior.motivation().clock()), "past observation survives withdrawal");
        check(step(retiredClock, seen(SELF, new Clock(4))).motivation().clock().equals(prior.motivation().clock()),
                "equal reading retains first witness");
        var at = step(retiredClock, seen(SELF, new Clock(6)));
        check(at.goalOptions().goals().size() == 2, "slot still open at its start");
        var elapsed = step(at, seen(SELF, new Clock(7)));
        check(elapsed.goalOptions().goals().isEmpty() && elapsed.journal().active().size() == 1,
                "expiry suppresses goals without epistemic discharge");
        var disputed = step(elapsed, revision(SELF, ref(elapsed.revision()), "earlier"));
        var earlier = step(disputed, seen(SELF, new Clock(3)));
        check(earlier.motivation().clock().equals(elapsed.motivation().clock()), "correction cannot rewind perceived time");
        var stale = step(earlier, notice(6));
        check(step(stale, ack(stale.revision())).goalOptions().goals().isEmpty(), "expired notice cannot acquire");
        var full = birth();
        for (int i = 0; i < 31; i++) {
            var entered = step(full, notice(6));
            full = step(entered, ack(entered.revision()));
        }
        var next = step(step(full, notice(7)), notice(8));
        Seen a = ack(next.revision() - 1), b = ack(next.revision());
        var blocked = step(next, a, b);
        check(blocked.motivation().rows().size() == 31 && blocked.motivation().disposition()
                == MindState.Overflow.CAPACITY_BLOCKED, "31 plus two refuses both");
        check(noise(blocked, 1).motivation().rows().equals(full.motivation().rows()), "no implicit retry");
        var freed = step(next, a, b, revision(SELF, ref(2), null));
        check(freed.motivation().rows().size() == 32 && freed.motivation().disposition() == MindState.Overflow.NONE,
                "retirement frees room for the whole batch");
        var freedByClock = step(next, a, b, seen(SELF, new Clock(7)));
        check(freedByClock.motivation().rows().size() == 2, "expiry frees appointments before settlement");
    }

    private static MindState.MemoryTrace relocate(MindState.MemoryTrace old, PerceptRef ref, PresentedContext context) {
        var v = old.interpretation();
        return new MindState.MemoryTrace(old.id(), ref, new MindState.InterpretationV1(v.channel(), v.presentedContent(),
                v.perceivedSource(), v.uncertaintyBasisPoints(), v.presentedFidelity(), v.status(), v.presentedClaim(), context));
    }

    private static void refused(Runnable attempt, String reason) {
        try { attempt.run(); }
        catch (IllegalArgumentException expected) { check(true, reason); return; }
        check(false, reason);
    }

    private static void carriedChronology() {
        var state = noise(step(step(birth(), notice(6)), ack(1)), 65);
        var row = state.motivation().rows().get(0);
        var shifted = new Motivation.Row(relocate(row.first(), ref(1000), row.first().interpretation().context()),
                relocate(row.second(), ref(1001), new Ack(ref(1000))));
        refused(() -> new MindState(SUBJECT, state.revision(), state.history(), state.overflow(), state.journal(),
                new Motivation(List.of(shifted), Optional.empty(), MindState.Overflow.NONE)),
                "old acquired memories cannot cite perceptions after later retained narrative");
    }

    private static void situatedBoundaries() {
        Seen assurance = appeal(PresentedContext.Kind.MANAGE_UNAIDED);
        Seen request = appeal(PresentedContext.Kind.REQUEST_PRESENCE);
        var unfamiliar = step(step(birth(), assurance), request);
        check(unfamiliar.goalOptions().needs().size() == 1 && unfamiliar.goalOptions().goals().isEmpty(),
                "request need is independent of reciprocity");
        var thirdParty = new Seen(FRIEND, Channel.TEXT, assurance.claim, PresentedContext.NONE);
        var generic = step(step(day(6), new Seen(FRIEND, Channel.TEXT, request.claim, PresentedContext.NONE)), thirdParty);
        check(step(generic, request).goalOptions().goals().size() == 1, "generic RETAIN cannot acquire typed opening anchors");
        var stranger = new Principal(PrincipalKind.HUMAN, "other-person");
        check(step(day(6), new Seen(stranger, Channel.TEXT, request.claim, request.context)).goalOptions().goals().size() == 1,
                "unrelated speaker cannot qualify");
        var wrong = new Presence(PresentedContext.Kind.REQUEST_PRESENCE, new Subject("other"), HOME, 6);
        check(step(day(6), seen(FRIEND, wrong)).goalOptions().goals().size() == 1, "overheard request");
        var corrected = step(step(day(6), request), revision(FRIEND, ref(7), "another"));
        check(corrected.goalOptions().goals().size() == 1 && !corrected.journal().active().isEmpty(),
                "correction-only OPEN cannot inherit the retired request");
        var external = new Seen(SELF, Channel.TEXT, ack(1).claim, ack(1).context);
        check(step(step(birth(), notice(6)), external).motivation().rows().isEmpty(), "self spelling cannot supply private channel");
        var prior = day(6);
        var actualA = new Principal(PrincipalKind.MACHINE, "actual-a");
        var actualB = new Principal(PrincipalKind.MACHINE, "actual-b");
        var a = project(7, 0, request, actualA, false).orElseThrow();
        var b = project(7, 0, request, actualB, false).orElseThrow();
        var ia = matrix.causal.PerceptInputs.allocate(7, SUBJECT, List.of(a)).input();
        var ib = matrix.causal.PerceptInputs.allocate(7, SUBJECT, List.of(b)).input();
        check(!a.delivery().equals(b.delivery()) && ia.canonical().equals(ib.canonical()), "hidden-source twins at ingress");
        var left = MindReducer.reduce(prior, ia);
        byte[] beforeObservation = left.canonicalBytes();
        var observed = left.goalOptions();
        left.motivation().toString();
        var right = MindReducer.reduce(prior, ib);
        check(Arrays.equals(beforeObservation, left.canonicalBytes()) && Arrays.equals(beforeObservation, right.canonicalBytes())
                && observed.equals(right.goalOptions()), "observer and hidden-source independence");
    }

    private static int lastWord(byte[] frame, String text) {
        byte[] needle = text.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        for (int offset = frame.length - needle.length; offset >= 4; offset--) {
            if (java.nio.ByteBuffer.wrap(frame, offset - 4, 4).getInt() == needle.length
                    && Arrays.equals(frame, offset, offset + needle.length, needle, 0, needle.length)) return offset;
        }
        throw new AssertionError("missing framed word " + text);
    }

    private static void corruptSite(MindState state, String label) {
        byte[] bytes = state.canonicalBytes();
        bytes[lastWord(bytes, HOME.key().value())] = 'x';
        refused(() -> MindState.fromCanonicalBytes(bytes), label);
    }

    private static void boundariesAndCopies() {
        var delivered = step(day(6), appeal(PresentedContext.Kind.REQUEST_PRESENCE));
        corruptSite(delivered, "same percept has different typed site in narrative and OPEN");
        var closed = noise(step(delivered, revision(FRIEND, ref(7), null)), 65);
        corruptSite(closed, "typed site differs between surviving OPEN and CLOSE copies after eviction");
        refused(() -> new Notice(SUBJECT, WORK, HOME, Long.MAX_VALUE), "unrepresentable end of opportunity");
        refused(() -> new Help(SELF, SELF), "help requires two people");
        refused(() -> new Clock(-1), "negative perceived clock");
        refused(() -> new matrix.causal.PerceptReceipts.Presentation(new Percept(1, 0), 0,
                PresentedClaim.legacyUnclassified(), new Clock(4)), "legacy presentation cannot declare motivation context");

        var x = project(1, 0, notice(6), WORK, false).orElseThrow();
        var y = project(1, 1, notice(8), WORK, false).orElseThrow();
        var xy = matrix.causal.PerceptInputs.allocate(1, SUBJECT, List.of(x, y)).input();
        var yx = matrix.causal.PerceptInputs.allocate(1, SUBJECT, List.of(y, x)).input();
        check(xy.equals(yx) && xy.canonical().equals(yx.canonical())
                && ((Notice) xy.receipts().get(0).context()).slot() == 6, "canonical context-only allocation order");
        var conflict = project(1, 0, notice(8), WORK, false).orElseThrow();
        refused(() -> new matrix.causal.PerceptInputs.MindInput(1, SUBJECT, List.of(x.receipt(), conflict.receipt())),
                "same identity with different context is a conflict");
        var forged = delivered.canonicalBytes();
        int motivation = lastWord(forged, "NONE");
        java.nio.ByteBuffer.wrap(forged, motivation - 4, 4).putInt(Integer.MAX_VALUE);
        refused(() -> MindState.fromCanonicalBytes(forged), "hostile motivation disposition length");
    }

    private static void distinguish(PresentedContext left, PresentedContext right) {
        Seen seed = seen(SELF, left instanceof PresentedContext.Presence ? left : PresentedContext.NONE);
        Seen a = new Seen(SELF, Channel.INTERNAL, seed.claim, left);
        Seen b = new Seen(SELF, Channel.INTERNAL, seed.claim, right);
        var x = project(1, 0, a, SELF, false).orElseThrow();
        var y = project(1, 1, b, SELF, false).orElseThrow();
        var original = matrix.causal.PerceptInputs.allocate(1, SUBJECT, List.of(x, y)).input();
        var reversed = matrix.causal.PerceptInputs.allocate(1, SUBJECT, List.of(y, x)).input();
        var first = step(birth(), a);
        var second = step(birth(), b);
        check(left.compareTo(right) != 0 && original.equals(reversed)
                && !matrix.causal.PerceptInputs.allocate(1, SUBJECT, List.of(x)).input().canonical()
                .equals(matrix.causal.PerceptInputs.allocate(1, SUBJECT, List.of(y)).input().canonical())
                && !Arrays.equals(first.canonicalBytes(), second.canonicalBytes())
                && first.equals(MindState.fromCanonicalBytes(first.canonicalBytes()))
                && second.equals(MindState.fromCanonicalBytes(second.canonicalBytes())), "visible field " + left.kind());
    }

    private static void visibleFields() {
        Subject other = new Subject("another");
        Principal employer = new Principal(PrincipalKind.INSTITUTION, "another-work");
        Principal person = new Principal(PrincipalKind.HUMAN, other.key());
        var notice = new Notice(SUBJECT, WORK, OFFICE, 6);
        distinguish(PresentedContext.NONE, notice);
        distinguish(notice, new Notice(other, WORK, OFFICE, 6));
        distinguish(notice, new Notice(SUBJECT, employer, OFFICE, 6));
        distinguish(notice, new Notice(SUBJECT, WORK, HOME, 6));
        distinguish(notice, new Notice(SUBJECT, WORK, OFFICE, 7));
        distinguish(new Ack(ref(0)), new Ack(new PerceptRef(other, new Percept(0, 0))));
        distinguish(new Ack(ref(0)), new Ack(ref(1)));
        distinguish(new Ack(ref(0)), new Ack(new PerceptRef(SUBJECT, new Percept(0, 1))));
        distinguish(new Help(SELF, FRIEND), new Help(person, FRIEND));
        distinguish(new Help(SELF, FRIEND), new Help(SELF, person));
        var base = new Presence(PresentedContext.Kind.REQUEST_PRESENCE, SUBJECT, HOME, 6);
        distinguish(base, new Presence(PresentedContext.Kind.MANAGE_UNAIDED, SUBJECT, HOME, 6));
        distinguish(base, new Presence(base.kind(), other, HOME, 6));
        distinguish(base, new Presence(base.kind(), SUBJECT, OFFICE, 6));
        distinguish(base, new Presence(base.kind(), SUBJECT, HOME, 7));
        distinguish(new Clock(4), new Clock(5));
    }

    public static void main(String[] args) {
        matrix.Streams.utf8();
        if (args.length != 0) {
            System.err.println("FATAL unknown argument: " + args[0]);
            System.exit(Probes.Outcome.REFUSED.code());
        }
        ordinaryDay();
        acquisitions();
        expiryAndCapacity();
        carriedChronology();
        situatedBoundaries();
        boundariesAndCopies();
        visibleFields();
        Probes.leave("VERDICT MOTIVATED_GOALS_HELD cases=" + cases + " cases_none=" + (cases == 0 ? 1 : 0), cases > 0);
    }

    private MotivatedGoals() {}
}
