package com.goodtime.backend.controller;

import static com.goodtime.backend.config.VisitorFilter.ATTRIBUTE;

import com.goodtime.backend.domain.Visitor;
import com.goodtime.backend.dto.*;
import com.goodtime.backend.service.*;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class TimingController {
    private final TimingService timing;
    private final CalendarService calendars;
    private final MuhuratFinder finder;

    public TimingController(TimingService timing, CalendarService calendars, MuhuratFinder finder) {
        this.timing = timing;
        this.calendars = calendars;
        this.finder = finder;
    }

    @GetMapping("/muhurat/finder")
    MuhuratFinder.Result finder(@RequestAttribute(ATTRIBUTE) Visitor visitor,
                               @RequestParam(required = false) UUID profileId,
                               @RequestParam MuhuratFinder.Activity activity,
                               @RequestParam(defaultValue = "14") int days) {
        return finder.find(visitor, profileId, activity, days);
    }

    @GetMapping("/muhurat/now")
    TimingDtos.Now now(@RequestAttribute(ATTRIBUTE) Visitor visitor, @RequestParam(required = false) UUID profileId,
                       @RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng,
                       @RequestParam(required = false) String tz, @RequestParam(required = false) String tradition) {
        return timing.now(visitor, profileId, location(lat, lng, tz, tradition));
    }

    @GetMapping("/muhurat/timeline")
    TimingDtos.Timeline timeline(@RequestAttribute(ATTRIBUTE) Visitor visitor, @RequestParam(required = false) UUID profileId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                        @RequestParam(defaultValue = "3") int days, @RequestParam(defaultValue = "1") int page,
                        @RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng,
                        @RequestParam(required = false) String tz, @RequestParam(required = false) String tradition) {
        return timing.timeline(visitor, profileId, location(lat, lng, tz, tradition), startDate, days, page, null, null);
    }

    @PostMapping("/muhurat/timeline/preview")
    TimingDtos.Timeline preview(@RequestAttribute(ATTRIBUTE) Visitor visitor, @Valid @RequestBody TimingDtos.Preview request) {
        return timing.timeline(visitor, request.profileId(), request.location(), request.startDate(),
                request.days() == null ? 3 : request.days(), request.page() == null ? 1 : request.page(),
                request.birthNakshatra(), request.rules());
    }

    @GetMapping("/calendar/{year}/{month}")
    TimingDtos.Calendar calendar(@RequestAttribute(ATTRIBUTE) Visitor visitor, @PathVariable int year, @PathVariable int month,
                         @RequestParam(required = false) UUID profileId, @RequestParam(required = false) Double lat,
                         @RequestParam(required = false) Double lng, @RequestParam(required = false) String tz,
                         @RequestParam(required = false) String tradition, @RequestParam(required = false) String lang) {
        return calendars.month(visitor, profileId, location(lat, lng, tz, tradition), year, month, lang);
    }

    private LocationDtos.Request location(Double lat, Double lng, String tz, String tradition) {
        return new LocationDtos.Request(lat, lng, tz, null, tradition, null);
    }
}
