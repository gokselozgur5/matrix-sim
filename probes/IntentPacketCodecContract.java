import matrix.causal.IntentPacketCodec;

public final class IntentPacketCodecContract {
    public static void main(String[] args) {
        checkOversizedFrameRejected();
        System.out.println("PASS IntentPacketCodecContract");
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
