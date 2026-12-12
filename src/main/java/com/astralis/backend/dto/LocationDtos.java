package com.astralis.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.astralis.backend.domain.*;
import jakarta.validation.constraints.*;

public final class LocationDtos {
    private LocationDtos() {}

    public record Request(
            @JsonAlias("latitude") @DecimalMin("-90") @DecimalMax("90") Double lat,
            @JsonAlias("longitude") @DecimalMin("-180") @DecimalMax("180") Double lng,
            @JsonAlias("timezone") @Size(max = 64) String tz,
            @JsonAlias("locationLabel") @Size(max = 160) String label,
            @Size(max = 40) String tradition, Boolean denied) {}

    public record Response(double latitude, double longitude, String timezone, String locationLabel,
                           Tradition tradition, boolean fallback, String state, String country) {
        public static Response from(Place place, boolean fallback, String state, String country) {
            return new Response(place.latitude(), place.longitude(), place.zone().getId(), place.label(), place.tradition(), fallback, state, country);
        }
    }

    public record SearchResult(String label, String state, String country, double latitude, double longitude, String timezone) {}
}
