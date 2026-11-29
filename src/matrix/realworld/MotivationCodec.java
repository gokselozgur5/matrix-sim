package matrix.realworld;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Optional;
import static matrix.realworld.MindState.*;

/** V5 keeps finite acquired evidence separate from the D-067 journal. */
final class MotivationCodec {
    private static final int POLICY = 1;
    static Motivation read(Reader in) {
        if (in.readInt("motivation policy") != POLICY) throw new IllegalArgumentException("unknown motivation policy");
        Optional<MemoryTrace> clock = in.readFlag("perceived time") ? Optional.of(readTrace(in)) : Optional.empty();
        int count = in.readInt("acquired rows");
        if (count < 0 || count > Motivation.CAPACITY) throw new IllegalArgumentException("invalid acquired row count");
        ArrayList<Motivation.Row> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) rows.add(new Motivation.Row(readTrace(in), readTrace(in)));
        return new Motivation(rows, clock, in.readEnum(Overflow.class, "motivation disposition"));
    }

    static void write(ByteArrayOutputStream out, Motivation value) {
        writeInt(out, POLICY);
        writeInt(out, value.clock().isPresent() ? 1 : 0);
        if (value.clock().isPresent()) writeTrace(out, value.clock().get());
        writeInt(out, value.rows().size());
        for (var row : value.rows()) {
            writeTrace(out, row.first());
            writeTrace(out, row.second());
        }
        writeWord(out, value.disposition().name());
    }
    private MotivationCodec() {}
}
