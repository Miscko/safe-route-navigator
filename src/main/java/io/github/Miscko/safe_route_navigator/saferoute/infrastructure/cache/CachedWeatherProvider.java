package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.WeatherProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo.OpenMeteoWeatherMapper;

import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;

/** WeatherProvider-декоратор із кешуванням лише повних погодних знімків. */
public final class CachedWeatherProvider implements WeatherProvider {

    private final WeatherProvider delegate;
    private final Cache<WeatherCacheKey, WeatherSnapshot> cache;
    private final OpenMeteoWeatherMapper mapper;
    private final boolean enabled;
    private final ConcurrentHashMap<WeatherCacheKey, CompletableFuture<WeatherSnapshot>> inFlight =
            new ConcurrentHashMap<>();

    public CachedWeatherProvider(
            WeatherProvider delegate,
            Cache<WeatherCacheKey, WeatherSnapshot> cache,
            OpenMeteoWeatherMapper mapper,
            boolean enabled) {
        this.delegate = Objects.requireNonNull(delegate, "WeatherProvider є обов'язковим");
        this.cache = Objects.requireNonNull(cache, "Weather cache є обов'язковим");
        this.mapper = Objects.requireNonNull(mapper, "Weather mapper є обов'язковим");
        this.enabled = enabled;
    }

    @Override
    public WeatherSnapshot getForecast(GeoPoint point, Instant arrivalTime) {
        if (point == null || arrivalTime == null) {
            throw new IllegalArgumentException("Точка та час прибуття є обов'язковими");
        }
        if (!enabled) {
            return delegate.getForecast(point, arrivalTime);
        }

        Instant forecastHour = mapper.roundUpToHour(arrivalTime);
        WeatherCacheKey key = new WeatherCacheKey(point, forecastHour);
        WeatherSnapshot cached = cache.getIfPresent(key);
        if (cached != null) {
            return cached;
        }

        CompletableFuture<WeatherSnapshot> loading = new CompletableFuture<>();
        CompletableFuture<WeatherSnapshot> existing = inFlight.putIfAbsent(key, loading);
        if (existing != null) {
            return await(existing);
        }

        try {
            cached = cache.getIfPresent(key);
            if (cached != null) {
                loading.complete(cached);
                return cached;
            }

            WeatherSnapshot snapshot = delegate.getForecast(point, forecastHour);
            if (isComplete(snapshot)) {
                cache.put(key, snapshot);
            }
            loading.complete(snapshot);
            return snapshot;
        } catch (RuntimeException | Error failure) {
            loading.completeExceptionally(failure);
            throw failure;
        } finally {
            inFlight.remove(key, loading);
        }
    }

    private boolean isComplete(WeatherSnapshot snapshot) {
        return snapshot != null
                && snapshot.temperatureCelsius() != null
                && snapshot.precipitationMmPerHour() != null
                && snapshot.snowfallCmPerHour() != null
                && snapshot.windSpeedKmh() != null
                && snapshot.windGustKmh() != null
                && snapshot.visibilityMeters() != null;
    }

    private WeatherSnapshot await(CompletableFuture<WeatherSnapshot> loading) {
        try {
            return loading.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Перервано очікування погодного прогнозу", exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Не вдалося отримати погодний прогноз", cause);
        }
    }
}
