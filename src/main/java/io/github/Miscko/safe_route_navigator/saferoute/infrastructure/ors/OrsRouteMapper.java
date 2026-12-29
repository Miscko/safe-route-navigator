package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.service.RouteSampler;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteNotFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * Перетворює Directions GeoJSON DTO на доменний маршрут.
 *
 * <p>Час та відстань контрольних точок обчислюються в межах кожного кроку:
 * значення кроку розподіляються пропорційно геометричній відстані між його
 * індексами way_points. Невеликі похибки округлення узгоджуються зі зведеними
 * сумами; відсутність чи значна неузгодженість детальних даних є помилкою.</p>
 */
public final class OrsRouteMapper {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final double DISTANCE_ROUNDING_TOLERANCE_METERS = 1.0;
    private static final double DURATION_ROUNDING_TOLERANCE_SECONDS = 1.0;
    private static final double RELATIVE_ROUNDING_TOLERANCE = 1e-5;

    private final RouteSampler routeSampler;

    public OrsRouteMapper(RouteSampler routeSampler) {
        if (routeSampler == null) {
            throw new IllegalArgumentException("RouteSampler є обов'язковим");
        }
        this.routeSampler = routeSampler;
    }

    Route toDomain(OrsDirectionsResponse response) {
        if (response == null || response.features() == null || response.features().isEmpty()) {
            throw new RouteNotFoundException("Маршрут між заданими координатами не знайдено");
        }

        OrsDirectionsResponse.Feature feature = response.features().getFirst();
        if (feature == null || feature.properties() == null || feature.properties().summary() == null
                || feature.properties().segments() == null || feature.geometry() == null
                || feature.geometry().coordinates() == null) {
            throw new OpenRouteServiceException(
                    "OpenRouteService повернув неповну відповідь з детальними кроками маршруту");
        }

        double totalDistance = requireNonNegative(
                feature.properties().summary().distance(), "загальну відстань");
        double totalDuration = requireNonNegative(
                feature.properties().summary().duration(), "загальну тривалість");
        List<GeoPoint> geometryPoints = parseGeometry(feature.geometry().coordinates());
        List<OrsDirectionsResponse.Segment> segments = feature.properties().segments();
        validateStepTotals(segments, totalDistance, totalDuration);
        List<TrackPoint> timedGeometry = mapDetailedSteps(
                segments, geometryPoints, totalDistance, totalDuration);

        return new Route(totalDistance, totalDuration, geometryPoints, routeSampler.sample(timedGeometry));
    }

    private List<GeoPoint> parseGeometry(List<List<Double>> coordinates) {
        if (coordinates.size() < 2) {
            throw new OpenRouteServiceException("Геометрія маршруту має містити щонайменше дві точки");
        }

        List<GeoPoint> points = new ArrayList<>(coordinates.size());
        try {
            for (List<Double> coordinate : coordinates) {
                if (coordinate == null || coordinate.size() < 2
                        || coordinate.get(0) == null || coordinate.get(1) == null) {
                    throw new OpenRouteServiceException("OpenRouteService повернув некоректну геометрію");
                }
                points.add(new GeoPoint(coordinate.get(1), coordinate.get(0)));
            }
        } catch (IllegalArgumentException exception) {
            throw new OpenRouteServiceException("OpenRouteService повернув некоректні координати маршруту");
        }
        return List.copyOf(points);
    }

    private void validateStepTotals(
            List<OrsDirectionsResponse.Segment> segments,
            double routeDistance,
            double routeDuration) {
        if (segments.isEmpty()) {
            throw new OpenRouteServiceException("OpenRouteService не повернув сегменти маршруту");
        }

        double segmentsDistance = 0.0;
        double segmentsDuration = 0.0;
        for (OrsDirectionsResponse.Segment segment : segments) {
            if (segment == null || segment.steps() == null || segment.steps().isEmpty()) {
                throw new OpenRouteServiceException(
                        "OpenRouteService не повернув детальні кроки сегмента маршруту");
            }
            double segmentDistance = requireNonNegative(segment.distance(), "відстань сегмента");
            double segmentDuration = requireNonNegative(segment.duration(), "тривалість сегмента");
            double stepsDistance = 0.0;
            double stepsDuration = 0.0;
            for (OrsDirectionsResponse.Step step : segment.steps()) {
                if (step == null) {
                    throw new OpenRouteServiceException("OpenRouteService повернув порожній крок маршруту");
                }
                stepsDistance += requireNonNegative(step.distance(), "відстань кроку");
                stepsDuration += requireNonNegative(step.duration(), "тривалість кроку");
                validateWayPoints(step.way_points());
            }
            requireClose(stepsDistance, segmentDistance,
                    DISTANCE_ROUNDING_TOLERANCE_METERS, "кроки та відстань сегмента");
            requireClose(stepsDuration, segmentDuration,
                    DURATION_ROUNDING_TOLERANCE_SECONDS, "кроки та тривалість сегмента");
            segmentsDistance += segmentDistance;
            segmentsDuration += segmentDuration;
        }

        requireClose(segmentsDistance, routeDistance,
                DISTANCE_ROUNDING_TOLERANCE_METERS, "сегменти та загальна відстань");
        requireClose(segmentsDuration, routeDuration,
                DURATION_ROUNDING_TOLERANCE_SECONDS, "сегменти та загальна тривалість");
    }

    private List<TrackPoint> mapDetailedSteps(
            List<OrsDirectionsResponse.Segment> segments,
            List<GeoPoint> geometry,
            double totalDistance,
            double totalDuration) {
        double stepDistanceTotal = sumStepMetric(segments, true);
        double stepDurationTotal = sumStepMetric(segments, false);
        double distanceScale = scaleMetric(totalDistance, stepDistanceTotal, "відстань");
        double durationScale = scaleMetric(totalDuration, stepDurationTotal, "тривалість");
        double[] distances = new double[geometry.size()];
        double[] durations = new double[geometry.size()];
        int coveredThrough = 0;
        double accumulatedDistance = 0.0;
        double accumulatedDuration = 0.0;

        for (OrsDirectionsResponse.Segment segment : segments) {
            for (OrsDirectionsResponse.Step step : segment.steps()) {
                int startIndex = step.way_points().get(0);
                int endIndex = step.way_points().get(1);
                if (startIndex != coveredThrough || endIndex < startIndex || endIndex >= geometry.size()) {
                    throw new OpenRouteServiceException(
                            "OpenRouteService повернув неузгоджені або некоректні індекси way_points");
                }

                double stepDistance = requireNonNegative(step.distance(), "відстань кроку") * distanceScale;
                double stepDuration = requireNonNegative(step.duration(), "тривалість кроку") * durationScale;
                if (startIndex == endIndex && (stepDistance > 0.0 || stepDuration > 0.0)) {
                    throw new OpenRouteServiceException(
                            "Крок із додатною відстанню або тривалістю має покривати кілька точок геометрії");
                }

                double[] geometryDistances = geometryDistances(geometry, startIndex, endIndex);
                double geometryLength = geometryDistances[geometryDistances.length - 1];
                distances[startIndex] = accumulatedDistance;
                durations[startIndex] = accumulatedDuration;
                for (int index = startIndex + 1; index <= endIndex; index++) {
                    double fraction;
                    if (geometryLength > 0.0) {
                        fraction = geometryDistances[index - startIndex] / geometryLength;
                    } else {
                        fraction = (index - startIndex) / (double) (endIndex - startIndex);
                    }
                    distances[index] = Math.min(totalDistance, accumulatedDistance + stepDistance * fraction);
                    durations[index] = Math.min(totalDuration, accumulatedDuration + stepDuration * fraction);
                }

                accumulatedDistance = Math.min(totalDistance, accumulatedDistance + stepDistance);
                accumulatedDuration = Math.min(totalDuration, accumulatedDuration + stepDuration);
                distances[endIndex] = accumulatedDistance;
                durations[endIndex] = accumulatedDuration;
                coveredThrough = endIndex;
            }
        }

        if (coveredThrough != geometry.size() - 1) {
            throw new OpenRouteServiceException(
                    "Детальні кроки OpenRouteService не покривають повну геометрію маршруту");
        }

        distances[distances.length - 1] = totalDistance;
        durations[durations.length - 1] = totalDuration;
        List<TrackPoint> trackPoints = new ArrayList<>(geometry.size());
        for (int i = 0; i < geometry.size(); i++) {
            trackPoints.add(new TrackPoint(geometry.get(i), distances[i], durations[i]));
        }
        return List.copyOf(trackPoints);
    }

    private double[] geometryDistances(List<GeoPoint> geometry, int startIndex, int endIndex) {
        double[] distances = new double[endIndex - startIndex + 1];
        for (int i = startIndex + 1; i <= endIndex; i++) {
            distances[i - startIndex] = distances[i - startIndex - 1]
                    + haversineDistance(geometry.get(i - 1), geometry.get(i));
        }
        return distances;
    }

    private double sumStepMetric(List<OrsDirectionsResponse.Segment> segments, boolean distance) {
        double sum = 0.0;
        for (OrsDirectionsResponse.Segment segment : segments) {
            for (OrsDirectionsResponse.Step step : segment.steps()) {
                sum += distance
                        ? requireNonNegative(step.distance(), "відстань кроку")
                        : requireNonNegative(step.duration(), "тривалість кроку");
            }
        }
        return sum;
    }

    private double scaleMetric(double routeTotal, double stepTotal, String metricName) {
        if (routeTotal == 0.0) {
            return 0.0;
        }
        if (stepTotal == 0.0) {
            throw new OpenRouteServiceException(
                    "Неможливо узгодити нульову детальну метрику: " + metricName);
        }
        return routeTotal / stepTotal;
    }

    private void validateWayPoints(List<Integer> wayPoints) {
        if (wayPoints == null || wayPoints.size() != 2
                || wayPoints.get(0) == null || wayPoints.get(1) == null) {
            throw new OpenRouteServiceException(
                    "OpenRouteService повернув некоректний діапазон way_points");
        }
    }

    private double requireNonNegative(Double value, String name) {
        if (value == null || !Double.isFinite(value) || value < 0.0) {
            throw new OpenRouteServiceException("OpenRouteService повернув некоректне значення: " + name);
        }
        return value;
    }

    private void requireClose(double actual, double expected, double absoluteTolerance, String name) {
        double tolerance = Math.max(absoluteTolerance, Math.abs(expected) * RELATIVE_ROUNDING_TOLERANCE);
        if (!Double.isFinite(actual) || Math.abs(actual - expected) > tolerance) {
            throw new OpenRouteServiceException(
                    "Детальні дані OpenRouteService не узгоджуються: " + name);
        }
    }

    private double haversineDistance(GeoPoint first, GeoPoint second) {
        double latitudeDelta = Math.toRadians(second.latitude() - first.latitude());
        double longitudeDelta = Math.toRadians(second.longitude() - first.longitude());
        double firstLatitude = Math.toRadians(first.latitude());
        double secondLatitude = Math.toRadians(second.latitude());
        double a = Math.sin(latitudeDelta / 2.0) * Math.sin(latitudeDelta / 2.0)
                + Math.cos(firstLatitude) * Math.cos(secondLatitude)
                * Math.sin(longitudeDelta / 2.0) * Math.sin(longitudeDelta / 2.0);
        double boundedA = Math.min(1.0, a);
        return 2.0 * EARTH_RADIUS_METERS
                * Math.atan2(Math.sqrt(boundedA), Math.sqrt(1.0 - boundedA));
    }
}
