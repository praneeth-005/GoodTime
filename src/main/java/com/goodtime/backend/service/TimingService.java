package com.goodtime.backend.service;

import com.goodtime.backend.domain.*;
import com.goodtime.backend.dto.*;
import com.goodtime.backend.engine.DailyPanchang;
import com.goodtime.backend.engine.MuhuratEngine;
import com.goodtime.backend.engine.MuhuratEngine.Slot;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

@Service
public class TimingService {
    record Context(UserProfile profile, LocationService.Resolution location, Nakshatra star, RuleSet rules) {
        UUID profileId() { return profile == null ? null : profile.id(); }
        String language() { return profile == null ? "en" : profile.languageCode(); }
    }

    private final ProfileService profiles;
    private final LocationService locations;
    private final PanchangService panchang;
    private final MuhuratEngine muhurat;
    private final FestivalService festivals;
    private final Clock clock;

    public TimingService(ProfileService profiles, LocationService locations, PanchangService panchang, MuhuratEngine muhurat,
                         FestivalService festivals, Clock clock) {
        this.profiles = profiles;
        this.locations = locations;
        this.panchang = panchang;
        this.muhurat = muhurat;
        this.festivals = festivals;
        this.clock = clock;
    }

    Context context(Visitor visitor, UUID profileId, LocationDtos.Request override, String star, RuleSet rules) {
        UserProfile profile = profiles.selected(visitor, profileId);
        return new Context(profile, locations.resolve(override, profile == null ? null : profile.place(),
                profile != null && profile.locationFallback(), profile != null && profile.traditionOverride()),
                star != null ? Nakshatra.parse(star) : profile != null ? profile.birthNakshatra() : Nakshatra.UNKNOWN,
                (profile == null ? RuleSet.DEFAULT : profile.rules()).withOverrides(rules));
    }

    public TimingDtos.Now now(Visitor visitor, UUID profileId, LocationDtos.Request override) {
        Context context = context(visitor, profileId, override, null, null);
        Instant now = clock.instant();
        LocalDate date = now.atZone(context.location.place().zone()).toLocalDate();
        TimingDtos.Day day = day(date, context);
        Slot current = null, next = null;
        for (int i = 0; i < day.slots().size(); i++) {
            Slot slot = day.slots().get(i);
            if (!now.isBefore(slot.from()) && now.isBefore(slot.to())) {
                current = slot;
                if (i + 1 < day.slots().size()) next = day.slots().get(i + 1);
                else if (date.isBefore(PanchangService.LAST_DATE)) {
                    var tomorrow = day(date.plusDays(1), context).slots();
                    if (!tomorrow.isEmpty()) next = tomorrow.getFirst();
                }
                break;
            }
        }
        var tithi = elementAt(day.panchang().tithi(), now);
        var star = elementAt(day.panchang().nakshatra(), now);
        Instant transition = current == null ? null : current.to();
        if (tithi != null && (transition == null || tithi.to().isBefore(transition))) transition = tithi.to();
        if (star != null && (transition == null || star.to().isBefore(transition))) transition = star.to();
        Double remaining = transition == null ? null : Duration.between(now, transition).toNanos() / 60_000_000_000.0;
        return new TimingDtos.Now(context.profileId(), context.location.response(), now, date, current, next, tithi, star,
                transition, remaining, day.panchang(), festivals.between(date, date, context.location.place().tradition(), context.language()));
    }

    public TimingDtos.Timeline timeline(Visitor visitor, UUID profileId, LocationDtos.Request location, LocalDate start,
                                       int days, int page, String star, RuleSet rules) {
        Context context = context(visitor, profileId, location, star, rules);
        if (days < 1 || days > 31 || page < 1 || page > 3660) throw new IllegalArgumentException("Invalid day or page count.");
        if (start == null) start = LocalDate.now(clock.withZone(context.location.place().zone()));
        PanchangService.validateDate(start);
        LocalDate pageStart = start.plusDays((long) (page - 1) * days);
        LocalDate nextStart = pageStart.plusDays(days);
        PanchangService.validateDate(nextStart.minusDays(1));
        var observations = festivals.between(pageStart, nextStart.minusDays(1), context.location.place().tradition(), context.language())
                .stream().collect(Collectors.groupingBy(TimingDtos.Observance::date));
        var timeline = IntStream.range(0, days).mapToObj(offset -> {
            LocalDate date = pageStart.plusDays(offset);
            var day = day(date, context);
            return new TimingDtos.Day(day.panchang(), day.slots(), observations.getOrDefault(date, List.of()));
        }).toList();
        return new TimingDtos.Timeline(context.profileId(), context.location.response(), pageStart, days, page,
                nextStart.isAfter(PanchangService.LAST_DATE) ? null : nextStart, timeline);
    }

    TimingDtos.Day day(LocalDate date, Context context) {
        DailyPanchang base = panchang.daily(date, context.location.place());
        var intervals = muhurat.merge(base, context.star, context.rules);
        return new TimingDtos.Day(displayFields(base, context.profile), intervals, List.of());
    }

    static DailyPanchang.Element elementAt(List<DailyPanchang.Element> elements, Instant at) {
        return elements.stream().filter(e -> !at.isBefore(e.from()) && at.isBefore(e.to())).findFirst().orElse(null);
    }

    private DailyPanchang displayFields(DailyPanchang base, UserProfile profile) {
        if (profile == null) return base;
        var intervals = profile.showGulika() ? base.intervals() : base.intervals().stream()
                .filter(period -> period.factor() != DailyPanchang.Factor.GULIKA_KALAM).toList();
        return new DailyPanchang(base.date(), base.start(), base.end(), base.sunrise(), base.sunset(), base.tithi(), base.nakshatra(),
                profile.showYoga() ? base.yoga() : List.of(), profile.showKarana() ? base.karana() : List.of(),
                base.calendar(), intervals, base.warnings());
    }
}
