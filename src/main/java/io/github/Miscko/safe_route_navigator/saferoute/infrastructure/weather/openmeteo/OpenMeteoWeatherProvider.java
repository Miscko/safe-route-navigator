package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.WeatherProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.ResourceAccessException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Адаптер погодинного прогнозу Open-Meteo Forecast API. */
public final class OpenMeteoWeatherProvider implements WeatherProvider {

    private static final String FORECAST_PATH = "/v1/forecast";
    private static final String HOURLY_FIELDS =
            "temperature_2m,precipitation,snowfall,wind_speed_10m,wind_gusts_10m,visibility";
    private static final DateTimeFormatter UTC_DATE_FORMAT =
            DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);

    private final RestClient restClient;
    private final OpenMeteoWeatherMapper mapper;

    public OpenMeteoWeatherProvider(RestClient restClient, OpenMeteoWeatherMapper mapper) {
        if (restClient == null || mapper == null) {
            throw new IllegalArgumentException("RestClient та OpenMeteoWeatherMapper є обов'язковими");
        }
        this.restClient = restClient;
        this.mapper = mapper;
    }

    @Override
    public WeatherSnapshot getForecast(GeoPoint point, Instant arrivalTime) {
        if (point == null || arrivalTime == null) {
            throw new IllegalArgumentException("Географічна точка та час прибуття є обов'язковими");
        }

        Instant forecastTime = mapper.roundUpToHour(arrivalTime);
        String forecastDate = UTC_DATE_FORMAT.format(forecastTime);
        OpenMeteoResponse response;
        try {
            response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(FORECAST_PATH)
                            .queryParam("latitude", point.latitude())
                            .queryParam("longitude", point.longitude())
                            .queryParam("hourly", HOURLY_FIELDS)
                            .queryParam("timezone", "GMT")
                            .queryParam("timeformat", "unixtime")
                            .queryParam("temperature_unit", "celsius")
                            .queryParam("wind_speed_unit", "kmh")
                            .queryParam("precipitation_unit", "mm")
                            .queryParam("start_date", forecastDate)
                            .queryParam("end_date", forecastDate)
                            .build())
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, responseStatus) -> {
                        int status = responseStatus.getStatusCode().value();
                        ExternalServiceException.Kind kind = status == 429 || status == 401 || status == 403
                                || status >= 500
                                ? ExternalServiceException.Kind.UNAVAILABLE
                                : ExternalServiceException.Kind.INVALID_RESPONSE;
                        throw new WeatherProviderException(
                                "Open-Meteo повернув HTTP " + status, kind);
                    })
                    .body(OpenMeteoResponse.class);
        } catch (WeatherProviderException exception) {
            throw exception;
        } catch (ResourceAccessException exception) {
            ExternalServiceException.Kind kind = hasTimeoutCause(exception)
                    ? ExternalServiceException.Kind.TIMEOUT
                    : ExternalServiceException.Kind.UNAVAILABLE;
            throw new WeatherProviderException(
                    "Не вдалося отримати або десеріалізувати прогноз Open-Meteo", kind, exception);
        } catch (RestClientException exception) {
            throw new WeatherProviderException(
                    "Open-Meteo повернув некоректну відповідь",
                    ExternalServiceException.Kind.INVALID_RESPONSE,
                    exception);
        }
        return mapper.map(response, arrivalTime);
    }

    private boolean hasTimeoutCause(Throwable failure) {
        for (Throwable cause = failure; cause != null && cause != cause.getCause(); cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
