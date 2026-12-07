package com.goodtime.backend.domain;

import java.util.Locale;

public enum Tradition {
    GENERAL, HINDI, TELUGU, TAMIL, MALAYALAM, KANNADA, MARATHI, BENGALI, GUJARATI, ODIA, ASSAMESE, NEPALI;

    public static Tradition parse(String value) {
        return value == null || value.isBlank() ? null : valueOf(value.strip().toUpperCase(Locale.ROOT));
    }

    public boolean usesChoghadiya() {
        return this == HINDI || this == MARATHI || this == GUJARATI;
    }
}
