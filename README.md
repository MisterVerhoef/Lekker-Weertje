# Lekker Weertje?

A European weather Android app: readable forecast UI, multi-model comparison, radar, and official alerts. UI direction is ocean-blue with glass-inspired surfaces.

## Current MVP
- Kotlin + Jetpack Compose Android app.
- Home screen wired to live Open-Meteo forecast data for Utrecht by default.
- Hourly temperatures, precipitation chance, WMO condition icons, feels-like temperature, wind and daily high/low.
- Tap the location chip to switch between Utrecht and Brussels (temporary demo selector).
- Refresh action re-fetches weather.
- Current and individual model forecasts are cached locally per approximate location. If a request fails, the last saved result is shown with its saved time and an offline label; no backend is used.
- The Models tab loads KNMI HARMONIE, DWD ICON-EU and ECMWF IFS separately and compares their live current conditions.
- Interactive 5-day model comparison chart for daily maximum/minimum temperatures; tap a day and toggle model lines.
- Radar tab uses KNMI's radar pySTEPS nowcast through its anonymous WMS. It discovers layer/time dimensions, displays the map and timeline playback when frames are provided. No API key or backend is needed.
- Alerts tab reads keyless MeteoAlarm Atom feeds for Netherlands, Belgium and Germany; shows severity, area, validity and details, with attribution and safety disclaimer.
- Settings: persistent Celsius/Fahrenheit and km/h, m/s or mph preferences, plus source and privacy information.
- JVM unit tests cover cache serialization/keying, weather display formatting, radar metadata/frame parsing and secure MeteoAlarm CAP/Atom parsing.
- Initial accessibility pass: labeled/selected bottom navigation, screen-reader descriptions for hourly forecast cards and location action, radio semantics for chart/date and settings selectors, checkbox semantics for model visibility, and a labeled radar timeline. Manual TalkBack, contrast and large-font verification remain release checklist items.

## Build
Android Studio with JDK 17 and Gradle 8.13+ (Android Gradle Plugin 8.13.x). The GitHub Actions workflow runs `gradle assembleDebug`.

## Data sources and terms
- **Forecast:** Open-Meteo API, without an API key for this MVP. Check its terms and attribution requirements before distributing builds. Data is not official warning information.
- **Radar / nowcast:** KNMI's *Precipitation - 5 minute radar nowcast over The Netherlands up to 2 hours ahead* (pySTEPS, 1 km grid, 25 frames at 5-minute steps), CC BY 4.0. The app uses the anonymous KNMI WMS, which is shared, rate-limited (1 request/second and 1,000 requests/hour shared), and best-effort. Radar extrapolation may miss new showers. KNMI attribution is shown in-app. WMS layer names/time dimensions are discovered at runtime.

## Roadmap
1. Build and validate scaffold / design system.
2. Live forecast MVP and UI state.
3. Location permission and live location (implemented; saved places/search still planned).
4. Separate live model comparison, including an interactive 5-day temperature chart (implemented).
5. Radar and nowcasting MVP (KNMI pySTEPS WMS integration implemented).
6. Official warning feeds.
7. Local forecast cache with offline fallback and basic serialization/key tests (implemented). 8. Weather display-formatting tests (implemented); next: alert/radar parser tests, accessibility and release hardening.

6. Official warning feeds (MeteoAlarm NL/BE/DE implemented).
7. Offline forecast cache and serialization/key tests (implemented).
8. Weather-formatting and radar/alert parser tests (implemented).
9. Initial accessibility semantics pass (implemented); next: release hardening and manual accessibility checks.

See [agent.md](agent.md) for coding-agent instructions.
