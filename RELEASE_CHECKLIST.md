# Release readiness checklist

CI can run JVM unit tests, Android lint and build the debug APK. The following release checks require a human or a signed release environment; do not mark them complete based only on CI.

## Release configuration
- [ ] Confirm application ID and intended version name/code.
- [ ] Build and install a release variant; verify shrinking/obfuscation if enabled.
- [ ] Configure signing through protected CI secrets or a secure local keystore. Never commit keystore files, passwords or signing keys.
- [x] Android backups preserve general settings, but exclude saved favorite locations (`saved_locations.xml`) and coordinate-keyed forecast cache (`forecast_cache_v1.xml`) from cloud backups and device transfers.
- [ ] Confirm target API requirements for the intended distribution channel.
- [ ] Create production app icon, screenshots, listing text and store assets.

## Privacy, providers and attribution
- [ ] Complete and review [PRIVACY_POLICY_DRAFT.md](PRIVACY_POLICY_DRAFT.md): replace every bracketed placeholder, confirm provider privacy/terms URLs and actual data flows, and obtain appropriate legal/privacy review.
- [ ] Publish the final policy at a stable public HTTPS URL; verify it opens without sign-in and link that exact URL from the app's privacy/source screen and the distribution listing. Do not ship while the draft or placeholders remain.
- [ ] For every provider (Open-Meteo forecast/geocoding, KNMI WMS and MeteoAlarm), record the exact endpoint/feed or dataset, terms/attribution URL, date checked, applicable quota/licence and distribution decision in the validation record; recheck current Open-Meteo forecast and Geocoding terms, attribution, quotas and model availability and confirm the free API is appropriate for non-commercial use.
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
- [ ] Alerts: NL/BE/DE selection, empty feed, feed error, details and disclaimer.
- [ ] Settings: unit changes apply consistently and persist after restart.
- [ ] Accessibility: TalkBack focus/order and announcements; 200% font scale; contrast in all states; tap targets and controls; no color-only meaning.
- [ ] Lifecycle: rotate/recreate, background/foreground, low-memory behavior, slow network.
- [ ] Verify behavior on at least one older supported Android version and current Android version.

## Distribution gate
- [ ] All above checks recorded, blockers fixed, release APK signed and reproducible.
- [ ] Confirm release notes and source/data disclaimers.
