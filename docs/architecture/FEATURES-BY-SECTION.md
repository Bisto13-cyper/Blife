# Blife — Features by Section

> Design inventory, not implementation. Per section, features are split
> into **Implemented** (verified in code at HEAD `957604b`),
> **Improvements** (to existing features), **New** (completely new),
> and **Suggestions needing approval**. Provenance: **[U]** = requested
> by the owner in a spec/message on record; **[P]** = proposed here,
> not owner-requested. Nothing from the owner's specs is silently
> removed, merged, or reinterpreted; deferred-by-spec items
> (Tasks/Roadmap redesign, online sync/accounts, code editor in Notes)
> stay excluded and are listed as such. Cross-cutting directions the
> owner named for this stage — adaptive interface, Main Tab/navigation
> customization, unified Settings, shared Engines — appear once in
> §0 and are referenced per section instead of repeated.

## 0. Cross-cutting (all sections)

- **Implemented**: offline-first, no INTERNET; en/ar + RTL; stable UUID
  identity; relations + @mentions; backup v2; shared colour picker;
  Back hierarchy with Stay/Exit; core-icons-only UI.
- **Improvements [U]**: unified Settings registry + Search/Filter on
  every settings surface (SETTINGS-SYSTEM.md); global search covering
  all kinds with working navigation (today 6 kinds, only tasks open);
  notification tap opens the item; transfer catalog honesty.
- **New [U]**: Main Tab customization (choose/order/start tab);
  adaptive shell (bottom tabs → rail → rail+sidebar by width);
  section registry driving tabs/sidebar/Blocks.
- **Suggestions [P]**: scheduled local backup to SAF folder; app-wide
  lock; home-screen widgets (backlog since 0.47 roadmap, still needs
  explicit approval); share-target/deep links (changes manifest
  surface — approval).

---

## 1. Tasks / Today (`ui/today`, `ui/task`)

- **Implemented**: Today list (overdue/featured/appointments/tasks/
  habits/tomorrow), quick-capture NL parser EN+Arabic (date/time/#tag/
  !priority), One Thing pin, move-to-tomorrow, close-my-day, copy-day,
  7-day curve, Why-not-today after 3 deferrals; editor with kind
  task/habit/cycle, recurrence, cycle steps with per-step lists,
  checklist, reminder; rollover/materialisation workers.
- **Improvements**: [P] local search in Tasks (none today); [P] Related
  Items section for tasks (kind reserved, unused); [P] reminder sweep
  delivers past-due task reminders and restore re-arms them (bug-class
  fixes, ENGINES §4); [P] snooze/complete notification actions.
- **New**: none owner-requested. Tasks redesign is **deferred by spec**
  — not proposed here.
- **Approval**: notification actions + exact-alarm permission cost.

## 2. Habits (`ui/habits`)

- **Implemented**: habit list, streak/best/30-day adherence, daily/
  weekly schedules, materialisation into Today, missed policy.
- **Improvements**: [P] habit detail history view; [P] relations/
  mentions for habits (needs stableId audit first).
- **New / Approval**: none requested.

## 3. Ideas (`ui/ideas`) — includes Goals, To-do, Done

- **Implemented**: group/subgroup shelf, hand order, board by status,
  filters/tags, Done archive (never auto-deleted, restore to pre-Done
  status), three faces (one-line, to-do with own settings + defaults
  snapshot, full document on shared editor), details (status/priority/
  kind/reminder/dates/related), promote, convert to note copy/move;
  Goals + milestones route; Ideas settings separate store + title
  "Ideas settings", holds To-do defaults + Done.
- **Improvements**: [P] board drag-and-drop (known partial); [P] drag-
  reorder accessibility custom action; [P] goals Related Items +
  mentionable goals (stableId exists? verify before promising).
- **New**: none beyond §0. **Approval**: board DnD interaction model.

## 4. Notes (`ui/notes`) — includes Quick-notes Inbox

- **Implemented**: group shelf, pin/hand order/sorts; shared block
  editor (multi-page, Page Selector, slash commands ×24 + /help,
  @mentions inline live titles, tables merge/widths/colours/presets,
  image crop, attachments, toggles nested, divider object, ink/Smart
  Colors/palettes, Reading Mood + session highlights, long-press
  contextual editing, undo incl. style changes); section/document/page
  settings with three-scope popup; saved themes + user categories
  (global); MD/PDF/folder/group/all export, MD import; per-document
  version history; Inbox convert→task/idea/project.
- **Improvements**: [P] table colours inside toggle bodies in MD export
  (known limit); [P] PDF export carrying block data (colours/merge/
  crop absent today); [P] eyedropper beyond in-use colours needs
  MediaProjection — **not proposed** without explicit approval.
- **New**: none owner-requested; code editor/blocks remain **excluded
  by spec**. **Approval**: PDF fidelity scope.

## 5. Sheets (`ui/sheets`)

- **Implemented**: shelf + nested groups, models/templates + editor,
  grid (frozen header, drag reorder, in-sheet search), types
  Simple/Exames/Ber/Weighted, computed columns + formulas, 22 typed
  cells (person/relation/file/image/formula/…), special rows,
  conditional rules, views (grid/board/gallery/timeline, sort/filter/
  group), themes/tints, per-sheet version history, BCSV v3 + CSV
  import/export with preview/conflict.
- **Improvements**: [P] global-search indexing of sheets (deep search
  exists locally); [P] sheet-model mentionable/related (kind reserved).
- **New / Approval**: none requested.

## 6. Works / Projects (`ui/projects`)

- **Implemented**: shelf (status, cover), detail with steps, members
  (people), project notes (legacy Markdown), Related Items.
- **Improvements**: [P] project notes on shared document engine
  (migration of legacy Markdown — data-touching, approval);
  [P] local search; [P] steps as tasks via relations.
- **Approval**: legacy-notes migration approach.

## 7. People + Profile (`ui/people`, `ui/profile`, `ui/pets`)

- **Implemented**: people book (photo, emoji clouds, relationship tags
  with colours, age, per-person debt totals, roadmap links), person
  page = profile layout + tags + related; own Profile + Hijri + pets.
- **Improvements**: [P] people list local search (picker search exists);
  [P] unsaved person draft preserved when following a related link
  (known partial).
- **New / Approval**: none requested.

## 8. Roadmap (`ui/roadmap`)

- **Implemented**: map shelf; block map (sizes, arrows, AND/OR edges,
  fill styles, medals, checkpoints/containers); block lines (text/
  todo/required/counter/percent/result/sheet/note/photo) with weights,
  per-line mini-sheet + note; people linking + per-person share;
  appearance, stats, work mode; `.blr` export/import; mentionable
  (stableId since 0.55).
- **Improvements**: [P] Related Items section on roadmaps/blocks;
  [P] local search. Roadmap redesign **deferred by spec**.
- **Approval**: none beyond §0.

## 9. Connect / Transfer (`ui/connect`, `connect/`)

- **Implemented**: Bluetooth Classic peer transfer, 6-digit code, dual
  approval, CRC32, conflict policies in engine; catalog Notes/Ideas/
  Persons/Roadmaps supported, Themes/Other disabled.
- **Improvements [P, bug-class]**: child selections honoured or
  checkboxes removed; notes/ideas payloads carry pages/blocks/groups/
  attachments or UI labels them partial; roadmap import honours chosen
  policy instead of hardcoded copy; vault not selectable until an
  encrypted send exists (today selectable, never sent — misleading).
- **New**: [P] Themes transfer (catalog placeholder exists).
- **Approval**: vault-over-Bluetooth ever, or never.

## 10. Side rooms: Memorization, Ranking, Important, Debts

- **Implemented**: mem groups→cards with %; rank groups→scored rows +
  pros/cons auto-order; important cards with recognition (dial/mail/
  open links); debts both directions per person with net/running totals.
- **Improvements**: [P] local search in each; [P] relations/mentions
  for debts/important cards (stableId audit first).
- **New / Approval**: none requested.

## 11. Life tracking: Sleep, Expenses, Time, Pomodoro, Achievements, Review, Insights

- **Implemented**: sleep log + 7/30-day chart; expenses with budget
  pots/categories; time sessions linked to task/project; Pomodoro
  logging into time entries; achievements optionally project-linked;
  daily review + close day; Insights heatmap/week stats + whole-app
  backup UI.
- **Improvements**: [P] backup UI moves/duplicates into Settings →
  Data (discoverability; Insights keeps stats) — approval, since it
  moves a known location; [P] local search where lists grow.
- **New**: subscriptions/renewal reminders and shopping lists were
  listed as deliberately-not-built in the 0.47 roadmap — **not**
  proposed without owner reopening. Energy-based planning excluded
  by plan.
- **Approval**: backup UI placement.

## 12. Vault (`ui/vault`, `core/vault`, `data/vault`)

- **Implemented**: biometric/device-credential gate, FLAG_SECURE,
  auto-lock (ON_STOP + 3 min idle), clipboard clear 30 s, generator
  with entropy, AES-256-GCM entries, passphrase export.
- **Improvements [P]**: **import UI** for the existing export format;
  backup screen warning (vault moves by passphrase, not whole-app
  backup); search already exists post-unlock.
- **New [P]**: app-wide lock reusing vault gate; auth-bound Keystore
  key. **Approval**: both change unlock behaviour — owner decision.

## 13. Settings / Themes / Appearance (`ui/settings`, `ui/theme`)

- **Implemented**: hub (Looks, theme schedule + follow-sun, people
  switches + relationship tags, Smart Colors/palettes/table styles,
  version-history policy, 6 feature toggles, writing shortcuts, crash
  log), section/page/feature settings per SETTINGS-SYSTEM.md, pet overlay.
- **Improvements [U]**: registry-driven unified settings, Search/Filter
  everywhere, consistent scope labels (fix "Notes-wide" inside Ideas,
  wire "To-do only"), reset row in section settings.
- **New [U]**: Main Tab customization category; adaptive-layout options.
- **Approval**: feature-toggle list growth policy (toggles hide UI,
  never disable underlying feature unless stated).

## 14. Search (`ui/search`)

- **Implemented**: global LIKE over 6 kinds + mention titles, Arabic
  folding, debounce; local searches in Notes/Ideas/Sheets/Vault/pickers.
- **Improvements [P]**: all kinds via providers, hits navigate via
  resolver, wildcard escaping, ranking. **New [P]**: FTS index if
  device performance requires it (migration, approval).

## 15. Automation / Notifications (cross-section, `work/`, `notifications/`)

- **Implemented**: recurrence/rollover, task+idea reminders, theme
  schedule, conditional rules, history auto-capture, autosave.
- **Improvements [P]**: reminder reliability fixes (ENGINES §4),
  tap-to-item, permission request in context.
- **New [P]**: scheduled local backup; inspectable automation run log;
  user rule builder (only if owner wants it — engine first).
- **Approval**: exact alarms, notification actions, rule builder scope.
