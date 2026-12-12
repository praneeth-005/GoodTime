package com.astralis.backend.service;

import com.astralis.backend.config.ReferenceData;
import com.astralis.backend.domain.Place;
import com.astralis.backend.dto.TimingDtos.Observance;
import com.astralis.backend.engine.PanchangEngine;
import com.astralis.backend.repository.FestivalRepository;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class FestivalService {
    private final FestivalRepository festivals;
    private final ReferenceData reference;
    private final PanchangEngine engine;

    public FestivalService(FestivalRepository festivals, ReferenceData reference, PanchangEngine engine) {
        this.festivals = festivals;
        this.reference = reference;
        this.engine = engine;
    }

    public List<Observance> between(LocalDate start, LocalDate end, Place place, String language) {
        String lang = reference.language(language);
        var curated = festivals.findAllByFestivalDateBetweenOrderByFestivalDateAscNameAsc(start.minusDays(2), end.plusDays(2)).stream()
                .filter(f -> f.tradition() == null || f.tradition() == place.tradition()).toList();
        var saved = curated.stream().filter(f -> !f.date().isBefore(start) && !f.date().isAfter(end))
                .map(f -> {
                    var names = new HashMap<>(reference.translations(f.name()));
                    names.putAll(f.localizedNames());
                    return new Observance(f.date(), names.getOrDefault(lang, f.name()),
                            f.tradition() == null ? null : f.tradition().name(), f.description(), Map.copyOf(names));
                });
        var calculated = engine.observances(start, end, place).stream()
                .filter(f -> curated.stream().noneMatch(c -> c.name().equals(f.name())
                        && Math.abs(c.date().toEpochDay() - f.date().toEpochDay()) <= 2))
                .map(f -> {
                    var names = reference.translations(f.name());
                    return new Observance(f.date(), names.getOrDefault(lang, f.name()),
                            f.tradition() == null ? null : f.tradition().name(), f.description(), names);
                });
        return Stream.concat(saved, calculated).sorted(Comparator.comparing(Observance::date).thenComparing(Observance::name)).toList();
    }
}
