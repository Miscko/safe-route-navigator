package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** DTO погодинних часових рядів; Double/null зберігають відсутні значення. */
public record OpenMeteoHourly(
        @JsonProperty("time") List<Long> time,
        @JsonProperty("temperature_2m") List<Double> temperature2m,
        @JsonProperty("precipitation") List<Double> precipitation,
        @JsonProperty("snowfall") List<Double> snowfall,
        @JsonProperty("wind_speed_10m") List<Double> windSpeed10m,
        @JsonProperty("wind_gusts_10m") List<Double> windGusts10m,
        @JsonProperty("visibility") List<Double> visibility) {
}
