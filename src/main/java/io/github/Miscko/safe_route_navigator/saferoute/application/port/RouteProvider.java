package io.github.Miscko.safe_route_navigator.saferoute.application.port;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;

/** Порт для отримання автомобільного маршруту від провайдера маршрутизації. */
public interface RouteProvider {

    Route getDrivingRoute(GeoPoint start, GeoPoint end);
}
