package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CacheStatisticsTest {

    @Test
    void reportsOnlyHitMissAndEvictionCounts() {
        Cache<WeatherCacheKey, WeatherSnapshot> weather = Caffeine.newBuilder()
                .maximumSize(1).recordStats().build();
        Cache<GeocodingCacheKey, List<PlaceSuggestion>> geocoding = Caffeine.newBuilder()
                .maximumSize(1).recordStats().build();
        WeatherCacheKey firstWeatherKey = new WeatherCacheKey(
                new GeoPoint(49.0, 24.0), Instant.parse("2026-06-10T11:00:00Z"));
        WeatherSnapshot snapshot = new WeatherSnapshot(
                10.0, 0.0, 0.0, 5.0, 8.0, 1000.0, firstWeatherKey.forecastHour());
        GeocodingCacheKey firstGeocodingKey = new GeocodingCacheKey("Львів", 5, "uk");
        PlaceSuggestion place = new PlaceSuggestion(
                "Львів", "Львів, Україна", new GeoPoint(49.0, 24.0), "Україна", "UA", null);

        weather.getIfPresent(firstWeatherKey);
        weather.put(firstWeatherKey, snapshot);
        weather.getIfPresent(firstWeatherKey);
        weather.put(new WeatherCacheKey(new GeoPoint(50.0, 25.0), firstWeatherKey.forecastHour()), snapshot);

        geocoding.getIfPresent(firstGeocodingKey);
        geocoding.put(firstGeocodingKey, List.of(place));
        geocoding.getIfPresent(firstGeocodingKey);
        geocoding.put(new GeocodingCacheKey("Тернопіль", 5, "uk"), List.of(place));

        weather.cleanUp();
        geocoding.cleanUp();
        CacheStatistics.Snapshot stats = new CacheStatistics(weather, geocoding).snapshot();

        assertEquals(new CacheStatistics.CacheCounts(1, 1, 1), stats.weather());
        assertEquals(new CacheStatistics.CacheCounts(1, 1, 1), stats.geocoding());
    }
}
