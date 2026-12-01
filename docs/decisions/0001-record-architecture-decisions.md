# 0001. Record architecture decisions

Status: Accepted · Date: 2026-12-01

## Context
The app will grow across platforms (Android now, iOS later) and across brands (white-label). Decisions need to outlast any one contributor or session.

## Decision
- Keep lightweight ADRs in `docs/decisions/`, named `NNNN-kebab-title.md`, each with the sections Context, Decision and Consequences.
- Keep the index in `docs/decisions/README.md`.
- To change a decision, add a new ADR and mark the old one `Superseded by NNNN`.

## Consequences
- Any PR that changes the architecture, privilege model, deny list or distribution must add or update an ADR.
- Research behind a decision stays in `reports/` and `research_notes/`, and ADRs link to it instead of copying it.
