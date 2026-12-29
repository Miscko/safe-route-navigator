package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.GeocodingProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CachedGeocodingProviderTest {

    private static final PlaceSuggestion LVIV =
            new PlaceSuggestion("Львів", "Львів, Україна",
                    new GeoPoint(49.8397, 24.0297), "Україна", "UA", "Львівська область");

    @Test
    void cachesNormalizedQueriesAndKeepsLimitAndLanguageInKey() {
        GeocodingProvider delegate = mock(GeocodingProvider.class);
        CachedGeocodingProvider provider = provider(delegate, cache(20, 60, new TestTicker()));
        when(delegate.search("Львів центр", 5, "uk")).thenReturn(List.of(LVIV));
        when(delegate.search("Львів центр", 3, "uk")).thenReturn(List.of(LVIV, LVIV));
        when(delegate.search("Львів центр", 5, "en")).thenReturn(List.of(LVIV, LVIV, LVIV));

        assertEquals(List.of(LVIV), provider.search("  Львів   центр ", 5, "UK"));
        assertEquals(List.of(LVIV), provider.search("львів центр", 5, "uk"));
        assertEquals(2, provider.search("Львів центр", 3, "uk").size());
        assertEquals(3, provider.search("Львів центр", 5, "en").size());

        verify(delegate, times(1)).search("Львів центр", 5, "uk");
        verify(delegate, times(1)).search("Львів центр", 3, "uk");
        verify(delegate, times(1)).search("Львів центр", 5, "en");
    }

    @Test
    void doesNotCacheEmptyResultsOrExceptionsAndReturnsImmutableLists() {
        GeocodingProvider delegate = mock(GeocodingProvider.class);
        CachedGeocodingProvider provider = provider(delegate, cache(20, 60, new TestTicker()));
        when(delegate.search("Львів", 5, "uk")).thenReturn(List.of(), List.of(LVIV));
        when(delegate.search("Тернопіль", 5, "uk"))
                .thenThrow(new IllegalStateException("temporary"))
                .thenReturn(List.of(LVIV));

        assertTrue(provider.search("Львів", 5, "uk").isEmpty());
        List<PlaceSuggestion> result = provider.search("Львів", 5, "uk");
        assertThrows(UnsupportedOperationException.class, () -> result.add(LVIV));
        assertThrows(IllegalStateException.class, () -> provider.search("Тернопіль", 5, "uk"));
        assertEquals(List.of(LVIV), provider.search("Тернопіль", 5, "uk"));

        verify(delegate, times(2)).search("Львів", 5, "uk");
        verify(delegate, times(2)).search("Тернопіль", 5, "uk");
    }

    @Test
    void expiresAfterWriteAndEvictsWhenMaximumSizeIsExceeded() {
        GeocodingProvider delegate = mock(GeocodingProvider.class);
        TestTicker ticker = new TestTicker();
        Cache<GeocodingCacheKey, List<PlaceSuggestion>> cache = cache(1, 10, ticker);
        CachedGeocodingProvider provider = provider(delegate, cache);
        when(delegate.search("Львів", 5, "uk")).thenReturn(List.of(LVIV));
        when(delegate.search("Тернопіль", 5, "uk")).thenReturn(List.of(LVIV));

        provider.search("Львів", 5, "uk");
        provider.search("Тернопіль", 5, "uk");
        cache.cleanUp();
        assertEquals(1, cache.estimatedSize());
        assertEquals(1, cache.stats().evictionCount());

        ticker.advance(Duration.ofSeconds(11));
        provider.search("Тернопіль", 5, "uk");
        verify(delegate, times(2)).search("Тернопіль", 5, "uk");
    }

    @Test
    void coalescesConcurrentLoadsForTheSameNormalizedKey() throws Exception {
        GeocodingProvider delegate = mock(GeocodingProvider.class);
        CountDownLatch loaderStarted = new CountDownLatch(1);
        CountDownLatch allowLoaderToFinish = new CountDownLatch(1);
        when(delegate.search("Львів", 5, "uk")).thenAnswer(invocation -> {
            loaderStarted.countDown();
            if (!allowLoaderToFinish.await(2, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for test release");
            }
            return List.of(LVIV);
        });

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CachedGeocodingProvider provider = provider(delegate, cache(20, 60, new TestTicker()));
            Future<List<PlaceSuggestion>> first =
                    executor.submit(() -> provider.search(" Львів ", 5, "uk"));
            assertTrue(loaderStarted.await(2, TimeUnit.SECONDS));
            Future<List<PlaceSuggestion>> second =
                    executor.submit(() -> provider.search("Львів", 5, "UK"));
            allowLoaderToFinish.countDown();

            assertEquals(List.of(LVIV), first.get(2, TimeUnit.SECONDS));
            assertEquals(List.of(LVIV), second.get(2, TimeUnit.SECONDS));
            verify(delegate, times(1)).search("Львів", 5, "uk");
        } finally {
            allowLoaderToFinish.countDown();
            executor.shutdownNow();
        }
    }

    private CachedGeocodingProvider provider(
            GeocodingProvider delegate, Cache<GeocodingCacheKey, List<PlaceSuggestion>> cache) {
        return new CachedGeocodingProvider(delegate, cache, true);
    }

    private Cache<GeocodingCacheKey, List<PlaceSuggestion>> cache(
            long maximumSize, long ttlSeconds, TestTicker ticker) {
        return Caffeine.newBuilder()
                .maximumSize(maximumSize)
                .expireAfterWrite(Duration.ofSeconds(ttlSeconds))
                .ticker(ticker)
                .recordStats()
                .build();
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
