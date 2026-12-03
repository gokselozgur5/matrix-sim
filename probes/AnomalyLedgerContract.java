import matrix.core.AnomalyLedger;
import matrix.core.Config;

public final class AnomalyLedgerContract {
    public static void main(String[] args) {
        checkAccrueAndBalance();
        checkOverflowThreshold();
        checkResetClearsBalance();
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

    private static void checkOverflowThreshold() {
        AnomalyLedger ledger = new AnomalyLedger();
        ledger.accrue(Config.LEDGER_BOUND - 1L);
        if (ledger.overflowed()) {
            throw new AssertionError("ledger must not overflow below LEDGER_BOUND");
        }
        ledger.accrue(1L);
        if (!ledger.overflowed()) {
            throw new AssertionError("ledger must overflow at LEDGER_BOUND");
        }
    }

    private static void checkResetClearsBalance() {
        AnomalyLedger ledger = new AnomalyLedger();
        ledger.accrue(Config.LEDGER_BOUND + 50L);
        ledger.reset();
        if (ledger.balance() != 0L || ledger.overflowed()) {
            throw new AssertionError("reset must clear balance and overflow state");
        }
    }
}
