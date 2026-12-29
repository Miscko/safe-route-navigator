package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

/** Незмінний кандидат місця, який користувач може вибрати для маршруту. */
public record PlaceSuggestion(
        String name,
        String displayName,
        GeoPoint geoPoint,
        String country,
        String countryCode,
        String region) {

    public PlaceSuggestion {
        if (name == null || name.isBlank() || displayName == null || displayName.isBlank()
                || geoPoint == null) {
            throw new IllegalArgumentException("Назва, відображувана назва та координати є обов'язковими");
        }
        name = name.trim();
        displayName = displayName.trim();
        country = normalizeOptional(country);
        countryCode = normalizeOptional(countryCode);
        region = normalizeOptional(region);
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
