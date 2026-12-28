package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

/** Спеціалізація application-помилки для Open-Meteo. */
public class WeatherProviderException
        extends io.github.Miscko.safe_route_navigator.saferoute.application.exception.WeatherProviderException {
    public WeatherProviderException(String message) {
        super(message);
    }

    public WeatherProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
