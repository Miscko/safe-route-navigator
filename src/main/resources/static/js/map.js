const COLORS = Object.freeze({
  SAFE: "#24976e",
  WARNING: "#e1a11d",
  DANGER: "#d64d45",
  UNKNOWN: "#89938e"
});

const RISK_LABELS = Object.freeze({
  SAFE: "Безпечно",
  WARNING: "Увага",
  DANGER: "Небезпека",
  UNKNOWN: "Немає даних"
});

const REASON_LABELS = Object.freeze({
  PRECIPITATION: "Опади",
  HEAVY_PRECIPITATION: "Сильні опади",
  POTENTIAL_ICE: "Можлива ожеледиця",
  SNOWFALL: "Снігопад",
  STRONG_WIND: "Сильний вітер",
  DANGEROUS_WIND_GUSTS: "Небезпечні пориви вітру",
  LIMITED_VISIBILITY: "Обмежена видимість",
  WEATHER_DATA_UNAVAILABLE: "Погодні дані недоступні"
});

let map;
let routeLayers = [];
let controlMarkers = [];

export function initializeMap(elementId) {
  if (!window.L) throw new Error("Не вдалося завантажити бібліотеку карти.");
  map = L.map(elementId, { zoomControl: true }).setView([49.0, 25.0], 7);
  L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
  }).addTo(map);
  return map;
}

export function clearRouteLayers() {
  if (!map) return;
  routeLayers.forEach(layer => map.removeLayer(layer));
  routeLayers = [];
  controlMarkers = [];
}

export function renderForecast(forecast) {
  clearRouteLayers();
  if (!map || !Array.isArray(forecast.geometry) || forecast.geometry.length === 0) return;

  const fullGeometry = forecast.geometry.map(point => [point.latitude, point.longitude]);
  const baseRoute = L.polyline(fullGeometry, {
    color: "#fff",
    weight: 9,
    opacity: .9,
    lineJoin: "round"
  }).addTo(map);
  routeLayers.push(baseRoute);

  forecast.segments.forEach(segment => {
    if (!Array.isArray(segment.geometry) || segment.geometry.length < 2) return;
    const coordinates = segment.geometry.map(point => [point.latitude, point.longitude]);
    const line = L.polyline(coordinates, {
      color: COLORS[segment.riskLevel] || COLORS.UNKNOWN,
      weight: 5,
      opacity: .95,
      lineJoin: "round",
      lineCap: "round"
    }).addTo(map);
    routeLayers.push(line);
  });

  addEndpoint(forecast.geometry[0], "A", "start-marker", "Початок маршруту");
  addEndpoint(forecast.geometry.at(-1), "B", "end-marker", "Кінець маршруту");

  forecast.controlPoints.forEach((point, index) => {
    const marker = L.marker([point.latitude, point.longitude], {
      icon: L.divIcon({
        className: "",
        html: createWaypointIcon(),
        iconSize: [14, 14],
        iconAnchor: [7, 7]
      }),
      title: `Контрольна точка ${index + 1}`
    }).addTo(map);
    marker.bindPopup(createWeatherPopup(point, index));
    marker.on("click", () => focusWaypoint(index));
    controlMarkers.push(marker);
    routeLayers.push(marker);
  });

  const bounds = L.latLngBounds(fullGeometry);
  map.fitBounds(bounds, { padding: [34, 34], maxZoom: 13 });
}

export function focusWaypoint(index) {
  const marker = controlMarkers[index];
  if (!marker || !map) return;
  map.panTo(marker.getLatLng());
  marker.openPopup();
}

export function riskLabel(level) {
  return RISK_LABELS[level] || RISK_LABELS.UNKNOWN;
}

export function reasonLabel(reason) {
  return REASON_LABELS[reason] || "Інша причина";
}

export function colorForRisk(level) {
  return COLORS[level] || COLORS.UNKNOWN;
}

function addEndpoint(point, label, markerClass, title) {
  const icon = L.divIcon({
    className: "",
    html: createEndpointIcon(label, markerClass),
    iconSize: [29, 29],
    iconAnchor: [9, 25]
  });
  const marker = L.marker([point.latitude, point.longitude], { icon, title }).addTo(map);
  marker.bindTooltip(title);
  routeLayers.push(marker);
}

function createEndpointIcon(label, markerClass) {
  const marker = document.createElement("span");
  marker.className = `endpoint-icon ${markerClass}`;
  const markerLabel = document.createElement("span");
  markerLabel.textContent = label;
  marker.append(markerLabel);
  return marker;
}

function createWaypointIcon() {
  const marker = document.createElement("span");
  marker.className = "waypoint-marker";
  return marker;
}

function createWeatherPopup(point, index) {
  const container = document.createElement("section");
  container.className = "weather-popup";

  const title = document.createElement("h3");
  title.className = "popup-title";
  title.textContent = `Контрольна точка ${index + 1}`;
  container.append(title);

  const badge = document.createElement("span");
  badge.className = `popup-risk risk-${String(point.riskLevel || "UNKNOWN").toLowerCase()}`;
  badge.textContent = riskLabel(point.riskLevel);
  container.append(badge);

  const arrival = formatDateTime(point.arrivalTime);
  const forecast = formatDateTime(point.forecastTime);
  const weather = point.weather;
  const values = [
    ["Прибуття", arrival],
    ["Час прогнозу", forecast],
    ["Температура", valueOrMissing(weather?.temperatureCelsius, "°C")],
    ["Опади", valueOrMissing(weather?.precipitationMmPerHour, "мм/год")],
    ["Снігопад", valueOrMissing(weather?.snowfallCmPerHour, "см/год")],
    ["Швидкість вітру", valueOrMissing(weather?.windSpeedKmh, "км/год")],
    ["Пориви вітру", valueOrMissing(weather?.windGustKmh, "км/год")],
    ["Видимість", valueOrMissing(weather?.visibilityMeters, "м")]
  ];
  const grid = document.createElement("div");
  grid.className = "popup-grid";
  values.forEach(([label, value]) => {
    const name = document.createElement("span");
    name.textContent = label;
    const content = document.createElement("span");
    content.textContent = value;
    grid.append(name, content);
  });
  container.append(grid);

  const reasons = document.createElement("p");
  reasons.className = "popup-reasons";
  reasons.textContent = point.riskReasons?.length
    ? `Причини: ${point.riskReasons.map(reasonLabel).join(", ")}`
    : "Причин підвищеного ризику немає";
  container.append(reasons);
  return container;
}

function valueOrMissing(value, unit) {
  return value == null ? "Немає даних" : `${formatNumber(value)} ${unit}`;
}

function formatNumber(value) {
  return new Intl.NumberFormat("uk-UA", { maximumFractionDigits: 1 }).format(value);
}

function formatDateTime(value) {
  if (!value) return "Немає даних";
  const date = new Date(value);
  if (Number.isNaN(date.valueOf())) return "Немає даних";
  return new Intl.DateTimeFormat("uk-UA", { dateStyle: "short", timeStyle: "short" }).format(date);
}
