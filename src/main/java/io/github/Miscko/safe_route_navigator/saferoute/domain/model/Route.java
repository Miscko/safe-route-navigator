package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.util.List;

/** Доменний автомобільний маршрут із повною геометрією та контрольними точками. */
public record Route(
        double distanceMeters,
        double durationSeconds,
        List<GeoPoint> geometryPoints,
        List<TrackPoint> controlPoints) {

    public Route {
        if (!Double.isFinite(distanceMeters) || distanceMeters < 0.0) {
            throw new IllegalArgumentException("Відстань маршруту має бути скінченною та невід'ємною");
        }
        if (!Double.isFinite(durationSeconds) || durationSeconds < 0.0) {
            throw new IllegalArgumentException("Тривалість маршруту має бути скінченною та невід'ємною");
        }
        if (geometryPoints == null || geometryPoints.size() < 2
                || geometryPoints.stream().anyMatch(point -> point == null)) {
            throw new IllegalArgumentException("Геометрія маршруту має містити щонайменше дві точки");
        }
        if (controlPoints == null || controlPoints.size() < 2
                || controlPoints.stream().anyMatch(point -> point == null)) {
            throw new IllegalArgumentException("Маршрут має містити початкову та кінцеву контрольні точки");
        }
        geometryPoints = List.copyOf(geometryPoints);
        controlPoints = List.copyOf(controlPoints);
        TrackPoint firstControl = controlPoints.getFirst();
        TrackPoint lastControl = controlPoints.getLast();
        if (!firstControl.geoPoint().equals(geometryPoints.getFirst())
                || !lastControl.geoPoint().equals(geometryPoints.getLast())
                || firstControl.distanceMeters() != 0.0
                || firstControl.elapsedTimeSeconds() != 0.0
                || lastControl.distanceMeters() != distanceMeters
                || lastControl.elapsedTimeSeconds() != durationSeconds) {
            throw new IllegalArgumentException(
                    "Контрольні точки мають відповідати початку та кінцю повної геометрії маршруту");
        }
        for (int i = 1; i < controlPoints.size(); i++) {
            TrackPoint previous = controlPoints.get(i - 1);
            TrackPoint current = controlPoints.get(i);
            if (current.distanceMeters() < previous.distanceMeters()
                    || current.elapsedTimeSeconds() < previous.elapsedTimeSeconds()) {
                throw new IllegalArgumentException(
                        "Накопичені метрики контрольних точок мають бути монотонними");
            }
        }
    }
}
