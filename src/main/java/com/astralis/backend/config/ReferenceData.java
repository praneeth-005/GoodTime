package com.astralis.backend.config;

import com.astralis.backend.domain.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.ZoneId;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class ReferenceData {
    public record Language(String code, String name, String nativeName) {}
    public record NamedValue(String code, String name) {}
    public record Star(String code, int number, String name) {}
    public record Color(String status, String color, String label, String description) {}

    public static final List<Language> LANGUAGES = List.of(
            new Language("en", "English", "English"), new Language("te", "Telugu", "తెలుగు"),
            new Language("hi", "Hindi", "हिन्दी"), new Language("ta", "Tamil", "தமிழ்"),
            new Language("ml", "Malayalam", "മലയാളം"), new Language("kn", "Kannada", "ಕನ್ನಡ"),
            new Language("mr", "Marathi", "मराठी"), new Language("bn", "Bengali", "বাংলা"),
            new Language("gu", "Gujarati", "ગુજરાતી"), new Language("or", "Odia", "ଓଡ଼ିଆ"),
            new Language("as", "Assamese", "অসমীয়া"), new Language("ne", "Nepali", "नेपाली"));

    public static final Place FALLBACK = place(16.5730, 80.3575, "Asia/Kolkata", "Amaravati, India", Tradition.TELUGU);

    private final Map<String, List<String>> starNames;
    private final Map<String, Map<String, String>> translations;

    public ReferenceData(ObjectMapper mapper) throws IOException {
        try (var input = new ClassPathResource("geography/nakshatras.json").getInputStream()) {
            starNames = mapper.readValue(input, new TypeReference<>() {});
        }
        try (var input = new ClassPathResource("i18n/ui.json").getInputStream()) {
            translations = mapper.readValue(input, new TypeReference<>() {});
        }
    }

    public Map<String, String> translations(String english) {
        var names = new HashMap<>(translations.getOrDefault(english, Map.of()));
        names.put("en", english);
        return Map.copyOf(names);
    }

    private static final Map<String, List<String>> COLOR_NAMES = Map.ofEntries(
            Map.entry("hi", List.of("शुभ", "सामान्य", "अशुभ")), Map.entry("te", List.of("మంచి", "పర్వాలేదు", "అనుకూలం కాదు")),
            Map.entry("ta", List.of("நல்லது", "பரவாயில்லை", "தவிர்க்கவும்")), Map.entry("ml", List.of("നല്ലത്", "സാധാരണം", "ഒഴിവാക്കുക")),
            Map.entry("kn", List.of("ಒಳ್ಳೆಯದು", "ಪರವಾಗಿಲ್ಲ", "ತಪ್ಪಿಸಿ")), Map.entry("mr", List.of("शुभ", "सामान्य", "अशुभ")),
            Map.entry("bn", List.of("শুভ", "সাধারণ", "অশুভ")), Map.entry("gu", List.of("શુભ", "સામાન્ય", "અશુભ")),
            Map.entry("or", List.of("ଶୁଭ", "ସାଧାରଣ", "ଅଶୁଭ")), Map.entry("as", List.of("শুভ", "সাধাৰণ", "অশুভ")),
            Map.entry("ne", List.of("शुभ", "सामान्य", "अशुभ")));

    public String language(String code) {
        String normalized = code == null || code.isBlank() ? "en" : code.strip().toLowerCase(Locale.ROOT);
        if (normalized.equals("od")) normalized = "or";
        String lang = normalized;
        if (LANGUAGES.stream().noneMatch(language -> language.code.equals(lang))) {
            throw new IllegalArgumentException("Unsupported language code.");
        }
        return lang;
    }

    public List<NamedValue> traditions() {
        return Arrays.stream(Tradition.values()).map(tradition -> {
            String name = tradition.name().toLowerCase(Locale.ROOT);
            return new NamedValue(tradition.name(), Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }).toList();
    }

    public List<Star> nakshatras(String requestedLanguage) {
        var names = starNames.get(language(requestedLanguage));
        return Arrays.stream(Nakshatra.values()).filter(star -> star != Nakshatra.UNKNOWN)
                .map(star -> new Star(star.name(), star.ordinal() + 1, names.get(star.ordinal()))).toList();
    }

    public List<Color> colors(String requestedLanguage) {
        var names = COLOR_NAMES.getOrDefault(language(requestedLanguage), List.of("Good", "Okay", "Not Good"));
        return List.of(new Color("GOOD", "green", names.get(0), "Favorable for important new beginnings."),
                new Color("OKAY", "yellow", names.get(1), "Suitable for everyday tasks."),
                new Color("NOT_GOOD", "red", names.get(2), "Traditionally avoided for important new beginnings."));
    }

    private static Place place(double lat, double lng, String zone, String label, Tradition tradition) {
        return new Place(lat, lng, ZoneId.of(zone), label, tradition);
    }
}
