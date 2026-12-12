package com.astralis.backend.engine;

import static com.astralis.backend.engine.DailyPanchang.Factor.*;
import static com.astralis.backend.engine.DailyPanchang.Status.*;

import com.astralis.backend.domain.*;
import com.astralis.backend.engine.DailyPanchang.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public final class MuhuratEngine {
    public record Slot(Instant from, Instant to, Status status, String primaryFactor, String explanation) {}
    private record Assessment(Status status, String factor, String explanation) {}
    private static final Set<Integer> FAVORABLE_TARA = Set.of(2, 4, 6, 8, 9);

    public List<Slot> merge(DailyPanchang day, Nakshatra birthStar, RuleSet rules) {
        var bounds = new TreeSet<Instant>(List.of(day.start(), day.end()));
        day.intervals().forEach(period -> { bounds.add(period.from()); bounds.add(period.to()); });
        day.nakshatra().forEach(star -> bounds.add(star.from()));
        var result = new ArrayList<Slot>();
        Instant start = bounds.pollFirst();
        for (Instant end : bounds) {
            Assessment assessment = evaluate(day, start, birthStar, rules);
            Slot previous = result.isEmpty() ? null : result.getLast();
            if (previous != null && previous.status == assessment.status && previous.primaryFactor.equals(assessment.factor)
                    && previous.explanation.equals(assessment.explanation)) {
                result.set(result.size() - 1, new Slot(previous.from, end, previous.status, previous.primaryFactor, previous.explanation));
            } else result.add(new Slot(start, end, assessment.status, assessment.factor, assessment.explanation));
            start = end;
        }
        return List.copyOf(result);
    }

    private Assessment evaluate(DailyPanchang day, Instant point, Nakshatra birthStar, RuleSet rules) {
        var active = day.intervals().stream().filter(p -> !point.isBefore(p.from()) && point.isBefore(p.to())).toList();
        for (Factor factor : List.of(DURMUHURTHAM, VARJYAM)) {
            for (Period period : active) if (period.factor() == factor) return assessment(period, NOT_GOOD);
        }
        for (Period period : active) if (rule(period.factor(), rules) == Rule.NOT_GOOD) return assessment(period, NOT_GOOD);
        for (Period period : active) if (period.quality() == NOT_GOOD) return assessment(period, NOT_GOOD);
        for (Period period : active) if (rule(period.factor(), rules) == Rule.OKAY) return assessment(period, OKAY);
        for (Period period : active) if (period.factor() == AMRUTHA_GADIYALU) return assessment(period, GOOD);
        for (Period period : active) if (period.quality() == GOOD) return assessment(period, GOOD);
        if (birthStar != Nakshatra.UNKNOWN) {
            for (Element star : day.nakshatra()) {
                if (!point.isBefore(star.from()) && point.isBefore(star.to())) {
                    int tara = Math.floorMod(star.number() - 1 - birthStar.ordinal(), 9) + 1;
                    if (FAVORABLE_TARA.contains(tara))
                        return new Assessment(GOOD, "TARABALA", "The current Nakshatra is favorable relative to your birth Nakshatra.");
                }
            }
        }
        for (Period period : active) if (period.quality() == OKAY) return assessment(period, OKAY);
        return new Assessment(OKAY, "GENERAL", "No qualifying favorable or adverse interval applies.");
    }

    private static Rule rule(Factor factor, RuleSet rules) {
        return switch (factor) {
            case RAHU_KALAM -> rules.rahu();
            case YAMA_GANDAM -> rules.yama();
            case GULIKA_KALAM -> rules.gulika();
            default -> Rule.NOT_USED;
        };
    }

    private static Assessment assessment(Period period, Status status) {
        String description = switch (status) {
            case GOOD -> " is traditionally favorable.";
            case OKAY -> " is suitable for routine activities.";
            case NOT_GOOD -> " is traditionally avoided for important new beginnings.";
        };
        return new Assessment(status, period.factor().name(), period.label() + description);
    }
}
