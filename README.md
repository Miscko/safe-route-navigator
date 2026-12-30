# Weather-Aware Route Navigator

## Open-Meteo weather forecast

The weather adapter uses the free, non-commercial [Open-Meteo Forecast API](https://open-meteo.com/en/docs)
at `https://api.open-meteo.com/v1/forecast`; no API key is required. Its dedicated
`RestClient` has a 3-second connection timeout and a 10-second response timeout.
Requests use hourly values in GMT/UTC and limit the response to the UTC date
containing the selected forecast hour.

Arrival times are rounded up to the next UTC hour; an arrival exactly on an hour
uses that hour. Temperature, wind, gusts and visibility are hourly forecast values
used as an approximation for the arrival instant. Open-Meteo's `precipitation`
is the preceding-hour total of rain, showers and snow, not rain alone;
`snowfall` is the preceding-hour snowfall accumulation. Those accumulated values
are not instantaneous precipitation rates. Missing individual values remain
`null`; missing forecast hours and malformed or inconsistent responses produce
an explicit provider error.

Run the optional live smoke test manually:

```powershell
.\mvnw.cmd "-Dtest=OpenMeteoSmokeTest" "-Dweather.smoke=true" test
```

Regular automated tests use mocked HTTP responses and do not access the internet.

## Route forecast orchestration

`RouteForecastService` is an application-layer use case. It requests a complete
route through the `RouteProvider` port, uses that route's existing control points,
calculates arrival instants from elapsed seconds, requests weather through the
`WeatherProvider` port, and delegates scoring to the domain `RiskScoringEngine`.
The original route, including its full geometry, is retained in the result.
Individual weather-provider failures mark only the affected point `UNKNOWN`;
segment risks are approximations derived from the assessments at their adjacent
control points.

Weather requests run on a Spring-managed Java 21 virtual-thread executor. The
default per-application concurrency limit is four (`route.forecast.weather-concurrency`),
and the maximum control points accepted per route is 100
(`route.forecast.max-control-points`). Both settings can be overridden through
Spring configuration. Results are returned in route order regardless of request
completion order.

Run the optional live end-to-end route/weather smoke test manually:

```powershell
.\mvnw.cmd "-Dtest=RouteForecastSmokeTest" "-Droute.forecast.smoke=true" test
```

The smoke test calls the configured OpenRouteService and Open-Meteo adapters;
regular automated tests use mocks and do not access the internet.

## REST API

Start the application with `.\mvnw.cmd spring-boot:run`, then send a
`POST http://localhost:8080/api/routes/forecast` request. The endpoint contract,
error statuses, and a Postman collection are documented in [API.md](API.md) and
[`postman/Weather-Aware-Route-Navigator.postman_collection.json`](postman/Weather-Aware-Route-Navigator.postman_collection.json).
Requests use ISO-8601 `OffsetDateTime`; coordinates are validated before the
application service is called.

## Photon geocoding

The application also provides `GET /api/geocoding/search?query=Львів&limit=5&lang=en`
through HeiGIT's hosted Photon endpoint at `https://api.heigit.org/photon/v1`.
It uses the existing `ORS_API_KEY` environment variable in the `Authorization`
header; the key is not stored in application files. The endpoint returns ordered
place suggestions for explicit user selection and does not choose a route
endpoint automatically. Import the Postman collection to try Lviv, Ternopil,
and invalid-query examples. See [API.md](API.md) for request details and status
codes. The optional `PhotonSmokeTest` requires `-Dgeocoding.smoke=true` and is
not part of regular automated runs.

## Frontend

The Ukrainian, responsive Vanilla JavaScript interface is served by Spring Boot
from `src/main/resources/static` at `http://localhost:8080/`. It uses Leaflet
1.9.4 and OpenStreetMap tiles with visible attribution. The map uses the original
route geometry and each backend-provided segment geometry; it does not calculate
or approximate road geometry in the browser. Place selection uses the Photon
geocoding REST endpoint, while route/weather data comes from
`POST /api/routes/forecast`.

### Start and manually verify

1. Ensure `ORS_API_KEY` is configured in the environment for the Spring process.
   The key is never used by the browser.
2. From the project root, run `.\mvnw.cmd spring-boot:run`.
3. Open `http://localhost:8080/` and search for **Львів** and **Тернопіль**.
4. Choose a specific suggestion for both fields. Change a selected name and
   verify that the previous coordinate selection is cleared.
5. Set a future departure time and build the route. Inspect the summary, full
   route line, colored risk segments and control-point markers.
6. Open a control-point popup and confirm it shows arrival/forecast times,
   weather values (or “Немає даних”), risk and translated reasons.
7. Test a short geocoding query and a route whose provider fails; confirm that
   the UI displays a safe Ukrainian error message. Search and build a second
   route to confirm old map layers are removed.
8. Use browser responsive mode or a phone-sized viewport to verify the vertical
   mobile layout, form, map, summary and waypoint list.

The OSM public tile service is used under its published usage policy. The UI
does not prefetch or bulk-download tiles. Displayed risk levels are
demonstrational forecasts, not safety guarantees.

## PostgreSQL route history

Forecasts are saved only when requested with
`POST /api/routes/forecast?saveHistory=true`; otherwise route calculation stays
non-persistent. The response body remains unchanged and the saved UUID is
returned in `X-Route-History-Id`. The history page exposes summary/detail and
delete endpoints. The frontend checkbox is unchecked by default, and saved
forecasts are explicitly marked historical. Historical geometry is not
reconstructed because the full road polyline is not stored.

The history endpoints are for the local single-user MVP only. They are not
authenticated and are not suitable for a public multi-user deployment.

### Persistence concepts

- **PostgreSQL** is the relational database storing durable route-history rows.
- **JDBC** is the Java driver protocol/API used by the application to connect to
  PostgreSQL; the PostgreSQL JDBC driver is supplied by the dependency.
- **JPA** defines Java persistence mappings. **Hibernate** is the JPA
  implementation that maps entities and performs SQL operations.
- **Spring Data repositories** provide CRUD and paged query methods. The
  application depends on a repository port; its JPA adapter implements that
  port so domain models do not depend on JPA.
- **Flyway** applies ordered SQL migrations (`db/migration/V1__...sql`). Hibernate
  is configured with `ddl-auto=validate`: it checks mappings against the
  migrated schema and does not create or update tables.
- **`@Transactional`** wraps the save/delete unit of work. The route and all
  control points commit together or roll back together. External ORS and weather
  HTTP calls finish before the history save transaction starts.
- **Entity lifecycle** means JPA-managed entities are loaded, changed and
  persisted within a transaction. The REST API returns DTOs/domain values, never
  those entities.
- **Lazy/Eager loading** controls when relationships are fetched. The route's
  `OneToMany` points and each point's `ManyToOne` route use `LAZY`; details use
  an explicit entity graph to load points in one query. Summary pages do not
  load points they do not need.
- **N+1** occurs when one query for a page is followed by a separate query per
  row to load its children. The list returns route summaries only; detail
  retrieval fetches the point collection explicitly.
- **PK/FK** are primary/foreign keys. UUID primary keys identify history rows;
  the points' foreign key uses `ON DELETE CASCADE`. A unique `(route_id,
  point_index)` constraint prevents duplicate point positions. Indexes support
  newest-first history sorting.

### Create the local database and configure IntelliJ IDEA

1. Install PostgreSQL and ensure its local server is running. Connect to the
   PostgreSQL administration database using `psql` or IntelliJ's **Database**
   tool window.
2. Create the empty application database, for example in `psql`:

   ```sql
   CREATE DATABASE safe_route_navigator;
   ```

3. Use your local PostgreSQL role, or create a dedicated login role and set its
   password interactively with PostgreSQL's `\password` command. Do not put that
   password in project files or source control.
4. In IntelliJ IDEA, open **Run → Edit Configurations…**, select the Spring Boot
   application configuration, and add these environment variables:
   `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/safe_route_navigator`,
   `SPRING_DATASOURCE_USERNAME=<your PostgreSQL role>`, and
   `SPRING_DATASOURCE_PASSWORD=<your local database password>`. Keep the run
   configuration local and do not commit it. The same variables must be present
   for Maven runs.
5. Start `SafeRouteNavigatorApplication`. Flyway applies V1 on startup and
   Hibernate validates the schema. Check the startup logs for a successful
   application start; never print passwords or provider API keys.
6. In IntelliJ's Database tool window, add a PostgreSQL data source using the
   same local URL and credentials. Refresh the schema and inspect
   `route_history`, `route_history_points`, their PK/FK constraints and the
   `flyway_schema_history` migration record.
7. Import the Postman collection, run **Create route weather forecast**, and
   verify it does not save by default. Then run **Create route forecast and save
   history**, inspect `X-Route-History-Id`, list/get the entry, and delete it.
   The collection's requests use actual external integrations when run manually.

### Persistence integration tests

The normal test suite uses an in-memory H2 database only to boot unrelated
Spring application-context tests; Flyway is disabled for that test setup. H2 is
**not** used to validate PostgreSQL SQL or the migration. PostgreSQL migration,
constraints, nullable weather, rollback and repository behavior are tested by
`RouteHistoryPostgresIntegrationTest` with Testcontainers when Docker is
available. Docker is unavailable in the current environment, so those container
tests are skipped here.

For a machine without Docker, create a separate, disposable PostgreSQL test
database named `safe_route_navigator_test`, then set the datasource environment
variables to that test database and run:

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/safe_route_navigator_test"
$env:SPRING_DATASOURCE_USERNAME = "your-test-role"
# Set SPRING_DATASOURCE_PASSWORD in the local shell/IDE environment; do not save it in project files.
.\mvnw.cmd "-Droute.persistence.integration=true" "-Dtest=ExternalPostgresProfileTest" test
```

The `postgres-it` profile runs Flyway and `ddl-auto=validate` against that
PostgreSQL test database. Never point integration tests at a working or
production database.

## Локальне кешування Caffeine

Caffeine — це швидкий thread-safe кеш у пам’яті одного екземпляра застосунку.
`Cache HIT` означає, що потрібне значення вже знайдено в кеші; `Cache MISS` —
що для нього виконується завантаження з відповідного провайдера. TTL (time to
live) визначає строк життя запису від моменту запису: погодний прогноз зберігається
10 хвилин, а непорожній результат геокодування — 24 години. `expireAfterWrite`
не продовжує строк життя при читанні. Коли розмір досягає ліміту, eviction
видаляє записи за внутрішньою політикою Caffeine; ліміти за замовчуванням — 10 000
погодних записів і 5 000 пошукових результатів.

`CachedWeatherProvider` і `CachedGeocodingProvider` — декоратори портів:
вони обгортають наявні HTTP-адаптери та додають кешування, не змінюючи
application- чи domain-контракти й не створюючи додаткових HTTP-клієнтів.
Погодні ключі містять точні координати та годину, округлену вгору тим самим
методом, що використовується Open-Meteo. Неповні знімки погоди, порожні
результати геокодування та помилки провайдерів не кешуються. Для геокодування
ключ враховує нормалізований текст, limit і мову.

Локальний кеш достатній для поточного MVP: він не додає сервіс для розгортання,
мережеву затримку чи окрему інфраструктуру. Його вміст не спільний між
екземплярами застосунку; розподілений Redis-кеш можна розглядати, якщо з’явиться
потреба в кластеризації. Virtual Threads і надалі виконують погодні HTTP-запити:
після першого завантаження конкурентні запити з тим самим ключем об’єднуються
атомарним завантаженням Caffeine, а подальші запити читають кеш без HTTP-виклику.
Кеш не змінює наявний Semaphore-ліміт конкурентних погодних запитів.

Параметри можна змінювати в `application.properties` або через environment/
command-line overrides: `route.cache.enabled`, `route.cache.weather.ttl`,
`route.cache.weather.maximum-size`, `route.cache.geocoding.ttl` і
`route.cache.geocoding.maximum-size`. `CacheStatistics.snapshot()` надає лише
hitCount, missCount та evictionCount окремо для погоди й геокодування; ключі,
координати, адреси та API-ключі в статистику не потрапляють.
