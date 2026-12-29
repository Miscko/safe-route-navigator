package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;

import java.util.List;

public record RouteSegmentResponse(
        int startControlPointIndex,
        int endControlPointIndex,
        RiskLevel riskLevel,
        List<RiskReason> riskReasons,
        List<GeoPointResponse> geometry) {

    public RouteSegmentResponse {
        riskReasons = List.copyOf(riskReasons);
        geometry = List.copyOf(geometry);
    }
}
