# Blife — New Architecture (proposed, minimum necessary change)

> Design only; nothing here is implemented by this document. Principle:
> **name and formalize what already works, add thin seams where the
> current shape repeatedly causes bugs, rewrite nothing.** Blife stays
> single-module, offline-first, no `INTERNET`, manual DI, pure-`core`
> decision logic, blocks-as-truth editor, stable UUID identity,
> relations-not-foreign-keys. Every major change below states: what
> exists / what changes / why / affected files / what remains unchanged.
> Engine detail: `ENGINES.md`. Settings detail: `SETTINGS-SYSTEM.md`.
> Order and gates: `ROADMAP.md`. Decisions needing the owner:
> `OPEN-QUESTIONS.md`.

## 1. Shape of the proposal in one page

```
┌──────────────────────────────────────────────────────────────┐
│ Sections (ui/<section>) — screens + ViewModels, as today      │
│ Tasks · Ideas · Sheets · Notes · Works · People · Roadmap ·  │
│ side rooms · life tracking · Vault · Connect                 │
├──────────────────────────────────────────────────────────────┤
│ Blife Core (new name, mostly existing code)                  │
│  Navigation shell + Main Tab config · Settings registry ·    │
│  Relations/mentions resolver · Search index facade ·         │
│  Notification scheduler facade · Transfer/backup facade ·    │
│  Theme/colour/layout tokens · Automation rule host           │
├──────────────────────────────────────────────────────────────┤
│ Engines (core/, pure decisions; data/ adapters)              │
│  Search · Relations · Settings · Automation · Notification · │
│  Data&Storage · Security · UI&Layout · Sync&Transfer         │
├──────────────────────────────────────────────────────────────┤
│ Storage: Room v38+ (48 tables) · blife_settings prefs ·      │
│ filesDir/images+attachments · history blobs · Keystore       │
└──────────────────────────────────────────────────────────────┘
```

"Blife Core" is **not a new Gradle module** and not a new layer of
indirection for its own sake. It is the named set of shared contracts
that sections already depend on implicitly (navigation callbacks,
`EntityRef`, `Preferences` flows, `SettingsUi`, colour system), made
explicit so a section registers itself instead of being hand-wired in
five places. The single-module build stays; package boundaries are
enforced by review + a lint-style import check script, not by Gradle.

## 2. Blife Core

### 2.1 Section registry (navigation + Main Tab foundation)

- **Exists**: 35 string routes in `ui/BlifeApp.kt`; 5 hardcoded bottom
  tabs as state in `ui/home/HomeScreen.kt`; sidebar and Blocks shelf
  hand-listed; `openRelated` hand-maps kind→route.
- **Changes**: one `SectionDescriptor` list in `core/` (pure data:
  id, title string res key, icon id, route, tab eligibility, sidebar/
  blocks placement, search provider id, settings registration id,
  relation kinds owned). `BlifeApp`, `HomeScreen`, `SideBar`,
  `BlocksScreen` render from the registry. Routes and screens unchanged.
- **Why**: adaptive interface and Main Tab customization (owner-named
  directions) are impossible while tabs/sidebar/blocks are three
  hand-maintained lists; every new section currently edits 4+ files.
- **Affected**: `ui/BlifeApp.kt`, `ui/home/HomeScreen.kt`,
  `ui/side/SideBar.kt`, `ui/blocks/BlocksScreen.kt`, new
  `core/Sections.kt` + test.
- **Unchanged**: every screen, route string, back behaviour, tab state
  semantics (tabs remain state, not routes).

### 2.2 Main Tab and navigation customization

- **Exists**: fixed TASKS/IDEAS/SHEETS/NOTES/WORKS; profile strip;
  sidebar; Blocks overflow.
- **Changes**: user-configurable tab bar over the registry: choose
  which sections are tabs (3–6, approval item), order, start tab;
  remaining sections stay reachable via sidebar/Blocks, which become
  two renderings of the same "not-a-tab" set. Config stored as one
  encoded pref (core codec + test), backup-covered automatically.
  Back hierarchy unchanged in spirit: sidebar → start tab → Stay/Exit;
  "start tab" replaces hardcoded tab 0.
- **Why**: owner asked for Main Tab/navigation customization; registry
  (2.1) makes it a rendering choice, not a navigation rewrite.
- **Affected**: `ui/home/HomeScreen.kt`, `data/prefs/Preferences.kt`
  (one key/flow), settings hub (one new category), strings en/ar.
- **Unchanged**: section screens, deep routes, `openRelated`, editor
  internal navigation (Page Selector etc. untouched).

### 2.3 Adaptive interface

- **Exists**: phone-first Compose; some width-aware code in sheets/
  editor; no window-size-class system; pet overlay app-wide.
- **Changes**: a small `LayoutEngine` token set (see ENGINES.md):
  window width class (compact/medium/expanded), density, and per-section
  layout policies declared in the section descriptor (e.g. Sheets and
  Roadmap prefer expanded two-pane; Notes editor keeps three regions at
  every width, wider canvas only). Navigation shell adapts: bottom tabs
  (compact) → navigation rail (medium) → rail + persistent sidebar
  (expanded), all rendering the same registry + tab config.
- **Why**: owner-named direction; tablets/foldables currently get a
  stretched phone UI. Token/policy approach avoids per-screen forks.
- **Affected**: `ui/home/HomeScreen.kt` shell, `ui/theme/`, new
  `core/Layout.kt`; opt-in per section afterwards.
- **Unchanged**: all section internals initially; editor three-region
  rule (Page Selector top, settings behind gear, editing bottom only)
  holds at every width.

## 3. Shared Engines (summary; detail in ENGINES.md)

Nine named engines, but **three merges** the codebase argues for:

| Engine | Verdict | Reuses |
|---|---|---|
| Search | New facade over existing searches + one index | `SearchRepository`, per-section searches, `ArabicText` |
| Relations | Formalize existing | `Relations`, `MentionRepository`, `openRelated` |
| Settings | Registry over existing store | `Preferences`, `SettingsUi`, scope popup |
| Automation | New thin host over existing rules | recurrence/rollover, conditional rules, theme schedule |
| Notification | Facade over existing | `ReminderScheduler/Worker`, `Notifications` |
| Data & Storage | Formalize existing | Room, repositories, history, file guard |
| Security | Formalize + close gaps | vault cipher/keystore, biometric gate |
| UI & Layout | Tokens over existing | `SettingsUi`, colour system, Looks, picker |
| Sync & Transfer | Facade; **no online sync** | backup v2, BCSV, Bluetooth Connect, SAF files |

Merges: Notification is a delivery arm of Automation triggers (one
scheduler, two faces); Security's storage half lives in Data & Storage
(key management stays separate); Sync & Transfer is Data & Storage's
boundary format layer, not a second store. Each engine: pure decisions
in `core/`, Android/Room adapters in `data/`/`work/`, UI consumes
StateFlows/callbacks. No engine gets its own database or prefs file.

## 4. Module communication rules (proposed, mostly already true)

1. Sections talk through Core contracts only: navigation callbacks,
   `EntityRef` + resolver, settings registry, search providers,
   notification requests, transfer catalog. No section imports another
   section's UI package. (Today: mostly true; editor sharing Notes/Ideas
   is the sanctioned exception — one engine, two sections.)
2. Identity is stable UUID; names are display. Relations table remains
   the only cross-section link store; no new foreign keys.
3. Decisions in `core/` with JVM tests; `data/` loads rows and passes
   plain models; UI never re-decides. Fix the two core→data leaks
   (`DayBoard`, `PageStyleCodec`) by moving the plain models into core.
4. Repositories become the real boundary gradually: new code goes
   through repositories; existing UI→DAO calls are migrated when the
   file is touched for another reason, never as a big-bang refactor.
5. Every new store/setting/file type is backup-audited in the same
   change (whole-app backup auto-covers tables/prefs/assets; settings-
   only backup and `refreshAll()` become registry-generated, §5).

## 5. Unified Settings (summary; detail in SETTINGS-SYSTEM.md)

- **Exists**: hardcoded screens, no registry, four implicit levels,
  Search/Filter on two surfaces, manual key/flow/session lists.
- **Changes**: a `SettingDefinition` registry (id, level, section,
  category, kind, scope behaviour, conditional rules, backup/reset
  membership, search keywords) declared beside each section; screens
  render from it using existing `SettingsUi` components. The registry
  **generates** `refreshAll()` coverage, settings-backup key set,
  session snapshot membership, and Search/Filter visibility — deleting
  the four hand-maintained lists that repeatedly caused stale-setting
  bugs. Storage does not move: same `blife_settings` file, same keys,
  same Room page-override columns. Notes≠Ideas stores and titles,
  three-scope centred popup, Filter≠Search, Done in Ideas general,
  To-do owned by To-do — all preserved exactly.
- **Why**: adding one setting today touches ~7 places; missing any one
  is a silent bug (stale after restore, absent from backup, invisible
  to search, not undone by Cancel). Registry makes omission impossible.
- **Affected**: new `core/SettingsRegistry.kt`, `Preferences.kt`
  (generated folds), settings screens become renderers incrementally,
  section descriptors declare their settings.
- **Unchanged**: every setting's meaning, default, key, and screen
  placement; live-preview Done/Cancel session semantics.

## 6. Local data, storage, security, transfer

- **Exists**: Room v38/48 tables/no FKs, one prefs file, filesDir
  images+attachments, history blobs, backup v2, BCSV v3, Bluetooth
  transfer, vault ciphertext+Keystore, Auto Backup rules.
- **Changes** (each small, separately gated in ROADMAP.md):
  1. Commit CI-regenerated schema identity hashes v29–v38; add
     migration tests back to v28→29 boundary as far as fixtures allow.
  2. Vault import UI for `BLIFEVAULT1`; warn in backup UI that vault
     needs passphrase export to move devices; optional auth-bound
     Keystore key (approval item — changes unlock behaviour).
  3. Transfer catalog honesty: implement child selections or remove
     the checkboxes; vault never selectable until it can actually send
     (encrypted, approval item); notes/ideas payloads carry
     pages/blocks/groups/attachments or are labelled partial in UI.
  4. Scheduled local backup (owner approval): WorkManager writes
     backup v2 to a user-chosen SAF folder on a schedule; still no
     network. This is Automation + Sync&Transfer, not cloud sync.
  5. File-reference index: one core-maintained table or derived index
     of file references so deletion guard/backup completeness stop
     depending on text scanning (migration = additive table + backfill).
- **Why**: these are the known data-safety asymmetries in
  OLD-ARCHITECTURE §10; none requires a storage rewrite.
- **Unchanged**: backup v2 format, BCSV v3, history blob format,
  relations model, no-FK stance, offline-first, no INTERNET.

## 7. What deliberately does not change

Single Gradle module; manual DI in `BlifeApplication`; one activity;
string routes; tabs-as-state; shared Notes/Ideas editor engine;
blocks-as-truth; stable UUIDs; relations table; backup/BCSV/history
formats; core-icons-only; en/ar string parity; debug/release split
versioning; Rust only with benchmark evidence (none currently);
Tasks/Roadmap redesign and online sync/accounts remain excluded unless
the owner explicitly reopens them.

## 8. Risks of this proposal

Registry work can become a rewrite if screens are converted all at
once — ROADMAP phases it section by section with the old screens
working throughout. Adaptive layout can destabilize the editor —
editor opts in last, three-region rule is a hard constraint. Search
index (FTS) is the only item needing a real migration decision;
it is isolated and approval-gated. Everything else is additive.
