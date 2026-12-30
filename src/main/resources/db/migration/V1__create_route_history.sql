CREATE TABLE route_history (
    id UUID PRIMARY KEY,
    start_latitude DOUBLE PRECISION NOT NULL CHECK (start_latitude BETWEEN -90 AND 90),
    start_longitude DOUBLE PRECISION NOT NULL CHECK (start_longitude BETWEEN -180 AND 180),
    destination_latitude DOUBLE PRECISION NOT NULL CHECK (destination_latitude BETWEEN -90 AND 90),
    destination_longitude DOUBLE PRECISION NOT NULL CHECK (destination_longitude BETWEEN -180 AND 180),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    departure_time TIMESTAMPTZ NOT NULL,
    arrival_time TIMESTAMPTZ NOT NULL,
    distance_meters DOUBLE PRECISION NOT NULL CHECK (distance_meters >= 0 AND distance_meters < 'Infinity'::DOUBLE PRECISION),
    duration_seconds DOUBLE PRECISION NOT NULL CHECK (duration_seconds >= 0 AND duration_seconds < 'Infinity'::DOUBLE PRECISION),
    overall_risk_level VARCHAR(16) NOT NULL CHECK (overall_risk_level IN ('SAFE', 'WARNING', 'DANGER', 'UNKNOWN')),
    weather_data_complete BOOLEAN NOT NULL
);

CREATE TABLE route_history_points (
    id UUID PRIMARY KEY,
    route_id UUID NOT NULL REFERENCES route_history(id) ON DELETE CASCADE,
    point_index INTEGER NOT NULL CHECK (point_index >= 0),
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    cumulative_distance_meters DOUBLE PRECISION NOT NULL CHECK (cumulative_distance_meters >= 0 AND cumulative_distance_meters < 'Infinity'::DOUBLE PRECISION),
    cumulative_elapsed_seconds DOUBLE PRECISION NOT NULL CHECK (cumulative_elapsed_seconds >= 0 AND cumulative_elapsed_seconds < 'Infinity'::DOUBLE PRECISION),
    arrival_time TIMESTAMPTZ NOT NULL,
    forecast_time TIMESTAMPTZ,
    temperature_celsius DOUBLE PRECISION CHECK (
        temperature_celsius IS NULL OR
        (temperature_celsius > '-Infinity'::DOUBLE PRECISION AND temperature_celsius < 'Infinity'::DOUBLE PRECISION)
    ),
    precipitation_mm_per_hour DOUBLE PRECISION CHECK (
        precipitation_mm_per_hour IS NULL OR
        (precipitation_mm_per_hour >= 0 AND precipitation_mm_per_hour < 'Infinity'::DOUBLE PRECISION)
    ),
    snowfall_cm_per_hour DOUBLE PRECISION CHECK (
        snowfall_cm_per_hour IS NULL OR
        (snowfall_cm_per_hour >= 0 AND snowfall_cm_per_hour < 'Infinity'::DOUBLE PRECISION)
    ),
    wind_speed_kmh DOUBLE PRECISION CHECK (
        wind_speed_kmh IS NULL OR
        (wind_speed_kmh >= 0 AND wind_speed_kmh < 'Infinity'::DOUBLE PRECISION)
    ),
    wind_gust_kmh DOUBLE PRECISION CHECK (
        wind_gust_kmh IS NULL OR
        (wind_gust_kmh >= 0 AND wind_gust_kmh < 'Infinity'::DOUBLE PRECISION)
    ),
    visibility_meters DOUBLE PRECISION CHECK (
        visibility_meters IS NULL OR
        (visibility_meters >= 0 AND visibility_meters < 'Infinity'::DOUBLE PRECISION)
    ),
    risk_level VARCHAR(16) NOT NULL CHECK (risk_level IN ('SAFE', 'WARNING', 'DANGER', 'UNKNOWN')),
    risk_reasons VARCHAR(256) NOT NULL CHECK (
        risk_reasons = '' OR risk_reasons ~ '^(PRECIPITATION|HEAVY_PRECIPITATION|POTENTIAL_ICE|SNOWFALL|STRONG_WIND|DANGEROUS_WIND_GUSTS|LIMITED_VISIBILITY|WEATHER_DATA_UNAVAILABLE)(,(PRECIPITATION|HEAVY_PRECIPITATION|POTENTIAL_ICE|SNOWFALL|STRONG_WIND|DANGEROUS_WIND_GUSTS|LIMITED_VISIBILITY|WEATHER_DATA_UNAVAILABLE))*$'
    ),
    CONSTRAINT uq_route_history_point_index UNIQUE (route_id, point_index),
    CONSTRAINT ck_route_history_forecast_weather CHECK (
        (forecast_time IS NULL AND temperature_celsius IS NULL
            AND precipitation_mm_per_hour IS NULL AND snowfall_cm_per_hour IS NULL
            AND wind_speed_kmh IS NULL AND wind_gust_kmh IS NULL AND visibility_meters IS NULL)
        OR forecast_time IS NOT NULL
    )
);

CREATE INDEX idx_route_history_created_at ON route_history (created_at DESC);
