# Blife — Notes, Ideas, Sheets: Plan & Architecture (Phases 1–9)

Companion to `AUDIT.md` (Phase 0 baseline at `f2ffae9`). This plan adapts
the developer specification to the codebase as it actually is: schema
v28, debug 0.38.1, block-based documents, global/local sheet models and
BCSV v2 already present. It is a *fix, unify, extend* plan, not a
rewrite. Existing identifiers, enum names (including `EXAMES`), routes,
tables and formats are preserved unless a phase below names a versioned
migration.

Delivery note (owner instruction, 2026-12-27): phases run sequentially
without waiting for approval between phases; the owner approves the
whole result at the end. **No push until that final approval.** Each
phase is still a separate local commit with the spec's commit message,
keeps the app usable, and must pass its acceptance gate before the next
phase starts. A phase that fails its gate stops the sequence — the
override removes the approval wait, not the quality gates.

## 1. Architecture principles for this codebase

1. **Independent but interconnected** (spec §1): each module works with
   the others unused. Relations are optional rows in one shared table
   (§4 below), never hard dependencies; a missing target renders as an
   explicit unresolved reference, never a crash or silent deletion.
2. **One source of truth per fact.** Documents: blocks are truth, page
   text and document body are derived caches regenerated in the same
   transaction. Sheets: typed cell values are truth, display strings
   are derived. Settings: one resolution function per domain.
3. **Extend, don't replace**: `note_pages`/`note_blocks`, `sheet_models`,
   BCSV, `core/` pure-logic + JVM tests, hand-rolled `MiniJson` (no new
   serialization dependency), SharedPreferences (no DataStore migration
   unless a phase proves need).
4. **Every schema/format change is versioned and tested**: additive Room
   migrations only, exported schema JSON committed with the change,
   migration tests added in the first phase that touches schema;
   DB JSON codecs gain a version field before their shape changes;
   BCSV bumps version with readers for all previous versions.
5. **No silent loss**: decoders preserve unknown fields/kinds verbatim
   (round-trip unknown data instead of downgrading it); import/export
   report what a format cannot preserve; save failures surface in UI.
6. **Offline, lightweight**: no new permissions, no INTERNET, no
   background work beyond existing WorkManager reminders. New heavy
   work (PDF, import, history compaction) runs off the main thread.
7. **Backup coverage ships with the data**: any phase adding a table,
   preference key, or file type extends whole-app backup + Auto Backup
   rules in the same phase, with a round-trip test.

## 2. Shared document engine (Notes + Ideas)

### 2.1 Current shape and the fix

Today: document row (derived body) → `note_pages` (derived text) →
`note_blocks` (UUID, content, data), edited by per-block fields plus a
shadow whole-page field that toolbar/undo/PDF operate on. The shadow
field is the root defect (AUDIT §5.3.1–3).

Target design, reusing existing code:

- **Blocks are the only editable truth.** `BlockPage` remains the
  editor surface. The shadow `body: TextFieldValue` is deleted.
- **Selection model**: the editor holds `(blockId, TextRange)` for the
  focused block, reported up from `BlockField` on every change.
  Toolbar/ink/table/toggle actions operate on the focused block's text
  + selection through pure `core/` functions (`RichText.wrapSelection`,
  `Delimiters`, `ListFormat`, `Tables`, `Toggles` — all exist), then
  write the block once. Cross-block selection is *not* attempted in
  Phase 1 (platform selection stays per-block); Phase 2 may add
  block-range selection for move/delete/duplicate only.
- **Typing shortcuts move into `BlockField`**: `ListFormat.autoFormat`,
  delimiter auto-close/step-over/`deletePair`, checklist continuation —
  the same pure functions the whole-field mode uses today. The
  whole-field branch is removed; a page with no blocks gets one empty
  block on open (`ensureBlocks` already does this for non-empty text;
  extend to empty).
- **Derived copies regenerated transactionally**: every block mutation
  (text, insert, delete, move, data) goes through
  `NoteBlockRepository`, which in one Room transaction updates blocks,
  rewrites `note_pages.text`, and rewrites the document body +
  `updatedAt` via column-scoped DAO updates (no whole-row writes).
  Search/list/backup/export therefore always read current text.
- **Autosave**: keep 500 ms debounce for typing, but with a
  `flush()` that is called on back, page switch, editor dispose, and
  `onCleared` (via a non-cancellable scope for the final write), and a
  visible save state (saving / saved / failed with retry). Pending
  writes are per-block in a map, not a single slot; a newer keystroke
  never cancels an in-flight flush of another block.
- **Undo/redo**: keep snapshot history, but snapshots are
  `(pageText, caretBlockId, caretOffset)` and restore goes through the
  same block-rewrite path, **preserving block UUIDs and `data`** by
  diffing old/new block lists (match by position+kind, reuse IDs)
  instead of regenerating all UUIDs. Structural ops (insert/delete/
  move block, page ops) become their own history steps.
- **Per-page UI state**: scroll position, caret, and history are kept
  per page id in the ViewModel (and `rememberSaveable` for page index),
  restored on page switch and process recreation as far as the
  platform allows.
- **Performance**: `RichText.render` O(n²) substring loop rewritten to
  a single pass with identical output (golden tests first); image
  decode sampled to display width with a small in-memory cache;
  block list stays a Column for now (pages are documents, not feeds)
  but recomposition is scoped per block via stable keys + immutable
  block state.

### 2.2 Unification

`NotesTabViewModel`/`IdeasTabViewModel`, the two editor screens, and the
two tab screens collapse into one document module parameterised by
`ownerKind` (`note`|`idea`) plus a small per-kind config (title, prefs
keys, which actions show: pin for notes, status for ideas, MD
import/export for both). Kind-specific metadata (pin, projectId, status,
priority, reminder) stays on the document rows. This is done in Phase 1
(editor/VM) and finished in Phase 3 (tab surfaces, legacy screens
retired or redirected), so Phase 2 features land once.

### 2.3 Settings: four layers → three

Spec layers: **global module settings → default page settings →
per-page overrides**. Mapping: global = behaviour (swipe on/off +
direction, separator, toolbar layout per tab); default page = the
`PageDefaults.Document` look (paper/background/ink/size/font), finally
with an editing UI; per-page = existing nullable overrides on
`note_pages`. The per-tab legacy `PageStyle` and per-document
`ink`/`fontSp` are migrated into default-page/per-page values on first
run (values preserved, then the old keys/columns are ignored but not
dropped — column removal would need a table rebuild for no benefit).
One pure resolution function `resolvePageLook(global, defaults, page)`
in `core/`, used by both modules, unit-tested. Ideas per-page overrides
then render identically to Notes.

### 2.4 Groups

New table `document_groups(id, ownerKind, parentId, name, icon, colour,
position, createdAt)` + `groupId` column on `notes` and `ideas`
(additive migration, default 0 = ungrouped, mirroring `sheet_groups`
which already proves the pattern including cycle-safe reparent logic in
`core/SheetGroups.kt` — reuse that logic). Pages are documents; groups
contain documents, nested via `parentId`, no imposed depth limit,
cycle-checked moves, delete moves children/documents up (never deletes
documents). Search gains an optional group scope (including subgroups).

## 3. Sheets architecture

### 3.1 Models: global vs local (mostly present — fix the wiring)

Keep `sheet_models` (global) + sheet-row config (local) + copy-on-create
isolation. Phase 4 changes:

- Additive migration: `sheets.specialRowsJson TEXT NOT NULL DEFAULT ''`
  and `sheets.sourceModelId INTEGER` (nullable, informational only —
  never used for inheritance). Thread restrict/theme/specialRows
  through create, save-as, import, export. Render special rows under
  the grid; sheet-level special-row editing reuses the model-editor
  component.
- Duplicate model action (including built-in → editable copy);
  explicit overwrite on save-as-model with confirmation; unified
  validation everywhere (name unique vs built-ins too, ≤40, ≥1 column,
  same-shape compares the full configuration or is removed in favour of
  name-only — recommendation: full-config compare, it exists to prevent
  accidental duplicates); model editor gains type/bands/restrict/
  choices/wordRule/label/percentMode editing; delete confirmation;
  `updatedAt` on models instead of resetting `createdAt`.
- Default theme actually applied on create (and honoured as fallback
  in `SheetSkin`), or the setting is removed — recommendation: apply
  it, copy already promises it.
- All multi-step sheet writes in Room transactions; undo/redo
  reconciles the DB (delete added rows, re-delete on redo) with
  coalesced snapshots (per edit-session, not per keystroke).
- SIMPLE sheets get a header (rename/configure/reorder columns);
  column deletion in sheet editor with formula/special ref remapping;
  filtered-drag index fix; MAX_COLUMNS enforced everywhere; import
  result displayed; silent refusals (restrict) get feedback.

### 3.2 Typed cells, stable columns, views, rules (Phase 5)

Storage evolution, decided before types land:

- **Stable column IDs**: each column definition gains `id` (UUID string)
  inside `columnsJson`; codec version field `v:2` added to
  `columnsJson`/`bandsJson`/`cellsJson` envelopes. Legacy positional
  formula/special refs are migrated to column IDs on first load
  (rewritten once, in a transaction). Reorder/delete then remap by ID,
  never by position.
- **Typed cell envelope**: cells stay in `sheet_rows.cellsJson`, but
  each cell becomes `{"t":<type>,"v":<value>}` for non-text types;
  plain strings remain valid text cells (backward compatible read,
  lossless unknown-type preservation: unknown `t` round-trips verbatim
  and renders as its raw value with an "unsupported" affordance).
  Types: text, number, boolean/checkbox, date, time, datetime, select,
  multi-select, status, progress, rating, url, email, phone, person
  reference, relation reference, formula, created/modified (row
  timestamps: additive `createdAt`/`updatedAt` on `sheet_rows`).
  Image/file cells store an app-storage relative path like note images
  (copied in, never content URIs) — *deferred within Phase 5 if time
  forces a cut; the envelope reserves the type names.*
- Each type gets editor, validation, display, sort key, and filter
  predicate in `core/` (pure, tested), including Arabic-Indic digit
  parsing via existing `SheetMath.parseNumber` (fixed for paste and
  thousands separators). CHOICES becomes an enforced picker.
- **Views**: new table `sheet_views(id, sheetId, name, kind, configJson,
  position)` — kind `grid|board|gallery|timeline`; config holds
  sort keys (multi-condition, direction, priority), filters, group-by
  column, visible columns. Views never copy rows; sorting/filtering
  are presentation-only over row IDs. Board groups by a select/status
  column; gallery is cards (cover/first image cell + title column);
  timeline requires a date/datetime column. Grid remains the default
  and the only editing surface initially; board drag changes the
  group-by cell value transactionally.
- **Conditional rules**: generalise bands + WordRule into
  `core/ConditionalRules`: rule = scope (cell|column|row), column id,
  operator (eq/neq/gt/gte/lt/lte/contains/overdue/empty/matches-column),
  value, style (text colour, fill, bold), enabled, priority. Stored in
  sheet config JSON (versioned) and in models. Existing bands migrate
  to preset rules (percent ≥ threshold → row tint) so current sheets
  look identical; band editor becomes a preset view of the rule list.
  Custom hex honoured everywhere.
- **Formulas**: one reference scheme — `{Column Name}` in text,
  resolved to column IDs at save time (stored by ID, displayed by
  current name, so renames don't break formulas). Real aggregation over
  column values (`SUM/AVG/COUNT/MIN/MAX` over the column, not identity
  over a total), `IF(cond, a, b)`, arithmetic, `ROUND`, `PERCENT`;
  per-row formula columns evaluate per row with `{Column}` = that row's
  cell and `SUM({Column})` = column aggregate (documented precisely in
  help, which is rewritten to only claim what works). Errors are
  visible cell states (`#REF`, `#VALUE`, `#DIV0`) with a tap-to-explain,
  never silent 0. Footer formulas and special rows become two
  presentations of the same evaluator. `expression` is persisted.

### 3.3 `.bcsv` (Phase 6) — extend v2 to v3

BCSV v2 exists (`core/SheetExchange.kt`); v3 keeps the magic-line +
JSON design and the v1/v2 readers. Outline:

```
#BLIFE-BCSV 3
{ "schemaVersion": 3, "kind": "sheet"|"model", "exportedAt": …,
  "sheet": { "stableId": uuid, "title": …, "type": …, "note": …,
             "tint": …, "theme": {…}, "groupPath": ["A","B"],
             "cover": {"file": "assets/cover.jpg"} | null },
  "columns": [ {"id": uuid, "name": …, "type": …, "rule": …,
                "choices": […], "formula": …, "wordRule": …} ],
  "bands": […], "conditionalRules": […], "specialRows": […],
  "views": [ {"name": …, "kind": …, "config": {…}} ],
  "rows": [ {"id": uuid, "cells": {columnId: typedCell, …},
             "createdAt": …, "updatedAt": …} ],
  "assets": [ {"path": "assets/…", "base64": …} ],   // images, size-capped
  "references": [ {"cell": …, "targetKind": "person",
                   "targetStableId": uuid, "snapshotLabel": "…"} ] }
```

Rules: validate before import (size/row/column limits, schema checks,
unknown fields preserved-or-reported, future version refused by number);
preview/summary before import; conflict choice = create new (default) /
merge by stable row ID where safe / replace only after explicit
confirmation, all in one transaction; references resolve by stable ID
in the same data environment, otherwise import as unresolved references
keeping `snapshotLabel` — never silently repointed. CSV stays simple
interoperability: delimiter sniffing (`,`/`;`/tab), computed values
exported, formula-injection escaping (`=`,`+`,`-`,`@` prefixed), and UI
copy stating what CSV cannot preserve. Schema documented in
`docs/notes-ideas-sheets/BCSV.md` in Phase 6.

## 4. Identity and relations (Phase 7, designed in from Phase 3)

- **Stable IDs**: additive `stableId TEXT` (UUID) columns on `notes`,
  `ideas`, `sheets`, `sheet_models`, `people`, `projects`,
  `note_pages`, `sheet_rows` (blocks already UUID), backfilled in the
  migration, unique-indexed. Long IDs remain the internal PK/FK;
  stableId is the identity that survives export/import/backup/transfer.
  Import with a known stableId offers merge/replace/duplicate instead
  of silently duplicating; unknown stableId imports as new with the
  same stableId.
- **Relations table** (one mechanism, no per-module link lists):
  `relations(id, sourceKind, sourceStableId, targetKind,
  targetStableId, relationType, createdAt, UNIQUE(source,target,type))`
  with indexes both directions. Kinds: `note`, `idea`, `sheet`,
  `sheet_row`, `person`, `project`, and reserved `task`, `roadmap`
  (deferred modules can join without schema change). Bidirectional
  discovery is two indexed queries; Related Items UI is one shared
  component used by Idea, Person, Project, Note, Sheet screens.
  Deleting an entity deletes its relation rows in the same transaction
  (or leaves them explicitly unresolved if the owner prefers — see
  open questions; recommendation: delete relations, keep snapshots).
- **Live reference vs snapshot**: a relation cell / reference field
  stores `targetStableId` (+ kind) and renders current source fields
  (live), handling missing targets as unresolved with the last known
  label cached for display only. A snapshot stores copied values +
  `snapshotAt` + source stableId for provenance, clearly badged, never
  auto-updated. Converting between modes is an explicit user action.
  Person reference type in Sheets and Idea↔Person/Project/Note links
  are the first consumers; invalidation is by Room Flow observation of
  the target tables (no full scans, no update loops — references are
  read-only projections).

## 5. Version history (Phase 8) — feasibility-first

Start with Notes/Ideas documents only; Sheets after the model is proven.

- **Storage**: content-addressable chunks. A version = manifest of
  block IDs + per-block content hashes; block contents stored once in
  `history_blobs(hash PK, content, size, createdAt)` (SHA-256 of
  content; compression via `java.util.zip` Deflater — already used by
  BLR). Unchanged blocks cost one hash reference, so small edits are
  incremental without a diff engine. `history_versions(id, ownerKind,
  ownerStableId, createdAt, label, pinned, manifestJson, sizeBytes)`.
  Restore reconstructs pages/blocks in one transaction (new block UUIDs
  only where the original block no longer exists; otherwise IDs are
  preserved), and taking a version never touches live data.
- **Policy**: settings for enable/disable, trigger (on close + every N
  minutes of editing + manual "save version"), max versions and/or MB
  cap, retention days, pinned versions exempt from cleanup, storage
  usage display + near-limit warning, cleanup crash-safe (delete
  manifests first, then unreferenced blobs, in transactions; never
  delete live data; warn if pinned alone exceed the cap).
- **Compare**: block-level added/removed/changed list with text diff
  per changed block (simple line diff in `core/`), where practical.
- **Rust**: not adopted unless a benchmark shows Kotlin
  hashing/compression is a measured bottleneck on a mid-range device;
  the expected answer is no (documents are small; BLR already proves
  Kotlin deflate is fine). Benchmark numbers recorded in the phase
  report either way.
- Sheets history, if added: same blob store keyed by sheet stableId,
  manifest = columns config + row cell hashes. Only after document
  history is proven and storage behaviour measured.

## 6. Backup (cross-cutting, lands with Phase 1–2)

Whole-app backup v2: versioned JSON covering **all** tables (including
relations/history manifests when they exist), preferences, and image
files (base64 assets with size caps, BLR-style), stable IDs preserved,
import validated + previewed + transactional with
merge/replace/duplicate choice, v1 files still importable. Auto Backup
rules extended to `sharedpref` + `file/images`. Round-trip tests
(export → wipe → import → compare) in `core/` where possible. This is
not a spec phase of its own; it is folded into the first phases that
touch user data because every later phase depends on it.

## 7. Phase sequence

Every phase: inspect → implement only that phase → build/tests →
device/emulator check of affected behaviour (owner's phone is the
device; until then, honest "not device-tested" in the report) → diff
review → separate local commit → report (files, migrations, tests,
limitations, commit hash). No push until final owner approval.

### Phase 1 — Notes editor stabilization
`fix(notes): stabilize editor input selection and autosave`

- Scope: §2.1 in full (blocks as truth, selection reporting, shortcuts
  in BlockField, transactional derived copies, flush + save state,
  undo preserving block identity/data, per-page scroll/caret, RichText
  single-pass, image sampling), delete cascades (pages/blocks/images),
  column-scoped updates, empty-page image fix, project-note editing
  routed through pages. Editor/VM unification (§2.2) for the editor
  path. Backup v2 groundwork (§6) may start here if it does not
  destabilise the editor work; otherwise Phase 2.
- Files: `ui/notes/*`, `ui/ideas/IdeaEditorScreen.kt` (shared editor),
  `data/repository/NoteBlockRepository.kt`, `data/dao/*`,
  `core/RichText.kt`, `core/ListFormat.kt`, `core/Delimiters.kt`.
- Migrations: none required. (Optional: none.)
- Tests: core golden tests for RichText/ListFormat/Delimiters before
  refactor; new tests for flush logic, block-diff undo, derived-copy
  regeneration; existing 586 stay green.
- Gate: no reproducible text loss on edit→back→reopen, page switch,
  toolbar format in block mode, structural edits reflected in
  list/search/export; caret/selection predictable.

### Phase 2 — Notes page experience and content
`feat(notes): add flexible pages groups settings and export`

Status: implemented locally (debug 0.40.0/vc42, schema v29), including Backup v2 (§6).
Known limits at commit time: exported `29.json` identityHash is a placeholder to be
regenerated by Room KSP in CI (runtime hash is generated from entities; no instrumented
migration test yet); no device/emulator verification in the build VM; attachment opening
uses a read-only FileProvider; page swipe is edge-drag based so it never fights selection
or scrolling.

- Scope: underline; clickable/editable links; image alignment + alt;
  file attachments (copied into app storage, like images); page swipe
  on the page itself with enable/disable + gesture guards (selection/
  scroll/drag) and conventional controls retained; cover image + page
  icon (document-level, shown in listings); settings reconciliation
  (§2.3) with global-defaults editing UI; groups/subgroups (§2.4) with
  move/order/search-scope; MD export/import fidelity (all pages,
  images as accompanying files or embedded data URIs with a stated
  choice, unsupported-construct warnings surfaced, import creates a
  new note or appends — user's choice), PDF all pages with images and
  basic styling; group export (folder of MD/PDF via SAF tree).
- Files: `ui/notes/*`, `core/MarkdownFile.kt`, `core/RichText.kt`,
  `data/prefs/Preferences.kt`, new `document_groups` entity/DAO.
- Migrations: additive — `document_groups`, `notes.groupId`,
  `ideas.groupId`, cover/icon columns on `notes`/`ideas`.
- Tests: group tree logic, settings resolution, MD round-trip with
  images/toggles/tables/ink, PDF layout.
- Gate: spec §2 acceptance; page settings independent per page;
  swipe never fights editing; representative MD/PDF round-trips.

### Phase 3 — Ideas on the shared engine
`feat(ideas): share notes engine and add idea workflows`

- Scope: finish unification (tab surfaces; legacy `IdeasScreen`/
  `InboxScreen` retired or redirected without data loss); One-Line vs
  Full idea + promote preserving identity; metadata (priority,
  reminder via existing WorkManager/notification infra, status in
  cards/editor/filter, dates shown); groups/subgroups (shared table);
  ideas search; list + card views (board only if it fits without
  destabilising); MD import/export parity; idea→note copy/convert;
  quick-note→idea conversion. Relations UI is *prepared* (Related
  Items component) but backed by the Phase 7 table — if Phase 7 has
  not landed yet, ship metadata/organization first and relations in
  Phase 7; do not create per-module link tables.
- Files: `ui/ideas/*`, shared document module, `work/ReminderScheduler.kt`.
- Migrations: additive — `ideas.priority`, `ideas.reminderAt`,
  `ideas.kind` (one-line/full), groupId if not in Phase 2.
- Tests: promote/convert identity preservation, reminder scheduling
  logic, status/priority filtering.
- Gate: spec §3 acceptance; existing ideas preserved; quick capture
  stays one tap + type.
- Status (2026-12-27): implemented locally as debug 0.41.0/vc43,
  schema v30 (additive priority/kind/reminderAt/reminderFired;
  30.json identityHash placeholder, regenerate with Room KSP in CI).
  Board shipped as status columns without drag-and-drop. Related
  Items UI/interface prepared only; backing relations table stays
  Phase 7. Legacy ideas list retired into the tab (`ideas` route
  preserved), Goals/Milestones moved to their own `goals` route,
  Inbox kept as quick capture. Not device-tested (no device in VM).

### Phase 4 — Sheets models: global/local completion
`feat(sheets): separate global models and local sheet configuration`

- Scope: §3.1 in full (specialRows in sheets + rendering + editing,
  field threading, duplicate/overwrite, validation, model-editor
  completeness, default theme, transactions, undo reconciliation,
  SIMPLE header, column delete, filtered-drag fix, feedback for
  refusals, import result display).
- Files: `ui/sheets/*`, `core/SheetModels.kt`, `core/SpecialRows.kt`,
  `data/dao/SheetDaos.kt`.
- Migrations: additive — `sheets.specialRowsJson`,
  `sheets.sourceModelId`, `sheet_models.updatedAt`. First migration
  tests land here (`room-testing` dependency + `MigrationTestHelper`
  over exported schemas).
- Tests: model apply/save/import/export field completeness, undo
  reconciliation, validation, migration 28→29.
- Gate: spec §4 acceptance; local edits never leak; global edits never
  change existing sheets; save-as-new-global works.
- Status (2026-12-27): implemented locally as debug 0.42.0/vc44,
  schema v31 (additive sheets.specialRowsJson/sourceModelId,
  sheet_models.updatedAt; 31.json identityHash placeholder, regenerate
  with Room KSP in CI). Migration tests are SQL-as-data unit tests
  (no room-testing/MigrationTestHelper in this VM; that remains a CI
  addition). Update-from-source ships with diff preview; sourceModelId
  informational only. Not device-tested (no device in VM).

### Phase 5 — Sheets types, views, conditional rules
`feat(sheets): add data types views and conditional rules`

- Scope: §3.2 in full, in tranches inside the phase (codec v2 + stable
  column IDs → types → sort/filter → conditional rules → views →
  formula language). Each tranche compiles and tests green before the
  next.
- Files: `core/SheetCodec.kt`, `core/SheetMath.kt`, `core/SheetGrid.kt`,
  `core/SpecialRows.kt`, `core/FormulaHelp.kt`, new
  `core/ConditionalRules.kt`, `ui/sheets/*`, `sheet_views` entity/DAO.
- Migrations: additive — `sheet_rows.createdAt/updatedAt`,
  `sheet_views`; JSON codec v2 with legacy read + one-time rewrite.
- Tests: per-type editor/validation/sort/filter, rule evaluation +
  precedence, formula aggregation/errors, view config round-trip,
  codec v1→v2 migration fixtures.
- Gate: spec §5 acceptance; views share records; sorting stable and
  identity-preserving; formula/validation failures visible.
- Status (2026-12-27): implemented locally as debug 0.43.0/vc45,
  schema v32 (additive sheets/sheet_models.rulesJson,
  sheet_rows.createdAt/updatedAt, sheet_views; 32.json identityHash
  placeholder, regenerate with Room KSP in CI). Codec v2 with stable
  column UUIDs and typed envelopes; all §3.2 types except file cells
  (deferred, type reserved; image cells in), relation cells prepared
  for Phase 7. Grid/board/gallery/timeline views, multi-sort, column
  filters, conditional rules with bands/word rules as presets, one
  {Column Name}-by-id formula scheme with real aggregation and visible
  errors. BCSV v2 carries typed cells/rules/views with explicit export
  warnings for what CSV/BCSV cannot preserve (full v3 is Phase 6).
  755 core tests, 13 migration tests; not device-tested.

### Phase 6 — Native `.bcsv` completion
`feat(sheets): add versioned native bcsv import export`

- Scope: §3.3 (BCSV v3, preview/conflicts, limits, transactional
  import, assets, references as unresolved until Phase 7 resolves
  them, CSV hardening, `docs/notes-ideas-sheets/BCSV.md`).
- Files: `core/SheetExchange.kt`, `ui/sheets/*` import/export UI.
- Migrations: none (format only; stable IDs arrive in Phase 7 — BCSV
  v3 writes them when present, tolerates absence from older files).
- Tests: v1/v2/v3 read fixtures, round-trip with every feature,
  malformed/oversize/future-version refusal, conflict modes.
- Gate: spec §6 acceptance; representative sheet round-trips losslessly.
- Status (2026-12-27): implemented locally as debug 0.44.0/vc46, schema v32
  unchanged (format only). BCSV v3 (magic + JSON, v1/v2 readers kept) carries
  identity fields designed for Phase 7 (sheet/row stable ids, targetStableId),
  columns by UUID with types/formulas, bands, conditional rules, special rows
  by column id, views with sort/filter config, rows keyed by column id with
  timestamps, embedded image assets (base64 + SHA-256 + caps), person/relation
  references with snapshot labels (unresolved until Phase 7), tint/cover/group
  path/theme and model configuration; unknown future fields preserved verbatim
  and reported. Import is validate → preview → explicit conflict choice
  (create new / merge by stable row id where column identity matches / replace
  only after confirmation), one transaction, assets content-addressed with
  orphan cleanup on failure. CSV hardened: delimiter sniffing, computed
  values, formula-injection escaping, quoting, Arabic-Indic digits, honest
  type inference reported in the preview. Format documented in
  `docs/notes-ideas-sheets/BCSV.md`. 751 core tests run in this VM (768 with
  the 17 Android-dependent tests excluded here), aapt2 resources, full main
  kotlinc typecheck with AndroidX stubs (2 stub MenuHost errors unrelated);
  not device-tested, Gradle/CI not run in this VM.

### Phase 7 — Stable references and relationships
`feat(core): add stable entity references and relationships`

- Scope: §4 in full (stableId backfill, relations table, Related Items
  everywhere, live vs snapshot, person reference type, missing-target
  handling, backup/transfer carrying relations + stable IDs).
- Files: entities/DAOs (additive), new `data/relation/*`, shared
  Related Items UI, Idea/Person/Project/Note/Sheet screens,
  `data/repository/BackupRepository.kt`, transfer engine.
- Migrations: additive — stableId columns + unique indexes,
  `relations` table.
- Tests: rename survival, bidirectional discovery, live update vs
  snapshot freeze, deleted-target handling, import ID remapping.
- Gate: spec §7 acceptance; modules remain independently usable.
- Status (2026-12-27): implemented locally as debug 0.45.0/vc47, schema v33.
  Additive migration backfills UUID `stableId` on notes/ideas/sheets/
  sheet_models/people/projects/note_pages/sheet_rows (unique indexes after
  backfill; `33.json` placeholder identity hash for KSP in CI, as before) and
  adds the `relations` table (kind+stableId both ends, unique link, indexed
  both directions, no FKs, task/roadmap reserved). Related Items is live on
  Person/Idea/Project/Note/Sheet with searchable picker, bidirectional Flow
  resolution by stable id; delete removes relation rows transactionally,
  snapshot cells keep their labels. Live vs Snapshot is explicit in typed-cell
  storage/UI (person + relation cells, real picker, legacy numeric person
  cells still resolve); live follows renames via targeted Room Flows, missing
  targets badge unresolved. BCSV exports/imports real sheet/model/row ids and
  reference kind/mode/snapshot; merge matches rows by stable id. Backup v2
  round-trips relations+ids and mints ids when restoring pre-v33 backups
  (clearing links such a backup cannot know). Transfer notes v2/ideas v3/
  persons v2 carry stable ids + relations tail, old packages still import.
  Duplicate/import identity rules are explicit and tested. 769 core tests run
  in this VM (786 with the 17 Android-dependent excluded), 19 migration
  tests, aapt2, string parity 1366/1366, full main kotlinc typecheck with
  stubs (2 unrelated MenuHost stub errors); not device-tested, Gradle/CI not
  run in this VM. Known partial: no row-level Related Items section (sheet-row
  relations exist in storage/import cleanup; rows link via person/relation
  cells), linked items are not tap-to-open yet.

### Phase 8 — Bounded local version history
`feat(history): add bounded local version history`

- Scope: §5 in full, Notes/Ideas first; Sheets only if proven.
  Feasibility + storage benchmark reported before implementation
  commits to the design; Rust only on measured benefit (expected: no).
- Files: new `core/History*.kt`, `data/history/*`, settings UI,
  editor history UI.
- Migrations: additive — `history_blobs`, `history_versions`.
- Tests: dedup accounting, retention/pinned cleanup, restore
  round-trip, cap enforcement, crash-safety of cleanup.
- Gate: spec §8 acceptance; cleanup can never delete live data or
  pinned versions; storage usage understandable.
- Status (2026-12-27): implemented locally as debug 0.46.0/vc48,
  schema v34 (additive history_blobs/history_versions; 34.json placeholder
  identity hash for KSP in CI, as before). Content-addressable SHA-256
  deflated block blobs + complete manifests, keyed by owner stableId;
  capture on close/interval/manual with identical-state dedupe; restore
  captures a safety version first; retention planner never names pinned,
  newest-per-document or live data; Settings controls + usage/warnings +
  explained cleanup; delete warns with version count, idea->note move
  rekeys history; Backup v2 round-trips history tables/prefs, pre-history
  restore clears history with a warning, damaged manifests pruned after
  restore. Benchmark + Rust rejection recorded in HISTORY.md (200-block
  doc, 50 versions: 832 KB vs 3.66 MB full copies; ~57 ms/capture on
  throttled VM, 0.64 ms small doc). 819 tests run in VM (828 total, 9
  Android-dependent excluded), data-layer compile with Room stubs, aapt2,
  string parity 1415/1415; not device-tested, Gradle/CI not run in VM.
  Sheets history deferred until document history is device-proven.

### Phase 9 — Integration and release hardening
`test(blife): harden notes ideas sheets and offline integration`

- Scope: spec §9 test matrix (module independence, rename/delete of
  linked entities, live vs snapshot, BCSV/CSV/MD/PDF round-trips,
  model isolation, conditional/sort correctness, history cleanup,
  restart survival, long pages/large sheets/media, offline), 
  accessibility/touch pass, log review, dead-code removal (including
  the dead duplicate implementations found in the audit), README/
  ROADMAP/ARCHITECTURE refresh, deferred-features documentation.
- Gate: full matrix green in CI + owner's device pass; only then push
  and final approval.
- Status (2026-12-27): implemented locally as debug 0.47.0/vc49,
  schema v34 unchanged. Integration matrix pinned in
  `IntegrationPhase9Test` (13 tests) on top of the per-phase suites;
  defects found by the Phase 9 audit and fixed: app-relative image
  rendering/sampling/cache, row/page/model relation resolution,
  idea-move relation re-pointing, page-truncation relation cleanup,
  sheet undo/redo relation restore, sheet export/import off the main
  thread, grid decode memoization, glyph-button TalkBack labels,
  related-row touch targets, dead code, a missing `launch` import.
  Related tap-to-open and row-level Related shipped. README/ROADMAP/
  ARCHITECTURE refreshed; phone checklist in `PHONE-TEST.md`.
  Verified in VM: 793 core tests run green (841 `@Test` total in
  93 files; Android-dependent remainder excluded here), 22 migration
  tests (28→34), aapt2 resources, strings parity 1448/1448, full
  main-source typecheck with stubs (2 stub MenuHost errors only).
  Not device-tested; Gradle/CI not run in this VM.

## 8. Explicitly deferred

- Tasks and Roadmap redesign/future features (shared architecture must
  not block them: relation kinds reserved, document engine reusable).
- Online sync, cloud accounts, collaboration; any INTERNET permission.
- Calendar/Finance/other future modules; placeholder implementations.
- Code editor / code blocks as a *new* feature (existing inline-code
  span and code block kind: see open questions).
- Git-style branching/merging in version history.
- Rust adoption without benchmark evidence.

## 9. Open questions for the owner (with recommendations)

1. **Existing inline-code / code-block support** — spec says do not add
   code editing; it already exists. Keep it (recommendation: keep,
   removing it would destroy existing content), hide the toolbar
   action, or remove fully with content preserved as text?
2. **Deleting a linked entity** — delete its relation rows
   (recommendation) or keep them as visible unresolved references?
   Snapshots survive either way.
3. **MD export images** — accompanying `images/` folder
   (recommendation, portable) vs embedded data URIs (single file,
   large) vs current broken relative paths with a warning?
4. **Version-history defaults** — enabled by default with conservative
   caps (recommendation: on, save on close + 10 min, 50 versions /
   100 MB per document set) or opt-in?
5. **Sheet image/file cells in Phase 5** — include (copied into app
   storage) or defer to after Phase 9 to keep Phase 5 smaller?
   Recommendation: defer file cells, include image cells only if the
   type tranche stays on schedule.
6. **Legacy surfaces** — retire legacy Ideas/Inbox screens into the
   tabs (recommendation) or keep both entry points?

None of these block Phase 1. Defaults above are used if unanswered,
and each is reversible at its phase gate.

## 10. Final acceptance matrix (Phase 9)

Evidence = unit tests in this repo unless stated. "Device" means the
owner's phone pass (`PHONE-TEST.md`) — nothing below is device-proven
yet, and no Gradle/CI run happened in the build VM.

| Spec item | State | Evidence / note |
|---|---|---|
| §1 Local-first, offline, no INTERNET | Implemented | Manifest: notifications/Bluetooth/biometric only; no network deps. Device: airplane-mode check. |
| §1 Modules independent but interconnected | Implemented | `IntegrationPhase9Test` independence + linking tests; relations optional, no FKs. |
| Phase 0 Audit/baseline | Implemented | `AUDIT.md`, commit `e24d17e`. |
| Phase 1 Notes editor stabilization | Implemented | `f13ba27` (0.39.0); autosave/delimiter/undo suites. Device: typing/selection feel. |
| Phase 2 Notes pages/groups/settings/export | Implemented | `802e738` (0.40.0, v29); MD/PDF/group/settings tests. |
| Phase 3 Ideas on shared engine | Implemented | `79a4f65` (0.41.0, v30); one-line/promote/reminder tests. Board has no drag-and-drop (partial, by design). |
| Phase 4 Sheets global vs local models | Implemented | `3620c9f` (0.42.0, v31); model-isolation tests incl. Phase 9. |
| Phase 5 Typed cells/views/conditional rules | Implemented, file cells deferred | `b445696` (0.43.0, v32); image cells in, file type reserved, no broken picker shown. |
| Phase 6 Native `.bcsv` | Implemented | `e426545` (0.44.0); v1/v2/v3 fixtures, round-trip, refusal tests; `BCSV.md`. |
| Phase 7 Stable ids/relations/live vs snapshot | Implemented | `2d9d9d2` (0.45.0, v33); rename/delete/live/snapshot tests. Row-level Related + tap-to-open completed in Phase 9. |
| Phase 8 Bounded version history | Implemented for Notes/Ideas; Sheets deferred | `8506ea3` (0.46.0, v34); retention/pinned/restore tests; `HISTORY.md` benchmark, Rust rejected on evidence. |
| Phase 9 Integration/hardening | Implemented locally | This commit (0.47.0); matrix tests, a11y/perf/offline audit fixes, docs refresh. |
| §4 Data safety (transactions, migrations, no silent loss) | Implemented | Additive migrations 28→34 with SQL-as-data tests; unknown fields preserved; import validate→preview→confirm. Instrumented migration test still a CI/device addition. |
| §4 Performance (off-main, virtualization, sampling) | Implemented, device-unproven | Lazy lists everywhere; Phase 9 export/import/grid/image fixes. Long-page/large-sheet core test; real scroll feel is device-only. |
| §4 UX/a11y (labels, targets, gestures) | Implemented, device-unproven | TalkBack labels en/ar, 48 dp related rows, swipe guards. Drag-reorder has no a11y custom-action alternative (partial). |
| §5 Deferred: Tasks/Roadmap redesign | Deferred as specified | Relation kinds reserved; no placeholder modules. |
| §5 Deferred: online sync/accounts | Deferred as specified | No INTERNET permission added. |
| Code editor in Notes | Not added | Existing inline-code/code-block content preserved (open question 1 default: keep). |

Open questions (§9) resolved by their stated defaults: existing code
formatting kept; deleting a linked entity deletes its relation rows
(snapshots survive); MD export images travel in an accompanying
folder; history on by default with conservative caps; sheet file cells
deferred, image cells included; legacy Ideas surface retired into the
tab. Each remains reversible at owner approval.

### Push/CI risks, stated plainly

- Exported schema `29.json`–`34.json` carry placeholder
  `identityHash` values; Room KSP regenerates them on the first CI
  build, which may leave a schema-JSON diff to commit. Runtime hash
  comes from entities, so installed-app migration is unaffected.
- Lint has not run in this VM (`lintDebug` is CI's job); new a11y/
  Compose code may surface lint warnings/errors there first.
- Workflow files are untouched by Phases 0–9 and cannot be pushed by
  the configured GitHub connection (workflows permission); none need
  changing for this push.
- Debug signing in CI uses `DEBUG_KEYSTORE_BASE64` when present;
  without it the APK is signed with Gradle's debug key and will not
  install over a build signed with the owner's debug key.
