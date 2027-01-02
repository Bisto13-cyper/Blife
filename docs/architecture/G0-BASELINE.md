# G0 — Baseline audit (Main implementation, chunk 1)

Baseline: `f759f28`, debug 0.55.4/vc66, Room schema v38, single module,
307 main Kotlin files, no INTERNET permission, core material icons only.
Sources: `main.md`, `ideas.md`, MAIN-IMPLEMENTATION-PLAN.md, settings/shell
mockup. Principles (owner): maximum flexibility + simplicity (presets and
simple editing AND full flexibility), extreme extensibility (adding =
registering something new, never editing old code), engines as separable
packages with clean interfaces (`core/engines/...`), theme tokens keeping
current colors, organized code.

## Code map vs main.md §9 responsibilities (no blind moves)

| Responsibility | Where it lives now | Chunk-1 move |
|---|---|---|
| App shell / navigation | `ui/home/HomeScreen.kt` (5 fixed tabs), `ui/side/SideBar.kt`, routes in `ui/BlifeApp.kt` | G1 registry drives tabs; G2 shell: centered raised Main + 4 user slots, More, side drawer/rail |
| Global search / commands | `ui/search/` + `data/repository/SearchRepository.kt` (6 kinds, only tasks open) | G3 command registry + all kinds open + grouped/filtered |
| Settings | `data/prefs/Preferences.kt` (118 keys, one SharedPreferences file, hand-maintained refresh/backup lists), `ui/settings/` | G4 declarative schema/inventory + profiles; storage unchanged |
| Engines (pure logic) | `core/` flat (~100 files: editor, colors, sheets, relations…) | New engines under `core/engines/{sections,navigation,commands,settings}/`, pure Kotlin, unit-tested; old core files stay |
| Feature content | `ui/<section>/` per section, own shells | Untouched except registration |
| Data | `data/{dao,entity,repository,prefs,history,relation,vault}` | No schema change in chunk 1 |
| Theme | `ui/theme/`, `core/Look.kt`, Smart Colors | Tokens = existing Material colorScheme roles; no color change |

## Settings inventory (summary; full registry lands in G4)

118 preference keys in `Preferences.kt`: theme/looks, profile, Notes
section, Ideas section (separate stores, titles "Notes settings" /
"Ideas settings"), page defaults + per-page overrides (3 scopes),
toolbar models, colors/palettes, sheet themes, todo defaults, history,
pets, feature toggles. Four levels already exist implicitly
(app → section → group/document → page/item); G4 makes them explicit in
schema without moving any stored value. Backup: whole-store
`exportAll`/`importAll` (type-faithful, Float lesson applied) — every new
key in chunk 1 rides it automatically and is audited per group.

## Kotlin / Rust decision

All chunk-1 work is Kotlin. No measured hot path: registry lookup,
navigation config, command filtering and settings resolution are trivial
in Kotlin; Rust gate (main.md §10.3) not met. Revisit only for Room
geometry / large search indexing with profiling evidence (G9+).

## Room 3D technique (Q-F, decided for later groups)

Compose Canvas custom isometric projection, no heavy library, no Rust
unless measured. Not part of chunk 1.

## What will not change

Offline/no INTERNET; Notes ≠ Ideas stores and titles; 4 settings levels /
3 page scopes; Filter ≠ Search; no code formatting in the editor;
hiding UI never disables a feature or deletes data; existing data,
models, backup format and release line untouched; additive migrations
only (none needed in chunk 1); feature internals not rewritten.

## Verification reality

Gradle cannot run in this VM (Java loopback). Pure-Kotlin engines and
their JUnit tests are compiled/run locally with the cached Kotlin
compiler at `-Xmx320m` (CI test heap); strings en/ar parity checked by
script; Compose UI compile is proven by CI after push. Device behavior
remains the owner's phone round.
