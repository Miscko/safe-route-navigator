package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;

import java.util.List;
import java.util.Objects;

/** Безпечний знімок статистики кешу без ключів, адрес чи координат. */
public final class CacheStatistics {

    private final Cache<WeatherCacheKey, WeatherSnapshot> weatherCache;
    private final Cache<GeocodingCacheKey, List<PlaceSuggestion>> geocodingCache;

    public CacheStatistics(
            Cache<WeatherCacheKey, WeatherSnapshot> weatherCache,
            Cache<GeocodingCacheKey, List<PlaceSuggestion>> geocodingCache) {
        this.weatherCache = Objects.requireNonNull(weatherCache);
        this.geocodingCache = Objects.requireNonNull(geocodingCache);
    }

    public Snapshot snapshot() {
        return new Snapshot(stats(weatherCache), stats(geocodingCache));
    }

    private CacheCounts stats(Cache<?, ?> cache) {
        CacheStats stats = cache.stats();
        return new CacheCounts(stats.hitCount(), stats.missCount(), stats.evictionCount());
    }

    public record Snapshot(CacheCounts weather, CacheCounts geocoding) {
    }

    public record CacheCounts(long hitCount, long missCount, long evictionCount) {
    }
}
