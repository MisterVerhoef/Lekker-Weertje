# Agent instructions — Lekker Weertje?

## Product
Build a polished European weather Android app called Lekker Weertje?. Visual identity: dark ocean-blue weather backgrounds, translucent glass-inspired surfaces, restrained borders, weather-responsive atmosphere, readable typography. Prioritize Android-native usability and accessibility over copying iOS controls.

## Current state
Live MVP implemented across all five tabs (`Weer`, `Modellen`, `Radar`, `Alerts`, `Meer`) using real keyless public APIs (Open-Meteo, CAMS Europe, RainViewer v2, MeteoAlarm CAP feeds), Room offline caching, and DataStore preferences. Never replace live APIs with fabricated demo data.

## Goals
- Current conditions, hourly (24h), 15-min nowcast, and 7-day forecasts.
- Model comparison and explainable consensus (ECMWF, ICON, KNMI HARMONIE, GFS, as available).
- European/local radar and precipitation nowcasting (RainViewer + interactive slippy tile map).
- Official national weather warnings (MeteoAlarm Atom/CAP feeds incl. KNMI).
- Saved locations, opt-in GPS, units (°C/°F, km/u/m/s/Bft/kn, mm/in), theme preferences, offline cache.
- Transparent source attribution and timestamps.

## Non-goals for initial releases
- No custom backend requirement.
- No accounts.
- No paid APIs required for MVP.
- Avoid collecting location unless user opts in.

## Stack
Kotlin, Jetpack Compose, Material 3 (Adaptive WindowSizeClass), Coroutines/Flow, OkHttp, kotlinx.serialization, Coil, Room (KSP), DataStore. Android `LocationManager` + `Geocoder` with strict opt-in permission flow and manual Open-Meteo search fallback.

## Architecture
Feature-oriented packages under `nl.misterverhoef.lekkerweertje`:
- `core/domain`: Domain models, unit formatters (incl. Beaufort), honest `ModelSpreadCalculator`.
- `core/ui`: Theme (`Color`, `Type`, `Theme`) and reusable `GlassComponents` (adaptive navigation, Canvas weather glyphs, atmospheric backdrop).
- `core/network`: `OpenMeteoClient`, `RainViewerClient`, `MeteoAlarmClient` + secure `MeteoAlarmXmlParser`.
- `core/data`: Room `AppDatabase`, `PreferencesStore`, `WeatherRepositories`, `AppContainer`.
- `core/location`: Opt-in `DeviceLocationProvider`.
- `feature/weather`, `feature/models`, `feature/radar`, `feature/alerts`, `feature/locations`, `feature/settings`.

Keep API DTOs separate from domain models. Provider interfaces permit substitution and test fakes. No API logic in composables.

## Forecast interpretation
Consensus is not certainty. Never invent skill scores or confidence values. Explain model spread mathematically as unweighted mean + min–max range and documented agreement thresholds. Show source attributions and data age timestamps everywhere.

## Reliability
Cache weather, models, and warnings in Room with `fetchedAtEpochMs`. Handle timeouts, partial provider failures, out-of-domain regional models (e.g., KNMI HARMONIE outside Europe/48h horizon), and offline mode gracefully. Keep unit tests green for unit conversion, spread calculation, and CAP XML parsing.

## Workflow
1. Inspect repository before editing.
2. Work in small scoped changes.
3. Build and run unit tests before claiming success; disclose when tooling is unavailable.
4. Do not silently remove functionality or alter app IDs (`nl.misterverhoef.lekkerweertje`).
5. Update README and this file when architecture/scope changes.
6. Prefer reusable Compose components and bundled local typography (`res/font/`).
7. Avoid unnecessary dependencies and verify stable versions.

## Milestones Status
1. Scaffold and design system — Done
2. Responsive Home UI — Done
3. Live Open-Meteo, models, European location search & opt-in GPS — Done
4. Model comparison, 24h spread chart & honest uncertainty — Done
5. Interactive RainViewer Radar & 15-min nowcasting — Done
6. Official European MeteoAlarm / KNMI warning aggregation — Done
7. Offline Room cache, favorites, DataStore preferences, unit tests & accessibility — Done
