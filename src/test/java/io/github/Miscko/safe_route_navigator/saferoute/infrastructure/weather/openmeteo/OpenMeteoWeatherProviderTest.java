package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenMeteoWeatherProviderTest {

    private static final String BASE_URL = "https://api.open-meteo.com";
    private static final String HOURLY =
            "temperature_2m,precipitation,snowfall,wind_speed_10m,wind_gusts_10m,visibility";
    private static final Instant ARRIVAL_TIME = Instant.parse("2026-04-10T10:17:00Z");
    private static final Instant FORECAST_TIME = Instant.parse("2026-04-10T11:00:00Z");

    @Test
    void sendsGetWithCoordinatesUnitsAndMinimalUtcDateRange() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andExpect(method(GET))
                .andExpect(queryParam("latitude", org.hamcrest.Matchers.equalTo("49.8397")))
                .andExpect(queryParam("longitude", org.hamcrest.Matchers.equalTo("24.0311")))
                .andExpect(queryParam("hourly", org.hamcrest.Matchers.equalTo(HOURLY)))
                .andExpect(queryParam("timezone", org.hamcrest.Matchers.equalTo("GMT")))
                .andExpect(queryParam("timeformat", org.hamcrest.Matchers.equalTo("unixtime")))
                .andExpect(queryParam("temperature_unit", org.hamcrest.Matchers.equalTo("celsius")))
                .andExpect(queryParam("wind_speed_unit", org.hamcrest.Matchers.equalTo("kmh")))
                .andExpect(queryParam("precipitation_unit", org.hamcrest.Matchers.equalTo("mm")))
                .andExpect(queryParam("start_date", org.hamcrest.Matchers.equalTo("2026-04-10")))
                .andExpect(queryParam("end_date", org.hamcrest.Matchers.equalTo("2026-04-10")))
                .andRespond(withSuccess(responseJson(), MediaType.APPLICATION_JSON));

        var weather = provider(builder).getForecast(new GeoPoint(49.8397, 24.0311), ARRIVAL_TIME);

        server.verify();
        assertEquals(11.0, weather.temperatureCelsius());
        assertEquals(1.2, weather.precipitationMmPerHour());
        assertEquals(0.1, weather.snowfallCmPerHour());
        assertEquals(6.0, weather.windSpeedKmh());
        assertEquals(9.0, weather.windGustKmh());
        assertEquals(9_000.0, weather.visibilityMeters());
        assertEquals(FORECAST_TIME, weather.forecastTime());
    }

    @Test
    void requestsFollowingUtcDateWhenRoundingAcrossMidnight() {
        Instant arrival = Instant.parse("2026-04-10T23:50:00Z");
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andExpect(queryParam("start_date", org.hamcrest.Matchers.equalTo("2026-04-11")))
                .andExpect(queryParam("end_date", org.hamcrest.Matchers.equalTo("2026-04-11")))
                .andRespond(withSuccess(responseJson(Instant.parse("2026-04-11T00:00:00Z")),
                        MediaType.APPLICATION_JSON));

        var weather = provider(builder).getForecast(new GeoPoint(49.0, 24.0), arrival);

        server.verify();
        assertEquals(Instant.parse("2026-04-11T00:00:00Z"), weather.forecastTime());
    }

    @Test
    void mapsMissingWeatherValuesWithoutInventingZeros() {
        String json = responseJson().replace(
                "\"precipitation\":[0.0,1.2]",
                "\"precipitation\":[0.0,null]");
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        var weather = provider(builder).getForecast(
                new GeoPoint(49.8397, 24.0311), ARRIVAL_TIME);

        server.verify();
        assertNull(weather.precipitationMmPerHour());
    }

    @Test
    void turnsHttp400429And5xxIntoExplicitProviderErrors() {
        assertHttpFailure(BAD_REQUEST, 400);
        assertHttpFailure(TOO_MANY_REQUESTS, 429);
        assertHttpFailure(SERVICE_UNAVAILABLE, 503);
    }

    @Test
    void rejectsEmptyAndMalformedResponses() {
        RestClient.Builder emptyBuilder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer emptyServer = MockRestServiceServer.bindTo(emptyBuilder).build();
        emptyServer.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThrows(WeatherProviderException.class,
                () -> provider(emptyBuilder).getForecast(new GeoPoint(49.0, 24.0), ARRIVAL_TIME));
        emptyServer.verify();

        RestClient.Builder malformedBuilder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer malformedServer = MockRestServiceServer.bindTo(malformedBuilder).build();
        malformedServer.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andRespond(withSuccess("{invalid-json", MediaType.APPLICATION_JSON));
        assertThrows(WeatherProviderException.class,
                () -> provider(malformedBuilder).getForecast(
                        new GeoPoint(49.0, 24.0), ARRIVAL_TIME));
        malformedServer.verify();
    }

    @Test
    void reportsConnectionTimeoutWithoutLeakingRequestDetails() {
        RestClient restClient = RestClient.builder()
                .requestFactory((uri, method) -> {
                    throw new java.io.IOException("simulated connection timeout");
                })
                .baseUrl(BASE_URL)
                .build();
        OpenMeteoWeatherProvider provider =
                new OpenMeteoWeatherProvider(restClient, new OpenMeteoWeatherMapper());

        WeatherProviderException exception = assertThrows(WeatherProviderException.class,
                () -> provider.getForecast(new GeoPoint(49.0, 24.0), ARRIVAL_TIME));

        assertEquals("Не вдалося отримати або десеріалізувати прогноз Open-Meteo",
                exception.getMessage());
    }

    @Test
    void reportsWhenRequestedHourIsOutsideForecastHorizon() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andRespond(withSuccess(responseJson(
                        Instant.parse("2026-04-10T09:00:00Z")), MediaType.APPLICATION_JSON));

        WeatherProviderException exception = assertThrows(WeatherProviderException.class,
                () -> provider(builder).getForecast(
                        new GeoPoint(49.0, 24.0), ARRIVAL_TIME));

        server.verify();
        assertEquals(
                "Запитана година відсутня в доступному горизонті прогнозу Open-Meteo",
                exception.getMessage());
    }

    @Test
    void doesNotIncludeResponseBodyInHttpErrors() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andRespond(withStatus(BAD_REQUEST)
                        .body("body must not be copied to exception"));

        WeatherProviderException exception = assertThrows(WeatherProviderException.class,
                () -> provider(builder).getForecast(
                        new GeoPoint(49.0, 24.0), ARRIVAL_TIME));

        server.verify();
        assertEquals("Open-Meteo повернув HTTP 400", exception.getMessage());
    }

    private void assertHttpFailure(org.springframework.http.HttpStatus status, int code) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/forecast?")))
                .andRespond(withStatus(status));

        WeatherProviderException exception = assertThrows(WeatherProviderException.class,
                () -> provider(builder).getForecast(new GeoPoint(49.0, 24.0), ARRIVAL_TIME));

        server.verify();
        assertEquals("Open-Meteo повернув HTTP " + code, exception.getMessage());
    }

    private OpenMeteoWeatherProvider provider(RestClient.Builder builder) {
        return new OpenMeteoWeatherProvider(builder.build(), new OpenMeteoWeatherMapper());
    }

    private String responseJson() {
        return responseJson(FORECAST_TIME.minus(Duration.ofHours(1)));
    }

    private String responseJson(Instant firstHour) {
        long first = firstHour.getEpochSecond();
        return """
                {
                  "hourly_units": {
                    "temperature_2m":"°C", "precipitation":"mm", "snowfall":"cm",
                    "wind_speed_10m":"km/h", "wind_gusts_10m":"km/h", "visibility":"m"
                  },
                  "hourly": {
                    "time":[%d,%d],
                    "temperature_2m":[10.0,11.0],
                    "precipitation":[0.0,1.2],
                    "snowfall":[0.0,0.1],
                    "wind_speed_10m":[5.0,6.0],
                    "wind_gusts_10m":[8.0,9.0],
                    "visibility":[10000.0,9000.0]
                  }
                }
                """.formatted(first, first + 3_600);
    }
}
