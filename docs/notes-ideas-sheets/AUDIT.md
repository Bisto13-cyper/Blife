# Blife — Notes, Ideas, Sheets: Phase 0 Audit

Audit of the existing implementation against
`Blife_Notes_Ideas_Sheets_Developer_Spec.md`, at commit `f2ffae9`
("docs: add Blife intro to README") on `main`. No feature behaviour was
changed in this phase; this document and `PLAN.md` are the only additions.

Paths are repo-relative. Line numbers refer to the audited commit.
Statements labelled *(inference)* are reasoned from code structure, not
directly observed at runtime. No device or emulator was available in the
audit environment, so nothing here is a device test result.

## 1. Headline verdict

Blife is **much further along than a greenfield reading of the spec
suggests**, and also has a layer of silently-broken wiring on top of the
good parts. The plan in `PLAN.md` is therefore mostly *fix, unify, and
extend* — not rebuild.

Already present, contrary to a first reading of the spec:

- Multi-page documents with per-page appearance overrides, a block model
  with stable UUID identity, rich-text rendering with hidden markers,
  undo/redo, images copied into app storage, tables, toggles, Markdown
  import/export, PDF export, a configurable toolbar, page swipe strip.
- Notes and Ideas already share the page/block tables and all `core/`
  text logic.
- Sheets already has global models *and* per-sheet local configuration
  with correct isolation, column kinds/rules, footer formulas, colour
  bands, nested groups, CSV, and a **versioned `.bcsv` format (v2, reads
  v1)**.
- Room schema is at **version 28** with a complete additive migration
  chain and exported schemas `1.json … 28.json`; no destructive fallback.
- No `INTERNET` permission; the app is fully offline, as the spec demands.

The serious problems are concentrated in five places:

1. **The document editor is two editors sharing one screen.** A shadow
   whole-page text field (toolbar, ink, tables, undo, PDF) diverges from
   the per-block fields users actually type in. Toolbar/ink/table edits
   made in block mode are silently lost on reopen (§5.3.1).
2. **Three copies of every document's text** (document body, page text,
   block content) with derived-copy sync that structural edits bypass,
   so search/list/backup/export can read stale text (§5.3.5).
3. **Autosave loss windows**: 500 ms debounce with no flush on
   back/page-switch/dispose, in both Notes and Ideas (§5.3.4).
4. **Sheets field-dropping at every boundary**: model apply, save-as,
   import, and export each silently discard fields (restrictScores,
   theme, special rows, description, note); special rows exist in models
   but can never land in a sheet; the formula checker and evaluator
   disagree, so documented formula examples evaluate to 0 (§7).
5. **Whole-app backup is not a restore mechanism**: JSON v1 covers 6 of
   43 tables, lossily. Ideas, sheets, people, roadmaps, settings and
   images are absent entirely (§8). Android Auto Backup includes only
   the database, excluding preferences and in-note image files.

## 2. Baseline verification (Phase 0 acceptance)

| Layer | Result |
|---|---|
| CI `Tests and lint` at `f2ffae9` | **Success** — https://github.com/Bisto13-cyper/Blife/actions/runs/52054279344 |
| CI `Build debug APK` at `f2ffae9` | **Success** — artifact `blife-debug-f2ffae9`, 13,338,023 bytes — https://github.com/Bisto13-cyper/Blife/actions/runs/52054279393 |
| Local Gradle (`testDebugUnitTest`/`lintDebug`/`assembleDebug`) | **Could not run in this VM**: Java loopback sockets hang in the sandbox, so the Gradle daemon starts but the client can never receive from it ("Could not receive a message from the daemon"). This is an environment limit, not a code failure; the same failure occurs for `gradle help`. The wrapper distribution download also fails through the proxy, so the local Gradle 8.9 install was used for the attempt. |
| Local workaround compile + tests | Pure-Kotlin `core/` + unit tests compiled directly with the cached Kotlin 2.0.21 compiler and run under JUnitCore: **577 tests passed, 0 failed** (72 test classes, 1.4 s). Excluded from this layer: `core/DayBoard.kt`, `core/PageStyleCodec.kt`, `core/CrashLog.kt` and their 9 tests, because they depend on Room entities / Android / preferences types outside `core/` (see §4.3). Total `@Test` count in tree: **586**. |
| Local lint / assembleDebug | Not run locally (same daemon block; cached AndroidX versions in this VM do not match the app's catalog, so a hand-rolled compile would not be faithful). CI at the same commit is the full-build evidence. |
| Device/emulator | **None available.** No behaviour in this audit is device-verified. |

App identity at baseline: debug `com.blife_os.bisto.debug`, versionName
**0.38.1**, versionCode **40**; release `com.blife_os.bisto`, 0.1 / 1
(`app/build.gradle.kts:29-32`). minSdk 26, target/compileSdk 35, Java/Kotlin
17, Compose, Room 2.6.1, AGP 8.7.3, Kotlin 2.0.21
(`gradle/libs.versions.toml`). Note the README changelog stops at 0.21.0;
the code is at 0.38.1 — README/ROADMAP/`docs/ARCHITECTURE.md` are stale
(ARCHITECTURE still describes schema version 1).

`.gitignore` covers build output, `local.properties`, keystores
(`*.jks`/`*.keystore`), APK/AAB. Gaps: `keystore/` directory itself,
`.env*`, `*.b64` (base64 keystore exports), `*.db`, exported backup files.
`app/schemas/` is correctly not ignored.

## 3. Architecture map

Single Activity, single `NavHost` (32 routes, `ui/BlifeApp.kt`), home tabs
are *not* navigation destinations: `HomeScreen` holds
`HomeTab { TASKS, IDEAS, SHEETS, NOTES, WORKS }` in `rememberSaveable`
state and swaps content in place. Editors push on top of Home; Back from an
editor returns to Home with the tab preserved; tab switches don't enter
the back stack. No deep links, no nested graphs, no `launchSingleTop` —
repeated navigation can stack duplicate destinations *(inference from
absence of options)*.

Layers per `docs/ARCHITECTURE.md`: `core/` pure Kotlin, `data/` Room +
repositories, `ui/` Compose + ViewModels, `work/` WorkManager. In
practice the Notes/Ideas/Sheets ViewModels access DAOs directly; there is
no repository layer for them except `NoteBlockRepository` and the older
`NotesRepository` (Inbox/Projects/people).

232 main Kotlin files (~42k lines), 71 unit-test files, **no
`app/src/androidTest`** — zero instrumented tests. Strings: 1096 keys in
both `values/` and `values-ar/` (parity holds at baseline).

## 4. Data layer: schema, identity, formats

### 4.1 Room

- `data/BlifeDatabase.kt:144`: **version 28**, `exportSchema = true`,
  database `blife.db`, `.addMigrations(*BlifeMigrations.ALL)`, **no
  `fallbackToDestructiveMigration`** (deliberate, documented in
  `data/Migrations.kt`). Exported schemas `app/schemas/…/1.json … 28.json`
  are complete with no gaps — a good basis for future migration tests
  (needs the `room-testing` dependency, currently absent).
- **43 tables.** Relevant here: `notes`, `quick_notes`, `ideas`,
  `note_pages`, `note_blocks`; `sheets`, `sheet_rows`, `sheet_models`,
  `sheet_groups`; `people`, `projects`, `project_members`,
  `relation_tags`, `person_tags`; plus tasks/habits, goals, life
  (sleep/expenses/time/vault), side rooms (memorization/ranking/
  important/debts), and roadmap tables.
- **No foreign keys anywhere.** Referential integrity is app-managed;
  orphan rows are possible on any delete path that misses a child table,
  and several do (§5.3.10, §7.3).
- Migration chain 1→28 is entirely additive (no drops/renames). Steps
  that matter here: sheets 3→4; note/idea ink+font 9→10; restrictScores
  10→11; tags 11→12; `sheet_models` 13→14; sheet tint 14→15; sheet
  groups 15→16; **`note_pages` 16→17 with backfill** splitting legacy
  bodies on the page marker; **`note_blocks` 17→18 with backfill** cut
  from page text with fresh UUIDs; group nesting 18→19; sheet theme
  19→20; model description/specialRows/theme 20→21.
- Risk: the 16→17 and 17→18 backfills run app code (`NotePages.split`,
  `BlockSplit.split`) inside the migration. A splitter bug corrupts or
  duplicates content at upgrade, and there are **no migration tests**.
  A bad migration fails loudly (no destructive fallback — good) but
  would brick database open with no tested recovery.
- Converters (`data/Converters.kt`): `LocalDate` ↔ ISO text; enums ↔
  name, unknown values silently fall back to a default entry (coercion
  risk on downgrade/rename). The persisted enum name `EXAMES` is the
  user's spelling and must not be renamed.

### 4.2 Identity

- Default: `@PrimaryKey(autoGenerate = true) id: Long` on 37 of 43
  entities. Exceptions: `note_blocks.id` is a UUID string (stable,
  generated once, never positional — exactly the spec §7.1 model);
  composite PKs on `person_tags`, `roadmap_people`; `budgets.month`
  string PK.
- Sentinels: `sheets.groupId = 0` ungrouped, `sheet_groups.parentId = 0`
  root, route argument `0L` = new item.
- **Long IDs are stable only within one database lifetime.** Backup
  import assigns new IDs and drops cross-references. Block UUIDs are
  stable in-DB but are not exported in whole-app backup, so they don't
  survive either. Spec Phase 7 cannot rely on note/idea/sheet/page Long
  IDs surviving backup/import/transfer without new stable-ID columns or
  an ID-remapping import.

### 4.3 Preferences and files

- One SharedPreferences store, `blife_settings`
  (`data/prefs/Preferences.kt`), exposed as StateFlows; no DataStore.
  Holds profile, theme/looks, pet, feature flags, per-tab editor
  toolbars (`notes_bar`/`ideas_bar`), per-tab page style
  (`notes_page_*`/`ideas_page_*`), shared page defaults
  (`page_default_*`, `page_nav`, `page_separator`), saved sheet themes
  (`sheet_themes`, `sheet_theme_default`). Writes use `apply()` (async;
  a crash can lose the last change). **None of it is in any backup.**
- `core/` purity rule (`docs/ARCHITECTURE.md`) is violated in three
  places: `core/DayBoard.kt` imports Room `TaskEntity`,
  `core/PageStyleCodec.kt` depends on `Preferences.PageStyle`,
  `core/CrashLog.kt` imports Android. These are also the files that
  cannot compile in the plain-JVM test layer.
- In-note images are **copied** to `filesDir/images/<uuid>.<ext>` and
  stored in page text as `![alt](images/<uuid>.ext)`
  (`ui/notes/NoteImages.kt`). No orphan cleanup found; deleting a
  note/block leaves the file *(inference from absence of cleanup code)*.
- Covers/avatars/people/project/task/roadmap images are **persistable
  content URIs, not copies** (`ui/components/Images.kt`,
  `OpenDocument` + `takePersistableUriPermission`). They break on
  restore, source-app deletion, or grant revocation. Missing-media
  handling is a placeholder box; no relink/repair UI.
- No image-loading library; manual `BitmapFactory` decode. In-note
  images decode full-size with no sampling/cache in `BlockPage`
  (OOM risk on large photos, §5.3.9).

### 4.4 Permissions

Manifest: POST_NOTIFICATIONS, Bluetooth (transfer feature),
USE_BIOMETRIC. **No INTERNET** — consistent with the spec's local-first
rule. `allowBackup="true"`, but Auto Backup / device-transfer rules
include **only `blife.db`** (`res/xml/backup_rules.xml`,
`data_extraction_rules.xml`): preferences and `filesDir/images/` are
excluded, so after a restore settings/profile revert and every in-note
image path points at a missing file. Vault ciphertext is in the DB but
its Keystore key is not transferable, so vault entries would be
unrecoverable after device transfer *(inference; key handling in
`data/vault/VaultKeyStore.kt` was not deep-audited)*.

## 5. Notes

### 5.1 Surfaces and storage

- Routes `notes`, `note/{noteId}` (`ui/BlifeApp.kt:52,59`); home tab
  embeds `NotesTabScreen` (298 lines); editor `ui/notes/NoteEditorScreen.kt`
  (719), state `ui/notes/NotesTabViewModel.kt` (420). The standalone
  `notes` route is the quick-note **Inbox** (`InboxScreen`), a second,
  divergent surface. Project notes are edited inside
  `ProjectDetailScreen` against the document body only (see §5.3.5).
- **Three copies of the text:**
  1. Document row `NoteEntity(id, projectId?, title, bodyMarkdown,
     pinned, ink, fontSp, tags, createdAt, updatedAt)`
     (`data/entity/ContentEntities.kt:77-92`). Tags are a
     comma/Arabic-comma string (`core/Tags.kt`).
  2. Pages: shared `note_pages` table, `ownerKind = "note"|"idea"`,
     `position`, `text`, nullable appearance overrides
     (`paper/background/ink/fontSp/font`, null = inherit)
     (`data/entity/NotePageEntity.kt:15-36`).
  3. Blocks: `note_blocks(id UUID, pageId, position, kind, content,
     data)` (`data/entity/NoteBlockEntity.kt:19-36`); `content`
     includes trailing blank-line separators so joining blocks
     reproduces page text byte-for-byte (`core/BlockSplit.kt:44-71`);
     `data` holds e.g. image width (`core/ImageSize.kt`).
  The one-string body is a derived copy joined with
  `\n--- page ---\n` (`core/NotePages.kt:10,109-111`) and is what list
  preview, in-tab search, global search, backup and transfer read.
  Page `text` is in turn a derived copy of blocks
  (`data/repository/NoteBlockRepository.kt:12-15,139-153`).
- No group/folder column or entity for notes; organization is tags +
  pin + updated-order only. No manual ordering.
- Settings exist at **four** layers, inconsistently resolved (spec
  wants three): global `PageDefaults.Document` in prefs (shared with
  Ideas), per-tab legacy `Preferences.PageStyle`, per-document
  `ink`/`fontSp` on the row, per-page nullable overrides. In Notes, tab
  style shadows global defaults and document ink is ignored — one
  resolution line is a tautology (`NoteEditorScreen.kt:205-213`). There
  is no UI to edit the global look defaults, only nav direction and
  separator. No cover image, no page icon.

### 5.2 What works (from code + core tests)

- Rich rendering (`core/RichText.kt:96-312`): H1–H3, quote, checklist
  glyphs with strikethrough when done, bullets, numbered/roman lists,
  divider, mono table rows, bold/italic/strike/highlight/inline-code/
  link label, per-word ink markup `[[r]…[[/]]`, collapsed toggles;
  markers hidden with an offset map (`ui/notes/RichEditorTransformation.kt`).
  Heading sizes are fixed regardless of page font size. **No underline**
  action or span exists. Inline code and a code block kind exist,
  which the spec says not to add (existing behaviour; see PLAN open
  questions).
- Toolbar (`ui/notes/EditorToolbar.kt`, model
  `core/EditorToolbarModel.kt`): colour/page-settings, heading cycle,
  bullet, number, check, quote, code, highlight, bold, italic, strike,
  link, divider, table, toggle, block insert, image, prev/next/add
  page, undo/redo; horizontally scrolling, user-configurable per tab.
- Typing shortcuts **in whole-field mode only**: `1.`/`I.`/`•`/`°`/`٭`
  list markers, Enter continues/renumbers (incl. roman), Enter on empty
  item exits, `---` divider (`core/ListFormat.kt:144-299`); paired
  delimiters auto-close/step-over for `" ' ( [ { * ** ~~ \``
  (`core/Delimiters.kt:52-76`); selection wrap/unwrap exists
  (`RichText.wrapSelection`, `Delimiters.wrap`) but caret lands *after*
  the wrapped text and selection is not retained.
- Undo/redo: bounded 200 snapshots, 450 ms coalescing, structural
  edits as own step (`core/UndoStack.kt`, `ui/components/TextHistory.kt`).
  Undo rewrites blocks from restored text — regenerating all block
  UUIDs and dropping block `data` (image scale lost).
- Pages: add after current, duplicate, delete (never last), move,
  overview sheet with multi-select bulk appearance edit, prev/next
  (next on last creates a page), swipe **strip** (not the page) with
  configurable H/V direction (`ui/notes/PageSwipeStrip.kt`). No
  enable/disable setting, only direction. Duplicate-page copies
  text+overrides but not blocks, so image sizes/toggle data are lost
  and blocks are re-cut lazily.
- Images: picker → copied into app storage, width steps 25–100%
  persisted in block `data`, move up/down, remove, missing file shows
  alt/target. No alignment, no alt editing (alt always `""`), no
  other attachment types.
- Tables: real model (create/add/remove row/column/set cell,
  `core/Tables.kt`) via `TableEditorSheet`. Toggles with collapsed
  state in text (`core/Toggles.kt`).
- Lists: pinned-first, live title/body search, multi-select tag/delete,
  pin. Global search covers notes/ideas/quick notes but hits are not
  clickable except tasks, tags aren't searched, `LIKE` wildcards are
  unescaped, snippet is the first 140 chars.
- Import/export: MD export of all pages (title as `# heading`, page
  markers), MD import appends pages to the *current* note, PDF export
  (`ui/notes/NotePdf.kt`). Fidelity problems in §5.4.

### 5.3 Broken / risky (Phase 1 core)

1. **Toolbar/ink/table/toggle edits don't reach blocks.** In block mode
   (any page that has blocks — i.e. every non-empty reopened page),
   `apply()` only rewrites the shadow `body`
   (`NoteEditorScreen.kt:241-244,552-583`); autosave writes it to
   `page.text` + document body, but blocks keep the old text and
   `BlockPage` keeps showing it. On reopen blocks win in the UI
   (`NoteBlockRepository.ensureBlocks:43-45`), and the next block
   keystroke rejoins old blocks over `body` (`:393-399`) — the toolbar
   edit is silently lost. Same for ink palette, table sheet, toggle
   insert/collapse.
2. **Toolbar acts on a stale selection in block mode.** Block
   caret/selection is never reported up; `body.selection` is forced to
   end-of-text on every block change. Formatting applies at page end
   or not at all; the ink palette effectively never appears while
   block-editing. Selection cannot span blocks (separate
   `BasicTextField` per block, `ui/notes/BlockPage.kt:170-208`).
3. **Typing shortcuts are dead in block mode.** `BlockField.onValueChange`
   (`BlockPage.kt:172-183`) has no `ListFormat.autoFormat`, no
   delimiter auto-close/step-over, no capitalisation — all of that
   exists only in the no-blocks whole-field branch
   (`NoteEditorScreen.kt:440-493`). `Delimiters.deletePair` is defined
   but never called. Checklist lines don't continue on Enter in either
   mode. Manually typed `- ` bullets and `# ` headings get no shortcut
   treatment.
4. **Autosave loss windows.** Both saves are 500 ms debounced with
   **no flush on back/page-switch/dispose** (no
   `DisposableEffect`/`onCleared`): body autosave
   `LaunchedEffect(body.text, loaded, page?.id)` (`:191-196`) is
   cancelled by leaving or switching page within 500 ms; block writes
   are a single-slot pending job in `viewModelScope`
   (`NotesTabViewModel.kt:100-116`) cancelled when the VM clears on
   pop. The comment "flushed first, never dropped" doesn't hold under
   cancellation. No save errors are surfaced anywhere; the
   empty-blocks safety refusal (`heldBack`,
   `NoteBlockRepository.kt:29-30,139-153`) is never observed by UI.
   No `SavedStateHandle`/`rememberSaveable` in notes/ideas UI, so
   process death loses caret/scroll/page/history.
5. **Derived-copy divergence.** Block insert/delete/move/resize don't
   update `body`, `_pages`, or the document body — only text changes
   trigger body autosave. List preview/search/backup/transfer go stale
   after structural edits; MD export reads stale page text
   (`:299-302`); PDF exports only the **current page's** shadow body
   (`:313`). Conversely, editing a project note's body in
   `ProjectDetailScreen` writes only `bodyMarkdown`; if pages exist
   the editor ignores it and the next `syncBody` overwrites the
   project edit.
6. **Whole-row update races; non-atomic multi-writes.** `edit()` writes
   the entire entity from possibly stale state
   (`NotesTabViewModel.kt:382-387`) racing `syncBody`'s whole-row
   update — title/tag/pin edits can revert body and vice versa. Page
   add/duplicate/delete/move renumber in loops without transactions;
   block insert/move/rewrite likewise.
7. **Empty-page image insert can eat typed text.** On a no-blocks page,
   inserting an image creates a lone image block; sync then replaces
   `page.text` with just the image line while `body` still holds the
   typed text but no autosave re-triggers — reopening shows only the
   image.
8. **Cursor/scroll/focus.** Page open/switch puts caret at end, resets
   undo history, shares one scroll state across pages (no per-page
   scroll preservation). External block text changes reset that
   block's caret to end. Nested same-direction scrolling: `BlockPage`'s
   `verticalScroll` Column inside the editor's `verticalScroll` Box —
   all blocks always composed (no laziness), inner scroll inert.
   Title is a `String`-valued `BasicTextField` written to DB on every
   keystroke — selection/composition reset risk, especially RTL.
9. **Performance shape.** `RichText.render` does
   `line.substring(index)` per character (`RichText.kt:182`) → O(n²)
   on long lines, run on every recomposition; every block keystroke
   rejoins the whole page, snapshots whole text into history (≤200
   copies), autosaves whole page + whole document body. Full-size
   image decode, no cache.
10. **Orphans & delete safety.** Deleting a note deletes only the
    document row — pages, blocks and image files are orphaned
    (`deleteFor`/`deleteForPage` DAOs exist but are unused for this).
    Page delete has no confirmation.

### 5.4 Import/export fidelity

MD export writes app-local image paths (`images/<uuid>`) with no file
accompanying, ink markup, custom bullet glyphs, `─` dividers and toggle
markers verbatim — not portable Markdown, no warning.
`MarkdownFile.imageTargets`/`unsupported` (`core/MarkdownFile.kt:59-77`)
exist but are never called from UI. MD import discards the parsed
title, appends into the open note instead of creating one, doesn't
resolve relative images, keeps frontmatter/HTML as text silently. PDF:
current page only, images as `!alt` text, bold/ink/heading sizes lost.
No group-level export (no groups exist).

## 6. Ideas

### 6.1 What exists

Same page/block engine as Notes (§6.3). `IdeaEntity(id, title, notes,
status, ink, fontSp, tags, createdAt, updatedAt)`
(`ContentEntities.kt:103-117`); editor `ui/ideas/IdeaEditorScreen.kt`
(648), VM `IdeasTabViewModel.kt` (399), tab `IdeasTabScreen.kt` (268),
plus legacy `IdeasScreen.kt` (323, title-only ideas + goals, cannot open
the editor). Tags work (editor + bulk multi-select tag/delete). PDF
export exists. Status enum `IDEA/PLANNED/STARTED/PARKED` exists.

### 6.2 Broken / missing vs spec Phase 3

- **No One-Line vs Full distinction** in the model. The legacy screen
  is effectively one-line capture and the tab/editor is full-page; same
  entity, so a title-only idea *can* be opened full from the tab, but
  there is no promote/convert action or labelling. Quick notes are a
  separate entity convertible to task/project only, not to idea/note.
- Status is only viewable/cyclable by tapping in the legacy screen —
  absent from tab cards, editor, filtering. **No priority, no
  reminder/date** (reminder infra is task-only), no description field
  separate from page content. Created/updated stored but list shows
  line count, not dates.
- **No links at all**: no idea↔person/project/note/roadmap/idea
  relations, no related-items view in either direction. The only
  cross-module link in scope is `NoteEntity.projectId`, settable only
  by creating the note inside a project, invisible in Notes tab/editor
  (project notes are mixed into the main list). Relation-tag entities
  are person-only.
- No groups/subgroups, no sort/filter controls, list-only (no
  card/grid/board), ideas tab has **no search field**, no status
  filter, no pin, no MD import/export (PDF only).
- Per-page appearance overrides are **not applied at all** in Ideas
  except background — the page-settings sheet changes stored values
  that mostly don't render (`IdeaEditorScreen.kt:96,170-173,284,310-311`).
  All §5.3 editor risks apply identically (same components, copied VM).

### 6.3 Shared engine: exact reuse vs duplication

Genuinely shared: `note_pages`/`note_blocks` tables + DAOs,
`NoteBlockRepository`, all `core/` text logic, and the `ui/notes/`
components (BlockPage, EditorToolbar, PageSwipeStrip,
PageOverviewContent, PageSettingsContent, TableEditorContent, PagePaper,
RichEditorTransformation, NoteImages, NotePdf). A fix there reaches both
modules.

Duplicated: the two ViewModels are near-verbatim copies (diff is
essentially owner kind, entity/DAO names, prefs keys, Notes-only
`importPages`); the two editor screens likewise (Ideas drops MD
import/export + pin, look-resolution diverged); the two tab screens
likewise (Ideas drops search/pin/date). This duplication has already
produced behavioural drift, against spec §3.1 in spirit even though the
underlying engine is shared. Unifying behind an owner-kind parameter is
a prerequisite for Phases 2–3 landing once.

## 7. Sheets

### 7.1 Storage and types

Entities (`data/entity/SheetEntities.kt`): `sheets(id, title, type,
coverUri, columnsJson, bandsJson, restrictScores, tint, groupId,
themeJson, note, position, createdAt, updatedAt)` — note **no
`specialRowsJson`, no source-model id, no view/sort/filter config**;
`sheet_rows(id, sheetId, position, cellsJson)` — one JSON array of
**strings** per row, all typing by column metadata + parse-on-read;
`sheet_models(id, name, type, columnsJson, bandsJson, restrictScores,
createdAt, description, specialRowsJson, themeJson)`; `sheet_groups(id,
name, parentId, position, createdAt)` — nested groups supported.
No FK/cascade; **no `@Transaction` anywhere in Sheets** — create
sheet+10 rows, duplicate, delete, import, column move are all
non-atomic sequences.

JSON codecs are hand-rolled (`core/MiniJson.kt`) with **no version
field** inside `columnsJson`/`bandsJson`/`cellsJson` (BCSV is versioned;
DB JSON is not). Column codec `core/SheetCodec.kt:97-151`: `{name, kind,
rule, choices[], formula[int], op, wordMin, word}`; legacy bare-string
columns decode as TEXT (good). Silent-loss decoders: unknown kind→TEXT,
unknown rule→ANY, unknown op→PLUS (a future type would be silently
downgraded and permanently lost on next save); a column missing `name`
is **dropped**, shifting every subsequent column against stored cells;
non-string cells are dropped, shifting cells left. Blank/corrupt/
**empty-list** bands all decode to the 4 defaults — "no bands" is
unrepresentable. `themeJson` is not JSON despite the name (`key=value`
lines, `core/SheetTheme.kt`).

`SheetType { SIMPLE, EXAMES, BER, WEIGHTED }` (`core/SheetMath.kt:13`)
is mostly a creation preset + hardcoded behaviours, not a strict mode:
percent = first NUMBER ÷ second NUMBER, share = first NUMBER ÷ column
total, weighted final only for WEIGHTED, restrict only for EXAMES,
bands only editable for EXAMES, header hidden for SIMPLE. Reordering an
Exames sheet's NUMBER columns silently redefines score/max.

`ColumnKind { TEXT, NUMBER, WEIGHT, PERCENT, SHARE, SUM, AVERAGE, COUNT,
FORMULA }` (`SheetCodec.kt:11-25`); `ColumnRule { ANY, NUMBER, TEXT,
EMOJI, PERCENT, CHOICES }` is a separate input-restriction axis.

### 7.2 The Model feature in detail (spec Phase 4)

A model is a named sheet *shape*: type + columns (kind/rule/choices/
formula/wordRule) + bands + restrictScores + description + special rows
+ theme. No rows/title/note/cover/group/tint.

- **Global models**: 4 built-ins in code (`core/SheetModels.kt`
  `builtIns`: simple/exames/weighted/ber; comments still say "three")
  + user models in `sheet_models`, managed from Sheets settings →
  Models tab, created via New Model, save-as-model from a sheet, or
  BCSV import.
- **Local config**: the sheet's own columns/bands/restrict/theme/tint,
  edited in-sheet. No named local-model object; it is the sheet row.
- **Isolation is already correct** (spec §4.3): creating from a model
  copies JSON into the new sheet; no link back, so editing a global
  model never affects existing sheets and local edits never leak.
  There is no "update sheet from source model" action (spec: optional).
- **Apply path drops data**: `create()` accepts only
  title/type/columns/bands/group — the model's **restrictScores, theme
  and specialRows are silently discarded** on every creation. Special
  rows have nowhere to land: `SheetEntity` has no field and the grid
  never renders them; they exist only in models, model-editor preview,
  and BCSV payloads.
- Save-as-model: new-name only, **no overwrite option**; copies
  type/columns/bands/restrict/theme, forces description/specialRows
  empty. A duplicate implementation in `SheetsViewModel` is dead.
- Name validation is checked only against saved models, **not
  built-ins** — a user model can duplicate a built-in name. Same-shape
  refusal compares only type+restrict+column kinds+names, so models
  differing in rules/choices/formulas/bands/theme/special rows are
  refused as "same shape".
- Model-editor save has **no validation** beyond non-blank name:
  duplicate names, >40 chars, same shape, and **zero columns** all
  save; a zero-column model is then invisible everywhere — an
  undeletable orphan row. Editing resets `createdAt`, reordering the
  list on every edit.
- **No duplicate-model action**; built-ins cannot be edited or
  duplicated (export only); delete of a saved model has no
  confirmation in the settings tab.
- Model editor cannot edit type, bands, restrictScores, column
  choices/formula/wordRule, column order, or special-row
  label/percentMode — values preserved invisibly via `start.copy`.
  Kind/rule chips show raw unlocalized enum names.

### 7.3 Grid, editing, undo

`ui/sheets/SheetEditorScreen.kt` (1446) + `SheetEditorViewModel.kt`
(384): frozen header (non-Simple only), row numbers, shared horizontal
scroll, `LazyColumn` keyed by row id, fixed column widths, add-row bar,
undo/redo, in-sheet search, settings + column-settings dialogs.

- **SIMPLE sheets have no header ⇒ columns cannot be renamed,
  reconfigured, or drag-reordered at all** in the most general type.
  No column deletion in the sheet editor (model editor only). No row
  insert-above/duplicate, no cell selection/range, no multi-line cells,
  no column width resize.
- Footer kinds render as **editable body cells** whose typed values
  feed their own footer or are ignored. Multiple PERCENT/SHARE columns
  all display the same first-computed value.
- Search is substring over raw stored cells (computed values
  unsearchable), and **drag-reorder while filtered moves the wrong
  row** (indices into the filtered list, move operates on full rows).
- VM loads once and does not observe the DB — external changes while
  open are invisible/stale. On open, legacy Exames sheets get a PERCENT
  column appended and persisted; an empty row set is reseeded with 10
  rows — **a sheet whose rows were all deliberately deleted regrows 10
  empty rows on reopen**.
- Every keystroke ⇒ snapshot + full-row DB update; `save()` launches
  unordered coroutines — rapid edits race, last-writer is whichever
  Room update lands last. Column add/move/set rewrite every row in a
  loop then replace state from the stale snapshot; `moveColumn` does
  **not remap positional formula refs**. `addColumn` has no
  MAX_COLUMNS check (20 cap exists only in model editor; import also
  uncapped). `cellsJson` is decoded per row per recomposition; all rows
  loaded, no pagination.
- **Undo/redo is broken at the DB level** (`SheetEditorViewModel.kt:281-309`):
  snapshots are row-list copies (cap 40, one per keystroke ≈ 40
  characters of history). Undo only insert-REPLACEs the previous list —
  rows added since are never deleted from DB and **resurrect on
  reload**. Redo only updates — after undoing a delete, redo cannot
  re-delete. Column/title/settings changes are not undoable.
- Sheet `position` is never assigned on create (always 0), so shelf
  order is effectively last-edited-first; no sheet reorder UI. Row
  position duplicates occur; `ORDER BY position, id` masks it.

### 7.4 Types, views, conditional behaviour vs spec Phase 5

Present: Text, Number (+Weight variant). Partial: Select (CHOICES rule
+ editable choices, but **no picker in cells and no enforcement** —
`matchingChoices` is dead code), Formula (footer-only, §7.5), Progress-
adjacent percent+bands. Missing: multi-select, status, boolean,
checkbox, date, time, datetime, progress/rating inputs, URL/email/
phone, image/file cells, person/relation references, created/modified
columns. All values are strings internally, against spec §5.1.

**Sorting: none.** Filtering: in-sheet substring + shelf deep search
(`LIKE` over title/note/columns/cells; user `%`/`_` act as wildcards;
per-keystroke launch without cancellation). **Views: grid only** (shelf
is a grouped card list; no board/gallery/timeline, no view objects in
storage). **Conditional formatting: percent colour bands only** —
editable only on EXAMES sheets though they render anywhere with a
PERCENT column; fixed set, no add/remove/disable; **custom hex is
stored but never rendered** (the honouring overload is dead) and dropped
on BCSV export. `WordRule` is a second mini-mechanism (single threshold
→ word). No cell/column/range rules, no condition builder, no
precedence.

### 7.5 Formulas — three mechanisms, two broken

1. **Footer formula columns** (working, narrow): positional source
   indices + one op over sources' footer values; non-footer sources
   yield "—" yet the picker offers every column including itself.
   Divide-by-zero/missing ⇒ dash, not fake zero — good.
2. **Special rows** (`core/SpecialRows.kt`): whole-table
   SUM/AVERAGE/COUNT/PERCENT/FORMULA. Only reachable in model editor +
   preview; never applied to sheets. `expression` is **neither encoded
   nor decoded** — saving a model loses it. Editor writes `formula` on
   typing but not `expression`; `value()` prefers `expression`, so
   typed formulas are ignored whenever a template exists; after reload
   `formula` is honoured only for kind FORMULA. New special row starts
   with an immediate "write a formula first" error. Field state
   recreates per keystroke with caret forced to end. Non-expression
   path uses `toDoubleOrNull`, not `SheetMath.parseNumber`, so
   Arabic-Indic digits/comma decimals fail here. `PercentMode.SHARE`
   always returns 100%; `OF_MAX` divides by best-cell × row-count.
3. **Formula language** (`Formula` in `SpecialRows.kt`, help in
   `core/FormulaHelp.kt`): **checker and evaluator disagree** —
   `check()` validates `{ColumnName}`, `evaluate()` substitutes only
   `{index}` and replaces anything else with `0`, so every help example
   evaluates to 0. Templates emit 1-based `{1}` but totals are keyed
   0-based (`SUM({1})` reads the second column). `AVERAGE` template
   isn't a known function (list has `AVG`). Aggregation functions are
   identity over the already-totalled argument (`AVG`/`COUNT`/`MIN`/
   `MAX` all return the sum). Errors are silent (unknown ref ⇒ 0,
   divide-by-zero ⇒ 0, trailing garbage ignored). Help copy claims real
   aggregation — spec §5.5 is currently violated in UI copy.

### 7.6 Validation

`ColumnRules.accept` is a per-keystroke filter with `dropLast(1)`
semantics: **paste corrupts** (`"12a34"` into NUMBER keeps `a`, drops
`4`). NUMBER/PERCENT allow `1-2-3%%..`; no range/required/uniqueness.
EMOJI checks Unicode blocks only. CHOICES unenforced.
`restrictScores` is enforced only for EXAMES against first-two NUMBER
columns; WEIGHTED ignores it and the toggle isn't shown. Refusal is
**silent** (no message). Pre-existing over-max values are never flagged.
`parseNumber` handles Arabic-Indic/Eastern digits, comma decimal, `%`
— good — but strips letters (`"12abc34"` → 1234) and reads thousands
separators as decimals (`"1,000"` → 1.0). `formatNumber`/`formatPercent`
overflow `toInt()` on huge values.

### 7.7 Settings surfaces

Global (`ui/sheets/SheetSettingsScreen.kt`): Models / Themes /
Import-Export / Groups tabs. The **default theme is never applied**:
`create()` doesn't set `themeJson` and the editor never falls back to
the prefs default, though UI copy promises "The colours a new table
starts with". Per-sheet dialog: title, theme, note, cover,
restrict+bands (EXAMES only), group chips (flat, ambiguous with
same-named groups), tint (silently overridden by non-blank theme),
export, save-as-model, delete. Bulk ops: tint/group/restrict, but
restrict can only be turned on, not off. Groups: nested, cycle-safe
reparent logic exists but **`moveGroup` has no UI caller**; delete moves
sheets/children up (good, non-atomic); rename refusals are swallowed.
`Feature.SHEET_BER_TOP` flag exists but Ber total renders
unconditionally; `SHEET_EXAM_AVERAGE` is honoured.

## 8. Backup, import/export, transfer

**Whole-app backup** (`data/repository/BackupRepository.kt`): JSON
`{"app":"Blife","version":1}` with only tasks (8 fields), projects
(name/description/status), notes (**title + body only**), quickNotes,
achievements, timeEntries — all lossy, links dropped. **Excluded
entirely**: ideas, sheets/rows/models/groups, people, tags, roadmaps,
habits, recurrence, checklist, goals, sleep, expenses, side rooms,
vault, all preferences, all image files. Import appends new rows, no
dedupe, **does not validate `app` or `version`**, tolerant defaults
(bad date → today). Imported notes get no `note_pages`/`note_blocks`
rows (editor backfills on open via `ensureBlocks` *(inference)*).
Markdown export omits notes not attached to a project; deliberately
not importable.

**Per-item formats** (these are much better):

- Note ↔ Markdown: `core/MarkdownFile.kt` — `# Title`, page-break
  markers, unsupported constructs kept as text and reported by the
  core function (UI doesn't surface it, §5.4). Image targets stay as
  paths; files not embedded.
- Sheet/model: `core/SheetExchange.kt` — CSV (header + rows; kinds/
  bands/rules lost, import = all TEXT/SIMPLE) and **BCSV v2**
  (`#BLIFE-BCSV 2` + JSON: title, description, note, kind, type,
  restrict, columns with kinds/rules, bands, specialRows, theme, rows;
  reads v1, refuses other versions by name). UI copy already
  distinguishes CSV vs BCSV.
- Roadmap: `core/Blr.kt` — binary `BLR1`, format v1, deflated sections,
  CRC32, unknown sections skipped, image bytes embedded, IDs remapped.
  This is the in-house precedent for a well-engineered native format.
- Vault: `BLIFEVAULT1`, PBKDF2-HMAC-SHA256, AES-GCM. Separate from
  whole-app backup.
- Bluetooth transfer (`core/TransferCatalog.kt`): Notes/Ideas/Persons/
  Roadmaps supported; payload carries entity fields only (same
  omissions as backup for pages/blocks/appearance/images).

**BCSV app-level losses** (codec tests pass; the app wiring loses data):
sheet export omits theme/tint/cover/group/ids and band custom hex;
computed values export blank; seeded empty rows export as empty rows.
Model export drops description/specialRows/theme. Sheet import drops
restrictScores/note/theme/specialRows; model import drops
description/specialRows/theme. No preview/summary, no conflict choice
(sheet import always creates new — safe; model import refuses
duplicate/same-shape with the §7.2 flaws). Import result is set but
**never displayed** in the live UI. Validation gaps: no size/row/column
limits, whole file read on the UI callback thread, unknown type
silently → SIMPLE, non-string cells dropped with left-shift, formula
indices unchecked, no transaction. CSV: header always assumed, no
delimiter detection (`;` Excel/Arabic-locale CSV imports as one
column), bare quotes corrupt cells, **no formula-injection escaping**
on export, export write failures silent.

## 9. Tests and CI

71 unit-test files, **586 `@Test`s**, pure-`core/` logic only. No
instrumented, DAO, repository, ViewModel, UI, or migration tests — which
is exactly where the wiring losses above live. Notes/rich-text and
Sheets core coverage is genuinely good (RichText, ListFormat,
Delimiters, BlockSplit, NotePages, Tables, Toggles, MarkdownFile,
SheetMath, SheetCodec/Columns, SheetExchange, BcsvV2, SheetModels,
SpecialRows, FormulaHelp…). Notable enshrined mismatches: BCSV tests
assert codec round-trip including fields the app drops; formula tests
use `{0}+{1}` while help tests assert `{Name}` examples pass `check()` —
both suites pass while the feature is broken end-to-end. **No
Idea-named test file.** `BackupAndReviewTest` does not test
`BackupRepository`.

CI (`.github/workflows/`): `build.yml` assembleDebug + APK artifact;
`check.yml` testDebugUnitTest + lintDebug as separate jobs;
`release.yml` on `v*` tags, requires 4 secrets, never clobbers. All
handle the SHA-256 repo. No instrumented/migration job, no schema-diff
check (a schema change without committing `app/schemas/*.json` would
not be caught).

## 10. Missing requested behaviour, mapped to spec phases

| Phase | Already present | Missing / broken |
|---|---|---|
| 1 Notes stabilization | Undo/redo, autosave (debounced), shortcuts+delimiters (whole-field only) | Flush + failure surfacing; shortcuts/formatting/selection in block mode; cross-block selection; per-page scroll/caret; derived-copy sync; toolbar edits reaching blocks |
| 2 Notes experience | Pages, per-page overrides, images, tables, toggles, MD/PDF (lossy), swipe strip | Underline; clickable links; image alignment/alt; attachments; page swipe + enable/disable; cover/icon; groups/subgroups; scoped search; group export; MD/PDF fidelity; settings-layer reconciliation |
| 3 Ideas | Shared page/block engine, tags, status enum, PDF | One-line/full + promote; priority; reminders; status in UI/filter; groups; ideas search; card views; all relations; idea→note; MD parity; per-page settings actually rendering |
| 4 Sheets models | Global + local scopes, isolation, save-as-model | Apply/import/export field drops; special rows in sheets; duplicate; overwrite; validation unification; model-editor completeness; default theme applied; transactions |
| 5 Sheets types/views/rules | Text/Number, bands, word rule, footer formulas | Most types; sorting; column filters; views; conditional-rule builder; per-row formulas; formula language correctness; CHOICES enforcement/picker |
| 6 .bcsv | **BCSV v2 exists**, reads v1, CSV exists | Lossless app round-trip; preview/conflicts; limits/validation; schema doc; reference preservation; CSV delimiter/injection/computed values |
| 7 References/relations | Block UUIDs; note→project; person tags; roadmap people/sheets links | Stable IDs for documents/sheets/people; relation table + bidirectional discovery; live reference vs snapshot; person reference type; missing-target handling |
| 8 Version history | Undo stacks (in-memory only) | Everything: storage design, retention, pinned, restore, compare, settings, storage accounting |
| 9 Hardening | CI build+test+lint green | Instrumented/migration tests; device matrix; backup completeness; Auto Backup rules; accessibility pass |

## 11. Data-compatibility risks, ranked

1. **Backup/restore incompleteness** (§8) + Auto Backup excluding
   prefs/images (§4.4). Any new data shipped before this is fixed is
   unbacked-up by default.
2. **Triple text storage divergence** (§5.1, §5.3.5) and toolbar edits
   lost in block mode (§5.3.1) — active silent data loss in normal use.
3. **Autosave loss windows** (§5.3.4) — last ≤500 ms of typing lost on
   back/page-switch/process death.
4. **Sheets boundary field drops** (§7.2, §8) and undo resurrection
   (§7.3) — configured data silently discarded; deleted rows return.
5. **No FKs + manual orphan cleanup mostly absent** — deleted
   notes/ideas/pages leave pages/blocks/images; sheet deletes are
   non-atomic.
6. **Unversioned DB JSON codecs with silent-loss decoders** (§7.1) —
   future types/fields downgrade or shift columns/cells on next save.
7. **Long IDs unstable across import** (§4.2) — blocks Phase 7 unless
   addressed first.
8. **Migration backfills untested** (§4.1); no migration tests at all.
9. **Content-URI images** (§4.3) break on restore/revocation.
10. **Formula overclaim** (§7.5) — users trusting help examples get 0.

## 12. Recommended minimal implementation path

1. **Phase 1 first, no schema change**: one source of truth in the
   editor (route toolbar/ink/table/toggle edits through block rewrite
   with real block selection reported up, or single-field editing with
   block affordances); flush-on-exit/page-switch; surface save failure
   + `heldBack`; port shortcuts/delimiters into `BlockField`; sync
   document body on structural ops; column-scoped updates; delete
   cascades for pages/blocks/images.
2. **Unify duplicated Notes/Ideas VM/editor/tab** behind owner kind and
   reconcile four settings layers into the spec's three with one
   resolution function, before adding Phase 2/3 features.
3. **Sheets wiring fixes before new types**: thread
   restrict/theme/specialRows through create/import/export (additive
   `sheets.specialRowsJson`), render special rows, fix formula
   reference scheme + aggregation + visible errors, fix undo DB
   reconciliation, filtered-drag indices, default-theme application,
   validation unification, transactions.
4. **Decide cell-storage evolution + stable column IDs** before Phase 5
   types/sort/filter/conditional work; positional refs break on every
   reorder/delete until then.
5. **Fix backup + Auto Backup rules alongside** whichever phase first
   adds user data; rebuild whole-app backup to cover all tables,
   preferences and image files with a versioned format and round-trip
   tests.
6. Relations (Phase 7) need stable IDs first; do not bolt per-module
   link tables onto Ideas in Phase 3. Version history (Phase 8) starts
   with Notes/Ideas text snapshots/deltas only after the editor has one
   source of truth.

Full sequencing, architecture and per-phase gates: see `PLAN.md`.
