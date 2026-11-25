# Agent instructions — Lekker Weertje?

## Product
Create a polished Europe-focused weather app for Android. Style: dark ocean blues, atmospheric weather gradients, translucent glass-inspired surfaces, subtle strokes, legible type. Keep the design Android-native and accessible rather than copying iOS controls.

## Current implementation
- Single Android Compose app.
- Open-Meteo live forecast for Utrecht (fixed MVP coordinates); tap the location chip toggles Utrecht/Brussels.
- Weather home includes current temperature, apparent temperature, WMO condition, high/low, wind, precipitation, and hourly forecast. Current and per-model forecasts are cached locally by rounded coordinates; failed requests can fall back to timestamped cached values.
- Models tab loads live KNMI HARMONIE, DWD ICON-EU and ECMWF IFS runs through Open-Meteo. It includes a selectable 5-day daily maximum/minimum temperature chart. Radar and Alerts are implemented; More remains a placeholder.
- Alerts fetches keyless MeteoAlarm Atom feeds for NL/BE/DE and parses CAP warning fields.
- Settings persist temperature (°C/°F) and wind speed (km/h, m/s, mph) preferences; units apply across home and model comparison, including the chart.
- GitHub Actions builds a debug APK; JVM unit tests cover cache behavior and weather-formatting/conversion helpers.

## Product goals
- Current, hourly and multi-day forecasts.
- Transparent comparison of ECMWF, ICON, KNMI, GFS and other available models.
- Radar/nowcasting and official national warnings.
- Saved locations, preferences, offline cache, source/time metadata.

## MVP non-goals
No backend or accounts required. No paid provider required. Do not request location permission until location-based functionality is ready and clearly user opted-in.

## Stack
Kotlin, Jetpack Compose, Material 3, Coroutines/Flow, Retrofit/Gson currently, Room and DataStore later, WorkManager only when appropriate. Use ViewModels/StateFlow for UI state. Avoid networking in composables.

## Architecture
Keep provider DTOs and data layer under data; domain models should be separated when feature expansion starts. Use repository abstractions and fake data for tests. Structure by feature as the code grows: core/ui, core/network, core/location, weather, models, radar, alerts, locations, settings.

## Provider guidance
- Open-Meteo forecast API is the current live source. Verify docs, endpoint fields, terms, quotas, attribution and model selection before shipping.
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
3. Device location (implemented); search/favorites remain planned.
4. Multi-model comparison (live model cards and interactive 5-day daily max/min chart implemented).
5. Radar/nowcasting MVP (KNMI WMS implemented).
6. Official warning aggregation.
7. Offline forecast cache and cache tests (complete). 8. Weather-formatting tests (complete). Radar parsing helpers/tests complete. Alert severity ranking, filtering and deduplication are extracted and covered by JVM tests; CAP Atom/XML parsing is extracted into a pure JVM-testable helper with namespace-aware parsing and XXE protections, and is covered by fixture tests; Initial accessibility pass is implemented (navigation, location, hourly cards, chart selectors, settings radio options and radar timeline); manual TalkBack, contrast and font-scale verification and release preparation remain.
