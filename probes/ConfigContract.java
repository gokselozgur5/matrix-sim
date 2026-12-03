import matrix.core.Config;

public final class ConfigContract {
    public static void main(String[] args) {
        checkWorldAndContactConstants();
        System.out.println("PASS ConfigContract");
    }

    private static void checkWorldAndContactConstants() {
        if (Config.WORLD_W_CM <= 0 || Config.WORLD_H_CM <= 0) {
            throw new AssertionError("world dimensions must be positive");
        }
        if (Config.CONTACT_RADIUS_CM <= 0 || Config.CONTACT_RADIUS_CM >= Config.WORLD_H_CM) {
            throw new AssertionError("contact radius out of bounds");
        }
        if (Config.HASH_CELL_CM <= 0) {
            throw new AssertionError("hash cell size must be positive");
        }
    }
}
