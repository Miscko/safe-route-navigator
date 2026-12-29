package io.github.Miscko.safe_route_navigator.saferoute.api.dto.request;

import io.github.Miscko.safe_route_navigator.saferoute.api.validation.FiniteNumber;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record GeoPointRequest(
        @NotNull @FiniteNumber
        @DecimalMin(value = "-90.0") @DecimalMax(value = "90.0")
        Double latitude,
        @NotNull @FiniteNumber
        @DecimalMin(value = "-180.0") @DecimalMax(value = "180.0")
        Double longitude) {

    public GeoPoint toDomain() {
        return new GeoPoint(latitude, longitude);
    }
}
