package com.astralis.backend.engine;

import static com.astralis.backend.engine.DailyPanchang.Factor.*;
import static com.astralis.backend.engine.DailyPanchang.Status.*;
import static org.assertj.core.api.Assertions.*;

import com.astralis.backend.domain.*;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class PanchangEngineTest {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Place DELHI = new Place(28.6139, 77.2090, IST, "New Delhi", Tradition.HINDI);
    private final Astronomy astronomy = new Astronomy();
    private final PanchangEngine engine = new PanchangEngine();
    private final MuhuratEngine muhurat = new MuhuratEngine();

    @Test
    void calculatesNoaaSolarEventsForDelhiAndHandlesPolarNight() {
        LocalDate date = LocalDate.of(2026, 12, 6);
        var sun = astronomy.solarEvents(date, DELHI);
        assertNear(sun.sunrise(), date.atTime(7, 0).atZone(IST).toInstant(), 180);
        assertNear(sun.sunset(), date.atTime(17, 24).atZone(IST).toInstant(), 180);

        var tromso = new Place(69.6492, 18.9553, ZoneId.of("Europe/Oslo"), "Tromsø", Tradition.GENERAL);
        var winter = engine.calculate(LocalDate.of(2026, 12, 21), tromso);
        assertThat(winter.sunrise()).isNull();
        assertThat(winter.warnings()).isNotEmpty();
        assertThat(winter.intervals()).noneMatch(period -> period.factor() == RAHU_KALAM);
    }

    @Test
    void weekdayRahuYamaAndGulikaUseTheActualDaylightEighths() {
        LocalDate sunday = LocalDate.of(2026, 12, 6);
        int[][] expected = {{8,5,7}, {2,4,6}, {7,3,5}, {5,2,4}, {6,1,3}, {4,7,2}, {3,6,1}};
        var factors = List.of(RAHU_KALAM, YAMA_GANDAM, GULIKA_KALAM);
        for (int offset = 0; offset < 7; offset++) {
            var day = engine.calculate(sunday.plusDays(offset), DELHI);
            long daylight = Duration.between(day.sunrise(), day.sunset()).toNanos();
            for (int index = 0; index < 3; index++) {
                var factor = factors.get(index);
                var interval = day.intervals().stream().filter(p -> p.factor() == factor).findFirst().orElseThrow();
                int slot = expected[offset][index];
                assertThat(interval.from()).isEqualTo(day.sunrise().plusNanos(daylight * (slot - 1) / 8));
                assertThat(interval.to()).isEqualTo(day.sunrise().plusNanos(daylight * slot / 8));
            }
        }
    }

    @Test
    void findsRealNakshatraTransitionsAndCoversADaylightSavingFold() {
        Instant meeusExample = Instant.parse("1992-04-11T23:59:02Z");
        assertThat(astronomy.moonLongitude(meeusExample)).isCloseTo(133.162655, within(0.01));
        LocalDate date = LocalDate.of(2026, 12, 6);
        var windows = engine.birthWindows(date, IST);
        assertThat(windows).extracting(PanchangEngine.BirthWindow::nakshatra).contains(Nakshatra.SWATI, Nakshatra.VISHAKHA);
        assertThat(windows.getFirst().from()).isEqualTo(date.atStartOfDay(IST).toInstant());
        assertThat(windows.getLast().to()).isEqualTo(date.plusDays(1).atStartOfDay(IST).toInstant());
        Instant transition = windows.stream().filter(window -> window.nakshatra() == Nakshatra.VISHAKHA).findFirst().orElseThrow().from();
        double vishakhaStart = 15 * 360.0 / 27;
        assertThat(astronomy.siderealMoon(transition.minusSeconds(1))).isLessThan(vishakhaStart);
        assertThat(astronomy.siderealMoon(transition)).isGreaterThanOrEqualTo(vishakhaStart);
        // Drik Panchang New Delhi monthly table, 6 December 2026.
        assertNear(transition, date.atTime(13, 38).atZone(IST).toInstant(), 180);

        ZoneId newYork = ZoneId.of("America/New_York");
        var ny = new Place(40.7128, -74.0060, newYork, "New York", Tradition.GENERAL);
        var dstDay = engine.calculate(LocalDate.of(2026, 11, 1), ny);
        assertThat(Duration.between(dstDay.start(), dstDay.end())).isEqualTo(Duration.ofHours(25));
        assertContinuous(muhurat.merge(dstDay, Nakshatra.UNKNOWN, RuleSet.DEFAULT), dstDay);
    }

    @Test
    void inlineRulesRecalculateRahuButCannotOverrideFixedAdverseFactors() {
        var amaravati = new Place(16.5730, 80.3575, IST, "Amaravati", Tradition.GENERAL);
        var day = engine.calculate(LocalDate.of(2026, 12, 6), amaravati);
        var normal = muhurat.merge(day, Nakshatra.UNKNOWN, RuleSet.DEFAULT);
        RuleSet overrides = new RuleSet(Rule.NOT_USED, Rule.OKAY, Rule.NOT_USED);
        var preview = muhurat.merge(day, Nakshatra.UNKNOWN, RuleSet.DEFAULT.withOverrides(overrides));
        assertThat(normal).anyMatch(slot -> slot.primaryFactor().equals(RAHU_KALAM.name()) && slot.status() == NOT_GOOD);
        assertThat(preview).noneMatch(slot -> slot.primaryFactor().equals(RAHU_KALAM.name()));
        for (var period : day.intervals()) {
            if (period.factor() == DURMUHURTHAM || period.factor() == VARJYAM)
                assertThat(preview).filteredOn(slot -> slot.from().isBefore(period.to()) && slot.to().isAfter(period.from()))
                        .allMatch(slot -> slot.status() == NOT_GOOD);
        }
        assertContinuous(preview, day);
    }

    private static void assertContinuous(List<MuhuratEngine.Slot> slots, DailyPanchang day) {
        assertThat(slots.getFirst().from()).isEqualTo(day.start());
        assertThat(slots.getLast().to()).isEqualTo(day.end());
        for (int i = 1; i < slots.size(); i++) assertThat(slots.get(i).from()).isEqualTo(slots.get(i - 1).to());
    }

    private static void assertNear(Instant actual, Instant expected, long seconds) {
        assertThat(actual).isNotNull();
        assertThat(Duration.between(actual, expected).abs()).isLessThanOrEqualTo(Duration.ofSeconds(seconds));
    }
}
