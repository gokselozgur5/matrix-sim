package matrix.realworld;

import java.util.Arrays;
import java.util.Optional;
import matrix.causal.IntentPacket;
import matrix.causal.IntentPacketCodec;
import matrix.causal.PerceptInputs.MindInput;

/** A decision derived from a resident's current transition. Root validation owns its later disposition. */
public final class IssuedIntent {
    private final IntentPacket packet;

    private IssuedIntent(IntentPacket packet) { this.packet = packet; }

    @Override public boolean equals(Object other) {
        return other instanceof IssuedIntent issued && packet.equals(issued.packet);
    }

    @Override public int hashCode() { return Arrays.hashCode(canonicalBytes()); }

    public IntentPacket packet() { return packet; }
    public byte[] canonicalBytes() { return IntentPacketCodec.encode(packet); }

    public static final class Step {
        private final MindState mind;
        private final Optional<IssuedIntent> proposal;

        private Step(MindState mind, Optional<IssuedIntent> proposal) {
            this.mind = mind;
            this.proposal = proposal;
        }

        public MindState mind() { return mind; }
        public Optional<IssuedIntent> proposal() { return proposal; }
    }

    public static Step step(MindState prior, MindInput input) {
        MindState post = MindReducer.reduce(prior, input);
        var issued = Departure.choose(prior, post).map(decision -> new IssuedIntent(DeparturePacket.from(post, decision)));
        return new Step(post, issued);
    }

    public static IssuedIntent restoreIssued(byte[] bytes, MindState prior, MindInput input) {
        IntentPacket parsed = IntentPacketCodec.decode(bytes);
        IssuedIntent expected = step(prior, input).proposal().orElseThrow(
                () -> new IllegalArgumentException("transition did not issue an intent"));
        if (!expected.packet.equals(parsed) || !Arrays.equals(bytes, expected.canonicalBytes()))
            throw new IllegalArgumentException("intent differs from current decision");
        return expected;
    }
}
