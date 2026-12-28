package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

/**
 * Географічна точка в системі координат WGS 84.
 *
 * @param latitude широта в межах від -90 до 90 градусів
 * @param longitude довгота в межах від -180 до 180 градусів
 */
public record GeoPoint(double latitude, double longitude) {

    public GeoPoint {
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Широта має бути скінченним числом у межах [-90, 90]");
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Довгота має бути скінченним числом у межах [-180, 180]");
        }
    }
}
