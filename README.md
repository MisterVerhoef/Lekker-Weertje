# Lekker Weertje?

A European weather Android app: readable forecasts, multi-model comparison, radar nowcasting and official alerts. The UI uses ocean-blue weather gradients and glass-inspired surfaces.

## Current MVP

- Kotlin + Jetpack Compose Android app.
- Home screen wired to live Open-Meteo forecast data; Utrecht is the default location.
- Hourly temperatures, precipitation probability, WMO condition icons, feels-like temperature, wind and daily highs/lows.
- The location chip requests device location only after the user taps it; Utrecht remains the fallback. The chip also currently acts as a simple location selector.
- Refresh action re-fetches the forecast.
- Forecasts are cached locally per approximate coordinates and model. If requests fail, cached values are shown with their saved timestamp and an offline label; no app backend is used.
- The Models tab loads KNMI HARMONIE, DWD ICON-EU and ECMWF IFS separately and compares their live current conditions.
- Interactive 5-day model comparison chart for daily maximum/minimum temperatures; tap a day and toggle model series.
- Radar tab uses KNMI's radar pySTEPS nowcast through anonymous WMS. It discovers layer/time dimensions and displays a map and frame timeline/playback when available. No API key or backend is needed.
- Alerts tab reads keyless MeteoAlarm Atom feeds for the Netherlands, Belgium and Germany; displays severity, area, validity and details, with attribution and safety disclaimer.
- Settings: persistent Celsius/Fahrenheit and km/h, m/s or mph preferences, plus source and privacy information.
- JVM tests cover cache serialization/keying, weather display formatting, radar metadata/frame parsing, and secure MeteoAlarm CAP/Atom parsing.
- Initial accessibility pass: labeled/selected bottom navigation, screen-reader descriptions for hourly forecast cards and location action, radio semantics for chart/date and settings selectors, checkbox semantics for model visibility, and a labeled radar timeline. Manual TalkBack, contrast and large-font verification remain outstanding.

## Build and checks

Android Studio with JDK 17 and Gradle 8.13 (Android Gradle Plugin 8.13.x). CI runs:

```sh
gradle testDebugUnitTest
gradle lintDebug
gradle assembleDebug
```

## Data sources and terms

- **Forecast:** Open-Meteo API, no API key for this MVP. Review its terms and attribution before distributing. Forecast data is not official warning information.
- **Radar / nowcast:** KNMI's *Precipitation - 5 minute radar nowcast over The Netherlands up to 2 hours ahead* (pySTEPS, 1 km grid, 25 frames at 5-minute steps), CC BY 4.0. The app uses anonymous KNMI WMS; it is shared, rate-limited (1 request/second and 1,000 requests/hour shared), and best-effort. Radar extrapolation may miss new showers. KNMI attribution is shown in-app.
- **Warnings:** MeteoAlarm feeds for NL/BE/DE. Feed delays are possible; these are not a replacement for NL-Alert or official safety channels.

## Release readiness

See [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md). Release signing, store assets, privacy-policy review and hands-on accessibility/device testing are not completed or claimed by CI.

## Roadmap

- Completed: forecast MVP, optional device location, model comparison and interactive 5-day chart, KNMI radar/nowcast, MeteoAlarm warnings, local offline cache, parsing/formatting tests and initial accessibility semantics.
- In progress: release hardening (CI lint and release checklist).
- Planned: location search and saved places; additional models/providers and forecast validation.

See [agent.md](agent.md) for coding-agent instructions.
