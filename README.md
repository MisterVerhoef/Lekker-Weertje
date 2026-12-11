# Lekker Weertje?

A European weather Android app focused on clear forecasts, honest multi-model comparison, interactive precipitation radar, and official national weather warnings. The visual identity is Maritime Dark Glass — deep ocean-blue atmospheric gradients, translucent glass surfaces, crisp typography, and Android-native Material 3 usability.

## Status
Live MVP implemented across all five modules with offline Room caching and DataStore preferences. No custom backend, no accounts, and no paid API keys required.

## Tech Stack
- Kotlin + Jetpack Compose + Material 3 (Adaptive `NavigationBar` / `NavigationRail`, Edge-to-Edge)
- Coroutines & StateFlow (MVVM + Repository pattern)
- OkHttp + Kotlinx Serialization + Coil (image/tile caching)
- Room Database (KSP) for saved locations and timestamped offline caches
- DataStore Preferences for units (°C/°F, km/u/m/s/Bft/kn, mm/in), theme (dark/light/system), and reduced motion
- Bundled local Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)

## Live Data Sources & Attribution
- **Forecasts, 15-min Nowcast & Geocoding:** [Open-Meteo](https://open-meteo.com/)
- **Multi-Model Comparison:** ECMWF IFS 0.25°, DWD ICON Seamless, KNMI HARMONIE-AROME (NL/Europe), NOAA GFS via Open-Meteo
- **Air Quality:** CAMS Europe via Open-Meteo Air Quality (`european_aqi`, PM2.5, PM10, NO₂, O₃)
- **Optional KNMI Data Platform (NL, via AI Studio Secrets panel):**
  - `KNMI_EDR_API_KEY`: Live 10-minute measured observations from the nearest Dutch KNMI station (EDR API)
  - `KNMI_WMS_API_KEY`: High-resolution 5-minute Dutch precipitation radar + 2-hour nowcast up to zoom 9 (ADAGUC WMS)
- **Precipitation Radar (Default / Europe):** [RainViewer API v2](https://www.rainviewer.com/) overlaid on keyless © OpenStreetMap tiles
- **Official Weather Warnings:** [MeteoAlarm](https://meteoalarm.org/) European Atom/CAP feeds (including KNMI for the Netherlands, KMI for Belgium, DWD for Germany, and 25+ other European countries)

## Implemented Modules
- **Weer (Home):** Live current weather, feels-like, wind/gusts, precipitation, UV, humidity/pressure/sun times, expandable CAMS European AQI, 24h hourly strip, 7-day temperature range bars, active alert banner, pull-to-refresh, and offline cache age.
- **Modellen:** Live comparison of ECMWF, ICON, KNMI HARMONIE, and GFS with interactive 24h Canvas spread chart, model toggles, day/hour/parameter selectors, and honest unweighted spread analysis (no invented skill/confidence scores).
- **Radar:** Native Compose interactive slippy tile map with pan/pinch-zoom, RainViewer precipitation overlay, play/pause timeline scrubber, opacity toggle, precipitation legend, and local 3h 15-minute nowcast bars.
- **Alerts:** Live European MeteoAlarm CAP warnings matched to active location country with quick European country switcher, Code Groen/Geel/Oranje/Rood indicators, and expandable advice/details.
- **Meer:** Full European location manager (Open-Meteo Geocoding + strictly opt-in GPS), DataStore unit/theme/reduced-motion settings, source transparency & methodology, and offline cache status/reset.

## Build & Test
Open in Android Studio (JDK 17) or run:
- `./gradlew assembleDebug`
- `./gradlew :app:testDebugUnitTest`

See [agent.md](agent.md) for architecture rules and engineering principles.
