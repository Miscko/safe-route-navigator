package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Локалізовані адресні атрибути Photon GeoJSON feature. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PhotonProperties(
        String name,
        String street,
        String housenumber,
        String postcode,
        String city,
        String district,
        String county,
        String state,
        String country,
        @JsonProperty("countrycode") String countryCode) {
}
