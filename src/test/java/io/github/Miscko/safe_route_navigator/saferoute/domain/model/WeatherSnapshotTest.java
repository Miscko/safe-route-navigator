package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WeatherSnapshotTest {

    private static final Instant FORECAST_TIME = Instant.parse("2026-12-28T12:00:00Z");

    @Test
    void acceptsValidValuesAndMissingMeasurements() {
        assertDoesNotThrow(() -> new WeatherSnapshot(
                -10.0, 0.0, 0.0, 0.0, 0.0, 0.0, FORECAST_TIME));
        assertDoesNotThrow(() -> new WeatherSnapshot(
                null, null, null, null, null, null, FORECAST_TIME));
    }

    @Test
    void rejectsNonFiniteTemperature() {
        assertThrows(IllegalArgumentException.class, () -> snapshot(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new WeatherSnapshot(Double.POSITIVE_INFINITY, 0.0, 0.0, 0.0, 0.0, 1000.0,
                        FORECAST_TIME));
    }

    @Test
    void rejectsNegativeOrNonFiniteWeatherMeasurements() {
        assertThrows(IllegalArgumentException.class, () -> snapshot(10, -0.1));
        assertThrows(IllegalArgumentException.class, () -> snapshot(10, Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> new WeatherSnapshot(10.0, 0.0, -0.1, 0.0, 0.0, 1000.0, FORECAST_TIME));
        assertThrows(IllegalArgumentException.class,
                () -> new WeatherSnapshot(10.0, 0.0, 0.0, Double.POSITIVE_INFINITY, 0.0,
                        1000.0, FORECAST_TIME));
        assertThrows(IllegalArgumentException.class,
                () -> new WeatherSnapshot(10.0, 0.0, 0.0, 0.0, -1.0, 1000.0, FORECAST_TIME));
        assertThrows(IllegalArgumentException.class,
                () -> new WeatherSnapshot(10.0, 0.0, 0.0, 0.0, 0.0, -1.0, FORECAST_TIME));
    }

    @Test
    void requiresForecastTime() {
        assertThrows(IllegalArgumentException.class,
                () -> new WeatherSnapshot(10.0, 0.0, 0.0, 0.0, 0.0, 1000.0, null));
    }

    private WeatherSnapshot snapshot(double temperature, double precipitation) {
        return new WeatherSnapshot(temperature, precipitation, 0.0, 0.0, 0.0, 1000.0,
                FORECAST_TIME);
    }
}
