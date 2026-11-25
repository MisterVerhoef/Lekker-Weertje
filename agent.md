# Agent instructions — Lekker Weertje?

## Product
Build a polished European weather Android app called Lekker Weertje?. Visual identity: dark ocean-blue weather backgrounds, translucent glass-inspired surfaces, restrained borders, weather-responsive atmosphere, readable typography. Prioritize Android-native usability and accessibility over copying iOS controls.

## Current state
Fresh Compose scaffold. Current weather figures are illustrative demo data, not live weather. Never represent them as real forecasts or observations.

## Goals
- Current conditions, hourly and daily forecasts.
- Model comparison and explainable consensus (ECMWF, ICON, KNMI, GFS, as available).
- European/local radar and precipitation nowcasting.
- Official national weather warnings.
- Saved locations, units, theme preferences, offline cache.
- Transparent source attribution and timestamps.

## Non-goals for initial releases
- No custom backend requirement.
- No accounts.
- No paid APIs required for MVP.
- Avoid collecting location unless user opts in.

## Stack
Kotlin, Jetpack Compose, Material 3, Coroutines/Flow, Retrofit or Ktor, kotlinx.serialization, Room, DataStore, WorkManager where suitable. Fused location with permission-aware fallback and manual search.

## Architecture
As the project grows, separate UI/domain/data and use feature-oriented packages: core/ui, core/network, core/location, feature/weather, feature/models, feature/radar, feature/alerts, feature/locations, feature/settings. Keep API DTOs separate from domain models. Provider interfaces permit substitution and test fakes. No API logic in composables.

## Data providers
- Start with Open-Meteo for forecasts and model-specific data. Verify latest endpoint docs, model availability, attribution and terms before implementing.
- Investigate KNMI observations, forecasts and warnings for Netherlands.
- Evaluate DWD, MET Norway, national warning services and ECMWF; integrate only where access, licensing, format and maintenance are practical.
- Radar is a separate layer. Evaluate RainViewer and official radar sources, coverage, terms and update timestamps.
- Avoid scraping when supported APIs/feeds exist.
- Never embed secret keys in the APK. If a provider requires secrets, do not expose them in client code.

## UI requirements
- Phone-first, responsive, no horizontal overflow.
- Respect system safe areas, font scaling, accessibility labels, contrast and reduced motion.
- Home: location, current temp, condition, feels-like, high/low, wind, precipitation, UV, hourly forecast and concise daily summary.
- Bottom tabs: Weather, Models, Radar, Alerts, More.
- Model screen: model selection/comparison, time selection, parameters, uncertainty. Never invent skill scores or confidence values.
- Glass style: translucent surfaces and subtle borders. Blur optional; maintain legibility and performance.
- Dark mode first; add light mode later.
- Include loading, empty, offline, stale data and errors.

## Forecast interpretation
Consensus is not certainty. Only use historical verification to show skill rankings. Explain model spread as disagreement. Show source/model run times where possible. Any weighting must be documented and testable.

## Reliability
Cache and display data age. Handle rate limits, timeouts, partial provider failures and malformed data. Use consistent units (°C, km/h, mm). Refresh sensibly and respect provider policies. Test parsing, conversion, aggregation and UI state.

## Workflow
1. Inspect repository before editing.
2. Work in small scoped changes on feature branches.
3. Build/test before claiming success; disclose when tooling unavailable.
4. Do not silently remove functionality or alter app IDs.
5. Update README and this file when architecture/scope changes.
6. Prefer reusable Compose components and previews.
7. Avoid unnecessary dependencies and verify stable versions.

## Milestones
1. Scaffold and design system.
2. Responsive Home UI with demo data.
3. Live Open-Meteo, models, location search.
4. Model comparison and uncertainty.
5. Radar.
6. Official warning aggregation.
7. Offline cache, favorites, preferences, tests, accessibility, release hardening.
