package io.github.Miscko.safe_route_navigator.saferoute.domain.service;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskAssessment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * Оцінює погодні умови за демонстраційними порогами навчального MVP.
 *
 * <p>Ці пороги не є офіційними стандартами, потребують подальшої валідації
 * та не гарантують безпеку дорожнього руху.</p>
 */
public final class RiskScoringEngine {

    private static final double PRECIPITATION_PRESENT_MM_PER_HOUR = 0.0;
    private static final double HEAVY_PRECIPITATION_MM_PER_HOUR = 7.5;
    private static final double ICE_TEMPERATURE_MIN_CELSIUS = -2.0;
    private static final double ICE_TEMPERATURE_MAX_CELSIUS = 2.0;
    private static final double SNOWFALL_PRESENT_CM_PER_HOUR = 0.0;
    private static final double HEAVY_SNOWFALL_CM_PER_HOUR = 2.0;
    private static final double STRONG_WIND_KMH = 40.0;
    private static final double WARNING_WIND_GUST_KMH = 40.0;
    private static final double DANGEROUS_WIND_GUST_KMH = 70.0;
    private static final double LIMITED_VISIBILITY_METERS = 1_000.0;
    private static final double DANGEROUS_VISIBILITY_METERS = 200.0;

    /**
     * Обчислює ризик за всіма відомими показниками знімка.
     *
     * <p>DANGER має найвищий пріоритет. Якщо небезпечні умови не виявлено,
     * неповнота будь-якого показника дає UNKNOWN. Відомі причини WARNING
     * зберігаються також за неповних даних.</p>
     *
     * @param weather погодний знімок
     * @return незмінний рівень ризику та набір причин
     * @throws IllegalArgumentException якщо знімок null
     */
    public RiskAssessment assess(WeatherSnapshot weather) {
        if (weather == null) {
            throw new IllegalArgumentException("Погодний знімок не може бути null");
        }

        List<RiskReason> reasons = new ArrayList<>();
        boolean danger = false;

        Double precipitation = weather.precipitationMmPerHour();
        Double snowfall = weather.snowfallCmPerHour();
        Double temperature = weather.temperatureCelsius();
        Double windSpeed = weather.windSpeedKmh();
        Double windGust = weather.windGustKmh();
        Double visibility = weather.visibilityMeters();

        if (precipitation != null && precipitation > PRECIPITATION_PRESENT_MM_PER_HOUR) {
            addReason(reasons, RiskReason.PRECIPITATION);
            if (precipitation >= HEAVY_PRECIPITATION_MM_PER_HOUR) {
                addReason(reasons, RiskReason.HEAVY_PRECIPITATION);
                danger = true;
            }
        }

        if (snowfall != null && snowfall > SNOWFALL_PRESENT_CM_PER_HOUR) {
            addReason(reasons, RiskReason.SNOWFALL);
            if (snowfall >= HEAVY_SNOWFALL_CM_PER_HOUR) {
                danger = true;
            }
        }

        boolean precipitationPresent = precipitation != null
                && precipitation > PRECIPITATION_PRESENT_MM_PER_HOUR;
        boolean snowfallPresent = snowfall != null && snowfall > SNOWFALL_PRESENT_CM_PER_HOUR;
        if ((precipitationPresent || snowfallPresent)
                && temperature != null
                && temperature >= ICE_TEMPERATURE_MIN_CELSIUS
                && temperature <= ICE_TEMPERATURE_MAX_CELSIUS) {
            addReason(reasons, RiskReason.POTENTIAL_ICE);
        }

        if (windSpeed != null && windSpeed >= STRONG_WIND_KMH) {
            addReason(reasons, RiskReason.STRONG_WIND);
        }
        if (windGust != null && windGust >= WARNING_WIND_GUST_KMH) {
            addReason(reasons, RiskReason.STRONG_WIND);
        }
        if (windGust != null && windGust >= DANGEROUS_WIND_GUST_KMH) {
            addReason(reasons, RiskReason.DANGEROUS_WIND_GUSTS);
            danger = true;
        }

        if (visibility != null && visibility < LIMITED_VISIBILITY_METERS) {
            addReason(reasons, RiskReason.LIMITED_VISIBILITY);
        }
        if (visibility != null && visibility < DANGEROUS_VISIBILITY_METERS) {
            danger = true;
        }

        boolean dataIncomplete = precipitation == null
                || snowfall == null
                || temperature == null
                || windSpeed == null
                || windGust == null
                || visibility == null;
        if (dataIncomplete) {
            addReason(reasons, RiskReason.WEATHER_DATA_UNAVAILABLE);
        }

        RiskLevel level;
        if (danger) {
            level = RiskLevel.DANGER;
        } else if (dataIncomplete) {
            level = RiskLevel.UNKNOWN;
        } else if (!reasons.isEmpty()) {
            level = RiskLevel.WARNING;
        } else {
            level = RiskLevel.SAFE;
        }

        return new RiskAssessment(level, reasons);
    }

    private void addReason(List<RiskReason> reasons, RiskReason reason) {
        if (!reasons.contains(reason)) {
            reasons.add(reason);
        }
    }
}
