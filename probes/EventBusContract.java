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
}
