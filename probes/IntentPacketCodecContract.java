import matrix.causal.IntentPacketCodec;

public final class IntentPacketCodecContract {
    public static void main(String[] args) {
        checkOversizedFrameRejected();
        checkUnknownFrameMagicRejected();
        checkTruncatedFrameRejected();
        System.out.println("PASS IntentPacketCodecContract");
    }

    private static void checkTruncatedFrameRejected() {
        byte[] truncated = new byte[] { 0x49, 0x54 };
        try {
            IntentPacketCodec.decode(truncated);
            throw new AssertionError("truncated frame must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void checkUnknownFrameMagicRejected() {
        byte[] badMagic = new byte[] { 0x00, 0x00, 0x00, 0x00 };
        try {
            IntentPacketCodec.decode(badMagic);
            throw new AssertionError("unknown frame magic must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void checkOversizedFrameRejected() {
        byte[] oversized = new byte[IntentPacketCodec.MAX_BYTES + 1];
        try {
            IntentPacketCodec.decode(oversized);
            throw new AssertionError("oversized frame must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }
}
