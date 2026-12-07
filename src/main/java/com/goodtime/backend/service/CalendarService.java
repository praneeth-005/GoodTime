package com.goodtime.backend.service;

import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.*;
import com.goodtime.backend.engine.DailyPanchang;
import java.time.*;
import java.util.*;
import java.util.stream.*;

import org.springframework.stereotype.Service;

@Service
public class CalendarService {
    private final FestivalService festivals;
    private final TimingService timing;

    public CalendarService(FestivalService festivals, TimingService timing) {
        this.festivals = festivals;
        this.timing = timing;
    }

    public TimingDtos.Calendar month(Visitor visitor, UUID profileId, LocationDtos.Request location, int year, int month, String language) {
        if (month < 1 || month > 12 || year < 1900 || year > 2100) throw new IllegalArgumentException("Invalid calendar year or month.");
        YearMonth period = YearMonth.of(year, month);
        TimingService.Context context = timing.context(visitor, profileId, location, null, null);
        var observations = festivals.between(period.atDay(1), period.atEndOfMonth(), context.location().place().tradition(),
                language == null ? context.language() : language);
        var byDate = observations.stream().collect(Collectors.groupingBy(TimingDtos.Observance::date));
        var days = IntStream.rangeClosed(1, period.lengthOfMonth()).mapToObj(day -> {
            LocalDate date = period.atDay(day);
            TimingDtos.Day timings = timing.day(date, context);
            DailyPanchang panchang = timings.panchang();
            Instant at = panchang.sunrise() == null ? panchang.start() : panchang.sunrise();
            long good = timings.slots().stream().filter(slot -> slot.status() == DailyPanchang.Status.GOOD).count();
            return new TimingDtos.CalendarDay(date, panchang.sunrise(), panchang.sunset(), elementAt(panchang.tithi(), at),
                    elementAt(panchang.nakshatra(), at), good, byDate.getOrDefault(date, List.of()), panchang.warnings());
        }).toList();
        return new TimingDtos.Calendar(year, month, context.profileId(), context.location().response(), days, observations);
    }

    private static String elementAt(List<DailyPanchang.Element> elements, Instant at) {
        var element = TimingService.elementAt(elements, at);
        return element == null ? null : element.name();
    }
}
