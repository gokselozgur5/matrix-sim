package matrix.causal;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import matrix.causal.CausalRecord.*;

/** Canonical big-endian witnessed departure frame. Both subject-local IDs use the header tick and sequence zero. */
public final class IntentPacketCodec {
    private static final int FRAME_V1 = 0x49545001;
    private static final int TRAVEL_TO = 1;
    public static final int MAX_BYTES = 64 * 1024;

    public static byte[] encode(IntentPacket packet) {
        ByteBuffer out = ByteBuffer.allocate(256 + 24 * packet.occurrences().size() + 73 * packet.displaced().size());
        out.putInt(FRAME_V1);
        word(out, packet.actor().key());
        out.putLong(packet.id().tick()).putLong(packet.revision());
        out.put(HexFormat.of().parseHex(packet.stateCommitment()));
        out.put((byte) TRAVEL_TO);
        word(out, packet.target().key());
        out.putLong(packet.slot()).put((byte) packet.occurrences().size());
        for (var occurrence : packet.occurrences()) {
            var percept = occurrence.percept().id();
            out.putLong(percept.tick()).putInt(percept.sequence());
            out.putLong(occurrence.memory().revision()).putInt(occurrence.memory().sequence());
        }
        out.put((byte) packet.clock());
        if (packet.purpose() instanceof IntentPurpose.Assistance help)
            out.put((byte) 2).putLong(help.openingRevision()).putInt(help.openingSequence());
        else out.put((byte) 1);
        for (int role : packet.purpose().basis()) out.put((byte) role);
        out.put((byte) packet.displaced().size());
        for (var cost : packet.displaced()) {
            word(out, cost.place().key());
            out.put((byte) cost.appointment().notice()).put((byte) cost.appointment().ack());
        }
        return Arrays.copyOf(out.array(), out.position());
    }

    private static void word(ByteBuffer out, Symbol symbol) {
        byte[] bytes = symbol.value().getBytes(StandardCharsets.US_ASCII);
        out.put((byte) bytes.length).put(bytes);
    }

    private IntentPacketCodec() {}
}
