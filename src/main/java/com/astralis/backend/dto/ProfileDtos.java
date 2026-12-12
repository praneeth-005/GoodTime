package com.astralis.backend.dto;

import com.astralis.backend.domain.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public final class ProfileDtos {
    private ProfileDtos() {}

    public record Request(
            @NotBlank @Size(max = 80) String profileName,
            @Size(max = 16) String languageCode,
            LocalDate dob,
            @Size(max = 40) String birthNakshatra,
            @Valid LocationDtos.Request location,
            Boolean showYoga, Boolean showKarana, Boolean showGulika,
            Rule rahuRule, Rule yamaRule, Rule gulikaRule, Boolean activate) {}

    public record Response(UUID id, String profileName, String languageCode, LocalDate dob, Nakshatra birthNakshatra,
                           double latitude, double longitude, String timezone, String locationLabel, Tradition tradition,
                           boolean traditionOverride, boolean locationFallback,
                           boolean showYoga, boolean showKarana, boolean showGulika,
                           Rule rahuRule, Rule yamaRule, Rule gulikaRule, Instant createdAt, Instant updatedAt) {
        public static Response from(UserProfile profile, Place place) {
            RuleSet rules = profile.rules();
            return new Response(profile.id(), profile.profileName(), profile.languageCode(), profile.dob(), profile.birthNakshatra(),
                    place.latitude(), place.longitude(), place.zone().getId(), place.label(), place.tradition(),
                    profile.traditionOverride(), profile.locationFallback(),
                    profile.showYoga(), profile.showKarana(), profile.showGulika(), rules.rahu(), rules.yama(), rules.gulika(),
                    profile.createdAt(), profile.updatedAt());
        }
    }

    public record ListResponse(UUID activeProfileId, List<Response> profiles) {}
    public record Activation(UUID activeProfileId) {}
}
