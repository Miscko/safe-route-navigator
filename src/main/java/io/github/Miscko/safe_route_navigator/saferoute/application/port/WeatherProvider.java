package io.github.Miscko.safe_route_navigator.saferoute.application.port;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;

import java.time.Instant;

/** Порт отримання погодного прогнозу для місця та очікуваного часу прибуття. */
public interface WeatherProvider {

    WeatherSnapshot getForecast(GeoPoint point, Instant arrivalTime);
}
