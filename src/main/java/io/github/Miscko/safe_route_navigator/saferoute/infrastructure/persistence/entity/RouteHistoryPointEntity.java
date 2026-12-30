package io.github.Miscko.safe_route_navigator.saferoute.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/** JPA entity погодних даних та оцінки для контрольної точки. */
@Entity
@Table(name = "route_history_points",
        uniqueConstraints = @UniqueConstraint(name = "uq_route_history_point_index",
                columnNames = {"route_id", "point_index"}))
public class RouteHistoryPointEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "route_id", nullable = false)
    private RouteHistoryEntity route;

    @Column(name = "point_index", nullable = false)
    private int pointIndex;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(name = "cumulative_distance_meters", nullable = false)
    private double cumulativeDistanceMeters;

    @Column(name = "cumulative_elapsed_seconds", nullable = false)
    private double cumulativeElapsedSeconds;

    @Column(name = "arrival_time", nullable = false)
    private Instant arrivalTime;

    @Column(name = "forecast_time")
    private Instant forecastTime;

    @Column(name = "temperature_celsius")
    private Double temperatureCelsius;

    @Column(name = "precipitation_mm_per_hour")
    private Double precipitationMmPerHour;

    @Column(name = "snowfall_cm_per_hour")
    private Double snowfallCmPerHour;

    @Column(name = "wind_speed_kmh")
    private Double windSpeedKmh;

    @Column(name = "wind_gust_kmh")
    private Double windGustKmh;

    @Column(name = "visibility_meters")
    private Double visibilityMeters;

    @Column(name = "risk_level", nullable = false, length = 16)
    private String riskLevel;

    @Column(name = "risk_reasons", nullable = false, length = 256)
    private String riskReasons;

    public RouteHistoryPointEntity() {
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public RouteHistoryEntity getRoute() { return route; }
    public void setRoute(RouteHistoryEntity route) { this.route = route; }
    public int getPointIndex() { return pointIndex; }
    public void setPointIndex(int pointIndex) { this.pointIndex = pointIndex; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public double getCumulativeDistanceMeters() { return cumulativeDistanceMeters; }
    public void setCumulativeDistanceMeters(double cumulativeDistanceMeters) { this.cumulativeDistanceMeters = cumulativeDistanceMeters; }
    public double getCumulativeElapsedSeconds() { return cumulativeElapsedSeconds; }
    public void setCumulativeElapsedSeconds(double cumulativeElapsedSeconds) { this.cumulativeElapsedSeconds = cumulativeElapsedSeconds; }
    public Instant getArrivalTime() { return arrivalTime; }
    public void setArrivalTime(Instant arrivalTime) { this.arrivalTime = arrivalTime; }
    public Instant getForecastTime() { return forecastTime; }
    public void setForecastTime(Instant forecastTime) { this.forecastTime = forecastTime; }
    public Double getTemperatureCelsius() { return temperatureCelsius; }
    public void setTemperatureCelsius(Double temperatureCelsius) { this.temperatureCelsius = temperatureCelsius; }
    public Double getPrecipitationMmPerHour() { return precipitationMmPerHour; }
    public void setPrecipitationMmPerHour(Double precipitationMmPerHour) { this.precipitationMmPerHour = precipitationMmPerHour; }
    public Double getSnowfallCmPerHour() { return snowfallCmPerHour; }
    public void setSnowfallCmPerHour(Double snowfallCmPerHour) { this.snowfallCmPerHour = snowfallCmPerHour; }
    public Double getWindSpeedKmh() { return windSpeedKmh; }
    public void setWindSpeedKmh(Double windSpeedKmh) { this.windSpeedKmh = windSpeedKmh; }
    public Double getWindGustKmh() { return windGustKmh; }
    public void setWindGustKmh(Double windGustKmh) { this.windGustKmh = windGustKmh; }
    public Double getVisibilityMeters() { return visibilityMeters; }
    public void setVisibilityMeters(Double visibilityMeters) { this.visibilityMeters = visibilityMeters; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public String getRiskReasons() { return riskReasons; }
    public void setRiskReasons(String riskReasons) { this.riskReasons = riskReasons; }
}
