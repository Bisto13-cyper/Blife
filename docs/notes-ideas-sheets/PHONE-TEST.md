# Blife 0.47.0 — phone test checklist

For the owner, in order. Nothing in Phases 1–9 (0.39.0–0.47.0) has run
on a real phone yet, so this pass is the device proof. Stop at the
first failure, note the step number, and keep the backup from step 1.

## 0. Before installing — backup first ⚠️

1. In the **currently installed** Blife: Settings → Backup → export a
   backup file somewhere safe (not only inside the app). This is the
   way back if anything below goes wrong.
2. Note your current version (Settings/About) — if it is 0.38.1, the
   new build migrates the database **v28 → v34** on first open.
3. Install the 0.47.0 debug APK over the old one (same
   `com.blife_os.bisto.debug` package; do not uninstall first, or the
   data goes with it).

## 1. First open and migration

- [ ] App opens without a crash or a long freeze; Today shows your
      real tasks/habits.
- [ ] Notes, Ideas, Sheets, People, Projects, Roadmap all show your
      existing content with titles/covers intact.
- [ ] Settings shows version 0.47.0.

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

## 4. Sheets models and types (Phase 4–5)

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

## 5. BCSV / CSV (Phase 6)

- [ ] Export a sheet as `.bcsv`, import it back: preview first, choose
      create-new — types, rules, views, images and references survive.
- [ ] Import the same file again and merge: rows update by identity,
      no duplicates.
- [ ] Export CSV and open it in another spreadsheet app: plain table,
      computed values shown.
- [ ] Try importing a wrong/renamed file: refused with a clear reason,
      nothing written.

## 6. Relations, live vs snapshot (Phase 7 + 9)

- [ ] Link an idea to a person; open the person — the idea is listed
      there too. Tap a linked item — it opens.
- [ ] Long-press a sheet row handle: row Related opens; link the row
      to a project, then check the project's Related list.
- [ ] In a sheet, add a Live person cell and a Snapshot person cell;
      rename the person: live follows, snapshot keeps the old name.
- [ ] Delete a linked note: the other side no longer lists it, and
      snapshot cells still show their copied label.

## 7. Version history (Phase 8)

- [ ] Edit a note, leave, reopen: editor menu → Version history shows
      a saved version. Save one manually with a label; pin it.
- [ ] Change the note, restore the pinned version: content returns,
      and the pre-restore state was saved as its own version.
- [ ] Settings → Version history: usage is shown; run cleanup preview
      — pinned and newest versions are never listed for deletion.

## 8. Whole-app checks

- [ ] Export a fresh Backup v2, then restore it (preview first):
      notes/ideas/sheets/people/relations/history all come back.
- [ ] Turn on airplane mode: everything above still works offline.
- [ ] Arabic language + RTL: shelves, editor toolbar, sheets grid and
      dialogs read correctly; TalkBack labels the toolbar glyphs.
- [ ] A long note and a large sheet scroll without visible lag;
      typing in the grid does not stutter.
- [ ] Kill the app mid-edit and reopen; restart the phone and check
      reminders still fire.

## If something fails

Note the step, what you tapped, and what happened instead. Do not
uninstall — the exported backup from step 0 plus the installed data
are what make a fix verifiable. A screenshot of the exact screen helps
more than a description.
