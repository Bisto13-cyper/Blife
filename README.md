# Blife

A personal life OS for Android — tasks, habits, notes, ideas, sheets, works, people and roadmaps in one quiet app.

Blife brings the pieces of a productive life into one local-first Android
app: what today holds, what you are writing, what you are tracking, who it
involves, and how far along it is. Every module works on its own; modules
can optionally link to each other (an idea to a person, a sheet row to a
project) without depending on each other. Core features work fully
offline — the app declares **no INTERNET permission**. The only egress is
what you explicitly export/share, Android Auto Backup if you enable it,
and device-to-device Bluetooth transfer in Connect.

**Current build:** debug `0.50.0` (versionCode 54, package
`com.blife_os.bisto.debug`) · release line `0.1` (versionCode 1, package
`com.blife_os.bisto`) · Room schema **v35** (48 tables, migrations 1→35,
no destructive fallback) · minSdk 26, targetSdk 35 · Kotlin, Jetpack
Compose, Room, Material 3, WorkManager · English/Arabic (RTL) strings.

> Installing the 0.50.0 debug build over an older one migrates the
> database (v34→35 from 0.48.1, v28→35 from the last pushed build before
> that). Export a
> backup first (Settings → Backup), then follow
> [`docs/notes-ideas-sheets/PHONE-TEST.md`](docs/notes-ideas-sheets/PHONE-TEST.md).

## What is in Blife

- **Today, tasks, habits** — today's tasks, habits and rollovers in one
  screen, with a Tomorrow section, featured tasks and appointments;
  recurrence (daily/weekly/cycle with per-step lists), auto-rollover with
  a per-kind policy, "why not today?", streaks/adherence, reminders with
  a periodic safety sweep, daily/weekly review.
- **Notes** — a block/page document editor: Markdown-as-you-type,
  headings, lists, checklists, toggles, quotes, tables, links, ink
  colours, images and file attachments copied into app storage, paper and
  lettering styles, multi-page documents with swipe navigation, nested
  groups/subgroups, tags, multi-select, per-page settings over global
  defaults, Markdown/PDF import/export, and bounded version history
  (pin, compare, restore) stored compressed and deduplicated on-device.
- **Ideas** — three faces, one row each: a one-line idea is a compact
  capture entry (quick multiple entries, no document page), a to-do idea
  is a dedicated task list (add, tick in place, clear completed), and a
  full idea uses the same document engine as Notes. Details (status,
  priority, tags, reminder, related, convert, promote) are edited only
  inside the idea; shelves, search, home and related items only view and
  open. Groups, list/grid/board views, search/filters, copy/move to
  Notes, inbox conversion.
- **Sheets** — typed tables (text, number, boolean, checkbox, date/time,
  select/multi-select, status, progress, rating, URL/email/phone, image,
  person/relation reference, formula, created/modified), global Models
  vs each sheet's own local configuration (edits never leak between
  sheets), saved grid/board/gallery/timeline views over the same rows,
  user conditional-formatting rules, multi-key sorting/filtering,
  `{Column}` formulas with visible errors, exam-score restriction,
  special rows, native versioned **`.bcsv`** import/export (see
  [`docs/notes-ideas-sheets/BCSV.md`](docs/notes-ideas-sheets/BCSV.md))
  and hardened plain CSV for other spreadsheet tools.
- **Identity and relations** — notes, ideas, sheets, models, people,
  projects, pages and rows carry stable UUIDs that survive renaming,
  backup, transfer and import. One shared relations table powers Related
  Items on Person/Idea/Project/Note/Sheet (and sheet rows by long-press
  on the row handle); linked items tap through to open. Sheet references
  are explicitly **Live** (follows the source) or **Snapshot** (frozen
  copy), never silently converted; missing targets show as unresolved.
- **Works and people** — projects with covers, steps, workers and their
  tasks; a people book with multiple phones/emails/links, photos and
  tags, shared by Works, Sheets and relations.
- **Roadmap** — visual maps of blocks, sheets, notes, pictures and
  checkpoints joined by arrows, with fill-as-you-work progress, medals,
  and separate editing/working modes.
- **More rooms** — memorization cards, ranking with pros/cons, debts in
  both directions, important cards, goals/milestones, sleep, expenses
  with budget pots, time tracking that survives an app kill,
  achievements, pomodoro focus, insights heatmap, and an encrypted
  password vault (AES-GCM under an Android Keystore key, biometric
  unlock, auto-lock, encrypted export).
- **Connect** — send/receive notes, ideas, persons and roadmaps to
  another Blife phone over Bluetooth, with explicit conflict choices and
  no silent merges. No network permission is involved.
- **Backup** — whole-app Backup v2 (every table, preferences,
  image/attachment files, relations, version history) with validated
  preview before a transactional restore; v1 backups still import.

Deliberately not here: online sync/accounts/collaboration, a code editor
in Notes, Sheets version history and sheet file-attachment cells (both
deferred until the document history / typed cells are device-proven),
home-screen widgets, subscriptions/shopping. See the acceptance matrix
in [`docs/notes-ideas-sheets/PLAN.md`](docs/notes-ideas-sheets/PLAN.md).

## Build it

Requirements: JDK 17, Android SDK with platform 35 and build-tools 35.

```bash
./gradlew assembleDebug          # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # unit tests for the logic
./gradlew lintDebug              # Android lint
```

Or open the folder in Android Studio (Ladybug or newer), let it sync, and
press Run. `local.properties` is not committed; Android Studio writes it
with your SDK path, and CI uses the SDK the runner already has.

## Versions, signing and workflows

Two version tracks, two packages, so debug and release install side by
side: **debug** `com.blife_os.bisto.debug` (currently 0.50.0/54) and
**release** `com.blife_os.bisto` (0.1/1). Both numbers live in
`app/build.gradle.kts` and are applied per variant. No keystore is
committed (`*.jks`, `*.keystore`, `keystore/` are git-ignored).

| Workflow | When | What it does |
|---|---|---|
| `.github/workflows/build.yml` ("Build debug APK") | every push, pull request, manual | JDK 17, `assembleDebug`, uploads `blife-debug-<short sha>` (30 days). Signs with the `DEBUG_KEYSTORE_BASE64` secret when present, otherwise Gradle's debug key with a warning. |
| `.github/workflows/check.yml` ("Tests and lint") | every push, pull request, manual | `testDebugUnitTest` and `lintDebug` as two jobs; both reports uploaded even when a job fails. No secrets. |
| `.github/workflows/release.yml` ("Release APK") | tag `v*` or manual | Signed `assembleRelease`, publishes a GitHub Release. All four release secrets are mandatory — the job stops before building if any is missing; it never builds unsigned and never replaces a published release. |

Signing secrets (Settings → Secrets and variables → Actions):

| Secret | What it is |
|---|---|
| `DEBUG_KEYSTORE_BASE64` | `base64 -w 0` of the debug keystore (optional; without it CI uses Gradle's debug key) |
| `RELEASE_KEYSTORE_BASE64` | `base64 -w 0` of the release keystore (required for release) |
| `RELEASE_KEYSTORE_PASSWORD` | the release keystore password |
| `RELEASE_KEY_ALIAS` | the key alias inside the release keystore |
| `RELEASE_KEY_PASSWORD` | the release key password |

Locally, debug signing reads `DEBUG_STORE_FILE` (or
`keystore/debug.keystore` when present) with `DEBUG_KEY_ALIAS` /
`DEBUG_KEYSTORE_PASSWORD` / `DEBUG_KEY_PASSWORD` overrides (defaults
`androiddebugkey` / `android`). Release signing is wired only when all
four values are supplied, via `RELEASE_STORE_FILE` /
`RELEASE_KEYSTORE_PASSWORD` / `RELEASE_KEY_ALIAS` / `RELEASE_KEY_PASSWORD`,
Gradle properties `blife.storeFile` / `blife.storePassword` /
`blife.keyAlias` / `blife.keyPassword`, or the legacy `BLIFE_STORE_FILE` /
`BLIFE_STORE_PASSWORD` / `BLIFE_KEY_ALIAS` / `BLIFE_KEY_PASSWORD` names.
To cut a release: bump the release version, then `git tag v0.1 && git
push origin v0.1` (or run the workflow manually).

## Where things live

```
app/src/main/java/com/blife_os/bisto/
  core/            pure Kotlin decisions: recurrence, rollover, sheets
                   (codec/types/views/rules/formulas), relations,
                   history, backup/transfer formats. No Android imports.
  data/            Room entities, DAOs, database + migrations,
                   repositories, relation/ and history/ stores.
  ui/              Compose screens by module (today, notes, ideas,
                   sheets, people, projects, roadmap, vault, ...).
  connect/         Bluetooth device-to-device transfer.
  work/            WorkManager jobs: daily maintenance, reminders.
  notifications/   channel and notification builder.
app/src/test/      JVM unit tests (core + migration SQL tests).
app/schemas/       exported Room schema for every version, 1-34.
docs/ARCHITECTURE.md            layers and the rules a change must keep.
docs/notes-ideas-sheets/        audit, plan + acceptance matrix,
                                BCSV format, history design, phone test.
ROADMAP.md                      what exists, what is next, what is not.
```

Read `docs/ARCHITECTURE.md` before changing the schema. Every schema
change commits its exported `app/schemas/<version>.json` and a migration
in `data/Migrations.kt`; destructive fallback is not enabled.

## Troubleshooting

**The Actions run fails at "Check out" with `couldn't find remote ref <sha>:refs/remotes/origin/main`.**

Look at the commit id in that message. If it is 64 characters long, the repository uses the SHA-256
object format (GitHub creates these when the repo is made with `git init --object-format=sha256`).
`actions/checkout` before v6.0.3 initialises a plain SHA-1 repository and then tries to fetch a
SHA-256 commit, which git refuses. The fix is already in the workflows here: `actions/checkout@v7`
with `fetch-depth: 0`, plus `GIT_DEFAULT_HASH: sha256` in the job environment. GitHub also does not
serve fetch-by-commit-SHA for SHA-256 repositories, which is why the full fetch by branch ref is
required rather than a shallow checkout.

If you copied these workflows into an older project, make the same three changes: bump the checkout
action to v7, set `fetch-depth: 0`, and set `GIT_DEFAULT_HASH: sha256` on the job.

**The run is red but the log has no error.** Open the failing job, not the summary. `check.yml` runs
two independent jobs (tests, lint) and a red run usually means one of them; the reports are uploaded
as artifacts even when a job fails.


## Changelog

Build-by-build history, newest first. Sections describe the build they
name; the summary above is the current truth.

### What is in this build (0.50.0: Round 15 — editor stability, tables, idea faces, unified settings, Sheets toolbar)

Round 15 in three parts. Editor: markdown-as-you-type, cursor and link
stability fixes; real tables (insert, edit cells, add/remove rows and
columns); page drag-reorder in the overview and multi-select. Ideas:
details are now editable only inside the idea — cards show status
read-only, the external details sheet, status tap and bulk tagging are
gone from the shelf/board/search, while opening from anywhere still
works. One-line ideas open as a compact capture entry (small field,
type immediately, Add saves and clears for quick multiple entries, no
title/document controls) instead of promoting into a page; to-do ideas
(kind `TODO`, stored in the existing kind column — no schema change;
older checklist-only lists are recognised and open the same way) open
as a dedicated task list: add tasks, tick a checkbox to complete
immediately, edit/delete rows, clear completed, progress count. Tasks
stay checklist lines on the idea's page, so backup/export/convert and
promotion to a full idea keep the same data. Settings: one shared
design system (`ui/components/SettingsUi.kt` — titled sections, card
groups, dividers, switch/nav/action/labelled rows) applied across app
settings, Notes/Ideas settings, tab style, Sheets settings (hub and
in-sheet dialog), idea details, Looks and Roadmap appearance, with
global/default/per-page scopes unchanged. Sheets toolbar root cause:
the editor bar carried four icon buttons plus two wide text buttons
(Related, Settings), wider than the phone, so the title was crushed
and the last controls overflowed under/off the bar; the selection bar
had five wrapping text buttons; and Sheets settings/model editor were
surfaces inside the tab area, under Home's profile strip. Now the
editor bar is one icon row beside Exit (undo, redo, search, settings
gear, overflow for add-column/related, title ellipsised), the
selection bar is compact icons with settings beside Exit, and Sheets
settings/model editor open as full-screen windows inset below the
status bar. No schema change (v35); English/Arabic strings at parity.

### What is in this build (0.49.1: editor compile fix)

0.49.0 did not compile in CI: the tap-to-write focus retry treated
`FocusRequester.requestFocus()` as returning a Boolean, but it returns
Unit, so the assignment was a type mismatch. The retry now treats
"did not throw" as focused, which is what the loop always meant.

### What is in this build (0.49.0: Notes/Ideas editor specification)

The seven-step Notes & Ideas UI specification, built step by step on the
shared editor (so Notes and Ideas behave identically): the top bar sits
below the status bar with back, title, a bordered `current / total` page
selector and a settings gear, while the bottom toolbar is editing-only;
tap-to-write places the caret (or a new block) where you tap — beginning,
between blocks, or end — without stealing taps from text, images, tables
or selection; the page selector lists every page by number and title with
Go to Page, add, rename, duplicate, move and delete (page titles are
schema v35, additive); page changes slide directionally (instant when
animations are off, in the system or in settings); the bottom toolbar
gained heading/alignment/text-colour panels showing the state in effect,
colour that touches only the selected words (or waits at the caret), and
image insert at the caret; and the gear now opens a full-screen
categorized settings page — General, Page Appearance, Typography,
Layout/Interaction, Toolbar, Default Page Settings, Import/Export,
Storage/Media — with Notes-wide, default-page and per-page (Page
Settings, inherited vs overridden, resettable) scopes kept separate and
labelled, returning to the exact page/caret/scroll. Document actions
(pin, related, history, export, delete) live in a separate overflow menu.
Regression tests cover insertion mapping, go-to-page validation,
duplicate/delete/reorder, settings-scope resolution, delimiter wrap and
colour scope. Device testing is the owner's checklist in
`docs/notes-ideas-sheets/PHONE-TEST.md`.

### What is in this build (0.48.1: full-page swipe repeats)

The full-page swipe only turned once: its gesture block captured
the first page's next/previous callbacks, so a second swipe in a
row re-ran the first turn and stayed put (and a little scrolling
mid-drag restarted the gesture and dropped the swipe). Callbacks
and scroll edges are now read through `rememberUpdatedState`, and
the turn decision lives in `core/PageSwipe` with unit tests.

### What is in this build (0.48.0: phone-test fixes)

Owner's first phone round on 0.47.1: sheets crashed/froze on open
(legacy footer-formula cycles recursed forever; a formula column
recomputed factorially), fixed with memoised evaluation, cycle
detection reading #REF/#VALUE, and defensive guards. Notes/Ideas
reworked Samsung-style: tap anywhere on the page to write there,
markdown by typing (# ## ### - * \u2022 \u00b0 1. - [ ] > --- convert as
typed, Enter continues, Backspace reverts), full-page swipe
left/right or up/down (direction in page settings), slim top bar
with one settings button, tools in the bottom bar. Lists: + chooses
note/idea or group; new idea chooses full / one line / to-do list
(one-line field removed from the list); search is a small icon that
expands; filter icon beside it opens the filter groups.

### What is in this build (0.47.1: CI unit-test fix)

- The oversize-import tests allocated cap-sized strings (128M/64M chars),
  which OOM the 320 MB CI test heap; the cap gate is now a length
  predicate, boundary-tested without the giant allocation. No behaviour
  change.

### What is in this build (0.47.0: integration and release hardening)

Phase 9 of the Notes/Ideas/Sheets upgrade, and the last one: no new
module, the existing ones proven together and the defects the audit
found fixed.

- **Related Items tap-to-open** from Person, Idea, Project, Note, Sheet
  and the Ideas shelf, resolving stable ids to routes; **row-level
  Related** by long-pressing a sheet row's handle. Row/page/model links
  now resolve live from the other side instead of showing unresolved.
- **Link safety**: idea-to-note MOVE re-points its relations to the note;
  truncating a document's pages cleans their relation rows; sheet
  undo/redo restores a deleted row's links and removes an added row's.
- **Images render again**: app-relative `images/...` paths (image cells,
  note/idea covers, related avatars) resolve in the shared image
  component, decoded bounds-first, sampled and byte-cached; cover
  thumbnails sample content URIs too.
- **Main thread**: sheet export builds its payload and writes off the
  main thread (cached for the warning dialog), sheet import reads/parses/
  commits off the main thread, and the grid decodes rows once per change
  instead of once per visible row per recomposition.
- **Accessibility**: editor toolbar glyphs, sheet undo/redo/search, row
  handle/delete and insert-block gaps have TalkBack labels (English and
  Arabic); related rows are 48 dp and picker rows expose checkbox state.
- **Dead code removed** (unused history/sheets helpers, duplicate
  import) and a missing `launch` import in Settings fixed.
- **Docs**: this README restructured, `ROADMAP.md` and
  `docs/ARCHITECTURE.md` brought to current truth, acceptance matrix and
  an ordered phone-test checklist in `docs/notes-ideas-sheets/`.

Schema: version 34, unchanged. Verified locally: core suite and
migration tests green in this VM (counts in PLAN.md), aapt2 resources,
English/Arabic string parity, full main-source typecheck with stubs
(only the known stub MenuHost errors remain); not yet device-tested and
Gradle/CI not run in this VM — the owner's phone pass is next.

### What is in this build (0.46.0: bounded local version history)

Phase 8 of the Notes/Ideas/Sheets upgrade (see `docs/notes-ideas-sheets/PLAN.md`,
design + benchmark in `docs/notes-ideas-sheets/HISTORY.md`). Notes and ideas
now keep saved versions of themselves, entirely on the phone.

- **How it stores**: each block's content is hashed (SHA-256) and stored
  once, compressed; a version is a complete manifest of block hashes, so a
  small edit stores only the blocks that changed and every version restores
  on its own. Identical consecutive states are not stored twice.
- **When it saves**: when you leave the page, every 10 minutes while writing
  (configurable, or off), and whenever you tap **Save version** in the
  editor menu, with an optional label. History is on by default.
- **Using it**: editor menu → **Version history** lists versions with pin,
  compare-with-current (added/removed/changed blocks, line diff), restore
  and delete. Restore saves what you have now as a version first, so it can
  itself be undone; missing image/attachment files are reported, not hidden.
- **Bounds**: Settings → Version history controls enable/disable, interval,
  versions kept per page (default 30), storage limit (default 25 MB) and
  retention age (default 90 days), shows storage usage with near-limit and
  pinned-over-limit warnings, and cleans up only after explaining what will
  go. Pinned versions, each page's newest version and current pages are
  never cleanup targets.
- **Identity**: history is keyed by the document's stable id — renaming
  keeps it, idea→note move carries it over, deleting a document deletes its
  versions too (the delete dialog says how many first).
- **Backup**: versions travel inside Backup v2; restoring a pre-history
  backup clears local history with a warning instead of leaving it pointing
  at replaced documents. Sheets history is deliberately later, after this
  is proven on a device. Rust was benchmarked against and not adopted
  (numbers in HISTORY.md).

Schema: version 34 (additive migration: `history_blobs` + `history_versions`
tables and indexes; exported `34.json` carries a placeholder identity hash
regenerated by Room KSP in CI, as in earlier phases).
Verified locally: 819 tests run in this VM (828 total, 9 Android-dependent
excluded here; +14 new history/migration/backup tests), data-layer kotlinc
compile with Room stubs, aapt2 resources compile, English/Arabic string
parity (1415/1415); not yet device-tested, Gradle/CI not run in this VM.

### What is in this build (0.45.0: stable identity, relations, live vs snapshot)

Phase 7 of the Notes/Ideas/Sheets upgrade (see `docs/notes-ideas-sheets/PLAN.md`).
Everything linkable now has an identity that survives renaming, export, import,
backup and transfer, and modules connect through one shared relations table —
optionally, never as a hard dependency.

- **Stable ids**: notes, ideas, sheets, sheet models, people, projects, note
  pages and sheet rows each carry a UUID beside their internal Long id,
  backfilled for existing rows and unique-indexed. New entities mint one at
  creation; duplicating mints a fresh one; importing preserves an unknown id,
  and a known id goes through the explicit conflict choice (merge/replace the
  holder, skip, or keep both under a minted id) — never two rows under one id.
- **Relations + Related Items**: one `relations` table (source/target kind +
  stable id, type, unique link, indexed both directions; `task`/`roadmap`
  kinds reserved, no placeholder modules). Person, Idea, Project, Note and
  Sheet screens show linked items from either direction, with a searchable
  picker to add/remove links. A target that is missing or not yet imported
  shows as unresolved, never a crash. Deleting an entity deletes its relation
  rows in the same transaction.
- **Live Reference vs Snapshot**: two explicit modes in storage and UI, never
  silently converted. A live reference displays the source's current name/image
  and follows renames; a missing source shows its last-known label badged
  unresolved. A snapshot stores the copied label/image with its timestamp,
  badged as a snapshot, and never changes — including after the source is
  deleted. Person and relation cells in Sheets offer both, with a real picker
  (kind + search) instead of typed ids; legacy person cells keep resolving.
- **Formats carry identity**: BCSV exports real sheet/model/row stable ids and
  references with target stable id, kind, mode and snapshot data; import
  resolves by stable id and merge matches rows by stable id for real. Backup
  v2 round-trips relations and stable ids, and restoring a pre-identity backup
  mints fresh ids instead of failing (and clears links it cannot know about).
  Transfer packages (notes v2, ideas v3, persons v2) carry stable ids plus the
  relations touching the category; older packages still import.

Schema: version 33 (additive migration: eight `stableId` columns backfilled
per row, unique indexes after the backfill, `relations` table; exported
`33.json` carries a placeholder identity hash regenerated by Room KSP in CI,
as in earlier phases).
Verified locally: 769 core tests run in this VM (786 including the 17
Android-dependent tests excluded here; baseline 751, +18 new), 19 migration
tests, aapt2 resources compile, English/Arabic string parity (1366/1366),
full main-source kotlinc typecheck with AndroidX stubs (2 stub MenuHost
errors unrelated to this phase); not yet device-tested, Gradle/CI not run in
this VM.

### What is in this build (0.44.0: native BCSV v3 and honest CSV)

Phase 6 of the Notes/Ideas/Sheets upgrade (see `docs/notes-ideas-sheets/PLAN.md`,
format in `docs/notes-ideas-sheets/BCSV.md`). BCSV is now the complete native
sheet file, and CSV is hardened as the plain interoperability format — the
export screen says which is which and lists anything the chosen format cannot
preserve before writing.

- **BCSV v3**: magic line + versioned JSON, v1/v2 files still read, future
  versions refused by number. It carries columns by stable UUID with types and
  formulas, bands, conditional rules, special rows by column id, views with
  sort/filter configuration, rows keyed by column id with timestamps, tint,
  cover, group path, theme and model configuration, plus the identity fields
  Phase 7 will fill (sheet/row stable ids, reference target stable ids).
- **Embedded images**: image-cell and cover files travel inside the BCSV as
  base64 with SHA-256 and size caps, verified on import and remapped to
  content-addressed names so an import can never overwrite an existing file.
- **References**: person/relation cells carry an explicit reference with its
  snapshot label. Person references resolve against local people; unresolved
  ones stay visibly unresolved with their label, counted in the preview —
  never silently repointed.
- **Safe import**: validate first (caps, traversal, bad base64/hash, duplicate
  identities, dangling references all refused by name), then a preview, then
  an explicit choice — create new, merge into a sheet (only when column
  identity matches; rows match by stable id where present, otherwise append),
  or replace only after confirmation. The database change is one transaction;
  a failed import leaves no orphan image files. Unknown fields from a newer
  Blife are preserved verbatim and reported.
- **CSV hardening**: delimiter sniffing (comma/semicolon/tab), computed values
  exported, formula-injection escaping, RFC 4180 quoting, Arabic-Indic digits,
  and honest type inference (number/date/boolean only when every value fits,
  leading-zero identifiers stay text) reported in the import preview.

Schema: version 32, unchanged (format only).
Verified locally: 751 core tests run in this VM (768 including the 17
Android-dependent tests excluded here; baseline 755, +13 new), aapt2
resources compile, English/Arabic string parity (1351/1351), full main-source
kotlinc typecheck with AndroidX stubs (2 stub MenuHost errors unrelated to
this phase); not yet device-tested, Gradle/CI not run in this VM.

### What is in this build (0.43.0: sheet data types, views and conditional rules)

Phase 5 of the Notes/Ideas/Sheets upgrade (see `docs/notes-ideas-sheets/PLAN.md`).
Sheets now have real typed cells, saved views over the same rows, user-defined
conditional formatting, and one formula scheme that means the same thing in the
checker, the editor help and the evaluator.

- **Codec v2, stable columns**: every column carries a UUID; columns, bands,
  cells and special rows are written as `{"v":2,...}` envelopes. Plain strings
  stay valid text cells, legacy files decode as before and are rewritten once,
  and unknown column/cell types round-trip verbatim in their slot — nothing
  shifts, nothing is silently dropped.
- **Data types**: text, number (Arabic-Indic digits, thousands vs decimal
  separators, letters refused), boolean, checkbox, date, time, date-time,
  select (enforced, with a picker), multi-select, status, progress, rating,
  URL, email, phone, image (copied into app storage, never a content URI),
  person reference (id + snapshot label), relation reference (prepared;
  shared relations land in Phase 7), formula, created time and last modified.
  File/attachment cells are deferred — the envelope reserves the type and the
  UI does not offer a broken picker. Invalid values are refused visibly.
- **Views over the same records**: saved grid, board (group by select/status;
  drag a card sideways to change its group cell), gallery cards and timeline
  (date fields) in `sheet_views`, with multi-key sorting (ascending/descending,
  priority order, stable, empties last), column filters, group-by and visible
  columns. Views only present rows; they never copy or corrupt them.
- **Conditional rules**: user rules for cell/column/row/range with operators
  (equals, comparisons, contains, overdue, empty, matches another column),
  text/fill colours (custom hex honoured), bold, priority precedence and
  enable/edit/delete. Percentage bands and word rules migrate to preset rules,
  so existing sheets look the same and stay editable in one place.
- **One formula scheme**: `{Column Name}` in the editor, stored by column id so
  renames cannot break it; real SUM/AVG/AVERAGE/COUNT/MIN/MAX aggregation,
  per-row references, IF, comparisons, ROUND and PERCENT; errors are visible
  (`#REF`, `#VALUE`, `#DIV0`) instead of silent zeroes, and every help example
  actually evaluates. No spreadsheet-compatibility claim is made.
- **Exchange honesty**: BCSV v2 now carries typed cells, rules and views; CSV
  exports displayed values with formula-injection escaping. Anything an export
  cannot preserve (CSV types/rules/views, image files not embedded until the
  Phase 6 BCSV v3) is listed in a warning before writing — never silent loss.
  Backup v2 covers `sheet_views`, rules and row timestamps; deleting sheets or
  rows removes image-cell files only when nothing else references them.

Schema: version 32 (additive: `sheets.rulesJson`, `sheet_models.rulesJson`,
`sheet_rows.createdAt/updatedAt`, new `sheet_views` table).
Verified locally: 755 core tests, 13 migration tests, data-layer compile,
sheets UI frontend typecheck, English/Arabic string parity (1332/1332),
resources compile with aapt2; not yet device-tested, Gradle/CI not run in this
VM, and the exported 32.json identity hash must be regenerated by Room KSP in
CI (placeholder until then, as with 29/30/31.json).

### What is in this build (0.42.0: sheet models, global and local)

Phase 4 of the Notes/Ideas/Sheets upgrade (see `docs/notes-ideas-sheets/PLAN.md`).
Global models and each sheet's local configuration are now complete and provably
separate: creating from a model copies the whole shape, later model edits never
reach existing sheets, and local edits never leak back.

- **Whole-shape threading**: restrict, theme, special rows and description/note now
  survive create-from-model, save-as-model, BCSV import and export (band custom hex
  included). Special rows finally land in sheets: they render under the grid, are
  edited in the sheet's settings with the same editor as models, and their
  expression is persisted. The Sheets default theme is applied to new sheets and
  honoured as the fallback for sheets with no theme of their own.
- **Model management**: duplicate any model (built-ins become editable copies),
  delete with confirmation, one validation everywhere (built-in names are taken,
  1–20 columns, full-configuration same-shape), zero-column orphans visible and
  fixable instead of undeletable, editing no longer resets `createdAt`
  (`updatedAt` added). The model editor now edits type, bands, restrict, column
  choices/formula/word rule, column order, and special-row label/percent mode.
- **Save-as and update**: saving a sheet as a model under a taken name asks before
  replacing it — nothing is overwritten silently. A sheet remembers its source
  model (informational only) and offers an explicit "update from model" with a
  preview of what changes; rows stay and are refit, title and note stay yours.
- **Sheet settings, organized**: Appearance / Data and rules / Model / Import and
  export sections, only working controls. SIMPLE sheets get a header (rename,
  configure, reorder), columns can be deleted with cells and references remapped,
  filtered drag moves the row you grabbed, restrict refusals and import/export
  results are shown instead of silent, and multi-step writes are transactional.
  Undo/redo reconcile the database exactly (no resurrected rows) and typing is one
  edit session, not one snapshot per keystroke.
- **No silent codec loss**: malformed columns/cells keep their slot instead of
  shifting, unknown kind/rule/op names round-trip verbatim, empty band lists are
  representable, and BCSV refuses unknown types and out-of-range references.

Schema: version 31 (additive: `sheets.specialRowsJson`, `sheets.sourceModelId`,
`sheet_models.updatedAt`). Backup v2 covers the new columns automatically.
Verified locally: 694 core tests, 10 migration tests, data-layer compile, sheets
UI frontend typecheck, English/Arabic string parity (1261/1261), resources
compile with aapt2; not yet device-tested, Gradle/CI not run in this VM, and the
exported 31.json identity hash must be regenerated by Room KSP in CI
(placeholder until then, as with 29/30.json).

### What is in this build (0.41.0: ideas capture, workflow and reminders)

Phase 3 of the Notes/Ideas/Sheets upgrade (see `docs/notes-ideas-sheets/PLAN.md`).
Ideas run on the same document engine as Notes — same pages, blocks, autosave, groups
and Markdown import/export; only the idea metadata differs. There is no second editor.

- **One-line capture**: a capture field at the top of the Ideas shelf saves a one-line
  idea with one insert (no pages created until it is opened). Opening it promotes it to
  a full idea in place — same row, same identity, nothing duplicated. The button still
  creates a full idea directly.
- **Metadata on cards and in an Idea details sheet**: status (idea → planned → started →
  done → parked; tap the card chip to advance), priority, tags, created/modified dates,
  and an optional reminder (tomorrow 9:00, in a week, or pick date & time). Reminders
  use the existing local notification infrastructure, respect the Android notification
  permission, and are cancelled on done/delete/move and re-armed on edit; the 15-minute
  sweep delivers late rather than never after reboot or time off.
- **Views and finding**: list, grid and board (status columns; change status from the
  card or details — no drag-and-drop yet), persisted per device. Search covers title,
  body and tags; filters for status, priority, one-line/full, tag and group scope.
- **Conversion**: an idea can be copied into Notes (idea and its reminder stay) or moved
  (note created first, idea then deleted, reminder cancelled) — pages and blocks are
  copied, image files shared safely. A quick note in the Inbox can become an idea;
  converting twice returns the same idea instead of duplicating it.
- **Legacy surfaces**: the old ideas list is retired into the Ideas tab (the `ideas`
  route now opens it); Goals/Milestones got their own route so nothing was lost. The
  Inbox stays as the quick-capture surface it always was.
- **Related Items** is prepared in the details sheet behind the shared relations
  interface, but linking to people/projects/notes/roadmaps arrives with the Phase 7
  relations table — no fake link buttons, no per-module link lists.

Schema: version 30 (additive: `ideas.priority`, `ideas.kind`, `ideas.reminderAt`,
`ideas.reminderFired`; existing ideas become full, normal priority, no reminder).
Backup v2 covers the new fields automatically and re-arms pending reminders after a
restore; the ideas transfer package is now schema v2 (v1 packages still import).
Verified locally: 677 core tests, 7 migration tests, data-layer compile, UI frontend
typecheck, English/Arabic string parity, resources compile; not yet device-tested, and
the exported 30.json identity hash must be regenerated by Room KSP in CI (placeholder
until then, as with 29.json).

### What is in this build (0.40.0: flexible pages, groups, settings and export)

Phase 2 of the Notes/Ideas/Sheets upgrade (see `docs/notes-ideas-sheets/PLAN.md`).

- **Content**: underline (`<u>…</u>`), links that open and can be edited in place, images with
  size, alignment and editable alt text (missing files show a relink card, never a blank),
  and file attachments copied into app storage and opened through a read-only FileProvider.
- **Page swipe on the page itself**: edge drags turn pages in the chosen direction, with an
  enable/disable setting; selection, scrolling and controls in the middle of the page are
  untouched, and prev/next/add controls remain.
- **Settings in three layers**: global behaviour, default page look (now editable), and
  per-page overrides, resolved by one tested function. Every page has its own settings;
  a document can carry a cover image and icon shown in listings.
- **Groups and subgroups** for Notes and Ideas: nested, movable (cycles refused), ordered,
  with create-inside, move-document, delete-moves-children-up, and search scoped to a group.
- **Import/export**: Markdown export to a folder with its `images/` and `attachments/`
  beside it (format limits listed before export), PDF of all pages with images and styling,
  Markdown import with preview and create-new-or-append choice, and whole-group export
  mirroring subgroups. Nothing is silently flattened or dropped.
- **Backup v2**: whole-app JSON now covers every table, preferences and image/attachment
  files, with validated preview before a transactional restore; v1 backups still import.
  Android Auto Backup now includes preferences and files, not only the database.

Schema: version 29 (additive: `document_groups`, group/cover/icon/position on notes and
ideas). Verified locally: 658 core tests, data-layer and UI frontend compile, resources
compile; not yet device-tested, and the exported 29.json identity hash must be regenerated
by Room KSP in CI (placeholder until then).

### Between 0.21.0 and 0.40.0

No per-build sections were kept for 0.22.0-0.39.0. That stretch added,
among other things, memorization, ranking, debts and important cards,
Connect Bluetooth transfer, relation/person tags, roadmap people/edges/
sheets, note pages/blocks, and sheet models/groups, arriving at debug
0.38.1 (schema v28) before the Notes/Ideas/Sheets upgrade below/above.
Phase 1 of that upgrade (0.39.0, Notes editor stabilization) also has no
section of its own; its work is described in
`docs/notes-ideas-sheets/PLAN.md`.

### What is in this build (0.21.0: tags, selecting many, and a full person)

This is the comprehensive build of the current batch: everything from 0.19.0 and 0.20.0, plus the
four items that were left.

#### Tags on notes and ideas

- Every note and every idea carries tags, shown as chips under its title: tap a chip to take it off,
  `+` to add one. The tags also appear on the shelf card, so a page is findable before opening it.
- They live on the row as one comma-separated string (`tags`), so a tag travels with the page through
  backup and export, and the Arabic comma works as a separator too.

#### Selecting more than one thing

- **Long-press a card** on the Notes or the Ideas shelf to start selecting; tapping then adds and
  removes. The bar at the bottom says how many are chosen, and offers **one tag for all of them**,
  **one delete for all of them** (with a confirmation), and a way out.

#### The sheets drag keeps up with the finger

- A row or a column used to move only after a whole row of travel, which felt stuck. Half a row is
  now enough, and the rest of the drag is kept, so a long drag moves several places smoothly.

#### Tomorrow, tonight

- The day's page ends with a **Tomorrow** section: tomorrow's tasks and habits are already there,
  because repeating work is materialised a day ahead, so the next day can be arranged tonight.

#### A person is a real profile now

- Name, description, photo, note and tag as before, plus **as many numbers, emails and links as you
  like**, each with a word saying what it is ("mobile", "work", "instagram"), each editable in place
  and each removable.
- The list on the People screen shows every number and counts the rest, and the same screen opens
  from Works and from the side bar: one book, not two.

Schema: version 13, migrated from 12 by adding `phones`, `emails` and `links` to `people`.

#### Verified locally

`lintDebug` 0 errors, 249 tests, `assembleDebug` green on this source; the APK reports
`com.blife_os.bisto.debug`, versionCode 22, versionName 0.21.0.

### What is in this build (0.20.0: the map reads, and the day follows itself)

#### The roadmap, legible

- **Arrows are proper arrows**: a 5px line with a solid head, running the full height between two
  rows so it leaves one box and lands on the next, instead of stopping short.
- **The step's name is the biggest thing on the box**: `headlineSmall` bold, centred, with the
  description under it in `bodyMedium`; the percentage moved to a small badge in the corner so it
  no longer competes with the title.
- **Gas is a cloud now**: 26 small bubbles rising and fading instead of three big circles, so a
  climb from 20% to 40% is visible while it happens.
- **Editing and working are two different modes**, and the bar says which one is on. In **Working**
  there is no pencil, no settings and no add button: tapping a step opens its tasks to tick them,
  and every step shows its tasks as written lines. In **Editing** everything is available again.
- The add button is a solid pill with one line of text, so its label no longer collides.

#### The day follows itself

- **One tap sends a task to tomorrow** (the arrow on its row). An overdue task jumps to the next day
  that is still ahead, so pressing it twice cannot land the task back in the past.
- **Featured tasks** (the starred ones) sit in their own section at the top of the day.
- **Appointments**: anything with a time on it appears in an "Appointments" section, earliest first,
  with its time beside the title.
- **The week's curve**: the last seven days as one line above the list, with the total finished, so
  progress is a shape rather than a memory. It refreshes itself after every tick and every move.

Schema: version 11, unchanged from 0.19.0.

#### Verified locally

`lintDebug` 0 errors, 238 tests, `assembleDebug` green on this source; the APK reports
`com.blife_os.bisto.debug`, versionCode 21, versionName 0.20.0.

### What is in this build (0.19.0: the Exams score limit)

This is the first item of the new batch. The debug line continues at 0.19.0 / versionCode 20; the
release line keeps its own number (0.1 / 1).

#### A mark cannot be higher than its maximum

- An Exams sheet has a switch in its own settings: **Restrict scores**. With it on, typing a mark
  above the maximum is refused: the cell keeps what it had, so "1000 out of 100" cannot be entered
  at all, and the average can no longer be dragged to 1000%.
- It refuses both ways round: raising the mark past its maximum, and lowering the maximum below a
  mark that is already there.
- With the switch off nothing changes, because a bonus mark is a real thing and reads as 110%.
- The rule itself is a pure function (`SheetMath.overMaximum`, `SheetMath.acceptMark`) with its own
  tests, and the sheet only asks it.


#### The writing page, rebuilt

- **A toolbar under the page**, the way his reference image has it: page colours (Aa), a heading,
  a bullet, a number, a checkbox, a quote, code, a highlight, bold, italic, a link, a divider, and
  undo/redo at the end. It scrolls sideways instead of growing a second row.
- **The note is written in Markdown and drawn as it reads.** `# `, `## `, `### ` are real
  headings at three sizes; `> ` leans; `- [ ] ` and `- [x] ` become a box you can see (and a struck
  line when ticked); `**bold**`, `*italic*`, `` `code` `` and `==highlight==` style the words;
  `[words](address)` keeps the words and makes them a link; `---` draws a line. The markers are
  hidden while writing, and the caret still lands where he put it.
- The coloured words from 0.18.0 still work on top of all of it, and the colour list still appears
  the moment words are selected.
- All of it is data first: `core/RichText.kt` renders the text and reports what is hidden and what
  is styled, and 14 unit tests check the rendering, the cursor mapping and every toolbar action.
- **Paper**: the page can be printed on ruled lines, a grid, dots, or nothing at all, chosen from
  the same Aa panel and remembered per tab. It is drawn behind the words and never over them.
- **Lettering**: the whole page can be written in a plain, serif or monospaced face, from the same
  panel.
- **Tables**: `| a | b |` lines are drawn as table rows in a monospaced band, and the ▦ button drops
  a two-by-two table in with the caret in the first cell.
- **Pages**: a note can be several pages long. The `‹ 1/3 ›` buttons walk between them, `+▭` adds a
  page below the one being written, and the break is a plain line in the text (`--- page ---`), so
  the note is still searchable and still exports.
- The same page is used by Notes and by Ideas.

Schema: version 11, migrated from 10 by adding `restrictScores` to `sheets`.

#### Verified locally

`lintDebug` 0 errors, 234 tests, `assembleDebug` green on this source; the APK reports
`com.blife_os.bisto.debug`, versionCode 20, versionName 0.19.0.

### What is in this build (same app as 0.18.0, plus the release pipeline)

This round changes nothing in the app's behaviour: it is the same 0.18.0 build, with the signing,
the workflows and the two version lines set up. The debug app is now its own package
(`com.blife_os.bisto.debug`), which is the one thing that does change on his phone.

#### Two versions, two lives

- **Debug** continues where it was: versionCode 19, versionName 0.18.0, package
  `com.blife_os.bisto.debug`. It installs next to the release app instead of fighting it.
- **Release** starts its own line: versionCode 1, versionName 0.1, package `com.blife_os.bisto`.
- Both numbers live in `app/build.gradle.kts` (`debugVersionCode`, `debugVersionName`,
  `releaseVersionCode`, `releaseVersionName`) and are applied per variant through
  `androidComponents.onVariants`, so `assembleDebug` and `assembleRelease` each carry their own.

#### Signing

- **Debug** is signed with his own debug key: the workflow unpacks `DEBUG_KEYSTORE_BASE64` into
  `keystore/debug.keystore` and points `DEBUG_STORE_FILE` at it. Alias and passwords default to
  `androiddebugkey` / `android` and can be overridden with `DEBUG_KEY_ALIAS`,
  `DEBUG_KEYSTORE_PASSWORD` and `DEBUG_KEY_PASSWORD`.
- **Release** is signed only from `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`,
  `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`. If any of the four is missing, `release.yml`
  stops before building anything, with a message naming what is missing.
- Nothing is committed and no key or password lives in the source. The unpacked files are deleted in
  a cleanup step, and they are never printed.

#### The workflows

- `check.yml` (unchanged): unit tests and lint. It needs no keystore at all.
- `build.yml`: builds and signs the debug APK, prints the package and the signing certificate,
  uploads `blife-debug-<sha>`, then removes the unpacked keystore.
- `release.yml`: on a `v*` tag it builds the signed release APK, verifies it with `apksigner`,
  names it `blife-<version>-release.apk`, uploads it as an artifact and publishes it on GitHub
  Releases with `gh release create`. The "Run workflow" button publishes too.
- A published release is never replaced. If `v<version>` is already out, the job stops with a
  message telling him to bump the version, unless the tag sits on exactly the commit being built,
  in which case the new APK goes up as an extra file (`blife-<version>-release-r<run>.apk`). No
  upload ever uses `--clobber`, so a failed upload cannot delete the file already published.

#### What he has to do

1. Push the code (the zip now contains `.github/workflows/`).
2. To cut a release: `git tag v0.1 && git push origin v0.1`. The release job builds, signs and
   publishes `blife-0.1-release.apk` on the Releases page.
3. **Before installing the new debug APK**, open the old app and run Settings -> Backup: the package
   changed, so the new debug build installs as a separate app with empty data, and the backup is
   how the sheets and notes come across (Restore in the new one).

Schema: version 10, unchanged from 0.18.0.

#### Verified locally

`lintDebug` 0 errors, 212 tests, `assembleDebug` green. Also, by hand on this machine:
- a throwaway debug keystore was base64'd, unpacked the way `build.yml` does it, and used to build:
  the APK came out `com.blife_os.bisto.debug`, 19 / 0.18.0, signed by that key;
- a throwaway release keystore was used to build: `com.blife_os.bisto`, 1 / 0.1, signed by that key.

### What is in this build (0.18.0: readable pages, real editing, and a pet that stands still)

#### Readability comes first

- The page wash is no longer painted *over* the window with transparency. A see-through colour
  showed whatever was behind it, which is what turned the light theme into grey on grey. The accent
  is now **mixed into the ground** so the wash is opaque, and the text colour is chosen by
  measuring: `Contrast.readable(ground)` returns black or white, whichever can actually be read.
- Every accent is checked in a unit test against the light, dark and AMOLED grounds at 4.5:1, so a
  future accent cannot quietly break the page again.
- The note editor used to paint its own background slab over the page. That slab was the black
  rectangle in his screenshot; it is gone, and the page shows through every editor.

#### Editing a page

- **Undo and redo** sit next to the keyboard in both the note editor and the idea editor. A burst
  of typing folds into one step; a new line, a colour or a list marker gets its own.
- **The colour list appears the moment words are selected** - no button first. Which colours are in
  that list is his choice, per tab, in Settings (turn any of the nine on or off).
- **Aa** opens the page's own settings: the colour the text is written in (auto, white, black,
  cream, amber, mint, rose, sky) and the size of it. Every colour is lifted towards black or white
  until it reads, so black text on a black page cannot happen.
- Settings now has a **Notes page** and an **Ideas page** section: the text colour, the text size
  and the palette every new page of that tab opens with. A single page can still override all of it
  from its own Aa button, and that override touches nothing else.
- **Ideas are written on the same page a note is**: full screen, it scrolls under the finger,
  numbers and bullets format themselves, and words can be coloured.

#### The numbering bug

- Typing 1..4, going back to item 1 and pressing Return produced `1 2 2 3`. A line inserted in the
  middle of a numbered list now **renumbers the whole run**, decimal and Roman, counting on from the
  run's own first number. Bullets are left alone.

#### The pet stands behind the page

- The pet is no longer a floating icon. Half of it is **clipped away behind the edge of the page**
  (top or bottom, his corner choice) and it leans slowly, the way something resting against a wall
  shifts its weight.
- It takes **no taps at all**, so it can never be in the way of a button. The squeak needed a tap
  area, so it is off for now; say the word and it comes back on a small tap zone.

Schema: version 10, migrated from 9 by adding `ink` and `fontSp` to `notes` and to `ideas`.

#### Verified locally

`lintDebug` 0 errors, 208 tests, `assembleDebug` green, all on the source in this zip.

### What is in this build (0.17.0: colour, gradients, and the rest of the map)

#### The map, finished

- **Block size**: a big block is half the screen wide and **40% of the screen tall**, and the height
  is adjustable per block from 20 to 60% in the block editor. (His sentence read "40% of its
  length", which can mean 40% of the width; this build takes it as 40% of the screen height, and
  the slider settles it either way.)
- **Five kinds of step**: a block, a **sheet** (its lines shown as a to-do list right on the map), a
  **note** (just words, no fill), a **picture** (a photo with its caption), and a **checkpoint**
  (a small diamond marker on the path). The last two are mine.
- **Five arrow shapes**: straight, curved, very curved, plus **dotted** and **zigzag**, which are
  mine.
- The step picker asks which kind to add, and every block still carries its colour, fill style,
  finish metal and its own percentage.

#### Gradients instead of flat colour

- The page behind every screen is now a wash: the theme's accent at the top fading into the
  background, built from the theme's own colours so **dark, AMOLED and light each keep their own
  ground** (AMOLED fades into true black).
- Map blocks use the same wash instead of a flat tint, and every screen's scaffold is transparent so
  the page shows through.

#### Colouring words inside a note

- Select words, tap one of six dots, and those words are painted: red, green, blue, amber, purple,
  orange.
- The note stays plain text on disk (`[[r]]these words[[/]]`), so export, search and backup are
  unaffected; the editor hides the markers with a visual transformation and paints what is between
  them, and the shelf preview strips them too.

Schema: version 9, migrated from 8 by adding `heightPercent` and `imageUri` to `roadmap_blocks`.

#### Verified locally

`lintDebug` 0 errors / 39 warnings, 191 tests, `assembleDebug` green, all on the source in this zip.


### What is in this build (0.16.0: the pet)

- **A pet** stands in a corner of every screen: a teddy or a rubber duck, drawn as vector art in the
  app, breathing with a slow bob. Tap it and it makes a sound.
- The sound is **generated, not recorded**: `core/Pets.kt` synthesises a short quack (a downward
  sweep with a wobble and a breath of noise) and a low bear rumble (two low tones beating against
  each other) into PCM at run time and plays it through an `AudioTrack`. No audio file ships.
- Pick it, or set it to **none**, from the profile dialog, along with the corner it stands in
  (bottom right, bottom left, top right, top left). The choice is remembered.
- Both pets are drawn in the spirit of the two pictures he sent, not copied from them: brown bear
  with round ears, a cream muzzle and a plaid bow; yellow duck with an orange beak and one black eye.

#### Verified locally

`lintDebug` 0 errors / 39 warnings, 185 tests, `assembleDebug` green, all on the source in this zip.


### What is in this build (0.15.0: Roadmap, the map)

Roadmap is no longer a placeholder. It is a shelf of maps and a map you build yourself.

- **The shelf**: every map shows its cover, its name, its tag, how far along the whole map is, the
  date of the last thing finished in it, and the date it was last edited.
- **The map**: a stack of steps. Each step is a **big block** (half the screen wide, its height a
  fifth of that) or a **pair of small blocks** side by side, and it sits **left**, **centre** or
  **right**. An arrow joins each step to the next, in one of three shapes: straight, curved, or very
  curved. When a step is a pair, one arrow leaves the step above it and splits into two.
- **The box fills as the work is done**: each block shows its own percentage, and the fill rises
  from the bottom of the box. Three fill styles: plain, water with a moving surface, and gas.
- **Inside a block**: a page of lines. Each line has a weight (and an optional number), so "read 4
  chapters of 10" fills 40 percent of the box. Ticking a line stamps the block's last-done date.
- **The finish**: a block marked with bronze, silver, gold or diamond takes the full width and shows
  the celebration.
- **Editing**: the pencil in the top bar puts the map into edit mode, where a tap on a block opens
  its editor (title, description, placement, size, colour from eight swatches, fill style, arrow
  shape, finish metal) and a button adds a step. The gear holds the map's own settings: name, tag,
  cover picture and delete.
- **Motion**: the map fades and slides in when it opens, each block drops in a beat after the one
  above it, and the fill animates to its new level.

Schema: version 8, migrated from 7 by adding `roadmaps`, `roadmap_blocks` and `roadmap_items`.

#### Not in this build yet

The sheet block, the notes block, my own two extra block ideas and the extra arrow shapes are the
next piece; the model already carries a `kind` field for them so no further migration is needed.
Gradients, coloured words inside notes and the pets are also still to come.

#### Verified locally

`lintDebug` 0 errors / 39 warnings, 182 tests, `assembleDebug` green, all on the source in this zip.


### What is in 0.14.1

`./gradlew lintDebug` is part of the CI workflow and it was failing the build with two errors, both
mine, both fixed:

- `ProduceStateDoesNotAssignValue` in `ui/components/Images.kt`: the picture loader used
  `produceState` with the value assigned through an `if` expression, which lint reads as no
  assignment at all. It is now `remember(uri) { mutableStateOf(null) }` plus a `LaunchedEffect`, with
  the same behaviour.
- `UnrememberedMutableInteractionSource` in `ui/side/SideBar.kt`: the scrim created a
  `MutableInteractionSource` during composition. It is remembered now.

Two things that had been lost when the sheet grid was rebuilt are back as well: the running **total**
row at the bottom of a `Ber` sheet, and the **exam average** line on an `Exames` sheet.

`lintDebug` now finishes with **0 errors, 38 warnings**. The warnings are the launcher-icon shape
notes, unused strings left over from earlier rounds, a couple of plural candidates and two obsolete
SDK checks; none of them fail the build.


### What is in this build (0.14.0: the side bar)

Three lines at the top right of every tab open a side bar with eight rooms:

1. **General settings** - the app-wide screen (feature switches, themes, writing shortcuts). It is a
   different thing from a tab's own settings, which stay behind that tab's gear.
2. **Edit profile** - the same picture, emoji, name and line as the profile strip.
3. **More features** - everything that is not one of the five tabs.
4. **Roadmap** - an empty page on purpose. He said he would describe it later, so nothing was
   invented; the entry is in place and ready.
5. **Memorization** - groups of cards. A card is a thing to memorise with a *required* amount and a
   *done* amount; the card shows its own percentage and the group shows everything done over
   everything required. The done number is edited straight on the card.
6. **Ranking** - groups of rows with a score. Rows are shown in order with their place (`#1`, `#2`,
   and equal scores share a place). Each row has two collapsed toggles, **Pros** and **Cons**, which
   open a text box only when tapped, so a row stays one line tall.
7. **Important** - cards with a title, the thing itself, and an importance percentage with a slider.
   The list is sorted by importance.
8. **Debts** - both directions of every debt: what is owed to him, what he owes, the net, and a
   running total per person. A debt is marked settled with the checkbox. From a person's page in the
   people book, a debt can be added straight to that person with the direction chosen.

Schema: version 7, migrated from 6 by adding five tables (`mem_groups`, `mem_cards`,
`rank_groups`, `rank_rows`, `important_cards`, `debts`). Additive only: no existing table changes.

#### Honest state of this build

Compiled and unit tested (177 tests). No device or emulator ran it, so nothing here has been seen
running. The side bar is drawn over the page rather than through a drawer layout, which means the
scrim and the slide are mine to get right; the slide comes from the right whatever the phone's
language direction is.


### What is in this build (0.13.0: Works, with people and steps)

#### The project card, from the outside

- Bigger: a 150 dp cover, the name in a larger weight, the status as a chip, and a line that says
  how many people are on it.
- The crew shows as small overlapping circles, three at most, and a `...` circle when there are
  more, the way a group chat shows its members.

#### Inside a project

- **Steps**: a numbered list under the status row. Each step has a square button with the four
  states a task checkbox has: nothing, correct, wrong, on hold. One tap moves to the next state,
  and the square carries its colour.
- **Workers**: a circle floating over the page. Tapping it drops the whole crew down as circles
  with the name under each one; tapping a circle opens that person's details.
- **People** section and **Work** section stay as they were, and **Notes** is last.

#### The people book

- A person button at the top left of the Works tab opens the book: everyone he knows, with a name,
  a line about them, a picture, a number, a note and a tag.
- From a person's page, any project can take them on with one tap, and a project that already has
  them says so.
- Adding someone to a project carries their name, picture and tag across, and keeps the link, so
  their details stay in one place.

Schema: version 6, migrated from 5 by adding the `people` and `project_steps` tables and one
nullable `personId` column on `project_members`. Nothing is dropped and no row is rewritten.

#### Honest state of this build

Compiled and unit tested (170 tests). No device or emulator ran it, so none of this has been seen
running. The floating workers circle is positioned from the top bar height, which is the kind of
thing that can land a few pixels off on a phone with a tall status bar.


### What is in this build (0.12.0: the sheet is a grid, the notebook formats itself)

#### Sheets

- The sheet is a real grid now. Columns scroll sideways together, the header row stays put while
  the rows move under it, and the row numbers run down the left edge.
- A new sheet opens with **ten rows**. `Simple` has three plain columns and no header row;
  `Exames` has five columns (subject, exam, mark, out of, percentage) with the percentage worked
  out; `Ber` has a label, a value and each row's share of the total.
- The `+` in the top bar adds a column, and the long bar under the last row adds a row.
- Hold a row number and drag to move the row; hold a column title and drag to move the column.
  The row number or column lifts while it is being dragged.
- On an Exames sheet the **whole row** is tinted by its percentage, not just the number, using the
  bands set in the sheet's settings.
- Sheet settings moved off the page and behind the gear in the top bar: title, note, cover picture,
  colour bands, column names and deleting the sheet all live there.
- A sheet made in 0.11.1 opens unchanged: old column lists read as plain editable columns, an
  Exames sheet gains its percentage column on first open, and an empty sheet is given ten rows.

#### Ideas and Notes: the editor formats as you type

- There is no toolbar. Typing `1.`, `3.`, `I.`, `•`, `°` or `٭` at the start of a line turns it into
  a list item with the words pushed in from the margin.
- Return carries the marker to the next line: a bullet repeats, `3.` becomes `4.`, `IV.` becomes `V.`.
- Return on an empty item ends the list, so Return twice leaves a plain line.
- `---` draws one thin long line in place.
- Both editors are a full page: the title sits in the top bar next to the way out, and the body fills
  the rest of the screen.
- Settings now has a **Writing shortcuts** page that lists every one of these and what it does.

#### Covers on the shelf

- A sheet cover and a project cover now show on the card in the list, the way a profile picture does,
  not only inside the sheet or the project.

#### Honest state of this build

Compiled and unit tested (167 tests). No device and no emulator ran it, so nothing here has been
seen running. The riskiest parts on a real phone are the shared horizontal scroll between the frozen
header and the rows, and the long-press drag thresholds.


### What is in this build (0.11.1: five rooms, notes and works)

The home screen is now five tabs, with a profile strip above them. Nothing from earlier releases
was removed: every screen that used to live in the blocks list is still there, one tap away from
the list icon on the first tab.

- **Tasks** (tab 1): exactly the Today screen, unchanged: today's tasks, habits and everything
  rolled over, the one thing, quick capture, review and settings.
- **Ideas** (tab 2): a notebook. Each idea has a title and a body, and the editor toolbar puts a
  marker at the front of every selected line: `•`, `°`, `٭`, `1.` numbering that starts at any
  number the writer types, and Roman numerals `I. II. III.`. Tapping a style again replaces the
  marker instead of stacking it, and Return inside a list continues the numbering.
- **Sheets** (tab 3): a shelf of tables, each with a title and an optional cover picture.
  - `Simple` is a plain table.
  - `Exames` is an exam tracker: subject, exam name, mark, out of, and a percentage the app works
    out itself, coloured by the bands set in that sheet's own settings (85+ green, 70+ blue,
    50+ amber, below that red, all editable).
  - `Ber` is a running sheet: rows of values, a total at the bottom, and each row's share of that
    total beside it.
  - Columns can be added to any sheet. Numbers are read the way a person types them, including
    Arabic-Indic digits and a comma decimal separator.
- **Notes** (tab 4): full notes, not the inbox. Title, Markdown body, pin, search as you type,
  a preview that renders headings, lists, quotes and code, and the same marker toolbar as Ideas.
- **Works** (tab 5): the projects list, and each project now has a cover picture, a **People**
  section (name, what they do on it, their photo, tap to edit), and a **Work** section listing the
  tasks on that project with a picture per job - tap the square to add or remove one.
- **Profile**: a picture in a circle at the top left, an emoji, a name and one line about you.
  Tap it to change any of the four. Stored in preferences, never sent anywhere.
- **Four more pinned accents**: navy, crimson (#B60C26), emerald (#006A4E) and rose (#CD9575),
  alongside silver, blue, green, amber and red. The accent row scrolls now that there are nine.

Schema: version 4, with a written migration from 3 that only adds the two sheet tables. No existing
table is touched, so everything already in the app opens exactly as it did.

#### Ideas I added on top of the spec

Each one has its own switch in Settings, and with it off the feature is exactly as specified.

- **Exam average** (`SHEET_EXAM_AVERAGE`, on): the average of every exam percentage at the top of an
  Exames sheet.
- **Biggest row on Ber** (`SHEET_BER_TOP`, on): the row with the highest value is tinted.

#### Honest state of this build

Everything above is compiled and unit tested (157 tests). No device and no emulator ran it, so no
screen in this release has been seen running; the things most likely to look wrong on a real phone
are the sheet rows on a narrow screen, the marker toolbar spacing, and the five-tab bar with the
profile strip above it. A task that is not on a project has no picture field yet: pictures are
attached from a project's Work list.



### What was in 0.8.0: every block of the plan

- **Today**: today's tasks, habits and everything rolled over, in one screen.
- **Tasks**: add, edit, complete, skip, delete. Title, notes, date, priority, status, checklist.
- **Recurrence**: once, daily, weekly (pick the days), and cycle (`Workout A, Workout B, Workout C, Rest`).
  A cycle walks one step per day and a step named `Rest` produces no task.
- **Auto-rollover**: anything unfinished when a day closes moves to tomorrow and its counter goes up.
  Habits and cycle tasks follow their own rule instead: by default they are marked *missed* rather
  than dragged along, because pushing leg day to tomorrow is not always what you meant.
- **Why not today?**: at three rollovers the app asks, and offers cancel, pin or split.
- **Reminders**: WorkManager plus notifications, with the Android 13 permission flow.
- **Habits**: their own screen with a streak, best streak and a 30 day adherence figure, all
  computed from what you actually completed. Daily or chosen weekdays.
- **Cycle days with their own lists**: write `Push: bench, ohp; Pull: rows; Legs: squat; Rest`
  and each day arrives with its own tasks; a Rest day creates nothing.
- **Daily review**: what got done, what was missed, what is still open, what moved, and what
  tomorrow already holds.
- **Password vault**: unlocked with fingerprint or the device PIN, entries encrypted with AES-GCM
  under a key held in the Android Keystore, auto-lock after three idle minutes and on leaving the
  app, clipboard cleared 30 seconds after a copy, a generator, folders, search inside the vault, and
  an export file encrypted under its own passphrase. Screenshots and the recents thumbnail are
  blocked while the vault is open.
- **Quick capture**: one field at the top of the inbox. Type, send, done; the note lands in time order
  and can be turned into a task or a project with one tap.
- **Projects and notes**: a project has a status and a description, and holds Markdown notes.
  Headings, lists, quotes, code fences and rules render when you read them back.
- **Time tracking**: start and stop a session on a label or a project. The open session is a database
  row, so it keeps counting across an app kill or a reboot. Totals for today, per project this week,
  and the last seven days, plus a card showing which cycle step today is and what comes next.
- **Achievements**: a timeline of what you finished, with a note on how it went and an optional link
  to the project it came from.
- **Sleep**: one tap to sleep, one tap to wake, a correction dialog for either time, a seven or
  thirty day chart drawn by hand, and the average.
- **Expenses**: a monthly budget split into pots by percentage, each showing allocated, spent and
  left, plus the actual breakdown by category and the month's entries.
- **Ideas and goals**: ideas with a status you move by tapping, goals cut into milestones.
- **Focus**: a 25 or 50 minute pomodoro that records real time against a project.
- **Insights**: a twelve week heatmap, this week's numbers, and export to JSON or Markdown with a
  JSON import that adds rows back without overwriting anything.
- **Search**: one box in the top bar on the main screens, across every block that has rows.
- **Blocks**: every block from the plan is listed with its phase. The password vault is listed and
  deliberately not clickable: its table exists, the screen does not, and it does not pretend to.
