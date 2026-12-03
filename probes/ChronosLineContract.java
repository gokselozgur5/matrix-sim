import matrix.core.ChronosLine;

public final class ChronosLineContract {
    public static void main(String[] args) {
        checkCommandDelay();
        System.out.println("PASS ChronosLineContract");
    }

    private static void checkCommandDelay() {
        if (ChronosLine.commandDelay("sink 10") != 1) {
            throw new AssertionError("sink command must have delay 1");
        }
        if (ChronosLine.commandDelay("spawn Neo") != 0) {
            throw new AssertionError("non-sink command must have delay 0");
        }
    }
}
