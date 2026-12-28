package io.github.Miscko.safe_route_navigator.saferoute.domain.service;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Ділить маршрут на точки так, щоб між сусідніми точками не було більш як
 * 25 км або 30 хвилин.
 */
public final class RouteSampler {

    private static final double MAX_DISTANCE_METERS = 25_000.0;
    private static final double MAX_TIME_SECONDS = 30 * 60.0;

    /**
     * Повертає контрольні точки маршруту, додаючи лінійно інтерпольовані точки
     * між вхідними точками за відстанню та часом.
     *
     * <p>Порожній маршрут повертається порожнім. Точні повтори точок
     * (однакові координати, відстань і час) згортаються. Накопичені відстань і
     * час мають бути монотонними.</p>
     *
     * @param route точки маршруту в порядку проходження
     * @return незмінний список контрольних точок з початковою та кінцевою точками
     * @throws IllegalArgumentException якщо маршрут або його послідовність некоректні
     */
    public List<TrackPoint> sample(List<TrackPoint> route) {
        if (route == null) {
            throw new IllegalArgumentException("Маршрут не може бути null");
        }
        if (route.isEmpty()) {
            return List.of();
        }

        List<TrackPoint> points = normalizeAndValidate(route);
        if (points.size() == 1) {
            return List.of(points.getFirst());
        }

        long resultSize = 1;
        for (int i = 1; i < points.size(); i++) {
            resultSize += subdivisionCount(points.get(i - 1), points.get(i));
            if (resultSize > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Маршрут потребує надто багато контрольних точок");
            }
        }

        List<TrackPoint> samples = new ArrayList<>((int) resultSize);
        samples.add(points.getFirst());

        for (int i = 1; i < points.size(); i++) {
            TrackPoint start = points.get(i - 1);
            TrackPoint end = points.get(i);
            int subdivisions = subdivisionCount(start, end);

            for (int part = 1; part < subdivisions; part++) {
                samples.add(interpolate(start, end, part / (double) subdivisions));
            }
            samples.add(end);
        }

        return List.copyOf(samples);
    }

    private List<TrackPoint> normalizeAndValidate(List<TrackPoint> route) {
        List<TrackPoint> points = new ArrayList<>(route.size());
        for (TrackPoint point : route) {
            if (point == null) {
                throw new IllegalArgumentException("Маршрут не може містити null-точки");
            }

            if (points.isEmpty()) {
                points.add(point);
                continue;
            }

            TrackPoint previous = points.getLast();
            if (point.distanceMeters() < previous.distanceMeters()
                    || point.elapsedTimeSeconds() < previous.elapsedTimeSeconds()) {
                throw new IllegalArgumentException("Накопичені відстань і час мають бути монотонними");
            }

            if (sameValues(previous, point)) {
                continue;
            }

            if (point.distanceMeters() == previous.distanceMeters()
                    && point.elapsedTimeSeconds() == previous.elapsedTimeSeconds()) {
                throw new IllegalArgumentException(
                        "Різні координати не можуть мати однакові накопичені відстань і час");
            }
            points.add(point);
        }
        return points;
    }

    private int subdivisionCount(TrackPoint start, TrackPoint end) {
        double distanceDelta = end.distanceMeters() - start.distanceMeters();
        double timeDelta = end.elapsedTimeSeconds() - start.elapsedTimeSeconds();
        double requiredParts = Math.max(
                Math.ceil(distanceDelta / MAX_DISTANCE_METERS),
                Math.ceil(timeDelta / MAX_TIME_SECONDS));

        if (!Double.isFinite(requiredParts) || requiredParts > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Маршрут потребує надто багато контрольних точок");
        }
        return Math.max(1, (int) requiredParts);
    }

    private TrackPoint interpolate(TrackPoint start, TrackPoint end, double fraction) {
        GeoPoint startPoint = start.geoPoint();
        GeoPoint endPoint = end.geoPoint();
        GeoPoint position = new GeoPoint(
                interpolate(startPoint.latitude(), endPoint.latitude(), fraction),
                interpolate(startPoint.longitude(), endPoint.longitude(), fraction));

        return new TrackPoint(
                position,
                interpolate(start.distanceMeters(), end.distanceMeters(), fraction),
                interpolate(start.elapsedTimeSeconds(), end.elapsedTimeSeconds(), fraction));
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
