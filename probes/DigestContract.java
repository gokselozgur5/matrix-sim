import matrix.causal.CausalId;
import matrix.core.Digest;

public final class DigestContract {
    public static void main(String[] args) {
        checkDigestFormat();
        checkCausalIdRoundTrip();
        checkCausalIdOrdering();
        checkMalformedSpellings();
        System.out.println("PASS DigestContract");
    }

    private static void checkDigestFormat() {
        Digest d = new Digest(42L, "deadbeef");
        if (!"DIGEST tick=42 sha=deadbeef".equals(d.format())) {
            throw new AssertionError("unexpected digest format: " + d.format());
        }
    }

    private static void checkCausalIdRoundTrip() {
        CausalId.Percept id = new CausalId.Percept(10L, 3);
        CausalId parsed = CausalId.parse("percept/10/3;");
        if (!id.equals(parsed)) {
            throw new AssertionError("CausalId round-trip mismatch: " + parsed);
        }
    }

    private static void checkCausalIdOrdering() {
        CausalId.Intent a = new CausalId.Intent(5L, 1);
        CausalId.Intent b = new CausalId.Intent(5L, 2);
        CausalId.Intent c = new CausalId.Intent(6L, 0);
        if (a.compareTo(b) >= 0 || b.compareTo(c) >= 0) {
            throw new AssertionError("CausalId ordering must follow (tick, sequence)");
        }
    }

    private static void checkMalformedSpellings() {
        boolean rejected = false;
        try {
            CausalId.parse("unknown/1/0;");
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("unknown domain must be rejected");
    }
}
