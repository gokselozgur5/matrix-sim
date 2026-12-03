import matrix.causal.CausalId;
import matrix.core.Digest;

public final class DigestContract {
    public static void main(String[] args) {
        checkDigestFormat();
        System.out.println("PASS DigestContract");
    }

    private static void checkDigestFormat() {
        Digest d = new Digest(42L, "deadbeef");
        if (!"DIGEST tick=42 sha=deadbeef".equals(d.format())) {
            throw new AssertionError("unexpected digest format: " + d.format());
        }
    }
}
