package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence;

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
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Integration hook for a separately provisioned PostgreSQL test database. */
@SpringBootTest
@ActiveProfiles("postgres-it")
@EnabledIfSystemProperty(named = "route.persistence.integration", matches = "true")
class ExternalPostgresProfileTest {

    @Autowired
    private Flyway flyway;

    @Autowired
    private RouteHistoryService historyService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void appliesMigrationAndPersistsNullWeatherAndSupportsDelete() {
        assertEquals("1", flyway.info().current().getVersion().getVersion());
        long countBefore = historyService.findPage(0, 100).totalElements();
        UUID id = historyService.save(forecast());
        var stored = historyService.findById(id).orElseThrow();
        assertNull(stored.points().getFirst().weather());
        assertEquals(countBefore + 1, historyService.findPage(0, 100).totalElements());
        assertTrue(historyService.deleteById(id));
        assertTrue(historyService.findById(id).isEmpty());
    }

    @Test
    void rollsBackAHistorySaveWithItsControlPoints() {
        UUID[] rolledBackId = new UUID[1];
        assertThrows(DeliberateRollback.class, () -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> {
                    rolledBackId[0] = historyService.save(forecast());
                    throw new DeliberateRollback();
                }));
        assertTrue(historyService.findById(rolledBackId[0]).isEmpty());
    }

    @SuppressWarnings("serial")
    private static final class DeliberateRollback extends RuntimeException {
    }

    private RouteForecastResult forecast() {
        Instant departure = Instant.parse("2026-12-30T10:00:00Z");
        GeoPoint start = new GeoPoint(49.0, 24.0);
        GeoPoint finish = new GeoPoint(49.1, 24.1);
        TrackPoint first = new TrackPoint(start, 0, 0);
        TrackPoint last = new TrackPoint(finish, 1000, 600);
        Route route = new Route(1000, 600, List.of(start, finish), List.of(first, last));
        WeatherSnapshot weather = new WeatherSnapshot(12.5, null, 0.0, 10.0, 15.0, 9000.0,
                Instant.parse("2026-12-30T12:00:00Z"));
        List<RoutePointForecast> points = List.of(
                new RoutePointForecast(first, departure, null,
                        new RiskAssessment(RiskLevel.UNKNOWN, List.of(RiskReason.WEATHER_DATA_UNAVAILABLE))),
                new RoutePointForecast(last, departure.plusSeconds(600), weather,
                        new RiskAssessment(RiskLevel.SAFE, List.of())));
        return new RouteForecastResult(
                route, departure, departure.plusSeconds(600), points,
                List.of(new RouteRiskSegment(0, 1, RiskLevel.UNKNOWN,
                        List.of(RiskReason.WEATHER_DATA_UNAVAILABLE))),
                RiskLevel.UNKNOWN,
                Map.of(RiskLevel.SAFE, 1, RiskLevel.WARNING, 0,
                        RiskLevel.DANGER, 0, RiskLevel.UNKNOWN, 1),
                false);
    }
}
