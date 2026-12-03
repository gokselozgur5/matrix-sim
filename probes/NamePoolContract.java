import java.util.HashSet;
import java.util.List;
import matrix.core.NamePool;

public final class NamePoolContract {
    public static void main(String[] args) {
        checkPoolSizes();
        checkFirstNamesImmutable();
        checkFamilyNamesImmutable();
        checkDistinctnessAndAnchors();
        checkNonBlankEntries();
        checkTailAnchors();
        checkDeterminismAcrossCalls();
        checkNoCrossPoolOverlap();
        System.out.println("PASS NamePoolContract");
    }

    private static void checkPoolSizes() {
        if (NamePool.firstNames().size() != 20) {
            throw new AssertionError("expected 20 first names");
        }
        if (NamePool.familyNames().size() != 20) {
            throw new AssertionError("expected 20 family names");
        }
    }

    private static void checkFirstNamesImmutable() {
        List<String> first = NamePool.firstNames();
        boolean rejected = false;
        try {
            first.set(0, "Mutated");
        } catch (UnsupportedOperationException expected) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("firstNames must be immutable");
    }

    private static void checkFamilyNamesImmutable() {
        List<String> family = NamePool.familyNames();
        boolean rejected = false;
        try {
            family.add("Extra");
        } catch (UnsupportedOperationException expected) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("familyNames must be immutable");
    }

    private static void checkDistinctnessAndAnchors() {
        if (new HashSet<>(NamePool.firstNames()).size() != 20) {
            throw new AssertionError("firstNames must contain distinct entries");
        }
        if (new HashSet<>(NamePool.familyNames()).size() != 20) {
            throw new AssertionError("familyNames must contain distinct entries");
        }
        if (!"Thomas".equals(NamePool.firstNames().get(0))) {
            throw new AssertionError("expected Thomas at index 0");
        }
        if (!"Anderson".equals(NamePool.familyNames().get(0))) {
            throw new AssertionError("expected Anderson at index 0");
        }
    }

    private static void checkNonBlankEntries() {
        for (String name : NamePool.firstNames()) {
            if (name == null || name.isBlank()) {
                throw new AssertionError("firstNames must not contain blank entries");
            }
        }
        for (String name : NamePool.familyNames()) {
            if (name == null || name.isBlank()) {
                throw new AssertionError("familyNames must not contain blank entries");
            }
        }
    }

    private static void checkTailAnchors() {
        if (!"Noor".equals(NamePool.firstNames().get(19))) {
            throw new AssertionError("expected Noor at index 19");
        }
        if (!"Adeyemi".equals(NamePool.familyNames().get(19))) {
            throw new AssertionError("expected Adeyemi at index 19");
        }
    }

    private static void checkDeterminismAcrossCalls() {
        if (!NamePool.firstNames().equals(NamePool.firstNames())) {
            throw new AssertionError("firstNames must be deterministic across calls");
        }
        if (!NamePool.familyNames().equals(NamePool.familyNames())) {
            throw new AssertionError("familyNames must be deterministic across calls");
        }
    }

    private static void checkNoCrossPoolOverlap() {
        HashSet<String> first = new HashSet<>(NamePool.firstNames());
        for (String family : NamePool.familyNames()) {
            if (first.contains(family)) {
                throw new AssertionError("unexpected overlap between first and family names: " + family);
            }
        }
    }
}
