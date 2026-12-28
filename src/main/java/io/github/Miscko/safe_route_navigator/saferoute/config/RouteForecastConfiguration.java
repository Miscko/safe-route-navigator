package io.github.Miscko.safe_route_navigator.saferoute.config;

import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteProvider;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.WeatherProvider;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.RouteForecastService;
import io.github.Miscko.safe_route_navigator.saferoute.domain.service.RiskScoringEngine;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

/** Налаштування оркестрації прогнозу та життєвого циклу virtual-thread executor. */
@Configuration
public class RouteForecastConfiguration {

    @Bean
    Clock routeForecastClock() {
        return Clock.systemUTC();
    }

    @Bean(name = "routeForecastExecutor", destroyMethod = "close")
    ExecutorService routeForecastExecutor() {
        return Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name("route-weather-", 0).factory());
    }

    @Bean
    Semaphore weatherRequestSemaphore(
            @Value("${route.forecast.weather-concurrency:4}") int weatherConcurrency) {
        if (weatherConcurrency < 1) {
            throw new IllegalArgumentException("Ліміт паралельних погодних запитів має бути додатним");
        }
        return new Semaphore(weatherConcurrency, true);
    }

    @Bean
    RiskScoringEngine riskScoringEngine() {
        return new RiskScoringEngine();
    }

    @Bean
    RouteForecastService routeForecastService(
            RouteProvider routeProvider,
            WeatherProvider weatherProvider,
            RiskScoringEngine riskScoringEngine,
            Clock routeForecastClock,
            @Qualifier("routeForecastExecutor") ExecutorService weatherExecutor,
            Semaphore weatherRequestSemaphore,
            @Value("${route.forecast.max-control-points:100}") int maxControlPoints) {
        return new RouteForecastService(
                routeProvider,
                weatherProvider,
                riskScoringEngine,
                routeForecastClock,
                weatherExecutor,
                weatherRequestSemaphore,
                maxControlPoints);
    }
}
