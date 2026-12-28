package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

import io.github.Miscko.safe_route_navigator.saferoute.application.port.RouteProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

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
            throw new OpenRouteServiceException("Не задано змінну середовища ORS_API_KEY");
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
                        throw new OpenRouteServiceException(
                                "OpenRouteService повернув HTTP " + apiResponse.getStatusCode().value());
                    })
                    .body(OrsDirectionsResponse.class);
        } catch (OpenRouteServiceException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new OpenRouteServiceException(
                    "Не вдалося виконати запит або прочитати відповідь OpenRouteService");
        }

        return routeMapper.toDomain(response);
    }

    private record DirectionsRequest(List<List<Double>> coordinates, boolean instructions) {
    }
}
