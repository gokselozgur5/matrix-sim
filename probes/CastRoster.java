import matrix.character.Cast;
import matrix.character.Family;
import matrix.character.Sheet;

/**
 * Read-only diagnostic probe (D-030 instrument): prints the canonical cast
 * roster with each member's derived {@link Sheet}.
 *
 * <p>Usage: {@code java -cp out:probes/out CastRoster}
 */
public final class CastRoster {

    private CastRoster() {}

    public static void main(String[] args) {
        matrix.Streams.utf8();
        Cast[] members = Cast.values();
        for (Cast member : members) {
            Sheet sheet = member.sheet();
            Family family = sheet.family();
            if (family != member.family()) {
                throw new IllegalStateException("family mismatch for " + member.canonicalName());
            }
            System.out.println("CAST " + sheet.line());
        }
        System.out.println("BENCH cast=" + members.length + " format=CAST");
    }
}
