package io.github.Miscko.safe_route_navigator.saferoute.api.controller;

import io.github.Miscko.safe_route_navigator.saferoute.api.dto.request.RouteForecastRequest;
import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.RouteForecastResponse;
import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.RouteForecastResponseMapper;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteForecastService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/routes")
public final class RouteForecastController {

    private final RouteForecastService routeForecastService;
    private final RouteForecastResponseMapper responseMapper;

    public RouteForecastController(
            RouteForecastService routeForecastService,
            RouteForecastResponseMapper responseMapper) {
        this.routeForecastService = routeForecastService;
        this.responseMapper = responseMapper;
    }

    @PostMapping(path = "/forecast", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public RouteForecastResponse forecast(@Valid @RequestBody RouteForecastRequest request) {
        return responseMapper.toResponse(routeForecastService.forecastRoute(
                request.start().toDomain(),
                request.destination().toDomain(),
                request.departureTime().toInstant()));
    }
}
