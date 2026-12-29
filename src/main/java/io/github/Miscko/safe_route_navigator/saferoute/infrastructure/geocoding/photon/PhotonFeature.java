package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PhotonFeature(String type, PhotonGeometry geometry, PhotonProperties properties) {
}
