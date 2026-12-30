package io.github.Miscko.safe_route_navigator.saferoute.api.controller;

import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.RouteForecastResponseMapper;
import io.github.Miscko.safe_route_navigator.saferoute.api.exception.GlobalExceptionHandler;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteForecastException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteNotFoundException;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteForecastService;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteHistoryService;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskAssessment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskReason;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RoutePointForecast;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteRiskSegment;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.TrackPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RouteForecastController.class)
@ContextConfiguration(classes = {
        RouteForecastController.class,
        RouteForecastResponseMapper.class,
        GlobalExceptionHandler.class
})
class RouteForecastControllerTest {

    private static final Instant DEPARTURE = Instant.parse("2026-12-29T10:00:00Z");
    private static final String VALID_REQUEST = """
            {
              "start": {"latitude": 49.0, "longitude": 24.0},
              "destination": {"latitude": 49.1, "longitude": 24.1},
              "departureTime": "2026-12-29T12:00:00+02:00"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RouteForecastService routeForecastService;

    @MockitoBean
    private RouteHistoryService routeHistoryService;

    @BeforeEach
    void setUp() {
        when(routeForecastService.forecastRoute(any(), any(), any())).thenReturn(safeResult());
    }

    @Test
    void returnsForecastWithFullGeometryWeatherAndRoadShape() throws Exception {
        mockMvc.perform(post("/api/routes/forecast")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(20_000.0))
                .andExpect(jsonPath("$.durationSeconds").value(1200.0))
                .andExpect(jsonPath("$.departureTime").value(DEPARTURE.toString()))
                .andExpect(jsonPath("$.expectedArrivalTime").value(DEPARTURE.plusSeconds(1200).toString()))
                .andExpect(jsonPath("$.overallRisk").value("SAFE"))
                .andExpect(jsonPath("$.riskCounts.SAFE").value(2))
                .andExpect(jsonPath("$.geometry.length()").value(3))
                .andExpect(jsonPath("$.geometry[1].latitude").value(49.1))
                .andExpect(jsonPath("$.controlPoints.length()").value(2))
                .andExpect(jsonPath("$.controlPoints[0].weather.temperatureCelsius").value(10.0))
                .andExpect(jsonPath("$.controlPoints[0].forecastTime").value(DEPARTURE.toString()))
                .andExpect(jsonPath("$.segments.length()").value(1))
                .andExpect(jsonPath("$.segments[0].geometry.length()").value(3))
                .andExpect(jsonPath("$.safetyNotice").exists());
        org.mockito.Mockito.verify(routeForecastService).forecastRoute(
                eq(new GeoPoint(49.0, 24.0)),
                eq(new GeoPoint(49.1, 24.1)),
                eq(DEPARTURE));
        org.mockito.Mockito.verify(routeHistoryService, never()).save(any());
    }

    @Test
    void onlySavesHistoryWhenExplicitlyRequestedAndReturnsItsIdInHeader() throws Exception {
        UUID historyId = UUID.randomUUID();
        when(routeHistoryService.save(any())).thenReturn(historyId);

        mockMvc.perform(post("/api/routes/forecast")
                        .queryParam("saveHistory", "true")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("X-Route-History-Id", historyId.toString()))
                .andExpect(jsonPath("$.distanceMeters").value(20_000.0));

        org.mockito.Mockito.verify(routeHistoryService).save(any());
    }

    @Test
    void doesNotClaimSaveSucceededWhenPersistenceFails() throws Exception {
        when(routeHistoryService.save(any())).thenThrow(
                new org.springframework.dao.DataAccessResourceFailureException("private db detail"));

        mockMvc.perform(post("/api/routes/forecast")
                        .queryParam("saveHistory", "true")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isInternalServerError())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().doesNotExist("X-Route-History-Id"))
                .andExpect(jsonPath("$.detail")
                        .value("The persistence operation could not be completed."));
    }

    @Test
    void rejectsOutOfRangeAndNonFiniteCoordinatesAndMissingFields() throws Exception {
        postJson(VALID_REQUEST.replace("\"latitude\": 49.0", "\"latitude\": 91.0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.invalidFields").exists());
        postJson(VALID_REQUEST.replace("\"longitude\": 24.0", "\"longitude\": 1e309"))
                .andExpect(status().isBadRequest());
        postJson("""
                {"start":{"latitude":49.0,"longitude":24.0},"departureTime":"2026-12-29T12:00:00+02:00"}
                """).andExpect(status().isBadRequest());
        postJson("""
                {"start":{"longitude":24.0},"destination":{"latitude":49.1,"longitude":24.1},
                 "departureTime":"2026-12-29T12:00:00+02:00"}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidDateFormatsAndMissingOffset() throws Exception {
        postJson(VALID_REQUEST.replace("2026-12-29T12:00:00+02:00", "tomorrow"))
                .andExpect(status().isBadRequest());
        postJson(VALID_REQUEST.replace("2026-12-29T12:00:00+02:00", "2026-12-29T12:00:00"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mapsApplicationAndExternalFailuresToTheirHttpStatuses() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            throw new RouteNotFoundException("not found");
        }).when(routeForecastService).forecastRoute(any(), any(), any());
        postJson(VALID_REQUEST).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        org.mockito.Mockito.doAnswer(invocation -> {
            throw new RouteForecastException("private detail");
        }).when(routeForecastService).forecastRoute(any(), any(), any());
        postJson(VALID_REQUEST).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("The route forecast could not be completed for this request."));

        org.mockito.Mockito.doAnswer(invocation -> {
            throw new ExternalServiceException("private response body",
                    ExternalServiceException.Kind.INVALID_RESPONSE);
        }).when(routeForecastService).forecastRoute(any(), any(), any());
        postJson(VALID_REQUEST).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("An external service returned an invalid response."));

        org.mockito.Mockito.doAnswer(invocation -> {
            throw new ExternalServiceException("secret", ExternalServiceException.Kind.UNAVAILABLE);
        }).when(routeForecastService).forecastRoute(any(), any(), any());
        postJson(VALID_REQUEST).andExpect(status().isServiceUnavailable());

        org.mockito.Mockito.doAnswer(invocation -> {
            throw new ExternalServiceException("secret", ExternalServiceException.Kind.TIMEOUT);
        }).when(routeForecastService).forecastRoute(any(), any(), any());
        postJson(VALID_REQUEST).andExpect(status().isGatewayTimeout());

        org.mockito.Mockito.doAnswer(invocation -> {
            throw new IllegalStateException("private implementation detail");
        }).when(routeForecastService).forecastRoute(any(), any(), any());
        postJson(VALID_REQUEST)
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected internal error occurred."));
    }

    @Test
    void returnsHttp200WhenSomePointWeatherIsUnavailable() throws Exception {
        RouteForecastResult partial = partialResult();
        when(routeForecastService.forecastRoute(any(), any(), any())).thenReturn(partial);

        postJson(VALID_REQUEST)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallRisk").value("UNKNOWN"))
                .andExpect(jsonPath("$.weatherDataComplete").value(false))
                .andExpect(jsonPath("$.controlPoints[0].weather").doesNotExist())
                .andExpect(jsonPath("$.controlPoints[0].forecastTime").doesNotExist())
                .andExpect(jsonPath("$.controlPoints[0].riskReasons[0]").value("WEATHER_DATA_UNAVAILABLE"));
    }

    private org.springframework.test.web.servlet.ResultActions postJson(String content) throws Exception {
        return mockMvc.perform(post("/api/routes/forecast")
                .contentType(MediaType.APPLICATION_JSON)
                .content(content));
    }

    private RouteForecastResult safeResult() {
        GeoPoint start = new GeoPoint(49.0, 24.0);
        GeoPoint bend = new GeoPoint(49.1, 24.0);
        GeoPoint finish = new GeoPoint(49.1, 24.1);
        TrackPoint first = new TrackPoint(start, 0.0, 0.0);
        TrackPoint last = new TrackPoint(finish, 20_000.0, 1_200.0);
        Route route = new Route(20_000.0, 1_200.0, List.of(start, bend, finish), List.of(first, last));
        WeatherSnapshot weather = safeWeather();
        List<RoutePointForecast> forecasts = List.of(
                new RoutePointForecast(first, DEPARTURE, weather, new RiskAssessment(RiskLevel.SAFE, List.of())),
                new RoutePointForecast(last, DEPARTURE.plusSeconds(1_200), weather,
                        new RiskAssessment(RiskLevel.SAFE, List.of())));
        return new RouteForecastResult(
                route, DEPARTURE, DEPARTURE.plusSeconds(1_200), forecasts,
                List.of(new RouteRiskSegment(0, 1, RiskLevel.SAFE, List.of())),
                RiskLevel.SAFE,
                Map.of(RiskLevel.SAFE, 2, RiskLevel.WARNING, 0, RiskLevel.DANGER, 0, RiskLevel.UNKNOWN, 0),
                true);
    }

    private RouteForecastResult partialResult() {
        RouteForecastResult safe = safeResult();
        RoutePointForecast first = new RoutePointForecast(
                safe.route().controlPoints().getFirst(), DEPARTURE, null,
                new RiskAssessment(RiskLevel.UNKNOWN, List.of(RiskReason.WEATHER_DATA_UNAVAILABLE)));
        List<RoutePointForecast> points = List.of(first, safe.pointForecasts().getLast());
        return new RouteForecastResult(
                safe.route(), DEPARTURE, safe.destinationArrivalTime(), points,
                List.of(new RouteRiskSegment(0, 1, RiskLevel.UNKNOWN,
                        List.of(RiskReason.WEATHER_DATA_UNAVAILABLE))),
                RiskLevel.UNKNOWN,
                Map.of(RiskLevel.SAFE, 1, RiskLevel.WARNING, 0, RiskLevel.DANGER, 0, RiskLevel.UNKNOWN, 1),
                false);
    }

    private WeatherSnapshot safeWeather() {
        return new WeatherSnapshot(10.0, 0.0, 0.0, 10.0, 20.0, 10_000.0, DEPARTURE);
    }
}
