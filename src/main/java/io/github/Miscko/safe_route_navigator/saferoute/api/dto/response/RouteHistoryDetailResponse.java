package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Повний збережений результат; геометрія дороги не зберігається на цьому етапі. */
public record RouteHistoryDetailResponse(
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
        boolean weatherDataComplete,
        List<RouteHistoryPointResponse> points,
        String forecastStatus) {

    public RouteHistoryDetailResponse {
        points = List.copyOf(points);
    }

    public static RouteHistoryDetailResponse from(RouteHistory history) {
        return new RouteHistoryDetailResponse(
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
                history.weatherDataComplete(),
                history.points().stream().map(RouteHistoryPointResponse::from).toList(),
                "SAVED_HISTORICAL_FORECAST");
    }
}
