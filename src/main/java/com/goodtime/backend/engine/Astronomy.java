package com.goodtime.backend.engine;

import com.goodtime.backend.domain.Place;
import java.time.*;
import java.util.function.ToDoubleFunction;

/** Meeus chapter 47 lunar longitude, and NOAA/Meeus apparent solar position. */
public final class Astronomy {
    private static final double J2000 = 2451545.0;
    private static final double UNIX_EPOCH_JD = 2440587.5;
    // Meeus table 47.A: mean elongation, solar anomaly, lunar anomaly, latitude argument, microdegrees.
    private static final int[][] LUNAR_TERMS = {
{0, 0, 1, 0, 6288774},
        {2, 0, -1, 0, 1274027},
        {2, 0, 0, 0, 658314},
        {0, 0, 2, 0, 213618},
        {0, 1, 0, 0, -185116},
        {0, 0, 0, 2, -114332},
        {2, 0, -2, 0, 58793},
        {2, -1, -1, 0, 57066},
        {2, 0, 1, 0, 53322},
        {2, -1, 0, 0, 45758},
        {0, 1, -1, 0, -40923},
        {1, 0, 0, 0, -34720},
        {0, 1, 1, 0, -30383},
        {2, 0, 0, -2, 15327},
        {0, 0, 1, 2, -12528},
        {0, 0, 1, -2, 10980},
        {4, 0, -1, 0, 10675},
        {0, 0, 3, 0, 10034},
        {4, 0, -2, 0, 8548},
        {2, 1, -1, 0, -7888},
        {2, 1, 0, 0, -6766},
        {1, 0, -1, 0, -5163},
        {1, 1, 0, 0, 4987},
        {2, -1, 1, 0, 4036},
        {2, 0, 2, 0, 3994},
        {4, 0, 0, 0, 3861},
        {2, 0, -3, 0, 3665},
        {0, 1, -2, 0, -2689},
        {2, 0, -1, 2, -2602},
        {2, -1, -2, 0, 2390},
        {1, 0, 1, 0, -2348},
        {2, -2, 0, 0, 2236},
        {0, 1, 2, 0, -2120},
        {0, 2, 0, 0, -2069},
        {2, -2, -1, 0, 2048},
        {2, 0, 1, -2, -1773},
        {2, 0, 0, 2, -1595},
        {4, -1, -1, 0, 1215},
        {0, 0, 2, 2, -1110},
        {3, 0, -1, 0, -892},
        {2, 1, 1, 0, -810},
        {4, -1, -2, 0, 759},
        {0, 2, -1, 0, -713},
        {2, 2, -1, 0, -700},
        {2, 1, -2, 0, 691},
        {2, -1, 0, -2, 596},
        {4, 0, 1, 0, 549},
        {0, 0, 4, 0, 537},
        {4, -1, 0, 0, 520},
        {1, 0, -2, 0, -487},
        {2, 1, 0, -2, -399},
        {0, 0, 2, -2, -381},
        {1, 1, 1, 0, 351},
        {3, 0, -2, 0, -340},
        {4, 0, -3, 0, 330},
        {2, -1, 2, 0, 327},
        {0, 2, 1, 0, -323},
        {1, 1, -1, 0, 299},
        {2, 0, 3, 0, 294}
    };
    private static final int[] DELTA_T = { -3, 10, 21, 24, 24, 29, 33, 40, 50, 57, 64, 66, 69, 70, 78, 93, 113, 135, 156, 180, 203 };

    public record SolarEvents(Instant sunrise, Instant sunset) {}

    private record Solar(double longitude, double declination, double equationOfTime) {}

    public double sunLongitude(Instant instant) { return solar(centuries(instant)).longitude; }

    public double lahiriAyanamsa(Instant instant) {
        double t = centuries(instant);
        return 23.857092 + (5028.796195 * t + 1.1054348 * t * t) / 3600;
    }

    public double moonLongitude(Instant instant) {
        double t = centuries(instant);
        double l = normalize(218.3164477 + t * (481267.88123421 + t * (-0.0015786 + t * (1.0 / 538841 - t / 65194000))));
        double d = normalize(297.8501921 + t * (445267.1114034 + t * (-0.0018819 + t * (1.0 / 545868 - t / 113065000))));
        double m = normalize(357.5291092 + t * (35999.0502909 + t * (-0.0001536 + t / 24490000)));
        double mp = normalize(134.9633964 + t * (477198.8675055 + t * (0.0087414 + t * (1.0 / 69699 - t / 14712000))));
        double f = normalize(93.2720950 + t * (483202.0175233 + t * (-0.0036539 + t * (-1.0 / 3526000 + t / 863310000))));
        double e = 1 - 0.002516 * t - 0.0000074 * t * t;
        double correction = 3958 * sin(119.75 + 131.849 * t) + 1962 * sin(l - f) + 318 * sin(53.09 + 479264.29 * t);
        for (int[] term : LUNAR_TERMS) {
            double weight = switch (Math.abs(term[1])) { case 1 -> e; case 2 -> e * e; default -> 1; };
            correction += term[4] * weight * sin(term[0] * d + term[1] * m + term[2] * mp + term[3] * f);
        }
        return normalize(l + correction / 1_000_000 - 0.00478 * sin(125.04 - 1934.136 * t));
    }

    public double siderealMoon(Instant instant) { return normalize(moonLongitude(instant) - lahiriAyanamsa(instant)); }
    public double siderealSun(Instant instant) { return normalize(sunLongitude(instant) - lahiriAyanamsa(instant)); }
    public double elongation(Instant instant) { return normalize(moonLongitude(instant) - sunLongitude(instant)); }

    public SolarEvents solarEvents(LocalDate date, Place place) {
        Instant start = date.atStartOfDay(place.zone()).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(place.zone()).toInstant();
        ToDoubleFunction<Instant> height = instant -> altitude(instant, place) + 0.833;
        Instant sunrise = null;
        Instant sunset = null;
        double previous = height.applyAsDouble(start);
        for (Instant from = start; from.isBefore(end); ) {
            Instant to = earlier(from.plusSeconds(300), end);
            double current = height.applyAsDouble(to);
            if ((previous < 0) != (current < 0)) {
                boolean rising = previous < 0;
                Instant crossing = boundary(from, to, instant -> (height.applyAsDouble(instant) >= 0) == rising);
                if (crossing.isBefore(end)) {
                    if (rising && sunrise == null) sunrise = crossing;
                    if (!rising && sunset == null) sunset = crossing;
                }
            }
            from = to;
            previous = current;
        }
        return new SolarEvents(sunrise, sunset);
    }

    public Instant moonrise(LocalDate date, Place place) {
        Instant start = date.atStartOfDay(place.zone()).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(place.zone()).toInstant();
        double prior = moonAltitude(start, place);
        for (Instant from = start; from.isBefore(end); ) {
            Instant to = earlier(from.plusSeconds(1200), end);
            double next = moonAltitude(to, place);
            if (prior < 0.125 && next >= 0.125) {
                Instant rise = boundary(from, to, point -> moonAltitude(point, place) >= 0.125);
                return rise.isBefore(end) ? rise : null;
            }
            from = to;
            prior = next;
        }
        return null;
    }

    private double moonAltitude(Instant instant, Place place) {
        double t = centuries(instant);
        double f = normalize(93.272095 + 483202.0175233 * t);
        double d = normalize(297.8501921 + 445267.1114034 * t);
        double mp = normalize(134.9633964 + 477198.8675055 * t);
        // Dominant lunar latitude terms. The observance uses the date of moonrise.
        double latitude = 5.128 * sin(f) + .281 * sin(mp + f) + .278 * sin(mp - f)
                + .173 * sin(2 * d - f) + .055 * sin(2 * d + f - mp);
        double longitude = moonLongitude(instant);
        double e = 23.4393 - .0130 * t;
        double declination = Math.asin(sin(latitude) * cos(e) + cos(latitude) * sin(e) * sin(longitude));
        double ascension = Math.toDegrees(Math.atan2(sin(longitude) * cos(e) - Math.tan(Math.toRadians(latitude)) * sin(e), cos(longitude)));
        double days = instant.getEpochSecond() / 86400.0 + UNIX_EPOCH_JD - J2000;
        double hour = normalize(280.46061837 + 360.98564736629 * days + place.longitude() - ascension);
        return Math.toDegrees(Math.asin(sin(place.latitude()) * Math.sin(declination)
                + cos(place.latitude()) * Math.cos(declination) * cos(hour)));
    }

    private static double altitude(Instant instant, Place place) {
        Solar solar = solar(centuries(instant));
        double utcMinutes = Math.floorMod(instant.getEpochSecond(), 86400) / 60.0;
        double hourAngle = normalize((utcMinutes + solar.equationOfTime + 4 * place.longitude()) / 4) - 180;
        double height = sin(place.latitude()) * sin(solar.declination)
                + cos(place.latitude()) * cos(solar.declination) * cos(hourAngle);
        return Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, height))));
    }

    private static Solar solar(double t) {
        double l = normalize(280.46646 + t * (36000.76983 + 0.0003032 * t));
        double m = normalize(357.52911 + t * (35999.05029 - 0.0001537 * t));
        double e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t);
        double center = sin(m) * (1.914602 - t * (0.004817 + 0.000014 * t))
                + sin(2 * m) * (0.019993 - 0.000101 * t) + 0.000289 * sin(3 * m);
        double omega = 125.04 - 1934.136 * t;
        double longitude = normalize(l + center - 0.00569 - 0.00478 * sin(omega));
        double meanObliquity = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - 0.001813 * t))) / 60) / 60;
        double obliquity = meanObliquity + 0.00256 * cos(omega);
        double y = Math.pow(Math.tan(Math.toRadians(obliquity / 2)), 2);
        double equation = y * sin(2 * l) - 2 * e * sin(m) + 4 * e * y * sin(m) * cos(2 * l)
                - 0.5 * y * y * sin(4 * l) - 1.25 * e * e * sin(2 * m);
        return new Solar(longitude, Math.toDegrees(Math.asin(sin(obliquity) * sin(longitude))),
                4 * Math.toDegrees(equation));
    }

    private static double centuries(Instant instant) {
        double jd = UNIX_EPOCH_JD + (instant.getEpochSecond() + instant.getNano() / 1e9) / 86400;
        double decade = Math.clamp((2000 + (jd - J2000) / 365.2425 - 1900) / 10, 0, DELTA_T.length - 1);
        int index = Math.min((int) decade, DELTA_T.length - 2);
        double deltaT = DELTA_T[index] + (decade - index) * (DELTA_T[index + 1] - DELTA_T[index]);
        return (jd + deltaT / 86400 - J2000) / 36525;
    }

    static Instant boundary(Instant before, Instant after, java.util.function.Predicate<Instant> inNewPeriod) {
        while (after.getEpochSecond() - before.getEpochSecond() > 1) {
            Instant middle = Instant.ofEpochSecond((after.getEpochSecond() + before.getEpochSecond()) >> 1);
            if (inNewPeriod.test(middle)) after = middle;
            else before = middle;
        }
        return after;
    }

    static Instant earlier(Instant a, Instant b) { return a.isBefore(b) ? a : b; }
    static Instant later(Instant a, Instant b) { return a.isAfter(b) ? a : b; }
    static double normalize(double angle) { return angle - 360 * Math.floor(angle / 360); }
    private static double sin(double angle) { return Math.sin(Math.toRadians(angle)); }
    private static double cos(double angle) { return Math.cos(Math.toRadians(angle)); }
}
