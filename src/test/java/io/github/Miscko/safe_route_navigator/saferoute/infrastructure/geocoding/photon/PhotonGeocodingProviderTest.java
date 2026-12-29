package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PhotonGeocodingProviderTest {

    private static final String BASE_URL = "https://api.heigit.org/photon/v1";
    private static final String RESPONSE = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": {"type": "Point", "coordinates": [24.0297, 49.8397]},
                  "properties": {
                    "name": "Львів", "state": "Львівська область",
                    "country": "Україна", "countrycode": "UA"
                  }
                },
                {
                  "type": "Feature",
                  "geometry": {"type": "Point", "coordinates": [25.5948, 49.5535]},
                  "properties": {
                    "name": "Львів", "state": "Інша область",
                    "country": "Україна", "countrycode": "UA"
                  }
                }
              ]
            }
            """;

    @Test
    void sendsUtf8SearchParametersAndAuthorizationAndPreservesPhotonOrder() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString(
                        "/api?q=%D0%9B%D1%8C%D0%B2%D1%96%D0%B2%20%D1%86%D0%B5%D0%BD%D1%82%D1%80")))
                .andExpect(method(GET))
                .andExpect(queryParam("limit", "5"))
                .andExpect(queryParam("lang", "en"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "test-photon-key"))
                .andRespond(withSuccess(RESPONSE, MediaType.APPLICATION_JSON));

        List<PlaceSuggestion> suggestions = provider(builder, "test-photon-key")
                .search("Львів центр", 5, "en");

        server.verify();
        assertEquals(2, suggestions.size());
        assertEquals("Львівська область", suggestions.getFirst().region());
        assertEquals("Інша область", suggestions.getLast().region());
        assertEquals(new GeoPoint(49.8397, 24.0297), suggestions.getFirst().geoPoint());
    }

    @Test
    void returnsEmptyListWhenPhotonHasNoMatches() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api?")))
                .andRespond(withSuccess(
                        "{\"type\":\"FeatureCollection\",\"features\":[]}", MediaType.APPLICATION_JSON));

        assertEquals(List.of(), provider(builder, "test-photon-key").search("Львів", 5, "uk"));
        server.verify();
    }

    @Test
    void categorizesHttpErrorsWithoutCopyingExternalBodies() {
        assertHttpFailure(400, ExternalServiceException.Kind.INVALID_RESPONSE);
        assertHttpFailure(401, ExternalServiceException.Kind.UNAVAILABLE);
        assertHttpFailure(429, ExternalServiceException.Kind.UNAVAILABLE);
        assertHttpFailure(503, ExternalServiceException.Kind.UNAVAILABLE);
    }

    @Test
    void reportsTimeoutWithoutExposingUnderlyingRequestDetails() {
        RestClient restClient = RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory((uri, method) -> {
                    throw new IOException("private timeout detail", new SocketTimeoutException("timeout"));
                })
                .build();

        ExternalServiceException exception = assertThrows(
                ExternalServiceException.class,
                () -> new PhotonGeocodingProvider(restClient, "test-key", new PhotonGeocodingMapper())
                        .search("Львів", 5, "uk"));

        assertEquals(ExternalServiceException.Kind.TIMEOUT, exception.kind());
        assertEquals("Не вдалося отримати відповідь від Photon", exception.getMessage());
    }

    @Test
    void reportsMissingApiKeyAsUnavailableWithoutSendingRequest() {
        ExternalServiceException exception = assertThrows(
                ExternalServiceException.class,
                () -> provider(RestClient.builder().baseUrl(BASE_URL), " ").search("Львів", 5, "uk"));
        assertEquals(ExternalServiceException.Kind.UNAVAILABLE, exception.kind());
    }

    @Test
    void rejectsMalformedJsonAndInvalidGeoJsonAsBadGatewayCategory() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api?")))
                .andRespond(withSuccess("""
                        {"features":[{"type":"Feature","geometry":{"type":"Point",
                        "coordinates":[200,100]},"properties":{"name":"bad"}}]}
                        """, MediaType.APPLICATION_JSON));

        ExternalServiceException exception = assertThrows(
                ExternalServiceException.class,
                () -> provider(builder, "test-key").search("Львів", 5, "uk"));
        assertEquals(ExternalServiceException.Kind.INVALID_RESPONSE, exception.kind());
        server.verify();
    }

    private void assertHttpFailure(int status, ExternalServiceException.Kind expectedKind) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api?")))
                .andRespond(withStatus(org.springframework.http.HttpStatusCode.valueOf(status))
                        .body("external body must not leak"));

        ExternalServiceException exception = assertThrows(
                ExternalServiceException.class,
                () -> provider(builder, "test-key").search("Львів", 5, "uk"));

        server.verify();
        assertEquals(expectedKind, exception.kind());
        assertEquals("Photon відхилив запит (HTTP " + status + ")", exception.getMessage());
    }

    private PhotonGeocodingProvider provider(RestClient.Builder builder, String apiKey) {
        return new PhotonGeocodingProvider(builder.build(), apiKey, new PhotonGeocodingMapper());
    }
}
