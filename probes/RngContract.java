import matrix.core.Rng;

public final class RngContract {
    public static void main(String[] args) {
        checkSeedAndDraws();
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
}
