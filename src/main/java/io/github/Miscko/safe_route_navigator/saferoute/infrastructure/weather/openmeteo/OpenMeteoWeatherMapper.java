package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.weather.openmeteo;

import io.github.Miscko.safe_route_navigator.saferoute.domain.model.WeatherSnapshot;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Перетворює погодинну відповідь Open-Meteo у доменний знімок для найближчої
 * годинної межі вгору від часу прибуття.
 *
 * <p>Температура, вітер та видимість є прогнозованими значеннями на годину
 * цієї межі й наближено описують момент прибуття. Open-Meteo повертає
 * precipitation як сумарні опади (дощ, зливи та сніг), а snowfall — окреме
 * погодинне накопичення снігу; обидва показники накопичені за попередню годину,
 * а не є миттєвою інтенсивністю.</p>
 */
public final class OpenMeteoWeatherMapper {

    private static final String TEMPERATURE_UNIT = "°C";
    private static final String PRECIPITATION_UNIT = "mm";
    private static final String SNOWFALL_UNIT = "cm";
    private static final String WIND_SPEED_UNIT = "km/h";
    private static final String VISIBILITY_UNIT = "m";

    /**
     * Мапить відповідь на прогноз у найближчу годинну межу не раніше прибуття.
     *
     * @throws WeatherProviderException якщо цільової години немає, структура
     *                                  неузгоджена або одиниці не відповідають запиту
     */
    public WeatherSnapshot map(OpenMeteoResponse response, Instant arrivalTime) {
        if (arrivalTime == null) {
            throw new IllegalArgumentException("Час прибуття не може бути null");
        }
        Instant forecastTime = roundUpToHour(arrivalTime);
        if (response == null || response.hourly() == null) {
            throw new WeatherProviderException("Open-Meteo повернув порожню погодинну відповідь");
        }

        OpenMeteoHourly hourly = response.hourly();
        List<Long> times = hourly.time();
        if (times == null || times.isEmpty()) {
            throw new WeatherProviderException("Open-Meteo не повернув часовий ряд прогнозу");
        }
        validateHourlyUnits(response.hourlyUnits());
        validateArrayLength(hourly.temperature2m(), times.size(), "temperature_2m");
        validateArrayLength(hourly.precipitation(), times.size(), "precipitation");
        validateArrayLength(hourly.snowfall(), times.size(), "snowfall");
        validateArrayLength(hourly.windSpeed10m(), times.size(), "wind_speed_10m");
        validateArrayLength(hourly.windGusts10m(), times.size(), "wind_gusts_10m");
        validateArrayLength(hourly.visibility(), times.size(), "visibility");

        int forecastIndex = findForecastIndex(times, forecastTime);
        try {
            return new WeatherSnapshot(
                    valueAt(hourly.temperature2m(), forecastIndex),
                    valueAt(hourly.precipitation(), forecastIndex),
                    valueAt(hourly.snowfall(), forecastIndex),
                    valueAt(hourly.windSpeed10m(), forecastIndex),
                    valueAt(hourly.windGusts10m(), forecastIndex),
                    valueAt(hourly.visibility(), forecastIndex),
                    forecastTime);
        } catch (IllegalArgumentException exception) {
            throw new WeatherProviderException(
                    "Open-Meteo повернув некоректні погодні значення", exception);
        }
    }

    /** Повертає початок години прибуття або наступну годину, якщо потрібно. */
    public Instant roundUpToHour(Instant arrivalTime) {
        if (arrivalTime == null) {
            throw new IllegalArgumentException("Час прибуття не може бути null");
        }
        try {
            Instant hour = arrivalTime.truncatedTo(ChronoUnit.HOURS);
            return hour.equals(arrivalTime) ? hour : hour.plus(1, ChronoUnit.HOURS);
        } catch (DateTimeException | ArithmeticException exception) {
            throw new WeatherProviderException("Неможливо обчислити годину прогнозу для цього часу");
        }
    }

    private void validateHourlyUnits(OpenMeteoHourlyUnits units) {
        if (units == null
                || !TEMPERATURE_UNIT.equals(units.temperature2m())
                || !PRECIPITATION_UNIT.equals(units.precipitation())
                || !SNOWFALL_UNIT.equals(units.snowfall())
                || !WIND_SPEED_UNIT.equals(units.windSpeed10m())
                || !WIND_SPEED_UNIT.equals(units.windGusts10m())
                || !VISIBILITY_UNIT.equals(units.visibility())) {
            throw new WeatherProviderException(
                    "Open-Meteo повернув відсутні або неочікувані одиниці вимірювання");
        }
    }

    private void validateArrayLength(List<Double> values, int expectedLength, String field) {
        if (values != null && values.size() != expectedLength) {
            throw new WeatherProviderException(
                    "Довжина погодинного масиву " + field + " не відповідає масиву часу");
        }
    }

    private int findForecastIndex(List<Long> times, Instant forecastTime) {
        Set<Long> uniqueTimes = new HashSet<>();
        long requestedEpochSecond = forecastTime.getEpochSecond();
        int foundIndex = -1;
        for (int i = 0; i < times.size(); i++) {
            Long epochSecond = times.get(i);
            if (epochSecond == null || !uniqueTimes.add(epochSecond)) {
                throw new WeatherProviderException(
                        "Open-Meteo повернув порожній або повторний час прогнозу");
            }
            if (epochSecond == requestedEpochSecond) {
                foundIndex = i;
            }
        }
        if (foundIndex < 0) {
            throw new WeatherProviderException(
                    "Запитана година відсутня в доступному горизонті прогнозу Open-Meteo");
        }
        return foundIndex;
    }

    private Double valueAt(List<Double> values, int index) {
        return values == null ? null : values.get(index);
    }
}
