# Contributing

Thanks for helping. Bug reports, new checks and fixes are all welcome.

## Before you start

- **Bugs and ideas:** open an [issue](https://github.com/sam-ash-cy/sams-android-security-platform/issues/new/choose) first, so we can agree on the approach before you write code.
- **Security problems:** don't open an issue. Follow [SECURITY.md](SECURITY.md).
- **Your phone's details help:** model, Android version, One UI version if it's a Samsung, and the app version (Settings → About this app).

## Adding a check

Most new checks are one JSON entry in `catalogue/controls/`, with no Kotlin needed. See [Catalogue data](docs/modules/catalogue-data.md) for the fields.

- Mark a check `"confidence": "unverified"` until it has been confirmed on a real phone. Unverified checks only show with **Show experimental controls** on.
- Samsung settings keys are found with the tools in `tools/` ([on-device runbook](tools/on-device-runbook.md)).
- `RepoCatalogueTest` checks every entry; run it before opening a pull request.

## Making a change

1. Fork the repository and create a branch named `<type>/<short-description>`, for example `fix/lock-screen-crash` or `feat/new-radio-check`.
2. Build and test (see [Building, brands and releases](docs/development.md)):
   ```bash
   ./gradlew test :android:app:lintDefaultDebug
   ```
3. Write commit messages and the pull request title in the [Conventional Commits](https://www.conventionalcommits.org/) style: `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`, `ci:`.
4. Open a pull request against `main` and fill in the template. CI must pass before it can be merged.

## Ground rules

- **No internet permission.** The app works offline, and a release build fails if `android.permission.INTERNET` appears.
- **No new dependencies** without discussing them in an issue first.
- **Changes must be undoable.** Anything that writes a setting goes through the change manager, so it's saved first and can be undone.
- **Plain language.** App text lives in `strings.xml`; keep it short and free of jargon.
- **Rebranding** needs no code: see "Renaming the app" in [docs/development.md](docs/development.md).

By contributing, you agree that your work is released under the project's [MIT licence](LICENSE).
