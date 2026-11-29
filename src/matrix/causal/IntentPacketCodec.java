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

    /** Parses untrusted terms; issuing or restoring a decision requires the resident transition. */
    public static IntentPacket decode(byte[] bytes) {
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("oversized intent frame");
        ByteBuffer in = ByteBuffer.wrap(bytes);
        try {
            if (in.getInt() != FRAME_V1) throw new IllegalArgumentException("unknown intent frame");
            var actor = new Subject(word(in));
            long tick = in.getLong(), revision = in.getLong();
            byte[] digest = new byte[32];
            in.get(digest);
            if (in.get() != TRAVEL_TO) throw new IllegalArgumentException("unknown requested act");
            var target = new Principal(PrincipalKind.PLACE, word(in));
            long slot = in.getLong();
            int size = count(in, 1, IntentPacket.MAX_OCCURRENCES, 24);
            var table = new java.util.ArrayList<IntentPacket.Occurrence>(size);
            for (int i = 0; i < size; i++)
                table.add(new IntentPacket.Occurrence(new PerceptRef(actor, new CausalId.Percept(in.getLong(), in.getInt())),
                        new MemoryRef(actor, in.getLong(), in.getInt())));
            int clock = Byte.toUnsignedInt(in.get());
            var goal = purpose(in);
            int conflicts = count(in, 0, IntentPacket.MAX_DISPLACED, 4);
            var displaced = new java.util.ArrayList<IntentPacket.Displaced>(conflicts);
            for (int i = 0; i < conflicts; i++)
                displaced.add(new IntentPacket.Displaced(new Principal(PrincipalKind.PLACE, word(in)), appointment(in)));
            if (in.hasRemaining()) throw new IllegalArgumentException("trailing intent bytes");
            return new IntentPacket(actor, new CausalId.Intent(tick, 0), new CausalId.Choice(tick, 0), revision,
                    HexFormat.of().formatHex(digest), slot, target, table, clock, goal, displaced);
        } catch (java.nio.BufferUnderflowException truncated) {
            throw new IllegalArgumentException("truncated intent frame", truncated);
        }
    }

    private static int count(ByteBuffer in, int min, int max, int minimumBytes) {
        int value = Byte.toUnsignedInt(in.get());
        if (value < min || value > max || value * minimumBytes > in.remaining())
            throw new IllegalArgumentException("invalid intent frame count");
        return value;
    }

    private static Symbol word(ByteBuffer in) {
        byte[] bytes = new byte[count(in, 1, 64, 1)];
        in.get(bytes);
        return new Symbol(new String(bytes, StandardCharsets.US_ASCII));
    }

    private static IntentPurpose.Appointment appointment(ByteBuffer in) {
        return new IntentPurpose.Appointment(Byte.toUnsignedInt(in.get()), Byte.toUnsignedInt(in.get()));
    }

    private static IntentPurpose purpose(ByteBuffer in) {
        return switch (in.get()) {
            case 1 -> appointment(in);
            case 2 -> new IntentPurpose.Assistance(in.getLong(), in.getInt(), Byte.toUnsignedInt(in.get()),
                    Byte.toUnsignedInt(in.get()), Byte.toUnsignedInt(in.get()), Byte.toUnsignedInt(in.get()));
            default -> throw new IllegalArgumentException("unknown intent purpose");
        };
    }

    private IntentPacketCodec() {}
}
