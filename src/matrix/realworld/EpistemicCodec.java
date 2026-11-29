package matrix.realworld;

import java.io.ByteArrayOutputStream;
import java.util.Optional;
import java.util.ArrayList;
import matrix.realworld.EpistemicJournal.Checkpoint;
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

    static void writeJournal(ByteArrayOutputStream out, EpistemicJournal journal) {
        Checkpoint checkpoint = journal.checkpoint();
        writeInt(out, checkpoint.lastFolded().isPresent() ? 1 : 0);
        if (checkpoint.lastFolded().isPresent()) writeId(out, checkpoint.lastFolded().get());
        out.writeBytes(java.util.HexFormat.of().parseHex(checkpoint.commitment()));
        writeInt(out, checkpoint.active().size());
        for (Episode episode : checkpoint.active()) writeEpisode(out, episode);
        writeInt(out, journal.events().size());
        for (Event event : journal.events()) writeEvent(out, event);
    }

    static EpistemicJournal readJournal(Reader in) {
        Optional<EventId> lastFolded = in.readFlag("folded prefix") ? Optional.of(readId(in)) : Optional.empty();
        String commitment = in.readCommitment();
        int activeCount = count(in, "checkpoint size", EpistemicJournal.MAX_ACTIVE);
        ArrayList<Episode> active = new ArrayList<>(activeCount);
        for (int i = 0; i < activeCount; i++) active.add(readEpisode(in));
        Checkpoint checkpoint = new Checkpoint(lastFolded, commitment, active);
        int eventCount = count(in, "journal size", EpistemicJournal.MAX_EVENTS);
        ArrayList<Event> events = new ArrayList<>(eventCount);
        for (int i = 0; i < eventCount; i++) events.add(readEvent(in));
        return new EpistemicJournal(checkpoint, events);
    }

    private static int count(Reader in, String field, int maximum) {
        int count = in.readInt(field);
        if (count < 0 || count > maximum) throw new IllegalArgumentException("invalid " + field);
        return count;
    }

    private EpistemicCodec() {}
}
