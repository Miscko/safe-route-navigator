package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TrackPointTest {

    private static final GeoPoint LOCATION = new GeoPoint(50.0, 30.0);

    @Test
    void acceptsZeroAndPositiveAccumulatedValues() {
        assertDoesNotThrow(() -> new TrackPoint(LOCATION, 0.0, 0.0));
        assertDoesNotThrow(() -> new TrackPoint(LOCATION, 12_345.6, 789.1));
    }

    @Test
    void rejectsNullLocation() {
        assertThrows(IllegalArgumentException.class, () -> new TrackPoint(null, 0.0, 0.0));
    }

    @Test
    void rejectsNegativeOrNonFiniteDistance() {
        assertThrows(IllegalArgumentException.class, () -> new TrackPoint(LOCATION, -1.0, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> new TrackPoint(LOCATION, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> new TrackPoint(LOCATION, Double.POSITIVE_INFINITY, 0.0));
    }

    @Test
    void rejectsNegativeOrNonFiniteElapsedTime() {
        assertThrows(IllegalArgumentException.class, () -> new TrackPoint(LOCATION, 0.0, -1.0));
        assertThrows(IllegalArgumentException.class,
                () -> new TrackPoint(LOCATION, 0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> new TrackPoint(LOCATION, 0.0, Double.NEGATIVE_INFINITY));
    }
}
