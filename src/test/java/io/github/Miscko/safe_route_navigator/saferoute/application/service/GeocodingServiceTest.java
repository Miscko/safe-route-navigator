package io.github.Miscko.safe_route_navigator.saferoute.application.service;

import io.github.Miscko.safe_route_navigator.saferoute.application.port.GeocodingProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GeocodingServiceTest {

    private GeocodingProvider provider;
    private GeocodingService service;

    @BeforeEach
    void setUp() {
        provider = mock(GeocodingProvider.class);
        service = new GeocodingService(provider);
    }

    @Test
    void trimsQueryAndReturnsProviderResultsInOriginalOrder() {
        List<PlaceSuggestion> results = List.of(
                new PlaceSuggestion("Львів", "Львів, Україна",
                        new GeoPoint(49.8397, 24.0297), "Україна", "UA", "Львівська область"),
                new PlaceSuggestion("Львів", "Львів, Польща",
                        new GeoPoint(50.0, 20.0), "Польща", "PL", "Малопольське"));
        when(provider.search("Львів центр", 5, "uk")).thenReturn(results);

        assertEquals(results, service.search("  Львів центр  ", 5, " uk "));
        verify(provider).search("Львів центр", 5, "uk");
    }

    @Test
    void acceptsBoundariesAndEmptyResultList() {
        when(provider.search("AB", 1, "uk")).thenReturn(List.of());
        assertEquals(List.of(), service.search("AB", 1, "uk"));

        when(provider.search("x".repeat(150), 10, "en")).thenReturn(List.of());
        assertEquals(List.of(), service.search("x".repeat(150), 10, "en"));
    }

    @Test
    void rejectsInvalidQueryLimitAndLanguageBeforeCallingProvider() {
        assertThrows(IllegalArgumentException.class, () -> service.search(null, 5, "uk"));
        assertThrows(IllegalArgumentException.class, () -> service.search("  ", 5, "uk"));
        assertThrows(IllegalArgumentException.class, () -> service.search("x", 5, "uk"));
        assertThrows(IllegalArgumentException.class, () -> service.search("x".repeat(151), 5, "uk"));
        assertThrows(IllegalArgumentException.class, () -> service.search("Львів", 0, "uk"));
        assertThrows(IllegalArgumentException.class, () -> service.search("Львів", 11, "uk"));
        assertThrows(IllegalArgumentException.class, () -> service.search("Львів", 5, " "));
        verify(provider, never()).search(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }
}
