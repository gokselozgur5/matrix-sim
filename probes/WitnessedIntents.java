import java.util.*;
import matrix.causal.*;
import matrix.causal.PerceptInputs;
import matrix.causal.PresentedContext.Kind;
import matrix.causal.CausalRecord.*;
import matrix.causal.PresentedContext.*;
import matrix.realworld.*;

/** The ordinary-day choice goes through projection, allocation and the phase that preserves post-minds. */
public final class WitnessedIntents {
    private static int cases;
    private static final Subject SUBJECT = MotivatedGoals.SUBJECT;

    private static PerceptInputs.MindInput input(long tick, MotivatedGoals.Seen... presentations) {
        var audits = new ArrayList<ReceiptAudit>();
        for (var shown : presentations)
            audits.add(MotivatedGoals.project(tick, audits.size(), shown, shown.speaker(), false).orElseThrow());
        return PerceptInputs.allocate(tick, SUBJECT, audits).input();
    }

    private static MotivatedGoals.Seen clock(long slot) {
        return MotivatedGoals.seen(MotivatedGoals.SELF, new Clock(slot));
    }

    private static final MotivatedGoals.Seen REQUEST = MotivatedGoals.appeal(Kind.REQUEST_PRESENCE);

    private static void check(boolean valid, String reason) {
        cases++;
        if (!valid) throw new AssertionError(reason);
    }

    private static void day() {
        var prior = MotivatedGoals.day(6);
        var withheld = MotivatedGoals.project(7, 0, REQUEST, REQUEST.speaker(), true).stream().toList();
        var quiet = IssuedIntent.step(prior, PerceptInputs.allocate(7, SUBJECT, withheld).input());
        var heard = IssuedIntent.step(prior, input(7, REQUEST));
        check(quiet.mind() == prior && quiet.proposal().isEmpty() && heard.proposal().isEmpty(), "request split");
        var cue = input(8, clock(6));
        var commute = IssuedIntent.step(quiet.mind(), cue).proposal().orElseThrow();
        var help = IssuedIntent.step(heard.mind(), cue).proposal().orElseThrow();
        check(commute.packet().target().equals(MotivatedGoals.OFFICE) && commute.packet().displaced().isEmpty(), "commute");
        check(help.packet().target().equals(MotivatedGoals.HOME) && help.packet().displaced().size() == 1, "detour");
    }

    public static void main(String[] args) {
        matrix.Streams.utf8();
        day();
        Probes.leave("VERDICT WITNESSED_INTENTS_HELD cases=" + cases + " cases_none=0", cases > 0);
    }
}
