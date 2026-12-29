package io.github.Miscko.safe_route_navigator.saferoute.config;

import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon.PhotonGeocodingMapper;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.geocoding.photon.PhotonGeocodingProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** Ізольований HTTP-клієнт Photon; ORS_API_KEY береться лише зі змінної середовища. */
@Configuration
public class PhotonConfiguration {

    public static final String BASE_URL = "https://api.heigit.org/photon/v1";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    @Bean("photonRestClient")
    RestClient photonRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(requestFactory)
                .build();
    }

    @Bean
    PhotonGeocodingMapper photonGeocodingMapper() {
        return new PhotonGeocodingMapper();
    }

    @Bean
    PhotonGeocodingProvider photonGeocodingProvider(
            @Qualifier("photonRestClient") RestClient restClient,
            @Value("${ORS_API_KEY:}") String apiKey,
            PhotonGeocodingMapper mapper) {
        return new PhotonGeocodingProvider(restClient, apiKey, mapper);
    }
}
