package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

/** Помилка конфігурації, зв'язку або відповіді OpenRouteService. */
public class OpenRouteServiceException extends RuntimeException {

    public OpenRouteServiceException(String message) {
        super(message);
    }

    public OpenRouteServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
