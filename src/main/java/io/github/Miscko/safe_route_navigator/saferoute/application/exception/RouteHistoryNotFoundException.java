package io.github.Miscko.safe_route_navigator.saferoute.application.exception;

/** Requested saved route history entry does not exist. */
public class RouteHistoryNotFoundException extends RuntimeException {

    public RouteHistoryNotFoundException() {
        super("Route history entry was not found");
    }
}
