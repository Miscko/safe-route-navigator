package io.github.Miscko.safe_route_navigator.saferoute.application.exception;

/** Маршрут не може бути оброблений через встановлене обмеження ресурсу. */
public class RouteLimitExceededException extends RuntimeException {

    public RouteLimitExceededException(String message) {
        super(message);
    }
}
