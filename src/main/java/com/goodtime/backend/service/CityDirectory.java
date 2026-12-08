package com.goodtime.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.goodtime.backend.dto.LocationDtos;
import java.io.*;
import java.nio.charset.StandardCharsets;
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

    private record Catalog(List<City> cities, Map<String, List<City>> byState, Map<Integer, List<City>> worldByLatitude) {}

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
                        var city = new City(name, state, "India", row.get(2).asDouble(), row.get(3).asDouble(), row.get(4).asLong(), "Asia/Kolkata",
                                List.copyOf(names));
                        result.add(city);
                        regions.computeIfAbsent(normalize(state), key -> new ArrayList<>()).add(city);
                    }
                    regions.replaceAll((key, value) -> List.copyOf(value));
                    var world = loadWorld(result);
                    catalog = new Catalog(List.copyOf(result), Map.copyOf(regions), world);
                } catch (IOException error) {
                    throw new IllegalStateException("Could not load the city directory.", error);
                }
            }
            return catalog;
        }
    }

    private Map<Integer, List<City>> loadWorld(List<City> cities) throws IOException {
        var latitudes = new HashMap<Integer, List<City>>();
        var countries = new HashMap<String, String>();
        var resource = new ClassPathResource("geography/world-cities.tsv.gz");
        try (var input = new BufferedReader(new InputStreamReader(new GZIPInputStream(resource.getInputStream()), StandardCharsets.UTF_8))) {
            for (String line; (line = input.readLine()) != null; ) {
                var row = line.split("\t", -1);
                String country = countries.computeIfAbsent(row[2], code ->
                        new Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH));
                String primary = normalize(row[0]);
                String ascii = normalize(row[7]);
                var names = primary.equals(ascii) ? List.of(primary) : List.of(primary, ascii);
                var city = new City(row[0], row[1].isEmpty() ? null : row[1].intern(), country,
                        Double.parseDouble(row[3]), Double.parseDouble(row[4]), Long.parseLong(row[5]), row[6].intern(), names);
                cities.add(city);
                latitudes.computeIfAbsent((int) Math.floor(city.latitude()), key -> new ArrayList<>()).add(city);
            }
        }
        return latitudes;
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
                        .thenComparing(match -> match.city().name()).thenComparing(match -> match.city().label()))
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

    public Optional<LocationDtos.SearchResult> nearbyWorld(double lat, double lng) {
        var buckets = catalog().worldByLatitude();
        City nearest = null;
        double best = 35;
        int band = (int) Math.floor(lat);
        for (int i = band - 1; i <= band + 1; i++) {
            for (City city : buckets.getOrDefault(i, List.of())) {
                double distance = city.distanceFrom(lat, lng);
                if (distance < best) {
                    best = distance;
                    nearest = city;
                }
            }
        }
        return Optional.ofNullable(nearest).map(City::result);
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

    private record City(String name, String state, String country, double latitude, double longitude,
                        long population, String timezone, List<String> names) {
        String label() { return state == null || state.equals(name) ? name + ", " + country : name + ", " + state + ", " + country; }

        LocationDtos.SearchResult result() {
            return new LocationDtos.SearchResult(label(), state, country, latitude, longitude, timezone);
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
