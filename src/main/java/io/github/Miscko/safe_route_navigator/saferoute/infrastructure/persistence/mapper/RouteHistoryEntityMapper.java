package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.mapper;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskAssessment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistoryPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RoutePointForecast;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.entity.RouteHistoryEntity;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.entity.RouteHistoryPointEntity;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Перетворює доменні знімки прогнозу на окремі persistence entities і назад. */
@Component
public class RouteHistoryEntityMapper {

    public RouteHistoryEntity toEntity(RouteForecastResult forecast, Instant createdAt) {
        RouteHistoryEntity route = new RouteHistoryEntity();
        route.setId(UUID.randomUUID());
        route.setStartLatitude(forecast.route().controlPoints().getFirst().geoPoint().latitude());
        route.setStartLongitude(forecast.route().controlPoints().getFirst().geoPoint().longitude());
        route.setDestinationLatitude(forecast.route().controlPoints().getLast().geoPoint().latitude());
        route.setDestinationLongitude(forecast.route().controlPoints().getLast().geoPoint().longitude());
        route.setCreatedAt(createdAt);
        route.setDepartureTime(forecast.departureTime());
        route.setArrivalTime(forecast.destinationArrivalTime());
        route.setDistanceMeters(forecast.route().distanceMeters());
        route.setDurationSeconds(forecast.route().durationSeconds());
        route.setOverallRiskLevel(forecast.overallRiskLevel().name());
        route.setWeatherDataComplete(forecast.weatherDataComplete());

        for (int i = 0; i < forecast.pointForecasts().size(); i++) {
            route.addPoint(toEntity(forecast.pointForecasts().get(i), i));
        }
        return route;
    }

    public RouteHistory toDomain(RouteHistoryEntity entity) {
        List<RouteHistoryPoint> points = entity.getPoints().stream()
                .sorted(java.util.Comparator.comparingInt(RouteHistoryPointEntity::getPointIndex))
                .map(this::toDomain)
                .toList();
        return toDomain(entity, points);
    }

    public RouteHistory toSummaryDomain(RouteHistoryEntity entity) {
        return toDomain(entity, List.of());
    }

    private RouteHistory toDomain(RouteHistoryEntity entity, List<RouteHistoryPoint> points) {
        return new RouteHistory(
                entity.getId(),
                new GeoPoint(entity.getStartLatitude(), entity.getStartLongitude()),
                new GeoPoint(entity.getDestinationLatitude(), entity.getDestinationLongitude()),
                entity.getCreatedAt(),
                entity.getDepartureTime(),
                entity.getArrivalTime(),
                entity.getDistanceMeters(),
                entity.getDurationSeconds(),
                RiskLevel.valueOf(entity.getOverallRiskLevel()),
                entity.isWeatherDataComplete(),
                points);
    }

    private RouteHistoryPointEntity toEntity(RoutePointForecast point, int index) {
        RouteHistoryPointEntity entity = new RouteHistoryPointEntity();
        entity.setId(UUID.randomUUID());
        entity.setPointIndex(index);
        TrackPoint trackPoint = point.trackPoint();
        entity.setLatitude(trackPoint.geoPoint().latitude());
        entity.setLongitude(trackPoint.geoPoint().longitude());
        entity.setCumulativeDistanceMeters(trackPoint.distanceMeters());
        entity.setCumulativeElapsedSeconds(trackPoint.elapsedTimeSeconds());
        entity.setArrivalTime(point.arrivalTime());
        WeatherSnapshot weather = point.weather();
        if (weather != null) {
            entity.setForecastTime(weather.forecastTime());
            entity.setTemperatureCelsius(weather.temperatureCelsius());
            entity.setPrecipitationMmPerHour(weather.precipitationMmPerHour());
            entity.setSnowfallCmPerHour(weather.snowfallCmPerHour());
            entity.setWindSpeedKmh(weather.windSpeedKmh());
            entity.setWindGustKmh(weather.windGustKmh());
            entity.setVisibilityMeters(weather.visibilityMeters());
        }
        entity.setRiskLevel(point.riskAssessment().level().name());
        entity.setRiskReasons(point.riskAssessment().reasons().stream()
                .map(Enum::name)
                .collect(java.util.stream.Collectors.joining(",")));
        return entity;
    }

    private RouteHistoryPoint toDomain(RouteHistoryPointEntity entity) {
        WeatherSnapshot weather = entity.getForecastTime() == null ? null : new WeatherSnapshot(
                entity.getTemperatureCelsius(),
                entity.getPrecipitationMmPerHour(),
                entity.getSnowfallCmPerHour(),
                entity.getWindSpeedKmh(),
                entity.getWindGustKmh(),
                entity.getVisibilityMeters(),
                entity.getForecastTime());
        List<RiskReason> reasons = entity.getRiskReasons().isEmpty()
                ? List.of()
                : Arrays.stream(entity.getRiskReasons().split(","))
                    .map(RiskReason::valueOf)
                    .toList();
        return new RouteHistoryPoint(
                entity.getPointIndex(),
                new TrackPoint(
                        new GeoPoint(entity.getLatitude(), entity.getLongitude()),
                        entity.getCumulativeDistanceMeters(),
                        entity.getCumulativeElapsedSeconds()),
                entity.getArrivalTime(),
                weather,
                new RiskAssessment(RiskLevel.valueOf(entity.getRiskLevel()), reasons));
    }
}
