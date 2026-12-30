package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.time.Instant;
import java.util.List;

/** Збережена оцінка погоди та ризику для однієї контрольної точки. */
public record RouteHistoryPoint(
        int index,
        TrackPoint trackPoint,
        Instant arrivalTime,
        WeatherSnapshot weather,
        RiskAssessment riskAssessment) {

    public RouteHistoryPoint {
        if (index < 0 || trackPoint == null || arrivalTime == null || riskAssessment == null) {
            throw new IllegalArgumentException("Некоректна збережена контрольна точка");
        }
        if (weather == null && (riskAssessment.level() != RiskLevel.UNKNOWN
                || !riskAssessment.reasons().contains(RiskReason.WEATHER_DATA_UNAVAILABLE))) {
            throw new IllegalArgumentException("Відсутній прогноз має мати рівень UNKNOWN");
        }
        riskAssessment = new RiskAssessment(riskAssessment.level(), List.copyOf(riskAssessment.reasons()));
    }
}
