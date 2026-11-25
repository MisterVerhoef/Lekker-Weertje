# Lekker Weertje?

A European weather Android app: readable forecast UI, multi-model comparison, radar, and official alerts. UI direction is ocean-blue with glass-inspired surfaces.

## Current MVP
- Kotlin + Jetpack Compose Android app.
- Home screen wired to live Open-Meteo forecast data for Utrecht by default.
- Hourly temperatures, precipitation chance, WMO condition icons, feels-like temperature, wind and daily high/low.
- Tap the location chip to switch between Utrecht and Brussels (temporary demo selector).
- Refresh action re-fetches weather.
- Other tabs are UI placeholders; model values are not live.

## Build
Android Studio with JDK 17 and Gradle 8.13+ (Android Gradle Plugin 8.13.x). The GitHub Actions workflow runs `gradle assembleDebug`.

## Data source
Open-Meteo forecast API, without an API key for this MVP. Check its terms and attribution requirements before distributing builds. Data should not be treated as official warning information.

## Roadmap
1. Build and validate scaffold / design system.
2. Live forecast MVP and UI state (in progress).
3. Location permission + search and saved places.
4. Separate live model comparison and confidence/spread explanations.
5. Radar and nowcasting.
6. Official warning feeds.
7. Offline cache, settings, tests, accessibility and release hardening.

See [agent.md](agent.md) for coding-agent instructions.
