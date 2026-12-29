package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record RouteForecastResponse(
        double distanceMeters,
        double durationSeconds,
        Instant departureTime,
        Instant expectedArrivalTime,
        RiskLevel overallRisk,
        Map<RiskLevel, Integer> riskCounts,
        boolean weatherDataComplete,
        String safetyNotice,
        List<GeoPointResponse> geometry,
        List<ControlPointForecastResponse> controlPoints,
        List<RouteSegmentResponse> segments) {

    public RouteForecastResponse {
        riskCounts = Map.copyOf(riskCounts);
        geometry = List.copyOf(geometry);
        controlPoints = List.copyOf(controlPoints);
        segments = List.copyOf(segments);
    }
}
