package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PhotonGeocodingMapperTest {

    private final PhotonGeocodingMapper mapper = new PhotonGeocodingMapper();

    @Test
    void mapsUkrainianLvivAndTernopilNamesAndSwapsGeoJsonCoordinateOrder() {
        List<PlaceSuggestion> places = mapper.toDomain(new PhotonResponse(List.of(
                feature(24.0297, 49.8397, "Львів", "Львівська область", "Україна", "ua"),
                feature(25.5948, 49.5535, "Тернопіль", "Тернопільська область", "Україна", "ua"))));

        assertEquals("Львів", places.getFirst().name());
        assertEquals("Львів, Львівська область, Україна", places.getFirst().displayName());
        assertEquals(new GeoPoint(49.8397, 24.0297), places.getFirst().geoPoint());
        assertEquals("UA", places.getFirst().countryCode());
        assertEquals("Тернопіль", places.getLast().name());
        assertEquals(new GeoPoint(49.5535, 25.5948), places.getLast().geoPoint());
    }

    @Test
    void keepsSameNamedPlacesInProviderRelevanceOrder() {
        List<PlaceSuggestion> places = mapper.toDomain(new PhotonResponse(List.of(
                feature(24.0, 49.0, "Рівне", "Рівненська область", "Україна", "UA"),
                feature(25.0, 50.0, "Рівне", "Сумська область", "Україна", "UA"))));

        assertEquals(List.of("Рівненська область", "Сумська область"),
                places.stream().map(PlaceSuggestion::region).toList());
        assertEquals(24.0, places.getFirst().geoPoint().longitude());
        assertEquals(25.0, places.getLast().geoPoint().longitude());
    }

    @Test
    void permitsAbsentOptionalAddressFieldsAndEmptyResults() {
        PhotonFeature feature = new PhotonFeature(
                "Feature",
                new PhotonGeometry("Point", List.of(24.0, 49.0)),
                new PhotonProperties("Львів", null, null, null, null, null, null, null, null, null));

        PlaceSuggestion place = mapper.toDomain(new PhotonResponse(List.of(feature))).getFirst();

        assertEquals("Львів", place.displayName());
        assertNull(place.country());
        assertNull(place.countryCode());
        assertNull(place.region());
        assertEquals(List.of(), mapper.toDomain(new PhotonResponse(List.of())));
    }

    @Test
    void rejectsMissingOrInvalidGeometryAndIncompletePhotonResponse() {
        PhotonFeature invalidCoordinates = feature(Double.NaN, 49.0, "Львів", null, null, null);
        assertInvalid(new PhotonResponse(List.of(invalidCoordinates)));
        assertInvalid(new PhotonResponse(List.of(new PhotonFeature(
                "Feature", new PhotonGeometry("Point", List.of(24.0)), invalidCoordinates.properties()))));
        assertInvalid(new PhotonResponse(List.of(new PhotonFeature(
                "Feature", new PhotonGeometry("LineString", List.of(24.0, 49.0)),
                invalidCoordinates.properties()))));
        assertInvalid(new PhotonResponse(Arrays.asList((PhotonFeature) null)));
        assertInvalid(null);
        assertInvalid(new PhotonResponse(null));
    }

    private PhotonFeature feature(
            double longitude, double latitude, String name, String region, String country, String countryCode) {
        return new PhotonFeature(
                "Feature",
                new PhotonGeometry("Point", List.of(longitude, latitude)),
                new PhotonProperties(name, null, null, null, null, null, null,
                        region, country, countryCode));
    }

    private void assertInvalid(PhotonResponse response) {
        ExternalServiceException exception = assertThrows(
                ExternalServiceException.class, () -> mapper.toDomain(response));
        assertEquals(ExternalServiceException.Kind.INVALID_RESPONSE, exception.kind());
    }
}
