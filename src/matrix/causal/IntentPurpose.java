package matrix.causal;

import java.util.List;

/** Indices into the packet's occurrence table, with distinct roles for each goal. */
public sealed interface IntentPurpose permits IntentPurpose.Appointment, IntentPurpose.Assistance {
    List<Integer> basis();
    int reservation();

    record Appointment(int notice, int ack) implements IntentPurpose {
        public List<Integer> basis() { return List.of(notice, ack); }
        public int reservation() { return notice; }
    }

    record Assistance(long openingRevision, int openingSequence, int assurance, int request,
                      int firstHelp, int secondHelp) implements IntentPurpose {
        public Assistance {
            if (openingRevision <= 0 || openingSequence < 0)
                throw new IllegalArgumentException("invalid request opening");
        }

        public List<Integer> basis() { return List.of(assurance, request, firstHelp, secondHelp); }
        public int reservation() { return request; }
    }
}
