# Lekker Weertje?

A European weather Android app: readable forecasts, multi-model comparison, radar nowcasting and official alerts. The UI uses ocean-blue weather gradients and glass-inspired surfaces.

## Current MVP

- Kotlin + Jetpack Compose Android app.
- Home screen wired to live Open-Meteo forecast data; Utrecht is the default location.
- Hourly temperatures, precipitation probability, WMO condition icons, feels-like temperature, current relative humidity, wind and daily highs/lows. Current precipitation amounts are locale-formatted and invalid or negative readings are hidden.
- Location picker searches places/postcodes through Open-Meteo Geocoding on explicit submit (no autocomplete); saved favorites are stored locally, validated and normalized when loaded, deduplicated and capped at 20. The device location is requested only after the user taps the dedicated button; Utrecht remains the fallback.
- Refresh action re-fetches the forecast.
- Forecasts are cached locally per approximate coordinates and model. If requests fail, cached values are shown with their saved timestamp and an offline label; no app backend is used.
- The Models tab includes a compact data-status summary counting selected models with live data, cached fallback, unavailable data and pending requests, with contextual messaging. Model refreshes also reuse the existing results when GPS movement stays within the same five-decimal forecast-cache coordinate key, avoiding redundant requests from sub-meter location jitter. Forecast retrieval timestamps also show relative age (minutes/hours/days) alongside the absolute time; data older than 12 hours is flagged as potentially stale. It loads KNMI HARMONIE, DWD ICON-EU, ECMWF IFS and NOAA GFS separately and compares their live current conditions. Model selection is customizable and persisted locally; only enabled models are fetched. A dedicated refresh control reloads enabled model runs without refreshing the main forecast. Each model card also shows its current WMO weather condition (icon and description) and compares current wind speed/direction, feels-like temperature and daily precipitation total, with temperature/wind units and precipitation unit supplied by the API.
- Interactive hourly charts now map touch selection to the actual plotted area, so taps near chart edges select the nearest plotted hour rather than being offset by internal margins.
- Interactive 24-hour hourly temperature comparison chart across selected models, aligned by local forecast timestamp with missing hours left blank and °C/°F conversion. Tap the chart to select an hour and inspect each model's value and model spread (not a confidence interval). A third hourly chart compares wind speed and direction for selected models over the next 24 hours; tap to inspect the selected hour, and speeds follow the app's Beaufort (default), km/u, m/s or mph setting; Beaufort is displayed as discrete force levels with step-style chart lines. A second hourly chart compares ensemble-based precipitation probability (%) over the same timestamp-aligned window. Tap the chart to select an hour and inspect per-model probabilities, range, average and model count; spread is explicitly not a confidence interval. Also includes the 5-day daily maximum/minimum temperatures, precipitation totals, and daily maximum precipitation probability chart; tap a day and toggle model series. Dates are aligned by calendar date across models, so a missing day or differing response order cannot shift values into the wrong date. Rainfall totals and daily precipitation chances are grouped bars (chance is fixed to 0–100%); temperature series remain lines. A selected day also shows the available models' range, average and spread (not a confidence score); probability spread is reported in percentage points.
- Radar tab uses KNMI's radar pySTEPS nowcast through anonymous WMS. It discovers layer/time dimensions and displays a map and frame timeline/playback when available; timestamps within two minutes of now are labeled “Nu”, and future offsets are rounded to the nearest minute. Playback explicitly buffers frames on user request, reports progress, then advances locally at the configured dwell; WMS calls remain paced at ≥1.1 s and decoded images are sampled to 500×326 to bound memory. No API key or backend is needed.
- Alerts tab reads keyless MeteoAlarm Atom feeds for the Netherlands, Belgium and Germany. Users can select one or more countries; the selection is persisted locally and only selected feeds are fetched on manual refresh or country changes. Displays severity, area, validity and details, with timestamps converted to the device's local time and clear labels for unparseable dates. The last successful feed update is retained on complete failures and a warning appears after 30 minutes (or after a significant device-clock rollback), plus attribution and safety disclaimer. Detail cards include a safe HTTPS-only link to the official warning source.
- Settings: persistent Celsius/Fahrenheit and km/h, m/s or mph preferences, plus source and privacy information.
- JVM tests cover cache serialization/keying and partial-current cache validation (including humidity-only observations), weather display formatting (including locale-aware precipitation decimals and validation of current/daily amounts, trimmed/missing unit labels, relative-humidity range validation, and compass-direction normalization for negative and out-of-range degrees), model-spread calculations, hourly chart timestamp alignment and invalid-value filtering, radar metadata/frame parsing, secure MeteoAlarm CAP/Atom parsing and geocoding result mapping/validation, and persisted favorite sanitization.
- Accessibility: the two hourly comparison charts expose TalkBack custom actions to move the selected hour backward/forward in addition to touch selection; selected hour/value summaries remain readable. Manual device verification is still required. The 5-day comparison chart also exposes TalkBack actions for previous/next day.
- Initial accessibility pass: labeled/selected bottom navigation, screen-reader descriptions for hourly forecast cards and location action, radio semantics for chart/date and settings selectors, checkbox semantics for model visibility, and a labeled radar timeline. Manual TalkBack, contrast and large-font verification remain outstanding.

## Build and checks

Android Studio with JDK 17 and Gradle 8.13 (Android Gradle Plugin 8.13.x). CI runs:

```sh
gradle testDebugUnitTest
gradle lintDebug
gradle assembleDebug
```

On successful CI runs, the workflow publishes the **debug APK**, a SHA-256 checksum, and a `build-metadata.txt` provenance manifest as a short-lived validation artifact (7-day retention). CI verifies the checksum and asserts that every provenance field matches the actual GitHub run context; it also validates the UTC timestamp format before upload. The manifest records repository, branch, commit SHA, workflow, run number/ID and UTC generation time. For candidate validation, download the artifact from the exact run for the intended commit, run `sha256sum -c app-debug.apk.sha256`, and compare all manifest identity fields with that run in GitHub; record the run URL and APK SHA-256. A checksum alone is not provenance evidence. If GitHub exposes an archive digest, record it separately; it validates the ZIP, not the extracted APK. Debug artifacts expire after 7 days, so preserve the run URL and validation evidence in the candidate record rather than assuming the download remains available. This artifact is for smoke-testing only and is not a signed or release-ready APK.

## Data sources and terms

- **Forecast and geocoding:** Open-Meteo APIs, no API key for this MVP. NOAA GFS is included through Open-Meteo's `ncep_gfs_global` model (global coverage, approximately 13 km, 6-hourly cycles). Open-Meteo attribution applies; review the current terms and attribution before distribution. Geocoding is global, language-aware and based on GeoNames. Searches are sent only when the user submits; favorites are stored on-device. The free API is non-commercial and has published shared limits (10,000/day, 5,000/hour, 600/minute); CC BY 4.0 attribution is required. Review current terms before distributing. Forecast data is not official warning information.
- **Radar / nowcast:** KNMI's *Precipitation - 5 minute radar nowcast over The Netherlands up to 2 hours ahead* (pySTEPS, 1 km grid, 25 frames at 5-minute steps), CC BY 4.0. The app uses anonymous KNMI WMS; it is shared, rate-limited (1 request/second and 1,000 requests/hour shared), and best-effort. Radar extrapolation may miss new showers. KNMI attribution is shown in-app.
- **Warnings:** MeteoAlarm feeds for NL/BE/DE. Feed delays are possible; these are not a replacement for NL-Alert or official safety channels.

## Release readiness

See [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md). Release signing, store assets, privacy-policy review, endpoint-by-endpoint provider evidence and hands-on accessibility/device testing are not completed or claimed by CI. The validation record contains a provider evidence ledger that must be populated from current official sources and reconciled with runtime behavior.

## Roadmap

- Completed: forecast MVP, optional device location, client-only place search and saved favorites, model comparison and interactive 5-day chart, KNMI radar/nowcast, MeteoAlarm warnings, local offline cache, parsing/formatting tests and initial accessibility semantics.
- Completed: CI Android lint and release checklist; manual release validation, signing, privacy-policy review and store prep remain.
- Completed: user-selectable alert countries (NL/BE/DE), persisted locally; only selected feeds are fetched and partial failures are surfaced.
- Completed: model spread summary for the selected chart day, including min/max range, mean, and number of available models; clearly presented as disagreement, not reliability. The hourly temperature chart is also interactive: selecting a timestamp highlights the chart and displays per-model values and spread. Completed: 24-hour model precipitation-probability comparison, timestamp-aligned and bounded to valid 0–100% values, with a clear ensemble-based explanation.
- Completed: added NOAA GFS (`ncep_gfs_global`) as a global model alongside the European/regional models.
- Completed: model selection is persisted on-device, at least one model must remain enabled, and disabled models are skipped to reduce unnecessary requests.
- Completed: selected model runs can be refreshed separately from the home forecast, and model cards compare wind and apparent temperature in the selected units.
- Completed: the 5-day chart also compares daily precipitation sums and daily maximum precipitation probability. Both are grouped bars (probability fixed to 0–100%, spread in percentage points); chart series are aligned by ISO calendar date and handle missing/malformed dates.

See [agent.md](agent.md) for coding-agent instructions.
