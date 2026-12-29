package io.github.Miscko.safe_route_navigator.saferoute.application.service;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteForecastException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteLimitExceededException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteNotFoundException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.WeatherProviderException;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteProvider;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.WeatherProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import io.github.Miscko.safe_route_navigator.saferoute.domain.service.RiskScoringEngine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RouteForecastServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final GeoPoint START = new GeoPoint(49.0, 24.0);
    private static final GeoPoint DESTINATION = new GeoPoint(50.0, 25.0);

    private RouteProvider routeProvider;
    private WeatherProvider weatherProvider;
    private ExecutorService executor;
    private RouteForecastService service;

    @BeforeEach
    void setUp() {
        routeProvider = mock(RouteProvider.class);
        weatherProvider = mock(WeatherProvider.class);
        executor = Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name("test-route-weather-", 0).factory());
        service = serviceWith(routeProvider, weatherProvider, executor, new Semaphore(4, true), 100);
    }

    @AfterEach
    void closeExecutor() {
        executor.close();
    }

    @Test
    void calculatesArrivalTimeInSecondsAndFetchesForecastAtEachControlPoint() {
        Route route = route(
                track(START, 0.0, 0.0),
                track(new GeoPoint(49.5, 24.5), 10_000.0, 3_600.0),
                track(DESTINATION, 20_000.0, 7_200.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        when(weatherProvider.getForecast(any(), any())).thenAnswer(invocation ->
                safeWeather((Instant) invocation.getArgument(1)));

        RouteForecastResult result = service.forecastRoute(START, DESTINATION, NOW);

        assertEquals(NOW, result.departureTime());
        assertEquals(NOW, result.pointForecasts().get(0).arrivalTime());
        assertEquals(NOW.plusSeconds(3_600), result.pointForecasts().get(1).arrivalTime());
        assertEquals(NOW.plusSeconds(7_200), result.destinationArrivalTime());
        assertEquals(NOW.plusSeconds(7_200), result.pointForecasts().getLast().arrivalTime());
        assertEquals(3, result.pointForecasts().size());

        ArgumentCaptor<GeoPoint> pointCaptor = ArgumentCaptor.forClass(GeoPoint.class);
        verify(weatherProvider, org.mockito.Mockito.times(3))
                .getForecast(pointCaptor.capture(), any());
        assertTrue(pointCaptor.getAllValues().containsAll(
                List.of(START, new GeoPoint(49.5, 24.5), DESTINATION)));
    }

    @Test
    void preservesOriginalControlPointOrderWhenWeatherCompletesOutOfOrder() {
        Route route = route(
                track(START, 0.0, 0.0),
                track(new GeoPoint(49.3, 24.3), 5_000.0, 1_000.0),
                track(new GeoPoint(49.6, 24.6), 10_000.0, 2_000.0),
                track(DESTINATION, 15_000.0, 3_000.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        when(weatherProvider.getForecast(any(), any())).thenAnswer(invocation -> {
            GeoPoint point = invocation.getArgument(0);
            if (point.equals(START)) {
                Thread.yield();
            }
            return safeWeather((Instant) invocation.getArgument(1));
        });

        RouteForecastResult result = service.forecastRoute(START, DESTINATION, NOW);

        assertEquals(route.controlPoints(),
                result.pointForecasts().stream().map(forecast -> forecast.trackPoint()).toList());
    }

    @Test
    void aggregatesSafeWarningDangerAndUnknownWithExplicitPriority() {
        Route route = route(
                track(START, 0.0, 0.0),
                track(new GeoPoint(49.3, 24.3), 5_000.0, 1_000.0),
                track(new GeoPoint(49.6, 24.6), 10_000.0, 2_000.0),
                track(DESTINATION, 15_000.0, 3_000.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        when(weatherProvider.getForecast(any(), any())).thenAnswer(invocation -> {
            GeoPoint point = invocation.getArgument(0);
            Instant time = invocation.getArgument(1);
            if (point.equals(START)) {
                return safeWeather(time);
            }
            if (point.latitude() == 49.3) {
                return weather(time, 10.0, 0.5);
            }
            if (point.latitude() == 49.6) {
                return weather(time, 10.0, 8.0);
            }
            return new WeatherSnapshot(10.0, null, 0.0, 10.0, 10.0, 10_000.0, time);
        });

        RouteForecastResult result = service.forecastRoute(START, DESTINATION, NOW);

        assertEquals(RiskLevel.SAFE, result.pointForecasts().get(0).riskAssessment().level());
        assertEquals(RiskLevel.WARNING, result.pointForecasts().get(1).riskAssessment().level());
        assertEquals(RiskLevel.DANGER, result.pointForecasts().get(2).riskAssessment().level());
        assertEquals(RiskLevel.UNKNOWN, result.pointForecasts().get(3).riskAssessment().level());
        assertEquals(RiskLevel.DANGER, result.overallRiskLevel());
        assertEquals(1, result.riskCounts().get(RiskLevel.SAFE));
        assertEquals(1, result.riskCounts().get(RiskLevel.WARNING));
        assertEquals(1, result.riskCounts().get(RiskLevel.DANGER));
        assertEquals(1, result.riskCounts().get(RiskLevel.UNKNOWN));
        assertFalse(result.weatherDataComplete());
    }

    @Test
    void unknownTakesPriorityOverWarningWhenNoPointIsDangerous() {
        Route route = route(
                track(START, 0.0, 0.0),
                track(DESTINATION, 10_000.0, 1_000.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        when(weatherProvider.getForecast(START, NOW)).thenReturn(weather(NOW, 10.0, 0.5));
        when(weatherProvider.getForecast(DESTINATION, NOW.plusSeconds(1_000)))
                .thenThrow(new WeatherProviderException("weather unavailable"));

        RouteForecastResult result = service.forecastRoute(START, DESTINATION, NOW);

        assertEquals(RiskLevel.UNKNOWN, result.overallRiskLevel());
        assertEquals(List.of(RiskReason.WEATHER_DATA_UNAVAILABLE),
                result.pointForecasts().getLast().riskAssessment().reasons());
        assertEquals(RiskLevel.UNKNOWN, result.segments().getFirst().riskLevel());
        assertTrue(result.segments().getFirst().reasons().contains(RiskReason.PRECIPITATION));
        assertTrue(result.segments().getFirst().reasons()
                .contains(RiskReason.WEATHER_DATA_UNAVAILABLE));
    }

    @Test
    void createsOneSegmentBetweenEachAdjacentPairAndPreservesTheFullRoute() {
        Route route = route(
                track(START, 0.0, 0.0),
                track(new GeoPoint(49.5, 24.5), 10_000.0, 3_600.0),
                track(DESTINATION, 20_000.0, 7_200.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        when(weatherProvider.getForecast(any(), any())).thenAnswer(invocation ->
                safeWeather((Instant) invocation.getArgument(1)));

        RouteForecastResult result = service.forecastRoute(START, DESTINATION, NOW);

        assertEquals(2, result.segments().size());
        assertEquals(0, result.segments().getFirst().startControlPointIndex());
        assertEquals(1, result.segments().getFirst().endControlPointIndex());
        assertEquals(1, result.segments().getLast().startControlPointIndex());
        assertEquals(2, result.segments().getLast().endControlPointIndex());
        assertEquals(route, result.route());
        assertEquals(route.geometryPoints(), result.route().geometryPoints());
    }

    @Test
    void marksIndividualAndEntireWeatherOutagesAsUnknownWithoutStoppingOtherPoints() {
        Route route = route(
                track(START, 0.0, 0.0),
                track(new GeoPoint(49.5, 24.5), 10_000.0, 3_600.0),
                track(DESTINATION, 20_000.0, 7_200.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        when(weatherProvider.getForecast(any(), any())).thenAnswer(invocation -> {
            GeoPoint point = invocation.getArgument(0);
            if (point.equals(new GeoPoint(49.5, 24.5))) {
                throw new WeatherProviderException("provider offline");
            }
            return safeWeather((Instant) invocation.getArgument(1));
        });

        RouteForecastResult partial = service.forecastRoute(START, DESTINATION, NOW);

        assertEquals(RiskLevel.SAFE, partial.pointForecasts().getFirst().riskAssessment().level());
        assertEquals(RiskLevel.UNKNOWN, partial.pointForecasts().get(1).riskAssessment().level());
        assertEquals(RiskLevel.SAFE, partial.pointForecasts().getLast().riskAssessment().level());
        assertEquals(RiskLevel.UNKNOWN, partial.overallRiskLevel());
        assertFalse(partial.weatherDataComplete());

        doAnswer(invocation -> {
            throw new WeatherProviderException("provider offline");
        }).when(weatherProvider).getForecast(any(), any());
        RouteForecastResult total = service.forecastRoute(START, DESTINATION, NOW);
        assertEquals(RiskLevel.UNKNOWN, total.overallRiskLevel());
        assertEquals(3, total.riskCounts().get(RiskLevel.UNKNOWN));
        assertFalse(total.weatherDataComplete());
    }

    @Test
    void propagatesRouteFailureAndRejectsMissingRoute() {
        when(routeProvider.getDrivingRoute(START, DESTINATION))
                .thenThrow(new IllegalStateException("routing provider failed"));
        assertThrows(IllegalStateException.class,
                () -> service.forecastRoute(START, DESTINATION, NOW));
        verify(weatherProvider, never()).getForecast(any(), any());

        org.mockito.Mockito.doReturn(null)
                .when(routeProvider).getDrivingRoute(START, DESTINATION);
        assertThrows(RouteNotFoundException.class,
                () -> service.forecastRoute(START, DESTINATION, NOW));
    }

    @Test
    void rejectsPastDepartureAndExcessiveControlPointCountBeforeWeatherCalls() {
        assertThrows(IllegalArgumentException.class,
                () -> service.forecastRoute(START, DESTINATION, NOW.minusSeconds(1)));

        Route route = route(
                track(START, 0.0, 0.0),
                track(new GeoPoint(49.5, 24.5), 5_000.0, 500.0),
                track(DESTINATION, 10_000.0, 1_000.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        RouteForecastService limited = serviceWith(
                routeProvider, weatherProvider, executor, new Semaphore(4), 2);

        assertThrows(RouteLimitExceededException.class,
                () -> limited.forecastRoute(START, DESTINATION, NOW));
        verify(weatherProvider, never()).getForecast(any(), any());
    }

    @Test
    void computesArrivalAcrossCalendarDayAndRequiresNonNullInputs() {
        Instant lateDeparture = Instant.parse("2026-12-28T23:59:00Z");
        Route route = route(
                track(START, 0.0, 0.0),
                track(DESTINATION, 10_000.0, 120.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);
        when(weatherProvider.getForecast(any(), any())).thenAnswer(invocation ->
                safeWeather((Instant) invocation.getArgument(1)));

        RouteForecastResult result = service.forecastRoute(START, DESTINATION, lateDeparture);

        assertEquals(Instant.parse("2026-12-29T00:01:00Z"), result.destinationArrivalTime());
        assertThrows(IllegalArgumentException.class,
                () -> service.forecastRoute(null, DESTINATION, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> service.forecastRoute(START, null, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> service.forecastRoute(START, DESTINATION, null));
    }

    @Test
    void limitsConcurrentWeatherCallsWithSemaphore() throws Exception {
        int concurrencyLimit = 2;
        Route route = route(
                track(START, 0.0, 0.0),
                track(new GeoPoint(49.2, 24.2), 5_000.0, 500.0),
                track(new GeoPoint(49.4, 24.4), 10_000.0, 1_000.0),
                track(new GeoPoint(49.6, 24.6), 15_000.0, 1_500.0),
                track(new GeoPoint(49.8, 24.8), 20_000.0, 2_000.0),
                track(DESTINATION, 25_000.0, 2_500.0));
        when(routeProvider.getDrivingRoute(START, DESTINATION)).thenReturn(route);

        CountDownLatch firstWaveEntered = new CountDownLatch(concurrencyLimit);
        CountDownLatch releaseProviders = new CountDownLatch(1);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maximumActive = new AtomicInteger();
        doAnswer(invocation -> {
            int current = active.incrementAndGet();
            maximumActive.accumulateAndGet(current, Math::max);
            firstWaveEntered.countDown();
            try {
                assertTrue(releaseProviders.await(5, TimeUnit.SECONDS));
                return safeWeather((Instant) invocation.getArgument(1));
            } finally {
                active.decrementAndGet();
            }
        }).when(weatherProvider).getForecast(any(), any());

        RouteForecastService limited = serviceWith(
                routeProvider, weatherProvider, executor,
                new Semaphore(concurrencyLimit, true), 20);
        CompletableFuture<RouteForecastResult> resultFuture = CompletableFuture.supplyAsync(
                () -> limited.forecastRoute(START, DESTINATION, NOW), executor);

        try {
            assertTrue(firstWaveEntered.await(5, TimeUnit.SECONDS));
            assertEquals(concurrencyLimit, active.get());
        } finally {
            releaseProviders.countDown();
        }

        RouteForecastResult result = resultFuture.get(5, TimeUnit.SECONDS);
        assertEquals(6, result.pointForecasts().size());
        assertTrue(maximumActive.get() <= concurrencyLimit);
    }

    private RouteForecastService serviceWith(
            RouteProvider routeProvider,
            WeatherProvider weatherProvider,
            ExecutorService executor,
            Semaphore semaphore,
            int maxControlPoints) {
        return new RouteForecastService(
                routeProvider,
                weatherProvider,
                new RiskScoringEngine(),
                Clock.fixed(NOW, ZoneOffset.UTC),
                executor,
                semaphore,
                maxControlPoints);
    }

    private Route route(TrackPoint... points) {
        List<TrackPoint> controlPoints = List.of(points);
        return new Route(
                points[points.length - 1].distanceMeters(),
                points[points.length - 1].elapsedTimeSeconds(),
                controlPoints.stream().map(TrackPoint::geoPoint).toList(),
                controlPoints);
    }

    private TrackPoint track(GeoPoint point, double distance, double elapsedSeconds) {
        return new TrackPoint(point, distance, elapsedSeconds);
    }

    private WeatherSnapshot safeWeather(Instant time) {
        return weather(time, 10.0, 0.0);
    }

    private WeatherSnapshot weather(Instant time, Double temperature, Double precipitation) {
        return new WeatherSnapshot(temperature, precipitation, 0.0, 10.0, 20.0, 10_000.0, time);
    }
}
