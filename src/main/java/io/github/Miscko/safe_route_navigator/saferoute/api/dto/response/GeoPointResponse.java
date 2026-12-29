package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;

public record GeoPointResponse(double latitude, double longitude) {

    public static GeoPointResponse from(GeoPoint point) {
        return new GeoPointResponse(point.latitude(), point.longitude());
    }
}
