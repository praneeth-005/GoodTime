package com.goodtime.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.goodtime.backend.dto.LocationDtos;
import java.io.IOException;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class CityDirectory {
    private volatile Catalog catalog;
    private final ObjectMapper mapper;
    private final JdbcTemplate database;
    private static final TypeReference<List<LocationDtos.SearchResult>> SEARCH_RESULTS = new TypeReference<>() {};

    private record Catalog(List<City> cities, Map<String, List<City>> byState) {}

    public CityDirectory(ObjectMapper mapper, JdbcTemplate database) {
        this.mapper = mapper;
        this.database = database;
    }

    private Catalog catalog() {
        Catalog loaded = catalog;
        if (loaded != null) return loaded;
        synchronized (this) {
            if (catalog == null) {
                var resource = new ClassPathResource("geography/india-cities.json.gz");
                try (var input = new GZIPInputStream(resource.getInputStream())) {
                    var result = new ArrayList<City>();
                    var regions = new HashMap<String, List<City>>();
                    for (var row : mapper.readTree(input)) {
                        var names = new ArrayList<String>();
                        String name = row.get(0).asText();
                        String state = row.get(1).asText();
                        names.add(normalize(name));
                        row.get(5).forEach(alias -> names.add(normalize(alias.asText())));
                        var city = new City(name, state, row.get(2).asDouble(), row.get(3).asDouble(), row.get(4).asLong(),
                                List.copyOf(names));
                        result.add(city);
                        regions.computeIfAbsent(normalize(state), key -> new ArrayList<>()).add(city);
                    }
                    regions.replaceAll((key, value) -> List.copyOf(value));
                    catalog = new Catalog(List.copyOf(result), Map.copyOf(regions));
                } catch (IOException error) {
                    throw new IllegalStateException("Could not load India city directory.", error);
                }
            }
            return catalog;
        }
    }

    public List<LocationDtos.SearchResult> search(String query) {
        if (query.length() > 100) throw new IllegalArgumentException("Enter a city or town name of at most 100 characters.");
        String key = normalize(query);
        if (key.length() < 2) return List.of();
        var cached = database.query("SELECT results FROM location_search_cache WHERE query = ?",
                (row, index) -> readResults(row.getString(1)), key);
        if (!cached.isEmpty()) return cached.getFirst();
        List<LocationDtos.SearchResult> results = catalog().cities().stream().map(city -> new Match(city, city.rank(key)))
                .filter(match -> match.rank() < 4)
                .sorted(Comparator.comparingInt(Match::rank)
                        .thenComparing(Comparator.comparingLong((Match match) -> match.city().population()).reversed())
                        .thenComparing(match -> match.city().name()).thenComparing(match -> match.city().state()))
                .limit(10)
                .map(match -> match.city().result()).toList();
        if (!results.isEmpty()) {
            try {
                database.update("INSERT INTO location_search_cache (query, results) VALUES (?, ?) ON CONFLICT DO NOTHING",
                        key, mapper.writeValueAsString(results));
            } catch (JsonProcessingException error) {
                throw new IllegalStateException("Could not serialize location search results.", error);
            }
        }
        return results;
    }

    private List<LocationDtos.SearchResult> readResults(String data) {
        try {
            return mapper.readValue(data, SEARCH_RESULTS);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not read location search results.", error);
        }
    }

    public Optional<String> nearbyLabel(double latitude, double longitude, String state) {
        City nearest = null;
        double best = 20;
        for (City city : catalog().byState().getOrDefault(normalize(state), List.of())) {
            double distance = city.distanceFrom(latitude, longitude);
            if (distance < best) {
                best = distance;
                nearest = city;
            }
        }
        return nearest == null ? Optional.empty() : Optional.of(nearest.label());
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).strip();
    }

    private record Match(City city, int rank) {}

    private record City(String name, String state, double latitude, double longitude, long population, List<String> names) {
        String label() { return name + ", " + state + ", India"; }

        LocationDtos.SearchResult result() {
            return new LocationDtos.SearchResult(label(), state, "India", latitude, longitude, "Asia/Kolkata");
        }

        int rank(String query) {
            if (names.getFirst().equals(query)) return 0;
            int best = 4;
            for (String candidate : names) {
                if (candidate.equals(query)) return 1;
                if (candidate.startsWith(query)) best = 2;
                else if (best > 3 && candidate.contains(query)) best = 3;
            }
            return best;
        }

        double distanceFrom(double lat, double lng) {
            double latHalf = Math.sin(Math.toRadians(latitude - lat) / 2);
            double lngHalf = Math.sin(Math.toRadians(longitude - lng) / 2);
            double angle = latHalf * latHalf + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(latitude)) * lngHalf * lngHalf;
            return 12742 * Math.asin(Math.sqrt(Math.min(1, angle)));
        }
    }
}
