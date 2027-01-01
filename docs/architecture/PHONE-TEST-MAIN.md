# Phone Test — Main G5–G13

One pass over everything the Main plan built, in order. Nothing in
G5–G13 has run on a real phone yet: CI compile + pure unit tests
(-Xmx320m) are the only proof so far, and several surfaces below
(widgets, shortcuts, glance, exact alarms) can only be proven here.

**Before installing:** export a backup first (Insights → Export
JSON). G5/G11 moved the database to schema 39/40; the backup is the
way back if a migration misbehaves. Install the debug build over
the old debug build (same package, data kept).

## G5 — Workspace model (0.60.0)

- [ ] Main opens with pages; switching Dashboard/Orbit/Room keeps
      the same placements (nothing lost between renderers).
- [ ] Add a whole section and one individual item; remove a
      placement — the original item still exists in its section.
- [ ] Export layout, import it back; undo a layout change (10 deep).
- [ ] Time rules / presets switch when their hour arrives.

## G6 — Shared Main (0.61.0)

- [ ] Work mode vs Customize mode are visibly different; long-press
      tools work; Done/Cancel session discards cleanly.
- [ ] First-run builder preview matches what gets created.
- [ ] Leave Main mid-scroll, return: same page, same scroll.
- [ ] Vault placement shows no content and no count anywhere.
- [ ] List twin (accessibility) reaches everything the visual modes do.

## G7 — Dashboard (0.62.0)

- [ ] Dashboard scrolls through everything; sticky header stays.
- [ ] Widget catalog: section / item / clock / quick actions /
      group / saved view; S/M/L sizes, small ones pair up.
- [ ] Groups collapse; scroll position remembered per page;
      pull-to-refresh works offline.

## G8 — Orbit (0.63.0)

- [ ] Clusters and moons open their content; overflow is a list,
      never lost items.
- [ ] Drag rotates, momentum settles back to order; auto-rotation
      is off by default and stops on touch when enabled.
- [ ] Centre choice sticks; zoom levels readable at arm's length.

## G9 — Room scene (0.64.0)

- [ ] Room renders with depth on this phone; frame rate acceptable,
      light-room mode engages if not (Settings → Main).
- [ ] Camera presets, pinch/drag limits, camera returns.
- [ ] Shells (walls/floor) and materials change; day/night light
      follows the theme; lamp toggle works.
- [ ] Zones snap; double-tap overrides snap; free vs grid placement.

## G10 — Room furniture (0.65.0)

- [ ] Furniture opens its content; containers stay open, drawers
      know their contents, counters are truthful.
- [ ] Search highlights in the room; tidy keeps a copy; pinned
      item stays in front; drag to bottom bar opens only.
- [ ] Multiple rooms = multiple pages; pet walks/plays/talks,
      tap moves it, its settings (presence/allowed/fixed) hold.
- [ ] Seasonal decor follows its schedule; 2D top editor agrees
      with the 3D room.

## G11 — Clock (0.66.0)

- [ ] Create alarm with purpose (task/habit/roadmap + reason);
      after dismiss, the target opens.
- [ ] Exact-alarm permission: explanation shown, inexact fallback
      still rings near the time if refused.
- [ ] Gentle wake ramps sound/vibration/light; snooze respects
      minutes and max count; no microphone involved.
- [ ] Alarm rings over lock screen, full-screen; reboot the phone
      and confirm the alarm is re-armed without opening Blife.
- [ ] Timers (preset + custom, pause/resume/cancel), stopwatch
      laps, focus links to the existing Pomodoro (not a copy).
- [ ] Next alarm shows on Main in all three modes; backup →
      restore → alarms re-armed from restored rows.

## G12 — Design language (0.67.0)

- [ ] Settings → Design: OLED black on = true black everywhere,
      schedule paused (note says so); off returns to dark.
- [ ] Colour role rule: pin accent/background/text; it wins in
      dark, light and OLED; an unreadable text rule is adjusted
      and the adjustment is shown, rule itself unchanged.
- [ ] Remove all rules = the exact old palette back.
- [ ] Arabic UI: lines do not clip, layout mirrors, Main stays
      centred, arrows point the right way, numbers do not jitter
      in Clock/timers. System font size large: nothing truncates
      into uselessness.
- [ ] Import a broken backup file: dialog says what was saved
      (current data untouched), what was not, Try again reopens
      the picker, Export backup snapshots current state.
- [ ] Import a backup with an unknown table (or warnings): partial
      dialog names skipped tables; counts match reality.
- [ ] H10: use the app a few minutes, Insights shows today/7-day
      rows; turn recording off in Settings → Design, totals stop;
      clear history empties them.

## G13 — External surfaces (0.68.0)

- [ ] Add both widgets from the launcher picker: next alarm /
      one-thing (config: hide one-thing works) and room glance
      2×2. Change an alarm → widget updates without opening Blife.
- [ ] Widgets off in Settings → Surfaces: placed widgets stop
      showing content; on again restores them.
- [ ] Share text from another app → "Save to Blife" → each of
      inbox/note/idea/task lands in the right place.
- [ ] Share target off: Blife disappears from the share sheet.
- [ ] Long-press icon: Clock + Tasks static shortcuts open the
      right screens (debug build included); choose 4 sections,
      they appear; switch off removes yours, static stay (note
      in settings explains).
- [ ] Lock glance on (opt-in): quiet notification, next alarm
      time only — check lock screen shows no label/purpose/task.
      Off or no alarm or permission denied: notification gone.
- [ ] Airplane mode: everything above still works. No network
      permission exists to grant.

## Definition of Done audit (main.md §13, G14)

| Area | Verdict | Evidence / limit |
|---|---|---|
| Shell & navigation | ✅ built | Main centred/raised, 4 slots + More, side drawer/rail, hidden ≠ deleted (G2); device pass above |
| Global search/actions | ✅ built | `/` commands ar/en, grouped search opens originals (G3) |
| Main shared model | ✅ built | One workspace model, three renderers, placement removal ≠ source deletion (G5–G10) |
| Feature shells | ✅ reviewed | Scaffold+top-bar shell, own interiors; notes in DESIGN-LANGUAGE.md |
| Settings inventory | ✅ complete | Every prefs key registered (G14 fixed the last gap: `settings_profiles`); scopes/levels in registry |
| Architecture & quality | ✅ / ⚠️ | Engines pure + tested; offline (no INTERNET in manifest); no Rust used; **device performance of Room and alarm reliability unproven until this pass** |
| Backup round-trip | ✅ by construction | Tables via `sqlite_master` (new tables auto-included), prefs via whole-store export; restore re-arms alarms and refreshes surfaces; round-trip on device still to confirm above |

Known honest limits after G14: widgets show next-alarm/one-thing
and room glance, not arbitrary slots; share target is text-only;
static shortcuts cannot be removed at runtime; lock glance shows
alarm time only by design; error-with-recovery covers backup
paths, not every error in the app; RTL canvas scenes need the
Arabic device pass.

## Phone-feedback round (0.70.0/vc87)

Backup first as usual; schema unchanged (40), shape selection
lives in the page config inside the existing backup.

### Shell: one top bar only
- [ ] Every shell page shows exactly one top bar: avatar + name,
      small round search button, gear, sidebar (hamburger).
      No permanent search bar, no chips/toolbars/hints under it;
      the rest of the screen is content, Main included.
- [ ] Search: tap the round button → field expands in the top
      bar; type + search key → global search opens with the
      query; ✕ collapses it back.
- [ ] Sidebar: opens smoothly from the right (old design),
      scrim fades, title + rounded rows, nothing under the
      status bar; tap outside / Back closes it with animation.
- [ ] Main tab: small house, fully visible above the bar (not
      half-hidden); selecting it raises then settles down
      slightly; unselected it sits lower.
- [ ] Tasks and Works inside the shell show no second title bar.

### Main settings (gear on Main)
- [ ] Gear on Main opens Main settings in the app Settings
      design (Overview → Category → Cards → Rows, search +
      filter distinct, scope labels). Gear elsewhere opens app
      settings.
- [ ] First thing in Main settings is the quick page list:
      tap a page → switches and closes. New page row works.
- [ ] Work & Customize is inside settings: turn Customize on →
      settings close onto the slots, Done/Cancel/Add appear in
      the top bar; Done saves, Cancel discards; long-press slot
      tools work while editing. (0.70.1 audit: settings staying
      open covered the slots.)
- [ ] List twin, refresh, builder, Add all sections rows work.

### The 30 shapes (Main settings → Shape)
Same slots in every shape; switching never loses a placement.
Try each group on the same page:
- [ ] Room ×10: Studio Corner, L-Shape Room, Loft Two-Level,
      Library Walls, Office Desk-Centric, Garden Room,
      Night Cabin, Gallery Minimal, Workshop Benches,
      Courtyard Ring — each rearranges the furniture and shell;
      dragged furniture keeps its spot until "Reset room
      positions" (Room category).
- [ ] Orbit ×10: Solar System, Priority Rings, Constellation,
      Atom, Clock Orbit, Spiral Galaxy, Clusters, Carousel
      Orbit, Gravity Wells, Timeline Orbit — each opens as that
      orbit (never dashboard, never a sparse list); moons still
      orbit groups; drag rotates; double-tap cycles zoom.
- [ ] Dashboard ×10: Bento Grid, Today Focus, Life Areas
      Columns, Minimal List, Masonry Cards, Command Center,
      Weekly Planner, Calm Single Column, Split Duo, Timeline
      Feed — each scrolls with its own organization.
- [ ] Apply a shape to a fresh/empty page: it fills with all
      sections and opens populated. Apply to a curated page:
      exactly its slots, unchanged.
- [ ] Kill and reopen the app: page + shape are remembered.
      Export layout → import: shape survives. Backup → restore:
      shape survives.

### Controls that moved
- [ ] Orbit zoom/centre/timeline/auto-rotate/moons/calm and
      Room shell/camera/lamp/scale/search/tidy/focus/2D editor/
      grouping all work from Main settings; room search field
      appears only while searching.
- [ ] Arabic UI: top bar, sidebar (still from the right),
      house centred, settings rows mirror, shape names Arabic.

### 0.70.1/vc88 audit fixes (pre-phone-test, local)
- Sidebar anchors physical-right in RTL too (was CenterEnd =
  left in Arabic, popping in mid-screen).
- Populated Orbit (22 sections + clock/quick) no longer falls
  back to the plain list on 360-390dp phones; fallback only
  tiny box or >40 top-level.
- Customize-on closes settings onto the slots; applying a shape
  over an active draft saves the draft first (Done no longer
  reverts the shape); Add-all fills the draft while editing.
- Shape apply is one repository transaction (DB-read, Undo
  snapshot incl. curated pages, populate inside); populated
  Room pages (25 objects) compress row spacing instead of
  stacking objects at the back cap.
- Search field autofocuses with keyboard, Back closes it, and
  the shell query is consumed once (no stale re-seed).
- House raise is dp-based within the 20dp headroom.
- Main settings header is the one bar (shell bar steps aside);
  leaving Main closes Main settings; settings search query no
  longer leaks into the Shape category.
