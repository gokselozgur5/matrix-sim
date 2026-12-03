import matrix.core.District;

public final class DistrictContract {
    public static void main(String[] args) {
        checkAxisBoundsValidation();
        checkValidBoundaryConstruction();
        checkGlitchBoundsAndIdentityFields();
        System.out.println("PASS DistrictContract");
    }

    private static void checkGlitchBoundsAndIdentityFields() {
        try {
            new District(2, "Z2", "BadGlitch", 100, 100, -5);
            throw new AssertionError("negative glitch must throw");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        District d = new District(3, "Z3", "SectorThree", 120, 340, 560);
        if (d.index() != 3 || !"Z3".equals(d.zoneName()) || !"SectorThree".equals(d.name())) {
            throw new AssertionError("district identity fields not preserved");
        }
    }

    private static void checkValidBoundaryConstruction() {
        District minD = new District(0, "Z0", "Min", District.AXIS_MIN, District.AXIS_MIN, District.AXIS_MIN);
        District maxD = new District(1, "Z1", "Max", District.AXIS_MAX, District.AXIS_MAX, District.AXIS_MAX);
        if (minD.density() != District.AXIS_MIN || maxD.glitch() != District.AXIS_MAX) {
            throw new AssertionError("boundary axis values not preserved");
        }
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
