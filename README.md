# RouteWise — Weather-Aware Route Navigator

RouteWise is a local, single-user MVP that combines road routing with
weather-aware risk estimates. Enter a start and destination, choose a departure
time, and review forecast conditions along the planned route.

> **Scope:** this portfolio project has no authentication or user isolation.
> Do not expose it as a public multi-user service. Risk levels are estimates,
> not driving advice or a guarantee of road safety.

## The problem

A point forecast does not describe the conditions a driver may meet along a
long journey. RouteWise samples a driving route, estimates arrival time at each
control point, requests weather for the corresponding forecast hour, and
summarizes weather-related risk with its contributing reasons.

## Features

- Driving route geometry from OpenRouteService (ORS).
- Place suggestions from Photon geocoding.
- Hourly weather from Open-Meteo at route control points.
- Route sampling and weather risk scoring in a framework-independent domain.
- Concurrent forecast retrieval using Java 21 Virtual Threads with a bounded
  concurrency limit.
- Local Caffeine caches for weather and geocoding responses.
- Interactive Leaflet map with OpenStreetMap tiles and risk-colored route
  segments.
- Optional PostgreSQL route history; saving is opt-in and historical records
  are clearly distinguished from current forecasts.
- Flyway schema migrations and a responsive Ukrainian-language frontend.

## Technology

| Area | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4.2.1, Maven |
| Architecture | Layered architecture: API, application, domain, infrastructure, configuration |
| Routing / weather / geocoding | OpenRouteService, Open-Meteo, Photon |
| Persistence | PostgreSQL, JDBC, Spring Data JPA, Hibernate, Flyway |
| Cache | Caffeine |
| Frontend | HTML5, CSS3, Vanilla JavaScript, Leaflet, OpenStreetMap |
| Tests | JUnit 5, WireMock, Testcontainers, H2 for non-PostgreSQL context tests |
| Automation | Docker, Docker Compose, GitHub Actions |

## Architecture

```mermaid
flowchart LR
    Browser["Browser: HTML, CSS, Vanilla JS, Leaflet"]
    API["API: REST controllers, DTOs, validation"]
    App["Application: use cases and ports"]
    Domain["Domain: route, sampling, risk scoring"]
    Cache["Caffeine decorators"]
    ORS["OpenRouteService"]
    Photon["Photon"]
    Meteo["Open-Meteo"]
    Persistence["JPA persistence adapter"]
    DB[("PostgreSQL")]
    Flyway["Flyway migrations"]

    Browser -->|HTTP / JSON| API
    API --> App
    App --> Domain
    App --> Cache
    Cache --> ORS
    Cache --> Photon
    Cache --> Meteo
    App --> Persistence
    Persistence --> DB
    Flyway --> DB
```

### Package layout

All application packages are below
`io.github.Miscko.safe_route_navigator.saferoute`:

| Package | Responsibility |
|---|---|
| `api` | REST controllers, request/response DTOs, validation and error mapping |
| `application` | Use cases, repository/provider ports and application exceptions |
| `domain` | Framework-independent models and route/risk business logic |
| `infrastructure` | ORS, Photon, Open-Meteo, caching and JPA adapters |
| `config` | Spring bean and provider configuration |
| `src/main/resources/static` | Static browser application |
| `src/main/resources/db/migration` | Versioned Flyway SQL migrations |

### Database model

Flyway's `V1__create_route_history.sql` creates:

- `route_history`: route endpoints, creation/departure/arrival times, distance,
  duration, overall risk and weather completeness.
- `route_history_points`: ordered control points, arrival and forecast times,
  nullable weather measurements, risk levels and risk reasons.

Control points reference their route with `ON DELETE CASCADE`. The schema uses
UUID identifiers, timestamp-with-time-zone values, constraints, a unique
`(route_id, point_index)` key and an index for newest-first history. Hibernate
validates mappings; it does not create or update the schema.

## External services and forecast limitations

- **OpenRouteService** supplies the road route and geometry.
- **Photon** supplies ranked place suggestions. A user must explicitly select
  a result; the application does not silently select the first suggestion.
- **Open-Meteo** supplies hourly forecast values. The selected forecast hour is
  rounded up to the next UTC hour, with an exact hour kept unchanged.
- Weather values are forecast approximations at sampled points. Forecast
  availability and accuracy depend on the upstream service and forecast horizon.
- Segment risk is an approximation based on adjacent control-point assessments.
- An unavailable weather result remains unknown; missing values are not replaced
  with fabricated zeros.
- Caffeine is an in-process cache. Its contents are not shared across instances.

See [API.md](API.md) for request/response contracts, status codes and the
Postman collection at
[`postman/Weather-Aware-Route-Navigator.postman_collection.json`](postman/Weather-Aware-Route-Navigator.postman_collection.json).

## Run with Docker Compose

Prerequisites: Docker Engine with Docker Compose v2 and an OpenRouteService API
key for live route/geocoding operations.

1. Copy the example environment file and edit the local copy:

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

   Set `ORS_API_KEY` and a private `POSTGRES_PASSWORD`. The sample intentionally
   contains no credentials. `.env` is ignored by Git and excluded from Docker
   build context. Never commit or share it.

2. Build and start the application and its PostgreSQL 18 database:

   ```powershell
   docker compose up --build -d
   docker compose ps
   ```

   Compose waits until PostgreSQL passes `pg_isready` before starting the
   application. Flyway applies pending migrations at application startup.
   PostgreSQL is not published to a host port; the app is available only on
   `127.0.0.1:8080`.

3. Check health and open the UI:

   ```powershell
   Invoke-RestMethod http://localhost:8080/actuator/health
   Start-Process http://localhost:8080/
   ```

4. Stop containers without deleting the persistent database volume:

   ```powershell
   docker compose down
   ```

The named `postgres_data` volume preserves database data across container
recreation. Do not use `docker compose down -v` unless you explicitly intend to
delete that data.

## Run locally without Docker

Prerequisites: JDK 21, PostgreSQL and the Maven Wrapper. Create an empty
`safe_route_navigator` database and a local PostgreSQL role. Set these variables
in the terminal or IntelliJ run configuration without putting credentials in
project files:

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/safe_route_navigator
SPRING_DATASOURCE_USERNAME=<your-local-role>
SPRING_DATASOURCE_PASSWORD=<your-local-password>
ORS_API_KEY=<your-provider-key>
```

Start the application from the repository root:

```powershell
.\mvnw.cmd spring-boot:run
```

Then open `http://localhost:8080/`. Flyway applies database migrations during
startup. The key is used by server-side integrations; it is not included in
browser JavaScript.

## API overview

Base URL: `http://localhost:8080`

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/actuator/health` | Minimal application health status |
| `GET` | `/api/geocoding/search?query=Львів&limit=5&lang=en` | Place suggestions |
| `POST` | `/api/routes/forecast` | Create a route forecast |
| `POST` | `/api/routes/forecast?saveHistory=true` | Forecast and optionally persist it |
| `GET` | `/api/route-history?page=0&size=20` | List saved forecasts, newest first |
| `GET` | `/api/route-history/{id}` | Read saved historical forecast details |
| `DELETE` | `/api/route-history/{id}` | Delete a saved forecast |

Saving history is disabled by default. A successful opted-in forecast returns
the saved UUID in `X-Route-History-Id` without changing the JSON response body.
The history endpoints are unauthenticated and intended only for this local
single-user MVP.

### Example: route forecast

```powershell
curl.exe -X POST "http://localhost:8080/api/routes/forecast" `
  -H "Content-Type: application/json" `
  -d '{ "start": { "latitude": 49.8397, "longitude": 24.0311 }, "destination": { "latitude": 49.5535, "longitude": 25.5948 }, "departureTime": "2027-01-15T10:00:00+02:00" }'
```

Choose a future departure time when sending a request. The API accepts
ISO-8601 timestamps with an explicit UTC offset.

### Example: geocoding and route history

```text
GET    http://localhost:8080/api/geocoding/search?query=Львів&limit=5&lang=en
GET    http://localhost:8080/api/route-history?page=0&size=20
GET    http://localhost:8080/api/route-history/{id}
DELETE http://localhost:8080/api/route-history/{id}
```

See [API.md](API.md) for complete payloads, response examples and error
semantics. Import the Postman collection to exercise the API manually.

## Tests

Run the full Maven verification suite:

```powershell
.\mvnw.cmd --batch-mode clean verify
```

Unit and adapter tests use JUnit and mocks/WireMock; automated tests do not call
live ORS, Open-Meteo or Photon services. PostgreSQL migration, persistence,
rollback and constraint tests use Testcontainers with PostgreSQL 18 and require
a working Docker engine. GitHub Actions runs these tests on a Docker-enabled
runner and fails if the PostgreSQL integration tests are missing or skipped.

Some optional live-provider smoke tests are disabled by default. They must be
explicitly enabled and may use external API quota.

## GitHub Actions

`.github/workflows/ci.yml` runs for pushes and pull requests targeting `main`.
It checks out the source, configures Temurin Java 21 with Maven dependency
caching, runs `./mvnw clean verify`, verifies PostgreSQL Testcontainers tests
executed, and builds the Docker image without publishing it. Workflow
permissions are limited to `contents: read`.

## Screenshots

Add genuine screenshots captured from a running application here; no sample or
generated screenshots are included:

```text
docs/images/routewise-dashboard.png
docs/images/routewise-forecast-map.png
docs/images/routewise-history.png
```
