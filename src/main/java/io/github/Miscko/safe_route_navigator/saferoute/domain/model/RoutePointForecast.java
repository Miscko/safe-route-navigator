package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.time.Instant;

/** Погодний ризик і, якщо доступний, погодний прогноз для однієї контрольної точки. */
public record RoutePointForecast(
        TrackPoint trackPoint,
        Instant arrivalTime,
        WeatherSnapshot weather,
        RiskAssessment riskAssessment) {

    public RoutePointForecast {
        if (trackPoint == null || arrivalTime == null || riskAssessment == null) {
            throw new IllegalArgumentException(
                    "Контрольна точка, час прибуття та оцінка ризику є обов'язковими");
        }
        if (weather == null && (riskAssessment.level() != RiskLevel.UNKNOWN
                || !riskAssessment.reasons().contains(RiskReason.WEATHER_DATA_UNAVAILABLE))) {
            throw new IllegalArgumentException(
                    "Без погодних даних оцінка має бути UNKNOWN з причиною відсутності даних");
        }
    }
}
