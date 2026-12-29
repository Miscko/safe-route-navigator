package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.application.port.GeocodingProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;

/** HTTP-адаптер пошуку місць у hosted Photon від HeiGIT. */
public final class PhotonGeocodingProvider implements GeocodingProvider {

    private static final String SEARCH_PATH = "/api";

    private final RestClient restClient;
    private final String apiKey;
    private final PhotonGeocodingMapper mapper;

    public PhotonGeocodingProvider(
            RestClient restClient, String apiKey, PhotonGeocodingMapper mapper) {
        if (restClient == null || mapper == null) {
            throw new IllegalArgumentException("RestClient та PhotonGeocodingMapper є обов'язковими");
        }
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.mapper = mapper;
    }

    @Override
    public List<PlaceSuggestion> search(String query, int limit, String language) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ExternalServiceException(
                    "Інтеграцію Photon не налаштовано",
                    ExternalServiceException.Kind.UNAVAILABLE);
        }

        PhotonResponse response;
        try {
            response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(SEARCH_PATH)
                            .queryParam("q", query)
                            .queryParam("limit", limit)
                            .queryParam("lang", language)
                            .build())
                    .header("Authorization", apiKey)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, apiResponse) -> {
                        int status = apiResponse.getStatusCode().value();
                        ExternalServiceException.Kind kind = status == 401 || status == 403
                                || status == 429 || status >= 500
                                ? ExternalServiceException.Kind.UNAVAILABLE
                                : ExternalServiceException.Kind.INVALID_RESPONSE;
                        throw new ExternalServiceException(
                                "Photon відхилив запит (HTTP " + status + ")", kind);
                    })
                    .body(PhotonResponse.class);
        } catch (ExternalServiceException exception) {
            throw exception;
        } catch (ResourceAccessException exception) {
            ExternalServiceException.Kind kind = hasTimeoutCause(exception)
                    ? ExternalServiceException.Kind.TIMEOUT
                    : ExternalServiceException.Kind.UNAVAILABLE;
            throw new ExternalServiceException(
                    "Не вдалося отримати відповідь від Photon", kind, exception);
        } catch (RestClientException exception) {
            throw new ExternalServiceException(
                    "Photon повернув некоректну відповідь",
                    ExternalServiceException.Kind.INVALID_RESPONSE,
                    exception);
        }
        return mapper.toDomain(response);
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
