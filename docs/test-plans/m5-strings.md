# Test plan: Copy in strings.xml (M5)

Branch `feat/platform-coverage`. ADR 0008 (Update M5).

## Automated

```
./gradlew :android:app:testDefaultDebugUnitTest :android:app:lintDefaultDebug
```

- Screen state tests (`ScreenStateTest`, `BundleStateTest`, `SetupFlowTest`) assert the `UiText` resource and arguments chosen, not English text.
- `AuditReportTest` checks the report with English text passed in (`ReportText`), so the report stays testable without Android resources.
- Lint: no `MissingTranslation`/`PluralsCandidate`/`LocalContextGetResourceValueCall`; the baseline stays MissingApplicationIcon 1, UseKtx 6.

## Manual (Galaxy S24 FE, One UI 8.5)

1. **Nothing changed on screen.** Walk Overview, a category, a control (settings and Shizuku tier), a bundle preview, a blocklist, Review, Setup and the wizard, Settings, Audit log, App log, About and the lock screen. Copy matches the previous build, except the singular forms below.
2. **Plurals.** With one item: "1 entry is left out" on import, "Hardened: 1 of 1 scored check" in a report, and one-item counts on the bundle and Review pages read naturally.
3. **Pseudo-locale.** Enable Developer options, Locales, `en-XA` (accented English) and `ar-XB` (right-to-left). Every app string is accented or mirrored. Strings that stay plain are catalogue text, values from the phone, `:shared` reasons or App log entries (ADR 0008 Update M5).
4. **Font size 200%, TalkBack.** Labels aren't cut off; live regions (Setup status, wizard step, Data messages) are read once when they change.
5. **Brand.** A second brand flavour (see the example in `docs/development.md`) still shows its own `app_name`.
