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
