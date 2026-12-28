package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RiskAssessmentTest {

    @Test
    void copiesReasonsAndRemovesDuplicatesWhilePreservingOrder() {
        List<RiskReason> input = new ArrayList<>(List.of(
                RiskReason.PRECIPITATION,
                RiskReason.STRONG_WIND,
                RiskReason.PRECIPITATION));

        RiskAssessment assessment = new RiskAssessment(RiskLevel.WARNING, input);
        input.clear();

        assertEquals(List.of(RiskReason.PRECIPITATION, RiskReason.STRONG_WIND),
                assessment.reasons());
        assertThrows(UnsupportedOperationException.class,
                () -> assessment.reasons().add(RiskReason.SNOWFALL));
    }

    @Test
    void rejectsNullLevelOrReasons() {
        assertThrows(IllegalArgumentException.class,
                () -> new RiskAssessment(null, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new RiskAssessment(RiskLevel.UNKNOWN, null));
        assertThrows(IllegalArgumentException.class,
                () -> new RiskAssessment(RiskLevel.UNKNOWN, java.util.Arrays.asList((RiskReason) null)));
    }
}
