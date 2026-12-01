# 0004. Module structure

Status: Accepted · Date: 2026-12-01

## Decision
```
sams-android-security-platform/
├─ catalogue/                 # data only (ADR 0005, 0008)
│  ├─ controls/*.json         # one file per category
│  ├─ bundles/*.json          # presets: maximum, privacy, debloat-safe…
│  ├─ blocklists/*.txt        # domain lists for DNS/firewall apps
│  ├─ brands/*.json           # white-label configs
│  └─ schema/*.schema.json
├─ shared/                    # Kotlin Multiplatform
│  ├─ core/                   # models (Control, Mechanism, Tier, State, Snapshot), rules engine, scoring
│  ├─ catalogue/              # load + validate catalogue, filter by platform/OEM/OS/tier
│  └─ store/                  # snapshots + confirmations (expect/actual file storage)
├─ android/
│  ├─ app/                    # Compose UI, navigation, brand flavors
│  ├─ privilege/              # tier detection; WriteSecureSettings + Shizuku providers
│  └─ executors/              # Settings, Shell, Package, AppOps, Permission, NetPolicy, Intent
├─ ios/                       # placeholder until ADR 0012 starts
├─ tools/                     # catalogue validator, Samsung settings diff script (ADR 0011)
└─ docs/decisions/
```

Gradle modules: `:shared:core`, `:shared:catalogue`, `:shared:store`, `:android:app`, `:android:privilege`, `:android:executors`.

**Dependency rule:**
- `android/*` may depend on `shared/*`. Nothing in `shared/*` may import Android or iOS APIs.
- The UI depends only on core interfaces, never directly on executors.
- Only `:android:privilege` knows about Shizuku.

## Consequences
- Adding a control means adding a catalogue entry. A new executor is needed only for a new mechanism type.
- Adding a platform means writing new executors and a new UI shell, while the core is reused.
- Modules stay small and each can be tested on its own.
