package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.WeatherProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo.OpenMeteoWeatherMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CachedWeatherProviderTest {

    private static final Instant BASE_TIME = Instant.parse("2026-06-10T10:15:00Z");
    private static final GeoPoint LVIV = new GeoPoint(49.8397, 24.0297);
    private static final GeoPoint TERNOPIL = new GeoPoint(49.5535, 25.5948);

    @Test
    void cachesByExactPointAndRoundedForecastHour() {
        WeatherProvider delegate = mock(WeatherProvider.class);
        OpenMeteoWeatherMapper mapper = new OpenMeteoWeatherMapper();
        Cache<WeatherCacheKey, WeatherSnapshot> cache = cache(10, 100, new TestTicker());
        CachedWeatherProvider provider = new CachedWeatherProvider(delegate, cache, mapper, true);
        WeatherSnapshot firstHour = snapshot(Instant.parse("2026-06-10T11:00:00Z"));
        WeatherSnapshot nextHour = snapshot(Instant.parse("2026-06-10T12:00:00Z"));
        when(delegate.getForecast(LVIV, firstHour.forecastTime())).thenReturn(firstHour);
        when(delegate.getForecast(TERNOPIL, firstHour.forecastTime())).thenReturn(firstHour);
        when(delegate.getForecast(LVIV, nextHour.forecastTime())).thenReturn(nextHour);

        assertSame(firstHour, provider.getForecast(LVIV, BASE_TIME));
        assertSame(firstHour, provider.getForecast(LVIV, BASE_TIME.plusSeconds(30 * 60)));
        assertSame(firstHour, provider.getForecast(TERNOPIL, BASE_TIME));
        assertSame(nextHour, provider.getForecast(LVIV, BASE_TIME.plusSeconds(60 * 60)));

        verify(delegate, times(1)).getForecast(LVIV, firstHour.forecastTime());
        verify(delegate, times(1)).getForecast(TERNOPIL, firstHour.forecastTime());
        verify(delegate, times(1)).getForecast(LVIV, nextHour.forecastTime());
    }

    @Test
    void doesNotCacheIncompleteSnapshotsOrNullValues() {
        WeatherProvider delegate = mock(WeatherProvider.class);
        CachedWeatherProvider provider = provider(delegate, cache(10, 100, new TestTicker()));
        WeatherSnapshot incomplete = new WeatherSnapshot(2.0, null, 0.0, 5.0, 7.0, 1000.0,
                Instant.parse("2026-06-10T11:00:00Z"));
        when(delegate.getForecast(LVIV, incomplete.forecastTime())).thenReturn(incomplete);
        when(delegate.getForecast(TERNOPIL, incomplete.forecastTime())).thenReturn(null);

        assertSame(incomplete, provider.getForecast(LVIV, BASE_TIME));
        assertSame(incomplete, provider.getForecast(LVIV, BASE_TIME));
        assertEquals(null, provider.getForecast(TERNOPIL, BASE_TIME));
        assertEquals(null, provider.getForecast(TERNOPIL, BASE_TIME));

        verify(delegate, times(2)).getForecast(LVIV, incomplete.forecastTime());
        verify(delegate, times(2)).getForecast(TERNOPIL, incomplete.forecastTime());
    }

    @Test
    void doesNotCacheFailuresAndHonorsWriteExpiryAndMaximumSize() {
        WeatherProvider delegate = mock(WeatherProvider.class);
        TestTicker ticker = new TestTicker();
        Cache<WeatherCacheKey, WeatherSnapshot> cache = cache(1, 10, ticker);
        CachedWeatherProvider provider = provider(delegate, cache);
        Instant hour = Instant.parse("2026-06-10T11:00:00Z");
        WeatherSnapshot result = snapshot(hour);
        when(delegate.getForecast(LVIV, hour)).thenThrow(new IllegalStateException("failure"))
                .thenReturn(result);
        when(delegate.getForecast(TERNOPIL, hour)).thenReturn(result);

        assertThrows(IllegalStateException.class, () -> provider.getForecast(LVIV, BASE_TIME));
        assertSame(result, provider.getForecast(LVIV, BASE_TIME));
        assertSame(result, provider.getForecast(TERNOPIL, BASE_TIME));
        cache.cleanUp();
        assertEquals(1, cache.estimatedSize());
        assertEquals(1, cache.stats().evictionCount());

        ticker.advance(Duration.ofSeconds(11));
        assertSame(result, provider.getForecast(TERNOPIL, BASE_TIME));
        verify(delegate, times(2)).getForecast(TERNOPIL, hour);
    }

    @Test
    void coalescesConcurrentLoadsForTheSameKey() throws Exception {
        WeatherProvider delegate = mock(WeatherProvider.class);
        CountDownLatch loaderStarted = new CountDownLatch(1);
        CountDownLatch allowLoaderToFinish = new CountDownLatch(1);
        Instant hour = Instant.parse("2026-06-10T11:00:00Z");
        WeatherSnapshot result = snapshot(hour);
        when(delegate.getForecast(LVIV, hour)).thenAnswer(invocation -> {
            loaderStarted.countDown();
            if (!allowLoaderToFinish.await(2, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for test release");
            }
            return result;
        });

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CachedWeatherProvider provider = provider(delegate, cache(10, 100, new TestTicker()));
            Future<WeatherSnapshot> first = executor.submit(() -> provider.getForecast(LVIV, BASE_TIME));
            org.junit.jupiter.api.Assertions.assertTrue(loaderStarted.await(2, TimeUnit.SECONDS));
            Future<WeatherSnapshot> second = executor.submit(
                    () -> provider.getForecast(LVIV, BASE_TIME.plusSeconds(30 * 60)));
            allowLoaderToFinish.countDown();

            assertSame(result, first.get(2, TimeUnit.SECONDS));
            assertSame(result, second.get(2, TimeUnit.SECONDS));
            verify(delegate, times(1)).getForecast(LVIV, hour);
        } finally {
            allowLoaderToFinish.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void disabledCacheDelegatesWithoutLoadingCache() {
        WeatherProvider delegate = mock(WeatherProvider.class);
        Cache<WeatherCacheKey, WeatherSnapshot> cache = cache(10, 100, new TestTicker());
        CachedWeatherProvider provider =
                new CachedWeatherProvider(delegate, cache, new OpenMeteoWeatherMapper(), false);
        WeatherSnapshot result = snapshot(Instant.parse("2026-06-10T11:00:00Z"));
        when(delegate.getForecast(LVIV, BASE_TIME)).thenReturn(result);

        assertSame(result, provider.getForecast(LVIV, BASE_TIME));
        verify(delegate).getForecast(LVIV, BASE_TIME);
        verify(delegate, never()).getForecast(LVIV, result.forecastTime());
        assertEquals(0, cache.stats().missCount());
    }

    private CachedWeatherProvider provider(
            WeatherProvider delegate, Cache<WeatherCacheKey, WeatherSnapshot> cache) {
        return new CachedWeatherProvider(delegate, cache, new OpenMeteoWeatherMapper(), true);
    }

    private Cache<WeatherCacheKey, WeatherSnapshot> cache(
            long maximumSize, long ttlSeconds, TestTicker ticker) {
        return Caffeine.newBuilder()
                .maximumSize(maximumSize)
                .expireAfterWrite(Duration.ofSeconds(ttlSeconds))
                .ticker(ticker)
                .recordStats()
                .build();
    }

    private WeatherSnapshot snapshot(Instant hour) {
        return new WeatherSnapshot(12.0, 0.0, 0.0, 10.0, 15.0, 10000.0, hour);
    }

    private static final class TestTicker implements Ticker {
        private final AtomicLong nanos = new AtomicLong();

        @Override
        public long read() {
            return nanos.get();
        }

        void advance(Duration duration) {
            nanos.addAndGet(duration.toNanos());
        }
    }
}
