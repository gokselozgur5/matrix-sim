import java.util.HashSet;
import java.util.List;
import matrix.core.NamePool;

public final class NamePoolContract {
    public static void main(String[] args) {
        checkPoolSizes();
        checkFirstNamesImmutable();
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
}
