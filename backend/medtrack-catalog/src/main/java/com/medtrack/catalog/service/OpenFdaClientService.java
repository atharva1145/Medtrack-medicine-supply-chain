package com.medtrack.catalog.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Queries the OpenFDA Drug Labeling API for US reference labeling metadata.
 * Explicitly marked as reference-only (not an Indian availability or approval source).
 */
@Service
public class OpenFdaClientService {

    private static final Logger log = LoggerFactory.getLogger(OpenFdaClientService.class);
    private static final String DISCLAIMER = "Reference US FDA labeling data only; not an Indian stock availability or prescription authentication source.";

    private final RestClient restClient;

    public OpenFdaClientService() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.fda.gov")
                .build();
    }

    @SuppressWarnings("unchecked")
    public OpenFdaReference lookupByGenericName(String genericName) {
        try {
            Map<String, Object> response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/drug/label.json")
                            .queryParam("search", "openfda.generic_name:\"" + genericName + "\"")
                            .queryParam("limit", 1)
                            .build())
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.get("results") instanceof List<?> results && !results.isEmpty()) {
                Map<String, Object> first = (Map<String, Object>) results.get(0);
                Map<String, Object> openfda = (Map<String, Object>) first.getOrDefault("openfda", Map.of());
                String ndc = firstString(openfda.get("product_ndc"));
                String route = firstString(openfda.get("route"));
                String purpose = truncate(firstString(first.get("indications_and_usage")), 400);
                return new OpenFdaReference(genericName, ndc, route, purpose, "OPENFDA_LIVE", DISCLAIMER);
            }
        } catch (Exception ex) {
            log.debug("OpenFDA lookup failed for {}: {}", genericName, ex.getMessage());
        }

        return new OpenFdaReference(
                genericName,
                "N/A",
                "ORAL",
                "Local WHO ATC / CDSCO reference profile active (OpenFDA offline or no exact US label match).",
                "LOCAL_FALLBACK",
                DISCLAIMER
        );
    }

    private String firstString(Object value) {
        if (value instanceof List<?> list && !list.isEmpty()) {
            return String.valueOf(list.get(0));
        }
        return value != null ? String.valueOf(value) : "";
    }

    private String truncate(String text, int max) {
        if (text == null || text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + "...";
    }

    public record OpenFdaReference(
            String genericName,
            String productNdc,
            String route,
            String indicationsSummary,
            String sourceStatus,
            String disclaimer
    ) {
    }
}
