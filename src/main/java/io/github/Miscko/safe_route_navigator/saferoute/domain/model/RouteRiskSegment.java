package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.util.LinkedHashSet;
import java.util.List;

/** Наближена оцінка сегмента маршруту між двома сусідніми контрольними точками. */
public record RouteRiskSegment(
        int startControlPointIndex,
        int endControlPointIndex,
        RiskLevel riskLevel,
        List<RiskReason> reasons) {

    public RouteRiskSegment {
        if (startControlPointIndex < 0 || endControlPointIndex != startControlPointIndex + 1) {
            throw new IllegalArgumentException(
                    "Сегмент має з'єднувати дві послідовні невід'ємні контрольні точки");
        }
        if (riskLevel == null || reasons == null || reasons.stream().anyMatch(reason -> reason == null)) {
            throw new IllegalArgumentException("Рівень та причини ризику сегмента є обов'язковими");
        }
        reasons = List.copyOf(new LinkedHashSet<>(reasons));
    }
}
