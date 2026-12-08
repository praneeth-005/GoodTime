package com.goodtime.backend.service;

import com.goodtime.backend.config.ReferenceData;
import com.goodtime.backend.domain.*;
import com.goodtime.backend.dto.LocationDtos;
import java.time.ZoneId;
import org.springframework.stereotype.Service;

@Service
public class LocationService {
    private final PlaceLabels labels;

    public LocationService(PlaceLabels labels) {
        this.labels = labels;
    }

    public record Resolution(Place place, boolean fallback, String state, String country) {
        public LocationDtos.Response response() { return LocationDtos.Response.from(place, fallback, state, country); }
    }

    public Resolution resolve(LocationDtos.Request request, Place base) {
        return resolve(request, base, false);
    }

    public Resolution resolve(LocationDtos.Request request, Place base, boolean savedFallback) {
        return resolve(request, base, savedFallback, base != null);
    }

    public Resolution resolve(LocationDtos.Request request, Place base, boolean savedFallback, boolean traditionOverride) {
        if (request == null) request = new LocationDtos.Request(null, null, null, null, null, null);
        boolean denied = Boolean.TRUE.equals(request.denied());
        if ((request.lat() == null) != (request.lng() == null)) {
            throw new IllegalArgumentException("Latitude and longitude must be supplied together.");
        }
        boolean coordinates = request.lat() != null && !denied;
        Place origin = denied ? ReferenceData.FALLBACK : base;
        if (!coordinates && origin == null) throw missingLocation();
        double lat = coordinates ? request.lat() : origin.latitude();
        double lng = coordinates ? request.lng() : origin.longitude();
        if (!Double.isFinite(lat) || !Double.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) {
            throw new IllegalArgumentException("Coordinates are outside the supported range.");
        }
        var detected = labels.at(lat, lng);
        ZoneId zone;
        if (!denied && request.tz() != null && !request.tz().isBlank()) zone = zone(request.tz());
        else if (!coordinates) zone = zone(origin.zone().getId());
        else if (detected.timezone() != null && ZoneId.getAvailableZoneIds().contains(detected.timezone())) zone = zone(detected.timezone());
        else zone = zone(null);

        String requested = request.tradition();
        boolean automatic = requested != null && requested.strip().equalsIgnoreCase("AUTO");
        Tradition tradition = automatic ? null : Tradition.parse(requested);
        if (tradition == null && !automatic && traditionOverride && base != null) tradition = base.tradition();
        if (tradition == null) tradition = "India".equals(detected.country()) ? defaultTradition(detected.state()) : Tradition.GENERAL;

        String label = detected.name();
        if (denied) label = origin.label();
        else if (request.label() != null && !request.label().isBlank()) label = request.label().strip();
        else if (!coordinates && savedLabelIsCustom(origin, detected)) label = origin.label();
        return new Resolution(new Place(lat, lng, zone, label, tradition), denied || !coordinates && savedFallback,
                detected.state(), detected.country());
    }

    public ZoneId zone(String name) {
        if (name == null || !ZoneId.getAvailableZoneIds().contains(name.strip())) {
            throw new IllegalArgumentException("Specify a valid IANA time zone such as Asia/Kolkata.");
        }
        return ZoneId.of(name.strip().equals("Asia/Calcutta") ? "Asia/Kolkata" : name.strip());
    }

    private boolean savedLabelIsCustom(Place saved, PlaceLabels.Label detected) {
        return !PlaceLabels.coordinates(saved.latitude(), saved.longitude()).equals(saved.label())
                && !(detected.state() + ", India").equals(saved.label());
    }

    private Tradition defaultTradition(String state) {
        return "Andhra Pradesh".equals(state) || "Telangana".equals(state) ? Tradition.TELUGU : Tradition.GENERAL;
    }

    private IllegalArgumentException missingLocation() {
        return new IllegalArgumentException("Choose a saved profile or supply coordinates and an IANA time zone.");
    }
}
