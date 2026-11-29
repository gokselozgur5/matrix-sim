package matrix.realworld;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import matrix.causal.CausalId;
import matrix.causal.IntentPacket;
import matrix.causal.IntentPurpose;
import matrix.realworld.GoalOptions.*;

final class DeparturePacket {
    static IntentPacket from(MindState post, Departure decision) {
        var evidence = new DepartureEvidence(post, decision);
        var clock = post.motivation().clock().orElseThrow();
        long tick = clock.basis().id().tick();
        Goal goal = decision.selected();
        IntentPurpose purpose;
        if (goal.key().need() instanceof AnswerRequest help) {
            var roles = goal.basis();
            purpose = new IntentPurpose.Assistance(help.opening().revision(), help.opening().sequence(),
                    evidence.index(roles.get(0)), evidence.index(roles.get(1)),
                    evidence.index(roles.get(2)), evidence.index(roles.get(3)));
        } else {
            purpose = appointment(evidence, goal);
        }
        var displaced = decision.displaced().stream().map(other -> new IntentPacket.Displaced(
                Departure.presence(other).place(), appointment(evidence, other))).toList();
        var reserved = Departure.presence(goal);
        return new IntentPacket(post.subject(), new CausalId.Intent(tick, 0), new CausalId.Choice(tick, 0),
                post.revision(), commitment(post), reserved.slot(), reserved.place(), evidence.table,
                evidence.index(clock.basis()), purpose, displaced);
    }

    private static IntentPurpose.Appointment appointment(DepartureEvidence evidence, Goal goal) {
        return new IntentPurpose.Appointment(evidence.index(goal.basis().get(0)), evidence.index(goal.basis().get(1)));
    }

    private static String commitment(MindState post) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update("matrix-sim/intent/post-mind/1".getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest.digest(post.canonicalBytes()));
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 unavailable", missing);
        }
    }

    private DeparturePacket() {}
}
