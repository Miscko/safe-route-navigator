package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RoutePointForecast;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteRiskSegment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Формує публічну JSON-модель та вирізає сегменти з вихідної геометрії маршруту. */
@Component
public final class RouteForecastResponseMapper {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;
    private static final double PROJECTION_TIE_TOLERANCE_METERS = 0.01;

    public RouteForecastResponse toResponse(RouteForecastResult result) {
        Route route = result.route();
        List<GeometryPosition> positions = locateControlPoints(route);

        List<ControlPointForecastResponse> forecasts = new ArrayList<>();
        for (int i = 0; i < result.pointForecasts().size(); i++) {
            RoutePointForecast forecast = result.pointForecasts().get(i);
            TrackPoint trackPoint = forecast.trackPoint();
            WeatherResponse weather = WeatherResponse.from(forecast.weather());
            forecasts.add(new ControlPointForecastResponse(
                    i,
                    trackPoint.geoPoint().latitude(),
                    trackPoint.geoPoint().longitude(),
                    trackPoint.distanceMeters(),
                    trackPoint.elapsedTimeSeconds(),
                    forecast.arrivalTime(),
                    weather == null ? null : forecast.weather().forecastTime(),
                    weather,
                    forecast.riskAssessment().level(),
                    forecast.riskAssessment().reasons()));
        }

        List<RouteSegmentResponse> segments = new ArrayList<>();
        for (RouteRiskSegment segment : result.segments()) {
            segments.add(new RouteSegmentResponse(
                    segment.startControlPointIndex(),
                    segment.endControlPointIndex(),
                    segment.riskLevel(),
                    segment.reasons(),
                    sliceGeometry(route.geometryPoints(),
                            positions.get(segment.startControlPointIndex()),
                            positions.get(segment.endControlPointIndex()),
                            route.controlPoints().get(segment.startControlPointIndex()).geoPoint(),
                            route.controlPoints().get(segment.endControlPointIndex()).geoPoint())));
        }

        return new RouteForecastResponse(
                route.distanceMeters(),
                route.durationSeconds(),
                result.departureTime(),
                result.destinationArrivalTime(),
                result.overallRiskLevel(),
                result.riskCounts(),
                result.weatherDataComplete(),
                "Ризик є демонстраційною прогнозною оцінкою і не гарантує безпеку дорожнього руху.",
                route.geometryPoints().stream().map(GeoPointResponse::from).toList(),
                forecasts,
                segments);
    }

    private List<GeometryPosition> locateControlPoints(Route route) {
        List<GeoPoint> geometry = route.geometryPoints();
        double[] cumulativeMeters = cumulativeGeometryDistance(geometry);
        double totalGeometryMeters = cumulativeMeters[cumulativeMeters.length - 1];
        List<GeometryPosition> positions = new ArrayList<>();
        double previousPosition = 0.0;

        for (int controlIndex = 0; controlIndex < route.controlPoints().size(); controlIndex++) {
            TrackPoint controlPoint = route.controlPoints().get(controlIndex);
            if (controlIndex == 0) {
                positions.add(new GeometryPosition(0, 0.0));
                continue;
            }
            if (controlIndex == route.controlPoints().size() - 1) {
                positions.add(new GeometryPosition(geometry.size() - 2, 1.0));
                continue;
            }

            double targetFraction = route.distanceMeters() > 0.0
                    ? controlPoint.distanceMeters() / route.distanceMeters()
                    : route.durationSeconds() > 0.0
                    ? controlPoint.elapsedTimeSeconds() / route.durationSeconds()
                    : controlIndex / (double) (route.controlPoints().size() - 1);
            double targetStation = totalGeometryMeters * targetFraction;
            double targetTimeFraction = route.durationSeconds() > 0.0
                    ? controlPoint.elapsedTimeSeconds() / route.durationSeconds()
                    : targetFraction;
            double targetTimeStation = totalGeometryMeters * targetTimeFraction;
            GeometryPosition best = null;
            double bestError = Double.POSITIVE_INFINITY;
            double bestTargetDelta = Double.POSITIVE_INFINITY;

            for (int edge = (int) Math.floor(previousPosition); edge < geometry.size() - 1; edge++) {
                GeoPoint first = geometry.get(edge);
                GeoPoint second = geometry.get(edge + 1);
                double fraction = projectionFraction(controlPoint.geoPoint(), first, second);
                GeometryPosition candidate = new GeometryPosition(edge, fraction);
                if (candidate.scalarPosition() + 1e-10 < previousPosition) {
                    continue;
                }

                GeoPoint projected = interpolate(first, second, fraction);
                double error = haversineMeters(controlPoint.geoPoint(), projected);
                double station = cumulativeMeters[edge]
                        + (cumulativeMeters[edge + 1] - cumulativeMeters[edge]) * fraction;
                double targetDelta = Math.abs(station - targetStation)
                        + Math.abs(station - targetTimeStation) * 0.001;
                if (error < bestError - PROJECTION_TIE_TOLERANCE_METERS
                        || (Math.abs(error - bestError) <= PROJECTION_TIE_TOLERANCE_METERS
                        && targetDelta < bestTargetDelta)) {
                    best = candidate;
                    bestError = error;
                    bestTargetDelta = targetDelta;
                }
            }
            if (best == null) {
                throw new IllegalStateException("Не вдалося розташувати контрольну точку на геометрії маршруту");
            }
            positions.add(best);
            previousPosition = best.scalarPosition();
        }
        return List.copyOf(positions);
    }

    private List<GeoPointResponse> sliceGeometry(
            List<GeoPoint> geometry,
            GeometryPosition start,
            GeometryPosition end,
            GeoPoint startPoint,
            GeoPoint endPoint) {
        List<GeoPointResponse> segment = new ArrayList<>();
        segment.add(GeoPointResponse.from(startPoint));

        int firstVertex = (int) Math.floor(start.scalarPosition()) + 1;
        int lastVertexExclusive = (int) Math.ceil(end.scalarPosition());
        for (int vertex = firstVertex; vertex < lastVertexExclusive; vertex++) {
            segment.add(GeoPointResponse.from(geometry.get(vertex)));
        }
        segment.add(GeoPointResponse.from(endPoint));
        return List.copyOf(segment);
    }

    private double[] cumulativeGeometryDistance(List<GeoPoint> geometry) {
        double[] cumulative = new double[geometry.size()];
        for (int i = 1; i < geometry.size(); i++) {
            cumulative[i] = cumulative[i - 1] + haversineMeters(geometry.get(i - 1), geometry.get(i));
        }
        return cumulative;
    }

    private double projectionFraction(GeoPoint point, GeoPoint first, GeoPoint second) {
        double referenceLatitude = Math.toRadians((first.latitude() + second.latitude()) / 2.0);
        double pointX = Math.toRadians(point.longitude()) * Math.cos(referenceLatitude);
        double pointY = Math.toRadians(point.latitude());
        double firstX = Math.toRadians(first.longitude()) * Math.cos(referenceLatitude);
        double firstY = Math.toRadians(first.latitude());
        double deltaX = Math.toRadians(second.longitude() - first.longitude()) * Math.cos(referenceLatitude);
        double deltaY = Math.toRadians(second.latitude() - first.latitude());
        double lengthSquared = deltaX * deltaX + deltaY * deltaY;
        if (lengthSquared == 0.0) {
            return 0.0;
        }
        double fraction = ((pointX - firstX) * deltaX + (pointY - firstY) * deltaY) / lengthSquared;
        return Math.max(0.0, Math.min(1.0, fraction));
    }

    private GeoPoint interpolate(GeoPoint first, GeoPoint second, double fraction) {
        return new GeoPoint(
                first.latitude() + (second.latitude() - first.latitude()) * fraction,
                first.longitude() + (second.longitude() - first.longitude()) * fraction);
    }

    private double haversineMeters(GeoPoint first, GeoPoint second) {
        double latitudeDelta = Math.toRadians(second.latitude() - first.latitude());
        double longitudeDelta = Math.toRadians(second.longitude() - first.longitude());
        double firstLatitude = Math.toRadians(first.latitude());
        double secondLatitude = Math.toRadians(second.latitude());
        double a = Math.sin(latitudeDelta / 2.0) * Math.sin(latitudeDelta / 2.0)
                + Math.cos(firstLatitude) * Math.cos(secondLatitude)
                * Math.sin(longitudeDelta / 2.0) * Math.sin(longitudeDelta / 2.0);
        return 2.0 * EARTH_RADIUS_METERS
                * Math.atan2(Math.sqrt(Math.min(1.0, a)), Math.sqrt(1.0 - Math.min(1.0, a)));
    }

    private record GeometryPosition(int edgeIndex, double fraction) {
        private double scalarPosition() {
            return edgeIndex + fraction;
        }
    }
}
