import matrix.core.MetricSnapshot;

public final class MetricSnapshotContract {
    public static void main(String[] args) {
        checkFormat();
        checkNanInfectedRejected();
        checkInfiniteAnomalyRejected();
        checkSelfsubTrailingColumn();
        System.out.println("PASS MetricSnapshotContract");
    }

    private static void checkFormat() {
        MetricSnapshot snap = new MetricSnapshot(12L, 10, 2, 1, 13, 0.125, 3.5, 0L);
        String expected = "METRIC tick=12 blue=10 red=2 agents=1 total=13 infected=0.125 anomaly=3.5 selfsub=0";
        if (!expected.equals(snap.format())) {
            throw new AssertionError("unexpected format: " + snap.format());
        }
    }

    private static void checkNanInfectedRejected() {
        boolean rejected = false;
        try {
            new MetricSnapshot(1L, 0, 0, 0, 0, Double.NaN, 0.0, 0L);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("NaN infectedFraction must be rejected");
    }

    private static void checkInfiniteAnomalyRejected() {
        boolean rejected = false;
        try {
            new MetricSnapshot(1L, 0, 0, 0, 0, 0.0, Double.POSITIVE_INFINITY, 0L);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        if (!rejected) throw new AssertionError("infinite anomaly must be rejected");
    }

    private static void checkSelfsubTrailingColumn() {
        MetricSnapshot snap = new MetricSnapshot(99L, 1, 2, 3, 6, 0.5, 1.0, 42L);
        if (!snap.format().endsWith(" selfsub=42")) {
            throw new AssertionError("selfsub must be trailing column: " + snap.format());
        }
    }
}
