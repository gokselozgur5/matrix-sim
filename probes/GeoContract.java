import matrix.core.Geo;
import matrix.core.Position;

public final class GeoContract {
    public static void main(String[] args) {
        checkDistSqAndPositionEquivalence();
        checkWithinBounds();
        checkExtremeOverflowSafety();
        checkChebyshevClamping();
        checkZeroRadiusWithin();
        checkWithinSqNegativeAndBoundary();
        checkSymmetry();
        checkZeroDistanceSelf();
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
        long d = Geo.distSqCm(1_000_000_000, 0, -1_500_000_000, 0);
        if (d != 6_250_000_000_000_000_000L) {
            throw new AssertionError("distSqCm must widen before subtraction: " + d);
        }
    }

    private static void checkChebyshevClamping() {
        if (Geo.chebyshevCm(10, 20, -30, 5) != 40) throw new AssertionError("expected chebyshev 40");
        if (Geo.chebyshevCm(Integer.MAX_VALUE, 0, Integer.MIN_VALUE, 0) != Integer.MAX_VALUE) {
            throw new AssertionError("chebyshevCm must clamp to Integer.MAX_VALUE");
        }
    }

    private static void checkZeroRadiusWithin() {
        if (!Geo.within(7, -3, 7, -3, 0)) {
            throw new AssertionError("zero radius must include identical point");
        }
        if (Geo.within(7, -3, 8, -3, 0)) {
            throw new AssertionError("zero radius must exclude distinct point");
        }
    }

    private static void checkWithinSqNegativeAndBoundary() {
        if (Geo.withinSq(0, 0, 0, 0, -1L)) {
            throw new AssertionError("negative squared radius must be false");
        }
        if (!Geo.withinSq(0, 0, 3, 4, 25L)) {
            throw new AssertionError("exact squared radius must be true");
        }
        if (Geo.withinSq(0, 0, 3, 4, 24L)) {
            throw new AssertionError("below squared distance must be false");
        }
    }

    private static void checkSymmetry() {
        if (Geo.distSqCm(12, -34, -56, 78) != Geo.distSqCm(-56, 78, 12, -34)) {
            throw new AssertionError("distSqCm must be symmetric");
        }
        if (Geo.chebyshevCm(12, -34, -56, 78) != Geo.chebyshevCm(-56, 78, 12, -34)) {
            throw new AssertionError("chebyshevCm must be symmetric");
        }
    }

    private static void checkZeroDistanceSelf() {
        if (Geo.distSqCm(42, -99, 42, -99) != 0L) {
            throw new AssertionError("self distSqCm must be 0");
        }
        if (Geo.chebyshevCm(42, -99, 42, -99) != 0) {
            throw new AssertionError("self chebyshevCm must be 0");
        }
    }
}
