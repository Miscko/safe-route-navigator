package io.github.Miscko.safe_route_navigator.saferoute.application.service;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteForecastException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteLimitExceededException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteNotFoundException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.WeatherProviderException;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteProvider;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.WeatherProvider;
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
import io.github.Miscko.safe_route_navigator.saferoute.domain.service.RiskScoringEngine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Оркеструє отримання маршруту, погодних прогнозів та оцінок ризику.
 * Погодні запити виконуються на керованому executor із semaphore-обмеженням.
 */
public final class RouteForecastService {

    private static final long NANOS_PER_SECOND = TimeUnit.SECONDS.toNanos(1);

    private final RouteProvider routeProvider;
    private final WeatherProvider weatherProvider;
    private final RiskScoringEngine riskScoringEngine;
    private final Clock clock;
    private final ExecutorService weatherExecutor;
    private final Semaphore weatherRequestSemaphore;
    private final int maxControlPoints;

    public RouteForecastService(
            RouteProvider routeProvider,
            WeatherProvider weatherProvider,
            RiskScoringEngine riskScoringEngine,
            Clock clock,
            ExecutorService weatherExecutor,
            Semaphore weatherRequestSemaphore,
            int maxControlPoints) {
        if (routeProvider == null || weatherProvider == null || riskScoringEngine == null
                || clock == null || weatherExecutor == null || weatherRequestSemaphore == null) {
            throw new IllegalArgumentException("Усі залежності RouteForecastService є обов'язковими");
        }
        if (maxControlPoints < 2) {
            throw new IllegalArgumentException("Ліміт контрольних точок має бути щонайменше 2");
        }
        this.routeProvider = routeProvider;
        this.weatherProvider = weatherProvider;
        this.riskScoringEngine = riskScoringEngine;
        this.clock = clock;
        this.weatherExecutor = weatherExecutor;
        this.weatherRequestSemaphore = weatherRequestSemaphore;
        this.maxControlPoints = maxControlPoints;
    }

    /**
     * Створює повний прогноз маршруту.
     *
     * @throws IllegalArgumentException для відсутніх координат або минулого виїзду
     * @throws RouteForecastException якщо маршрут відсутній, завеликий чи час некоректний
     */
    public RouteForecastResult forecastRoute(
            GeoPoint start, GeoPoint destination, Instant departureTime) {
        validateRequest(start, destination, departureTime);

        Route route = routeProvider.getDrivingRoute(start, destination);
        if (route == null) {
            throw new RouteNotFoundException("Маршрут між заданими координатами не знайдено");
        }
        List<TrackPoint> controlPoints = route.controlPoints();
        if (controlPoints.size() > maxControlPoints) {
            throw new RouteLimitExceededException(
                    "Кількість контрольних точок перевищує дозволений ліміт " + maxControlPoints);
        }

        List<Instant> arrivalTimes = new ArrayList<>(controlPoints.size());
        for (TrackPoint point : controlPoints) {
            arrivalTimes.add(arrivalTime(departureTime, point.elapsedTimeSeconds()));
        }

        List<Future<RoutePointForecast>> futures = new ArrayList<>(controlPoints.size());
        for (int i = 0; i < controlPoints.size(); i++) {
            TrackPoint point = controlPoints.get(i);
            Instant arrivalTime = arrivalTimes.get(i);
            futures.add(weatherExecutor.submit(() -> forecastPoint(point, arrivalTime)));
        }

        List<RoutePointForecast> pointForecasts = awaitInOriginalOrder(futures);
        List<RouteRiskSegment> segments = buildSegments(pointForecasts);
        RiskLevel overallRisk = aggregateLevels(
                pointForecasts.stream().map(forecast -> forecast.riskAssessment().level()).toList());
        boolean weatherDataComplete = pointForecasts.stream().allMatch(this::hasCompleteWeatherData);

        return new RouteForecastResult(
                route,
                departureTime,
                arrivalTimes.getLast(),
                pointForecasts,
                segments,
                overallRisk,
                countRiskLevels(pointForecasts),
                weatherDataComplete);
    }

    private void validateRequest(GeoPoint start, GeoPoint destination, Instant departureTime) {
        if (start == null || destination == null || departureTime == null) {
            throw new IllegalArgumentException("Початок, призначення та час виїзду є обов'язковими");
        }
        if (departureTime.isBefore(clock.instant())) {
            throw new IllegalArgumentException("Час виїзду не може бути в минулому");
        }
    }

    private Instant arrivalTime(Instant departureTime, double elapsedSeconds) {
        try {
            BigDecimal elapsedNanos = BigDecimal.valueOf(elapsedSeconds)
                    .movePointRight(9)
                    .setScale(0, RoundingMode.HALF_UP);
            long seconds = elapsedNanos
                    .divideToIntegralValue(BigDecimal.valueOf(NANOS_PER_SECOND))
                    .longValueExact();
            long nanos = elapsedNanos
                    .remainder(BigDecimal.valueOf(NANOS_PER_SECOND))
                    .longValueExact();
            Duration elapsed = Duration.ofSeconds(seconds, nanos);
            return departureTime.plus(elapsed);
        } catch (ArithmeticException | java.time.DateTimeException exception) {
            throw new RouteForecastException(
                    "Неможливо обчислити час прибуття за тривалістю маршруту", exception);
        }
    }

    private RoutePointForecast forecastPoint(TrackPoint point, Instant arrivalTime) {
        boolean acquired = false;
        try {
            weatherRequestSemaphore.acquire();
            acquired = true;
            WeatherSnapshot weather = weatherProvider.getForecast(point.geoPoint(), arrivalTime);
            if (weather == null) {
                return unavailableForecast(point, arrivalTime);
            }
            return new RoutePointForecast(
                    point, arrivalTime, weather, riskScoringEngine.assess(weather));
        } catch (WeatherProviderException exception) {
            return unavailableForecast(point, arrivalTime);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RouteForecastException("Очікування дозволу на погодний запит перервано", exception);
        } finally {
            if (acquired) {
                weatherRequestSemaphore.release();
            }
        }
    }

    private RoutePointForecast unavailableForecast(TrackPoint point, Instant arrivalTime) {
        return new RoutePointForecast(
                point,
                arrivalTime,
                null,
                new RiskAssessment(RiskLevel.UNKNOWN, List.of(RiskReason.WEATHER_DATA_UNAVAILABLE)));
    }

    private List<RoutePointForecast> awaitInOriginalOrder(
            List<Future<RoutePointForecast>> futures) {
        List<RoutePointForecast> results = new ArrayList<>(futures.size());
        try {
            for (Future<RoutePointForecast> future : futures) {
                results.add(future.get());
            }
            return List.copyOf(results);
        } catch (InterruptedException exception) {
            cancelAll(futures);
            Thread.currentThread().interrupt();
            throw new RouteForecastException("Очікування погодного прогнозу перервано", exception);
        } catch (ExecutionException exception) {
            cancelAll(futures);
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new RouteForecastException("Неочікувана помилка погодного запиту", cause);
        } catch (CancellationException exception) {
            cancelAll(futures);
            throw new RouteForecastException("Погодний запит було скасовано", exception);
        }
    }

    private void cancelAll(List<Future<RoutePointForecast>> futures) {
        futures.forEach(future -> future.cancel(true));
    }

    private List<RouteRiskSegment> buildSegments(List<RoutePointForecast> pointForecasts) {
        List<RouteRiskSegment> segments = new ArrayList<>(pointForecasts.size() - 1);
        for (int i = 0; i < pointForecasts.size() - 1; i++) {
            RiskAssessment first = pointForecasts.get(i).riskAssessment();
            RiskAssessment second = pointForecasts.get(i + 1).riskAssessment();
            LinkedHashSet<RiskReason> reasons = new LinkedHashSet<>(first.reasons());
            reasons.addAll(second.reasons());
            segments.add(new RouteRiskSegment(
                    i,
                    i + 1,
                    aggregateLevels(List.of(first.level(), second.level())),
                    List.copyOf(reasons)));
        }
        return List.copyOf(segments);
    }

    private RiskLevel aggregateLevels(List<RiskLevel> levels) {
        if (levels.contains(RiskLevel.DANGER)) {
            return RiskLevel.DANGER;
        }
        if (levels.contains(RiskLevel.UNKNOWN)) {
            return RiskLevel.UNKNOWN;
        }
        if (levels.contains(RiskLevel.WARNING)) {
            return RiskLevel.WARNING;
        }
        return RiskLevel.SAFE;
    }

    private Map<RiskLevel, Integer> countRiskLevels(List<RoutePointForecast> pointForecasts) {
        EnumMap<RiskLevel, Integer> counts = new EnumMap<>(RiskLevel.class);
        for (RiskLevel level : RiskLevel.values()) {
            counts.put(level, 0);
        }
        for (RoutePointForecast forecast : pointForecasts) {
            RiskLevel level = forecast.riskAssessment().level();
            counts.put(level, counts.get(level) + 1);
        }
        return counts;
    }

    private boolean hasCompleteWeatherData(RoutePointForecast forecast) {
        WeatherSnapshot weather = forecast.weather();
        return weather != null
                && weather.temperatureCelsius() != null
                && weather.precipitationMmPerHour() != null
                && weather.snowfallCmPerHour() != null
                && weather.windSpeedKmh() != null
                && weather.windGustKmh() != null
                && weather.visibilityMeters() != null
                && forecast.riskAssessment().level() != RiskLevel.UNKNOWN;
    }
}
