import matrix.core.DigestCalculator;

public final class DigestCalculatorContract {
    public static void main(String[] args) {
        checkEmptySha256AndHexFormat();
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
}
