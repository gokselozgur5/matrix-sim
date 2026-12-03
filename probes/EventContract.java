import matrix.core.Event;
import matrix.core.Severity;

public final class EventContract {
    public static void main(String[] args) {
        checkNewlineNormalization();
        System.out.println("PASS EventContract");
    }

    private static void checkNewlineNormalization() {
        Event e = new Event(10L, Severity.INFO, "line1\nline2\nline3");
        if (e.msg().contains("\n")) {
            throw new AssertionError("event message must not contain newlines");
        }
        if (!"line1 line2 line3".equals(e.msg())) {
            throw new AssertionError("unexpected normalized message: " + e.msg());
        }
    }
}
