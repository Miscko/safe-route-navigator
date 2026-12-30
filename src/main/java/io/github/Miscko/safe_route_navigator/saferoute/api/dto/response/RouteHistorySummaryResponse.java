package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;

import java.time.Instant;
import java.util.UUID;

/** Короткий DTO для сортування та перегляду списку історії. */
public record RouteHistorySummaryResponse(
        UUID id,
        double startLatitude,
        double startLongitude,
        double destinationLatitude,
        double destinationLongitude,
        Instant createdAt,
        Instant departureTime,
        Instant arrivalTime,
        double distanceMeters,
        double durationSeconds,
        String overallRiskLevel,
        boolean weatherDataComplete) {

    public static RouteHistorySummaryResponse from(RouteHistory history) {
        return new RouteHistorySummaryResponse(
                history.id(),
                history.start().latitude(),
                history.start().longitude(),
                history.destination().latitude(),
                history.destination().longitude(),
                history.createdAt(),
                history.departureTime(),
                history.arrivalTime(),
                history.distanceMeters(),
                history.durationSeconds(),
                history.overallRiskLevel().name(),
                history.weatherDataComplete());
    }
}
