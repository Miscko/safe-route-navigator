package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Незмінний повний результат прогнозування погодного ризику вздовж маршруту. */
public record RouteForecastResult(
        Route route,
        Instant departureTime,
        Instant destinationArrivalTime,
        List<RoutePointForecast> pointForecasts,
        List<RouteRiskSegment> segments,
        RiskLevel overallRiskLevel,
        Map<RiskLevel, Integer> riskCounts,
        boolean weatherDataComplete) {

    public RouteForecastResult {
        if (route == null || departureTime == null || destinationArrivalTime == null
                || overallRiskLevel == null || pointForecasts == null || segments == null
                || riskCounts == null) {
            throw new IllegalArgumentException("Усі компоненти результату маршруту є обов'язковими");
        }
        pointForecasts = List.copyOf(pointForecasts);
        segments = List.copyOf(segments);

        EnumMap<RiskLevel, Integer> counts = new EnumMap<>(RiskLevel.class);
        for (RiskLevel level : RiskLevel.values()) {
            Integer count = riskCounts.get(level);
            if (count == null || count < 0) {
                throw new IllegalArgumentException("Для кожного рівня ризику потрібен невід'ємний лічильник");
            }
            counts.put(level, count);
        }
        if (riskCounts.size() != RiskLevel.values().length
                || counts.values().stream().mapToInt(Integer::intValue).sum() != pointForecasts.size()) {
            throw new IllegalArgumentException("Лічильники ризику мають відповідати прогнозам усіх точок");
        }
        riskCounts = Map.copyOf(counts);
    }
}
