package io.github.Miscko.safe_route_navigator.saferoute.api.controller;

import io.github.Miscko.safe_route_navigator.saferoute.api.dto.response.PlaceSuggestionResponse;
import io.github.Miscko.safe_route_navigator.saferoute.application.service.GeocodingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** REST endpoint для пошуку місць; користувач сам обирає результат. */
@RestController
@RequestMapping("/api/geocoding")
public final class GeocodingController {

    private final GeocodingService geocodingService;

    public GeocodingController(GeocodingService geocodingService) {
        this.geocodingService = geocodingService;
    }

    @GetMapping("/search")
    public List<PlaceSuggestionResponse> search(
            @RequestParam(name = "query") String query,
            @RequestParam(name = "limit", defaultValue = "5") int limit,
            @RequestParam(name = "lang", defaultValue = "en") String language) {
        return geocodingService.search(query, limit, language).stream()
                .map(PlaceSuggestionResponse::from)
                .toList();
    }
}
