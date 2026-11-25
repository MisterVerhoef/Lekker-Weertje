# Lekker Weertje?

A European weather Android app focused on clear forecasts, multi-model comparison, radar, and official weather warnings. The UI direction is dark-blue, glass-inspired, and Android-native.

## Status
Early project scaffold. Weather values in the current UI are demo data; no live API integration yet.

## Tech
- Kotlin
- Jetpack Compose + Material 3
- Android Gradle Plugin
- Later: Open-Meteo, official warning sources, radar provider, Room cache

## Build
Open this repository in Android Studio and sync Gradle. Use JDK 17.

## Planned modules
- Home / current conditions and hourly forecast
- Model comparison (ECMWF, ICON, KNMI, GFS)
- Radar / nowcasting
- Alerts
- Locations, settings, source transparency

See [agent.md](agent.md) for the implementation plan and coding-agent instructions.
