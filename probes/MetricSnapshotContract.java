import matrix.core.MetricSnapshot;

public final class MetricSnapshotContract {
    public static void main(String[] args) {
        checkFormat();
        System.out.println("PASS MetricSnapshotContract");
    }

    private static void checkFormat() {
        MetricSnapshot snap = new MetricSnapshot(12L, 10, 2, 1, 13, 0.125, 3.5, 0L);
        String expected = "METRIC tick=12 blue=10 red=2 agents=1 total=13 infected=0.125 anomaly=3.5 selfsub=0";
        if (!expected.equals(snap.format())) {
            throw new AssertionError("unexpected format: " + snap.format());
        }
    }
}
