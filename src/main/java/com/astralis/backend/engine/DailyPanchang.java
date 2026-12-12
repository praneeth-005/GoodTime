package com.astralis.backend.engine;

import java.time.*;
import java.util.List;

public record DailyPanchang(
        LocalDate date, Instant start, Instant end, Instant sunrise, Instant sunset,
        List<Element> tithi, List<Element> nakshatra, List<Element> yoga, List<Element> karana,
        Metadata calendar, List<Period> intervals, List<String> warnings) {
    public record Element(int number, String name, Instant from, Instant to, String rashi) {}
    public record Metadata(String samvatsaram, String ayanam, String ritu, String masa, boolean adhikaMasa) {}
    public enum Factor { RAHU_KALAM, YAMA_GANDAM, GULIKA_KALAM, DURMUHURTHAM, VARJYAM, AMRUTHA_GADIYALU, CHOGHADIYA, GOWRI }
    public enum Status { GOOD, OKAY, NOT_GOOD }
    public record Period(Factor factor, String label, Instant from, Instant to, Status quality) {}
}
