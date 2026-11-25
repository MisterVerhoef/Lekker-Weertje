# Lekker Weertje?

A European weather Android app: readable forecast UI, multi-model comparison, radar, and official alerts. UI direction is ocean-blue with glass-inspired surfaces.

## Current MVP
- Kotlin + Jetpack Compose Android app.
- Home screen wired to live Open-Meteo forecast data for Utrecht by default.
- Hourly temperatures, precipitation chance, WMO condition icons, feels-like temperature, wind and daily high/low.
- Tap the location chip to switch between Utrecht and Brussels (temporary demo selector).
- Refresh action re-fetches weather.
- The Models tab loads KNMI HARMONIE, DWD ICON-EU and ECMWF IFS separately and compares their live current conditions.
- Interactive 5-day model comparison chart for daily maximum/minimum temperatures; tap a day and toggle model lines.

## Build
Android Studio with JDK 17 and Gradle 8.13+ (Android Gradle Plugin 8.13.x). The GitHub Actions workflow runs `gradle assembleDebug`.

## Data source
Open-Meteo forecast API, without an API key for this MVP. Check its terms and attribution requirements before distributing builds. Data should not be treated as official warning information.

## Roadmap
1. Build and validate scaffold / design system.
2. Live forecast MVP and UI state.
3. Location permission and live location (implemented; saved places/search still planned).
4. Separate live model comparison, including an interactive 5-day temperature chart (implemented).
5. Radar and nowcasting.
6. Official warning feeds.
7. Offline cache, settings, tests, accessibility and release hardening.

See [agent.md](agent.md) for coding-agent instructions.
