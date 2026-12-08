# Agent Handoff — Lekker Weertje?

**Repository:** `MisterVerhoef/Lekker-Weertje`  
**Working branch:** `feature/live-weather-mvp`  
**Policy:** Never merge or push to `main` unless the owner explicitly authorizes it.  
**Prepared:** 2026-12-08 (UTC; date from session context)

> This handoff is an operational snapshot for the next agent. Re-check branch HEAD, CI, and current files before acting. Historical claims below are context, not a substitute for live verification.

## 1. Immediate status

- Branch HEAD observed: `d8571af7e3c5a368dade5f4d03141837f3f9bed4`
- Latest Actions query (branch-filtered, last 6) showed:
  - **Run #495** on HEAD `d8571af...`: **in_progress** at time of snapshot.
  - #494 (`ec2cef5...`): failure.
  - #493 (`903e4e1...`): failure.
  - #492 (`a46a8ad...`): success.
  - #491 (`9067fce...`): failure.
  - #490 (`5f3e23c...`): success.
- Do not poll #495 repeatedly during the same monitoring interval. On next scheduled monitor, fetch branch HEAD plus latest 5–10 workflow runs in one combined query; if #495 is still active, record and wait.
- Last changes are related to radar WMS error parsing and test syntax. The live radar problem remains unresolved.

## 2. User goals and working contract

The owner expects autonomous incremental development, especially release readiness, but with disciplined CI:
1. Work exclusively on `feature/live-weather-mvp`; never merge to main.
2. Each scheduled monitor: fetch branch HEAD and newest 5–10 Actions runs together.
3. Compare run IDs and head SHAs with known context; avoid duplicate reports/API calls.
4. Report only newly completed run results and meaningful progress.
5. If a run is active, wait until next scheduled check—no repeated polling.
6. On a new failure, inspect only failed job(s) and their relevant logs, diagnose, fix branch, and produce one integrated CI run.
7. If green, inspect roadmap/checklist/code and make a small coherent release-readiness batch (roughly 3–6 related improvements/tests), commit/push once, and let one integrated CI run happen.
8. Minimize multiple pushes, parallel commits, cancellations and wasteful CI.
9. Never claim privacy, licensing, device, signing, or store validation complete without actual human evidence.
10. No user-facing output if there is no new completed run or meaningful progress.
11. Be precise: CI green does not prove live provider integration or physical-device behavior.

## 3. Product and stack

Android weather application, Kotlin + Jetpack Compose + Material 3, Coroutines/Flow, Retrofit/Gson, SharedPreferences in MVP. Visual direction: dark ocean-blue weather gradients, glass-like surfaces, accessible native Android UI.

### Current feature inventory (README/agent.md snapshot)

- Open-Meteo live forecast, Utrecht default.
- Current conditions, apparent temperature, humidity, WMO condition, highs/lows, wind, precipitation and hourly forecast.
- Submit-only city/postcode search through Open-Meteo Geocoding; favorites stored locally, sanitized/deduplicated/capped at 20.
- Device location only requested after explicit user tap; fallback Utrecht.
- Local forecast cache keyed by approximate coordinates/model; timestamped cached fallback and stale indication.
- Model comparison via Open-Meteo: KNMI HARMONIE, DWD ICON-EU, ECMWF IFS, NOAA GFS (`ncep_gfs_global`); selected models persisted and disabled models not fetched.
- Interactive hourly temperature, wind and precipitation-probability charts; interactive 5-day daily comparison with aligned timestamps/dates and model spread (explicitly not confidence).
- Radar tab uses KNMI anonymous WMS / pySTEPS nowcast concept; layer and dimensions discovered from capabilities; frame timeline and manual playback buffer.
- MeteoAlarm Atom/CAP warning feeds NL/BE/DE; country selection persisted, last successful results retained on complete failure.
- Settings for Celsius/Fahrenheit and Beaufort (default), km/h, m/s, mph.
- Accessibility semantics pass has begun; TalkBack, contrast, large fonts still need real device testing.
- CI builds/tests/lint and publishes a short-lived debug APK + SHA-256 + provenance manifest (7-day retention). This is a smoke-test artifact, not release-signed APK.

## 4. Radar: highest-priority functional defect

### User-visible symptom (screenshots repeatedly supplied)

The app displays an error like:

`KNMI WMS GetMap HTTP 404` followed by XML:
`ServiceExceptionReport ... ServiceException: Store has no result`.

The error is shown in Home radar preview and Radar tab. The timeline/forecast imagery does not work. The user explicitly says radar has stopped working; screenshots persisted after multiple builds.

**Do not claim radar fixed merely because parsing or CI is green.** The app’s user-visible WMS endpoint must return a real image and be validated against runtime request parameters.

### Known implementation paths

- `app/src/main/java/nl/misterverhoef/lekkerweertje/data/radar/RadarRepository.kt`
- `app/src/main/java/nl/misterverhoef/lekkerweertje/data/radar/RadarParsing.kt`
- `app/src/main/java/nl/misterverhoef/lekkerweertje/ui/radar/RadarViewModel.kt`
- `app/src/main/java/nl/misterverhoef/lekkerweertje/ui/radar/RadarPlaybackBuffer.kt`
- Radar parsing tests under `app/src/test/java/nl/misterverhoef/lekkerweertje/data/radar/`

### Current RadarRepository mechanics (inspected snapshot)

- Base URL: `https://anonymous.api.dataplatform.knmi.nl/`
- WMS endpoint: `wms/adaguc-server`
- Requests `GetCapabilities`, parses layers/dimensions, chooses `RadarParsing.preferredRadarLayer(layers)`.
- Uses WMS 1.1.1; GetMap parameters include:
  - `DATASET` = `KNMI_DATASET` (constant aliases `KNMI_RADAR_WMS_DATASET`; verify exact value)
  - `SERVICE=WMS`, `REQUEST=GetMap`, `VERSION=1.1.1`
  - `LAYERS=config.layer.name`, `STYLES=layer.styleName ?: ""`
  - `SRS=EPSG:4326`, `BBOX=0,48.895305,10.856454,55.973601`
  - `WIDTH=1000`, `HEIGHT=652`, `FORMAT=image/png`, transparent
  - dimensions passed as `TIME` or `DIM_<name>`, with discovered selected frame or default/last dimension value.
- Uses anonymous API by default. An optional vault key interceptor changes host to `api.dataplatform.knmi.nl` and adds Authorization; do not leak credentials.
- Requests serialized through Mutex and paced at >=1.1 seconds between request starts. Keep this provider-safe pacing; KNMI shared service has limits.
- Bitmap decode samples by 2 (nominal 500×326).
- WMS non-image/XML response surfaced via `RadarParsing.nonImageResponseError`.
- XML parsing builds nested layer dimensions and styles. Review inherited dimension behavior carefully before altering.
- ViewModel discovers config, loads initial selected frame, buffers requested playback frames sequentially; playbackReady only when buffer complete. A previously attempted buffer reduction from 12 to 6 was made in earlier history; re-check current constant/tests before assuming it remains.
- Frame buffer is explicitly requested and sequential; no progressive background playback while loading all remaining frames.

### KNMI product notes from repository docs

README/agent.md identify the intended source as KNMI “Precipitation - 5 minute radar nowcast over The Netherlands up to 2 hours ahead” (pySTEPS), dataset `radar_forecast_2.0a`, 1-km grid, 25 frames at 5-minute steps. The old `radar_forecast/1.0` reportedly ceased updating on 1 Dec 2026. KNMI WMS is anonymous/keyless and shared/best effort. Attribution CC BY 4.0 is expected.

Treat these as project docs and re-verify against current official KNMI capabilities/metadata; no current successful GetMap evidence is present in this handoff.

### Recommended radar investigation plan (before more speculative code)

1. Read the actual constant `KNMI_RADAR_WMS_DATASET`, preferred-layer score, dimension parser and recent commits on current HEAD.
2. Capture/inspect current GetCapabilities response (actual HTTP status, content type, dataset selection, layer names, styles, dimension names/defaults/values). Determine whether dataset is a query parameter or API path segment for this service.
3. Compare the selected layer and selected frame value with exact advertised metadata. Do not invent a layer name or TIME value.
4. Establish a minimal known-good GetMap request using a layer/dimension combination directly advertised by capabilities; preserve BBOX/CRS axis-order correctness for WMS 1.1.1 vs 1.3.0.
5. Verify the WMS URL/parameters against current KNMI docs and any official example. Consider service-specific dimension syntax (e.g. `TIME`, `DIM_<dimension>`) only where capabilities/docs support it.
6. In tests, cover valid image response, XML service exception response, missing content type, HTTP error body, dimensions and layer selection. Avoid brittle assumptions based on dynamic current time.
7. Add sanitized diagnostics for endpoint host, dataset, selected layer, dimensions and status; never log API key/Authorization.
8. Only after confirmed request fix, test a real phone build. Verify both Home preview and Radar tab and capture successful frame timestamp.
9. If the KNMI service genuinely has no store result for current layer, gracefully present a clear unavailable/provider response and optionally show last successful cached image—never render raw XML or pretend stale data is current.

## 5. Recent CI/test regression history (context)

This stretch of history had repeated fixes to a forecast source-index test and to radar error parsing. It is important not to trust previous conversational claims blindly; verify actual current file and Git history.

- #487/#488 discussion: source-order hourly forecast regression test was being corrected. The intended expected values depend on exact fixture/time and list ordering. Inspect the test fixture and helper before changing. Avoid tests whose expected values depend on current wall-clock time; inject a fixed `now`.
- #489: two radar XML parser tests reportedly failed due to regex escaping; subsequent commits addressed that.
- #491: Kotlin syntax/escaping issue in XML assertion.
- #493/#494: failure repeated; #494’s reported failure was at the quoted-string assertion.
- Commit `d8571af7e3c5a368dade5f4d03141837f3f9bed4` (current HEAD snapshot) changed the assertion to a Kotlin triple-quoted raw string:
  `assertEquals("""KNMI WMS GetMap gaf een servicefout: Layer "rain's" unavailable""", ...)`
- #495 on that exact SHA was **in progress** at handoff. Check the actual run result before proceeding.
- Some prior assistant reports asserted commit IDs/diagnoses without full verification. Always retrieve exact job logs and commit diff before relying on them.

## 6. Release checklist / manual gates

Repository files:
- `RELEASE_CHECKLIST.md`
- `RELEASE_VALIDATION_RECORD.md`
- `PRIVACY_POLICY_DRAFT.md`

The project docs explicitly say these are **not completed by CI**:
- Hands-on phone smoke testing, permission flows, location consent and offline behavior.
- TalkBack, contrast, font-scale/accessibility checks.
- Privacy policy review, final published URL and manifest/runtime permission reconciliation.
- Provider endpoint-by-endpoint current terms, quotas, retention, privacy and attribution evidence; verify Open-Meteo terms (free API is described as non-commercial and CC BY 4.0, quotas documented in README—recheck current policy), KNMI terms and MeteoAlarm feed terms.
- Signing key, release signing configuration and secure key custody.
- Store listing assets, declarations, data safety, policy URL and submission readiness.
- Download exact CI artifact for intended candidate, verify SHA-256 and provenance manifest/run SHA, then preserve run URL and digest; artifact expires after 7 days and is debug-only.

Do not label release candidate ready until blockers are itemized and evidence recorded.

## 7. Build/test commands and CI

Project docs specify Android Studio, JDK 17, Gradle 8.13, AGP 8.13.x. CI runs:

```bash
gradle testDebugUnitTest
gradle lintDebug
gradle assembleDebug
```

On green run, verify the run’s artifact and provenance fields match the target commit. Never infer success from a prior run or same branch name.

## 8. Next-agent runbook

### At next monitor

1. Combined fetch:
   - `GET /repos/MisterVerhoef/Lekker-Weertje/branches/feature/live-weather-mvp`
   - `GET /repos/MisterVerhoef/Lekker-Weertje/actions/runs?branch=feature%2Flive-weather-mvp&per_page=8`
2. Check if #495 completed and whether its SHA is exactly current HEAD.
3. If failed: fetch jobs for that run, then logs only for failed job(s); diagnose.
4. If running: do not poll further until next scheduled check.
5. If green: review branch roadmap/checklist and implement one small coherent release-hardening batch (not several uncoordinated pushes). Radar investigation is the highest user-visible priority.
6. Commit only to feature branch; one integrated CI run.
7. Report concise verified evidence, no speculative “fixed” claims.

### Safe GitHub API/tool patterns

Use connected GitHub tools via functions Code Mode. Combined monitor example:

```js
const repo="MisterVerhoef/Lekker-Weertje";
const r=await Promise.all([
 tools.mcp__GitHub__fetch({url:`https://api.github.com/repos/${repo}/branches/feature/live-weather-mvp`}),
 tools.mcp__GitHub__fetch({url:`https://api.github.com/repos/${repo}/actions/runs?branch=feature%2Flive-weather-mvp&per_page=8`})
]);
const b=JSON.parse(r[0].result.content),j=JSON.parse(r[1].result.content);
text(JSON.stringify({head:b.commit.sha,runs:j.workflow_runs.map(x=>({
 run:x.run_number,id:x.id,sha:x.head_sha,status:x.status,conclusion:x.conclusion,url:x.html_url
}))}));
```

For failed jobs use `mcp__GitHub__fetch_workflow_run_jobs`, then `mcp__GitHub__fetch_workflow_job_logs` only for failed job ID(s). Fetch files on branch with `mcp__GitHub__fetch_file`. Do not modify main.

## 9. Product/source honesty

- Forecast/model spread is not confidence.
- Radar extrapolation can miss newly forming showers.
- MeteoAlarm is not a replacement for NL-Alert or official safety channels.
- Cache fallback must be labeled with saved timestamp/staleness.
- Avoid secret/API-key inclusion in logs, source, APK or handoff.
- Distinguish provider/service failure from parsing or UI failure.

## 10. Useful links

- Repository: https://github.com/MisterVerhoef/Lekker-Weertje
- Branch: https://github.com/MisterVerhoef/Lekker-Weertje/tree/feature/live-weather-mvp
- Actions: https://github.com/MisterVerhoef/Lekker-Weertje/actions
- Release checklist: https://github.com/MisterVerhoef/Lekker-Weertje/blob/feature/live-weather-mvp/RELEASE_CHECKLIST.md
- Validation record: https://github.com/MisterVerhoef/Lekker-Weertje/blob/feature/live-weather-mvp/RELEASE_VALIDATION_RECORD.md
- Privacy draft: https://github.com/MisterVerhoef/Lekker-Weertje/blob/feature/live-weather-mvp/PRIVACY_POLICY_DRAFT.md
