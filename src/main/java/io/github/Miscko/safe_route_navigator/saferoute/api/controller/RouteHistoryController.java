package io.github.Miscko.safe_route_navigator.saferoute.api.controller;

import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.RouteHistoryDetailResponse;
import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.RouteHistoryPageResponse;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteHistoryNotFoundException;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteHistoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** REST endpoints для локальної історії збережених прогнозів. */
@RestController
@RequestMapping("/api/route-history")
public final class RouteHistoryController {

    private final RouteHistoryService historyService;

    public RouteHistoryController(RouteHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    public RouteHistoryPageResponse list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return RouteHistoryPageResponse.from(
                historyService.findPage(page, size));
    }

    @GetMapping("/{id}")
    public RouteHistoryDetailResponse get(@PathVariable UUID id) {
        return historyService.findById(id)
                .map(RouteHistoryDetailResponse::from)
                .orElseThrow(RouteHistoryNotFoundException::new);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        if (!historyService.deleteById(id)) {
            throw new RouteHistoryNotFoundException();
        }
        return ResponseEntity.noContent().build();
    }
}
