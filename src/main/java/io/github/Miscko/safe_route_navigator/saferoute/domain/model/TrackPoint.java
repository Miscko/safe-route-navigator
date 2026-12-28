package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

/**
 * Точка маршруту з накопиченими відстанню та часом від його початку.
 *
 * @param geoPoint географічне положення
 * @param distanceMeters накопичена відстань у метрах
 * @param elapsedTimeSeconds накопичений час у секундах
 */
public record TrackPoint(GeoPoint geoPoint, double distanceMeters, double elapsedTimeSeconds) {

    public TrackPoint {
        if (geoPoint == null) {
            throw new IllegalArgumentException("Географічна точка не може бути null");
        }
        if (!Double.isFinite(distanceMeters) || distanceMeters < 0.0) {
            throw new IllegalArgumentException("Накопичена відстань має бути скінченною та невід'ємною");
        }
        if (!Double.isFinite(elapsedTimeSeconds) || elapsedTimeSeconds < 0.0) {
            throw new IllegalArgumentException("Накопичений час має бути скінченним та невід'ємним");
        }
    }
}
