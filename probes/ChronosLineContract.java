import matrix.core.ChronosLine;

public final class ChronosLineContract {
    public static void main(String[] args) {
        checkCommandDelay();
        checkCommandAddressingConstant();
        checkWhitespaceSeparatedCommandDelay();
        System.out.println("PASS ChronosLineContract");
    }

    private static void checkWhitespaceSeparatedCommandDelay() {
        if (ChronosLine.commandDelay("sink") != 1) {
            throw new AssertionError("bare sink command must have delay 1");
        }
        if (ChronosLine.commandDelay("sink\t42") != 1) {
            throw new AssertionError("tab-separated sink command must have delay 1");
        }
    }

    private static void checkCommandAddressingConstant() {
        if (!"effect-tick-v1".equals(ChronosLine.COMMAND_ADDRESSING)) {
            throw new AssertionError("unexpected COMMAND_ADDRESSING: " + ChronosLine.COMMAND_ADDRESSING);
        }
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
