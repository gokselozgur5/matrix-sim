import matrix.core.AnomalyLedger;
import matrix.core.Config;

public final class AnomalyLedgerContract {
    public static void main(String[] args) {
        checkAccrueAndBalance();
        System.out.println("PASS AnomalyLedgerContract");
    }

    private static void checkAccrueAndBalance() {
        AnomalyLedger ledger = new AnomalyLedger();
        if (ledger.balance() != 0L) {
            throw new AssertionError("initial balance must be 0");
        }
        ledger.accrue(15L);
        ledger.accrue(27L);
        if (ledger.balance() != 42L) {
            throw new AssertionError("expected balance 42, got " + ledger.balance());
        }
    }
}
