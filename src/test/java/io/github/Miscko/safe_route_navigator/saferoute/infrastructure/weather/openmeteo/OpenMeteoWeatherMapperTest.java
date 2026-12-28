package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OpenMeteoWeatherMapperTest {

    private static final Instant BASE_TIME = Instant.parse("2026-04-10T10:00:00Z");
    private final OpenMeteoWeatherMapper mapper = new OpenMeteoWeatherMapper();

    @Test
    void selectsNextHourAndPreservesOpenMeteoUnitsAndForecastTime() {
        var weather = mapper.map(response(hourly(
                List.of(epoch(10), epoch(11), epoch(12)),
                List.of(10.0, 11.0, 12.0),
                List.of(0.0, 1.5, 0.0),
                List.of(0.0, 0.2, 0.0),
                List.of(5.0, 10.0, 5.0),
                List.of(8.0, 15.0, 8.0),
                List.of(10_000.0, 8_000.0, 10_000.0))),
                BASE_TIME.plusSeconds(17 * 60));

        assertEquals(11.0, weather.temperatureCelsius());
        assertEquals(1.5, weather.precipitationMmPerHour());
        assertEquals(0.2, weather.snowfallCmPerHour());
        assertEquals(10.0, weather.windSpeedKmh());
        assertEquals(15.0, weather.windGustKmh());
        assertEquals(8_000.0, weather.visibilityMeters());
        assertEquals(BASE_TIME.plusSeconds(3_600), weather.forecastTime());
    }

    @Test
    void keepsExactHourWithoutRoundingForward() {
        var weather = mapper.map(response(hourly(
                List.of(epoch(10), epoch(11)),
                List.of(10.0, 11.0),
                List.of(0.0, 0.0),
                List.of(0.0, 0.0),
                List.of(5.0, 5.0),
                List.of(8.0, 8.0),
                List.of(10_000.0, 10_000.0))), BASE_TIME);

        assertEquals(BASE_TIME, weather.forecastTime());
        assertEquals(10.0, weather.temperatureCelsius());
    }

    @Test
    void roundsAcrossUtcMidnightAndRequestsExactNextDayHour() {
        Instant lateNight = Instant.parse("2026-04-10T23:45:00Z");
        Instant nextDayHour = Instant.parse("2026-04-11T00:00:00Z");

        assertEquals(nextDayHour, mapper.roundUpToHour(lateNight));
        assertEquals(nextDayHour, mapper.roundUpToHour(nextDayHour));
    }

    @Test
    void preservesAbsentArraysAndValuesAsNull() {
        OpenMeteoHourly hourly = hourly(
                List.of(epoch(10), epoch(11)),
                Arrays.asList(10.0, null),
                null,
                List.of(0.0, 0.0),
                List.of(5.0, 5.0),
                Arrays.asList(8.0, null),
                List.of(10_000.0, 10_000.0));

        var weather = mapper.map(response(hourly), BASE_TIME.plusSeconds(3_600));

        assertNull(weather.temperatureCelsius());
        assertNull(weather.precipitationMmPerHour());
        assertNull(weather.windGustKmh());
        assertEquals(0.0, weather.snowfallCmPerHour());
        assertEquals(BASE_TIME.plusSeconds(3_600), weather.forecastTime());
    }

    @Test
    void rejectsMismatchedArrayLengths() {
        OpenMeteoHourly hourly = hourly(
                List.of(epoch(10), epoch(11)),
                List.of(10.0),
                List.of(0.0, 0.0),
                List.of(0.0, 0.0),
                List.of(5.0, 5.0),
                List.of(8.0, 8.0),
                List.of(10_000.0, 10_000.0));

        assertThrows(WeatherProviderException.class,
                () -> mapper.map(response(hourly), BASE_TIME));
    }

    @Test
    void rejectsAbsentRequestedHourAndDuplicateTimes() {
        OpenMeteoHourly noRequestedHour = hourly(
                List.of(epoch(10), epoch(12)),
                List.of(10.0, 12.0),
                List.of(0.0, 0.0),
                List.of(0.0, 0.0),
                List.of(5.0, 5.0),
                List.of(8.0, 8.0),
                List.of(10_000.0, 10_000.0));
        assertThrows(WeatherProviderException.class,
                () -> mapper.map(response(noRequestedHour), BASE_TIME.plusSeconds(3_600)));

        OpenMeteoHourly duplicateTimes = hourly(
                List.of(epoch(10), epoch(10)),
                List.of(10.0, 10.0),
                List.of(0.0, 0.0),
                List.of(0.0, 0.0),
                List.of(5.0, 5.0),
                List.of(8.0, 8.0),
                List.of(10_000.0, 10_000.0));
        assertThrows(WeatherProviderException.class,
                () -> mapper.map(response(duplicateTimes), BASE_TIME));
    }

    @Test
    void rejectsWrongUnitsAndEmptyResponse() {
        assertThrows(WeatherProviderException.class,
                () -> mapper.map(new OpenMeteoResponse(null, units()), BASE_TIME));
        assertThrows(WeatherProviderException.class,
                () -> mapper.map(response(hourly(
                        List.of(epoch(10)), List.of(10.0), List.of(0.0), List.of(0.0),
                        List.of(5.0), List.of(8.0), List.of(10_000.0)),
                        new OpenMeteoHourlyUnits("°F", "mm", "cm", "km/h", "km/h", "m")),
                        BASE_TIME));
    }

    @Test
    void rejectsNullArrivalTime() {
        assertThrows(IllegalArgumentException.class, () -> mapper.map(response(hourly(
                List.of(epoch(10)), List.of(10.0), List.of(0.0), List.of(0.0),
                List.of(5.0), List.of(8.0), List.of(10_000.0))), null));
    }

    private long epoch(int hourOffset) {
        return BASE_TIME.plusSeconds((hourOffset - 10L) * 3_600L).getEpochSecond();
    }

    private OpenMeteoHourly hourly(
            List<Long> time,
            List<Double> temperature,
            List<Double> precipitation,
            List<Double> snowfall,
            List<Double> windSpeed,
            List<Double> windGusts,
            List<Double> visibility) {
        return new OpenMeteoHourly(
                time, temperature, precipitation, snowfall, windSpeed, windGusts, visibility);
    }

    private OpenMeteoResponse response(OpenMeteoHourly hourly) {
        return response(hourly, units());
    }

    private OpenMeteoResponse response(OpenMeteoHourly hourly, OpenMeteoHourlyUnits units) {
        return new OpenMeteoResponse(hourly, units);
    }

    private OpenMeteoHourlyUnits units() {
        return new OpenMeteoHourlyUnits("°C", "mm", "cm", "km/h", "km/h", "m");
    }
}
