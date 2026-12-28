package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

/** Явна помилка отримання, десеріалізації або мапінгу прогнозу погоди. */
public class WeatherProviderException extends RuntimeException {

    public WeatherProviderException(String message) {
        super(message);
    }

    public WeatherProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
