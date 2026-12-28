package io.github.Miscko.safe_route_navigator.saferoute.domain.service;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskAssessment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskScoringEngineTest {

    private static final Instant FORECAST_TIME = Instant.parse("2026-12-28T12:00:00Z");
    private final RiskScoringEngine engine = new RiskScoringEngine();

    @Test
    void assessesNormalWeatherAsSafe() {
        RiskAssessment result = engine.assess(weather(10.0, 0.0, 0.0, 20.0, 25.0, 10_000.0));

        assertEquals(RiskLevel.SAFE, result.level());
        assertEquals(List.of(), result.reasons());
    }

    @Test
    void assessesRainAndPotentialIce() {
        RiskAssessment rain = engine.assess(weather(10.0, 0.1, 0.0, 10.0, 20.0, 5_000.0));
        assertEquals(RiskLevel.WARNING, rain.level());
        assertEquals(List.of(RiskReason.PRECIPITATION), rain.reasons());

        RiskAssessment ice = engine.assess(weather(-1.0, 0.1, 0.0, 10.0, 20.0, 5_000.0));
        assertEquals(RiskLevel.WARNING, ice.level());
        assertEquals(List.of(RiskReason.PRECIPITATION, RiskReason.POTENTIAL_ICE), ice.reasons());
    }

    @Test
    void assessesHeavyPrecipitationAsDanger() {
        RiskAssessment result = engine.assess(weather(10.0, 7.5, 0.0, 10.0, 20.0, 5_000.0));

        assertEquals(RiskLevel.DANGER, result.level());
        assertEquals(List.of(RiskReason.PRECIPITATION, RiskReason.HEAVY_PRECIPITATION),
                result.reasons());
    }

    @Test
    void lowTemperatureWithoutPrecipitationDoesNotCreateIceRisk() {
        RiskAssessment result = engine.assess(weather(-10.0, 0.0, 0.0, 10.0, 20.0, 5_000.0));

        assertEquals(RiskLevel.SAFE, result.level());
        assertEquals(List.of(), result.reasons());
    }

    @Test
    void assessesStrongWindAndDangerousGusts() {
        RiskAssessment result = engine.assess(weather(10.0, 0.0, 0.0, 45.0, 70.0, 5_000.0));

        assertEquals(RiskLevel.DANGER, result.level());
        assertEquals(List.of(RiskReason.STRONG_WIND, RiskReason.DANGEROUS_WIND_GUSTS),
                result.reasons());
    }

    @Test
    void assessesLimitedVisibility() {
        RiskAssessment warning = engine.assess(weather(10.0, 0.0, 0.0, 10.0, 20.0, 999.0));
        assertEquals(RiskLevel.WARNING, warning.level());
        assertEquals(List.of(RiskReason.LIMITED_VISIBILITY), warning.reasons());

        RiskAssessment danger = engine.assess(weather(10.0, 0.0, 0.0, 10.0, 20.0, 199.0));
        assertEquals(RiskLevel.DANGER, danger.level());
        assertEquals(List.of(RiskReason.LIMITED_VISIBILITY), danger.reasons());
    }

    @Test
    void assessesWeakAndIntenseSnowfall() {
        RiskAssessment weak = engine.assess(weather(5.0, 0.0, 0.1, 10.0, 20.0, 5_000.0));
        assertEquals(RiskLevel.WARNING, weak.level());
        assertEquals(List.of(RiskReason.SNOWFALL), weak.reasons());

        RiskAssessment intense = engine.assess(weather(5.0, 0.0, 2.0, 10.0, 20.0, 5_000.0));
        assertEquals(RiskLevel.DANGER, intense.level());
        assertEquals(List.of(RiskReason.SNOWFALL), intense.reasons());
    }

    @Test
    void returnsAllDistinctReasonsForMultipleFactors() {
        RiskAssessment result = engine.assess(weather(0.0, 1.0, 1.0, 45.0, 45.0, 500.0));

        assertEquals(RiskLevel.WARNING, result.level());
        assertEquals(List.of(
                RiskReason.PRECIPITATION,
                RiskReason.SNOWFALL,
                RiskReason.POTENTIAL_ICE,
                RiskReason.STRONG_WIND,
                RiskReason.LIMITED_VISIBILITY), result.reasons());
        assertEquals(result.reasons().size(), result.reasons().stream().distinct().count());
    }

    @Test
    void dangerTakesPriorityOverWarningsAndIncompleteData() {
        WeatherSnapshot partialWithDanger = weather(
                0.0, 7.5, null, null, 70.0, null);

        RiskAssessment result = engine.assess(partialWithDanger);

        assertEquals(RiskLevel.DANGER, result.level());
        assertTrue(result.reasons().contains(RiskReason.HEAVY_PRECIPITATION));
        assertTrue(result.reasons().contains(RiskReason.POTENTIAL_ICE));
        assertTrue(result.reasons().contains(RiskReason.DANGEROUS_WIND_GUSTS));
        assertTrue(result.reasons().contains(RiskReason.WEATHER_DATA_UNAVAILABLE));
    }

    @Test
    void reportsUnknownForMissingOrIncompleteDataWithoutKnownDanger() {
        RiskAssessment entirelyMissing = engine.assess(
                weather(null, null, null, null, null, null));
        assertEquals(RiskLevel.UNKNOWN, entirelyMissing.level());
        assertEquals(List.of(RiskReason.WEATHER_DATA_UNAVAILABLE), entirelyMissing.reasons());

        RiskAssessment incompleteWithKnownWarning = engine.assess(
                weather(10.0, 0.1, 0.0, null, null, 5_000.0));
        assertEquals(RiskLevel.UNKNOWN, incompleteWithKnownWarning.level());
        assertEquals(List.of(
                RiskReason.PRECIPITATION,
                RiskReason.WEATHER_DATA_UNAVAILABLE), incompleteWithKnownWarning.reasons());
    }

    @Test
    void rejectsNullWeatherSnapshot() {
        assertThrows(IllegalArgumentException.class, () -> engine.assess(null));
    }

    @ParameterizedTest
    @CsvSource({
            "0.0, SAFE",
            "0.1, WARNING",
            "7.5, DANGER"
    })
    void appliesPrecipitationThresholds(double precipitation, RiskLevel expected) {
        assertEquals(expected, engine.assess(
                weather(10.0, precipitation, 0.0, 10.0, 20.0, 5_000.0)).level());
    }

    @ParameterizedTest
    @CsvSource({
            "-2.01, false",
            "-2.0, true",
            "2.0, true",
            "2.01, false"
    })
    void appliesInclusiveIcingTemperatureThresholds(double temperature, boolean icingExpected) {
        RiskAssessment result = engine.assess(
                weather(temperature, 0.1, 0.0, 10.0, 20.0, 5_000.0));

        assertEquals(RiskLevel.WARNING, result.level());
        assertEquals(icingExpected, result.reasons().contains(RiskReason.POTENTIAL_ICE));
    }

    @ParameterizedTest
    @CsvSource({
            "39.99, SAFE",
            "40.0, WARNING",
            "69.99, WARNING",
            "70.0, DANGER"
    })
    void appliesWindGustThresholds(double gust, RiskLevel expected) {
        assertEquals(expected, engine.assess(
                weather(10.0, 0.0, 0.0, 10.0, gust, 5_000.0)).level());
    }

    @ParameterizedTest
    @CsvSource({
            "1000.0, SAFE",
            "999.0, WARNING",
            "200.0, WARNING",
            "199.0, DANGER"
    })
    void appliesVisibilityThresholds(double visibility, RiskLevel expected) {
        assertEquals(expected, engine.assess(
                weather(10.0, 0.0, 0.0, 10.0, 20.0, visibility)).level());
    }

    @ParameterizedTest
    @CsvSource({
            "0.0, SAFE",
            "0.01, WARNING",
            "1.99, WARNING",
            "2.0, DANGER"
    })
    void appliesSnowfallThresholds(double snowfall, RiskLevel expected) {
        assertEquals(expected, engine.assess(
                weather(10.0, 0.0, snowfall, 10.0, 20.0, 5_000.0)).level());
    }

    @ParameterizedTest
    @CsvSource({
            "39.99, SAFE",
            "40.0, WARNING"
    })
    void appliesSustainedWindThreshold(double windSpeed, RiskLevel expected) {
        assertEquals(expected, engine.assess(
                weather(10.0, 0.0, 0.0, windSpeed, 20.0, 5_000.0)).level());
    }

    private WeatherSnapshot weather(
            Double temperature,
            Double precipitation,
            Double snowfall,
            Double windSpeed,
            Double windGust,
            Double visibility) {
        return new WeatherSnapshot(temperature, precipitation, snowfall, windSpeed, windGust,
                visibility, FORECAST_TIME);
    }
}
