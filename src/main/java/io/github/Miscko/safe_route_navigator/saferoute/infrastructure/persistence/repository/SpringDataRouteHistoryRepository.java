package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.repository;

import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.entity.RouteHistoryEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Spring Data persistence API; list queries load only route headers. */
public interface SpringDataRouteHistoryRepository extends JpaRepository<RouteHistoryEntity, UUID> {

    @EntityGraph(attributePaths = "points")
    Optional<RouteHistoryEntity> findWithPointsById(UUID id);
}
