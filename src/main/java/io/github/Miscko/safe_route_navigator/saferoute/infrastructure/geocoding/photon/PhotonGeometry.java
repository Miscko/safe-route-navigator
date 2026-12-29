package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PhotonGeometry(String type, List<Double> coordinates) {
}
