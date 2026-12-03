import matrix.core.Geo;

public final class GeoBounds {
    public static void main(String[] args) {
        checkDistSq();
        System.out.println("PASS GeoBounds");
    }

    private static void checkDistSq() {
        assertEq(0L, Geo.distSqCm(0, 0, 0, 0), "origin");
        assertEq(25L, Geo.distSqCm(0, 0, 3, 4), "3-4-5 triangle");
        long dx = (long) Integer.MAX_VALUE - Integer.MIN_VALUE;
        long expected = dx * dx;
        assertEq(expected, Geo.distSqCm(Integer.MIN_VALUE, 0, Integer.MAX_VALUE, 0), "no int overflow");
    }

    private static void assertEq(long expected, long actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
