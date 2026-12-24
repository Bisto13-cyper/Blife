# Blife 0.29.0 (versionCode 30) — Sheets v2

Source only. No APK in this zip; your signing key differs from the one used here.
Debug version line: `0.29.0` / `versionCode 30`. Release line untouched at `0.1` / `1`.
This zip is cumulative: it contains everything up to and including the Notes/Ideas editor work of
0.28.0 plus this batch.

---

## 1. How this was verified

Run on the exact source in this zip, on a Linux box with the Android SDK and JDK 17, one CPU, no
device and no emulator:

| Check | Command | Result |
| --- | --- | --- |
| Compile | `./gradlew :app:compileDebugKotlin` | BUILD SUCCESSFUL |
| Unit tests | `./gradlew :app:testDebugUnitTest` | 481 tests, 0 failures |
| Lint | `./gradlew lintDebug` (the workflow's own task, project config) | BUILD SUCCESSFUL, **0 errors**, 65 warnings, 14 information |
| Assemble | `./gradlew :app:assembleDebug` | BUILD SUCCESSFUL, `versionCode 30`, `versionName 0.29.0` |

Lint takes about two and a half minutes here and only finishes when it is started detached and left
to run; started in the foreground it is killed by the per-command limit. That is an environment
limit, not a code problem, and the report this table refers to was produced by the same task your
`check.yml` runs.

**Nothing in this batch has been seen running.** Every screen here is compiled, and the logic
underneath it is unit-tested, but not one of these screens has been looked at on a device.

---

## 2. Added files

Paths are relative to the project root (the folder containing `app/`).

| Path | What it does |
| --- | --- |
| `app/src/main/java/com/blife_os/bisto/core/SheetTheme.kt` | The four colours a table is painted with (ground, ink, header, computed), each optional so it can follow the app, plus encoding, saved themes, name checks and resolving to actual colours. |
| `app/src/main/java/com/blife_os/bisto/core/SpecialRows.kt` | The special rows (Sum, Average, Count, Percent, Formula) and, in the same file, `Formula`: the arithmetic engine, the live checker that names what is wrong, and the three Percent readings. |
| `app/src/main/java/com/blife_os/bisto/core/FormulaHelp.kt` | The single source for the slash menu and the help page: the functions, their signatures, examples and explanations, plus the suggestion and replacement logic. |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/SheetThemeEditor.kt` | The four-colour editor, used identically in the global Sheets settings and in a single sheet's settings. |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/SheetSettingsScreen.kt` | The Sheets settings hub: Models, Themes, Import/Export, Groups, one section open at a time. |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/ModelEditorScreen.kt` | The model opened as a model: name, description, columns with their kind and rule, special rows with the columns they read, a live-validated formula field with its slash menu, the appearance, and throwaway random preview data. The column list, the special-row list and the preview table scroll sideways, and the add-column button stops at the cap and shows the count against it (`7/20`). |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/FormulaHelpDialog.kt` | The help page for writing formulas. |
| `app/src/test/java/com/blife_os/bisto/core/SheetNestingTest.kt` | 8 tests: levels, path, subtree, refusing a group inside its own child, per-sibling names. |
| `app/src/test/java/com/blife_os/bisto/core/SheetThemeTest.kt` | 9 tests: empty theme follows the app, readable ink on a chosen ground, storage round-trip, saved themes, duplicate names. |
| `app/src/test/java/com/blife_os/bisto/core/SpecialRowsTest.kt` | 10 tests: each kind, multi-column rows, nothing-to-read draws nothing, formula arithmetic, and that a formula can only do arithmetic. |
| `app/src/test/java/com/blife_os/bisto/core/BcsvV2Test.kt` | 6 tests: conditions survive the file, description/special rows/theme survive, version 1 files still read, a future version is refused by number. |
| `app/src/test/java/com/blife_os/bisto/core/WideModelTest.kt` | 5 tests for the raised column cap: 20 columns are allowed, a 12-column model and a 20-column model each survive the model file with their kinds and rules, the sheet's column list keeps all 20 in order, and a special row can point at a column past the old cap of 8. |
| `app/src/test/java/com/blife_os/bisto/core/FormulaHelpTest.kt` | 6 tests: the slash menu offers columns then functions, narrows, replaces the right range, and every example in the help is itself a valid formula. |

---

## 3. Modified files

| Path | What changed |
| --- | --- |
| `app/build.gradle.kts` | Debug version to `0.29.0` / `30`. |
| `app/src/main/java/com/blife_os/bisto/data/entity/SheetEntities.kt` | `SheetGroupEntity.parentId` (nested groups); `SheetEntity.themeJson`; `SheetModelEntity.description`, `specialRowsJson`, `themeJson`. |
| `app/src/main/java/com/blife_os/bisto/data/BlifeDatabase.kt` | Version 18 → 21 (three migrations below). |
| `app/src/main/java/com/blife_os/bisto/data/Migrations.kt` | `MIGRATION_18_19`, `MIGRATION_19_20`, `MIGRATION_20_21`, all added to `ALL`. |
| `app/src/main/java/com/blife_os/bisto/data/dao/SheetDaos.kt` | `moveSheets`, `moveChildren` (deleting a group promotes its contents), `SheetModelDao.update`, and `SheetRowDao.restore` (insert-or-replace, which is what makes undo-after-delete real). |
| `app/src/main/java/com/blife_os/bisto/data/prefs/Preferences.kt` | The saved sheet themes and the default theme for new tables. |
| `app/src/main/java/com/blife_os/bisto/core/SheetGroups.kt` | Nesting: `GroupRef`, `children`, `path`, `subtree`, `canMove`, `nameProblemAmong`, `level()`. The old flat `arrange()` is still there because the older tests use it. |
| `app/src/main/java/com/blife_os/bisto/core/SheetExchange.kt` | BCSV version 2: full column data, `schemaVersion`, `description`, `specialRows`, theme; reads versions 1 and 2; accepts `kind` and `type`. |
| `app/src/main/java/com/blife_os/bisto/core/SheetModels.kt` | A model carries `description`, `specialRows` and `theme`; `MAX_COLUMNS` is raised from 8 to 20. |
| `app/src/main/java/com/blife_os/bisto/core/SheetSkin.kt` | `computedGround` and `skinFor(theme, tint, ...)`: a sheet with a theme uses it, a sheet without one keeps its old tint. |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/SheetsViewModel.kt` | `createGroup(name, parentId)`, `moveGroup`, `moveManyToGroup`, `duplicate`/`duplicateMany`, `deleteMany`, `saveModel`, and the theme accessors. |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/SheetEditorViewModel.kt` | `setTheme`, `saveThemeAs`, `deleteTheme`, model save carrying the new fields, and undo now restores deleted rows instead of updating rows that are gone. |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/SheetsScreen.kt` | The shelf: entering groups, breadcrumb, the top selection bar with four actions, the group picker, the group picker in the new-sheet dialog, the settings hub, and the model editor opened from it. |
| `app/src/main/java/com/blife_os/bisto/ui/sheets/SheetEditorScreen.kt` | Themes in the sheet settings; the grab handle with live swap, highlight and edge scroll; double tap reveals delete; the "Row N deleted" line with Undo. |
| `app/src/main/res/values/strings.xml`, `values-ar/strings.xml` | All new strings, both files at 883 keys. |

---

## 4. Migrations added by this batch

All three are additive. No column is dropped, no table is rewritten, and no existing value changes.

| Migration | What it does |
| --- | --- |
| `18 → 19` | `ALTER TABLE sheet_groups ADD COLUMN parentId INTEGER NOT NULL DEFAULT 0`. Every existing group becomes a group on the shelf itself. |
| `19 → 20` | `ALTER TABLE sheets ADD COLUMN themeJson TEXT NOT NULL DEFAULT ''`. Every existing sheet keeps the tint it already had, so nothing changes appearance. |
| `20 → 21` | `sheet_models` gains `description`, `specialRowsJson`, `themeJson`, all `NOT NULL DEFAULT ''`. Models saved since 0.23 keep working and simply have none of the three. |

These sit on top of the Notes batch's `16 → 17` (pages) and `17 → 18` (blocks); the database is now
at version 21 and all five run in order on an old file.

---

## 5. Decisions taken on your instruction

1. **Group names are unique among siblings only**, so "Term 1" can exist inside two subjects.
2. **Special rows are separate from column footers.** Footers keep working exactly as they were; a
   special row is a new thing under the grid, and the fourth theme colour covers both the footers
   and the special rows.
3. **Themes are separate from the app's themes.** `tint` is untouched; a sheet with no theme keeps
   its old look.
4. **BCSV is version 2** with the full conditions, description and schemaVersion, still reading
   version 1, and both `kind` and `type` are accepted.
5. **Percent has three readings**: percent of the column total (each column's part of the whole
   table), percent of the column maximum (the column against what it could have held), and the
   share-of-everything-it-reads reading. Default is the column total.
6. **The deleted-row line is translated** in both languages; function names in formulas stay English.
7. **Lint does not analyse the unit-test sources** (`checkTestSources = false`), a deliberate build
   change that also makes CI cheaper. It is unchanged from the previous batch.

---

## 6. Incomplete or partial, honestly

1. **Twenty columns is a hard stop, not a limit you can walk past.** `MAX_COLUMNS` is now 20 and the
   model editor and the sheet grid both scroll sideways to reach them, but the button refuses a
   twenty-first column. Widening it again is a one-line change plus a test.
2. **A 20-column sheet has not been looked at on a device.** The header row and the body share one
   scroll state, so they cannot drift apart, and the sideways scrolling is in place; whether twenty
   columns stay usable on a phone screen is exactly the kind of thing that has to be seen.
3. **No random-data preview beyond the model screen**, and no way to turn preview data into rows;
   that is deliberate, since a model never stores rows.
4. **Import/Export in the hub is import only.** Exporting a single table stays in that table's
   settings; there is no "export everything".
5. **The old models bottom sheet is still in `SheetsScreen.kt`, unused.** It is dead code kept for
   now; it should be deleted when the model system settles.
6. **The group picker inside the new-sheet dialog** opens the same picker component on top of the
   dialog rather than a separate screen. It should work; it is the first thing to look at.
7. **The slash menu follows the caret**, but it assumes the typed text between the slash and the
   caret has no space in it; a column name with a space works, a half-typed phrase does not.
8. **Row dragging** uses the sheet's fixed 44dp row height to decide when the finger has passed a
   row. If a row ever renders taller, the drag will move faster than the finger. Edge scrolling
   steps a row at a time rather than ramping.
9. **Nothing has been seen running**, in this batch or the previous one.

---

## 7. Device test checklist

### Groups
- [ ] A group opens when its name is tapped; the chevron folds it in place instead.
- [ ] The breadcrumb shows the path and the back step goes up one level.
- [ ] A group can be made inside a group, and another inside that, with no limit.
- [ ] Two groups in different parents can share a name; two siblings cannot.
- [ ] Deleting a group asks first, and its sheets and child groups move up rather than disappearing.
- [ ] A sheet can be created into a group from the new-sheet dialog.

### Selection bar
- [ ] Long press selects; the bar appears at the top.
- [ ] Add to group moves the selection, listing every group by its full path.
- [ ] The gear opens the bulk settings; delete asks with a count; copy makes copies named "X copy".
- [ ] The back arrow clears the selection.

### Settings hub
- [ ] The gear on the Sheets tab opens the hub, not the old models sheet.
- [ ] Models: built-in ones are not editable, saved ones open the model editor, export and delete work, import works.
- [ ] Themes: the default theme changes the colours of a new table.
- [ ] Groups: every group is listed by path, and rename/delete/create work.

### Themes
- [ ] Four colours, each with "like the app" that clears it.
- [ ] A chosen ground gets readable text; the header and the computed area are distinguishable.
- [ ] A theme saved by name appears in the list and can be applied to another sheet.
- [ ] A sheet with no theme looks exactly as it did before this version.

### Model editor
- [ ] Columns can be added, renamed, given a kind and a rule, and removed, up to 20; the count reads `n/20` and the list scrolls sideways once it overflows.
- [ ] A sheet with 12 or 20 columns scrolls sideways with the header row staying lined up over its columns.
- [ ] A special row can be added, given a kind, and pointed at more than one column.
- [ ] A formula shows the real complaint while typing: unknown column, missing bracket, unknown function.
- [ ] Typing a slash lists columns and functions, and picks land where the caret is, including mid-formula.
- [ ] The help page explains every function and its examples are valid.
- [ ] Random preview shows made-up rows and the special rows worked out; it is gone after leaving the screen.
- [ ] Saving writes the model; reopening it shows everything that was saved.

### Export / import
- [ ] Exporting a model writes a file that says `#BLIFE-BCSV 2` and imports back as a model, not a sheet.
- [ ] A file from an older version still imports.
- [ ] A file from a newer version is refused and says which version it was.

### Rows
- [ ] Dragging the handle swaps rows live and highlights the row under the finger.
- [ ] Dragging past the top or bottom scrolls the list.
- [ ] A double tap shows delete; a single tap and a drag do not.
- [ ] Deleting shows "Row N deleted" with Undo, and Undo brings the row back, still there after leaving and reopening the sheet.
