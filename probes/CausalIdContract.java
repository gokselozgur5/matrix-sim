import matrix.causal.CausalId;

public final class CausalIdContract {
    public static void main(String[] args) {
        checkCanonicalRoundtrip();
        checkUnknownAndNullRejection();
        checkCrossDomainInequality();
        System.out.println("PASS CausalIdContract");
    }

    private static void checkCrossDomainInequality() {
        CausalId intent = CausalId.parse("intent/5/0;");
        CausalId commit = CausalId.parse("commit/5/0;");
        if (intent.equals(commit)) {
            throw new AssertionError("different causal domains must not be equal");
        }
    }

    private static void checkUnknownAndNullRejection() {
        try {
            CausalId.parse(null);
            throw new AssertionError("null causal id must throw");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            CausalId.parse("unknown/1/0;");
            throw new AssertionError("unknown domain must throw");
        } catch (IllegalArgumentException expected) {
            // expected
        }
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
