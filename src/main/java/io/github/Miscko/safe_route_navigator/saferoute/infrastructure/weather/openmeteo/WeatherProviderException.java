package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

/** Спеціалізація application-помилки для Open-Meteo. */
public class WeatherProviderException
        extends io.github.Miscko.safe_route_navigator.saferoute.application.exception.WeatherProviderException {
    public WeatherProviderException(String message) {
        this(message, Kind.INVALID_RESPONSE);
    }

    public WeatherProviderException(String message, Throwable cause) {
        this(message, Kind.UNAVAILABLE, cause);
    }

    public WeatherProviderException(String message, Kind kind) {
        super(message, kind);
    }

    public WeatherProviderException(String message, Kind kind, Throwable cause) {
        super(message, kind, cause);
    }
}
