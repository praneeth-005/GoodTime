package com.astralis.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PlaceLabels {
    public record Label(String name, String state, String country, String timezone) {}

    private final IndiaRegions regions;
    private final CityDirectory cities;
    private final JdbcTemplate database;

    public PlaceLabels(IndiaRegions regions, CityDirectory cities, JdbcTemplate database) {
        this.regions = regions;
        this.cities = cities;
        this.database = database;
    }

    public Label at(double latitude, double longitude) {
        BigDecimal latGrid = grid(latitude);
        BigDecimal lngGrid = grid(longitude);
        var cached = database.query("""
                SELECT label, state, country, timezone FROM location_label_cache WHERE lat_grid = ? AND lng_grid = ?
                """, (row, index) -> new Label(row.getString(1), row.getString(2), row.getString(3), row.getString(4)), latGrid, lngGrid);
        if (!cached.isEmpty()) return cached.getFirst();

        double lat = latGrid.doubleValue();
        double lng = lngGrid.doubleValue();
        String state = regions.at(lat, lng).orElse(null);
        Label detected = state != null
                ? new Label(cities.nearbyLabel(lat, lng, state).orElse(state + ", India"), state, "India", "Asia/Kolkata")
                : cities.nearbyWorld(lat, lng).map(city -> new Label(city.label(), city.state(), city.country(), city.timezone())).orElse(null);
        if (detected == null) return new Label(coordinates(latitude, longitude), null, null, null);
        database.update("""
                INSERT INTO location_label_cache (lat_grid, lng_grid, label, state, country, timezone)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, latGrid, lngGrid, limit(detected.name()), limit(detected.state()), limit(detected.country()), detected.timezone());
        return detected;
    }

    private static String limit(String value) {
        return value == null || value.length() <= 160 ? value : value.substring(0, 159) + "…";
    }

    public static String coordinates(double latitude, double longitude) {
        return String.format(Locale.ROOT, "%.4f, %.4f", latitude, longitude);
    }

    private static BigDecimal grid(double coordinate) {
        return BigDecimal.valueOf(coordinate).setScale(3, RoundingMode.HALF_UP);
    }
}
