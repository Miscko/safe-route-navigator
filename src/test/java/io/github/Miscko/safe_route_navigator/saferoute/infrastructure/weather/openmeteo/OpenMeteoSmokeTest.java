package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import io.github.Miscko.safe_route_navigator.saferoute.config.OpenMeteoConfiguration;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Окремий ручний smoke test; автоматично пропускається без weather.smoke=true. */
class OpenMeteoSmokeTest {

    @Test
    @EnabledIfSystemProperty(named = "weather.smoke", matches = "true")
    void fetchesForecastForCurrentDateAndDynamicFutureTime() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        RestClient restClient = RestClient.builder()
                .baseUrl(OpenMeteoConfiguration.BASE_URL)
                .requestFactory(requestFactory)
                .build();
        Instant arrivalTime = Instant.now().plus(Duration.ofHours(2));

        var weather = new OpenMeteoWeatherProvider(
                restClient, new OpenMeteoWeatherMapper())
                .getForecast(new GeoPoint(49.8397, 24.0311), arrivalTime);

        assertNotNull(weather.forecastTime());
        System.out.printf(
                "Open-Meteo forecast: requested arrival=%s, selected forecast=%s, "
                        + "temperature=%s °C, precipitation=%s mm, snowfall=%s cm, "
                        + "wind=%s km/h, gusts=%s km/h, visibility=%s m%n",
                arrivalTime,
                weather.forecastTime(),
                weather.temperatureCelsius(),
                weather.precipitationMmPerHour(),
                weather.snowfallCmPerHour(),
                weather.windSpeedKmh(),
                weather.windGustKmh(),
                weather.visibilityMeters());
    }
}
