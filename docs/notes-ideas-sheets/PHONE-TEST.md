# Blife 0.49.0 — phone test checklist

For the owner, in order. The Notes/Ideas editor specification (Steps
1–7, 0.49.0) is compile- and unit-tested but has not run on a real
phone yet, so this pass is the device proof — section 4 (the nine
tap-to-write tests) and the Definition-of-Done checklist at the end are
the parts that only a device can settle. Stop at the first failure,
note the step number, and keep the backup from step 0.

## 0. Before installing — backup first ⚠️

1. In the **currently installed** Blife: Settings → Backup → export a
   backup file somewhere safe (not only inside the app). This is the
   way back if anything below goes wrong.
2. Note your current version (Settings/About) — from 0.48.1 the new
   build migrates the database **v34 → v35** (page titles) on first
   open; from 0.38.1 it migrates **v28 → v35**.
3. Install the 0.49.0 debug APK over the old one (same
   `com.blife_os.bisto.debug` package; do not uninstall first, or the
   data goes with it).

## 1. First open and migration

- [ ] App opens without a crash or a long freeze; Today shows your
      real tasks/habits.
- [ ] Notes, Ideas, Sheets, People, Projects, Roadmap all show your
      existing content with titles/covers intact.
- [ ] Settings shows version 0.49.0.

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

## If something fails

Note the step, what you tapped, and what happened instead. Do not
uninstall — the exported backup from step 0 plus the installed data
are what make a fix verifiable. A screenshot of the exact screen helps
more than a description.
