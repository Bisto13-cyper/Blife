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
