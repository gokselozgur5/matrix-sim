import java.util.HashSet;
import java.util.List;
import matrix.core.NamePool;

public final class NamePoolContract {
    public static void main(String[] args) {
        checkPoolSizes();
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
}
