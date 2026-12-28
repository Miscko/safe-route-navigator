package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GeoPointTest {

    @Test
    void acceptsCoordinateBoundaries() {
        assertDoesNotThrow(() -> new GeoPoint(-90.0, -180.0));
        assertDoesNotThrow(() -> new GeoPoint(90.0, 180.0));
    }

    @Test
    void rejectsLatitudeOutsideRangeOrNonFinite() {
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(-90.1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(90.1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(Double.POSITIVE_INFINITY, 0.0));
    }

    @Test
    void rejectsLongitudeOutsideRangeOrNonFinite() {
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0.0, -180.1));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0.0, 180.1));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0.0, Double.NEGATIVE_INFINITY));
    }
}
