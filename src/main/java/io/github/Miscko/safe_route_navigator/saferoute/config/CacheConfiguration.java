package io.github.Miscko.safe_route_navigator.saferoute.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache.CacheStatistics;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache.CachedGeocodingProvider;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache.CachedWeatherProvider;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache.GeocodingCacheKey;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache.WeatherCacheKey;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon.PhotonGeocodingProvider;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo.OpenMeteoWeatherMapper;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo.OpenMeteoWeatherProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Duration;
import java.util.List;

/** Створює локальні кеші та декоратори поверх наявних HTTP-адаптерів. */
@Configuration
public class CacheConfiguration {

    @Bean("weatherForecastCache")
    Cache<WeatherCacheKey, WeatherSnapshot> weatherForecastCache(
            @Value("${route.cache.weather.ttl:10m}") Duration ttl,
            @Value("${route.cache.weather.maximum-size:10000}") long maximumSize) {
        validate(ttl, maximumSize);
        return Caffeine.newBuilder()
                .expireAfterWrite(ttl)
                .maximumSize(maximumSize)
                .recordStats()
                .build();
    }

    @Bean("geocodingSearchCache")
    Cache<GeocodingCacheKey, List<PlaceSuggestion>> geocodingSearchCache(
            @Value("${route.cache.geocoding.ttl:24h}") Duration ttl,
            @Value("${route.cache.geocoding.maximum-size:5000}") long maximumSize) {
        validate(ttl, maximumSize);
        return Caffeine.newBuilder()
                .expireAfterWrite(ttl)
                .maximumSize(maximumSize)
                .recordStats()
                .build();
    }

    @Bean
    @Primary
    CachedWeatherProvider cachedWeatherProvider(
            OpenMeteoWeatherProvider delegate,
            @Qualifier("weatherForecastCache") Cache<WeatherCacheKey, WeatherSnapshot> cache,
            OpenMeteoWeatherMapper mapper,
            @Value("${route.cache.enabled:true}") boolean enabled) {
        return new CachedWeatherProvider(delegate, cache, mapper, enabled);
    }

    @Bean
    @Primary
    CachedGeocodingProvider cachedGeocodingProvider(
            PhotonGeocodingProvider delegate,
            @Qualifier("geocodingSearchCache") Cache<GeocodingCacheKey, List<PlaceSuggestion>> cache,
            @Value("${route.cache.enabled:true}") boolean enabled) {
        return new CachedGeocodingProvider(delegate, cache, enabled);
    }

    @Bean
    CacheStatistics cacheStatistics(
            @Qualifier("weatherForecastCache") Cache<WeatherCacheKey, WeatherSnapshot> weatherCache,
            @Qualifier("geocodingSearchCache") Cache<GeocodingCacheKey, List<PlaceSuggestion>> geocodingCache) {
        return new CacheStatistics(weatherCache, geocodingCache);
    }

    private void validate(Duration ttl, long maximumSize) {
        if (ttl == null || ttl.isZero() || ttl.isNegative() || maximumSize < 1) {
            throw new IllegalArgumentException("TTL і максимальний розмір кешу мають бути додатними");
        }
    }
}
