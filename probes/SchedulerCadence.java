import matrix.core.Scheduler;

public final class SchedulerCadence {
    public static void main(String[] args) {
        checkAlwaysDue();
        System.out.println("PASS SchedulerCadence");
    }

    private static void checkAlwaysDue() {
        for (long tick = 0; tick < 5; tick++) {
            if (!Scheduler.due(tick, 1, 7) || !Scheduler.due(tick, 0, 7) || !Scheduler.due(tick, -3, 7)) {
                throw new AssertionError("period <= 1 must always be due");
            }
        }
    }
}
