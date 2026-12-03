import matrix.core.DigestCalculator;

public final class DigestCalculatorContract {
    public static void main(String[] args) {
        checkEmptySha256AndHexFormat();
        checkDeterministicPrimitiveFraming();
        checkResetAfterFinishHex();
        System.out.println("PASS DigestCalculatorContract");
    }

    private static void checkEmptySha256AndHexFormat() {
        DigestCalculator calc = new DigestCalculator();
        String hex = calc.finishHex();
        String emptySha256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        if (!emptySha256.equals(hex)) {
            throw new AssertionError("unexpected empty digest: " + hex);
        }
    }

    private static void checkDeterministicPrimitiveFraming() {
        DigestCalculator a = new DigestCalculator();
        a.putCount(2);
        a.putInt(42);
        a.putLong(999L);
        DigestCalculator b = new DigestCalculator();
        b.putCount(2);
        b.putInt(42);
        b.putLong(999L);
        if (!a.finishHex().equals(b.finishHex())) {
            throw new AssertionError("identical frame sequences must produce identical digests");
        }
    }

    private static void checkResetAfterFinishHex() {
        DigestCalculator calc = new DigestCalculator();
        calc.putInt(7);
        String first = calc.finishHex();
        calc.putInt(7);
        String second = calc.finishHex();
        if (!first.equals(second)) {
            throw new AssertionError("finishHex must reset digest state for next link");
        }
    }
}
