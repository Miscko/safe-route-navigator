package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * Незмінний підсумок оцінювання погодного ризику та причини цього результату.
 *
 * @param level підсумковий рівень ризику
 * @param reasons причини оцінки; порядок зберігається, повтори усуваються
 */
public record RiskAssessment(RiskLevel level, List<RiskReason> reasons) {

    public RiskAssessment {
        if (level == null) {
            throw new IllegalArgumentException("Рівень ризику не може бути null");
        }
        if (reasons == null || reasons.stream().anyMatch(reason -> reason == null)) {
            throw new IllegalArgumentException("Причини ризику не можуть бути null");
        }
        reasons = List.copyOf(new LinkedHashSet<>(reasons));
    }
}
