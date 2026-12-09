# Release readiness checklist

CI can run JVM unit tests, Android lint and build the debug APK. The following release checks require a human or a signed release environment; do not mark them complete based only on CI.

## Release configuration
- [ ] Confirm application ID and intended version name/code.
- [ ] Build and install a release variant; verify shrinking/obfuscation if enabled.
- [ ] For candidate CI builds, select the artifact from the exact GitHub Actions run for the candidate commit (do not rely on a similarly named artifact from another run). Download and extract it; from the directory containing both files run `sha256sum -c app-debug.apk.sha256`. Inspect `build-metadata.txt` and compare `repository`, `branch`, `commit`, `workflow`, `run_number` and `run_id` against the selected run in GitHub; require the intended repository, `feature/live-weather-mvp` (or explicitly approved release branch), and exact candidate SHA/run identity. Record the run URL and verified APK SHA-256 in the validation record. Only smoke-test after checksum and provenance checks; treat this as a debug validation package (7-day CI retention), never as the signed distribution APK. A checksum proves file integrity, not origin by itself. If the Actions artifact API exposes an archive-level digest, record it separately from the APK SHA-256; these hashes cover different byte streams. Confirm the artifact has not expired (debug artifacts are retained for 7 days) and never treat the ZIP digest as the APK checksum.
- [ ] Configure signing through protected CI secrets or a secure local keystore. Never commit keystore files, passwords or signing keys.
- [x] Android backups preserve general settings, but exclude saved favorite locations (`saved_locations.xml`) and coordinate-keyed forecast cache (`forecast_cache_v1.xml`) from cloud backups and device transfers.
- [ ] Confirm target API requirements for the intended distribution channel.
- [ ] Create production app icon, screenshots, listing text and store assets.

## Privacy, providers and attribution
- [ ] Complete and review [PRIVACY_POLICY_DRAFT.md](PRIVACY_POLICY_DRAFT.md): replace every bracketed placeholder, confirm provider privacy/terms URLs and actual data flows, and obtain appropriate legal/privacy review.
- [ ] Publish the final policy at a stable public HTTPS URL; verify it opens without sign-in and link that exact URL from the app's privacy/source screen and the distribution listing. Do not ship while the draft or placeholders remain.
- [ ] Complete the Provider evidence ledger in `RELEASE_VALIDATION_RECORD.md` for each integration using the exact endpoint/feed pattern from source and runtime verification (Open-Meteo forecast and geocoding, KNMI WMS dataset, each selected MeteoAlarm country feed). Link current official terms/privacy sources, record UTC review date, licence/attribution, quotas, retention/privacy findings and distribution decision. Unknown or unverified terms are a release blocker, not an assumed pass.
- [ ] Reconcile every ledger row against actual app requests and visible in-app attribution; preserve evidence references without logging personal coordinates, submitted search text, IP addresses or credentials.
- [ ] Verify that location search sends only the entered place/postcode, only on explicit submit; favorite places remain local.
- [ ] Reconcile the policy against the manifest and runtime behavior: location permission prompts, all outbound endpoints, payloads, local storage, Android backup/transfer behavior, and whether any analytics/crash SDK is present. Document discrepancies and resolve them before release.
- [ ] Reconfirm KNMI radar dataset terms/CC BY 4.0 attribution and WMS shared rate limits.
- [ ] Reconfirm MeteoAlarm terms, attribution and feed limitations; record feed URLs, review date and any regional/availability caveats.
- [ ] Verify attribution is visible in the relevant app screens and that each source's licence/terms evidence is linked or referenced in the validation record.
- [ ] Verify no secrets, debug endpoints or unnecessary permissions are included in the release package.

## Manual device verification
- [ ] Record device/OS/build, date, tester, outcome and any issue in [RELEASE_VALIDATION_RECORD.md](RELEASE_VALIDATION_RECORD.md); do not mark a scenario complete without observed evidence.
- [ ] Fresh install: initial forecast, loading and empty/error states.
- [ ] Location: grant approximate, grant precise, deny, deny permanently; tap-to-request behavior; null/failed location fallback is clearly communicated.
- [ ] Location picker: search by city/postcode, no autocomplete, no results/error/loading states, select a favorite, add/remove favorites and verify persistence after restart; verify geocoding failure does not prevent forecasts for saved places.
- [ ] Offline: cached forecast shown with its timestamp; no-cache error offers retry.
- [ ] Models: partial provider failure and cached fallback; chart selection/series toggles.
- [ ] Radar: WMS outage/error, timeline, playback, refresh, attribution and stale timestamp.
- [ ] Radar map-style retry budget: force style load failure, verify bounded automatic retries and that manual retry is disabled after exhaustion; confirm no repeated MapView creation beyond the budget.
- [ ] Radar overlay fallback: simulate source/layer replacement failure during frame change; verify the latest KNMI bitmap remains visible, stale MapLibre overlay is hidden, and recovery remains bounded.
- [ ] Alerts: NL/BE/DE selection, empty feed, feed error, details and disclaimer.
- [ ] Settings: unit changes apply consistently and persist after restart.
- [ ] Accessibility: TalkBack focus/order and announcements; 200% font scale; contrast in all states; tap targets and controls; no color-only meaning.
- [ ] Lifecycle: rotate/recreate, background/foreground, low-memory behavior, slow network.
- [ ] Verify behavior on at least one older supported Android version and current Android version.

## Distribution gate
- [ ] All above checks recorded, blockers fixed, release APK signed and reproducible.
- [ ] Confirm release notes and source/data disclaimers.
