package io.github.Miscko.safe_route_navigator.saferoute.domain.service;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteSamplerTest {

    private final RouteSampler sampler = new RouteSampler();

    @Test
    void returnsEmptyRouteForEmptyInput() {
        assertEquals(List.of(), sampler.sample(List.of()));
    }

    @Test
    void keepsSinglePointAndDoesNotMutateResult() {
        TrackPoint point = trackPoint(50.0, 30.0, 0.0, 0.0);

        List<TrackPoint> result = sampler.sample(List.of(point));

        assertEquals(List.of(point), result);
        assertThrows(UnsupportedOperationException.class, () -> result.add(point));
    }

    @Test
    void samplesByDistanceAndInterpolatesAllValues() {
        TrackPoint start = trackPoint(0.0, 0.0, 0.0, 0.0);
        TrackPoint end = trackPoint(10.0, 20.0, 60_000.0, 1_200.0);

        List<TrackPoint> result = sampler.sample(List.of(start, end));

        assertEquals(4, result.size());
        assertEquals(start, result.getFirst());
        assertEquals(end, result.getLast());
        assertEquals(25_000.0, result.get(1).distanceMeters());
        assertEquals(500.0, result.get(1).elapsedTimeSeconds());
        assertEveryIntervalWithinLimits(result);
    }

    @Test
    void samplesByTimeWhenTimeLimitIsReachedFirst() {
        List<TrackPoint> result = sampler.sample(List.of(
                trackPoint(10.0, 20.0, 1_000.0, 0.0),
                trackPoint(10.4, 20.4, 2_000.0, 3_600.0)));

        assertEquals(3, result.size());
        assertEquals(new GeoPoint(10.2, 20.2), result.get(1).geoPoint());
        assertEquals(1_500.0, result.get(1).distanceMeters());
        assertEquals(1_800.0, result.get(1).elapsedTimeSeconds());
        assertEveryIntervalWithinLimits(result);
    }

    @Test
    void samplesDenseGeometryWithoutReturningEveryVertex() {
        List<TrackPoint> geometry = new ArrayList<>(10_001);
        for (int i = 0; i <= 10_000; i++) {
            geometry.add(trackPoint(i * 0.00005, 0.0, i * 30.0, i * 20.0));
        }

        List<TrackPoint> controls = sampler.sample(geometry);

        assertEquals(geometry.getFirst(), controls.getFirst());
        assertEquals(geometry.getLast(), controls.getLast());
        assertTrue(controls.size() < geometry.size() / 10);
        assertEveryIntervalWithinLimits(controls);
    }

    @Test
    void samplesSlowSegmentsByTimeBeforeDistance() {
        List<TrackPoint> controls = sampler.sample(List.of(
                trackPoint(0.0, 0.0, 0.0, 0.0),
                trackPoint(1.0, 2.0, 10_000.0, 4_000.0)));

        assertEquals(4, controls.size());
        assertEquals(4_500.0, controls.get(1).distanceMeters());
        assertEquals(1_800.0, controls.get(1).elapsedTimeSeconds());
        assertEquals(9_000.0, controls.get(2).distanceMeters());
        assertEquals(3_600.0, controls.get(2).elapsedTimeSeconds());
        assertEveryIntervalWithinLimits(controls);
    }

    @Test
    void doesNotAddPointsWhenBothIntervalsAreExactlyAtTheirLimits() {
        TrackPoint start = trackPoint(10.0, 20.0, 0.0, 0.0);
        TrackPoint end = trackPoint(10.1, 20.1, 25_000.0, 1_800.0);

        assertEquals(List.of(start, end), sampler.sample(List.of(start, end)));
    }

    @Test
    void doesNotAddIntermediateVerticesBeforeEitherLimitIsReached() {
        TrackPoint start = trackPoint(0.0, 0.0, 0.0, 0.0);
        TrackPoint bend = trackPoint(1.0, 1.0, 10_000.0, 600.0);
        TrackPoint end = trackPoint(2.0, 0.0, 20_000.0, 1_200.0);

        List<TrackPoint> result = sampler.sample(List.of(start, bend, end));

        assertEquals(List.of(start, end), result);
    }

    @Test
    void removesExactRepeatedPointsWithoutDuplicatingEndpoints() {
        TrackPoint start = trackPoint(1.0, 2.0, 0.0, 0.0);
        TrackPoint end = trackPoint(1.0, 2.0, 0.0, 0.0);

        assertEquals(List.of(start), sampler.sample(List.of(start, end)));
    }

    @Test
    void allowsSameCoordinatesWhenDistanceOrTimeProgresses() {
        TrackPoint start = trackPoint(1.0, 2.0, 0.0, 0.0);
        TrackPoint end = trackPoint(1.0, 2.0, 1_000.0, 600.0);

        assertEquals(List.of(start, end), sampler.sample(List.of(start, end)));
    }

    @Test
    void rejectsNullRouteOrNullTrackPoints() {
        assertThrows(IllegalArgumentException.class, () -> sampler.sample(null));
        assertThrows(IllegalArgumentException.class,
                () -> sampler.sample(java.util.Arrays.asList((TrackPoint) null)));
    }

    @Test
    void rejectsDecreasingAccumulatedDistanceOrTime() {
        TrackPoint start = trackPoint(0.0, 0.0, 1_000.0, 1_000.0);

        assertThrows(IllegalArgumentException.class, () -> sampler.sample(List.of(
                start, trackPoint(1.0, 1.0, 999.0, 1_001.0))));
        assertThrows(IllegalArgumentException.class, () -> sampler.sample(List.of(
                start, trackPoint(1.0, 1.0, 1_001.0, 999.0))));
    }

    @Test
    void acceptsGeometryMovementWithoutAccumulatedMetricProgress() {
        TrackPoint start = trackPoint(0.0, 0.0, 0.0, 0.0);
        TrackPoint end = trackPoint(1.0, 1.0, 0.0, 0.0);

        assertEquals(List.of(start, end), sampler.sample(List.of(start, end)));
    }

    private TrackPoint trackPoint(double latitude, double longitude,
                                  double distanceMeters, double elapsedTimeSeconds) {
        return new TrackPoint(new GeoPoint(latitude, longitude), distanceMeters, elapsedTimeSeconds);
    }

    private void assertEveryIntervalWithinLimits(List<TrackPoint> points) {
        for (int i = 1; i < points.size(); i++) {
            TrackPoint previous = points.get(i - 1);
            TrackPoint current = points.get(i);
            assertTrue(current.distanceMeters() - previous.distanceMeters() <= 25_000.0);
            assertTrue(current.elapsedTimeSeconds() - previous.elapsedTimeSeconds() <= 1_800.0);
        }
    }
}
