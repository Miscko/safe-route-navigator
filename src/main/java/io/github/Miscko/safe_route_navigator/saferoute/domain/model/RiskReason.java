package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

/** Причина, через яку погодні умови вплинули на оцінку ризику. */
public enum RiskReason {
    PRECIPITATION,
    HEAVY_PRECIPITATION,
    POTENTIAL_ICE,
    SNOWFALL,
    STRONG_WIND,
    DANGEROUS_WIND_GUSTS,
    LIMITED_VISIBILITY,
    WEATHER_DATA_UNAVAILABLE
}
