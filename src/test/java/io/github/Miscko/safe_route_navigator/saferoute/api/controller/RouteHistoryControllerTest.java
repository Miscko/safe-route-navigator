package io.github.Miscko.safe_route_navigator.saferoute.api.controller;

import io.github.Miscko.safe_route_navigator.saferoute.api.exception.GlobalExceptionHandler;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteHistoryNotFoundException;
import io.github.Miscko.safe_route_navigator.saferoute.application.model.RouteHistoryPage;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteHistoryService;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RiskLevel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RouteHistoryController.class)
@ContextConfiguration(classes = {RouteHistoryController.class, GlobalExceptionHandler.class})
class RouteHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RouteHistoryService historyService;

    @Test
    void returnsPagedSummariesWithNewestFirstContract() throws Exception {
        RouteHistory history = history(UUID.randomUUID());
        when(historyService.findPage(0, 20)).thenReturn(new RouteHistoryPage(List.of(history), 0, 20, 1));

        mockMvc.perform(get("/api/route-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(history.id().toString()))
                .andExpect(jsonPath("$.items[0].overallRiskLevel").value("UNKNOWN"));
    }

    @Test
    void returnsHistoricalDetailAnd404ForMissingRoute() throws Exception {
        UUID id = UUID.randomUUID();
        when(historyService.findById(id)).thenReturn(Optional.of(history(id)));

        mockMvc.perform(get("/api/route-history/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.forecastStatus").value("SAVED_HISTORICAL_FORECAST"))
                .andExpect(jsonPath("$.points").isArray())
                .andExpect(jsonPath("$.points.length()").value(0));

        UUID missingId = UUID.randomUUID();
        when(historyService.findById(missingId)).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/route-history/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void validatesPageSizeAndUuidAndDeletesWithNoContent() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            throw new IllegalArgumentException("Invalid pagination");
        }).when(historyService).findPage(-1, 20);
        org.mockito.Mockito.doAnswer(invocation -> {
            throw new IllegalArgumentException("Invalid pagination");
        }).when(historyService).findPage(0, 101);

        mockMvc.perform(get("/api/route-history").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/route-history").param("size", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/route-history/not-a-uuid"))
                .andExpect(status().isBadRequest());

        UUID id = UUID.randomUUID();
        when(historyService.deleteById(id)).thenReturn(true);
        mockMvc.perform(delete("/api/route-history/{id}", id))
                .andExpect(status().isNoContent());
        UUID missing = UUID.randomUUID();
        when(historyService.deleteById(missing)).thenReturn(false);
        mockMvc.perform(delete("/api/route-history/{id}", missing))
                .andExpect(status().isNotFound());
    }

    private RouteHistory history(UUID id) {
        return new RouteHistory(
                id,
                new GeoPoint(49.0, 24.0),
                new GeoPoint(49.1, 24.1),
                Instant.parse("2026-12-30T09:00:00Z"),
                Instant.parse("2026-12-30T10:00:00Z"),
                Instant.parse("2026-12-30T11:00:00Z"),
                1000,
                3600,
                RiskLevel.UNKNOWN,
                false,
                List.of());
    }
}
