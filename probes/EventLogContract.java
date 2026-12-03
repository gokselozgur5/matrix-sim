import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import matrix.core.Event;
import matrix.core.EventLog;
import matrix.core.Severity;

public final class EventLogContract {
    public static void main(String[] args) {
        checkCanonicalFormatAndUtf8();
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
}
