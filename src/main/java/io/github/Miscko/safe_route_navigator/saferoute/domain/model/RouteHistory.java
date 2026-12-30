package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Персистентний доменний знімок прогнозу без повної геометрії маршруту. */
public record RouteHistory(
        UUID id,
        GeoPoint start,
        GeoPoint destination,
        Instant createdAt,
        Instant departureTime,
        Instant arrivalTime,
        double distanceMeters,
        double durationSeconds,
        RiskLevel overallRiskLevel,
        boolean weatherDataComplete,
        List<RouteHistoryPoint> points) {

    public RouteHistory {
        if (id == null || start == null || destination == null || createdAt == null
                || departureTime == null || arrivalTime == null || overallRiskLevel == null
                || !Double.isFinite(distanceMeters) || distanceMeters < 0
                || !Double.isFinite(durationSeconds) || durationSeconds < 0
                || points == null) {
            throw new IllegalArgumentException("Некоректний запис історії маршруту");
        }
        points = List.copyOf(points);
    }
}
