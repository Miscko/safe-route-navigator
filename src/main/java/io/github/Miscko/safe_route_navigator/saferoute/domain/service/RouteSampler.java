package io.github.Miscko.safe_route_navigator.saferoute.domain.service;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Вибирає контрольні точки на основі накопичених відстані та часу.
 *
 * <p>Проміжні вершини геометрії використовуються для інтерполяції, але не
 * копіюються до результату, якщо межа відстані чи часу ще не досягнута.</p>
 */
public final class RouteSampler {

    private static final double MAX_DISTANCE_METERS = 25_000.0;
    private static final double MAX_TIME_SECONDS = 30 * 60.0;

    /**
     * Повертає початок, кінець та інтерпольовані точки, де досягається межа
     * 25 км або 30 хвилин. Межа, яка досягається першою, визначає наступну
     * контрольну точку.
     *
     * @param route геометричні точки маршруту з монотонними накопиченими метриками
     * @return незмінний список контрольних точок
     * @throws IllegalArgumentException якщо маршрут або його метрики некоректні
     */
    public List<TrackPoint> sample(List<TrackPoint> route) {
        List<TrackPoint> points = validate(route);
        if (points.isEmpty()) {
            return List.of();
        }
        if (points.size() == 1) {
            return List.of(points.getFirst());
        }

        ensureSampleCountIsRepresentable(points);

        List<TrackPoint> samples = new ArrayList<>();
        TrackPoint lastSample = points.getFirst();
        samples.add(lastSample);

        for (int i = 1; i < points.size(); i++) {
            TrackPoint start = points.get(i - 1);
            TrackPoint end = points.get(i);
            double distanceDelta = end.distanceMeters() - start.distanceMeters();
            double timeDelta = end.elapsedTimeSeconds() - start.elapsedTimeSeconds();
            double cursor = 0.0;

            while (true) {
                double distanceFraction = distanceDelta == 0.0
                        ? Double.POSITIVE_INFINITY
                        : (lastSample.distanceMeters() + MAX_DISTANCE_METERS
                        - start.distanceMeters()) / distanceDelta;
                double timeFraction = timeDelta == 0.0
                        ? Double.POSITIVE_INFINITY
                        : (lastSample.elapsedTimeSeconds() + MAX_TIME_SECONDS
                        - start.elapsedTimeSeconds()) / timeDelta;
                double fraction = Math.min(distanceFraction, timeFraction);

                if (!Double.isFinite(fraction)
                        || fraction > 1.0
                        || fraction <= cursor) {
                    break;
                }

                fraction = Math.min(1.0, fraction);
                TrackPoint sample = interpolate(start, end, fraction);
                if (fraction == distanceFraction) {
                    sample = withDistance(sample,
                            lastSample.distanceMeters() + MAX_DISTANCE_METERS);
                } else if (fraction == timeFraction) {
                    sample = withElapsedTime(sample,
                            lastSample.elapsedTimeSeconds() + MAX_TIME_SECONDS);
                }

                if (!sameValues(lastSample, sample)) {
                    samples.add(sample);
                    lastSample = sample;
                }
                cursor = fraction;
                if (cursor >= 1.0) {
                    break;
                }
            }
        }

        TrackPoint end = points.getLast();
        if (!sameValues(samples.getLast(), end)) {
            samples.add(end);
        }
        return List.copyOf(samples);
    }

    private List<TrackPoint> validate(List<TrackPoint> route) {
        if (route == null) {
            throw new IllegalArgumentException("Маршрут не може бути null");
        }

        List<TrackPoint> points = new ArrayList<>(route.size());
        for (TrackPoint point : route) {
            if (point == null) {
                throw new IllegalArgumentException("Маршрут не може містити null-точки");
            }
            if (!points.isEmpty()) {
                TrackPoint previous = points.getLast();
                if (point.distanceMeters() < previous.distanceMeters()
                        || point.elapsedTimeSeconds() < previous.elapsedTimeSeconds()) {
                    throw new IllegalArgumentException(
                            "Накопичені відстань і час мають бути монотонними");
                }
            }
            points.add(point);
        }
        return points;
    }

    private void ensureSampleCountIsRepresentable(List<TrackPoint> points) {
        TrackPoint start = points.getFirst();
        TrackPoint end = points.getLast();
        double distanceIntervals = Math.ceil(
                (end.distanceMeters() - start.distanceMeters()) / MAX_DISTANCE_METERS);
        double timeIntervals = Math.ceil(
                (end.elapsedTimeSeconds() - start.elapsedTimeSeconds()) / MAX_TIME_SECONDS);
        if (Math.max(distanceIntervals, timeIntervals) > Integer.MAX_VALUE - 1.0) {
            throw new IllegalArgumentException("Маршрут потребує надто багато контрольних точок");
        }
    }

    private TrackPoint interpolate(TrackPoint start, TrackPoint end, double fraction) {
        if (fraction >= 1.0) {
            return end;
        }
        GeoPoint startPoint = start.geoPoint();
        GeoPoint endPoint = end.geoPoint();
        return new TrackPoint(
                new GeoPoint(
                        interpolate(startPoint.latitude(), endPoint.latitude(), fraction),
                        interpolate(startPoint.longitude(), endPoint.longitude(), fraction)),
                interpolate(start.distanceMeters(), end.distanceMeters(), fraction),
                interpolate(start.elapsedTimeSeconds(), end.elapsedTimeSeconds(), fraction));
    }

    private TrackPoint withDistance(TrackPoint point, double distance) {
        return new TrackPoint(point.geoPoint(), distance, point.elapsedTimeSeconds());
    }

    private TrackPoint withElapsedTime(TrackPoint point, double elapsedTime) {
        return new TrackPoint(point.geoPoint(), point.distanceMeters(), elapsedTime);
    }

    private double interpolate(double start, double end, double fraction) {
        return start + (end - start) * fraction;
    }

    private boolean sameValues(TrackPoint first, TrackPoint second) {
        return first.geoPoint().equals(second.geoPoint())
                && first.distanceMeters() == second.distanceMeters()
                && first.elapsedTimeSeconds() == second.elapsedTimeSeconds();
    }
}
