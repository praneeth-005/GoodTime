package com.astralis.backend.service;

import com.astralis.backend.domain.Visitor;
import com.astralis.backend.dto.LocationDtos;
import com.astralis.backend.engine.DailyPanchang;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class MuhuratFinder {
    public enum Activity {
        PURCHASE(30, Set.of(2, 3, 5, 7, 10, 11, 13), Set.of(4, 5, 8, 13, 15, 22, 27)),
        JOB(15, Set.of(2, 3, 5, 7, 10, 11, 13), Set.of(1, 7, 8, 13, 15, 22, 27)),
        TRAVEL(15, Set.of(2, 3, 5, 7, 10, 11, 13), Set.of(1, 5, 7, 8, 13, 15, 17, 22, 27)),
        BUSINESS(45, Set.of(2, 3, 5, 7, 10, 11, 13), Set.of(4, 8, 12, 13, 15, 17, 22, 27)),
        MARRIAGE(60, Set.of(2, 3, 5, 7, 10, 11, 13), Set.of(4, 5, 10, 12, 13, 15, 17, 21, 26, 27)),
        HOUSEWARMING(45, Set.of(2, 3, 5, 7, 10, 11, 13), Set.of(4, 5, 12, 13, 15, 17, 21, 26, 27));

        private final int minimumMinutes;
        private final Set<Integer> tithis;
        private final Set<Integer> stars;

        Activity(int minimumMinutes, Set<Integer> tithis, Set<Integer> stars) {
            this.minimumMinutes = minimumMinutes;
            this.tithis = tithis;
            this.stars = stars;
        }
    }

    public record Window(LocalDate date, Instant from, Instant to, String factor, int score,
                         boolean preferredTithi, boolean preferredNakshatra) {}
    public record Result(LocationDtos.Response location, Activity activity, LocalDate startDate, int days, List<Window> windows) {}

    private final TimingService timing;
    private final Clock clock;

    public MuhuratFinder(TimingService timing, Clock clock) {
        this.timing = timing;
        this.clock = clock;
    }

    public Result find(Visitor visitor, UUID profileId, Activity activity, int days) {
        if (days < 7 || days > 30) throw new IllegalArgumentException("Choose between 7 and 30 days.");
        var context = timing.context(visitor, profileId, null, null, null);
        Instant now = clock.instant();
        LocalDate start = now.atZone(context.location().place().zone()).toLocalDate();
        PanchangService.validateDate(start.plusDays(days - 1));
        var results = new ArrayList<Window>();
        for (int offset = 0; offset < days; offset++) {
            LocalDate date = start.plusDays(offset);
            var day = timing.day(date, context);
            var panchang = day.panchang();
            for (var slot : day.slots()) {
                if (slot.status() != DailyPanchang.Status.GOOD || !slot.to().isAfter(now)) continue;
                var edges = new TreeSet<>(List.of(later(slot.from(), now), slot.to()));
                panchang.tithi().forEach(tithi -> {
                    if (tithi.from().isAfter(edges.first()) && tithi.from().isBefore(slot.to())) edges.add(tithi.from());
                });
                panchang.nakshatra().forEach(star -> {
                    if (star.from().isAfter(edges.first()) && star.from().isBefore(slot.to())) edges.add(star.from());
                });
                Instant from = edges.pollFirst();
                for (Instant end : edges) {
                    long minutes = Duration.between(from, end).toMinutes();
                    if (minutes >= activity.minimumMinutes) {
                        var tithi = TimingService.elementAt(panchang.tithi(), from);
                        var star = TimingService.elementAt(panchang.nakshatra(), from);
                        boolean tithiMatch = tithi != null && activity.tithis.contains((tithi.number() - 1) % 15 + 1);
                        boolean starMatch = star != null && activity.stars.contains(star.number());
                        int score = (tithiMatch ? 25 : 0) + (starMatch ? 35 : 0)
                                + ("AMRUTHA_GADIYALU".equals(slot.primaryFactor()) ? 20 : 0)
                                + (int) Math.min(20, minutes / 6);
                        results.add(new Window(date, from, end, slot.primaryFactor(), score, tithiMatch, starMatch));
                    }
                    from = end;
                }
            }
        }
        return new Result(context.location().response(), activity, start, days,
                results.stream().sorted(Comparator.comparingInt(Window::score).reversed().thenComparing(Window::from))
                        .limit(24).toList());
    }

    private static Instant later(Instant a, Instant b) { return a.isAfter(b) ? a : b; }
}
