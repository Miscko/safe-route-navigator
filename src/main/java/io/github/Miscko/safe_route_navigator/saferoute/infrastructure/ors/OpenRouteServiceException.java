package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;

/** Помилка конфігурації, зв'язку або відповіді OpenRouteService. */
public class OpenRouteServiceException extends ExternalServiceException {

    public OpenRouteServiceException(String message) {
        this(message, Kind.INVALID_RESPONSE);
    }

    public OpenRouteServiceException(String message, Throwable cause) {
        this(message, Kind.UNAVAILABLE, cause);
    }

    public OpenRouteServiceException(String message, Kind kind) {
        super(message, kind);
    }

    public OpenRouteServiceException(String message, Kind kind, Throwable cause) {
        super(message, kind, cause);
    }
}
