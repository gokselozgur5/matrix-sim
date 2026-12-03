import matrix.core.Scheduler;

public final class SchedulerCadence {
    public static void main(String[] args) {
        checkAlwaysDue();
        checkPhaseSpread();
        checkLargeTickCadence();
        System.out.println("PASS SchedulerCadence");
    }

    private static void checkAlwaysDue() {
        for (long tick = 0; tick < 5; tick++) {
            if (!Scheduler.due(tick, 1, 7) || !Scheduler.due(tick, 0, 7) || !Scheduler.due(tick, -3, 7)) {
                throw new AssertionError("period <= 1 must always be due");
            }
        }
    }

    private static void checkPhaseSpread() {
        int period = 4;
        int dueOnTick0 = 0;
        for (int id = 0; id < period; id++) {
            if (Scheduler.due(0L, period, id)) dueOnTick0++;
        }
        if (dueOnTick0 != 1) throw new AssertionError("expected exactly 1 due on tick 0, got " + dueOnTick0);
    }

    private static void checkLargeTickCadence() {
        long base = 1_000_000_000_000L;
        int period = 5;
        int hits = 0;
        for (long t = base; t < base + period; t++) {
            if (Scheduler.due(t, period, 2)) hits++;
        }
        if (hits != 1) throw new AssertionError("expected 1 hit in period window, got " + hits);
    }
}
