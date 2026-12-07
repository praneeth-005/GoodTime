package com.goodtime.backend.service;

import com.goodtime.backend.config.ReferenceData;
import com.goodtime.backend.domain.Tradition;
import com.goodtime.backend.dto.TimingDtos.Observance;
import com.goodtime.backend.repository.FestivalRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class FestivalService {
    private final FestivalRepository festivals;
    private final ReferenceData reference;

    public FestivalService(FestivalRepository festivals, ReferenceData reference) {
        this.festivals = festivals;
        this.reference = reference;
    }

    public List<Observance> between(LocalDate start, LocalDate end, Tradition tradition, String language) {
        String lang = reference.language(language);
        return festivals.findAllByFestivalDateBetweenOrderByFestivalDateAscNameAsc(start, end).stream()
                .filter(f -> f.tradition() == null || f.tradition() == tradition)
                .map(f -> new Observance(f.date(), f.localizedNames().getOrDefault(lang, f.name()),
                        f.tradition() == null ? null : f.tradition().name(), f.description(), f.localizedNames())).toList();
    }
}
