package com.transtrack.core.identity.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.transtrack.core.identity.api.dto.AddressLookupResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Resolves GPS coordinates to a street address using OpenStreetMap Nominatim (free/open-source).
 */
@Service
public class LocationLookupService {

    private static final Logger log = LoggerFactory.getLogger(LocationLookupService.class);

    private final RestClient nominatimClient;
    private final RestClient postalPinClient;

    public LocationLookupService(RestClient.Builder restClientBuilder) {
        this.nominatimClient = restClientBuilder
                .baseUrl("https://nominatim.openstreetmap.org")
                .defaultHeader(HttpHeaders.USER_AGENT, "TransTrack/1.0 (open-source-logistics)")
                .build();
        this.postalPinClient = restClientBuilder
                .baseUrl("https://api.postalpincode.in")
                .build();
    }

    public AddressLookupResponse reverseGeocode(double lat, double lon) {
        try {
            JsonNode root = nominatimClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/reverse")
                            .queryParam("lat", lat)
                            .queryParam("lon", lon)
                            .queryParam("format", "jsonv2")
                            .queryParam("addressdetails", "1")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);

            if (root == null || root.path("address").isMissingNode()) {
                return AddressLookupResponse.unresolved();
            }

            JsonNode addr = root.path("address");
            String houseNumber = text(addr, "house_number");
            String road = firstNonBlank(text(addr, "road"), text(addr, "residential"), text(addr, "pedestrian"));
            String line1 = (houseNumber + " " + road).trim();
            if (line1.isBlank()) {
                line1 = firstNonBlank(text(addr, "neighbourhood"), text(addr, "suburb"), text(addr, "village"));
            }
            String line2 = firstNonBlank(text(addr, "suburb"), text(addr, "neighbourhood"), text(addr, "county"));
            if (line2.equals(line1)) {
                line2 = text(addr, "state_district");
            }
            String city = firstNonBlank(
                    text(addr, "city"),
                    text(addr, "town"),
                    text(addr, "village"),
                    text(addr, "state_district")
            );
            String state = text(addr, "state");
            String country = text(addr, "country");
            String pinCode = text(addr, "postcode");

            return new AddressLookupResponse(true, line1, line2, city, state, country, pinCode);
        } catch (Exception ex) {
            log.warn("Reverse geocoding failed for ({}, {}): {}", lat, lon, ex.getMessage());
            return AddressLookupResponse.unresolved();
        }
    }

    public AddressLookupResponse lookupIndianPinCode(String pinCode) {
        try {
            JsonNode root = postalPinClient.get()
                    .uri("/pincode/{pin}", pinCode.trim())
                    .retrieve()
                    .body(JsonNode.class);

            if (root == null || !root.isArray() || root.isEmpty()) {
                return AddressLookupResponse.unresolved();
            }
            JsonNode first = root.get(0);
            if (!"Success".equalsIgnoreCase(first.path("Status").asText())) {
                return AddressLookupResponse.unresolved();
            }
            JsonNode postOffices = first.path("PostOffice");
            if (!postOffices.isArray() || postOffices.isEmpty()) {
                return AddressLookupResponse.unresolved();
            }
            JsonNode po = postOffices.get(0);
            String area = text(po, "Name");
            String city = firstNonBlank(text(po, "Block"), text(po, "District"));
            String state = text(po, "State");
            String country = firstNonBlank(text(po, "Country"), "India");
            return new AddressLookupResponse(true, "", area, city, state, country, pinCode.trim());
        } catch (Exception ex) {
            log.warn("PIN lookup failed for {}: {}", pinCode, ex.getMessage());
            return AddressLookupResponse.unresolved();
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return child != null && !child.isNull() ? child.asText("").trim() : "";
    }

    private String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate;
            }
        }
        return "";
    }
}
