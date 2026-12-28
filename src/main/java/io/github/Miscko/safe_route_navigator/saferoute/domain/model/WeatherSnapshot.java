package io.github.Miscko.safe_route_navigator.saferoute.domain.model;

import java.time.Instant;

/**
 * Незмінний знімок погодного прогнозу.
 *
 * <p>Погодні значення можуть бути {@code null}, якщо відповідний показник
 * відсутній у джерелі. Відсутнє значення не означає нуль. Час прогнозу
 * обов'язковий.</p>
 *
 * @param temperatureCelsius температура у °C або {@code null}
 * @param precipitationMmPerHour інтенсивність опадів у мм/год або {@code null}
 * @param snowfallCmPerHour інтенсивність снігопаду у см/год або {@code null}
 * @param windSpeedKmh швидкість вітру у км/год або {@code null}
 * @param windGustKmh пориви вітру у км/год або {@code null}
 * @param visibilityMeters видимість у метрах або {@code null}
 * @param forecastTime час, до якого належить прогноз
 */
public record WeatherSnapshot(
        Double temperatureCelsius,
        Double precipitationMmPerHour,
        Double snowfallCmPerHour,
        Double windSpeedKmh,
        Double windGustKmh,
        Double visibilityMeters,
        Instant forecastTime) {

    public WeatherSnapshot {
        validateFinite(temperatureCelsius, "Температура");
        validateNonNegative(precipitationMmPerHour, "Інтенсивність опадів");
        validateNonNegative(snowfallCmPerHour, "Інтенсивність снігопаду");
        validateNonNegative(windSpeedKmh, "Швидкість вітру");
        validateNonNegative(windGustKmh, "Пориви вітру");
        validateNonNegative(visibilityMeters, "Видимість");
        if (forecastTime == null) {
            throw new IllegalArgumentException("Час прогнозу не може бути null");
        }
    }

    private static void validateFinite(Double value, String name) {
        if (value != null && !Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " має бути скінченним числом");
        }
    }

    private static void validateNonNegative(Double value, String name) {
        validateFinite(value, name);
        if (value != null && value < 0.0) {
            throw new IllegalArgumentException(name + " не може бути від'ємною");
        }
    }
}
