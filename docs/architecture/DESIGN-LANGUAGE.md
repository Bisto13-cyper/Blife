# Design Language — G12 notes

Status: implemented in G12 (debug 0.67.0). Pure tokens live in
`core/engines/design/` (unit-tested), Compose translation in
`ui/theme/DesignTokens.kt`, settings in Settings → Design.

## Typography scale

One token table (`TypeScale`): display/headline/title/body/label
plus tabular numeric roles. Roles that already shipped keep their
exact sizes, so no existing screen moved; the missing Material roles
were filled in around them. Sizes are sp and nothing overrides
density/fontScale — the system font size multiplies the whole scale.
Arabic line heights are 1.18× at the same size (ascenders clip
otherwise); numeric styles carry `tnum` so ticking digits (clock,
timers, counters) never shift neighbours.

## Colour roles and user rules

Roles: accent, background, surface, raised surface, text, secondary
text, outline, danger, success, warning. Defaults are the shipped
palette verbatim for dark, light and OLED (the existing AMOLED
scheme, now also a plain "OLED black" switch in Settings → Design;
turning it on pins the theme and pauses the schedule, and the note
on the switch says so).

A user rule pins a role to a colour and wins in every mode, picked
with the existing Smart Colors picker (recent/saved/palettes and its
contrast readout included). Ground/accent/graphic rules apply as
chosen. A text rule that would become unreadable on the resolved
ground is moved the least amount that reads (existing
`Contrast.suggest`), the adjustment is shown in settings, and the
stored rule is never rewritten — Smart Colors philosophy: inform,
never silently replace. Success/warning have no Material slot; they
are exposed as role colours (`resolvedRoleColors`) for components
that paint them.

Parity is a test, not a hope: `ColorRoles.parityProblems()` requires
every role in every mode, text ≥ 4.5:1 on background and surface,
secondary text ≥ 3:1, in dark, light and OLED alike.

## RTL review (Main / Clock / shell / Home)

Reviewed Arabic-first, G12:

- No absolute `padding(left/right)`, `Alignment.Left/Right`,
  `TextAlign.Left/Right` or `Arrangement.Absolute` in
  `ui/main`, `ui/clock`, `ui/shell`, `ui/home`. Alignments in use
  are relative (`End`, `TopEnd`, `CenterVertically`), Rows mirror,
  Main stays centred in the bottom bar in both directions.
- Directional icons already use the automirrored variants
  (`automirrored.filled.ArrowBack/ArrowForward`).
- Material drawer/rail mirror by themselves; no hand-placed side
  chrome to flip.
- Table column alignment (`TextAlign.Left/Right` in notes tables)
  is a user-chosen column property, not layout direction — left
  alone deliberately.
- The one real fix G12 makes: Arabic line heights (above), which
  is where Arabic actually clipped.
- Not proven on device: Room/Orbit canvas scenes are physical
  space (a room does not mirror), labels inside them follow text
  direction; needs the Arabic phone pass in PHONE-TEST-MAIN.md.

## Error with Recovery

`RecoveryError` (saved / lost / detail / fix-undo-export actions) +
`RecoveryErrorDialog`. Wired into the backup paths in Insights:
export failure, preview failure, import failure (saved = current
data untouched, lost = nothing applied, Fix reopens the picker,
Export snapshots current state first), and partial import (saved =
real restored counts, lost = skipped tables and warnings by name).
Clean imports keep the old one-line confirmation. Undo is only
offered by builders when a snapshot really exists — the backup
restore path does not offer it, because it does not keep one.

## H10 — time inside the app

Foreground sessions measured in `MainActivity.onResume/onPause`,
stored as per-day totals (`AppTimeLog`, 90 days, 4h session cap so
a left-open app does not invent a day). Recording on and
show-in-summary on by default (proposal defaults); both switches
and a clear-history button live in Settings → Design; today and
7-day rows appear in Insights. It is its own number, never mixed
into task time.

## Outer-shell consistency review (main.md §6)

Review only, no content rewrite, per plan. Findings:

- Every section screen is `Scaffold` + `BlifeTopBar` (title +
  subtitle + back), except intentional own-chrome surfaces: Home
  (the shell itself), Main renderers (Dashboard/Orbit/Room share
  the Main chrome), the document editor (page selector + gear +
  bottom toolbar, by spec), Notes/Ideas tabs (own selector), and
  Clock (top bar without Scaffold; TopAppBar handles insets).
- Settings sub-pages share `SectionScreen` (same top bar, 16dp
  margins, scroll) — Design and Surfaces (G13) use it too, so new
  settings do not invent a second shell.
- Each section keeps its own presentation inside that shell
  (heatmap, room scene, orbit, tables…): shells are consistent,
  interiors are not forced identical — which is what §6 asks.
- Known inconsistency left alone: a few editor screens
  (ModelEditor/SheetSettings) use the top bar without Scaffold;
  harmless, and changing them is content work, not shell work.
