package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskAssessment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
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

class RouteForecastResponseMapperTest {

    private static final Instant DEPARTURE = Instant.parse("2026-12-29T10:00:00Z");
    private final RouteForecastResponseMapper mapper = new RouteForecastResponseMapper();

    @Test
    void segmentsKeepAllOriginalRoadVerticesAndShareBoundariesWithoutGaps() {
        GeoPoint start = new GeoPoint(49.0, 24.0);
        GeoPoint firstBend = new GeoPoint(49.1, 24.0);
        GeoPoint secondBend = new GeoPoint(49.1, 24.1);
        GeoPoint finish = new GeoPoint(49.2, 24.1);
        Route route = route(
                List.of(start, firstBend, secondBend, finish),
                track(start, 0, 0),
                track(secondBend, 20_000, 1_000),
                track(finish, 30_000, 2_000));

        RouteForecastResponse response = mapper.toResponse(result(
                route,
                List.of(forecast(route.controlPoints().get(0), safeWeather()),
                        forecast(route.controlPoints().get(1), safeWeather()),
                        forecast(route.controlPoints().get(2), safeWeather())),
                List.of(
                        new RouteRiskSegment(0, 1, RiskLevel.SAFE, List.of()),
                        new RouteRiskSegment(1, 2, RiskLevel.SAFE, List.of()))));

        assertEquals(List.of(start, firstBend, secondBend, finish),
                response.geometry().stream().map(point -> new GeoPoint(point.latitude(), point.longitude())).toList());
        List<GeoPointResponse> firstSegment = response.segments().get(0).geometry();
        List<GeoPointResponse> secondSegment = response.segments().get(1).geometry();
        assertEquals(List.of(start, firstBend, secondBend),
                points(firstSegment));
        assertEquals(List.of(secondBend, finish), points(secondSegment));
        assertEquals(firstSegment.getLast(), secondSegment.getFirst());
    }

    @Test
    void interpolatesControlPointBoundaryOnOriginalEdgeAndRetainsRepeatedCoordinates() {
        GeoPoint start = new GeoPoint(49.0, 24.0);
        GeoPoint repeated = new GeoPoint(49.1, 24.0);
        GeoPoint finish = new GeoPoint(49.2, 24.0);
        GeoPoint interpolated = new GeoPoint(49.15, 24.0);
        Route route = route(
                List.of(start, repeated, repeated, finish),
                track(start, 0, 0),
                track(interpolated, 15_000, 1_500),
                track(finish, 30_000, 3_000));

        RouteForecastResponse response = mapper.toResponse(result(
                route,
                List.of(forecast(route.controlPoints().get(0), safeWeather()),
                        forecast(route.controlPoints().get(1), safeWeather()),
                        forecast(route.controlPoints().get(2), safeWeather())),
                List.of(
                        new RouteRiskSegment(0, 1, RiskLevel.SAFE, List.of()),
                        new RouteRiskSegment(1, 2, RiskLevel.SAFE, List.of()))));

        assertEquals(interpolated, point(response.segments().get(0).geometry().getLast()));
        assertEquals(interpolated, point(response.segments().get(1).geometry().getFirst()));
        assertEquals(repeated, point(response.segments().get(0).geometry().get(1)));
        assertEquals(repeated, point(response.segments().get(0).geometry().get(2)));
        assertEquals(finish, point(response.segments().get(1).geometry().getLast()));
    }

    @Test
    void absentForecastIsRepresentedAsNullWithoutInventedWeatherValues() {
        GeoPoint start = new GeoPoint(49.0, 24.0);
        GeoPoint finish = new GeoPoint(49.1, 24.0);
        Route route = route(List.of(start, finish), track(start, 0, 0), track(finish, 10_000, 600));
        RoutePointForecast first = forecast(route.controlPoints().getFirst(), null);
        RouteForecastResponse response = mapper.toResponse(result(
                route,
                List.of(first, forecast(route.controlPoints().getLast(), safeWeather())),
                List.of(new RouteRiskSegment(0, 1, RiskLevel.UNKNOWN, List.of()))));

        assertNull(response.controlPoints().getFirst().weather());
        assertNull(response.controlPoints().getFirst().forecastTime());
    }

    private List<GeoPoint> points(List<GeoPointResponse> values) {
        return values.stream().map(this::point).toList();
    }

    private GeoPoint point(GeoPointResponse value) {
        return new GeoPoint(value.latitude(), value.longitude());
    }

    private Route route(List<GeoPoint> geometry, TrackPoint... controls) {
        List<TrackPoint> controlPoints = List.of(controls);
        return new Route(controls[controls.length - 1].distanceMeters(),
                controls[controls.length - 1].elapsedTimeSeconds(), geometry, controlPoints);
    }

    private TrackPoint track(GeoPoint point, double distance, double seconds) {
        return new TrackPoint(point, distance, seconds);
    }

    private RoutePointForecast forecast(TrackPoint point, WeatherSnapshot weather) {
        RiskAssessment risk = weather == null
                ? new RiskAssessment(RiskLevel.UNKNOWN,
                List.of(io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason.WEATHER_DATA_UNAVAILABLE))
                : new RiskAssessment(RiskLevel.SAFE, List.of());
        return new RoutePointForecast(point, DEPARTURE, weather, risk);
    }

    private WeatherSnapshot safeWeather() {
        return new WeatherSnapshot(10.0, 0.0, 0.0, 10.0, 20.0, 10_000.0, DEPARTURE);
    }

    private RouteForecastResult result(
            Route route, List<RoutePointForecast> forecasts, List<RouteRiskSegment> segments) {
        return new RouteForecastResult(
                route, DEPARTURE, DEPARTURE.plusSeconds((long) route.durationSeconds()),
                forecasts, segments, RiskLevel.SAFE,
                Map.of(RiskLevel.SAFE, forecasts.size(), RiskLevel.WARNING, 0,
                        RiskLevel.DANGER, 0, RiskLevel.UNKNOWN, 0),
                true);
    }
}
