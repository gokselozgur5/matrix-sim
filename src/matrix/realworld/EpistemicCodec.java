package matrix.realworld;

import java.io.ByteArrayOutputStream;
import java.util.Optional;
import matrix.realworld.EpistemicJournal.Episode;
import matrix.realworld.EpistemicJournal.Event;
import matrix.realworld.EpistemicJournal.EventId;

import static matrix.realworld.MindState.*;

/** Exact event bytes are shared by stored snapshots and prefix commitments. */
final class EpistemicCodec {
    private static void writeId(ByteArrayOutputStream out, EventId id) {
        writeLong(out, id.revision());
        writeInt(out, id.sequence());
    }

    private static EventId readId(Reader in) {
        return new EventId(in.readLong("event revision"), in.readInt("event sequence"));
    }

    private static void writeEpisode(ByteArrayOutputStream out, Episode episode) {
        writeId(out, episode.opened());
        writeTrace(out, episode.earlier());
        writeTrace(out, episode.current());
    }

    private static Episode readEpisode(Reader in) {
        return new Episode(readId(in), readTrace(in), readTrace(in));
    }

    static void writeEvent(ByteArrayOutputStream out, Event event) {
        writeInt(out, event.revision().isPresent() ? 1 : 0);
        writeEpisode(out, event.episode());
        if (event.revision().isPresent()) {
            writeId(out, event.id());
            writeTrace(out, event.revision().get());
        }
    }

    private static Event readEvent(Reader in) {
        boolean close = in.readFlag("event kind");
        Episode episode = readEpisode(in);
        return close ? new Event(readId(in), episode, Optional.of(readTrace(in)))
                : new Event(episode.opened(), episode, Optional.empty());
    }

    private EpistemicCodec() {}
}
