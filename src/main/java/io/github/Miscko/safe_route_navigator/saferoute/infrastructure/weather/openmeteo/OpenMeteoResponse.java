package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import com.fasterxml.jackson.annotation.JsonProperty;

/** DTO верхнього рівня відповіді Open-Meteo Forecast API. */
public record OpenMeteoResponse(
        @JsonProperty("hourly") OpenMeteoHourly hourly,
        @JsonProperty("hourly_units") OpenMeteoHourlyUnits hourlyUnits) {
}
