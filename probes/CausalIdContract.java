import matrix.causal.CausalId;

public final class CausalIdContract {
    public static void main(String[] args) {
        checkCanonicalRoundtrip();
        System.out.println("PASS CausalIdContract");
    }

    private static void checkCanonicalRoundtrip() {
        CausalId p = new CausalId.Percept(12L, 3);
        String canonical = p.canonical();
        if (!"percept/12/3;".equals(canonical)) {
            throw new AssertionError("unexpected canonical spelling: " + canonical);
        }
        if (!p.equals(CausalId.parse(canonical))) {
            throw new AssertionError("parse(canonical()) must equal original");
        }
    }
}
