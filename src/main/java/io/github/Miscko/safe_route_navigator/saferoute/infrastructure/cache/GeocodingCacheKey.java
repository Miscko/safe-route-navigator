package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.cache;

import java.util.Locale;

/** Ключ пошуку з нормалізованим текстом, кількістю результатів і мовою. */
public record GeocodingCacheKey(String query, int limit, String language) {

    public GeocodingCacheKey {
        if (query == null || language == null) {
            throw new IllegalArgumentException("Пошуковий текст і мова є обов'язковими");
        }
        query = query.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        language = language.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty() || language.isEmpty() || limit < 1) {
            throw new IllegalArgumentException("Некоректний ключ геокодування");
        }
    }
}
