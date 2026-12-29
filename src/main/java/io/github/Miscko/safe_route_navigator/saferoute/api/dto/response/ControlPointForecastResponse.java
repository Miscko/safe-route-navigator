package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;

import java.time.Instant;
import java.util.List;

public record ControlPointForecastResponse(
        int index,
        double latitude,
        double longitude,
        double cumulativeDistanceMeters,
        double cumulativeElapsedSeconds,
        Instant arrivalTime,
        Instant forecastTime,
        WeatherResponse weather,
        RiskLevel riskLevel,
        List<RiskReason> riskReasons) {

    public ControlPointForecastResponse {
        riskReasons = List.copyOf(riskReasons);
    }
}
