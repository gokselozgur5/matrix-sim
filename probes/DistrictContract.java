import matrix.core.District;

public final class DistrictContract {
    public static void main(String[] args) {
        checkAxisBoundsValidation();
        System.out.println("PASS DistrictContract");
    }

    private static void checkAxisBoundsValidation() {
        try {
            new District(0, "Z0", "Alpha", -1, 500, 500);
            throw new AssertionError("negative density must throw");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            new District(0, "Z0", "Alpha", 500, District.AXIS_MAX + 1, 500);
            throw new AssertionError("wealth above AXIS_MAX must throw");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }
}
