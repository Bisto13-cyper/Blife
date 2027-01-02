# Blife — Unified Settings System (proposed design)

> Design only. Built on the owner's established rules, which are
> invariants, not options: **four levels never merged** (app-wide /
> section general / individual page / feature-specific); **Notes and
> Ideas are separate sections** with separate stores and titles exactly
> "Notes settings" / "Ideas settings"; **three scopes** for
> page-changing settings (This page only / All pages in this document /
> New pages) via a compact centred popup, confirmed before applying;
> **scope labels** where confusion is possible; **Filter ≠ Search**;
> one shared design + one shared colour picker everywhere; **Done in
> general Ideas settings**; **To-do settings owned by To-do** (Ideas
> general holds defaults, To-do interface holds its own entry, local
> list customization separate); hiding UI never disables the underlying
> feature unless explicitly stated; a default change never silently
> rewrites existing pages/overrides.
>
> Note on provenance: the owner's request for this package was
> truncated at "How conditional setting…". §7 (conditional settings)
> completes that point from the patterns already in code and is flagged
> as interpretation for approval (OPEN-QUESTIONS Q7).

## 1. What exists today (summary; evidence in OLD-ARCHITECTURE §7)

Hardcoded screens, no registry. App hub (8 routes, immediate writes, no
Search/Filter/session); section settings (Search+Filter row-level,
Done/Cancel session); page settings (11 categories mixing PAGE/
DOCUMENT/SECTION scopes, category-level Search/Filter, three-scope
popup for 11 fields + themes); feature settings scattered (To-do,
Sheets, Roadmap appearance, idea details, legacy TabStyleSheet).
Storage: one `blife_settings` prefs file (118 keys, 67 flows) with
Notes/Ideas duplicated keys + 42 `*For(section)` dispatchers; page
overrides as 11 nullable Room columns (null = inherit). Sessions are
write-through + snapshot-restore. Adding a setting touches ~7 places;
missing any is a silent bug.

## 2. Overall structure

```
Settings (app-wide hub)
├─ Appearance & Looks        (app Look, theme schedule, accent)
├─ Navigation & Main Tab     [new: tab choice/order/start, shell layout]
├─ Smart Colors              (suggestions, contrast, palettes, table styles)
├─ Sections                  (one entry per section → its general settings)
│   ├─ Notes settings        (separate store, exact title)
│   ├─ Ideas settings        (separate store, exact title; + To-do defaults, Done)
│   ├─ Sheets settings · Roadmap · People · Tasks · … (as they gain settings)
├─ Automation & Notifications (reminders, schedule, backup schedule)
├─ Data & Storage            (backup/restore, history policy, storage, transfer)
├─ Security                  (vault, app lock if approved)
├─ Features                  (feature toggles — hide UI, not disable)
└─ About / Crash log / Shortcuts

Inside a document: Page settings (gear) — page/document scopes,
three-scope popup per page-changing setting.
Inside a feature: its own settings entry (To-do gear, sheet settings,
roadmap appearance) — feature level, never nested in page settings.
```

Every surface uses the same components (`SettingsUi`: section card,
rows, dividers, switch/nav/action/colour rows), same spacing/typography,
title bar + explanation + Search/Filter bar where the list is long.
Categories/subcategories come from the registry (§3), so a category
looks identical in Notes, Ideas, and app settings; contents differ by
section nature, as the owner required.

## 3. How sections register settings

Each section declares definitions beside its descriptor; no central
hand-maintained list:

```kotlin
// core/SettingsRegistry.kt — pure data, JVM-tested
enum class SettingLevel { APP, SECTION, PAGE, FEATURE }
enum class SettingKind { SWITCH, CHOICE, SLIDER, COLOUR, TEXT, ACTION, NAV }
enum class ScopeBehaviour { NONE, THREE_SCOPE_POPUP, SECTION_DEFAULT }
data class SettingDefinition(
    val id: String,                    // stable, e.g. "notes.appearance.marginColour"
    val level: SettingLevel,
    val sectionId: String?,            // null = app-wide
    val category: String,              // "Appearance", "Layout/Interaction", …
    val titleRes: String, val bodyRes: String?,
    val kind: SettingKind,
    val scopeBehaviour: ScopeBehaviour = ScopeBehaviour.NONE,
    val condition: Condition? = null,  // §7
    val inSettingsBackup: Boolean = true,
    val resettable: Boolean = true,
    val keywords: List<String> = emptyList())  // search, en+ar
```

Storage binding stays where it is today (pref key / Room column /
encoded blob codec); the definition names the binding, it does not
move data. From the registry the engine **generates**: screen rows,
Search/Filter visibility, `refreshAll()` coverage, settings-backup
key set (replacing the hand-kept 71-key list), session snapshot
membership, reset scope. A setting that is declared cannot be
forgotten by backup/restore/search/Cancel — the four recurring bug
classes in this codebase.

## 4. Shared vs section settings

- **App-wide shared** (one value): Look/theme schedule, Smart Colors
  switches, palettes, recent/saved colours, saved themes + categories
  (global by owner rule; applying is scope-governed), table default/
  saved styles, history policy, feature toggles, navigation config.
- **Section-owned** (Notes value ≠ Ideas value): page defaults,
  external/top/bottom colours, line spacing, margin, toolbar config,
  page-moving/transitions, template, default icon/cover, editor-assist/
  interaction/reading settings, confirm-delete. Stored as today
  (duplicated keys), declared once with `sectionId` parameterised.
- **Feature-owned**: To-do defaults (declared under Ideas general as
  defaults **and** reachable from To-do's own entry — same definitions,
  two doors, one store; per-list config is item level, §5), sheet
  themes/models, roadmap appearance.
- Rule: if a value can differ between Notes and Ideas it is section
  level even when the row looks identical; the registry makes that a
  declaration, not a copy-paste.

## 5. Scopes: app / section / document / page / item

Resolution order where inheritance exists (page appearance):
**page override → document → section default → app default**, null =
inherit, inherited-vs-overridden shown per field, per-field reset to
inherit, "Use section default" restores inheriting. Changing a section
default affects inheriting pages only; stored overrides are never
rewritten. Page-changing settings offer the three-scope centred popup
(This page only / All pages in this document / New pages), current
scope shown, Apply confirms, Cancel writes nothing, applies only to
the edited setting; theme apply uses the same popup. "All pages"
never means all Notes/Ideas in the app. Document-scope writes are
session-cancellable (snapshot before first write — implemented in
0.55, kept). Item level (per-list To-do config, per-sheet theme,
per-roadmap appearance) follows the same pattern: item override vs
feature/section default, explicit apply-defaults action, never silent.

Scope labels are generated from the definition's level+section, fixing
today's inconsistencies ("Notes-wide settings" inside Ideas pages;
unused "To-do only"): App-wide / Notes default / Ideas default /
This document / This page only / To-do only / This list only.

## 6. Save/apply model

- **Live preview session** (section + page settings, as today):
  write-through so the editor behind previews; Done keeps; Cancel
  restores exact opening values from the registry-generated snapshot;
  Back/close while dirty asks Discard / Keep editing / Done.
- **Immediate** (app hub, feature settings): writes apply at once, no
  session — but rows, search and backup still come from the registry.
- **Actions are not settings**: theme/palette CRUD, import/export,
  cache clear, reset — own confirmations, not undone by Cancel, and
  labelled as such. Reset scopes are explicit: per-field, per-section,
  Notes+Ideas settings, each confirmed, never touching content/themes/
  saved colours unless the label says so. Section settings gains the
  reset row it lacks today.
- **Backup**: whole-app backup carries all prefs automatically;
  settings-only file (`blife.notesSettings` v2) key set is
  registry-generated with the same type-coercion and pre-split fold
  behaviour; restore replaces exactly the declared keys, confirms
  first, refuses unrecognised files whole.

## 7. Conditional settings *(interpretation — approval Q7)*

Completed from existing hand-coded patterns (theme-schedule slots only
when enabled; picker Palettes/Harmony tabs only when Smart Colors on;
per-command visibility only when not "all"; duration chips disabled
unless long-press on; Done row only in Ideas; cache-clear only when
cache > 0). Proposed declarative form:

```kotlin
sealed interface Condition {
    data class SettingEquals(val id: String, val value: String) : Condition
    data class SectionIs(val sectionId: String) : Condition
    data class StateCheck(val key: String) : Condition   // e.g. cacheBytes > 0
    data class All(val of: List<Condition>) : Condition
    data class Not(val of: Condition) : Condition
}
enum class ConditionEffect { HIDE, DISABLE_WITH_REASON }
```

Rules: conditions are pure functions of other setting values/section/
named state, evaluated by the renderer; HIDE for irrelevant rows
(schedule slots), DISABLE_WITH_REASON where the user should learn the
dependency (duration chips); a hidden/disabled setting keeps its stored
value (hiding ≠ disabling, value ≠ deleted); Search/Filter respect
conditions (a hidden row is not a search hit); conditions are declared
in the definition, never `if`s scattered in screens; every condition
is unit-tested as data. Master-toggle-off sub-rows: visible-but-inert
today for Commands/Mentions/Reading — proposal keeps that (discoverable)
unless owner prefers hide.

## 8. Search and Filter

Distinct, both present on every long settings surface (app hub and
feature settings gain them): **Search** = text over title/body/keywords
(en+ar); **Filter** = criteria chips (All / Changed / Colours /
Behaviour at row level; scope filter at overview level), generated
from definition kind + changed-from-default state. Active filter is
named under the field; funnel icon locally drawn (core icons only).
To-do/Done content becomes first-class definitions, ending today's
opaque-group behaviour under filters.

## 9. Migration path (no data moves)

1. Registry + generated folds behind existing screens; prove parity
   (generated key set == today's 71, snapshot == today's bundles).
2. Convert surfaces one at a time: app hub → section → page → feature;
   old screen deleted only when its replacement renders identical rows.
3. Labels/search/filter/session fixes land with each conversion.
No pref keys renamed, no Room migration, no behaviour change intended;
any visible difference is a bug against this design.
