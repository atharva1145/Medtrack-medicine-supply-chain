package com.medtrack.userpharmacy.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Integrates with OpenStreetMap Nominatim for address geocoding, with deterministic
 * Indian metro coordinate fallback when offline or rate-limited.
 */
@Service
public class OsmGeocodingService {

    private static final Logger log = LoggerFactory.getLogger(OsmGeocodingService.class);

    private static final Map<String, double[]> CITY_COORDINATES = Map.of(
            "bengaluru", new double[]{12.9716, 77.5946},
            "bangalore", new double[]{12.9716, 77.5946},
            "mumbai", new double[]{19.0760, 72.8777},
            "delhi", new double[]{28.6139, 77.2090},
            "new delhi", new double[]{28.6139, 77.2090},
            "pune", new double[]{18.5204, 73.8567},
            "hyderabad", new double[]{17.3850, 78.4867},
            "chennai", new double[]{13.0827, 80.2707}
    );

    private final RestClient restClient;

    public OsmGeocodingService() {
        this.restClient = RestClient.builder()
                .baseUrl("https://nominatim.openstreetmap.org")
                .defaultHeader("User-Agent", "MedTrack-Coordination-Platform/1.0")
                .build();
    }

    public GeocodeResult geocode(String address, String city, String state) {
        String query = String.join(", ", address, city, state, "India");
        try {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> results = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/search")
                            .queryParam("q", query)
                            .queryParam("format", "json")
                            .queryParam("limit", 1)
                            .build())
                    .retrieve()
                    .body(List.class);

            if (results != null && !results.isEmpty()) {
                Map<String, Object> first = results.get(0);
                double lat = Double.parseDouble(String.valueOf(first.get("lat")));
                double lon = Double.parseDouble(String.valueOf(first.get("lon")));
                return new GeocodeResult(lat, lon, "OPENSTREETMAP_NOMINATIM");
            }
        } catch (Exception ex) {
            log.debug("OSM Nominatim lookup unavailable ({}), using city fallback for {}", ex.getMessage(), city);
        }

        double[] fallback = CITY_COORDINATES.getOrDefault(
                city == null ? "" : city.trim().toLowerCase(),
                new double[]{12.9716, 77.5946});
        return new GeocodeResult(fallback[0], fallback[1], "CITY_FALLBACK");
    }

    public record GeocodeResult(double latitude, double longitude, String source) {
    }
}
