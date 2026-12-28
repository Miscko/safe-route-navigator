package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

import io.github.Miscko.safe_route_navigator.saferoute.config.OpenRouteServiceConfiguration;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import io.github.Miscko.safe_route_navigator.saferoute.domain.service.RouteSampler;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors.OrsRouteMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Окремий ручний smoke test; запускається лише з -Dors.smoke=true. */
class OpenRouteServiceSmokeTest {

    @Test
    @EnabledIfSystemProperty(named = "ors.smoke", matches = "true")
    void fetchesLvivToTernopilRouteFromLiveApi() {
        Route route = new OrsDirectionsClient(
                RestClient.builder()
                        .baseUrl(OpenRouteServiceConfiguration.BASE_URL)
                        .build(),
                System.getenv("ORS_API_KEY"),
                new OrsRouteMapper(new RouteSampler()))
                .getDrivingRoute(
                        new GeoPoint(49.8397, 24.0311),
                        new GeoPoint(49.5535, 25.5948));

        assertTrue(route.distanceMeters() > 0.0);
        assertTrue(route.durationSeconds() > 0.0);
        assertTrue(route.geometryPoints().size() >= 2);
        assertTrue(route.controlPoints().size() >= 2);
        System.out.printf(
                "Route Lviv-Ternopil: distance=%.0f m, duration=%.0f s, geometry points=%d, control points=%d%n",
                route.distanceMeters(),
                route.durationSeconds(),
                route.geometryPoints().size(),
                route.controlPoints().size());
    }
}
