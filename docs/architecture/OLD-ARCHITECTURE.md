# Blife — Old Architecture (as it actually exists)

> Snapshot: HEAD `957604b`, debug **0.55.2/vc64**, release 0.1/vc1,
> Room schema **v38**, no `INTERNET` permission. This document describes
> the code as found, not an idealized version. Companion documents:
> `NEW-ARCHITECTURE.md`, `ENGINES.md`, `FEATURES-BY-SECTION.md`,
> `SETTINGS-SYSTEM.md`, `ROADMAP.md`, `OPEN-QUESTIONS.md`.
> The older, shorter `docs/ARCHITECTURE.md` (written at 0.47.0) is
> superseded by this file where they disagree; its layering rules still hold.

## 1. Project shape

- **One Gradle module**: `settings.gradle.kts` includes only `:app`.
  Feature boundaries are package conventions; nothing stops a cross-feature
  import, and several exist (see §9).
- **429 Kotlin files, ~105,800 lines**: main 307 files / 88,196 lines,
  tests 122 files / 17,579 lines (1,266 `@Test`). **No `androidTest`.**
- Package sizes (main): `ui` 123 files / 53,502 lines (61%),
  `core` 121 / 21,959, `data` 55 / 11,612, `connect` 2 / 679,
  `work` 3 / 193, `notifications` 1 / 97, root 2 / 154.
  Inside `ui`: notes 26/19,500, sheets 12/8,709, roadmap 9/4,014,
  components 18/3,865, ideas 8/3,667, settings 8/2,515, theme 4/852,
  and ~20 small section packages (today, habits, people, projects, vault,
  sleep, expenses, time, pomodoro, memory, ranking, debts, important,
  achievements, insights, review, search, blocks, side, pets, profile, task).
- Largest files: `ui/notes/DocumentEditorScreen.kt` 4,018 lines,
  `ui/notes/NotesSettingsScreen.kt` 2,805, `data/prefs/Preferences.kt`
  2,325, `ui/sheets/SheetEditorScreen.kt` 2,297, `ui/notes/BlockPage.kt`
  1,897, `ui/roadmap/RoadmapMapScreen.kt` 1,598. Fifteen files exceed
  1,000 lines; Notes+Ideas+Sheets UI alone is ~36% of main.
- Tests mirror `core` (105 files), `data` migration tests (10), root (7).
  **Zero UI tests.** The pure-`core` rule is what makes this workable:
  decisions are JVM-tested, Compose is verified by CI compile + the
  owner's phone rounds (`docs/notes-ideas-sheets/PHONE-TEST.md`).
- Resources: 16 XML + launcher PNGs; strings **2,008 en / 2,008 ar**,
  no other locales, `supportsRtl=true`. No `assets/` — all runtime files
  are user data under `filesDir`.

## 2. Layers as they really are

```
core/          114 flat files + model/ (3) + vault/ (4). Intended pure
               Kotlin: no android.*, no Room, no Compose. Two leaks:
               CrashLog.kt imports android.*; DayBoard.kt imports
               data.entity.TaskEntity; PageStyleCodec.kt imports
               Preferences.PageStyle. Otherwise clean, and that purity
               is load-bearing for the test strategy.
data/          Room entities (15 files), DAOs (15 files, 46 interfaces),
               repositories (15 + relation/2 + vault/1 + history/1),
               prefs/Preferences.kt, Migrations.kt, Converters, Mappers.
ui/            Compose screens + 28 AndroidViewModels, by section.
               Notes and Ideas share one document editor engine
               (ui/notes, abstract DocumentTabViewModel) — never forked.
connect/       Bluetooth Classic transfer transport + feature builders.
work/          RolloverWorker, ReminderWorker, ReminderScheduler.
notifications/ One channel + builder.
```

The boundary is a convention, not a wall: 52 of 123 UI files import
`data.entity` types directly, 9 UI files call DAOs themselves, 5 touch
`app.database`. `data → ui` is clean (0 files).

## 3. Entry points and dependency injection

- **Manual DI / service locator.** `BlifeApplication` is the container:
  `by lazy` database, preferences, 13 repositories, plus a transient
  `themePreview` flow. No Hilt/Dagger/Koin (grep-verified). `onCreate`
  installs the crash-log handler, creates the notification channel, and
  schedules both periodic workers.
- **One activity**: `MainActivity : FragmentActivity` (biometric needs
  it), edge-to-edge, requests `POST_NOTIFICATIONS` on API 33+, hosts
  `BlifeThemeHost → BlifeApp` + pet overlay.
- **No services, no manifest receivers.** One dynamic receiver in
  `ui/theme/ThemeHost.kt`; one `FileProvider`.
- ViewModels are all `AndroidViewModel(application)` with no factories;
  they reach the container by casting `(application as BlifeApplication)`
  (30 UI files do this cast). Many VMs live inside their `*Screen.kt`.

## 4. Navigation and how sections communicate

- `ui/BlifeApp.kt` (434 lines) holds the only `NavHost`: **35 string
  routes** (`Routes` object), start `home`. Screens never see the
  NavController; every navigation is a callback passed down
  (`onOpenX = { navController.navigate(...) }`).
- The **5 bottom tabs are state, not routes**: `HomeTab { TASKS, IDEAS,
  SHEETS, NOTES, WORKS }` in `ui/home/HomeScreen.kt`, `rememberSaveable`
  index. Back behaviour: close sidebar → return to tab 0 → Stay/Exit
  dialog (a single accidental Back never closes the app).
- Sidebar (`ui/side/SideBar.kt`): General settings, Edit profile, People,
  More features (Blocks), Roadmap, Connect, Memorization, Ranking,
  Important, Debts. Blocks (`ui/blocks/BlocksScreen.kt`) is the overflow
  shelf: Habits, Sleep, Projects, Quick notes Inbox, Ideas+Goals,
  Expenses, Time, Achievements, Vault, plus Insights/Search/Settings.
  Naming traps: route `notes` is the Quick-notes **Inbox**, not the Notes
  tab; route `projects` is the Works screen with a back arrow;
  `Routes.TODAY` is registered but nothing navigates to it.
- **Cross-section opener**: `openRelated: (EntityRef) -> Unit` in
  `BlifeApp.kt` resolves kind + stable UUID → row → route. Unknown kinds
  and missing rows are a no-op, never a crash.
- **Relations**: one `relations` table, `EntityRef(kind, stableId)`
  (`core/Relations.kt`). Kinds: NOTE, IDEA, SHEET, SHEET_MODEL, SHEET_ROW,
  NOTE_PAGE, PERSON, PROJECT, TASK, ROADMAP, THEME. The picker offers
  only NOTE/IDEA/SHEET/PERSON/PROJECT (`EntityKind.linkable`); TASK and
  SHEET_MODEL are reserved/unused. Bidirectional, duplicate/self refused,
  missing target = explicitly unresolved badge. `RelatedItemsSection`
  (`ui/components/RelatedItems.kt`) is embedded in idea details, the
  document editor, person, project, sheet and sheet row. Tasks, goals and
  roadmaps have no Related Items section. Live-vs-snapshot
  `ReferenceValue` exists for sheet relation/person cells; nothing
  converts one into the other silently.
- **@Mentions**: token `[[ref:kind:stableId]]` in block text
  (`core/Mentions.kt`); mentionable = linkable + ROADMAP + THEME.
  `MentionResolver` interface → `data/relation/MentionRepository.kt`
  (search + live preview + unavailable state). Exports/search render the
  live `@Title`; tapping opens via `openRelated` (themes handled in-editor).
- **Shared ViewModel**: exactly one — abstract `DocumentTabViewModel`
  subclassed by Notes/Ideas tab VMs (pages/blocks/autosave/history
  shared, metadata separate). Everything else shares through the manual
  DI container, `Preferences` StateFlows, and Room `Flow`s.
- Direct references besides relations (no FKs, see §6): notes→project,
  project members→person, debts→person, time entries→task/project,
  tasks→project/rule, roadmap→people/own sheets, sheet person/relation
  cells. Conversions: quick note→task/idea/project (idempotent),
  idea→note copy/move, idea promote.
- **Intents**: no inbound deep links, no share target; manifest has only
  MAIN/LAUNCHER. Notification taps open plain `MainActivity` (Home, not
  the item). Outbound: dial/mail/view from Important and document links,
  attachment view/send via FileProvider, SAF pickers everywhere.

## 5. Sections (what exists)

Tasks/Today (quick-capture NL parser EN+Arabic, recurrence/cycles,
rollover, One Thing, Why-not-today), Ideas (shelf/board/Done archive,
one-line/to-do/full faces, Goals+milestones), Sheets (models, typed
cells ×22, computed columns/formulas, conditional rules, views,
history, BCSV/CSV), Notes (shared block editor: multi-page, slash
commands, mentions, tables with merge/colours, image crop, toggles,
dividers, Reading Mood, themes, MD/PDF export, version history),
Works/Projects (steps, members, related), People+Profile (tags, debts
totals, Hijri, pets), Roadmap (block map, edges AND/OR, per-line
mini-sheet/note, `.blr` export/import), Connect (Bluetooth transfer),
Memorization, Ranking, Important, Debts, Habits, Sleep, Expenses,
Time+Pomodoro, Achievements, Review, Insights (also hosts whole-app
backup UI), Vault, Settings hub, global Search, Quick-notes Inbox.
Per-section feature detail is in `FEATURES-BY-SECTION.md`.

## 6. Data flow and storage

- **Room**: `blife.db`, **version 38**, `exportSchema=true`, schemas
  committed `app/schemas/…/{1..38}.json`. Singleton double-checked
  locking; `.addMigrations(*BlifeMigrations.ALL)`; **no destructive
  fallback, no AutoMigration**.
- **48 entities / 48 tables, 46 DAOs, 0 views, 0 FTS, zero foreign
  keys**, 40 `@Index` declarations. Integrity is code-enforced
  (`core/DeleteCascade.kt`, `FileDeletionGuard`, explicit history
  deletion) — every delete path must remember its cascades.
  Table groups: daily planner 6, content 9, life+vault 7, sheets 5,
  side rooms 6, roadmap 7, document engine 3 (`notes`/`ideas` counted in
  content; `note_pages`, `note_blocks`, `document_groups`), relations 3,
  history 2.
- **Migrations**: 37 hand-written `Migration(n, n+1)` in
  `data/Migrations.kt` (905 lines). From 28→29 each exposes a testable
  SQL list; migration tests exist only for 28→29 … 37→38.
  **Schema identity hashes are placeholders for v29–v38** (zeros, then
  `step3-placeholder-…` strings); v1–28 have real hashes. Committed
  schemas past v28 are therefore not authoritative until a CI KSP
  regeneration commit lands; runtime hash comes from entities, so
  installed-app migration is unaffected. `tools/schema_audit.py` proves
  schema files match entities/migrations except the hashes.
- **Preferences**: one `SharedPreferences` file `blife_settings`,
  wrapped by `data/prefs/Preferences.kt` (2,325 lines, 3rd-largest
  file). No DataStore. **118 `KEY_*` constants, 67 StateFlows**, ~87
  setters; complex values are encoded strings via core codecs.
  `exportAll()/importAll()` whole-store (replace, type-coercing reads so
  JSON-number round-trips cannot crash-loop), scoped Notes-settings
  restore, two in-init legacy migrations, and a manual `refreshAll()`
  that must list every flow — a new flow not added there silently goes
  stale after restore.
- **Files**: user files are relative paths under `filesDir/images/` and
  `filesDir/attachments/`, referenced from stored text.
  `core/FileReferences.kt` extracts/checks references,
  `core/StoredFiles.kt` caps copies at 32 MB, `FileDeletionGuard`
  checks history/settings/undo before deleting. `cacheDir` is transient
  export/share. Crash log lives in `filesDir`, in no backup set.
- **Whole-app backup v2** (JSON): format in `core/BackupFormat.kt`,
  I/O in `data/repository/BackupRepository.kt`. Tables discovered from
  `sqlite_master` (new tables auto-included), typed cells, all
  preferences, base64 assets from `images/`+`attachments/` only.
  Restore = validated preview → single-transaction replace with original
  IDs; unknown tables skipped-and-reported; missing referenced files
  warn. Caps 128 MB text / 1M rows / 4,096 assets / 32 MB each.
  v1 backups still read as legacy append-import. Numbers travel as JSON
  doubles (exact ≤ 2⁵³).
- **BCSV v3** sheet interchange (`core/SheetExchange.kt`, doc
  `docs/notes-ideas-sheets/BCSV.md`): typed cells/formulas/views/rules,
  stable IDs, embedded assets with SHA-256, references with snapshot
  labels, unknown fields preserved verbatim. Plain CSV is
  display-values-only with loss warnings.
- **Version history**: content-addressable blobs (`core/History.kt`
  SHA-256 + deflate, complete manifests), `data/history/HistoryRepository.kt`
  capture/restore-with-safety-version/retention caps; ownerKind
  note/idea/sheet keyed by stable UUID. History rows travel in backup;
  referenced image files are labelled missing on restore, not stored.
- **Android Auto Backup** includes exactly `blife.db`,
  `blife_settings.xml`, `images/`, `attachments/` (cloud + device
  transfer). FileProvider exposes the two folders read-only.
- **Vault**: `vault_entries` — title/username/url/category plaintext
  (list/search), password+notes AES-256-GCM per-field IV, AAD = entry
  id, key in Android KeyStore (`core/vault/`, `data/vault/`).
  Passphrase export `BLIFEVAULT1` via PBKDF2-HMAC-SHA256 210k.
  Coupling: backup/Auto-Backup carry ciphertext but **not** the
  Keystore key, so vault rows restored on another device need the
  passphrase path; there is **no vault import UI** yet. The Keystore
  key is not auth-bound, so the biometric gate is UI-level.

## 7. Settings system as-is

Summary only; full design in `SETTINGS-SYSTEM.md`.

- **No explicit four-level model in code.** Levels exist implicitly and
  the page screen mixes them (plus a fifth, document):
  app-wide hub (`ui/settings/SettingsScreen.kt`, 8 routes, immediate
  writes, no Search/Filter/session); section settings
  (`ui/notes/SectionSettingsScreen.kt`, Notes/Ideas, Search+Filter,
  Done/Cancel session); page settings (`ui/notes/NotesSettingsScreen.kt`,
  11 categories tagged PAGE/DOCUMENT/SECTION, so section/document
  settings are also editable from inside a page); feature/object
  settings scattered (To-do, Sheets, Roadmap appearance, idea details,
  legacy TabStyleSheet).
- Notes/Ideas "separate stores" = duplicated keys/flows in the one
  prefs file: `DocumentSection { NOTES, IDEAS }` + 42 `*For(section)`
  dispatchers; Notes keys legacy-unprefixed, Ideas keys `ideas_*`;
  one-time split migration copies 32 formerly-shared keys. Titles are
  exactly "Notes settings" / "Ideas settings" from strings. Deliberate
  globals: saved themes+categories, recent/saved colours, palettes,
  Smart Colors switches, table styles, To-do defaults+per-list configs,
  history policy, app Look, sheet themes.
- Page overrides are Room: `note_pages` has 11 nullable override columns
  (null = inherit), mirrored by `PageOverrides`/`PageField`; resolution
  page → document legacy → section default.
- Three-scope popup (`SettingsScopeDialog`, centred, Apply/Cancel,
  nothing written before Apply) is used only from page settings
  (11 appearance fields + theme apply). Scope labels exist but are
  inconsistent: page categories still say "Notes-wide settings" inside
  Ideas pages; "To-do only" string is defined but unused.
- Search+Filter exist on exactly two surfaces (section settings
  row-level; page-settings overview category-level). Filter ≠ Search:
  `SettingsFilter { ALL, CHANGED, COLORS, BEHAVIOUR }` vs text match.
- **No settings registry.** A setting today = pref key + flow + setter +
  hand-written row + strings + manual additions to `refreshAll()`,
  `NOTES_SETTINGS_KEYS` (71 keys, settings-only backup), the session
  snapshot bundle (29 fields page / 16 section), search/filter
  visibility lists, and the `*For` dispatchers. Wiring is giant
  parameter bundles (`NotesSettingsExtras` ~45 callbacks).
- Sessions are **write-through + snapshot-restore**, not transactions:
  changes apply immediately (live preview), Cancel rewrites opening
  values, Back-while-dirty asks. Theme/palette/import/export/cache
  actions are not undone by Cancel (own confirmations).
- Four separate theme systems: shared colour picker
  (`ui/components/ColorPicker.kt` 1,282 lines; Swatches/Spectrum/
  Recent/Saved + Palettes/Harmony when Smart Colors on; eyedropper
  samples only colours already in use — no screen-pixel sampling),
  Notes/Ideas saved themes with user categories (global store),
  app Look + theme schedule, sheet themes. Colour math in
  `core/ColorSystem.kt` + `Contrast.kt` + `SmartColors.kt`.
- To-do settings live in Ideas section settings **and** as a dialog from
  the To-do interface — both edit the global defaults; per-list config
  is written by an explicit "apply defaults to this list". Never in
  page settings, never in Notes. Done archive entries: Ideas section
  settings, Ideas tab, legacy TabStyleSheet, idea editor — one archive.

## 8. Shared components and services

- `ui/components/` 18 files / 3,865 lines: `SettingsUi.kt` (12
  composables, used by 19 files), `ColorPicker.kt`, `Common.kt`
  (top bar, empty state, task row), `RelatedItems.kt`, `InkPalette.kt`,
  `PersonCard/PersonPicker`, `Images.kt`, `NoteTopBar`, `MarkerToolbar`,
  `TextHistory`, `TagRow`, `AvatarStack`, emoji, `SelectionBar`,
  `ContactEditor`, `Hijri`. Dead code: `ui/settings/AppearanceSection.kt`
  (268 lines, no caller), `SettingsChoiceRow` (no callers),
  `ui/home/ProfileDialog.kt` (unused).
- Core "engines" that already exist as pure logic: recurrence, rollover,
  quick-capture parsing, document blocks/markdown typing/rich text,
  slash-command registry, mentions, toggles, tables+merge, conditional
  rules, sheet compute/formulas/views/exchange/import, relations,
  history, backup/transfer formats, colour system/smart colours/
  contrast, theme schedule, back navigation, delete cascade.
  See `ENGINES.md` for the mapping to proposed engines.
- Workers: `RolloverWorker` (daily periodic + on Today open;
  materialise recurring, roll unfinished, mark habit/cycle missed,
  deferral counting; idempotent) and `ReminderWorker` (one-shot per
  task/idea + 15-minute sweep; single channel; no snooze/actions/exact
  alarms). Workers cast `applicationContext as BlifeApplication`.
- Search: global SQL `LIKE` over tasks/notes/quick notes/ideas/
  projects/achievements only (+ mention-title pass), ≥2 chars, 250 ms
  debounce, optional Arabic folding. Only TASK hits navigate; other
  hits are clickable no-ops. Local searches exist in Notes, Ideas,
  Sheets (deep + in-sheet), Vault, pickers, settings. No local search
  in Tasks, Works, People, Roadmap, Debts, Important, Memorization,
  Ranking, Review, Insights, Connect, Profile, app Settings.
- Transfer: Bluetooth Classic RFCOMM, 6-digit code, both sides approve,
  CRC32, conflict policies in `core/TransferEngine.kt`. Catalog
  overpromises: child selections mostly ignored, vault selectable but
  never sent, payloads are lossy subsets (notes/ideas = legacy body
  only). Per-module SAF files: BCSV/CSV, `.blr`, Markdown/PDF, themes/
  settings/looks/palettes JSON, vault passphrase export.

## 9. Dependencies and build

- Gradle wrapper 8.9; AGP 8.7.3, Kotlin 2.0.21 (+compose plugin),
  KSP 2.0.21-1.0.28. compile/target SDK 35, minSdk 26, JVM 17,
  Compose on, lint `abortOnError=true`, unit-test heap 320m.
- Linked: core-ktx 1.13.1, lifecycle 2.8.7, activity-compose 1.9.3,
  Compose BOM 2024.10.01 (ui, ui-graphics, material3 — **core icons
  only**), navigation-compose 2.8.4, Room 2.6.1, WorkManager 2.9.1,
  biometric 1.1.0, fragment-ktx 1.8.5; tests JUnit 4.13.2,
  coroutines-test 1.8.1. **No networking, DI, serialization,
  image-loading, or DataStore libraries** — JSON is hand-rolled
  (`core/MiniJson.kt`), images manual `BitmapFactory`.
- Catalog declares `material-icons-extended`, `ui-tooling`,
  `ui-tooling-preview` — **none are linked**. An extended-icon import
  fails CI (it did, in 0.51.0); icons must be core or locally drawn.
- Manifest permissions (7): POST_NOTIFICATIONS, BLUETOOTH_SCAN
  (neverForLocation), BLUETOOTH_CONNECT, BLUETOOTH_ADVERTISE,
  BLUETOOTH+BLUETOOTH_ADMIN (maxSdk 30), USE_BIOMETRIC. **No INTERNET**
  — offline/Bluetooth-only by construction.
- Split versioning: debug 0.55.2/vc64 (`.debug` suffix, own keystore),
  release 0.1/vc1, **`isMinifyEnabled=false`**. `gradle.properties`:
  1200m heap, parallel off, in-process Kotlin compiler.

## 10. Known debt and couplings (evidence, not opinion)

1. UI-heavy and editor-dominated; giant screen files mix composition,
   state, file I/O and storage accounting. `DocumentTabViewModel` is
   the main cross-feature coupling point.
2. `core` is flat (114 files, one package) with two core→data leaks.
3. Repositories are a convention, not a boundary (UI→entity/DAO calls).
4. God stores: `Preferences.kt`, `BlifeDatabase` (48 entities),
   `Migrations.kt`. Manual `refreshAll()`/key lists are forgettable.
5. No foreign keys: integrity depends on every delete path.
6. Verification gap: placeholder schema hashes v29–v38, no migration
   tests before 28→29, no instrumented/UI tests; Room upgrade
   validation is exercised only on the owner's phone.
7. ~1,570 inline fully-qualified names across 76 files — rename hazard.
8. Backup asymmetry: vault ciphertext without its key; history
   manifests without referenced image files (labelled, not restored).
9. Half-wired surfaces: global search navigation, transfer catalog
   selections, reminder gaps (past-due task reminder never delivered;
   restore re-arms idea but not task reminders; tap opens Home),
   relations kinds reserved/unused, vault export without import.
10. Stale comments/docs (`app/build.gradle.kts` version comment,
    BlocksScreen vault comment, `docs/ARCHITECTURE.md` at 0.47.0,
    `ROADMAP.md` at 0.47.0) and dead code listed in §8.
11. Single module: no compile-time feature boundaries; `core` and
    `ui/components` act as shared grab-bags.
