package io.github.Miscko.safe_route_navigator.saferoute.application.exception;

/** Контракт помилки постачальника погоди, незалежний від конкретного API. */
public class WeatherProviderException extends RuntimeException {

    public WeatherProviderException(String message) {
        super(message);
    }

    public WeatherProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
