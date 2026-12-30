package io.github.Miscko.safe_route_navigator.saferoute.application.model;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;

import java.util.List;

/** Сторінка історії з нейтральними до persistence бібліотеки метаданими. */
public record RouteHistoryPage(List<RouteHistory> items, int page, int size, long totalElements) {

    public RouteHistoryPage {
        if (items == null || page < 0 || size < 1 || totalElements < 0) {
            throw new IllegalArgumentException("Некоректні дані сторінки історії");
        }
        items = List.copyOf(items);
    }

    public int totalPages() {
        return (int) Math.ceil((double) totalElements / size);
    }
}
