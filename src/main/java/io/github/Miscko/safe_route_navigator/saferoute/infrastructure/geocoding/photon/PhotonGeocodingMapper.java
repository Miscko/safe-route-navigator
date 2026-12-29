package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import io.github.Miscko.safe_route_navigator.saferoute.application.exception.ExternalServiceException;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.GeoPoint;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Перетворює Photon GeoJSON у доменні підказки зі збереженням релевантності. */
@Component
public final class PhotonGeocodingMapper {

    public List<PlaceSuggestion> toDomain(PhotonResponse response) {
        if (response == null || response.features() == null) {
            throw invalidResponse();
        }
        List<PlaceSuggestion> suggestions = new ArrayList<>(response.features().size());
        for (PhotonFeature feature : response.features()) {
            suggestions.add(toDomain(feature));
        }
        return List.copyOf(suggestions);
    }

    private PlaceSuggestion toDomain(PhotonFeature feature) {
        if (feature == null || !"Feature".equals(feature.type())
                || feature.geometry() == null || !"Point".equals(feature.geometry().type())
                || feature.properties() == null
                || feature.geometry().coordinates() == null
                || feature.geometry().coordinates().size() < 2) {
            throw invalidResponse();
        }
        List<Double> coordinates = feature.geometry().coordinates();
        Double longitude = coordinates.get(0);
        Double latitude = coordinates.get(1);
        if (longitude == null || latitude == null) {
            throw invalidResponse();
        }

        try {
            GeoPoint geoPoint = new GeoPoint(latitude, longitude);
            PhotonProperties properties = feature.properties();
            String name = firstNonBlank(properties.name(), properties.city(), properties.district(),
                    properties.county(), properties.state(), properties.country());
            if (name == null) {
                throw invalidResponse();
            }
            String displayName = displayName(properties, name);
            return new PlaceSuggestion(
                    name,
                    displayName,
                    geoPoint,
                    properties.country(),
                    properties.countryCode() == null
                            ? null : properties.countryCode().trim().toUpperCase(Locale.ROOT),
                    firstNonBlank(properties.state(), properties.county()));
        } catch (IllegalArgumentException exception) {
            throw invalidResponse();
        }
    }

    private String displayName(PhotonProperties properties, String name) {
        Set<String> parts = new LinkedHashSet<>();
        add(parts, name);
        add(parts, properties.street());
        add(parts, properties.city());
        add(parts, properties.district());
        add(parts, properties.county());
        add(parts, properties.state());
        add(parts, properties.country());
        return String.join(", ", parts);
    }

    private void add(Set<String> values, String value) {
        if (value != null && !value.isBlank()) {
            values.add(value.trim());
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private ExternalServiceException invalidResponse() {
        return new ExternalServiceException(
                "Photon повернув некоректну геокодингову відповідь",
                ExternalServiceException.Kind.INVALID_RESPONSE);
    }
}
