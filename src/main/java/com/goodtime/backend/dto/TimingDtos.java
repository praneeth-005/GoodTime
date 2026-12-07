package com.goodtime.backend.dto;

import com.goodtime.backend.domain.RuleSet;
import com.goodtime.backend.engine.DailyPanchang;
import com.goodtime.backend.engine.MuhuratEngine.Slot;
import com.goodtime.backend.engine.PanchangEngine.BirthWindow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public final class TimingDtos {
    private TimingDtos() {}

    public record BirthResponse(LocalDate dob, String timezone, List<BirthWindow> windows) {}
    public record Preview(@NotNull LocalDate startDate, @Min(1) @Max(31) Integer days, @Min(1) @Max(3660) Integer page,
                          UUID profileId, @Valid LocationDtos.Request location, @Size(max = 40) String birthNakshatra,
                          RuleSet rules) {}
    public record Day(DailyPanchang panchang, List<Slot> slots, List<Observance> festivals) {}
    public record Timeline(UUID profileId, LocationDtos.Response location, LocalDate startDate, int days, int page, LocalDate nextStartDate,
                           List<Day> timeline) {}
    public record Now(UUID profileId, LocationDtos.Response location, Instant now, LocalDate date, Slot current, Slot next,
                      DailyPanchang.Element currentTithi, DailyPanchang.Element currentNakshatra,
                      Instant nextTransitionAt, Double remainingMinutes, DailyPanchang panchang, List<Observance> festivals) {}
    public record Observance(LocalDate date, String name, String tradition, String description, Map<String, String> localizedNames) {}
    public record CalendarDay(LocalDate date, Instant sunrise, Instant sunset, String tithi, String nakshatra, long goodWindowCount,
                              List<Observance> festivals, List<String> warnings) {}
    public record Calendar(int year, int month, UUID profileId, LocationDtos.Response location, List<CalendarDay> days,
                           List<Observance> festivals) {}
}
