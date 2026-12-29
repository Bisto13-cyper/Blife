# Blife 0.54.0 — phone test checklist

For the owner, in order. The Notes/Ideas editor specification (Steps
1–7, 0.49.0), Round 15 (0.50.0) and the Notes Settings specification
(0.51.0: hierarchical settings, shared Color Picker, Todo defaults,
Ideas Done archive, page-state preservation) are compile- and
unit-tested but have not run on a real phone yet, so this pass is the
device proof — section 4 (the nine tap-to-write tests), section 9
(0.51.0) and the Definition-of-Done checklist at the end are the parts
that only a device can settle. Stop at the first failure, note the
step number, and keep the backup from step 0.

## 0. Before installing — backup first ⚠️

1. In the **currently installed** Blife: Settings → Backup → export a
   backup file somewhere safe (not only inside the app). This is the
   way back if anything below goes wrong.
2. Note your current version (Settings/About) — from 0.50.0 the new
   build migrates the database **v35 → v36** (page margin/image/
   alignment overrides, idea completion dates) on first open; older
   builds migrate through every step in between.
3. Install the 0.52.0 debug APK over the old one (same
   `com.blife_os.bisto.debug` package; do not uninstall first, or the
   data goes with it).

## 1. First open and migration

- [ ] App opens without a crash or a long freeze; Today shows your
      real tasks/habits.
- [ ] Notes, Ideas, Sheets, People, Projects, Roadmap all show your
      existing content with titles/covers intact.
- [ ] Settings shows version 0.52.0.

## 2. Notes editor (Phase 1–2)

- [ ] Open a note, type, select a word, apply bold/quote/brackets —
      selection and cursor behave; undo/redo work.
- [ ] Leave mid-edit, reopen: nothing lost. Switch pages and back:
      scroll/caret restored.
- [ ] Add an image and a file attachment; they show, size/align, and
      survive closing the app. A cover image shows in the listing.
- [ ] Create a group + subgroup, move a note in, search inside it.
- [ ] Export a note as Markdown and PDF; import the Markdown back as a
      new note and compare.
- [ ] Page swipe (edge drag) turns pages and never fights selecting
      text or scrolling; turn it off in settings and confirm.

## 3. Ideas (Phase 3)

- [ ] One-line capture from the Ideas shelf; open it — it promotes in
      place, same idea, now a full page on the same editor as Notes.
- [ ] Status/priority/tags/reminder from details; reminder actually
      notifies (allow notification permission if asked).
- [ ] List/grid/board views; search and filters.
- [ ] Copy an idea to Notes (idea stays), then move another (idea
      goes, note has the pages). Links made before the move now point
      at the note.

## 4. Tap-to-write — the nine tests (spec Section 4)

Use a note with at least three written blocks, one image or table, and
blank space below the last block. Repeat the first three in an idea.

- [ ] 1. Tap in the middle of existing text: the caret lands at the
      tapped word/offset, the keyboard shows, and no new block appears.
- [ ] 2. Tap in blank space above the first block: writing starts at
      the very beginning of the page, not at the end.
- [ ] 3. Tap in blank space between two blocks: writing starts
      between exactly those two blocks.
- [ ] 4. Tap in blank space below the last block: writing starts at
      the end of the page.
- [ ] 5. Open a brand-new empty page and tap anywhere on it: you can
      type immediately, keyboard up, no extra empty blocks pile up.
- [ ] 6. Tap blank space next to an already-empty block: that block
      takes the caret instead of a second empty block being created.
- [ ] 7. Tap an image, a table and an attachment: each reacts as an
      object (view/resize/edit/open); no text block is created and the
      caret does not jump.
- [ ] 8. Long-press to select text, drag the handles: selection works
      normally and the page never turns while text is selected.
- [ ] 9. Scroll a long page, then tap blank space: the page scrolls
      without moving the caret, and the tap still writes at the place
      you tapped (not offset by the scroll). The focused block stays
      visible above the keyboard and bottom toolbar.

## 5. Sheets models and types (Phase 4–5)

- [ ] Create a sheet from a global model; edit the model afterwards —
      the sheet does not change. Edit the sheet's local configuration —
      the model and other sheets do not change.
- [ ] Save a sheet as a new global model; saving under a taken name
      asks before replacing.
- [ ] Typed cells: date, select, checkbox, progress, rating, person;
      invalid values are refused visibly, not stored.
- [ ] Board/gallery/timeline views show the same rows; sorting and
      filtering do not change row order in the grid.
- [ ] A conditional rule (e.g. Status = Delayed → red row) reacts when
      the value changes; an exam mark above its maximum is refused.
- [ ] Image cells show the picture in grid and gallery.

## 6. BCSV / CSV (Phase 6)

- [ ] Export a sheet as `.bcsv`, import it back: preview first, choose
      create-new — types, rules, views, images and references survive.
- [ ] Import the same file again and merge: rows update by identity,
      no duplicates.
- [ ] Export CSV and open it in another spreadsheet app: plain table,
      computed values shown.
- [ ] Try importing a wrong/renamed file: refused with a clear reason,
      nothing written.

## 7. Relations, live vs snapshot (Phase 7 + 9)

- [ ] Link an idea to a person; open the person — the idea is listed
      there too. Tap a linked item — it opens.
- [ ] Long-press a sheet row handle: row Related opens; link the row
      to a project, then check the project's Related list.
- [ ] In a sheet, add a Live person cell and a Snapshot person cell;
      rename the person: live follows, snapshot keeps the old name.
- [ ] Delete a linked note: the other side no longer lists it, and
      snapshot cells still show their copied label.

## 8. Version history (Phase 8)

- [ ] Edit a note, leave, reopen: editor menu → Version history shows
      a saved version. Save one manually with a label; pin it.
- [ ] Change the note, restore the pinned version: content returns,
      and the pre-restore state was saved as its own version.
- [ ] Settings → Version history: usage is shown; run cleanup preview
      — pinned and newest versions are never listed for deletion.

## 9. Whole-app checks

- [ ] Export a fresh Backup v2, then restore it (preview first):
      notes/ideas/sheets/people/relations/history all come back.
- [ ] Turn on airplane mode: everything above still works offline.
- [ ] Arabic language + RTL: shelves, editor toolbar, sheets grid and
      dialogs read correctly; TalkBack labels the toolbar glyphs.
- [ ] A long note and a large sheet scroll without visible lag;
      typing in the grid does not stutter.
- [ ] Kill the app mid-edit and reopen; restart the phone and check
      reminders still fire.

## Definition of Done — Notes/Ideas editor spec (0.49.0)

Compile/unit side (done by the agent, not the phone): the shared
Notes/Ideas editor typechecks in the harness (one pre-existing
harness-only BlockPage error on an untouched line; the known
compose-plugin backend limit), the full pure test suite passes at
-Xmx320m, strings are at en/ar parity, and aapt2 resource compilation
is clean. Everything below is device-only proof and stays unchecked
until the owner runs it.

- [ ] Top bar below the status bar (no overlap with clock/camera),
      slim, with back, title, `current / total` page selector and gear;
      bottom toolbar editing-only, above the keyboard, clear of the
      navigation bar.
- [ ] Page selector: pill always reads the real current/total; list
      shows every page by number and title (Untitled Page when blank),
      current page marked; tap navigates; Go to Page accepts a valid
      number (Arabic-Indic digits too) and refuses invalid input
      without moving; add/rename/duplicate/move/delete per page, delete
      confirms and lands on a valid page.
- [ ] Tap-to-write: all nine tests in section 4 pass, in Notes and
      in Ideas.
- [ ] Page transitions slide in the direction of travel (next from
      the right/below, previous reversed) for swipe, selector and
      go-to-page; rapid double-swipe lands on the newest page with no
      blank/flash; animations off (system or Settings → General) makes
      changes instant.
- [ ] Bottom toolbar: heading Normal/H1/H2/H3, alignment
      Start/Center/End and text colour panels show the state in
      effect; colour touches only the selected words (same colour
      again removes it, Default clears it, no selection colours what
      you type next) and never recolours the block or page; undo/redo
      disabled states are honest and never apply to the wrong page
      after a switch; insert image lands at the caret.
- [ ] Settings: the gear opens a full-screen categorized page (not a
      popup); back returns to the exact page, caret and scroll with
      nothing unsaved lost; Notes-wide, Default Page Settings and
      Page Settings scopes are labelled and behave separately —
      changing defaults never rewrites a page that chose its own
      value, inherited vs overridden is shown per row, Reset page to
      defaults works; margin/line-spacing/toolbar-size/swipe changes
      take effect immediately.
- [ ] Overflow menu still reaches Pages, Add page, Attach, Export,
      Import, PDF, Related, Version history, Pin and Delete.
- [ ] Import/Export from settings: current-page Markdown and PDF,
      whole-document Markdown and PDF, Markdown import; the stated
      Markdown/PDF limits match what actually happens.
- [ ] Storage/Media numbers look real; clearing the cache asks
      first and removes only temporary files.
- [ ] Arabic + RTL: top bar, selector, settings categories and
      toolbar read correctly; Start alignment follows writing
      direction.
- [ ] No data loss: existing notes/ideas/pages/relations/history
      intact after install and after the settings pass; a fresh
      backup exports and restores.

## Round 15 final — 14 scenarios (0.50.0)

Editor stability, tables and page order (parts A+B), then idea faces,
unified settings and the Sheets toolbar (part C). No schema change in
0.50.0 (still v35); existing one-line and to-do ideas must open with
their data intact.

- [ ] 1. Markdown typing: type `# `, `- `, `- [ ] `, `> `, `**bold**`
      in a note and an idea — each converts as typed, caret stays where
      you were writing, Backspace at the marker reverts it, and a link
      typed/pasted opens on tap without moving the caret.
- [ ] 2. Table: insert a table, type in cells, add/remove a row and a
      column, leave and reopen — the grid, cell text and column widths
      survive; tapping a cell edits that cell only.
- [ ] 3. Page order: in the page overview, drag pages to reorder;
      swipe/selector order follows the new order; multi-select pages
      and delete/move them without losing the pages you kept.
- [ ] 4. Idea details stay inside: on the Ideas shelf (list, grid and
      board), in search results and on Home, cards show status but
      tapping it changes nothing, there is no Details button and no
      bulk Tag; long-press selection still moves/reorders/deletes.
      Opening the idea is the only way to edit status, priority,
      reminder, tags and related items — and all of those still work
      inside, in each of the three faces.
- [ ] 5. Related/person/project: from a person or project, a linked
      idea opens (viewing kept); its details cannot be edited from
      there. Inside the idea, Related still links/unlinks and opens.
- [ ] 6. One-line capture: + → One-line, type and Add three entries in
      a row without the dialog closing; each shows as a short saved
      entry, Done closes, and all three are on the shelf in the open
      group.
- [ ] 7. One-line face: open a one-line idea — compact entry only, no
      page/title/document controls, keyboard ready; edit the text,
      Save (or Done/back), reopen and the new text is there; "Add
      another" saves more entries beside it; Details → Open as full
      idea promotes the same idea to a page with its text intact.
- [ ] 8. Existing one-line ideas from before 0.50.0 open in the
      compact face (not promoted to a page) with title, group, tags,
      status and reminder unchanged.
- [ ] 9. To-do creation: + → To-do list opens an empty task list with
      the add field; add three tasks in a row (focus stays), name the
      list, leave and reopen — title and tasks are there.
- [ ] 10. To-do use: tap a checkbox — the task completes immediately
      (tick, strikethrough, progress count) with no editor opening;
      tap again to reopen it; tap task text to edit it; delete a task;
      Clear completed asks first and removes only completed tasks.
      Rows are comfortable, checkbox and text aligned, in Arabic/RTL
      too.
- [ ] 11. Existing to-do lists from before 0.50.0 (checklist pages)
      open in the task face with every task and tick intact; ticking
      one, then Details → Open as full idea, shows the same checklist
      on a page and it stays a full idea on reopen. A full idea with
      prose plus checklist lines still opens as a full idea.
- [ ] 12. Unified settings: app Settings hub and each section
      (Appearance/Looks, Themes, People, Features, History,
      Shortcuts, Crash), Notes/Ideas gear settings, tab style sheet,
      Sheets settings hub and in-sheet Sheet settings, and Idea
      details all show the same titled sections, card groups,
      dividers and row spacing/typography; every switch/chip/action
      still changes its real value, and Notes-wide vs default-page vs
      per-page scopes behave exactly as before (defaults never rewrite
      an overridden page).
- [ ] 13. Sheets toolbar: open a sheet with a long title — Exit,
      undo, redo, search, settings gear and overflow sit in one row
      beside the (ellipsised) title, nothing underneath or under the
      status bar; gear opens Sheet settings, overflow reaches Add
      column and Related, search/undo/redo work, grid content starts
      below the bar with room to scroll. On the Sheets shelf,
      long-press to select: count, add-to-group, copy, delete,
      settings gear and Exit are one compact row; Sheets settings and
      the model editor open full-screen with their top bar at the top,
      below the status bar, not under the profile strip.
- [ ] 14. Regression sweep: Notes and full Ideas open/edit/exit with
      gear settings and overflow as before; a sheet edits cells and
      exits cleanly; backup export then restore keeps one-line, to-do
      (ticks included) and full ideas, groups and relations; Arabic
      UI shows the new one-line/to-do/settings strings with no English
      leftovers.

## If something fails

Note the step, what you tapped, and what happened instead. Do not
uninstall — the exported backup from step 0 plus the installed data
are what make a fix verifiable. A screenshot of the exact screen helps
more than a description.

## 9. Notes Settings specification (0.51.0)

### Settings hierarchy + live-preview session
- [ ] Gear opens an Overview of categories (not every setting); search
      filters categories; each category opens its own page; back from a
      category returns to the Overview; long pages scroll clear of the
      status/navigation bars.
- [ ] Change several settings, then **Cancel**: everything returns to
      exactly how it was when settings opened. Change again, press
      **Done**: changes stay. Change again and press system Back: it
      asks before discarding.
- [ ] While settings are open, changes show immediately in the preview
      card (Appearance) and, after Done, on the page itself.

### Appearance scopes
- [ ] Scope switch This page / New pages / This document: a This-page
      colour changes only this page (other pages untouched); a New-pages
      colour reaches pages that never chose their own and never rewrites
      a page that did; inherited/overridden labels and per-setting reset
      behave.
- [ ] Text/page/margin colours via the picker; page background image
      fills without stretching, page colour returns when image removed;
      Font Style and Paper open as floating menus that overlay (content
      does not jump); text size block 12–20; line spacing exactly
      1.0/1.25/1.5/1.75/2.0; alignment incl. Justified on a paragraph.
- [ ] Save current as a Notes theme; preview, apply, rename, duplicate,
      delete (asks first); export themes, import them back. Apply a
      global theme to Notes only (app unchanged), then to the whole app.

### Shared Color Picker (everywhere)
- [ ] Open it from Notes text colour, toolbar colour, Todo text colour,
      a table colour, app Appearance, a sheet theme, a people tag, a
      group colour: same panel every time.
- [ ] Swatches/Spectrum tabs keep the selection; spectrum drag + hue
      slider; HEX and R/G/B fields stay in sync both ways; invalid HEX
      shows an error and keeps the last valid colour; Cancel records
      nothing, Done applies and only then the colour appears in
      Recently used; Save a named colour ("My Blue"), reuse it from
      another picker, rename and remove it; eyedropper offers colours
      already on screen and explains its limit; a low-contrast choice
      warns but is kept exactly.

### Look / Layout / Toolbar / General
- [ ] External colour/image sit behind the page, independent of page
      and margin colours; cover change/remove and icon show in listings.
- [ ] Page moving: Swipe turns pages and buttons are hidden; Buttons
      shows previous/next and swipe no longer turns; direction
      Right–Left vs Up–Down; margin slider 10–32 moves the page frame;
      transition Slide/Fade/None and Slow/Normal/Fast all feel as named.
- [ ] Toolbar: hide a tool (it is still listed, not deleted), drag
      tools into a new order (editor strip follows), toolbar colour,
      icon size, density, reset to default.
- [ ] Default template: a new page starts from it, existing pages
      unchanged. Confirm-before-delete off deletes without asking.
      Reset all Notes settings asks first and touches no writing.

### Todo defaults
- [ ] Change Todo defaults (marker shape, text colour, completed style,
      spacing, order, reminder preset); create a new to-do list — it
      uses them; an older list is unchanged until "Apply defaults to
      this list" (asks first). Reminder preset arms a real reminder.

### Ideas Done archive
- [ ] Move an idea to Done from its card menu and from Details: it
      leaves shelf/search/board; the Done entry (Ideas screen) and
      Ideas Settings both open the same archive with search, completed
      and created dates; Restore returns it intact to its old status;
      permanent delete asks first; nothing disappears on its own.
- [ ] Ideas that were Done before this build are in the archive.

### Table colour
- [ ] Table colour menu: background/header/borders/text each change
      only their target; content, widths and editing survive; colours
      persist after leaving and reopening; clear returns the theme look.

### Page navigation / state preservation (spec §8)
- [ ] A → B → A by swipe and by buttons: no pause, flash, blank frame
      or replayed entrance animation on return; scroll and caret are
      where you left them; edits made before leaving are still there.
- [ ] Repeat with image/table pages and rapid repeated page changes:
      no flicker, no stale page, no duplicated animation.


## 10. Settings ownership, toolbars, lists, Back (0.52.0)

- [ ] Page settings (gear inside a note/idea) no longer contain
      To-do or Done. To-do settings open from the gear inside a
      to-do list itself; Done is in Ideas general settings (gear on
      the Ideas tab) and opens the same archive.
- [ ] Notes/Ideas tab gear: general settings with scope label
      (Notes/Ideas default); page/background/margin/text/external
      colours, paper, alignment, text size apply to pages that
      never overrode them; a page with its own override keeps it,
      and "Use section default" in that page returns it to inheriting.
- [ ] Top toolbar colour changes only the top bar (back/title/gear
      stay readable); bottom toolbar colour changes only the bottom
      editing bar surface, not the page behind it. Previews in
      Toolbar settings match the real bars.
- [ ] Colour picker spectrum + hue: press, hold and drag
      continuously — value and preview follow the finger, no
      repeated taps, no jump on grab. Custom colour entry exists
      in page-background swatches and Roadmap appearance too.
- [ ] Uppercase list A. B. C. … continues D. E. … Z. (not Roman);
      lowercase a.–z. and Arabic أ. ب. ج. unchanged; Roman
      I. II. III. still Roman.
- [ ] Toggle `>` marker: tap the marker itself to expand/collapse
      (rotates), nested levels indent progressively, collapsing a
      parent hides all descendants, expanding restores them.
- [ ] Back: dialog/popup closes first; inner screen returns to its
      parent; on a non-main tab Back returns to the first/main tab;
      on the main tab Back shows Stay/Exit — Stay (or Back on the
      dialog) keeps the app open, Exit closes. Edge swipe behaves
      the same. Keyboard-open Back only hides the keyboard.

## 11. Settings structure and editor corrections (0.53.0)

Backup first, install over 0.52.0 (no schema change).

- [ ] Notes tab gear opens "Notes settings", Ideas tab gear opens
      "Ideas settings" — separate stores: change page/margin/top/
      bottom/external colours in Ideas, confirm Notes unchanged
      (and vice versa). Existing values carried into both.
- [ ] Ideas general settings contain default To-do settings + Done;
      Notes general contains neither; To-do settings still open
      from inside a to-do list; page settings contain no To-do/Done.
- [ ] Appearance group contains Margin Colour and Top Toolbar
      Colour; top colour changes only the top bar, bottom only the
      bottom bar, margin/page independent.
- [ ] Editing a page appearance setting opens the centred scope
      popup (This page only / All pages in this document / New
      pages); Cancel applies nothing; each scope affects exactly
      its target.
- [ ] Saved Themes popup (centred): filter by category, create/
      rename/delete category, move theme, save/apply/rename/
      duplicate/delete/export/import; apply asks scope; themes
      visible from both Notes and Ideas.
- [ ] Search finds settings by text; Filter (funnel) narrows by
      criteria — distinct controls in section and page settings.
- [ ] Table colour opens a floated list anchored to the control;
      preset applies to that target only; Custom colour opens the
      shared picker.
- [ ] Toggle heading aligns with the sibling above it; content one
      level deeper; nested deeper again. Enter inside content adds
      a line inside; Enter again on the empty line exits outside.
- [ ] Divider inside a multi-line block is one continuous rule;
      selecting it and Backspace/Delete removes the whole divider
      in one action, surrounding text preserved, no blank line.

## 12. Advanced Editor Upgrade — Reading Mood + integration (0.54.0)

Backup first, install over 0.53.1 (no schema change, still v36;
debug 0.54.0/vc61). Covers Phases 1–5 acceptance on device: slash
commands and @-mentions (§11 settings), Smart Colors and table
colours, contextual object editing, and Reading Mood. Settings groups
to confirm in the editor gear, in order: Commands & mentions (Slash
commands + Mentions groups), Interactions, Reading Mood, Smart
Colors & Tables (Smart Colors, Saved palettes, Tables, Saved table
styles groups). The last two are new in the gear; Smart Colors &
Tables is the same section as app Settings → Smart Colors.

### Reading Mood

- [ ] A "Reading" pill sits in the top bar next to the page
      selector. Tapping it hides ALL editing UI: title field, page
      selector, gear, overflow, tags, bottom formatting toolbar and
      panels, slash/mention menus, save indicator, page buttons.
      Only "Back to editing" (top bar) remains, plus the page
      content exactly as laid out (paper, colours, images, tables,
      dividers, toggle chevrons, @kind chips).
- [ ] Reading is genuinely read-only: tapping text shows no
      keyboard and places no caret; long-press selects text (copy
      works) but never opens table/image tools; tapping a toggle
      chevron, divider, mention chip, attachment or missing-image
      placeholder does nothing; no object menu buttons anywhere.
- [ ] Scrolling works through the whole page. Page-turn swipe does
      NOT turn or create a page while reading (exit first).
- [ ] Select text while reading: Highlight / Remove highlight appear
      in the top bar with the default colour dot. Highlight paints
      the selection in that colour, underlined — visibly different
      from the document's own ==highlight==. Remove highlight on an
      overlapping selection removes only the overlapped part.
- [ ] Temporary highlights are session-only: exit and re-enter
      reading — they are gone. They never appear in the document,
      in undo history (undo after reading undoes the last real
      edit), in export, or after an app restart.
- [ ] Known limit to confirm, not a bug: temporary highlighting
      works on text blocks. Table cell text can be read but not
      temp-highlighted; a highlight over a mention chip paints the
      chip's visible words.
- [ ] Exit restores the editor exactly: same page, same scroll
      position, same caret/selection as before entering, formatting
      toolbar back, keyboard stays down until you tap to write.
      Android Back while reading also returns to editing (it does
      not leave the document).
- [ ] Settings → gear → Reading Mood: turn Reading Mood off — the
      Reading pill disappears from the top bar. Turn temporary
      highlighting off — no Highlight actions while reading.
      Default highlight colour opens the shared colour picker;
      a new colour applies to the next highlight. Cancel in
      settings restores all three; Done keeps them. Notes and
      Ideas keep separate Reading Mood settings.
- [ ] Ideas editor: same Reading pill, same behaviour, its own
      settings.

### Integration regression pass (Phases 1–4)

- [ ] Old document (written before 0.54.0, no @-mentions, plain
      pipe table): opens unchanged, table renders with default
      colours, reading it changes nothing.
- [ ] Slash menu: `/` at a word start opens it, typing filters,
      picking runs the command and restores the caret; `/` inside
      a URL/email/table cell does not open it. Back closes it.
- [ ] Mentions: `@` offers sections then items; inserted reference
      shows the @kind chip plus its card; tapping the card previews
      and Open Original works; deleting part of a token deletes it
      whole. A reference to a deleted item shows unavailable.
- [ ] Smart Colors: picker suggestions/contrast warnings follow
      their switches; palettes create/edit/import/export; default
      palette applies. Table colours: default style, saved styles,
      per-table colours all still apply to the right target only.
- [ ] Contextual editing: long-press a table/image shows only its
      toolbar; normal tap never opens it; tap outside / scroll /
      typing dismiss per Interactions settings; with long-press
      off, the menu button still opens the same tools.
- [ ] Settings session: change one value in each group (Commands,
      Mentions, Interactions, Reading Mood, Smart Colors switches,
      default table style), Cancel — all restored. Palettes and
      saved table styles are content: they change immediately and
      Cancel does not undo them (the category says so).
- [ ] Backup: whole-app backup/restore keeps palettes, saved table
      styles, smart-colour switches, default palette/table style,
      command/mention, interaction and Reading Mood settings, and
      documents with their @-references. Notes-settings
      backup/restore and scoped reset carry the settings (incl.
      Reading Mood) but never delete palettes or saved table
      styles. Temporary highlights are in no backup, by design.
- [ ] Offline: aeroplane mode — everything above still works; the
      app asks for no network permission.
- [ ] Arabic UI: Reading pill, Back to editing, Highlight actions
      and the Reading Mood / Smart Colors & Tables settings all
      read correctly in Arabic and RTL; English likewise.
