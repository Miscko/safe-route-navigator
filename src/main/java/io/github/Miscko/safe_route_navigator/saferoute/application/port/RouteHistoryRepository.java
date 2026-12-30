package io.github.Miscko.safe_route_navigator.saferoute.application.port;

import io.github.Miscko.safe_route_navigator.saferoute.application.model.RouteHistoryPage;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;

import java.util.Optional;
import java.util.UUID;

/** Порт атомарного збереження та читання історичних прогнозів маршрутів. */
public interface RouteHistoryRepository {

    UUID save(RouteForecastResult forecast);

    Optional<RouteHistory> findById(UUID id);

    RouteHistoryPage findPage(int page, int size);

    boolean deleteById(UUID id);
}
