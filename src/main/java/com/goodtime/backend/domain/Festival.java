package com.goodtime.backend.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "festivals")
public class Festival {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private LocalDate festivalDate;
    private String name;
    @Enumerated(EnumType.STRING)
    private Tradition tradition;
    private String description;
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> localizedNames;

    protected Festival() {}

    public LocalDate date() { return festivalDate; }
    public String name() { return name; }
    public Tradition tradition() { return tradition; }
    public String description() { return description; }
    public Map<String, String> localizedNames() { return Map.copyOf(localizedNames); }
}
