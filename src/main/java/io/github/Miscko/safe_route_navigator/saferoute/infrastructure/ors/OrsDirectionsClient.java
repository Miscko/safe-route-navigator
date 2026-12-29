package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.application.exception.RouteNotFoundException;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.ResourceAccessException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;

/**
 * Інфраструктурний адаптер Directions API OpenRouteService.
 * API-ключ передається лише в заголовку Authorization.
 */
public final class OrsDirectionsClient implements RouteProvider {

    private static final String DIRECTIONS_PATH = "/v2/directions/driving-car/geojson";

    private final RestClient restClient;
    private final String apiKey;
    private final OrsRouteMapper routeMapper;

    public OrsDirectionsClient(RestClient restClient, String apiKey, OrsRouteMapper routeMapper) {
        if (restClient == null || routeMapper == null) {
            throw new IllegalArgumentException("RestClient та OrsRouteMapper є обов'язковими");
        }
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.routeMapper = routeMapper;
    }

    /**
     * Запитує автомобільний маршрут та повертає доменну модель.
     *
     * @throws IllegalArgumentException якщо початок або кінець null
     * @throws OpenRouteServiceException якщо немає ключа, API повертає помилку
     *                                   або відповідь неповна чи некоректна
     */
    @Override
    public Route getDrivingRoute(GeoPoint start, GeoPoint end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Початок та кінець маршруту є обов'язковими");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new OpenRouteServiceException(
                    "Не задано змінну середовища ORS_API_KEY", ExternalServiceException.Kind.UNAVAILABLE);
        }

        OrsDirectionsResponse response;
        try {
            response = restClient.post()
                    .uri(DIRECTIONS_PATH)
                    .header("Authorization", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.parseMediaType("application/geo+json"))
                    .body(new DirectionsRequest(List.of(
                            List.of(start.longitude(), start.latitude()),
                            List.of(end.longitude(), end.latitude())), true))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, apiResponse) -> {
                        int status = apiResponse.getStatusCode().value();
                        if (status == 404) {
                            throw new RouteNotFoundException("Маршрут між заданими координатами не знайдено");
                        }
                        ExternalServiceException.Kind kind = status == 429 || status == 401 || status == 403
                                || status >= 500
                                ? ExternalServiceException.Kind.UNAVAILABLE
                                : ExternalServiceException.Kind.INVALID_RESPONSE;
                        throw new OpenRouteServiceException(
                                "OpenRouteService повернув HTTP " + status, kind);
                    })
                    .body(OrsDirectionsResponse.class);
        } catch (OpenRouteServiceException exception) {
            throw exception;
        } catch (ResourceAccessException exception) {
            ExternalServiceException.Kind kind = hasTimeoutCause(exception)
                    ? ExternalServiceException.Kind.TIMEOUT
                    : ExternalServiceException.Kind.UNAVAILABLE;
            throw new OpenRouteServiceException(
                    "Не вдалося отримати відповідь від OpenRouteService", kind, exception);
        } catch (RestClientException exception) {
            throw new OpenRouteServiceException(
                    "OpenRouteService повернув некоректну відповідь",
                    ExternalServiceException.Kind.INVALID_RESPONSE,
                    exception);
        }

        return routeMapper.toDomain(response);
    }

    private record DirectionsRequest(List<List<Double>> coordinates, boolean instructions) {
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
