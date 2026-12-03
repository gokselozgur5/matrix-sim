import matrix.core.Config;

public final class ConfigContract {
    public static void main(String[] args) {
        checkWorldAndContactConstants();
        checkPopulationAndSpeedInvariants();
        System.out.println("PASS ConfigContract");
    }

    private static void checkPopulationAndSpeedInvariants() {
        if (Config.BLUE_START <= 0 || Config.RED_START <= 0 || Config.AGENT_START <= 0) {
            throw new AssertionError("starting counts must be positive");
        }
        if (Config.BLUE_SPEED_CM >= Config.RED_SPEED_CM || Config.RED_SPEED_CM >= Config.AGENT_SPEED_CM) {
            throw new AssertionError("speed hierarchy must hold: BLUE < RED < AGENT");
        }
        if (Config.ONE_SPEED_CM < Config.AGENT_SPEED_CM) {
            throw new AssertionError("ONE_SPEED_CM must be at least AGENT_SPEED_CM");
        }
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
