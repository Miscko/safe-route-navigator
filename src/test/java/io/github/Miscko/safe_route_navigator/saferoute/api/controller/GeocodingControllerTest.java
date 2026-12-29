package io.github.Miscko.safe_route_navigator.saferoute.api.controller;

import io.github.Miscko.safe_route_navigator.saferoute.api.exception.GlobalExceptionHandler;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.GeocodingService;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GeocodingController.class)
@ContextConfiguration(classes = {GeocodingController.class, GlobalExceptionHandler.class})
class GeocodingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GeocodingService geocodingService;

    @Test
    void returnsSuggestionsWithDefaultLimitAndSupportedEnglishLanguagePreference() throws Exception {
        when(geocodingService.search("  Львів центр  ", 5, "en")).thenReturn(List.of(
                new PlaceSuggestion("Львів", "Львів, Львівська область, Україна",
                        new GeoPoint(49.8397, 24.0297), "Україна", "UA", "Львівська область"),
                new PlaceSuggestion("Львів", "Львів, Польща",
                        new GeoPoint(50.0, 20.0), "Польща", "PL", "Малопольське")));

        mockMvc.perform(get("/api/geocoding/search")
                        .param("query", "  Львів центр  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Львів"))
                .andExpect(jsonPath("$[0].displayName")
                        .value("Львів, Львівська область, Україна"))
                .andExpect(jsonPath("$[0].latitude").value(49.8397))
                .andExpect(jsonPath("$[0].longitude").value(24.0297))
                .andExpect(jsonPath("$[1].countryCode").value("PL"));
        verify(geocodingService).search("  Львів центр  ", 5, "en");
    }

    @Test
    void acceptsCustomLimitAndLanguageAndReturnsEmptyArray() throws Exception {
        when(geocodingService.search("Тернопіль", 3, "en")).thenReturn(List.of());

        mockMvc.perform(get("/api/geocoding/search")
                        .param("query", "Тернопіль")
                        .param("limit", "3")
                        .param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void returnsBadRequestForInvalidQueryLimitOrMissingQuery() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            throw new IllegalArgumentException("Invalid input");
        }).when(geocodingService).search(anyString(), org.mockito.ArgumentMatchers.anyInt(), anyString());

        mockMvc.perform(get("/api/geocoding/search").param("query", "a"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));

        mockMvc.perform(get("/api/geocoding/search").param("query", "Львів").param("limit", "0"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/geocoding/search")
                        .param("query", "Львів").param("limit", "invalid"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/geocoding/search"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/geocoding/search")
                        .param("query", "x".repeat(151)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mapsProviderAvailabilityAndInvalidResponseToProblemDetails() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            throw new ExternalServiceException(
                    "secret key or upstream body", ExternalServiceException.Kind.UNAVAILABLE);
        }).when(geocodingService).search(anyString(), eq(5), eq("en"));

        mockMvc.perform(get("/api/geocoding/search").param("query", "Львів"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail")
                        .value("A required external service is temporarily unavailable."));

        org.mockito.Mockito.doAnswer(invocation -> {
            throw new ExternalServiceException(
                    "private body", ExternalServiceException.Kind.INVALID_RESPONSE);
        }).when(geocodingService).search(anyString(), eq(5), eq("en"));
        mockMvc.perform(get("/api/geocoding/search").param("query", "Львів"))
                .andExpect(status().isBadGateway());

        org.mockito.Mockito.doAnswer(invocation -> {
            throw new ExternalServiceException(
                    "timeout detail", ExternalServiceException.Kind.TIMEOUT);
        }).when(geocodingService).search(anyString(), eq(5), eq("en"));
        mockMvc.perform(get("/api/geocoding/search").param("query", "Львів"))
                .andExpect(status().isGatewayTimeout());
    }
}
