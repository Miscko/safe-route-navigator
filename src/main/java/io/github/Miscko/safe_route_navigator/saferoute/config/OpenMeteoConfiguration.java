package io.github.Miscko.safe_route_navigator.saferoute.config;

import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo.OpenMeteoWeatherMapper;
import io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo.OpenMeteoWeatherProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** Окрема HTTP-конфігурація та складання адаптера Open-Meteo. */
@Configuration
public class OpenMeteoConfiguration {

    public static final String BASE_URL = "https://api.open-meteo.com";
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    @Bean("openMeteoRestClient")
    RestClient openMeteoRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(requestFactory)
                .build();
    }

    @Bean
    OpenMeteoWeatherMapper openMeteoWeatherMapper() {
        return new OpenMeteoWeatherMapper();
    }

    @Bean
    OpenMeteoWeatherProvider openMeteoWeatherProvider(
            @Qualifier("openMeteoRestClient") RestClient restClient,
            OpenMeteoWeatherMapper mapper) {
        return new OpenMeteoWeatherProvider(restClient, mapper);
    }
}
