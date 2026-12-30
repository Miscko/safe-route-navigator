import {
  ApiError,
  buildForecast,
  deleteRouteHistory,
  getRouteHistory,
  listRouteHistory
} from "./api.js";
import { attachAutocomplete } from "./geocoding.js";
import { clearRouteLayers, colorForRisk, focusWaypoint, initializeMap, renderForecast, riskLabel } from "./map.js";

const form = document.getElementById("route-form");
const startInput = document.getElementById("start-location");
const destinationInput = document.getElementById("destination-location");
const departureInput = document.getElementById("departure-time");
const submitButton = document.getElementById("submit-route");
const formError = document.getElementById("form-error");
const statusRegion = document.getElementById("page-status");
const summary = document.getElementById("route-summary");
const waypointsSection = document.getElementById("waypoints-section");

let startSelection = null;
let destinationSelection = null;
let loading = false;

initializeMap("map");
const startAutocomplete = attachAutocomplete(startInput, { onSelect: place => { startSelection = place; } });
const destinationAutocomplete = attachAutocomplete(destinationInput, { onSelect: place => { destinationSelection = place; } });
setTimezoneLabel();
setDefaultDepartureTime();
document.getElementById("refresh-history").addEventListener("click", loadRouteHistory);
document.getElementById("close-history-detail").addEventListener("click", () => {
  document.getElementById("history-detail").hidden = true;
});
loadRouteHistory();

form.addEventListener("submit", async event => {
  event.preventDefault();
  clearError();
  if (loading) return;

  startSelection = startAutocomplete.getSelection();
  destinationSelection = destinationAutocomplete.getSelection();
  if (!startSelection || !destinationSelection) {
    showError("Оберіть початкову точку та місце призначення зі списків підказок.");
    return;
  }
  const departureDate = parseLocalDateTime(departureInput.value);
  if (!departureDate || departureDate.getTime() <= Date.now()) {
    showError("Вкажіть коректний майбутній час виїзду у вашому часовому поясі.");
    departureInput.focus();
    return;
  }

  setLoading(true);
  clearRouteLayers();
  summary.hidden = true;
  waypointsSection.hidden = true;
  document.getElementById("map-caption").textContent = "Оновлюємо маршрут…";
  document.getElementById("map-point-count").textContent = "";
  statusRegion.textContent = "Будуємо маршрут і отримуємо прогноз погоди.";
  try {
    const result = await buildForecast({
      start: { latitude: startSelection.latitude, longitude: startSelection.longitude },
      destination: { latitude: destinationSelection.latitude, longitude: destinationSelection.longitude },
      departureTime: departureDate.toISOString(),
      saveHistory: document.getElementById("save-history").checked
    });
    displayForecast(result.body);
    const historyId = result.headers.get("X-Route-History-Id");
    if (historyId) {
      document.getElementById("history-save-status").textContent = `Збережено в історії (${historyId}).`;
      await loadRouteHistory();
      statusRegion.textContent = "Маршрут і прогноз готові; прогноз збережено в історії.";
    } else {
      document.getElementById("history-save-status").textContent = "";
      statusRegion.textContent = "Маршрут і погодний прогноз готові.";
    }
  } catch (error) {
    showError(localizeApiError(error));
    document.getElementById("map-caption").textContent = "Не вдалося оновити маршрут";
    statusRegion.textContent = "Не вдалося побудувати маршрут.";
  } finally {
    setLoading(false);
  }
});

function displayForecast(forecast) {
  renderForecast(forecast);
  summary.hidden = false;
  waypointsSection.hidden = false;

  document.getElementById("stat-distance").textContent =
    `${formatNumber(forecast.distanceMeters / 1000, 1)} км`;
  document.getElementById("stat-duration").textContent = formatDuration(forecast.durationSeconds);
  document.getElementById("stat-departure").textContent = formatDateTime(forecast.departureTime);
  document.getElementById("stat-arrival").textContent = formatDateTime(forecast.expectedArrivalTime);

  const riskBadge = document.getElementById("overall-risk-badge");
  riskBadge.textContent = riskLabel(forecast.overallRisk);
  riskBadge.className = `risk-badge risk-${String(forecast.overallRisk || "UNKNOWN").toLowerCase()}`;

  const counts = forecast.riskCounts || {};
  document.getElementById("count-safe").textContent = counts.SAFE ?? 0;
  document.getElementById("count-warning").textContent = counts.WARNING ?? 0;
  document.getElementById("count-danger").textContent = counts.DANGER ?? 0;
  document.getElementById("count-unknown").textContent = counts.UNKNOWN ?? 0;
  document.getElementById("weather-completeness").textContent = forecast.weatherDataComplete
    ? "Погодні дані доступні для всіх контрольних точок."
    : "Для частини контрольних точок погодні дані відсутні.";
  document.getElementById("safety-notice").textContent = forecast.safetyNotice || "";
  document.getElementById("map-caption").textContent = "Маршрут і прогноз ризику";
  document.getElementById("map-point-count").textContent =
    `${forecast.controlPoints.length} контрольних точок`;

  const list = document.getElementById("waypoint-list");
  list.replaceChildren();
  forecast.controlPoints.forEach((point, index) => {
    const item = document.createElement("li");
    const button = document.createElement("button");
    button.type = "button";
    button.className = "waypoint-button";
    button.addEventListener("click", () => focusWaypoint(index));

    const marker = document.createElement("span");
    marker.className = "waypoint-index";
    marker.textContent = String(index + 1);
    const details = document.createElement("span");
    details.className = "waypoint-main";
    const title = document.createElement("span");
    title.className = "waypoint-name";
    title.textContent = index === 0 ? startSelection.displayName
      : index === forecast.controlPoints.length - 1 ? destinationSelection.displayName
        : `Точка ${index + 1} · ${formatDistance(point.cumulativeDistanceMeters)}`;
    const time = document.createElement("span");
    time.className = "waypoint-time";
    time.textContent = `${formatDateTime(point.arrivalTime)} · ${riskLabel(point.riskLevel)}`;
    details.append(title, time);
    const risk = document.createElement("span");
    risk.className = `waypoint-risk ${String(point.riskLevel || "UNKNOWN").toLowerCase()}`;
    risk.style.backgroundColor = colorForRisk(point.riskLevel);
    risk.setAttribute("aria-label", riskLabel(point.riskLevel));
    button.append(marker, details, risk);
    item.append(button);
    list.append(item);
  });
  document.getElementById("waypoint-total").textContent = forecast.controlPoints.length;
  summary.scrollIntoView({ behavior: "smooth", block: "nearest" });
}

function parseLocalDateTime(value) {
  if (!value) return null;
  const date = new Date(value);
  return Number.isNaN(date.valueOf()) ? null : date;
}

function setDefaultDepartureTime() {
  const date = new Date(Date.now() + 60 * 60 * 1000);
  date.setMinutes(Math.ceil(date.getMinutes() / 5) * 5, 0, 0);
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  departureInput.value = local.toISOString().slice(0, 16);
}

function setTimezoneLabel() {
  const zone = Intl.DateTimeFormat().resolvedOptions().timeZone || "локальному часовому поясі";
  document.getElementById("timezone-label").textContent = `Час указується у вашому часовому поясі (${zone}); API отримає UTC.`;
}

function setLoading(value) {
  loading = value;
  submitButton.disabled = value;
  submitButton.querySelector(".button-label").textContent = value ? "Будуємо маршрут…" : "Побудувати маршрут";
  submitButton.setAttribute("aria-busy", String(value));
}

function showError(message) {
  formError.textContent = message;
  formError.hidden = false;
  formError.scrollIntoView({ behavior: "smooth", block: "nearest" });
}

function clearError() {
  formError.textContent = "";
  formError.hidden = true;
}

function localizeApiError(error) {
  if (!(error instanceof ApiError)) return "Сталася неочікувана помилка. Спробуйте ще раз.";
  switch (error.status) {
    case 0: return "Не вдалося з’єднатися із сервером. Перевірте, чи застосунок запущено.";
    case 400: return "Некоректні дані запиту. Перевірте місця та час виїзду.";
    case 404: return "Маршрут між вибраними місцями не знайдено.";
    case 422: return "Маршрут не вдалося обробити через його обмеження.";
    case 502: return "Зовнішній сервіс повернув некоректну відповідь. Спробуйте пізніше.";
    case 503: return "Сервіс маршрутизації або прогнозу тимчасово недоступний.";
    case 504: return "Зовнішній сервіс не відповів вчасно. Спробуйте ще раз.";
    default: return "Внутрішня помилка сервера. Спробуйте пізніше.";
  }
}

function formatDuration(seconds) {
  const minutesTotal = Math.round(seconds / 60);
  const hours = Math.floor(minutesTotal / 60);
  const minutes = minutesTotal % 60;
  return hours > 0 ? `${hours} год ${minutes} хв` : `${minutes} хв`;
}

function formatDistance(meters) {
  return `${formatNumber(meters / 1000, 1)} км`;
}

function formatNumber(value, maximumFractionDigits = 1) {
  return new Intl.NumberFormat("uk-UA", { maximumFractionDigits }).format(value);
}

function formatDateTime(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.valueOf()) ? "—"
    : new Intl.DateTimeFormat("uk-UA", { dateStyle: "short", timeStyle: "short" }).format(date);
}

async function loadRouteHistory() {
  const error = document.getElementById("history-error");
  error.hidden = true;
  try {
    const page = await listRouteHistory();
    renderHistoryList(page.items || []);
  } catch (failure) {
    error.textContent = historyErrorMessage(failure);
    error.hidden = false;
  }
}

function renderHistoryList(items) {
  const list = document.getElementById("history-list");
  const empty = document.getElementById("history-empty");
  list.replaceChildren();
  empty.hidden = items.length > 0;
  items.forEach(item => {
    const row = document.createElement("li");
    row.className = "history-item";
    const open = document.createElement("button");
    open.type = "button";
    open.className = "history-open";
    const title = document.createElement("strong");
    title.textContent = `${formatCoordinate(item.startLatitude, item.startLongitude)} → ${formatCoordinate(item.destinationLatitude, item.destinationLongitude)}`;
    const info = document.createElement("span");
    info.textContent = `${formatDateTime(item.createdAt)} · ${riskLabel(item.overallRiskLevel)} · ${formatDistance(item.distanceMeters)}`;
    open.append(title, info);
    open.addEventListener("click", () => showHistoryDetail(item.id));

    const remove = document.createElement("button");
    remove.type = "button";
    remove.className = "history-delete";
    remove.textContent = "Видалити";
    remove.setAttribute("aria-label", "Видалити збережений маршрут");
    remove.addEventListener("click", () => removeHistoryItem(item.id));
    row.append(open, remove);
    list.append(row);
  });
}

async function showHistoryDetail(id) {
  const error = document.getElementById("history-error");
  error.hidden = true;
  try {
    const history = await getRouteHistory(id);
    renderHistoryDetail(history);
  } catch (failure) {
    error.textContent = historyErrorMessage(failure);
    error.hidden = false;
  }
}

function renderHistoryDetail(history) {
  const panel = document.getElementById("history-detail");
  const content = document.getElementById("history-detail-content");
  content.replaceChildren();
  const overview = document.createElement("p");
  overview.className = "history-point";
  overview.textContent = `${formatCoordinate(history.startLatitude, history.startLongitude)} → ${formatCoordinate(history.destinationLatitude, history.destinationLongitude)} · ${formatDistance(history.distanceMeters)} · ${formatDuration(history.durationSeconds)} · ${riskLabel(history.overallRiskLevel)}`;
  content.append(overview);

  (history.points || []).forEach(point => {
    const card = document.createElement("article");
    card.className = "history-point";
    const title = document.createElement("strong");
    title.textContent = `Контрольна точка ${point.index + 1} · ${riskLabel(point.riskLevel)}`;
    const arrival = document.createElement("span");
    arrival.textContent = `Прибуття: ${formatDateTime(point.arrivalTime)}`;
    const forecast = document.createElement("span");
    forecast.textContent = `Час прогнозу: ${point.forecastTime ? formatDateTime(point.forecastTime) : "Немає даних"}`;
    const weather = point.weather;
    const values = document.createElement("span");
    values.textContent = weather
      ? `Температура: ${formatNullable(weather.temperatureCelsius, "°C")}; опади: ${formatNullable(weather.precipitationMmPerHour, " мм/год")}; снігопад: ${formatNullable(weather.snowfallCmPerHour, " см/год")}; вітер: ${formatNullable(weather.windSpeedKmh, " км/год")}; пориви: ${formatNullable(weather.windGustKmh, " км/год")}; видимість: ${formatNullable(weather.visibilityMeters, " м")}`
      : "Погодні дані: немає даних";
    const reasons = document.createElement("span");
    reasons.textContent = `Причини: ${(point.riskReasons || []).map(riskReasonLabel).join(", ") || "немає"}`;
    card.append(title, arrival, forecast, values, reasons);
    content.append(card);
  });
  panel.hidden = false;
  panel.scrollIntoView({ behavior: "smooth", block: "nearest" });
}

async function removeHistoryItem(id) {
  if (!window.confirm("Видалити цей збережений маршрут з історії?")) return;
  try {
    await deleteRouteHistory(id);
    document.getElementById("history-detail").hidden = true;
    await loadRouteHistory();
  } catch (failure) {
    const error = document.getElementById("history-error");
    error.textContent = historyErrorMessage(failure);
    error.hidden = false;
  }
}

function formatCoordinate(latitude, longitude) {
  return `${formatNumber(latitude, 4)}, ${formatNumber(longitude, 4)}`;
}

function formatNullable(value, suffix = "") {
  return value == null ? "Немає даних" : `${formatNumber(value, 1)}${suffix}`;
}

function historyErrorMessage(error) {
  if (!(error instanceof ApiError)) return "Не вдалося завантажити історію. Спробуйте ще раз.";
  if (error.status === 404) return "Збережений маршрут не знайдено.";
  if (error.status === 400) return "Некоректні параметри запиту історії.";
  return "Не вдалося виконати операцію з історією. Перевірте доступність бази даних.";
}

function riskReasonLabel(reason) {
  const labels = {
    PRECIPITATION: "Опади",
    HEAVY_PRECIPITATION: "Сильні опади",
    POTENTIAL_ICE: "Можлива ожеледиця",
    SNOWFALL: "Снігопад",
    STRONG_WIND: "Сильний вітер",
    DANGEROUS_WIND_GUSTS: "Небезпечні пориви вітру",
    LIMITED_VISIBILITY: "Обмежена видимість",
    WEATHER_DATA_UNAVAILABLE: "Погодні дані недоступні"
  };
  return labels[reason] || reason;
}
