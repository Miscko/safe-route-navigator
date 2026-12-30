package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.adapter;

import io.github.Miscko.safe_route_navigator.saferoute.application.model.RouteHistoryPage;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteHistoryRepository;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteHistory;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.entity.RouteHistoryEntity;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.mapper.RouteHistoryEntityMapper;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.repository.SpringDataRouteHistoryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Адаптер application-порту на базі Spring Data JPA. */
@Repository
public class JpaRouteHistoryRepository implements RouteHistoryRepository {

    private final SpringDataRouteHistoryRepository repository;
    private final RouteHistoryEntityMapper mapper;

    public JpaRouteHistoryRepository(
            SpringDataRouteHistoryRepository repository, RouteHistoryEntityMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public UUID save(RouteForecastResult forecast) {
        RouteHistoryEntity entity = mapper.toEntity(forecast, Instant.now());
        return repository.saveAndFlush(entity).getId();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RouteHistory> findById(UUID id) {
        return repository.findWithPointsById(id).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public RouteHistoryPage findPage(int page, int size) {
        Page<RouteHistoryEntity> result = repository.findAll(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return new RouteHistoryPage(
                result.getContent().stream().map(mapper::toSummaryDomain).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements());
    }

    @Override
    @Transactional
    public boolean deleteById(UUID id) {
        if (!repository.existsById(id)) {
            return false;
        }
        repository.deleteById(id);
        return true;
    }
}
