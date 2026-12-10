# Release validation record

Use one dated copy/section per candidate release. This is a human-observed test record; CI status alone is not evidence for device, privacy, accessibility, signing or provider-terms checks.

## Candidate and environment

- App version name/code:
- Git commit:
- CI run URL and result:
- Expected repository / branch / candidate commit SHA:
- Selected workflow run number / run ID:
- GitHub Actions artifact archive digest (if exposed; distinct from APK checksum):
- Debug APK SHA-256 (verified after download):
- Artifact provenance fields checked against GitHub run (repository, branch, commit, workflow, run number, run ID): Not run
- Checksum verification (`sha256sum -c`): Not run
- Release artifact (secure location; do not commit signing material):
- Tester:
- Test date (UTC):
- Device model / Android version / API level:
- Distribution target:
- Privacy policy public URL (final, no placeholders):
- Privacy/manifest/runtime reconciliation evidence:
- Provider terms review date and evidence links (Open-Meteo / KNMI / MeteoAlarm):
- Attribution verification evidence:

## Provider evidence ledger

Populate this ledger from the checked-out implementation and the providers' current official documentation on the actual review date. Record the full request path/feed (including query/path pattern, but never real coordinates, user search text, tokens or IPs), exact legal/privacy source URL, date/time checked (UTC), licence/attribution, quota/rate-limit, retention/privacy findings, evidence link or archived reference, and release decision. A provider landing page or an earlier README statement is not proof of current terms. Mark unknown items **Blocked**; do not infer them.

| Integration | Endpoint/feed pattern observed in source | Official terms/privacy evidence | Checked (UTC) | Licence/attribution and quota | Retention/privacy finding | Decision / evidence |
|---|---|---|---|---|---|---|
| Open-Meteo forecast | `https://api.open-meteo.com/v1/forecast` | | | | | |
| Open-Meteo geocoding | Verify base URL and `/v1/search` in current source | | | | | |
| KNMI radar WMS | `https://anonymous.api.dataplatform.knmi.nl/wms/adaguc-server`; dataset `radar_forecast_2.0a` | | | | | |
| MeteoAlarm | Verify selected country slug/feed URL pattern in current source (NL/BE/DE) | | | | | |

Do not mark provider review complete until the actual endpoints in source, runtime requests, attribution shown in-app, current terms and the privacy-policy wording reconcile. If a legal interpretation is uncertain, leave the release decision blocked for qualified review.

## Scenario results

For each scenario in [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md), record **Pass**, **Fail**, **Blocked** or **Not run**, plus concise evidence (observed behavior, screenshot/issue reference, and conditions). Do not include personal location data, account credentials, private keys or sensitive logs.

| Scenario / checklist item | Status | Evidence / issue | Follow-up owner |
|---|---|---|---|
| Fresh install and initial/error states | Not run | | |
| Location permission matrix and fallback | Not run | | |
| Search, favorites and persistence | Not run | | |
| Offline cache and retry | Not run | | |
| Partial model failures and charts | Not run | | |
| Radar outage, timeline and attribution | Not run | | |
| MapLibre style retry budget and exhausted retry affordance | Not run | | |
| Overlay replacement failure shows current bitmap fallback and bounded recovery | Not run | | |
| Alerts country selection, empty/error/details | Not run | | |
| Settings persistence | Not run | | |
| TalkBack, 200% font scale, contrast, targets | Not run | | |
| Lifecycle, slow network and low memory | Not run | | |
| Older supported Android version | Not run | | |
| Current Android version | Not run | | |
| Release variant, shrinking and signing | Not run | | |
| Privacy/data-flow and provider terms review | Not run | | |
| Provider endpoint, licence, quota and attribution evidence (Open-Meteo / KNMI / MeteoAlarm) | Not run | | |

## Blockers and disposition

- Open blockers:
- Accepted limitations (with rationale):
- Release decision: **Not approved / Approved**
- Approver and date:

Approval requires no unresolved release-blocking failures, a published final privacy policy, and a signed/reproducible release artifact. Keep this record factual; a “Not run” or “Blocked” item must not be represented as passed.


## Automated CI evidence — 2026-12-10 (UTC)

- Workflow: [Android build #521](https://github.com/MisterVerhoef/Lekker-Weertje/actions/runs/48453800272)
- Run ID: `48453800272`
- Candidate commit tested: `0fd5ddead5db8b3a0431b8914ab90839b24a670a`
- Branch: `feature/live-weather-mvp`
- Workflow conclusion: **success** (attempt 1).
- Automated steps observed successful: privacy manifest guard helpers; privacy-sensitive manifest/backup validation; JVM unit tests; Android lint; debug APK assembly; APK/checksum generation; build provenance manifest; validation artifact upload.
- Scope limitation: this is automated CI evidence for a debug validation artifact only. It is not a signed release build and does not establish device smoke-test, checksum/provenance verification by a human, accessibility, provider-terms/licence, published privacy policy, signing, or store approval. Those checklist items remain open until evidenced in a candidate-specific human validation record.

## Automated CI evidence — 2026-12-10 (UTC), run #522

- Workflow: [Android build #522](https://github.com/MisterVerhoef/Lekker-Weertje/actions/runs/48461731364)
- Run ID: `48461731364`; attempt: 1; job: `build` (`148863491143`).
- Candidate commit tested: `51d120a05db800c1b845a237f81f58a67bada0c4`.
- Branch: `feature/live-weather-mvp`; conclusion: **success**.
- Verified job steps completed successfully: privacy manifest guard helpers; privacy-sensitive manifest/backup validation; JVM unit tests; Android lint; debug APK assembly; APK checksum generation; build provenance manifest; validation artifact upload.
- Scope limitation: this is automated CI evidence for a debug validation artifact only. It is not a signed release build and does not establish human checksum/provenance verification, device smoke tests, accessibility, current provider terms/licences, publication of the final privacy policy, signing, or store approval. These remain open.


## Automated CI evidence — 2026-12-10 (UTC), run #523

- Workflow: [Android build #523](https://github.com/MisterVerhoef/Lekker-Weertje/actions/runs/48469405990)
- Run ID: `48469405990`; attempt: 1; job: `build` (`148889504234`).
- Candidate commit tested: `de658a8504ec36eb8301e31d371a4a6fa3b747ca`.
- Branch: `feature/live-weather-mvp`; conclusion: **success**.
- All observed job steps completed successfully: checkout, Java/Gradle setup, privacy guard helpers, manifest/backup validation, unit tests, Android lint, debug APK assembly, checksum generation, provenance manifest, and artifact upload.
- Scope limitation: successful CI is evidence for this debug validation artifact only. Human checksum/provenance verification, device tests, accessibility, provider terms/licences, final published privacy policy, signing, and store approval remain unverified and open.


## Automated CI evidence — 2026-12-10 (UTC), run #524

- Workflow: [Android build #524](https://github.com/MisterVerhoef/Lekker-Weertje/actions/runs/48476956672)
- Run ID: `48476956672`; attempt: 1; job: `build` (`148914769181`).
- Candidate commit tested: `31448d82b5b72e01d2a354379fd7a315e4faf9a8`.
- Branch: `feature/live-weather-mvp`; conclusion: **success**.
- Successful steps: checkout, Java/Gradle setup, privacy guard helpers, manifest/backup validation, JVM unit tests, Android lint, debug APK assembly, checksum generation, provenance manifest, and validation artifact upload.
- Scope limitation: this verifies the automated debug validation workflow only. It does not substitute for downloading the exact run artifact, independently checking APK checksum/provenance, device/accessibility tests, current provider terms and attribution, final published privacy policy, signing, or store approval. Those remain open.

## Automated CI evidence — 2026-12-10 (UTC), run #525

- Workflow: [Android build #525](https://github.com/MisterVerhoef/Lekker-Weertje/actions/runs/48484674708)
- Run ID: `48484674708`; attempt: 1; workflow: `Android build`.
- Candidate commit tested: `1af2e33c439f00b17b4324fdcdfb1261e200e262`.
- Branch: `feature/live-weather-mvp`; conclusion: **success**.
- This is the current observed branch HEAD. The run is a push-triggered Android validation workflow; it does not represent a signed release.
- Automated scope (per workflow): Python privacy guard tests, manifest/backup validation, JVM unit tests, Android lint, debug APK assembly, checksum generation/verification, provenance manifest assertions, and 7-day validation artifact upload.
- Human scope remains **not verified**: download/independent checksum and provenance review of this exact artifact; install/device and accessibility testing; current provider terms/licence/attribution review; final published privacy policy; release signing and store readiness. No item above is marked passed by this CI record.

## Automated CI evidence — 2026-12-10 (UTC), run #526

- Workflow: [Android build #526](https://github.com/MisterVerhoef/Lekker-Weertje/actions/runs/48492780783)
- Run ID: `48492780783`; attempt: 1; job: `build` (`148967531299`).
- Candidate commit tested: `404a3d23f99bdaed893ccdbd278639984ac6c7e5`.
- Branch: `feature/live-weather-mvp`; conclusion: **success**. This is the verified branch HEAD at this monitor check.
- All job steps succeeded: checkout, Java/Gradle setup, privacy guard helper tests, manifest/backup validation, JVM unit tests, Android lint, debug APK assembly, checksum generation, provenance manifest, and artifact upload.
- Scope limitation: automated debug artifact only. Exact-artifact download and human checksum/provenance inspection, device/accessibility tests, current provider terms/licence/attribution, final public privacy policy, signing, and store approval remain unverified and open.


## Automated CI evidence — 2026-12-10 (UTC), run #527

- Workflow: [Android build #527](https://github.com/MisterVerhoef/Lekker-Weertje/actions/runs/48501479703)
- Run ID: `48501479703`; attempt: 1; job ID: `148996577095`; job name: `build`.
- Candidate commit tested: `07afdf95312410b8843948a11bb89083a6f17102`; branch: `feature/live-weather-mvp`; conclusion: **success**.
- Verified successful job steps: checkout; Java 17 and Gradle setup; privacy guard helper tests; manifest/backup validation; JVM unit tests; Android lint; debug APK assembly; APK SHA-256 generation; build-provenance manifest; validation artifact upload; post-job cleanup.
- The branch ref currently points to this exact tested SHA. The latest-ten branch-scoped Actions query shows #527 as newest and completed; preceding #526–#521 are successful, #520 failed, and #519 succeeded. No newer active run was returned.
- Scope limitation: this run proves automated CI for a debug validation artifact only. It does not establish exact-artifact download and independent checksum/provenance verification, installation/device or accessibility testing, current provider terms/licence/attribution review, publication of a final privacy policy, signing, or store approval. Those remain open and are not marked passed.
