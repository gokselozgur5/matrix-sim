import matrix.core.Geo;

public final class GeoBounds {
    public static void main(String[] args) {
        checkDistSq();
        checkWithin();
        checkChebyshev();
        System.out.println("PASS GeoBounds");
    }

    private static void checkDistSq() {
        assertEq(0L, Geo.distSqCm(0, 0, 0, 0), "origin");
        assertEq(25L, Geo.distSqCm(0, 0, 3, 4), "3-4-5 triangle");
        long dx = (long) Integer.MAX_VALUE - Integer.MIN_VALUE;
        long expected = dx * dx;
        assertEq(expected, Geo.distSqCm(Integer.MIN_VALUE, 0, Integer.MAX_VALUE, 0), "no int overflow");
    }

    private static void checkWithin() {
        assertTrue(Geo.within(0, 0, 3, 4, 5), "exact radius");
        assertTrue(!Geo.within(0, 0, 3, 4, 4), "just outside");
        assertTrue(!Geo.within(0, 0, 0, 0, -1), "negative radius");
        assertTrue(Geo.withinSq(0, 0, 3, 4, 25L), "exact squared radius");
        assertTrue(!Geo.withinSq(0, 0, 0, 0, -1L), "negative squared radius");
    }

    private static void checkChebyshev() {
        assertEq(7L, Geo.chebyshevCm(1, 2, 8, 5), "chebyshev max axis");
        assertEq(7L, Geo.chebyshevCm(8, 5, 1, 2), "chebyshev symmetry");
        assertEq(Integer.MAX_VALUE, Geo.chebyshevCm(Integer.MIN_VALUE, 0, Integer.MAX_VALUE, 0), "chebyshev clamp");
    }

    private static void assertTrue(boolean cond, String label) {
        if (!cond) throw new AssertionError(label + ": expected true");
    }

    private static void assertEq(long expected, long actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
