package io.github.Miscko.safe_route_navigator.saferoute.application.exception;

/** Помилка формування прогнозу маршруту або його конфігурації. */
public class RouteForecastException extends RuntimeException {

    public RouteForecastException(String message) {
        super(message);
    }

    public RouteForecastException(String message, Throwable cause) {
        super(message, cause);
    }
}
