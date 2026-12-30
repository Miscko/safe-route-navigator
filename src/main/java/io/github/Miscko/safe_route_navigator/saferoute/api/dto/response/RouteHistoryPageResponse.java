package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.application.model.RouteHistoryPage;

import java.util.List;

/** Сторінка маршрутів історії з newest-first порядком, наданим repository-портом. */
public record RouteHistoryPageResponse(
        List<RouteHistorySummaryResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public RouteHistoryPageResponse {
        items = List.copyOf(items);
    }

    public static RouteHistoryPageResponse from(RouteHistoryPage page) {
        return new RouteHistoryPageResponse(
                page.items().stream().map(RouteHistorySummaryResponse::from).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages());
    }
}
