# 0014. Testing and CI

Status: Accepted · Date: 2026-12-01

## Decision
**Tests**
- `shared/*`: JVM unit tests for the catalogue loader, schema validation, engine, scoring, snapshot and revert logic, and the deny-list guard.
- `android/executors`: unit tests that run against a fake shell or settings backend. Each command template is tested for argument escaping and its allowlist regexes.
- `android/app`: Compose UI tests for the switch states, the fallback to Settings, and accessibility labels.
- **On-device test script** (`tools/device-check`): run manually on the S24 FE. It records for each control whether the read and write worked, and whether the value survived a reboot.

**CI (GitHub Actions)**
- On every PR, run:
  - Lint: ktlint and Android lint.
  - Unit tests.
  - The catalogue schema check and the deny-list check.
  - A build of every brand flavor.
  - Dependency licence and vulnerability checks.
- On a tag: build signed release APKs, attach them to a GitHub Release, and publish the checksums.
- Third-party actions are pinned to a commit SHA, and the workflow token gets least-privilege permissions.

**Process**
- Branches are named `<type>/<short-description>`, and commit messages follow Conventional Commits.
- Run `/security-review` before every PR that changes executors, privilege, the deny list or CI.

## Consequences
- A catalogue PR that breaks the schema or touches the deny list cannot merge.
- Device behaviour is checked manually per OS release, because emulators don't match One UI.
