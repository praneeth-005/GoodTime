package com.goodtime.backend.engine;

import static com.goodtime.backend.engine.DailyPanchang.Factor.*;
import static com.goodtime.backend.engine.DailyPanchang.Status.*;
import static com.goodtime.backend.engine.Astronomy.*;

import com.goodtime.backend.domain.Tradition;
import com.goodtime.backend.engine.DailyPanchang.*;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

final class TimingTables {
    // Weekday rows start with Sunday. Slot numbers here are one-based.
    private static final int[] RAHU = {8, 2, 7, 5, 6, 4, 3};
    private static final int[] YAMA = {5, 4, 3, 2, 1, 7, 6};
    private static final int[] GULIKA = {7, 6, 5, 4, 3, 2, 1};
    private static final int[][] DURMUHURTHA = {{14}, {9, 12}, {4}, {8}, {6, 12}, {4, 9}, {1, 2}};
    private static final int[] VARJYAM_START = {50,24,30,40,14,21,30,20,32,30,20,18,21,20,14,14,10,14,56,24,20,10,10,18,16,24,30};
    private static final int[] AMRUTHA_START = {42,48,54,52,38,35,54,44,56,54,44,42,45,44,38,38,34,38,44,48,44,34,34,42,40,48,54};
    private static final String[] CHOG_DAY = {"Udveg", "Char", "Labh", "Amrit", "Kaal", "Shubh", "Rog"};
    private static final String[] CHOG_NIGHT = {"Shubh", "Amrit", "Char", "Rog", "Kaal", "Labh", "Udveg"};
    private static final int[] CHOG_DAY_START = {0,3,6,2,5,1,4};
    private static final int[] CHOG_NIGHT_START = {0,2,4,6,1,3,5};
    private static final String[] GOWRIS = {"Uthi", "Amirdha", "Rogam", "Laabam", "Dhanam", "Sugam", "Soram", "Visham"};
    private static final String[] GOWRI_DAY = {"01234567","17234560","23456071","34567012","45601723","56071234","60712345"};
    private static final String[] GOWRI_NIGHT = {"45670123","56017234","60712345","01234567","17234560","23456071","34560712"};
    private static final Set<String> GOOD_CHOG = Set.of("Labh", "Amrit", "Shubh");

    static void addSolarPeriods(List<Period> periods, LocalDate date, Tradition tradition,
                                Instant sunrise, Instant sunset, Instant nextSunrise) {
        int weekday = date.getDayOfWeek().getValue() % 7;
        if (ordered(sunrise, sunset)) {
            periods.add(slot(RAHU_KALAM, "Rahu Kalam", null, sunrise, sunset, RAHU[weekday], 8));
            periods.add(slot(YAMA_GANDAM, "Yama Gandam", null, sunrise, sunset, YAMA[weekday], 8));
            periods.add(slot(GULIKA_KALAM, "Gulika Kalam", null, sunrise, sunset, GULIKA[weekday], 8));
            for (int segment : DURMUHURTHA[weekday]) {
                periods.add(slot(DURMUHURTHAM, "Durmuhurtham", NOT_GOOD, sunrise, sunset, segment, 15));
            }
            addTradition(periods, tradition, weekday, sunrise, sunset, false);
        }
        if (ordered(sunset, nextSunrise)) {
            if (weekday == 2) periods.add(slot(DURMUHURTHAM, "Durmuhurtham", NOT_GOOD, sunset, nextSunrise, 7, 15));
            addTradition(periods, tradition, weekday, sunset, nextSunrise, true);
        }
    }

    private static void addTradition(List<Period> periods, Tradition tradition, int weekday, Instant from, Instant to, boolean night) {
        for (int i = 0; i < 8; i++) {
            if (tradition.usesChoghadiya()) {
                String[] cycle = night ? CHOG_NIGHT : CHOG_DAY;
                int[] starts = night ? CHOG_NIGHT_START : CHOG_DAY_START;
                String name = cycle[(starts[weekday] + i) % cycle.length];
                Status status = GOOD_CHOG.contains(name) ? GOOD : name.equals("Char") ? OKAY : NOT_GOOD;
                periods.add(slot(CHOGHADIYA, name, status, from, to, i + 1, 8));
            } else if (tradition == Tradition.TAMIL) {
                int index = (night ? GOWRI_NIGHT : GOWRI_DAY)[weekday].charAt(i) - '0';
                Status status = index == 2 || index >= 6 ? NOT_GOOD : GOOD;
                periods.add(slot(GOWRI, GOWRIS[index], status, from, to, i + 1, 8));
            }
        }
    }

    static void addLunarPeriods(List<Period> periods, AngularPeriods.Arc star) {
        int index = star.index();
        periods.add(ghati(VARJYAM, "Varjyam", NOT_GOOD, star, VARJYAM_START[index]));
        if (index == 18) periods.add(ghati(VARJYAM, "Varjyam", NOT_GOOD, star, 20));
        periods.add(ghati(AMRUTHA_GADIYALU, "Amrutha Gadiyalu", GOOD, star, AMRUTHA_START[index]));
    }

    private static Period ghati(Factor factor, String label, Status quality, AngularPeriods.Arc star, int offset) {
        return new Period(factor, label, fraction(star.from(), star.to(), offset, 60),
                fraction(star.from(), star.to(), offset + 4, 60), quality);
    }

    private static Period slot(Factor factor, String label, Status quality, Instant from, Instant to, int index, int count) {
        return new Period(factor, label, fraction(from, to, index - 1, count), fraction(from, to, index, count), quality);
    }

    private static Instant fraction(Instant start, Instant end, int numerator, int divisor) {
        return start.plusNanos(Duration.between(start, end).toNanos() * numerator / divisor);
    }

    private static boolean ordered(Instant a, Instant b) { return a != null && b != null && a.isBefore(b); }

    static List<Period> clipped(List<Period> periods, Instant start, Instant end) {
        if (!start.isBefore(end)) return List.of();
        return periods.stream().filter(p -> p.from().isBefore(end) && p.to().isAfter(start))
                .map(p -> new Period(p.factor(), p.label(), later(p.from(), start), earlier(p.to(), end), p.quality()))
                .sorted(Comparator.comparing(Period::from).thenComparing(Period::factor)).toList();
    }
}
