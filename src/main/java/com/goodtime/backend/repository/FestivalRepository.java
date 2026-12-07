package com.goodtime.backend.repository;

import com.goodtime.backend.domain.Festival;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FestivalRepository extends JpaRepository<Festival, Long> {
    List<Festival> findAllByFestivalDateBetweenOrderByFestivalDateAscNameAsc(LocalDate from, LocalDate to);
}
