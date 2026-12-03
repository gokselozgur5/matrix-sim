import java.util.Arrays;
import java.util.List;
import matrix.core.Rng;

public final class RngDeterminism {
    public static void main(String[] args) {
        checkReplay();
        checkNextLong();
        checkShuffleAndChance();
        System.out.println("PASS RngDeterminism");
    }

    private static void checkReplay() {
        Rng a = new Rng(42L);
        Rng b = new Rng(42L);
        if (a.seed() != 42L) throw new AssertionError("seed mismatch");
        for (int i = 0; i < 16; i++) {
            if (a.nextInt(100) != b.nextInt(100)) throw new AssertionError("replay diverged");
            if (a.nextInt(10, 20) != b.nextInt(10, 20)) throw new AssertionError("range replay diverged");
        }
        if (a.draws() != 32L || b.draws() != 32L) throw new AssertionError("draw count mismatch");
    }

    private static void checkNextLong() {
        Rng r = new Rng(99L);
        long pow2 = r.nextLong(16L);
        long nonPow2 = r.nextLong(17L);
        if (pow2 < 0 || pow2 >= 16L || nonPow2 < 0 || nonPow2 >= 17L) {
            throw new AssertionError("nextLong out of range");
        }
        try {
            r.nextLong(0L);
            throw new AssertionError("expected IllegalArgumentException for zero bound");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void checkShuffleAndChance() {
        List<Integer> xs = Arrays.asList(1, 2, 3, 4, 5);
        List<Integer> ys = Arrays.asList(1, 2, 3, 4, 5);
        new Rng(7L).shuffle(xs);
        new Rng(7L).shuffle(ys);
        if (!xs.equals(ys)) throw new AssertionError("shuffle replay diverged");
        Rng r = new Rng(7L);
        if (r.chance(0.0) || !r.chance(1.0)) throw new AssertionError("chance edge failed");
    }
}
