package io.github.Miscko.safe_route_navigator.saferoute.application.exception;

/** Зовнішній маршрутизатор не знайшов шлях між заданими координатами. */
public class RouteNotFoundException extends RuntimeException {

    public RouteNotFoundException(String message) {
        super(message);
    }
}
