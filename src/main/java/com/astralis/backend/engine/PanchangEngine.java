package com.astralis.backend.engine;

import static com.astralis.backend.engine.Astronomy.*;

import com.astralis.backend.domain.*;
import com.astralis.backend.engine.DailyPanchang.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public final class PanchangEngine {
    private static final String[] RASHI = {"Mesha", "Vrishabha", "Mithuna", "Karka", "Simha", "Kanya", "Tula", "Vrischika", "Dhanu", "Makara", "Kumbha", "Meena"};
    private static final String[] TITHI = "Pratipada,Dwitiya,Tritiya,Chaturthi,Panchami,Shashthi,Saptami,Ashtami,Navami,Dashami,Ekadashi,Dwadashi,Trayodashi,Chaturdashi".split(",");
    private static final String[] YOGA = "Vishkambha,Priti,Ayushman,Saubhagya,Shobhana,Atiganda,Sukarma,Dhriti,Shula,Ganda,Vriddhi,Dhruva,Vyaghata,Harshana,Vajra,Siddhi,Vyatipata,Variyana,Parigha,Shiva,Siddha,Sadhya,Shubha,Shukla,Brahma,Indra,Vaidhriti".split(",");
    private static final String[] KARANA = "Bava,Balava,Kaulava,Taitila,Garaja,Vanija,Vishti".split(",");
    private static final String[] MASA = "Chaitra,Vaisakha,Jyeshtha,Ashadha,Shravana,Bhadrapada,Ashwin,Kartika,Margashirsha,Pausha,Magha,Phalguna".split(",");
    private static final String[] RITU = "Vasanta,Grishma,Varsha,Sharad,Hemanta,Shishira".split(",");
    private static final String[] YEARS = ("Prabhava,Vibhava,Shukla,Pramoda,Prajotpatti,Angirasa,Srimukha,Bhava,Yuva,Dhatri,"
            + "Ishvara,Bahudhanya,Pramathi,Vikrama,Vrisha,Chitrabhanu,Svabhanu,Tarana,Parthiva,Vyaya,"
            + "Sarvajit,Sarvadhari,Virodhi,Vikriti,Khara,Nandana,Vijaya,Jaya,Manmatha,Durmukhi,"
            + "Hevilambi,Vilambi,Vikari,Sharvari,Plava,Shubhakrit,Shobhakrit,Krodhi,Vishvavasu,Parabhava,"
            + "Plavanga,Kilaka,Saumya,Sadharana,Virodhikrit,Paridhavi,Pramadi,Ananda,Rakshasa,Nala,"
            + "Pingala,Kalayukti,Siddharthi,Raudra,Durmati,Dundubhi,Rudhirodgari,Raktakshi,Krodhana,Akshaya").split(",");
    private static final Nakshatra[] STARS = Nakshatra.values();
    private final Astronomy astronomy = new Astronomy();

    public record BirthWindow(Nakshatra nakshatra, String name, String rashi, Instant from, Instant to) {}
    public record Observance(LocalDate date, String name, String description, Tradition tradition) {}

    public List<Observance> observances(LocalDate start, LocalDate end, Place place) {
        var zone = place.zone();
        Instant from = start.minusDays(3).atStartOfDay(zone).toInstant();
        Instant to = end.plusDays(4).atStartOfDay(zone).toInstant();
        var marks = new HashMap<LocalDate, Astronomy.SolarEvents>();
        var result = new ArrayList<Observance>();
        for (var arc : AngularPeriods.divide(from, to, 30, astronomy::elongation)) {
            Instant middle = arc.from().plusSeconds((arc.to().getEpochSecond() - arc.from().getEpochSecond()) / 2);
            var approximateDay = middle.atZone(zone).toLocalDate();
            for (var rule : festivalRules(arc.index(), approximateDay, middle, place.tradition())) {
                LocalDate best = null;
                for (LocalDate day = arc.from().atZone(zone).toLocalDate().minusDays(1);
                        !day.isAfter(arc.to().atZone(zone).toLocalDate()); day = day.plusDays(1)) {
                    var solar = marks.computeIfAbsent(day, date -> astronomy.solarEvents(date, place));
                    LocalDate next = day.plusDays(1);
                    Instant anchor = switch (rule.anchor()) {
                        case SUNRISE -> solar.sunrise();
                        case NOON -> solar.sunrise() == null || solar.sunset() == null ? null
                                : solar.sunrise().plusSeconds((solar.sunset().getEpochSecond() - solar.sunrise().getEpochSecond()) / 2);
                        case SUNSET -> solar.sunset() == null ? null : solar.sunset().plusSeconds(1800);
                        case NIGHT -> next.atStartOfDay(zone).toInstant();
                        case MOONRISE -> astronomy.moonrise(day, place);
                    };
                    if (anchor != null && !anchor.isBefore(arc.from()) && anchor.isBefore(arc.to())) {
                        best = day;
                        if (rule.anchor() == Anchor.SUNRISE && arc.index() != 10 && arc.index() != 25) break;
                    }
                }
                if (best == null) {
                    // A short tithi may fall between consecutive reference times.
                    best = approximateDay;
                }
                best = best.plusDays(rule.offset());
                if (!best.isBefore(start) && !best.isAfter(end)) {
                    result.add(new Observance(best, rule.name(), rule.description(), rule.tradition()));
                }
            }
        }
        return result.stream().distinct().toList();
    }

    private enum Anchor { SUNRISE, NOON, SUNSET, NIGHT, MOONRISE }
    private record FestivalRule(String name, Anchor anchor, String description, int offset, Tradition tradition) {
        FestivalRule(String name, Anchor anchor, String description) { this(name, anchor, description, 0, null); }
    }

    private List<FestivalRule> festivalRules(int tithi, LocalDate date, Instant instant, Tradition tradition) {
        var rules = new ArrayList<FestivalRule>();
        switch (tithi) {
            case 10, 25 -> rules.add(new FestivalRule("Ekadashi", Anchor.SUNRISE, "Eleventh lunar day observance."));
            case 12, 27 -> rules.add(new FestivalRule("Pradosham", Anchor.SUNSET, "Trayodashi evening observance."));
            case 14 -> rules.add(new FestivalRule("Purnima", Anchor.SUNRISE, "Full moon tithi observance."));
            case 18 -> rules.add(new FestivalRule("Sankashti Chaturthi", Anchor.MOONRISE, "Waning Chaturthi moonrise observance."));
            case 29 -> rules.add(new FestivalRule("Amavasya", Anchor.SUNRISE, "New moon tithi observance."));
            default -> { }
        }
        if (!Set.of(0, 3, 7, 8, 9, 14, 22, 28, 29).contains(tithi)) return rules;
        var month = metadata(date, instant);
        if (month.adhikaMasa()) return rules;
        switch (month.masa()) {
            case "Chaitra" -> {
                if (tithi == 0 && (tradition == Tradition.TELUGU || tradition == Tradition.KANNADA))
                    rules.add(new FestivalRule("Ugadi", Anchor.SUNRISE, "Lunisolar New Year.", 0, tradition));
                if (tithi == 8) rules.add(new FestivalRule("Rama Navami", Anchor.NOON, "Celebration of the birth of Rama."));
            }
            case "Shravana" -> {
                if (tithi == 14) rules.add(new FestivalRule("Raksha Bandhan", Anchor.NOON, "Festival centered on the bond between siblings."));
                if (tithi == 22) rules.add(new FestivalRule("Krishna Janmashtami", Anchor.NIGHT, "Celebration of the birth of Krishna."));
            }
            case "Bhadrapada" -> {
                if (tithi == 3) rules.add(new FestivalRule("Ganesh Chaturthi", Anchor.NOON, "Festival honoring Ganesha."));
            }
            case "Ashwin" -> {
                if (tithi == 7) rules.add(new FestivalRule("Durga Ashtami", Anchor.SUNRISE, "Eighth day of autumn Navaratri."));
                if (tithi == 9) rules.add(new FestivalRule("Vijayadashami", Anchor.NOON, "Closing observance of autumn Navaratri."));
                if (tithi == 29) rules.add(new FestivalRule("Diwali", Anchor.SUNSET, "Festival of lights."));
            }
            case "Magha" -> {
                if (tithi == 28) rules.add(new FestivalRule("Maha Shivaratri", Anchor.NIGHT, "Night of devotional observance honoring Shiva."));
            }
            case "Phalguna" -> {
                if (tithi == 14) rules.add(new FestivalRule("Holi", Anchor.SUNSET, "Spring festival of colors.", 1, null));
            }
            default -> { }
        }
        return rules;
    }

    public List<BirthWindow> birthWindows(LocalDate date, ZoneId zone) {
        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();
        var stars = AngularPeriods.divide(start, end, 27, astronomy::siderealMoon);
        var signs = AngularPeriods.divide(start, end, 12, astronomy::siderealMoon);
        var result = new ArrayList<BirthWindow>();
        for (var star : stars) {
            for (var sign : signs) {
                Instant from = later(star.from(), sign.from());
                Instant to = earlier(star.to(), sign.to());
                if (from.isBefore(to)) {
                    Nakshatra name = STARS[star.index()];
                    result.add(new BirthWindow(name, name.displayName(), RASHI[sign.index()], from, to));
                }
            }
        }
        return List.copyOf(result);
    }

    public DailyPanchang calculate(LocalDate date, Place place) {
        ZoneId zone = place.zone();
        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();
        var previous = astronomy.solarEvents(date.minusDays(1), place);
        var solar = astronomy.solarEvents(date, place);
        var following = astronomy.solarEvents(date.plusDays(1), place);
        var periods = new ArrayList<Period>();
        TimingTables.addSolarPeriods(periods, date.minusDays(1), place.tradition(), previous.sunrise(), previous.sunset(), solar.sunrise());
        TimingTables.addSolarPeriods(periods, date, place.tradition(), solar.sunrise(), solar.sunset(), following.sunrise());

        var lunar = AngularPeriods.divide(start.minusSeconds(129600), end.plusSeconds(129600), 27, astronomy::siderealMoon);
        for (int index = 1; index < lunar.size() - 1; index++) TimingTables.addLunarPeriods(periods, lunar.get(index));

        var tithi = AngularPeriods.divide(start, end, 30, astronomy::elongation).stream()
                .map(arc -> element(arc, tithiName(arc.index()), null)).toList();
        var stars = birthWindows(date, zone).stream().map(w ->
                new Element(w.nakshatra.ordinal() + 1, w.name, w.from, w.to, w.rashi)).toList();
        var yoga = AngularPeriods.divide(start, end, 27, instant -> astronomy.siderealMoon(instant) + astronomy.siderealSun(instant))
                .stream().map(arc -> element(arc, YOGA[arc.index()], null)).toList();
        var karana = AngularPeriods.divide(start, end, 60, astronomy::elongation).stream()
                .map(arc -> element(arc, karanaName(arc.index()), null)).toList();
        var warnings = new ArrayList<String>();
        if (!start.isBefore(end)) warnings.add("This civil date did not exist in the selected time zone.");
        if (solar.sunrise() == null || solar.sunset() == null || previous.sunset() == null || following.sunrise() == null) {
            warnings.add("One or more sunrise- or sunset-based intervals are unavailable for this location and date.");
        }
        Instant anchor = solar.sunrise() == null ? start : solar.sunrise();
        return new DailyPanchang(date, start, end, solar.sunrise(), solar.sunset(), tithi, stars, yoga, karana,
                metadata(date, anchor), TimingTables.clipped(periods, start, end), List.copyOf(warnings));
    }

    private Metadata metadata(LocalDate date, Instant anchor) {
        Instant last = nearestNewMoon(anchor, -1);
        Instant next = nearestNewMoon(anchor, 1);
        int startSign = (int) (astronomy.siderealSun(last) / 30);
        int nextSign = (int) (astronomy.siderealSun(next) / 30);
        int month = (startSign + 1) % 12;
        int year = date.getYear() - (date.getMonthValue() <= 4 && month >= 9 ? 1 : 0);
        int solarSign = (int) (astronomy.siderealSun(anchor) / 30);
        boolean northern = solarSign < 3 || solarSign >= 9;
        return new Metadata(YEARS[Math.floorMod(year - 1987, 60)], northern ? "Uttarayana" : "Dakshinayana",
                RITU[month / 2], MASA[month], startSign == nextSign);
    }

    private Instant nearestNewMoon(Instant anchor, int direction) {
        Instant last = anchor;
        double lastAngle = astronomy.elongation(last);
        for (int i = 0; i < 33; i++) {
            Instant probe = last.plusSeconds(direction * 86400L);
            double angle = astronomy.elongation(probe);
            if (direction > 0 ? angle < lastAngle : angle > lastAngle) {
                return boundary(earlier(probe, last), later(probe, last), instant -> astronomy.elongation(instant) < 180);
            }
            last = probe;
            lastAngle = angle;
        }
        throw new IllegalStateException("New moon could not be bracketed");
    }

    private static Element element(AngularPeriods.Arc arc, String name, String rashi) {
        return new Element(arc.index() + 1, name, arc.from(), arc.to(), rashi);
    }

    private static String tithiName(int index) {
        if (index == 14) return "Purnima";
        if (index == 29) return "Amavasya";
        return (index < 15 ? "Shukla " : "Krishna ") + TITHI[index % 15];
    }

    private static String karanaName(int index) {
        return switch (index) {
            case 0 -> "Kimstughna";
            case 57 -> "Shakuni";
            case 58 -> "Chatushpada";
            case 59 -> "Naga";
            default -> KARANA[(index - 1) % 7];
        };
    }
}
