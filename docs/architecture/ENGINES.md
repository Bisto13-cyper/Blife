# Blife — Shared Engines (proposed design)

> Design only. Each engine: responsibility, internal structure,
> interfaces (Kotlin sketches adapted to this codebase), how sections
> communicate with it, data in/out, extension path, and what existing
> implementation it reuses or replaces. Ground rules for all engines:
> pure decisions in `core/` with JVM tests; Android/Room adapters in
> `data/`/`work/`; no engine owns a second database or prefs file;
> offline-first; stable UUID identity; en/ar strings; backup-audited.
> Three merges vs the nine named engines are argued where they occur:
> Notification ⊂ Automation scheduling, Security storage ⊂ Data &
> Storage, Sync & Transfer = Data & Storage boundary formats.

---

## 1. Search Engine

**Responsibility.** One query surface over all sections, plus the
per-section local searches, with Arabic-aware folding and live-title
rendering for mentions. Today global search covers 6 kinds, only task
hits navigate, and 12 sections have no local search at all.

**Internal structure.**
- `core/SearchCore.kt`: query normalization (Arabic folding variants
  from `ArabicText.kt`, LIKE-wildcard escaping — currently missing),
  ranking (exact title > title prefix > body > tag), result model.
- Provider registry: each section declares a `SearchProvider` in its
  section descriptor (kinds, fields, open action). Providers are thin
  DAO queries in `data/`; ranking/merging is pure core.
- Optional FTS4 index table (approval-gated migration) if LIKE over
  48 tables proves slow on device; v1 ships without it.

**Interface sketch.**
```kotlin
data class SearchHit(val ref: EntityRef, val title: String,
                     val snippet: String?, val rank: Int)
interface SearchProvider {
    val kinds: Set<EntityKind>
    suspend fun search(query: SearchQuery): List<SearchHit>
}
class SearchEngine(providers: List<SearchProvider>) {
    suspend fun search(raw: String, kinds: Set<EntityKind>? = null)
        : List<SearchHit>   // normalized, merged, ranked, deduped
}
```
**Section communication.** Register provider + open action; hits open
through the same `openRelated` resolver as relations/mentions, fixing
the current no-op hits. **In:** raw text, optional kind filter.
**Out:** ranked `SearchHit`s. **Extension:** new section = new provider;
new kind = registry entry. **Reuses:** `SearchRepository`, sheet deep
search, Notes/Ideas tab search, vault search (post-unlock only, never
indexed), settings search. **Replaces:** ad-hoc per-screen LIKE queries
gradually, screen by screen.

## 2. Relations Engine

**Responsibility.** Cross-section identity and linking: stable IDs,
bidirectional relations, live-vs-snapshot references, @mention
resolution, Related Items, open-original navigation.

**Internal structure.** Mostly formalization: `core/Relations.kt`
(EntityRef/EntityKind, refusal rules), `core/Mentions.kt` (token
codec, plain-title rendering), `data/relation/RelationRepository.kt`,
`MentionRepository.kt` (resolver), `openRelated` in `BlifeApp.kt`.
Additions: complete kind coverage (TASK, GOAL, ROADMAP Related Items;
open TASK/THEME/SHEET_MODEL; scroll-to row/page), one
`ReferenceResolver` interface unifying mention preview + related
opening + search-hit opening.

```kotlin
interface ReferenceResolver {
    suspend fun preview(ref: EntityRef): ReferencePreview // or Unavailable
    suspend fun search(kind: EntityKind, query: String): List<SearchHit>
    fun open(ref: EntityRef)                               // via navigation shell
}
```
**In:** `EntityRef(kind, stableId)`. **Out:** preview data, hits,
navigation. Missing target is a value (`Unavailable`), never an
exception or silent substitution. **Extension:** new kind = enum entry
+ resolver branch + descriptor declaration; duplicate mints fresh ID;
import conflict is explicit. **Reuses:** everything above; replaces
nothing. Live vs Snapshot stays explicit, never auto-converted.

## 3. Settings Engine

**Responsibility.** Declare, store, resolve, search/filter, back up,
reset, and session-edit every setting at four levels (app / section /
page / feature) without merging them. Full design: `SETTINGS-SYSTEM.md`.

**Internal structure.** `core/SettingsRegistry.kt` (definitions as pure
data), existing `Preferences` store and Room page-override columns as
storage, `SettingsUi` components as renderers, scope popup and
Done/Cancel session as engine behaviours. Registry generates:
`refreshAll()` coverage, settings-backup key set, session snapshot
membership, Search/Filter visibility.

```kotlin
enum class SettingLevel { APP, SECTION, PAGE, FEATURE }
data class SettingDefinition(
    val id: String, val level: SettingLevel, val sectionId: String?,
    val category: String, val kind: SettingKind,       // switch/choice/colour/…
    val scopeBehaviour: ScopeBehaviour,                // none / three-scope popup
    val condition: Condition? = null,                  // visible/enabled rules
    val inSettingsBackup: Boolean = true,
    val keywords: List<String> = emptyList())
```
**In:** definitions from section descriptors; user edits.
**Out:** StateFlows of resolved values (page → document → section →
app inheritance where defined). **Extension:** new setting = one
definition + storage key; screens, search, backup, reset, session
follow automatically. **Reuses:** `Preferences`, `SettingsUi`,
`SettingsScopeDialog`, colour picker, themes. **Replaces:** the four
hand-maintained lists and giant parameter bundles, incrementally.

## 4. Automation Engine (includes Notification scheduling)

**Responsibility.** Time- and event-driven behaviour the user has
configured: recurrence/rollover, reminders, theme schedule, sheet
conditional rules, history auto-capture/retention, future scheduled
local backup and user rules. Notification is its delivery arm — one
scheduler, because reminders, rollover and schedule slots already
share WorkManager and must not double-fire.

**Internal structure.**
- Trigger model in core: `TimeTrigger` (once/daily/weekly/slot),
  `EventTrigger` (item completed, day closed, sheet cell changed),
  each with a pure `decide(state, now) -> List<AutomationAction>`.
- Existing engines become rule packs: `RecurrenceEngine`,
  `RolloverEngine`, `ThemeSchedule`, `ConditionalRules`,
  history retention policy. Their logic does not move; the host
  registers them, runs them idempotently, and logs last-run results.
- Delivery: `work/` adapters (existing `RolloverWorker`,
  `ReminderWorker`, `ReminderScheduler`) + `notifications/` builder.
  Fixes folded in: past-due task reminders delivered by sweep,
  restore re-arms task reminders, notification tap opens the item
  (extras → resolver), optional snooze/actions (approval item).

```kotlin
interface AutomationRule {
    val id: String
    fun decide(ctx: AutomationContext): List<AutomationAction>
}
sealed interface AutomationAction {
    data class Notify(val ref: EntityRef?, val title: String, val body: String) : AutomationAction
    data class MaterializeTasks(val ruleId: Long, val date: LocalDate) : AutomationAction
    data class RunBackup(val folderUri: String) : AutomationAction
    // …closed set; every action is user-configured and inspectable
}
```
**In:** clock, item state changes, user rule configuration.
**Out:** actions executed by adapters; an inspectable run log.
**Extension:** new rule pack = pure decide() + adapter; user-facing
rule builder is a later, approval-gated phase — engine first, builder
only if wanted. **Reuses:** all existing rule logic and workers.
**Replaces:** scattered scheduling call sites with host registration.
Hard rule: automation never deletes user data, never overrides a pin,
and every automation is visible/disableable in Settings.

## 5. Notification Engine

Merged into §4 as delivery. Its own contract stays small:
channels (reminders today; future: automation results, backup status —
each user-disableable), permission handling (POST_NOTIFICATIONS at
launch today; move to first-reminder context, approval item),
tap-to-item via `EntityRef` extras, no exact alarms unless the owner
approves the permission cost. **Reuses** `notifications/Notifications.kt`
and reminder workers unchanged in behaviour.

## 6. Data & Storage Engine (includes Security storage, Sync formats)

**Responsibility.** Persistence truth: Room schema/migrations,
repositories, preferences, files/assets, version history, backup/
transfer formats, deletion integrity.

**Internal structure.** Existing: `BlifeDatabase` v38/48 tables,
`Migrations.kt`, 19 repositories, `Preferences`, history blob store,
`BackupFormat`/`BackupRepository`, `SheetExchange`, `FileDeletionGuard`.
Additions: schema-hash regeneration commit; file-reference index
(additive table + backfill) so guard/backup stop text-scanning;
repository boundary completed opportunistically; migration tests
extended backwards where fixtures allow.

```kotlin
interface StorageAudit {          // run in tests + debug settings
    fun unbackedStores(): List<String>   // tables/prefs/files not in backup
    fun orphanFiles(): List<String>
    fun danglingReferences(): List<EntityRef>
}
```
**In:** section writes through repositories. **Out:** Flows, backup/
export artifacts, audit report. **Extension:** new table = entity +
migration + audit proves backup coverage in the same change.
**Replaces:** nothing structural; no FKs introduced, no DataStore
migration (prefs file works; moving it is risk without benefit).

## 7. Security Engine

**Responsibility.** Vault cryptography and gating, app-lock options,
sensitive-data handling in backup/transfer, clipboard hygiene.

**Internal structure.** Existing `core/vault/` (AES-256-GCM,
PBKDF2 passphrase export, generator), `data/vault/` Keystore key,
biometric/device-credential gate, `FLAG_SECURE`, auto-lock,
30-second clipboard clear. Gaps to close: **vault import UI**;
backup UI warning that vault moves by passphrase, not whole-app
backup; transfer catalog must not offer vault until an encrypted
send exists; optional auth-bound Keystore key and optional app-wide
lock (both approval items — they change unlock behaviour).
**In:** passphrase/biometric, entries. **Out:** ciphertext at rest,
plaintext only in memory while unlocked. **Extension:** per-section
sensitive flags declared in descriptors (excluded from search index,
Select-All transfer, previews). **Reuses** all current crypto;
no algorithm changes proposed.

## 8. UI & Layout Engine

**Responsibility.** One design language: settings components, colour
system, themes/Looks, layout tokens, adaptive shell, touch targets,
RTL correctness.

**Internal structure.** Existing `ui/components/SettingsUi.kt`,
`ColorPicker.kt`, `core/ColorSystem.kt`/`SmartColors.kt`/`Contrast.kt`,
four theme systems (picker, saved themes+categories, app Look+schedule,
sheet themes) — **kept as four**, because they serve different scopes;
the engine unifies their tokens (colour roles, spacing, corner, motion)
rather than merging stores. New: `core/Layout.kt` width-class +
density tokens and per-section layout policies (NEW-ARCHITECTURE §2.3);
dead code removed (`AppearanceSection`, `SettingsChoiceRow`,
`ProfileDialog`).

```kotlin
enum class WidthClass { COMPACT, MEDIUM, EXPANDED }
data class LayoutPolicy(val twoPane: Boolean, val rail: Boolean,
                        val maxContentWidthDp: Int?)
```
**In:** window size, user Look/theme/colour choices. **Out:** tokens
and shell arrangement. **Extension:** new section declares a policy;
editor three-region rule is invariant. **Reuses** everything visual;
**replaces** hand-rolled per-screen spacing where touched.

## 9. Sync & Transfer Engine

**Responsibility.** Moving data between devices/files **explicitly**:
whole-app backup/restore, per-module files (BCSV/CSV, `.blr`,
Markdown/PDF, JSON settings/themes/looks/palettes, vault passphrase),
Bluetooth Connect, Android Auto Backup rules. **No online sync, no
accounts, no INTERNET** — that remains excluded unless the owner
reopens it as its own decision.

**Internal structure.** Existing format layer in core
(`BackupFormat`, `SheetExchange`, `TransferEngine/Wire/Catalog`,
`Blr`) + SAF/Bluetooth adapters. Fixes: catalog honesty (child
selections implemented or removed; payload completeness labelled;
vault not selectable until sendable), import preview/conflict choice
everywhere (already the rule), scheduled local backup to a user SAF
folder via Automation (§4, approval item).
**In:** user-chosen source/destination + conflict policy.
**Out:** validated artifacts / applied imports with reports.
**Extension:** new format = versioned codec in core + catalog entry +
round-trip tests, following BCSV's precedent (unknown fields preserved,
future versions refused).
