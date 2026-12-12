package com.astralis.backend.domain;

import com.astralis.backend.engine.DailyPanchang;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "panchang_daily_cache")
public class PanchangCache {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private LocalDate panchangDate;
    @Column(precision = 6, scale = 2)
    private BigDecimal latGrid;
    @Column(precision = 6, scale = 2)
    private BigDecimal lngGrid;
    private String timezone;
    @Enumerated(EnumType.STRING)
    private Tradition tradition;
    @JdbcTypeCode(SqlTypes.JSON)
    private DailyPanchang panchangPayload;
    private Instant computedAt;

    protected PanchangCache() {}

    public PanchangCache(BigDecimal lat, BigDecimal lng, Place place, DailyPanchang payload, Instant now) {
        panchangDate = payload.date();
        latGrid = lat;
        lngGrid = lng;
        timezone = place.zone().getId();
        tradition = place.tradition();
        panchangPayload = payload;
        computedAt = now;
    }

    public DailyPanchang payload() { return panchangPayload; }
}
