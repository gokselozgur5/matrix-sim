package matrix.core;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * The retained canonical byte stream of one tick (D-023 stage 3, crown
 * #179): the digestInto field-walk with values kept, plus tick, version
 * and its SHA-256. An equality certificate and a divergence microscope —
 * NOT a save-game: object resurrection is replay's job in the
 * coarse+seeded model (boot from genesis-of-epoch, re-execute).
 *
 * {@link #of} hashes the bytes it retains. The live digest and snapshot
 * agree when both walks receive the same segments in the same order.
 * {@link Writer} and {@link DigestCalculator} use the same tagged frames
 * from {@link StateFraming}.
 *
 * Content questions go through {@link #sha256Hex} and
 * {@link #firstDifference}; the record's own equals stays Java's
 * reference semantics for arrays — certificates are compared, not
 * interchanged. The byte array is owned by the certificate: callers
 * read, never write. The ChronosLog edge of the crown ({@code ChronosLog
 * o-- Snapshot}, epoch-boundary markers in the record) landed with stage
 * 4's reload flip (#128): the console reload seals the closing epoch
 * onto the record BEFORE the purge, and the fold re-takes the walk at
 * the same point and verifies the seal — recorder and reader learned
 * the marker grammar in the same breath.
 */
public record Snapshot(long tick, int version, String sha256Hex, byte[] bytes) {
    // Read-only: a lookup table, never written after the class loads, so one per
    // process is one per world (#1148).
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    /**
     * The retaining {@link StateSink}: same walk, same frames as the
     * hashing sink, bytes kept instead of hashed.
     */
    public static final class Writer implements StateSink {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 16);
        private final byte[] frame = new byte[StateFraming.MAX_FRAME];

        @Override
        public void putInt(int v) {
            out.write(frame, 0, StateFraming.frameInt(v, frame));
        }

        @Override
        public void putLong(long v) {
            out.write(frame, 0, StateFraming.frameLong(v, frame));
        }

        @Override
        public void putCount(int size) {
            out.write(frame, 0, StateFraming.frameCount(size, frame));
        }

        public byte[] toBytes() {
            return out.toByteArray();
        }
    }

    /**
     * Retains the world walk followed by the caller's additional segments.
     * To certify the live chain, supply every appended segment in digest order.
     */
    public static Snapshot of(World world, java.util.function.Consumer<StateSink> extraSegments) {
        Writer writer = new Writer();
        world.digestInto(writer);
        extraSegments.accept(writer);
        byte[] bytes = writer.toBytes();
        return new Snapshot(world.tick(), world.version(), sha256Hex(bytes), bytes);
    }

    /** {@code SNAPSHOT tick=N sha=… bytes=N} — the instrument line, Digest.format's sibling (D-020). */
    public String format() {
        return "SNAPSHOT tick=" + tick + " sha=" + sha256Hex + " bytes=" + bytes.length;
    }

    /**
     * The microscope's objective: byte offset of the first difference
     * against another snapshot, or -1 when the streams are identical.
     * When one stream is a prefix of the other, the offset is the
     * shorter length — the first byte one side has and the other lacks.
     */
    public int firstDifference(Snapshot other) {
        int n = Math.min(bytes.length, other.bytes.length);
        for (int i = 0; i < n; i++) {
            if (bytes[i] != other.bytes[i]) {
                return i;
            }
        }
        return bytes.length == other.bytes.length ? -1 : n;
    }

    /**
     * The microscope's one-line verdict: {@code DIFF at byte N} with the
     * two bytes and the two ticks, or {@code IDENTICAL}. Offset plus
     * context is the stage-3 magnification; naming the differing FIELD
     * from the offset is the stage-4/5 refinement, when divergence
     * hunting starts in earnest.
     */
    public String diffLine(Snapshot other) {
        int at = firstDifference(other);
        if (at < 0) {
            return "IDENTICAL bytes=" + bytes.length;
        }
        return "DIFF at byte " + at
                + " (tick " + tick + ": " + byteAt(bytes, at)
                + " vs tick " + other.tick + ": " + byteAt(other.bytes, at) + ")";
    }

    private static String byteAt(byte[] b, int i) {
        return i < b.length ? String.format(Locale.ROOT, "0x%02x", b[i]) : "end-of-stream";
    }

    private static String sha256Hex(byte[] bytes) {
        byte[] digest = sha256().digest(bytes);
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(HEX[(b >>> 4) & 0xF]).append(HEX[b & 0xF]);
        }
        return sb.toString();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 missing — no JVM ships without it", e);
        }
    }
}
