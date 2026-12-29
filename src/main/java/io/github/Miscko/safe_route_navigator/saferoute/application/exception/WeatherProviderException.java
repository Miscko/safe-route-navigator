package io.github.Miscko.safe_route_navigator.saferoute.application.exception;

/** Контракт помилки постачальника погоди, незалежний від конкретного API. */
public class WeatherProviderException extends ExternalServiceException {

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
