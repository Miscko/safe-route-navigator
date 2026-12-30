package io.github.Miscko.safe_route_navigator.saferoute.api.controller;

import io.github.Miscko.safe_route_navigator.saferoute.api.dto.request.RouteForecastRequest;
import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.RouteForecastResponse;
import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.RouteForecastResponseMapper;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteHistoryService;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteForecastService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/routes")
public final class RouteForecastController {

    private static final String HISTORY_ID_HEADER = "X-Route-History-Id";

    private final RouteForecastService routeForecastService;
    private final RouteForecastResponseMapper responseMapper;
    private final RouteHistoryService routeHistoryService;

    public RouteForecastController(
            RouteForecastService routeForecastService,
            RouteForecastResponseMapper responseMapper,
            RouteHistoryService routeHistoryService) {
        this.routeForecastService = routeForecastService;
        this.responseMapper = responseMapper;
        this.routeHistoryService = routeHistoryService;
    }

    @PostMapping(path = "/forecast", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RouteForecastResponse> forecast(
            @Valid @RequestBody RouteForecastRequest request,
            @RequestParam(name = "saveHistory", defaultValue = "false") boolean saveHistory) {
        var forecast = routeForecastService.forecastRoute(
                request.start().toDomain(),
                request.destination().toDomain(),
                request.departureTime().toInstant());
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (saveHistory) {
            response.header(HISTORY_ID_HEADER, routeHistoryService.save(forecast).toString());
        }
        return response.body(responseMapper.toResponse(forecast));
    }
}
