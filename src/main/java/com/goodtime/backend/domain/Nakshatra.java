package com.goodtime.backend.domain;

import java.util.Locale;

public enum Nakshatra {
    ASHWINI("Ashwini"), BHARANI("Bharani"), KRITTIKA("Krittika"), ROHINI("Rohini"),
    MRIGASHIRA("Mrigashira"), ARDRA("Ardra"), PUNARVASU("Punarvasu"), PUSHYA("Pushya"),
    ASHLESHA("Ashlesha"), MAGHA("Magha"), PURVA_PHALGUNI("Purva Phalguni"),
    UTTARA_PHALGUNI("Uttara Phalguni"), HASTA("Hasta"), CHITRA("Chitra"), SWATI("Swati"),
    VISHAKHA("Vishakha"), ANURADHA("Anuradha"), JYESHTHA("Jyeshtha"), MULA("Mula"),
    PURVA_ASHADHA("Purva Ashadha"), UTTARA_ASHADHA("Uttara Ashadha"), SHRAVANA("Shravana"),
    DHANISHTA("Dhanishta"), SHATABHISHA("Shatabhisha"), PURVA_BHADRAPADA("Purva Bhadrapada"),
    UTTARA_BHADRAPADA("Uttara Bhadrapada"), REVATI("Revati"), UNKNOWN("Unknown");

    private final String displayName;

    Nakshatra(String displayName) { this.displayName = displayName; }

    public String displayName() { return displayName; }

    public static Nakshatra parse(String value) {
        if (value == null || value.isBlank()) return UNKNOWN;
        return valueOf(value.strip().toUpperCase(Locale.ROOT).replace(' ', '_'));
    }
}
