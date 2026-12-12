package com.astralis.backend.repository;

import com.astralis.backend.domain.Festival;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FestivalRepository extends JpaRepository<Festival, Long> {
    List<Festival> findAllByFestivalDateBetweenOrderByFestivalDateAscNameAsc(LocalDate from, LocalDate to);
}
