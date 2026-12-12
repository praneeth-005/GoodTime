package com.astralis.backend.repository;

import com.astralis.backend.domain.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PanchangCacheRepository extends JpaRepository<PanchangCache, Long> {
    Optional<PanchangCache> findByPanchangDateAndLatGridAndLngGridAndTimezoneAndTradition(
            LocalDate date, BigDecimal lat, BigDecimal lng, String timezone, Tradition tradition);
}
