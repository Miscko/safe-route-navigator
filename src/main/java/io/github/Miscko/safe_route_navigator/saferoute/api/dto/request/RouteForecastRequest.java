package io.github.Miscko.safe_route_navigator.saferoute.api.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record RouteForecastRequest(
        @NotNull @Valid GeoPointRequest start,
        @NotNull @Valid GeoPointRequest destination,
        @NotNull OffsetDateTime departureTime) {
}
