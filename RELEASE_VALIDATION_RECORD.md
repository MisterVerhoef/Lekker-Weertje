# Release validation record

Use one dated copy/section per candidate release. This is a human-observed test record; CI status alone is not evidence for device, privacy, accessibility, signing or provider-terms checks.

## Candidate and environment

- App version name/code:
- Git commit:
- CI run URL and result:
- Release artifact (secure location; do not commit signing material):
- Tester:
- Test date (UTC):
- Device model / Android version / API level:
- Distribution target:
- Privacy policy public URL (final, no placeholders):
- Privacy/manifest/runtime reconciliation evidence:
- Provider terms review date and evidence links (Open-Meteo / KNMI / MeteoAlarm):
- Attribution verification evidence:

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
