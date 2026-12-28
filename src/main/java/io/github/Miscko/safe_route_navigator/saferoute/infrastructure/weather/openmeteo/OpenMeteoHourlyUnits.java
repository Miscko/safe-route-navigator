package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import com.fasterxml.jackson.annotation.JsonProperty;

/** DTO одиниць вимірювання, які Open-Meteo повертає разом із погодинними рядами. */
public record OpenMeteoHourlyUnits(
        @JsonProperty("temperature_2m") String temperature2m,
        @JsonProperty("precipitation") String precipitation,
        @JsonProperty("snowfall") String snowfall,
        @JsonProperty("wind_speed_10m") String windSpeed10m,
        @JsonProperty("wind_gusts_10m") String windGusts10m,
        @JsonProperty("visibility") String visibility) {
}
