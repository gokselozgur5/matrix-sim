import java.util.ArrayList;
import java.util.List;
import matrix.core.Rng;

public final class RngContract {
    public static void main(String[] args) {
        checkSeedAndDraws();
        checkIntRangeAndPowerOfTwoLong();
        checkInvalidAndRejectionLong();
        checkDeterministicShuffle();
        System.out.println("PASS RngContract");
    }

    private static void checkSeedAndDraws() {
        Rng rng = new Rng(42L);
        if (rng.seed() != 42L) throw new AssertionError("expected seed 42");
        if (rng.draws() != 0L) throw new AssertionError("expected 0 initial draws");
        rng.chance(0.5);
        rng.nextInt(10);
        if (rng.draws() != 2L) throw new AssertionError("expected 2 draws, got " + rng.draws());
    }

    private static void checkIntRangeAndPowerOfTwoLong() {
        Rng rng = new Rng(99L);
        for (int i = 0; i < 64; i++) {
            int v = rng.nextInt(5, 10);
            if (v < 5 || v >= 10) throw new AssertionError("out of range: " + v);
            long l = rng.nextLong(16L);
            if (l < 0L || l >= 16L) throw new AssertionError("out of pow2 range: " + l);
        }
    }

    private static void checkInvalidAndRejectionLong() {
        Rng rng = new Rng(7L);
        boolean rejected = false;
        try {
            rng.nextLong(0L);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("expected IllegalArgumentException for bound <= 0");
        for (int i = 0; i < 32; i++) {
            long v = rng.nextLong(13L);
            if (v < 0L || v >= 13L) throw new AssertionError("out of rejection range: " + v);
        }
    }

    private static void checkDeterministicShuffle() {
        List<Integer> a = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
        List<Integer> b = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
        new Rng(1234L).shuffle(a);
        new Rng(1234L).shuffle(b);
        if (!a.equals(b)) throw new AssertionError("same seed must produce identical shuffle");
    }
}
