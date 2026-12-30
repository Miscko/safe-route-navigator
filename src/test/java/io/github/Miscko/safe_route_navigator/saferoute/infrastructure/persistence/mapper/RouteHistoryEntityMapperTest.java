package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.mapper;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskAssessment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RoutePointForecast;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteRiskSegment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RouteHistoryEntityMapperTest {

    @Test
    void mapsForecastAndNullWeatherFieldsWithoutInventingValues() {
        RouteHistoryEntityMapper mapper = new RouteHistoryEntityMapper();
        RouteForecastResult forecast = forecast();
        Instant createdAt = Instant.parse("2026-12-30T09:00:00Z");

        var entity = mapper.toEntity(forecast, createdAt);
        var history = mapper.toDomain(entity);

        assertEquals(createdAt, history.createdAt());
        assertEquals(forecast.route().controlPoints().getFirst().geoPoint(), history.start());
        assertEquals(forecast.route().controlPoints().getLast().geoPoint(), history.destination());
        assertNull(history.points().getFirst().weather());
        assertEquals(RiskReason.WEATHER_DATA_UNAVAILABLE,
                history.points().getFirst().riskAssessment().reasons().getFirst());
        assertNull(history.points().getLast().weather().precipitationMmPerHour());
        assertEquals(12.5, history.points().getLast().weather().temperatureCelsius());
        assertEquals(forecast.pointForecasts().getLast().weather().forecastTime(),
                history.points().getLast().weather().forecastTime());
    }

    private RouteForecastResult forecast() {
        Instant departure = Instant.parse("2026-12-30T10:00:00Z");
        GeoPoint start = new GeoPoint(49.0, 24.0);
        GeoPoint finish = new GeoPoint(49.1, 24.1);
        TrackPoint first = new TrackPoint(start, 0, 0);
        TrackPoint last = new TrackPoint(finish, 1000, 600);
        Route route = new Route(1000, 600, List.of(start, finish), List.of(first, last));
        WeatherSnapshot weather = new WeatherSnapshot(12.5, null, 0.0, 10.0, 15.0, 9000.0,
                Instant.parse("2026-12-30T12:00:00Z"));
        List<RoutePointForecast> points = List.of(
                new RoutePointForecast(first, departure, null,
                        new RiskAssessment(RiskLevel.UNKNOWN, List.of(RiskReason.WEATHER_DATA_UNAVAILABLE))),
                new RoutePointForecast(last, departure.plusSeconds(600), weather,
                        new RiskAssessment(RiskLevel.SAFE, List.of())));
        return new RouteForecastResult(
                route, departure, departure.plusSeconds(600), points,
                List.of(new RouteRiskSegment(0, 1, RiskLevel.UNKNOWN,
                        List.of(RiskReason.WEATHER_DATA_UNAVAILABLE))),
                RiskLevel.UNKNOWN,
                Map.of(RiskLevel.SAFE, 1, RiskLevel.WARNING, 0,
                        RiskLevel.DANGER, 0, RiskLevel.UNKNOWN, 1),
                false);
    }
}
