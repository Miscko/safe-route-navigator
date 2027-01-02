# REST API

## Health check

`GET /actuator/health` returns the application health status for container
orchestration. Only the health endpoint is exposed; health details and
components are not returned. No credentials or configuration are exposed.

## Create a route weather forecast

`POST /api/routes/forecast`

Add `?saveHistory=true` to opt in to persisting this forecast. The default is
`false`; no history row is created unless explicitly requested. A successful
saved response retains the same JSON body and adds the `X-Route-History-Id`
response header. If persistence fails, the request returns an error and does
not claim the route was saved.

Content type: `application/json`.

The departure timestamp must be ISO-8601 with an explicit UTC offset. The API
converts it to an `Instant`; a departure time in the past is rejected by the
application service.

### Request

```json
{
  "start": {
    "latitude": 49.8397,
    "longitude": 24.0311
  },
  "destination": {
    "latitude": 49.5535,
    "longitude": 25.5948
  },
  "departureTime": "2027-01-15T12:00:00+02:00"
}
```

`latitude` is in degrees from -90 through 90; `longitude` is in degrees from
-180 through 180. Both coordinates and all request fields are required.

### Successful response

```json
{
  "distanceMeters": 127988.0,
  "durationSeconds": 8450.0,
  "departureTime": "2027-01-15T10:00:00Z",
  "expectedArrivalTime": "2027-01-15T12:20:50Z",
  "overallRisk": "UNKNOWN",
  "riskCounts": {
    "SAFE": 1,
    "WARNING": 0,
    "DANGER": 0,
    "UNKNOWN": 1
  },
  "weatherDataComplete": false,
  "safetyNotice": "Ризик є демонстраційною прогнозною оцінкою і не гарантує безпеку дорожнього руху.",
  "geometry": [
    {"latitude": 49.8397, "longitude": 24.0311},
    {"latitude": 49.7, "longitude": 24.5},
    {"latitude": 49.5535, "longitude": 25.5948}
  ],
  "controlPoints": [
    {
      "index": 0,
      "latitude": 49.8397,
      "longitude": 24.0311,
      "cumulativeDistanceMeters": 0.0,
      "cumulativeElapsedSeconds": 0.0,
      "arrivalTime": "2027-01-15T10:00:00Z",
      "forecastTime": "2027-01-15T10:00:00Z",
      "weather": {
        "temperatureCelsius": 4.2,
        "precipitationMmPerHour": 0.0,
        "snowfallCmPerHour": 0.0,
        "windSpeedKmh": 12.0,
        "windGustKmh": 24.0,
        "visibilityMeters": 10000.0
      },
      "riskLevel": "SAFE",
      "riskReasons": []
    },
    {
      "index": 1,
      "latitude": 49.5535,
      "longitude": 25.5948,
      "cumulativeDistanceMeters": 127988.0,
      "cumulativeElapsedSeconds": 8450.0,
      "arrivalTime": "2027-01-15T12:20:50Z",
      "forecastTime": null,
      "weather": null,
      "riskLevel": "UNKNOWN",
      "riskReasons": ["WEATHER_DATA_UNAVAILABLE"]
    }
  ],
  "segments": [
    {
      "startControlPointIndex": 0,
      "endControlPointIndex": 1,
      "riskLevel": "UNKNOWN",
      "riskReasons": ["WEATHER_DATA_UNAVAILABLE"],
      "geometry": [
        {"latitude": 49.8397, "longitude": 24.0311},
        {"latitude": 49.7, "longitude": 24.5}
      ]
    }
  ]
}
```

The response retains the route's entire original geometry. Segment geometry is
cut from that route polyline and includes its control-point boundaries; it does
not replace road shape with straight lines between controls. Coordinates always
use named `latitude` and `longitude` fields.

Distance is measured in metres and duration/elapsed time in seconds.
Temperature is °C, precipitation mm/hour, snowfall cm/hour, wind and gusts
km/hour, and visibility metres. `forecastTime` is the actual UTC time selected
by the hourly weather provider. If weather for a control point is unavailable,
both its `weather` and `forecastTime` values are `null`; the route response still
returns HTTP 200 and marks that point `UNKNOWN`.

Risk thresholds are demonstrational and require validation. Forecast assessments
are not a guarantee of road safety. Segment risk is an approximation based on
the assessments at adjacent control points.

### Error responses

Errors use Spring `ProblemDetail` JSON (`application/problem+json`) with `type`,
`title`, `status`, and a safe `detail`. Validation failures can also include
`invalidFields`. Internal exception messages, stack traces, upstream response
bodies, credentials, and API keys are not returned.

| Status | Meaning |
|---|---|
| 400 | Invalid JSON, coordinates, required fields, timestamp or past departure |
| 404 | No route found for the supplied coordinates |
| 422 | Route/control-point limit or forecast constraints prevent processing |
| 502 | External service returned an invalid response |
| 503 | External API or its configuration is unavailable |
| 504 | External API timed out |
| 500 | Unexpected internal error |

Authentication errors from an external API are reported as external service
configuration/availability errors, not as user authentication failures.

## Saved route history

History endpoints are intended only for the local single-user MVP. They have no
user authentication or ownership isolation and must not be exposed as a
multi-user public service.

### List saved forecasts

`GET /api/route-history?page=0&size=20`

Pages are zero-based, `size` defaults to 20 and is limited to 1–100. Entries are
ordered newest first by `createdAt`. The response contains summaries and page
metadata:

```json
{
  "items": [
    {
      "id": "00000000-0000-0000-0000-000000000001",
      "startLatitude": 49.8397,
      "startLongitude": 24.0311,
      "destinationLatitude": 49.5535,
      "destinationLongitude": 25.5948,
      "createdAt": "2026-12-30T10:00:00Z",
      "departureTime": "2026-12-30T10:00:00Z",
      "arrivalTime": "2026-12-30T12:20:00Z",
      "distanceMeters": 127988.0,
      "durationSeconds": 8400.0,
      "overallRiskLevel": "UNKNOWN",
      "weatherDataComplete": false
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### Get a saved forecast

`GET /api/route-history/{uuid}`

Returns route summary fields and persisted control-point forecast/weather/risk
details. The response has `forecastStatus: "SAVED_HISTORICAL_FORECAST"` so the UI
can identify it as historical. Full road geometry and segment geometry are not
stored, so this endpoint does not return them or redraw the old route.
Unavailable weather remains `null`, never zero or placeholder data.

### Delete a saved forecast

`DELETE /api/route-history/{uuid}` returns `204 No Content` after deleting the
record and its control points. Unknown UUIDs return `404`.

### History errors

| Status | Meaning |
|---|---|
| 400 | Invalid UUID, page, or size |
| 404 | Saved forecast does not exist |
| 500 | Persistence operation failed; no success header is returned |

## PostgreSQL persistence

The application targets the database `safe_route_navigator`. Set
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and
`SPRING_DATASOURCE_PASSWORD` in the process environment. The default URL is
`jdbc:postgresql://localhost:5432/safe_route_navigator`. Flyway runs versioned
migrations; Hibernate uses `ddl-auto=validate` and never updates the schema.
`spring.jpa.open-in-view` is disabled.

The persisted history intentionally stores route endpoints and control points,
not the complete route polyline or segment geometry.

## Test with Postman

Import `postman/Weather-Aware-Route-Navigator.postman_collection.json`. Its
pre-request script sets `departureTime` to one hour in the future for each
request, formatted as an ISO timestamp with UTC offset. Start the Spring
application locally and send **Create route weather forecast**. This request
uses the real configured providers when sent manually; the automated test suite
uses mocks and never calls external APIs.

## Search for places with Photon

`GET /api/geocoding/search?query=Львів&limit=5&lang=en`

Photon is hosted by HeiGIT at `https://api.heigit.org/photon/v1`; the search
endpoint is `/api`. The application sends `q`, `limit`, and `lang` query
parameters. Unicode and whitespace are URI-encoded by the HTTP client. `limit`
defaults to 5 and must be from 1 to 10. `query` is trimmed and must contain
2–150 Unicode characters. `lang` defaults to `en`, which is supported by the
hosted Photon service. The search text itself can be Ukrainian; `lang` selects
the preferred language of returned place names.

The provider authenticates with the existing `ORS_API_KEY` environment
variable using the `Authorization` header. Keep the key in the process
environment only; never put it in this documentation, source, logs, or Postman.
If the variable is missing, the endpoint responds with 503.

### Successful response

The result is an array sorted in Photon relevance order. Multiple results with
the same name remain separate candidates, and the application never selects
the first result automatically. Coordinates in the Photon response are GeoJSON
`[longitude, latitude]`; response DTOs expose named `latitude` and `longitude`
values in the domain's conventional order.

```json
[
  {
    "name": "Львів",
    "displayName": "Львів, Львівська область, Україна",
    "latitude": 49.8397,
    "longitude": 24.0297,
    "country": "Україна",
    "countryCode": "UA",
    "region": "Львівська область"
  }
]
```

Coordinates above are an illustrative example, not data returned by this
implementation. A search with no matches returns `200 OK` and `[]`. Optional
address attributes such as country, countryCode, and region can be `null`.

### Geocoding errors

Errors use the same safe ProblemDetail format described for the route forecast:

| Status | Meaning |
|---|---|
| 400 | Missing/short/long query, invalid limit or language, or malformed request parameter |
| 502 | Photon returned malformed JSON/GeoJSON, invalid coordinates, or another invalid response |
| 503 | Photon/API key unavailable, external authorization failure, rate limit, or upstream service unavailable |
| 504 | Photon request timed out |
| 500 | Unexpected internal error |

No upstream response body, API key, or stack trace is exposed.

The manual `PhotonSmokeTest` is disabled by default and may be run deliberately
with:

```powershell
.\mvnw.cmd "-Dtest=PhotonSmokeTest" "-Dgeocoding.smoke=true" test
```
