const API_ROOT = "/api";

export class ApiError extends Error {
  constructor(status, problem) {
    super(problem?.detail || "");
    this.name = "ApiError";
    this.status = status;
    this.problem = problem;
  }
}

async function request(path, options = {}) {
  let response;
  try {
    response = await fetch(`${API_ROOT}${path}`, {
      ...options,
      headers: { Accept: "application/json, application/problem+json", ...options.headers }
    });
  } catch (error) {
    if (error.name === "AbortError") throw error;
    throw new ApiError(0, null);
  }

  const contentType = response.headers.get("content-type") || "";
  const body = contentType.includes("json") ? await response.json().catch(() => null) : null;
  if (!response.ok) throw new ApiError(response.status, body);
  return body;
}

export function searchPlaces(query, { limit = 5, language = "en", signal } = {}) {
  const params = new URLSearchParams({ query, limit: String(limit), lang: language });
  return request(`/geocoding/search?${params}`, { signal });
}

export function buildForecast({ start, destination, departureTime }) {
  return request("/routes/forecast", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ start, destination, departureTime })
  });
}
