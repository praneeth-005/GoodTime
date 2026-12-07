package com.goodtime.backend.config;

import com.goodtime.backend.domain.*;
import java.time.ZoneId;
import java.util.*;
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

    private static final Map<String, String[]> STAR_NAMES = Map.of(
            "hi", "अश्विनी,भरणी,कृत्तिका,रोहिणी,मृगशिरा,आर्द्रा,पुनर्वसु,पुष्य,आश्लेषा,मघा,पूर्व फाल्गुनी,उत्तर फाल्गुनी,हस्त,चित्रा,स्वाती,विशाखा,अनुराधा,ज्येष्ठा,मूल,पूर्व आषाढ़ा,उत्तर आषाढ़ा,श्रवण,धनिष्ठा,शतभिषा,पूर्व भाद्रपद,उत्तर भाद्रपद,रेवती".split(","),
            "te", "అశ్విని,భరణి,కృత్తిక,రోహిణి,మృగశిర,ఆర్ద్ర,పునర్వసు,పుష్యమి,ఆశ్లేష,మఖ,పుబ్బ,ఉత్తర,హస్త,చిత్త,స్వాతి,విశాఖ,అనూరాధ,జ్యేష్ఠ,మూల,పూర్వాషాఢ,ఉత్తరాషాఢ,శ్రవణం,ధనిష్ఠ,శతభిషం,పూర్వాభాద్ర,ఉత్తరాభాద్ర,రేవతి".split(","),
            "ta", "அசுவினி,பரணி,கார்த்திகை,ரோகிணி,மிருகசீரிடம்,திருவாதிரை,புனர்பூசம்,பூசம்,ஆயில்யம்,மகம்,பூரம்,உத்திரம்,அஸ்தம்,சித்திரை,சுவாதி,விசாகம்,அனுஷம்,கேட்டை,மூலம்,பூராடம்,உத்திராடம்,திருவோணம்,அவிட்டம்,சதயம்,பூரட்டாதி,உத்திரட்டாதி,ரேவதி".split(","));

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
        String[] names = STAR_NAMES.get(language(requestedLanguage));
        return Arrays.stream(Nakshatra.values()).filter(star -> star != Nakshatra.UNKNOWN)
                .map(star -> new Star(star.name(), star.ordinal() + 1, names == null ? star.displayName() : names[star.ordinal()])).toList();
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
