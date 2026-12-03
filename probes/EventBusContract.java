import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import matrix.core.Event;
import matrix.core.EventBus;

public final class EventBusContract {
    public static void main(String[] args) {
        checkDispatchOrder();
        checkSealingAfterPublish();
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
}
