# Agent instructions — Lekker Weertje?

## Product
Create a polished Europe-focused weather app for Android. Style: dark ocean blues, atmospheric weather gradients, translucent glass-inspired surfaces, subtle strokes, legible type. Keep the design Android-native and accessible rather than copying iOS controls.

## Current implementation
- Single Android Compose app.
- Open-Meteo live forecast for Utrecht by default; device location is requested only after the user taps the dedicated location button.
- Location search uses Open-Meteo Geocoding (global city/postcode search, Dutch results where available) on explicit submit only; favorite places are stored locally in SharedPreferences, sanitized on load and save (valid coordinates, normalized labels, duplicate removal, max 20), and selected coordinates reuse the forecast cache.
- Weather home includes current temperature, apparent temperature, relative humidity, WMO condition, high/low, wind, precipitation and hourly forecast. Current precipitation amount is locale-formatted and invalid/negative values are suppressed. Current and per-model forecasts are cached locally by rounded coordinates; the cache is bounded to the 100 newest valid entries to prevent unbounded storage growth, and failed requests can fall back to timestamped cached values.
- Models tab provides a compact live/cache/unavailable/pending status summary for selected model forecasts; live and cached retrieval timestamps include relative age for transparency; deterministic unit tests cover age thresholds and future timestamps; data older than 12 hours is flagged as potentially stale. It loads live KNMI HARMONIE, DWD ICON-EU, ECMWF IFS and NOAA GFS (`ncep_gfs_global`) runs through Open-Meteo. It now includes a 24-hour hourly temperature comparison chart, timestamp-aligned across selected models with missing hours left blank and °C/°F support. Tapping the chart selects a forecast hour and shows per-model values plus the spread (not a confidence interval). A separate interactive 24-hour precipitation-probability chart is aligned to hourly timestamps, filters invalid percentages, and lets users select a forecast hour to inspect per-model values and spread Users can persistently select model sources locally; only enabled models are fetched, and at least one must remain enabled. Selected models can be refreshed independently of the home forecast. Cards show each model's current WMO condition and compare current wind speed/direction, apparent temperature, and daily precipitation total using API-provided units. It includes an interactive 5-day chart for daily maximum/minimum temperature, precipitation sums and daily maximum precipitation probability (grouped bars; probability fixed to 0–100%), aligned by calendar date across each model's daily arrays, plus a selected-day model spread summary with range, average and model count; explicitly not a confidence score. Probability differences are reported in percentage points.
- Radar and Alerts are implemented. Radar uses the keyless KNMI WMS pySTEPS nowcast. Alerts fetch keyless MeteoAlarm Atom feeds for NL/BE/DE and parse CAP warning fields.
- Alerts retain the last successful refresh time and existing items if every selected feed fails; the UI warns when the last successful refresh is older than 30 minutes.
- Settings persist temperature (°C/°F) and wind speed preferences; Beaufort (default), km/h, m/s and mph are supported. Beaufort chart values are discrete and use step-style lines.
- JVM unit tests cover cache behavior (including partial current observations and humidity-only cache entries), weather-formatting/conversion helpers (including locale-aware precipitation formatting with normalized units and validation of current precipitation amounts, compass normalization, and strict validation of displayed wind directions), forecast-spread calculations, radar metadata/frame parsing, secure CAP/Atom parsing, and geocoding result validation/mapping.
- Accessibility: the two hourly comparison charts expose TalkBack custom actions to move the selected hour backward/forward in addition to touch selection; selected hour/value summaries remain readable. Manual device verification is still required. The 5-day comparison chart also exposes TalkBack actions for previous/next day.
- Initial accessibility pass covers navigation, location, hourly cards, chart selectors, settings radio options and radar timeline. Manual TalkBack, contrast and font-scale verification remains outstanding.

## Product goals
- Current, hourly and multi-day forecasts.
- Transparent comparison of ECMWF, ICON, KNMI, GFS and other available models.
- Radar/nowcasting and official national warnings.
- Saved locations, preferences, offline cache, source/time metadata.

## MVP non-goals
No backend or accounts required. No paid provider required. Do not request location permission until location-based functionality is ready and clearly user opted-in.

## Stack
Kotlin, Jetpack Compose, Material 3, Coroutines/Flow, Retrofit/Gson currently, SharedPreferences for MVP cache/settings. Room and DataStore later if justified. Use ViewModels/StateFlow for UI state. Avoid networking in composables.

## Architecture
Keep provider DTOs and data layer under data; domain models should be separated when feature expansion starts. Use repository abstractions and fake data for tests. Structure by feature as the code grows: core/ui, core/network, core/location, weather, models, radar, alerts, locations, settings.

## Provider guidance
- Open-Meteo forecast and geocoding APIs are current live sources. The Geocoding endpoint is global and language-aware, searches by city/postcode (submit-only; no autocomplete), and uses GeoNames-based location data. The free API is non-commercial, subject to shared quotas (10,000/day, 5,000/hour, 600/minute), and data is CC BY 4.0 with attribution. Recheck current docs, terms, quota and attribution before distribution; commercial use needs a paid licence.
- Investigate KNMI observations/warnings; DWD, MET Norway, ECMWF and national sources for coverage and value.
- Radar source: KNMI *Precipitation - 5 minute radar nowcast over The Netherlands up to 2 hours ahead* (pySTEPS). CC BY 4.0, 1 km grid, 25 frames at 5-minute intervals, Netherlands and surroundings. Anonymous WMS is keyless but shared/best-effort (1 request/second, 1,000 requests/hour shared). Pace requests, attribute KNMI, and fail gracefully. Do not embed secrets.
- RainViewer is not selected for the nowcast: its free API no longer provides future frames as of 2026 and is limited to personal/educational use.
- Do not scrape sites if APIs/feeds are available. Never embed secrets in APK source.

## UI and data honesty
Phone-first responsive layout; safe areas; font scaling; contrast; screen-reader labels; graceful loading/error/offline states. Interactive elements should expose roles and selected/checked state, meet minimum touch-target sizes, and avoid relying on color alone.
Never claim model consensus equals certainty. Never invent scores, confidence or source data. Show provider, update time, and stale-data state when possible. Label sample/demo values clearly.

## Reliability
Handle network errors/timeouts, parsing failures, missing fields and partial data. Cache forecast results on-device with timestamps and clearly mark fallback data. Respect rate limits. Use metric units by default. Test API parsing, mapping, conversions, cache serialization and UI states.

## Agent workflow
1. Inspect repo and branch before edits.
2. Make focused commits on feature branches.
3. Run builds/tests or CI; report accurately and do not claim a pass before evidence.
4. Preserve app ID and user changes.
5. Update README and this file as architecture changes.
6. Keep dependencies minimal and verify compatible versions.
7. Do not merge to main without explicit user approval.

## Milestones
1. Foundation + CI (complete).
2. Live forecast UI (complete MVP).
3. Location selection (complete): optional tap-to-request device location, submit-only city/postcode search, locally saved favorites and parser tests.
4. Multi-model comparison (live model cards and interactive 5-day daily max/min chart implemented).
5. Radar/nowcasting MVP (KNMI pySTEPS WMS implemented).
6. Official warning aggregation (MeteoAlarm NL/BE/DE implemented).
7. Offline forecast cache and cache tests (complete).
8. Weather-formatting, radar parsing and CAP Atom/XML tests (complete; XML external entity protections covered).
9. Initial accessibility semantics pass (implemented); manual TalkBack, contrast and font-scale checks remain.
10. Release hardening (CI Android lint and release checklist implemented); manual device testing, signing, privacy-policy review and store prep remain. The validation record now includes a provider evidence ledger for exact endpoint/feed patterns, current official terms/privacy sources, UTC review date, licence/attribution, quota, retention findings and a release decision. These remain unverified until populated and reconciled against actual runtime requests; the record also requires a final published privacy-policy URL and manifest/runtime reconciliation.
11. Location search and favorites (complete; see milestone 3 for the consolidated scope).

Completed: added NOAA GFS (`ncep_gfs_global`) global forecast model to the comparison, and persistent model selection that skips disabled requests. Added a dedicated manual refresh action for selected model forecasts (does not reload the home forecast). Completed: model cards now include current wind speed with compass direction, feels-like temperature, and daily precipitation total, respecting local units. Completed: expanded the 5-day chart with daily precipitation-sum and daily maximum precipitation-probability modes using grouped bars. Probability values outside 0–100% are omitted and differences are expressed in percentage points. Chart series are aligned by calendar date across responses, with malformed/missing dates excluded and absent values left blank. Completed: daily chart alignment now prefers the first valid value for duplicate dates and filters non-finite Fahrenheit conversion results, with regression tests. Completed: hourly temperature chart selection, per-model values and selected-hour model spread; 24-hour precipitation-probability comparison across selected models, with timestamp alignment, missing values left blank, invalid percentages filtered, and a fixed 0–100% scale. Open-Meteo probabilities are ensemble-derived; the UI explicitly avoids presenting them as deterministic model certainty. Completed: corrected touch-to-hour mapping in both hourly comparison charts so selection uses the plot bounds, not the full canvas (avoids margin-related hour offsets). Completed: added a selected-model data status summary showing live, cached, unavailable and pending counts plus contextual fallback messaging. Completed: model forecast retrieval timestamps now include relative age (minutes/hours/days) alongside the local date/time, for home and comparison cards; ages of 12 hours or more are flagged as potentially stale, with deterministic boundary tests. Completed: added a 24-hour hourly wind model comparison chart, timestamp-aligned across selected models, with selected-hour speed and direction values and user-selected wind units. Hourly wind speed/direction are requested from Open-Meteo and included in forecast cache payloads. Completed: hourly comparison charts distribute time labels safely across available data points, including partial forecasts with fewer than five timestamps, with unit coverage for short and full windows. Continue roadmap with focused model-data usability and reliability improvements. Keep client-only and avoid background polling.
