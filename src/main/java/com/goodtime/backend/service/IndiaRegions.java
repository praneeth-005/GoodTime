package com.goodtime.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.zip.GZIPInputStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class IndiaRegions {
    private final ObjectMapper mapper;
    private volatile List<Region> regions;

    public IndiaRegions(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Optional<String> at(double latitude, double longitude) {
        return regions().stream().filter(region -> region.contains(longitude, latitude))
                .map(Region::name).findFirst();
    }

    private List<Region> regions() {
        List<Region> loaded = regions;
        if (loaded != null) return loaded;
        synchronized (this) {
            if (regions == null) {
                var resource = new ClassPathResource("geography/india-adm1.json.gz");
                try (var input = new GZIPInputStream(resource.getInputStream())) {
                    var result = new ArrayList<Region>();
                    for (var node : mapper.readTree(input)) {
                        var polygons = mapper.treeToValue(node.get(1), double[][][][].class);
                        result.add(new Region(node.get(0).asText(), Arrays.stream(polygons).map(Polygon::new).toList()));
                    }
                    regions = List.copyOf(result);
                } catch (IOException error) {
                    throw new IllegalStateException("Could not load India region boundaries.", error);
                }
            }
            return regions;
        }
    }

    private record Region(String name, List<Polygon> polygons) {
        boolean contains(double x, double y) {
            return polygons.stream().anyMatch(polygon -> polygon.contains(x, y));
        }
    }

    private static final class Polygon {
        private final double[][][] rings;
        private double west = Double.POSITIVE_INFINITY;
        private double east = Double.NEGATIVE_INFINITY;
        private double south = Double.POSITIVE_INFINITY;
        private double north = Double.NEGATIVE_INFINITY;

        Polygon(double[][][] rings) {
            this.rings = rings;
            for (double[] vertex : rings[0]) {
                west = Math.min(west, vertex[0]);
                east = Math.max(east, vertex[0]);
                south = Math.min(south, vertex[1]);
                north = Math.max(north, vertex[1]);
            }
        }

        boolean contains(double x, double y) {
            if (x < west || x > east || y < south || y > north || !insideRing(rings[0], x, y)) return false;
            for (int i = 1; i < rings.length; i++) {
                if (insideRing(rings[i], x, y)) return false;
            }
            return true;
        }

        private static boolean insideRing(double[][] ring, double x, double y) {
            boolean inside = false;
            double[] previous = ring[ring.length - 1];
            for (double[] vertex : ring) {
                if ((vertex[1] > y) != (previous[1] > y)
                        && x < vertex[0] + (previous[0] - vertex[0]) * (y - vertex[1]) / (previous[1] - vertex[1])) {
                    inside = !inside;
                }
                previous = vertex;
            }
            return inside;
        }
    }
}
