import matrix.core.Event;
import matrix.core.Severity;

public final class EventContract {
    public static void main(String[] args) {
        checkNewlineNormalization();
        checkCarriageReturnNormalization();
        checkTickAndSeverityPreservation();
        System.out.println("PASS EventContract");
    }

    private static void checkTickAndSeverityPreservation() {
        Event e = new Event(42L, Severity.ERROR, "fatal");
        if (e.tick() != 42L || e.sev() != Severity.ERROR || !"fatal".equals(e.msg())) {
            throw new AssertionError("event fields not preserved");
        }
    }

    private static void checkCarriageReturnNormalization() {
        Event e = new Event(20L, Severity.WARN, "a\r\nb\rc");
        if (e.msg().contains("\r") || e.msg().contains("\n")) {
            throw new AssertionError("event message must strip CR and LF");
        }
        if (!"a  b c".equals(e.msg())) {
            throw new AssertionError("unexpected CR/LF normalization: " + e.msg());
        }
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
