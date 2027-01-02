# Blife — Architecture Roadmap (proposed order)

> Design only. Phases are ordered by dependency and risk: foundations
> that delete bug classes first, visible customization after the
> registry exists, data-touching items isolated and approval-gated.
> Each phase: small verified slices, local build → owner approval →
> push → CI check, phone round per PHONE-TEST. No phase rewrites a
> working screen; old and new coexist until parity is proven.
> Approval gates reference `OPEN-QUESTIONS.md`.

## Phase 0 — Truth maintenance (no behaviour change)
- Commit CI-regenerated Room schema identity hashes v29–v38.
- Delete dead code (`AppearanceSection`, `SettingsChoiceRow`,
  `ProfileDialog`, `Routes.TODAY` or wire it); fix stale comments/docs
  (`docs/ARCHITECTURE.md`/`ROADMAP.md` point here).
- Fix the two core→data leaks (`DayBoard`, `PageStyleCodec` models
  move to core). Import-boundary check script in `tools/`.
- **Risk:** near zero. **Migration:** none. **Gate:** none.

## Phase 1 — Settings registry behind existing screens
- `SettingDefinition` registry; generate `refreshAll()` coverage,
  settings-backup key set, session snapshots, Search/Filter visibility.
  Parity tests: generated sets == today's hand-kept lists.
- Convert app hub first (smallest, immediate-write), then section,
  page, feature surfaces one at a time. Scope-label fixes and
  section-settings reset row land here.
- **Depends:** Phase 0. **Risk:** medium (rendering parity), contained
  per surface. **Migration:** none — same keys/columns.
- **Gate:** Q7 conditional-settings interpretation.

## Phase 2 — Section registry + navigation shell
- `SectionDescriptor` list drives tabs/sidebar/Blocks/routes metadata.
  Behaviour identical; then **Main Tab customization** (choose/order/
  start tab) as a settings category + encoded pref.
- **Depends:** Phase 1 (settings category). **Risk:** medium (shell is
  everywhere; back hierarchy must be re-proven on device).
- **Migration:** one new pref key. **Gate:** Q1 tab count/start rules.

## Phase 3 — Search engine completion
- Providers per section, resolver-based opening (fix no-op hits),
  wildcard escaping, ranking; local search added where missing via
  the same provider. Vault excluded from index; post-unlock only.
- **Depends:** Phase 2 descriptors. **Risk:** low-medium.
- **Migration:** none for LIKE providers. **Gate:** Q2 FTS index
  (only if device performance demands; additive table + backfill).

## Phase 4 — Relations completion
- Related Items for tasks/goals/roadmaps; open TASK/THEME/SHEET_MODEL;
  scroll-to sheet row / note page; mentionable kinds audited per
  section (stableId first, never name-based references).
- **Depends:** Phase 3 resolver unification. **Risk:** low.
- **Migration:** possible stableId backfills (additive, tested).

## Phase 5 — Automation + notification reliability
- Rule host registering existing packs (recurrence/rollover/theme
  schedule/conditional/history); run log; reminder fixes (past-due
  delivery, restore re-arms tasks, tap opens item, permission in
  context). Scheduled local backup to SAF folder.
- **Depends:** Phase 1 (settings), Phase 4 (tap-to-item resolver).
- **Risk:** medium (background work; idempotency is the test).
- **Gate:** Q3 exact alarms/actions; Q4 scheduled backup.

## Phase 6 — Adaptive interface
- Layout tokens + width classes; shell adapts tabs→rail→rail+sidebar;
  sections opt in by policy (Sheets/Roadmap two-pane first, editor
  last with three-region invariant, wider canvas only).
- **Depends:** Phase 2 shell. **Risk:** medium-high visual; opt-in
  per section contains it. **Gate:** Q5 breakpoints/policy defaults.

## Phase 7 — Data/transfer/security hardening
- Vault import UI + backup warning; transfer catalog honesty
  (selections honoured or removed, payload completeness, vault not
  selectable until sendable); file-reference index; migration tests
  extended; backup UI placement decision.
- **Depends:** none hard; can interleave after Phase 1.
- **Risk:** data-touching — each item its own slice + backup-first
  phone test. **Migration:** file-index table only.
- **Gate:** Q6 vault/app-lock/auth-bound key; Q8 backup UI move.

## Phase 8 — Optional, only on owner reopening
- User automation rule builder; widgets; share target/deep links;
  themes over Bluetooth; project notes onto shared editor.
- **Excluded unless reopened:** online sync/accounts, INTERNET,
  Tasks/Roadmap redesign, code editor in Notes, subscriptions,
  energy-based planning, Rust without benchmark evidence.

## What not to do (any phase)
- No big-bang rewrite, no second editor, no Gradle multi-module split
  for its own sake, no DataStore/DI/network library adoption without a
  measured need, no foreign-key retrofit, no destructive migration,
  no merging Notes/Ideas settings, no silent scope changes, no fake
  controls for unimplemented features, no extended material icons.
