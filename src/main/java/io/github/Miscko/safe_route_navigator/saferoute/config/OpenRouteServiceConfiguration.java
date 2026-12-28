package io.github.Miscko.safe_route_navigator.saferoute.config;

import io.github.Miscko.safe_route_navigator.saferoute.domain.service.RouteSampler;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors.OrsDirectionsClient;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.ors.OrsRouteMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Створює клієнт ORS та зчитує ключ із середовища виконання. */
@Configuration
public class OpenRouteServiceConfiguration {

    public static final String BASE_URL = "https://api.heigit.org/openrouteservice";

    @Bean
    OrsDirectionsClient orsDirectionsClient(
            RestClient.Builder restClientBuilder,
            @Value("${ORS_API_KEY:}") String apiKey) {
        RestClient restClient = restClientBuilder.baseUrl(BASE_URL).build();
        return new OrsDirectionsClient(
                restClient, apiKey, new OrsRouteMapper(new RouteSampler()));
    }
}
