package io.github.Miscko.safe_route_navigator.saferoute.application.port;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;

import java.util.List;

/** Порт пошуку місць; реалізація й формат зовнішнього сервісу приховані. */
public interface GeocodingProvider {

    List<PlaceSuggestion> search(String query, int limit, String language);
}
