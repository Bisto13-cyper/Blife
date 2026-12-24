# Blife 0.28.0 (versionCode 29) — Notes / Ideas editor

Source only. No APK in this zip, because your signing key differs from the one used here.
Debug version line: `0.28.0` / `versionCode 29`. Release line is untouched at `0.1` / `1`.

This delivery implements `NOTES_IDEAS_EDITOR_SPEC` sections 1–8 and 10.3, plus the parts of 9 that
were already in the app. Section 11 (the block model) is implemented as a persisted model, not as a
derived list.

---

## 1. How this was verified

Run on the exact source in this zip, on a Linux box with the Android SDK and JDK 17, no device and
no emulator. The debug APK was built only to prove it builds; it is not in this zip.

| Check | Command | Result |
| --- | --- | --- |
| Compile | `./gradlew :app:compileDebugKotlin` | BUILD SUCCESSFUL |
| Unit tests | `./gradlew :app:testDebugUnitTest` | 437 tests, 52 classes, 0 failures |
| Lint | `./gradlew :app:lintDebug -Pandroid.lint.checkDependencies=false` | **not verified on this source** — see 8.2 |
| Assemble | `./gradlew :app:assembleDebug` | BUILD SUCCESSFUL, app-debug.apk 13,644,056 bytes, `versionCode 29`, `versionName 0.28.0` |

Lint was green on this source earlier in the work (0 errors, 100 warnings, 9 information) but the
last three increments — images, Markdown import/export, and the image controls — were not linted.
The lint analysis alone needs more than 110 seconds in this environment and every attempt was killed
before it finished. Your `check.yml` runs `lintDebug` on every push, so a real lint error will show
up there within minutes of pushing; that is the honest position, not a claim that lint passes.

**Nothing in the UI has been seen running.** Every screen change here is compiled, reasoned about
and unit-tested where the logic allowed, but not observed. Section 10 is the list of what to look at
first.

---

## 2. Added files

All paths are relative to the project root (the folder containing `app/`).

### Core logic (pure Kotlin, unit-tested)

| Path | What it does |
| --- | --- |
| `app/src/main/java/com/blife_os/bisto/core/BlockSplit.kt` | Cuts a page into blocks at its blank lines, keeping every character. `join(split(text)) == text`, byte for byte. |
| `app/src/main/java/com/blife_os/bisto/core/BlockSafety.kt` | The rule that a page's derived text may never be replaced by an empty block list. |
| `app/src/main/java/com/blife_os/bisto/core/Blocks.kt` | The page read as blocks; inserts a new empty block at the caret, splitting a paragraph when needed. |
| `app/src/main/java/com/blife_os/bisto/core/PageDefaults.kt` | Three levels of settings (global, document, page) with inheritance, overrides and bulk-edit modes. |
| `app/src/main/java/com/blife_os/bisto/core/PageOrder.kt` | Page order operations: move, duplicate, remove, next/previous, swipe-to-create guard, page label. |
| `app/src/main/java/com/blife_os/bisto/core/Delimiters.kt` | Paired delimiters: wrap a selection, write both halves with the caret between them, step over a closing half. |
| `app/src/main/java/com/blife_os/bisto/core/Toggles.kt` | Collapsible blocks stored as `> [!toggle]+ title` / `-`, with their body, in the text itself. |
| `app/src/main/java/com/blife_os/bisto/core/Tables.kt` | Markdown tables edited as tables: create, add/remove row and column, rewrite a cell, cell navigation, escaping. |
| `app/src/main/java/com/blife_os/bisto/core/Images.kt` | An image as one block of its own: `![description](target)`, with insertion between blocks. |
| `app/src/main/java/com/blife_os/bisto/core/ImageSize.kt` | How wide a picture sits on the page, stored per block in the block's data field. |
| `app/src/main/java/com/blife_os/bisto/core/PdfLayout.kt` | Word wrapping and pagination for PDF export: never splits a line, never runs past the bottom. |
| `app/src/main/java/com/blife_os/bisto/core/MarkdownFile.kt` | Markdown import and export with an exact round-trip, page breaks, image targets, and a list of constructs kept as plain text. |

### Persistence

| Path | What it does |
| --- | --- |
| `app/src/main/java/com/blife_os/bisto/data/entity/NotePageEntity.kt` | One page of a note or idea, with its own identity, order and optional appearance overrides. |
| `app/src/main/java/com/blife_os/bisto/data/dao/NotePageDao.kt` | Page reads and writes, ordered by position. |
| `app/src/main/java/com/blife_os/bisto/data/entity/NoteBlockEntity.kt` | One block: stable id (a UUID generated once, never a position), page id, position, kind, content, data. |
| `app/src/main/java/com/blife_os/bisto/data/dao/NoteBlockDao.kt` | Block reads and writes, plus `setContent`, `setData`, `setPosition`, `lastPosition`. |
| `app/src/main/java/com/blife_os/bisto/data/repository/NoteBlockRepository.kt` | The block layer: ensure blocks for a page, write a block, insert between blocks, remove, move, rewrite after undo, rebuild the page's derived text, and hold back a sync that would erase content. |

### UI

| Path | What it does |
| --- | --- |
| `app/src/main/java/com/blife_os/bisto/ui/notes/BlockPage.kt` | Draws a page as blocks, each with its own field; the gap between blocks is a tap target that inserts there; Enter starts the next block, Backspace in an empty block removes it; image blocks are drawn as pictures with their own controls. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/TableEditorSheet.kt` | The table opened as a table: one field per cell, next-key navigation, add/remove row and column, size picker for a new table. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/PageSettingsSheet.kt` | One page's settings, each field marked inherited or overridden, with a reset to inherited. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/PageOverviewSheet.kt` | All pages at a glance, with select-many, bulk edit and the three-choice overwrite confirmation. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/PageSwipeStrip.kt` | Page strip and swipe navigation, horizontal or vertical. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/NotePdf.kt` | Builds the PDF with the platform `PdfDocument`, through the same renderer the editor uses. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/NoteImages.kt` | Copies a picked picture into the app's own folder and resolves a page's stored path back to a file. |

### Tests

`BlockSplitTest`, `BlockSafetyTest`, `BlocksTest`, `PageDefaultsTest`, `PageOrderTest`,
`DelimitersTest`, `TogglesTest`, `TablesTest`, `StructuralUndoTest`, `WysiwygRenderTest`,
`ImagesTest`, `ImageSizeTest`, `PdfLayoutTest`, `MarkdownFileTest`, `NotePagesSplitTest` — all under
`app/src/test/java/com/blife_os/bisto/core/`.

---

## 3. Modified files

| Path | What changed |
| --- | --- |
| `app/build.gradle.kts` | Debug version to `0.28.0` / `29`. Lint block: `checkTestSources = false` (see 6.4). |
| `app/src/main/java/com/blife_os/bisto/data/BlifeDatabase.kt` | Version 17 → 18; `NoteBlockEntity` registered; `noteBlockDao()` added. |
| `app/src/main/java/com/blife_os/bisto/data/Migrations.kt` | `MIGRATION_16_17` and `MIGRATION_17_18`, both added to `ALL`. |
| `app/src/main/java/com/blife_os/bisto/data/prefs/Preferences.kt` | Document-level page defaults (paper, background, ink, size, lettering, navigation direction, separator). |
| `app/src/main/java/com/blife_os/bisto/core/RichText.kt` | Toggle rendering (chevron + bold title, closed bodies hidden, offsets still mapped), strikethrough spans, table row detection, table skeleton. |
| `app/src/main/java/com/blife_os/bisto/core/PaperStyle.kt` | Added `WIDE_RULED`. |
| `app/src/main/java/com/blife_os/bisto/core/EditorToolbarModel.kt` | Added `STRIKE`, `TABLE`, `TOGGLE`, `BLOCK`, `IMAGE` actions to the strip model and its defaults. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/NoteEditorScreen.kt` | Pages instead of one string; block rendering; page settings, overview, swipe strip, table sheet, PDF, Markdown export and import; undo/redo now re-cut blocks and restore the caret to the changed block. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/NotesTabViewModel.kt` | Page CRUD and ordering, per-page overrides, bulk edits, block layer, import pages, rewrite after undo. |
| `app/src/main/java/com/blife_os/bisto/ui/notes/EditorToolbar.kt` | Buttons for the new actions; every button acts with and without a selection. |
| `app/src/main/java/com/blife_os/bisto/ui/ideas/IdeaEditorScreen.kt` | The same set of changes as the Notes editor. |
| `app/src/main/java/com/blife_os/bisto/ui/ideas/IdeasTabViewModel.kt` | The same set of changes as `NotesTabViewModel`. |
| `app/src/main/java/com/blife_os/bisto/ui/settings/TabStyleSheet.kt` | Labels for the new toolbar actions so they appear in the per-tab strip settings. |
| `app/src/main/res/values/strings.xml` | All new strings. |
| `app/src/main/res/values-ar/strings.xml` | Arabic for every new string; both files have the same key count (837). |
| `app/schemas/com.blife_os.bisto.data.BlifeDatabase/18.json` | The Room schema for version 18. |

---

## 4. Placement and replacement

- **Drop-in.** Unpack over the existing project root, keeping the folder layout. Nothing was renamed
  and nothing was moved.
- **Files that replace existing ones:** every path in section 3. Replace whole files; do not merge by
  hand.
- **Files that are new:** every path in section 2. Nothing imports them from an unusual place; all
  are inside the existing package structure.
- **No changes to** `AndroidManifest.xml`, the Gradle plugin versions, the theme, or any other tab.
  No new permissions: the image picker and the file pickers use the system document pickers, and
  pictures are read through the app's own storage.
- **Workflows** in `.github/workflows/` are as they were left: no quoted glob patterns in an
  `upload-artifact` path block.

---

## 5. What was deliberately left untouched

- Every other tab (Sheets, Tasks, Projects, Vault, Sleep, Expenses, Debts, Habits, Roadmap, Ranking,
  People, Insights, Settings beyond the strip labels) — no behaviour change.
- The app's navigation and the side bar.
- The release version line and the signing configuration.
- The existing storage of a note's one-string body: it is still written, and is now derived from the
  pages, so search, export and the lists keep working unchanged.

---

## 6. Decisions taken on your instruction

**6.1 Inserted pictures are copied into the app's own folder.** A picker address dies at the next
reboot, so the picture is copied to `filesDir/images/<uuid>.<ext>` and the page stores that relative
path. A copy that produces an empty file is deleted and treated as a failure.

**6.2 Toggles are exported as `> [!toggle]+ Title` / `> [!toggle]- Title`.** The open/closed state
is the `+` or `-` character in the document, so it survives a reload, a Markdown export and an
import. A closed toggle's body is not printed in a PDF and takes no room on screen.

**6.3 The block editor's keyboard behaviour.** Enter at the end of a block creates the next block and
moves the caret into it; Backspace in an empty block removes it and goes back to the block above.

**6.4 Lint no longer analyses the unit-test sources** (`checkTestSources = false` in
`app/build.gradle.kts`). Reason: the analysis alone exceeded the time limit in this environment.
It also makes your CI lint cheaper. It is a deliberate build change, not a silent one, and it only
skips analysing test sources.

---

## 7. Migrations

Both are additive. No column is dropped, no table is rewritten, and the old text is never cleared.

**16 → 17 (`MIGRATION_16_17`)** — creates `note_pages` (id, ownerId, ownerKind, position, text,
paper, background, ink, fontSp, font) with its two indices. Then walks `notes.bodyMarkdown` and
`ideas.notes`, splits each with `NotePages.split`, and inserts one row per page. The original columns
are left exactly as they were.

**17 → 18 (`MIGRATION_17_18`)** — creates `note_blocks` (id TEXT primary key, pageId, position, kind,
content, data) with its two indices. Then walks every row of `note_pages`, splits its text with
`BlockSplit.split`, and inserts one row per block with a freshly generated UUID. `note_pages.text` is
not touched by this migration at all, so even a fault in the splitter could not lose a note; the
splitter's exact round-trip is unit-tested (`BlockSplitTest`).

A page written before either migration, or one that somehow has no blocks, is cut into blocks the
first time it is opened (`ensureBlocks`).

---

## 8. Incomplete, partial, or unverified

**8.1 Nested toggles are not supported.** A toggle's body is a run of quote lines, so a toggle inside
a toggle reads as part of the outer body. The spec made nesting conditional, and a half-built version
would be worse than none.

**8.2 Lint is not verified on this source.** See section 1.

**8.3 Nothing has been seen running.** No device or emulator here. The following are compiled and
reasoned but unobserved: the block editor itself, the gap tap targets, Enter/Backspace behaviour,
focus handoff into a new block, the table sheet, the toggle button, the PDF file, the image picker
and copy, the Markdown pickers, and every layout.

**8.4 Backspace in an empty block depends on the soft keyboard delivering a key event.** Enter is
detected from the text change itself and should work with any keyboard; Backspace uses the key event
and may not fire on every IME.

**8.5 Undo re-cuts the page's blocks**, so block identities change after an undo. The caret is put
back in the block that now holds the undone text, by position, not by identity.

**8.6 Tapping the gap between two blocks inserts a block there**; there is no separate gesture for
tapping *inside* an existing paragraph to split it other than placing the caret and pressing the new
block button (⊕).

**8.7 A packaged Markdown export (note plus its image files) is not built.** `MarkdownFile.imageTargets()`
lists the app-local pictures so a package can be assembled, and the export currently writes the
`.md` file only: the picture references are relative paths inside the app, so they will not resolve
outside it.

**8.8 Rotation, backgrounding and process recreation** were not exercised. Content is written on a
500 ms debounce and the page's blocks are re-read when a page opens, which is the intended protection,
but it is unverified.

**8.9 Word/character counter, reading mode, focus mode, version history, page lock and drag-and-drop
block reordering (section 9) are not implemented.** Page templates, duplicate page, page reordering
by button, and search across notes were already in the app and still work.

---

## 9. Manual test checklist

This is the spec's section 13 checklist. Nothing below is ticked: it is the list for a real device.

### Pages and navigation
- [ ] A new note opens with an editable page; tapping the page allows immediate writing.
- [ ] Tapping between two blocks inserts a new block at that position.
- [ ] Content flows down when a block is inserted before it.
- [ ] Long content scrolls inside the current bounded page.
- [ ] Scrolling to the bottom does not create another page.
- [ ] Horizontal navigation works when selected.
- [ ] Vertical navigation works when selected.
- [ ] Swiping forward beyond the final page creates exactly one new page.
- [ ] Previous/next controls and page counter remain correct.
- [ ] Pages can be added, duplicated, reordered, and deleted.

### Settings
- [ ] Global defaults apply to newly created pages.
- [ ] Existing page overrides remain unchanged when global defaults change.
- [ ] A single page can override its appearance settings.
- [ ] Multiple pages can be selected and edited together.
- [ ] Bulk changes detect custom overrides and show the overwrite confirmation.
- [ ] "Apply only to inherited pages" leaves customized pages unchanged.
- [ ] Page separator and paper style render correctly.

### Editing and Markdown
- [ ] Markdown shortcuts convert into visual formatting.
- [ ] Headings, bold, italic, strikethrough, quotes, lists, checklists, dividers, and links work.
- [ ] Bullet lists show actual bullets and do not insert phantom spacing.
- [ ] Toolbar actions work with and without a text selection.
- [ ] Paired delimiters wrap selected text and place the cursor correctly when no text is selected.
- [ ] Toggles create, expand, collapse, save, and reload correctly.
- [ ] Tables can be created and edited without corrupting surrounding content.
- [ ] Undo and redo work for text and structural operations.
- [ ] Rapid repeated actions do not crash the editor.

### Organization and media
- [ ] Nested groups can be created and navigated.
- [ ] Notes can be moved between groups.
- [ ] Group and note cover images persist.
- [ ] Tags filter the Notes/Ideas list correctly.
- [ ] Pin, archive, trash, and restore behave safely.
- [ ] Images can be inserted, resized, reordered, saved, and reloaded.
- [ ] Missing media does not crash the note.

### Import/export and persistence
- [ ] Markdown files can be imported.
- [ ] Supported formatting and tables survive import.
- [ ] Notes can be exported to Markdown.
- [ ] Exported images have valid references or are included in a packaged export.
- [ ] PDF export, if implemented, does not clip normal content.
- [ ] Edits survive leaving and reopening a note.
- [ ] Edits survive app backgrounding and process recreation.

### UI and scope
- [ ] Top bar respects system insets and no longer sits under the status bar.
- [ ] The old `Aa` control is replaced with page settings.
- [ ] Bottom toolbar is usable above the keyboard/navigation area.
- [ ] Every visible button has a working action or a clear disabled state.
- [ ] No unrelated app feature or navigation flow has been changed.

---

## 10. Where to look first on a device

1. Open a note that already has text: does it show, and does typing go where you expect?
2. Tap the gap between two paragraphs: does a new block appear there and take the caret?
3. Press Enter at the end of a paragraph: does a new block start and take focus?
4. Toolbar: bold with and without a selection; table; toggle; ⊕; ▣ (picture); PDF; MD; Import.
5. Undo twice after a table edit: does the table come back and does the caret stay near the change?
6. Leave the note and come back: is everything still there, and are pictures still showing?
