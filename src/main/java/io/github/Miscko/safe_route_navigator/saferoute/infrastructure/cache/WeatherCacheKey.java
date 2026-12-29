package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;

import java.time.Instant;

/** Точний ключ погодного кешу для географічної точки та погодинного прогнозу. */
public record WeatherCacheKey(GeoPoint geoPoint, Instant forecastHour) {

    public WeatherCacheKey {
        if (geoPoint == null || forecastHour == null) {
            throw new IllegalArgumentException("Точка та година прогнозу є обов'язковими");
        }
    }
}
