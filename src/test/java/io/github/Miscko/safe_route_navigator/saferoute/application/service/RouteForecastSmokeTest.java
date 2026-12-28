package io.github.Miscko.safe_route_navigator.saferoute.application.service;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RouteForecastResult;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.RoutePointForecast;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.time.Instant;

/** Ручна end-to-end перевірка; у звичайному наборі тестів пропускається. */
@SpringBootTest
class RouteForecastSmokeTest {

    @Autowired
    private RouteForecastService routeForecastService;

    @Test
    @EnabledIfSystemProperty(named = "route.forecast.smoke", matches = "true")
    void forecastsLvivToTernopilRoute() {
        Instant departureTime = Instant.now().plus(Duration.ofMinutes(5));
        RouteForecastResult result = routeForecastService.forecastRoute(
                new GeoPoint(49.8397, 24.0311),
                new GeoPoint(49.5535, 25.5948),
                departureTime);

        System.out.printf(
                "Route: distance=%.0f m, duration=%.0f s, control points=%d, overall risk=%s%n",
                result.route().distanceMeters(),
                result.route().durationSeconds(),
                result.route().controlPoints().size(),
                result.overallRiskLevel());
        for (int i = 0; i < result.pointForecasts().size(); i++) {
            RoutePointForecast forecast = result.pointForecasts().get(i);
            var weather = forecast.weather();
            System.out.printf(
                    "Point %d: arrival=%s, temperature=%s °C, precipitation=%s mm, "
                            + "snowfall=%s cm, wind=%s km/h, gusts=%s km/h, visibility=%s m, "
                            + "risk=%s, reasons=%s%n",
                    i,
                    forecast.arrivalTime(),
                    weather == null ? null : weather.temperatureCelsius(),
                    weather == null ? null : weather.precipitationMmPerHour(),
                    weather == null ? null : weather.snowfallCmPerHour(),
                    weather == null ? null : weather.windSpeedKmh(),
                    weather == null ? null : weather.windGustKmh(),
                    weather == null ? null : weather.visibilityMeters(),
                    forecast.riskAssessment().level(),
                    forecast.riskAssessment().reasons());
        }
    }
}
