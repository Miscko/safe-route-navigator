package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence;

import io.github.Miscko.safe_route_navigator.saferoute.application.model.RouteHistoryPage;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class RouteHistoryPostgresIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:18-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.open-in-view", () -> "false");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private RouteHistoryService historyService;

    @Autowired
    private Flyway flyway;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void appliesPostgresFlywayMigrationAndPersistsNullableWeather() {
        assertNotNull(flyway.info().current());
        assertEquals("1", flyway.info().current().getVersion().getVersion());

        UUID id = historyService.save(forecastWithUnavailableWeather());
        var stored = historyService.findById(id).orElseThrow();
        assertEquals(2, stored.points().size());
        assertNull(stored.points().getFirst().weather());
        assertEquals(RiskLevel.UNKNOWN, stored.points().getFirst().riskAssessment().level());
        assertEquals(RiskReason.WEATHER_DATA_UNAVAILABLE,
                stored.points().getFirst().riskAssessment().reasons().getFirst());
        assertEquals(12.5, stored.points().getLast().weather().temperatureCelsius());
        assertEquals(Instant.parse("2026-12-30T12:00:00Z"),
                stored.points().getLast().weather().forecastTime());
        assertTrue(historyService.deleteById(id));
        assertTrue(historyService.findById(id).isEmpty());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM route_history_points WHERE route_id = ?", Integer.class, id));
    }

    @Test
    void pagesAndOrdersByNewestAndRollsBackAnAtomicSave() {
        UUID firstId = historyService.save(forecastWithUnavailableWeather());
        UUID secondId = historyService.save(forecastWithUnavailableWeather());
        jdbcTemplate.update("UPDATE route_history SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.parse("2026-12-29T10:00:00Z")), firstId);
        jdbcTemplate.update("UPDATE route_history SET created_at = ? WHERE id = ?",
                java.sql.Timestamp.from(Instant.parse("2026-12-30T10:00:00Z")), secondId);
        RouteHistoryPage page = historyService.findPage(0, 1);
        assertEquals(1, page.items().size());
        assertEquals(2, page.totalElements());
        assertEquals(2, page.totalPages());
        assertEquals(secondId, page.items().getFirst().id());

        UUID[] rolledBackId = new UUID[1];
        assertThrows(DeliberateRollback.class, () -> new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> {
                    rolledBackId[0] = historyService.save(forecastWithUnavailableWeather());
                    throw new DeliberateRollback();
                }));
        assertTrue(historyService.findById(rolledBackId[0]).isEmpty());
        assertTrue(historyService.deleteById(firstId));
        assertTrue(historyService.deleteById(secondId));
    }

    @SuppressWarnings("serial")
    private static final class DeliberateRollback extends RuntimeException {
    }

    private RouteForecastResult forecastWithUnavailableWeather() {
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
                route,
                departure,
                departure.plusSeconds(600),
                points,
                List.of(new RouteRiskSegment(0, 1, RiskLevel.UNKNOWN,
                        List.of(RiskReason.WEATHER_DATA_UNAVAILABLE))),
                RiskLevel.UNKNOWN,
                Map.of(RiskLevel.SAFE, 1, RiskLevel.WARNING, 0,
                        RiskLevel.DANGER, 0, RiskLevel.UNKNOWN, 1),
                false);
    }
}
