package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.Route;
import io.github.Miscko.safe_route_navigator.saferoute.domain.service.RouteSampler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

class OrsDirectionsClientTest {

    private static final String BASE_URL = "https://api.heigit.org/openrouteservice";
    private static final String DIRECTIONS_URL =
            BASE_URL + "/v2/directions/driving-car/geojson";
    private static final String RESPONSE = """
            {
              "type": "FeatureCollection",
              "features": [{
                "type": "Feature",
                "properties": {
                  "summary": {"distance": 60000.0, "duration": 7200.0},
                  "segments": [{
                    "distance": 60000.0,
                    "duration": 7200.0,
                    "steps": [
                      {"distance": 30000.0, "duration": 3600.0, "way_points": [0, 1]},
                      {"distance": 30000.0, "duration": 3600.0, "way_points": [1, 2]}
                    ]
                  }]
                },
                "geometry": {
                  "type": "LineString",
                  "coordinates": [[24.0, 49.0], [24.5, 49.2], [25.0, 49.4]]
                }
              }]
            }
            """;

    @Test
    void requestsRouteAndBuildsControlPointsFromGeometry() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(DIRECTIONS_URL))
                .andExpect(method(POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "test-key-not-a-real-secret"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(header(HttpHeaders.ACCEPT, "application/geo+json"))
                .andExpect(content().json("""
                        {"coordinates":[[24.0,49.0],[25.0,49.4]],"instructions":true}
                        """))
                .andRespond(withSuccess(RESPONSE, MediaType.APPLICATION_JSON));

        Route route = new OrsDirectionsClient(
                builder.build(), "test-key-not-a-real-secret", new OrsRouteMapper(new RouteSampler()))
                .getDrivingRoute(new GeoPoint(49.0, 24.0), new GeoPoint(49.4, 25.0));

        server.verify();
        assertEquals(60_000.0, route.distanceMeters());
        assertEquals(7_200.0, route.durationSeconds());
        assertEquals(3, route.geometryPoints().size());
        assertEquals(5, route.controlPoints().size());
        assertEquals(new GeoPoint(49.0, 24.0), route.controlPoints().getFirst().geoPoint());
        assertEquals(new GeoPoint(49.4, 25.0), route.controlPoints().getLast().geoPoint());
        assertEquals(60_000.0, route.controlPoints().getLast().distanceMeters());
        assertEquals(7_200.0, route.controlPoints().getLast().elapsedTimeSeconds());
    }

    @Test
    void doesNotCallApiWhenKeyIsMissing() {
        OrsDirectionsClient client = new OrsDirectionsClient(
                RestClient.builder().baseUrl(BASE_URL).build(), "  ",
                new OrsRouteMapper(new RouteSampler()));

        OpenRouteServiceException exception = assertThrows(OpenRouteServiceException.class,
                () -> client.getDrivingRoute(new GeoPoint(49.0, 24.0), new GeoPoint(49.4, 25.0)));

        assertEquals("Не задано змінну середовища ORS_API_KEY", exception.getMessage());
    }

    @Test
    void convertsHttpErrorsToSanitizedException() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(DIRECTIONS_URL))
                .andRespond(withStatus(UNAUTHORIZED)
                        .body("response body must not be copied to the exception"));

        OpenRouteServiceException exception = assertThrows(OpenRouteServiceException.class,
                () -> new OrsDirectionsClient(
                        builder.build(), "test-key-not-a-real-secret", new OrsRouteMapper(new RouteSampler()))
                        .getDrivingRoute(new GeoPoint(49.0, 24.0), new GeoPoint(49.4, 25.0)));

        server.verify();
        assertEquals("OpenRouteService повернув HTTP 401", exception.getMessage());
    }

    @Test
    void rejectsMalformedRouteResponse() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(DIRECTIONS_URL))
                .andRespond(withSuccess("""
                        {"features":[{"properties":{"summary":{"distance":-1,"duration":2},"segments":[]},
                        "geometry":{"coordinates":[[24.0,49.0],[25.0,49.4]]}}]}
                        """, MediaType.APPLICATION_JSON));

        OpenRouteServiceException exception = assertThrows(OpenRouteServiceException.class,
                () -> new OrsDirectionsClient(
                        builder.build(), "test-key-not-a-real-secret",
                        new OrsRouteMapper(new RouteSampler()))
                        .getDrivingRoute(new GeoPoint(49.0, 24.0), new GeoPoint(49.4, 25.0)));

        assertEquals("OpenRouteService повернув некоректне значення: загальну відстань",
                exception.getMessage());
    }

    @Test
    void distributesDurationWithinEachStepAndKeepsFullGeometry() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(DIRECTIONS_URL))
                .andRespond(withSuccess("""
                        {
                          "features": [{
                            "properties": {
                              "summary": {"distance": 11000.0, "duration": 1860.0},
                              "segments": [{
                                "distance": 11000.0,
                                "duration": 1860.0,
                                "steps": [
                                  {"distance": 1000.0, "duration": 1800.0, "way_points": [0, 1]},
                                  {"distance": 10000.0, "duration": 60.0, "way_points": [1, 2]}
                                ]
                              }]
                            },
                            "geometry": {
                              "coordinates": [[0.0, 0.0], [0.01, 0.0], [0.02, 0.0]]
                            }
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        Route route = new OrsDirectionsClient(
                builder.build(), "test-key-not-a-real-secret", new OrsRouteMapper(new RouteSampler()))
                .getDrivingRoute(new GeoPoint(0.0, 0.0), new GeoPoint(0.0, 0.02));

        server.verify();
        assertEquals(3, route.geometryPoints().size());
        assertEquals(new GeoPoint(0.0, 0.01), route.geometryPoints().get(1));
        assertEquals(1_000.0, route.controlPoints().get(1).distanceMeters(), 0.01);
        assertEquals(1_800.0, route.controlPoints().get(1).elapsedTimeSeconds(), 0.01);
    }

    @Test
    void rejectsMissingDetailedStepsInsteadOfUsingApproximateTiming() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(DIRECTIONS_URL))
                .andRespond(withSuccess("""
                        {"features":[{
                          "properties":{"summary":{"distance":1000.0,"duration":100.0}},
                          "geometry":{"coordinates":[[24.0,49.0],[25.0,49.4]]}
                        }]}
                        """, MediaType.APPLICATION_JSON));

        OpenRouteServiceException exception = assertThrows(OpenRouteServiceException.class,
                () -> new OrsDirectionsClient(builder.build(), "test-key-not-a-real-secret",
                        new OrsRouteMapper(new RouteSampler()))
                        .getDrivingRoute(new GeoPoint(49.0, 24.0), new GeoPoint(49.4, 25.0)));

        assertEquals("OpenRouteService повернув неповну відповідь з детальними кроками маршруту",
                exception.getMessage());
    }

    @Test
    void rejectsInvalidWayPointIndexes() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(DIRECTIONS_URL))
                .andRespond(withSuccess("""
                        {
                          "features": [{
                            "properties": {
                              "summary": {"distance": 1000.0, "duration": 100.0},
                              "segments": [{
                                "distance": 1000.0,
                                "duration": 100.0,
                                "steps": [{"distance": 1000.0, "duration": 100.0,
                                           "way_points": [0, 99]}]
                              }]
                            },
                            "geometry": {"coordinates": [[24.0,49.0],[25.0,49.4]]}
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        OpenRouteServiceException exception = assertThrows(OpenRouteServiceException.class,
                () -> new OrsDirectionsClient(builder.build(), "test-key-not-a-real-secret",
                        new OrsRouteMapper(new RouteSampler()))
                        .getDrivingRoute(new GeoPoint(49.0, 24.0), new GeoPoint(49.4, 25.0)));

        assertEquals("OpenRouteService повернув неузгоджені або некоректні індекси way_points",
                exception.getMessage());
    }

    @Test
    void preservesDenseFullGeometryAndReturnsFarFewerControlPoints() {
        int geometryPointCount = 3_001;
        StringBuilder response = new StringBuilder("""
                {"features":[{
                  "properties":{
                    "summary":{"distance":300000.0,"duration":200000.0},
                    "segments":[{
                      "distance":300000.0,
                      "duration":200000.0,
                      "steps":[{"distance":300000.0,"duration":200000.0,
                                "way_points":[0,3000]}]
                    }]
                  },
                  "geometry":{"coordinates":[
                """);
        for (int i = 0; i < geometryPointCount; i++) {
            if (i > 0) {
                response.append(',');
            }
            response.append("[24.0,").append(i * 0.0001).append(']');
        }
        response.append("]}}]}");

        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(DIRECTIONS_URL))
                .andRespond(withSuccess(response.toString(), MediaType.APPLICATION_JSON));

        Route route = new OrsDirectionsClient(
                builder.build(), "test-key-not-a-real-secret", new OrsRouteMapper(new RouteSampler()))
                .getDrivingRoute(new GeoPoint(0.0, 24.0), new GeoPoint(0.3, 24.0));

        server.verify();
        assertEquals(geometryPointCount, route.geometryPoints().size());
        assertTrue(route.controlPoints().size() < geometryPointCount / 10);
        assertEquals(route.geometryPoints().getFirst(),
                route.controlPoints().getFirst().geoPoint());
        assertEquals(route.geometryPoints().getLast(),
                route.controlPoints().getLast().geoPoint());
        assertEquals(300_000.0, route.controlPoints().getLast().distanceMeters());
        assertEquals(200_000.0, route.controlPoints().getLast().elapsedTimeSeconds());
        for (int i = 1; i < route.controlPoints().size(); i++) {
            var previous = route.controlPoints().get(i - 1);
            var current = route.controlPoints().get(i);
            assertTrue(current.distanceMeters() >= previous.distanceMeters());
            assertTrue(current.elapsedTimeSeconds() >= previous.elapsedTimeSeconds());
            assertTrue(current.distanceMeters() - previous.distanceMeters() <= 25_000.0);
            assertTrue(current.elapsedTimeSeconds() - previous.elapsedTimeSeconds() <= 1_800.0);
        }
    }
}
