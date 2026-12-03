import matrix.core.Geo;
import matrix.core.Position;

public final class GeoContract {
    public static void main(String[] args) {
        checkDistSqAndPositionEquivalence();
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
}
