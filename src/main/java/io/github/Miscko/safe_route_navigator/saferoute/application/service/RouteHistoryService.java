package io.github.Miscko.safe_route_navigator.saferoute.application.service;

import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteHistoryRepository;
import io.github.Miscko.safe_route_navigator.saferoute.application.model.RouteHistoryPage;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Application use case для збереження та перегляду історії прогнозів. */
@Service
public class RouteHistoryService {

    private final RouteHistoryRepository repository;

    public RouteHistoryService(RouteHistoryRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("RouteHistoryRepository є обов'язковим");
        }
        this.repository = repository;
    }

    @Transactional
    public UUID save(RouteForecastResult forecast) {
        if (forecast == null) {
            throw new IllegalArgumentException("Результат прогнозування є обов'язковим");
        }
        return repository.save(forecast);
    }

    @Transactional(readOnly = true)
    public RouteHistoryPage findPage(int page, int size) {
        validatePage(page, size);
        return repository.findPage(page, size);
    }

    @Transactional(readOnly = true)
    public Optional<RouteHistory> findById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("ID історії є обов'язковим");
        }
        return repository.findById(id);
    }

    @Transactional
    public boolean deleteById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("ID історії є обов'язковим");
        }
        return repository.deleteById(id);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page має бути >= 0, size — від 1 до 100");
        }
    }
}
