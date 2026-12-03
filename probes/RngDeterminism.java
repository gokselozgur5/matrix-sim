import java.util.Arrays;
import java.util.List;
import matrix.core.Rng;

public final class RngDeterminism {
    public static void main(String[] args) {
        checkReplay();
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
}
