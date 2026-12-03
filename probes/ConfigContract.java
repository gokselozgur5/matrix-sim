import matrix.core.Config;

public final class ConfigContract {
    public static void main(String[] args) {
        checkWorldAndContactConstants();
        checkPopulationAndSpeedInvariants();
        checkTickCadenceAndResidueBounds();
        System.out.println("PASS ConfigContract");
    }

    private static void checkTickCadenceAndResidueBounds() {
        if (Config.ACCRUE_EVERY_TICKS <= 0 || Config.AWAKEN_EVERY_TICKS <= 0) {
            throw new AssertionError("tick cadences must be positive");
        }
        if (Config.RESIDUE_BLUE <= 0 || Config.RESIDUE_RED <= Config.RESIDUE_BLUE) {
            throw new AssertionError("residue hierarchy must hold: 0 < BLUE < RED");
        }
        if (Config.KID_SPIKE_DENOM <= 0 || (Config.KID_SPIKE_DENOM & (Config.KID_SPIKE_DENOM - 1)) != 0) {
            throw new AssertionError("KID_SPIKE_DENOM must be a positive power of two");
        }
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
