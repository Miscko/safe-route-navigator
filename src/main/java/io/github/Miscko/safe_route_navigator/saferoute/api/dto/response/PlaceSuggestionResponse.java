package io.github.Miscko.safe_route_navigator.saferoute.api.dto.response;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;

public record PlaceSuggestionResponse(
        String name,
        String displayName,
        double latitude,
        double longitude,
        String country,
        String countryCode,
        String region) {

    public static PlaceSuggestionResponse from(PlaceSuggestion suggestion) {
        return new PlaceSuggestionResponse(
                suggestion.name(),
                suggestion.displayName(),
                suggestion.geoPoint().latitude(),
                suggestion.geoPoint().longitude(),
                suggestion.country(),
                suggestion.countryCode(),
                suggestion.region());
    }
}
