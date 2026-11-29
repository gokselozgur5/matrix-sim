package matrix.realworld;

import java.io.ByteArrayOutputStream;
import matrix.causal.CausalId.Percept;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext;
import static matrix.realworld.MindState.*;

/** Closed V5 spelling shared by narrative, epistemic and motivational evidence. */
final class ContextCodec {
    private static Principal principal(Reader in) {
        return new Principal(in.readEnum(PrincipalKind.class, "context principal"), in.readSymbol("principal key"));
    }

    private static void principal(ByteArrayOutputStream out, Principal value) {
        writeWord(out, value.kind().name());
        writeWord(out, value.key().value());
    }

    static PresentedContext read(Reader in) {
        var tag = in.readEnum(PresentedContext.Kind.class, "presented context");
        return switch (tag) {
            case NONE -> PresentedContext.NONE;
            case WORK_NOTICE -> new PresentedContext.Notice(new Subject(in.readSymbol("addressee")),
                    principal(in), principal(in), in.readLong("slot"));
            case ACK_NOTICE -> new PresentedContext.Ack(new PerceptRef(new Subject(in.readSymbol("notice subject")),
                    new Percept(in.readLong("notice tick"), in.readInt("notice sequence"))));
            case HELP_EXPERIENCE -> new PresentedContext.Help(principal(in), principal(in));
            case MANAGE_UNAIDED, REQUEST_PRESENCE -> new PresentedContext.Presence(tag,
                    new Subject(in.readSymbol("addressee")), principal(in), in.readLong("slot"));
            case CLOCK_READING -> new PresentedContext.Clock(in.readLong("displayed time"));
        };
    }

    static void write(ByteArrayOutputStream out, PresentedContext context) {
        writeWord(out, context.kind().name());
        if (context instanceof PresentedContext.Notice notice) {
            writeWord(out, notice.addressee().key().value());
            principal(out, notice.workplace());
            principal(out, notice.place());
            writeLong(out, notice.slot());
        } else if (context instanceof PresentedContext.Ack ack) {
            writeWord(out, ack.notice().subject().key().value());
            writeLong(out, ack.notice().id().tick());
            writeInt(out, ack.notice().id().sequence());
        } else if (context instanceof PresentedContext.Help help) {
            principal(out, help.giver());
            principal(out, help.receiver());
        } else if (context instanceof PresentedContext.Presence presence) {
            writeWord(out, presence.addressee().key().value());
            principal(out, presence.place());
            writeLong(out, presence.slot());
        } else if (context instanceof PresentedContext.Clock clock) {
            writeLong(out, clock.reading());
        }
    }

    private ContextCodec() {}
}
