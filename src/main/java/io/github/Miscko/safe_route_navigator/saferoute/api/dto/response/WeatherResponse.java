package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;

public record WeatherResponse(
        Double temperatureCelsius,
        Double precipitationMmPerHour,
        Double snowfallCmPerHour,
        Double windSpeedKmh,
        Double windGustKmh,
        Double visibilityMeters) {

    public static WeatherResponse from(WeatherSnapshot weather) {
        if (weather == null) {
            return null;
        }
        return new WeatherResponse(
                weather.temperatureCelsius(),
                weather.precipitationMmPerHour(),
                weather.snowfallCmPerHour(),
                weather.windSpeedKmh(),
                weather.windGustKmh(),
                weather.visibilityMeters());
    }
}
