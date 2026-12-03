import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import matrix.core.Event;
import matrix.core.EventLog;
import matrix.core.Severity;

public final class EventLogContract {
    public static void main(String[] args) {
        checkCanonicalFormatAndUtf8();
        checkNullRejections();
        System.out.println("PASS EventLogContract");
    }

    private static void checkCanonicalFormatAndUtf8() {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        EventLog log = new EventLog(baos);
        log.onEvent(new Event(7L, Severity.INFO, "boot αβγ"));
        String out = baos.toString(StandardCharsets.UTF_8);
        String expected = "[000007] INFO  boot αβγ\n";
        if (!expected.equals(out)) {
            throw new AssertionError("unexpected output: " + out);
        }
    }

    private static void checkNullRejections() {
        try {
            new EventLog(null);
            throw new AssertionError("expected NullPointerException for null sink");
        } catch (NullPointerException expected) {
            // expected
        }
        EventLog log = new EventLog(new ByteArrayOutputStream());
        try {
            log.onEvent(null);
            throw new AssertionError("expected NullPointerException for null event");
        } catch (NullPointerException expected) {
            // expected
        }
    }
}
