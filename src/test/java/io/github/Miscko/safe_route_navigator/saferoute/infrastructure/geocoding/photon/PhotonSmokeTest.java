package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon;

import io.github.Miscko.safe_route_navigator.saferoute.application.service.GeocodingService;
import io.github.Miscko.safe_route_navigator.saferoute.domain.model.PlaceSuggestion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

/** Ручна перевірка Photon; запускається лише з явним geocoding.smoke=true. */
@SpringBootTest
class PhotonSmokeTest {

    @Autowired
    private GeocodingService geocodingService;

    @Test
    @EnabledIfSystemProperty(named = "geocoding.smoke", matches = "true")
    void searchesForLvivAndTernopil() {
        List<PlaceSuggestion> lviv = geocodingService.search("Львів", 5, "uk");
        List<PlaceSuggestion> ternopil = geocodingService.search("Тернопіль", 5, "uk");

        printResults("Львів", lviv);
        printResults("Тернопіль", ternopil);
    }

    private void printResults(String query, List<PlaceSuggestion> suggestions) {
        System.out.printf("Query: %s (%d results)%n", query, suggestions.size());
        for (PlaceSuggestion suggestion : suggestions) {
            System.out.printf("%s | %s | lat=%s, lon=%s | %s (%s) | region=%s%n",
                    suggestion.name(),
                    suggestion.displayName(),
                    suggestion.geoPoint().latitude(),
                    suggestion.geoPoint().longitude(),
                    suggestion.country(),
                    suggestion.countryCode(),
                    suggestion.region());
        }
    }
}
