package io.github.Miscko.safe_route_navigator.saferoute.application.service;

import io.github.Miscko.safe_route_navigator.saferoute.application.port.GeocodingProvider;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.springframework.stereotype.Service;

import java.util.List;

/** Перевіряє параметри пошуку й делегує запит вибраному geocoding-провайдеру. */
@Service
public class GeocodingService {

    private static final int MIN_QUERY_LENGTH = 2;
    private static final int MAX_QUERY_LENGTH = 150;
    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 10;

    private final GeocodingProvider geocodingProvider;

    public GeocodingService(GeocodingProvider geocodingProvider) {
        if (geocodingProvider == null) {
            throw new IllegalArgumentException("GeocodingProvider є обов'язковим");
        }
        this.geocodingProvider = geocodingProvider;
    }

    public List<PlaceSuggestion> search(String query, int limit, String language) {
        if (query == null) {
            throw new IllegalArgumentException("Пошуковий запит є обов'язковим");
        }
        String normalizedQuery = query.trim();
        int queryLength = normalizedQuery.codePointCount(0, normalizedQuery.length());
        if (queryLength < MIN_QUERY_LENGTH || queryLength > MAX_QUERY_LENGTH) {
            throw new IllegalArgumentException("Пошуковий запит має містити від 2 до 150 символів");
        }
        if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("Кількість результатів має бути в межах від 1 до 10");
        }
        if (language == null || language.isBlank() || language.trim().length() > 10) {
            throw new IllegalArgumentException("Код мови має містити від 2 до 10 символів");
        }
        String normalizedLanguage = language.trim();
        if (normalizedLanguage.length() < 2) {
            throw new IllegalArgumentException("Код мови має містити від 2 до 10 символів");
        }

        List<PlaceSuggestion> results = geocodingProvider.search(normalizedQuery, limit, normalizedLanguage);
        if (results == null) {
            throw new IllegalStateException("GeocodingProvider повернув null замість списку");
        }
        return List.copyOf(results);
    }
}
