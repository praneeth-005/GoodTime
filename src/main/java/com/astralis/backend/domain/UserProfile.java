package com.astralis.backend.domain;

import jakarta.persistence.*;
import java.time.*;
import java.util.UUID;

@Entity
@Table(name = "user_profiles")
public class UserProfile {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID visitorId;
    @Column(nullable = false, length = 80)
    private String profileName;
    @Column(nullable = false, length = 16)
    private String languageCode;
    private LocalDate dob;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Nakshatra birthNakshatra;
    private double latitude;
    private double longitude;
    @Column(nullable = false, length = 64)
    private String timezone;
    @Column(nullable = false, length = 160)
    private String locationLabel;
    private boolean locationFallback;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Tradition tradition;
    private boolean traditionOverride;
    private boolean showYoga;
    private boolean showKarana;
    private boolean showGulika;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Rule rahuRule;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Rule yamaRule;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Rule gulikaRule;
    private Instant createdAt;
    private Instant updatedAt;

    protected UserProfile() {}

    public UserProfile(UUID visitorId, Instant now) {
        id = UUID.randomUUID();
        this.visitorId = visitorId;
        createdAt = now;
    }

    public void update(String name, String language, LocalDate dob, Nakshatra star, Place place,
                       boolean fallback, boolean traditionOverride, boolean yoga, boolean karana, boolean gulika, RuleSet rules, Instant now) {
        profileName = name;
        languageCode = language;
        this.dob = dob;
        birthNakshatra = star;
        latitude = place.latitude();
        longitude = place.longitude();
        timezone = place.zone().getId();
        locationLabel = place.label();
        locationFallback = fallback;
        tradition = place.tradition();
        this.traditionOverride = traditionOverride;
        showYoga = yoga;
        showKarana = karana;
        showGulika = gulika;
        rahuRule = rules.rahu();
        yamaRule = rules.yama();
        gulikaRule = rules.gulika();
        updatedAt = now;
    }

    public UUID id() { return id; }
    public void transferTo(UUID owner) { visitorId = owner; }
    public UserProfile copyFor(UUID owner) {
        var copy = new UserProfile();
        copy.id = id;
        copy.visitorId = owner;
        copy.createdAt = createdAt;
        copy.update(profileName, languageCode, dob, birthNakshatra, place(), locationFallback, traditionOverride,
                showYoga, showKarana, showGulika, rules(), updatedAt);
        return copy;
    }
    public String profileName() { return profileName; }
    public String languageCode() { return languageCode; }
    public LocalDate dob() { return dob; }
    public Nakshatra birthNakshatra() { return birthNakshatra; }
    public Place place() { return new Place(latitude, longitude, ZoneId.of(timezone), locationLabel, tradition); }
    public boolean locationFallback() { return locationFallback; }
    public boolean traditionOverride() { return traditionOverride; }
    public boolean showYoga() { return showYoga; }
    public boolean showKarana() { return showKarana; }
    public boolean showGulika() { return showGulika; }
    public RuleSet rules() { return new RuleSet(rahuRule, yamaRule, gulikaRule); }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}
