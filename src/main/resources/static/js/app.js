import { ApiError, buildForecast } from "./api.js";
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
    const forecast = await buildForecast({
      start: { latitude: startSelection.latitude, longitude: startSelection.longitude },
      destination: { latitude: destinationSelection.latitude, longitude: destinationSelection.longitude },
      departureTime: departureDate.toISOString()
    });
    displayForecast(forecast);
    statusRegion.textContent = "Маршрут і погодний прогноз готові.";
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
