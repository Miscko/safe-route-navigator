package io.github.Miscko.safe_route_navigator.saferoute.application.service;

import io.github.Miscko.safe_route_navigator.saferoute.application.model.RouteHistoryPage;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteHistoryRepository;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RouteHistoryServiceTest {

    private final RouteHistoryRepository repository = mock(RouteHistoryRepository.class);
    private final RouteHistoryService service = new RouteHistoryService(repository);

    @Test
    void delegatesSaveAndHistoryQueries() {
        UUID id = UUID.randomUUID();
        RouteForecastResult forecast = mock(RouteForecastResult.class);
        RouteHistory history = mock(RouteHistory.class);
        RouteHistoryPage page = new RouteHistoryPage(List.of(history), 1, 10, 11);
        when(repository.save(forecast)).thenReturn(id);
        when(repository.findPage(1, 10)).thenReturn(page);
        when(repository.findById(id)).thenReturn(Optional.of(history));
        when(repository.deleteById(id)).thenReturn(true);

        assertEquals(id, service.save(forecast));
        assertEquals(page, service.findPage(1, 10));
        assertEquals(Optional.of(history), service.findById(id));
        assertTrue(service.deleteById(id));

        verify(repository).save(forecast);
        verify(repository).findPage(1, 10);
        verify(repository).findById(id);
        verify(repository).deleteById(id);
    }

    @Test
    void rejectsInvalidPagingAndNullInputs() {
        assertThrows(IllegalArgumentException.class, () -> service.save(null));
        assertThrows(IllegalArgumentException.class, () -> service.findPage(-1, 20));
        assertThrows(IllegalArgumentException.class, () -> service.findPage(0, 0));
        assertThrows(IllegalArgumentException.class, () -> service.findPage(0, 101));
        assertThrows(IllegalArgumentException.class, () -> service.findById(null));
        assertThrows(IllegalArgumentException.class, () -> service.deleteById(null));
    }

    @Test
    void returnsFalseForUnknownDelete() {
        UUID id = UUID.randomUUID();
        when(repository.deleteById(id)).thenReturn(false);
        assertFalse(service.deleteById(id));
    }
}
