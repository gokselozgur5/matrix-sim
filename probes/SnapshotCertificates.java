import matrix.Simulation;
import matrix.core.Snapshot;
import matrix.core.World;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Checks the public factory and the live snapshot against the emitted digest (#794). */
public final class SnapshotCertificates {
    private static final int DIGEST_TICK = 100;

    public static void main(String[] args) throws Exception {
        matrix.Streams.utf8();
        ByteArrayOutputStream events = new ByteArrayOutputStream();
        Simulation sim = new Simulation(42, events, null);
        sim.run(DIGEST_TICK);
        Snapshot snapshot = sim.snapshotNow();
        String sha = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(snapshot.bytes()));
        String line = "DIGEST tick=" + DIGEST_TICK + " sha=" + sha;
        boolean matchesDigest = snapshot.tick() == DIGEST_TICK
                && sha.equals(snapshot.sha256Hex())
                && events.toString(StandardCharsets.UTF_8).lines().anyMatch(line::equals);
        System.out.println(snapshot.format());
        boolean shortFactory = reportWorldOnlyFactory(sim, snapshot);
        Probes.leave("VERDICT SNAPSHOT_CERTIFICATES short_factory=" + shortFactory
                + " matches_digest=" + matchesDigest, !shortFactory && matchesDigest);
    }

    private static boolean reportWorldOnlyFactory(Simulation sim, Snapshot canonical)
            throws ReflectiveOperationException {
        try {
            Snapshot partial = (Snapshot) Snapshot.class.getMethod("of", World.class)
                    .invoke(null, Probes.world(sim));
            System.out.println("WORLD_ONLY_CERTIFICATE " + partial.format()
                    + " first_difference=" + partial.firstDifference(canonical));
            return true;
        } catch (NoSuchMethodException absent) {
            return false;
        }
    }

    private SnapshotCertificates() {}
}
