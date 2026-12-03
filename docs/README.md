# Documentation

Start with the [project README](../README.md) for what the app does and how to install and update it.

## Using the app

- [User guides](user-guides/README.md): checks and bundles, getting access and Shizuku, Settings, app lock, background check, Audit log and undo.

## How it works

- [Security model](security-model.md): permissions, exported components, the shell allowlist and deny list, and what the app does not protect against.
- [Building, brands and releases](development.md): requirements, build and test commands, white-label brands, releases and tools.

## Modules

| Module | Doc |
|--------|-----|
| `:shared:core` | [core](modules/core.md) |
| `:shared:catalogue` | [catalogue](modules/catalogue.md) |
| `:shared:store` | [store](modules/store.md) |
| `:android:app` | [app](modules/app.md) |
| `:android:executors` | [executors](modules/executors.md) |
| `:android:privilege` | [privilege](modules/privilege.md) |
| `catalogue/` data | [catalogue data](modules/catalogue-data.md) |

## Decisions, tests and research

- [Architecture decisions](decisions/README.md): why things are built the way they are.
- [Test plans](test-plans/): manual on-device checks per feature.
- [On-device runbook](../tools/on-device-runbook.md): checking controls and finding Samsung settings keys.
- [README structure research](research/readme-structure.md): how this README was shaped, with sources.
