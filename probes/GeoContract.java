import matrix.core.Geo;
import matrix.core.Position;

public final class GeoContract {
    public static void main(String[] args) {
        checkDistSqAndPositionEquivalence();
        checkWithinBounds();
        checkExtremeOverflowSafety();
        System.out.println("PASS GeoContract");
    }

    private static void checkDistSqAndPositionEquivalence() {
        Position a = new Position(100, -200);
        Position b = new Position(-300, 100);
        long expected = 400L * 400L + 300L * 300L;
        if (Geo.distSqCm(100, -200, -300, 100) != expected) {
            throw new AssertionError("unexpected distSqCm");
        }
        if (a.euclidSqCm(b) != expected) {
            throw new AssertionError("Position.euclidSqCm must match Geo.distSqCm");
        }
    }

    private static void checkWithinBounds() {
        if (Geo.within(0, 0, 0, 0, -1)) throw new AssertionError("negative radius must be false");
        if (!Geo.within(0, 0, 3, 4, 5)) throw new AssertionError("exact boundary must be within");
        if (Geo.within(0, 0, 3, 5, 5)) throw new AssertionError("outside radius must be false");
    }

    private static void checkExtremeOverflowSafety() {
        long d = Geo.distSqCm(Integer.MAX_VALUE, 0, Integer.MIN_VALUE, 0);
        if (d <= 0L) throw new AssertionError("distSqCm must widen before subtraction: " + d);
    }
}
