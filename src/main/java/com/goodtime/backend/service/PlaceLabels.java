package com.goodtime.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PlaceLabels {
    public record Label(String name, String state, String country) {}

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
                SELECT label, state, country FROM location_label_cache WHERE lat_grid = ? AND lng_grid = ?
                """, (row, index) -> new Label(row.getString(1), row.getString(2), row.getString(3)), latGrid, lngGrid);
        if (!cached.isEmpty()) return cached.getFirst();

        double lat = latGrid.doubleValue();
        double lng = lngGrid.doubleValue();
        String state = regions.at(lat, lng).orElse(null);
        if (state == null) return new Label(coordinates(latitude, longitude), null, null);

        String label = cities.nearbyLabel(lat, lng, state).orElse(state + ", India");
        database.update("""
                INSERT INTO location_label_cache (lat_grid, lng_grid, label, state, country)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, latGrid, lngGrid, label, state, "India");
        return new Label(label, state, "India");
    }

    public static String coordinates(double latitude, double longitude) {
        return String.format(Locale.ROOT, "%.4f, %.4f", latitude, longitude);
    }

    private static BigDecimal grid(double coordinate) {
        return BigDecimal.valueOf(coordinate).setScale(3, RoundingMode.HALF_UP);
    }
}
