# Test plan: Export, import and audit report (M6)

Branch `feat/platform-coverage`. ADR 0010 and 0018 (Update M6).

## Automated

```
./gradlew :shared:core:jvmTest :shared:store:jvmTest :android:app:testDefaultDebugUnitTest
```

| Test | Covers |
|---|---|
| `ProfilesTest.exportCarriesOnlyHardenedControlsTheAppCanWrite` | only passing, app-writable controls; option value kept; no `lock_app` |
| `ProfilesTest.roundTripBecomesABundleWithChoices` | encode then import gives the bundle ids and choices |
| `ProfilesTest.badFilesAreRefusedWhole` | not JSON, other format, version 2, unknown field, over 256 KB |
| `ProfilesTest.entriesTheAppCantSafelyApplyAreLeftOut` | unknown id, Settings-only, deny-listed, value outside options, bad id (not echoed) |
| `ProfilesTest.settingsCanOnlyGetStronger` | turning on allowed; turning off a protection, `lock_app` and bad values refused |
| `ProfilesTest.brandLockedSettingsAreKept` | "theme: set by your organisation" |
| `BundlesTest.choicesFromAProfileAreWritten` | the picked option is written; one outside the options fails |
| `AuditReportTest` (2) | headings, counts, order, no values, `\|` and line breaks escaped |
| `AppSettingsTest.protectedRowsAndUnknownNamesRejected` | a brand may hide `profiles` |

## Manual (Galaxy S24 FE, One UI 8.5)

1. **Export.** Settings, Data, "Export profile": the file picker opens with `hardening-profile.json`. Save to Downloads: "Profile saved." Open it: `format`, `version`, `controls` (only hardened ones), `settings`. No values for controls without options.
2. **Report.** "Save audit report": `audit-report-<date>.md`. It lists every category with Hardened, Not hardened etc. Search it for a proxy host or the Wi-Fi Direct name: absent.
3. **Import round trip.** Undo a few changes in the Audit log, then "Import profile" and pick the export. The dialog says how many settings are previewed. Tap Import: "Imported profile" opens with those controls under Will change. Apply: they're hardened again; Undo works.
4. **Can't weaken.** Edit the file: set `"hide_in_recents": "false"` and `"lock_app": "true"`. Import: "2 entries are left out", and the App log lists both. Hide in Recents stays on.
5. **Bad files.** Import a photo: "This isn't a profile file." Import a 1 MB text file: "The file is too large to be a profile." Add `"extra": 1` at the top: refused.
6. **Brand.** On a brand with `"hidden": ["profiles"]`: Export and Import are gone, Save audit report stays.
7. **Lock.** With the app lock on and a 1-minute delay, export: returning from the picker doesn't ask to unlock. Import with "Ask again before changes" on: asks once before Import.
8. **Process death.** Import, then on the preview run `adb shell am kill <package>` from the background and reopen: the preview shows "Bundle not found"; nothing was applied. Import again.
