package matrix.character;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Static lookup registry for the ten canonical named cast members (D-043). */
public enum Cast {
    TRINITY("Trinity", Family.HUMAN),
    MORPHEUS("Morpheus", Family.HUMAN),
    CYPHER("Cypher", Family.HUMAN),
    NEO("Neo", Family.HUMAN),
    NIOBE("Niobe", Family.HUMAN),
    ARCHITECT("the Architect", Family.SYSTEM),
    ORACLE("the Oracle", Family.PROGRAM),
    AGENT_JONES("Agent Jones", Family.PROGRAM),
    AGENT_SMITH("Agent Smith", Family.PROGRAM),
    OTTO_AYDIN("Otto Aydin", Family.MACHINE);

    private static final Map<String, Cast> BY_NAME = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(Cast::canonicalName, Function.identity()));

    private final String canonicalName;
    private final Family family;

    Cast(String canonicalName, Family family) { this.canonicalName = canonicalName; this.family = family; }

    public String canonicalName() { return canonicalName; }
    public Family family() { return family; }

    /** Derive this member's sheet on read via {@link SheetDoor}. */
    public Sheet sheet() { return sheet(1); }

    /** Derive this member's sheet, supplying {@code livedVersions} for SYSTEM. */
    public Sheet sheet(int livedVersions) {
        return family == Family.SYSTEM ? SheetDoor.system(canonicalName, livedVersions)
                : SheetDoor.at(canonicalName, family);
    }

    /** Look up a cast member by exact canonical name (case-sensitive). */
    public static Cast byCastName(String name) {
        Cast member = BY_NAME.get(name);
        if (member == null) throw new IllegalArgumentException("unknown cast member: " + name);
        return member;
    }

    /** Convenience lookup returning the derived sheet for {@code name}. */
    public static Sheet byName(String name) { return byCastName(name).sheet(); }

    /** Selftest lock: all ten cast members resolve via constant and {@link #byName}. */
    public static String registryLine() {
        for (Cast member : values()) {
            Sheet direct = member.sheet();
            Sheet lookup = byName(member.canonicalName());
            if (!direct.equals(lookup) || direct.family() != member.family()) {
                throw new IllegalStateException("cast registry mismatch for " + member.canonicalName());
            }
        }
        if (ARCHITECT.sheet(6).stat(Family.FATIGUE_AXIS) != 6) {
            throw new IllegalStateException("Architect SYSTEM fatigue did not read livedVersions");
        }
        return "CAST registry held: " + values().length + " members (Trinity..Otto Aydin)";
    }
}
