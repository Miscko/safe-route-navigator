package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistoryPoint;

import java.time.Instant;
import java.util.List;

/** Збережена контрольна точка для відповіді API історії. */
public record RouteHistoryPointResponse(
        int index,
        double latitude,
        double longitude,
        double cumulativeDistanceMeters,
        double cumulativeElapsedSeconds,
        Instant arrivalTime,
        Instant forecastTime,
        WeatherResponse weather,
        String riskLevel,
        List<String> riskReasons) {

    public RouteHistoryPointResponse {
        riskReasons = List.copyOf(riskReasons);
    }

    public static RouteHistoryPointResponse from(RouteHistoryPoint point) {
        var trackPoint = point.trackPoint();
        var geoPoint = trackPoint.geoPoint();
        var weather = point.weather();
        return new RouteHistoryPointResponse(
                point.index(),
                geoPoint.latitude(),
                geoPoint.longitude(),
                trackPoint.distanceMeters(),
                trackPoint.elapsedTimeSeconds(),
                point.arrivalTime(),
                weather == null ? null : weather.forecastTime(),
                weather == null ? null : new WeatherResponse(
                        weather.temperatureCelsius(),
                        weather.precipitationMmPerHour(),
                        weather.snowfallCmPerHour(),
                        weather.windSpeedKmh(),
                        weather.windGustKmh(),
                        weather.visibilityMeters()),
                point.riskAssessment().level().name(),
                point.riskAssessment().reasons().stream().map(Enum::name).toList());
    }
}
