import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import matrix.core.Event;
import matrix.core.EventBus;

public final class EventBusContract {
    public static void main(String[] args) {
        checkDispatchOrder();
        checkSealingAfterPublish();
        checkReentrancyRejection();
        checkNullListenerRejected();
        checkPublishingRecoversAfterException();
        checkMultiplePublishesDeliverInOrder();
        System.out.println("PASS EventBusContract");
    }

    private static void checkDispatchOrder() {
        EventBus bus = new EventBus();
        List<String> seen = new ArrayList<>();
        bus.subscribe(e -> seen.add("first"));
        bus.subscribe(e -> seen.add("second"));
        bus.publish((Event) null);
        if (!seen.equals(Arrays.asList("first", "second"))) {
            throw new AssertionError("unexpected order: " + seen);
        }
    }

    private static void checkSealingAfterPublish() {
        EventBus bus = new EventBus();
        bus.publish((Event) null);
        try {
            bus.subscribe(e -> {});
            throw new AssertionError("expected IllegalStateException when sealed");
        } catch (IllegalStateException expected) {
            // expected
        }
    }

    private static void checkReentrancyRejection() {
        EventBus bus = new EventBus();
        bus.subscribe(e -> bus.publish(e));
        try {
            bus.publish((Event) null);
            throw new AssertionError("expected IllegalStateException on reentrant publish");
        } catch (IllegalStateException expected) {
            // expected
        }
        new EventBus().publish((Event) null);
    }

    private static void checkNullListenerRejected() {
        EventBus bus = new EventBus();
        try {
            bus.subscribe(null);
            throw new AssertionError("expected NullPointerException for null listener");
        } catch (NullPointerException expected) {
            // expected
        }
    }

    private static void checkPublishingRecoversAfterException() {
        EventBus bus = new EventBus();
        boolean[] throwNext = {true};
        int[] delivered = {0};
        bus.subscribe(e -> {
            if (throwNext[0]) {
                throw new RuntimeException("boom");
            }
            delivered[0]++;
        });
        try {
            bus.publish((Event) null);
            throw new AssertionError("expected RuntimeException");
        } catch (RuntimeException expected) {
            // expected
        }
        throwNext[0] = false;
        bus.publish((Event) null);
        if (delivered[0] != 1) {
            throw new AssertionError("expected publish to recover after exception");
        }
    }

    private static void checkMultiplePublishesDeliverInOrder() {
        EventBus bus = new EventBus();
        List<String> log = new ArrayList<>();
        bus.subscribe(e -> log.add("A"));
        bus.subscribe(e -> log.add("B"));
        bus.publish((Event) null);
        bus.publish((Event) null);
        if (!log.equals(Arrays.asList("A", "B", "A", "B"))) {
            throw new AssertionError("unexpected multi-publish order: " + log);
        }
    }
}
