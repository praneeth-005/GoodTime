package com.astralis.backend.service;

import com.astralis.backend.domain.*;
import com.astralis.backend.engine.*;
import com.astralis.backend.repository.PanchangCacheRepository;
import java.math.*;
import java.time.*;
import java.util.List;
import java.util.concurrent.atomic.LongAdder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class PanchangService {
    public static final LocalDate FIRST_DATE = LocalDate.of(1900, 1, 1);
    public static final LocalDate LAST_DATE = LocalDate.of(2100, 12, 31);
    private final PanchangEngine engine;
    private final PanchangCacheRepository cache;
    private final Clock clock;
    private final LongAdder hits = new LongAdder();
    private final LongAdder misses = new LongAdder();

    public record CacheStats(long hits, long misses, double hitRate) {}

    public PanchangService(PanchangEngine engine, PanchangCacheRepository cache, Clock clock) {
        this.engine = engine;
        this.cache = cache;
        this.clock = clock;
    }

    public List<PanchangEngine.BirthWindow> birthWindows(LocalDate dob, ZoneId zone) {
        validateDate(dob);
        if (dob.isAfter(LocalDate.now(clock.withZone(zone)))) throw new IllegalArgumentException("Birth date cannot be in the future.");
        return engine.birthWindows(dob, zone);
    }

    public DailyPanchang daily(LocalDate date, Place place) {
        validateDate(date);
        BigDecimal lat = BigDecimal.valueOf(place.latitude()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal lng = BigDecimal.valueOf(place.longitude()).setScale(2, RoundingMode.HALF_UP);
        String zone = place.zone().getId();
        Tradition tradition = place.tradition();
        var hit = cache.findByPanchangDateAndLatGridAndLngGridAndTimezoneAndTradition(date, lat, lng, zone, tradition);
        if (hit.isPresent()) {
            hits.increment();
            return hit.get().payload();
        }
        misses.increment();
        // Compute at the lattice point so requests sharing the key always produce the same payload.
        var grid = new Place(lat.doubleValue(), lng.doubleValue(), place.zone(), place.label(), tradition);
        DailyPanchang payload = engine.calculate(date, grid);
        try {
            return cache.saveAndFlush(new PanchangCache(lat, lng, grid, payload, clock.instant())).payload();
        } catch (DataIntegrityViolationException race) {
            return cache.findByPanchangDateAndLatGridAndLngGridAndTimezoneAndTradition(date, lat, lng, zone, tradition)
                    .map(PanchangCache::payload).orElseThrow(() -> race);
        }
    }

    public CacheStats cacheStats() {
        long found = hits.sum();
        long computed = misses.sum();
        return new CacheStats(found, computed, found + computed == 0 ? 0 : (double) found / (found + computed));
    }

    public static void validateDate(LocalDate date) {
        if (date == null || date.isBefore(FIRST_DATE) || date.isAfter(LAST_DATE)) {
            throw new IllegalArgumentException("The supported calculation dates are 1900-01-01 through 2100-12-31.");
        }
    }
}
