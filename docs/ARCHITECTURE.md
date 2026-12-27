# Blife architecture

The rules a change has to keep, and where each thing lives.
Current: debug 0.47.0, Room schema v35, 48 tables, no INTERNET
permission. The Notes/Ideas/Sheets upgrade design record is in
`docs/notes-ideas-sheets/` (AUDIT, PLAN, BCSV, HISTORY, PHONE-TEST).

## Layers

```
core/      pure Kotlin decisions. No android.*, no androidx.*, no Room,
           no Compose. Recurrence, rollover, document blocks, sheet
           codec/types/views/rules/formulas, relations, history,
           backup/transfer formats.
data/      Room entities, DAOs, database + migrations, repositories.
           relation/ = shared links store, history/ = version store.
           Knows core, not UI.
ui/        Compose screens and view models, by module. Knows data
           through repositories. Notes and Ideas share one document
           editor engine (ui/notes) — never fork a second editor.
connect/   Bluetooth device-to-device transfer (no network permission).
work/      WorkManager jobs that call the same repository methods.
notifications/  channel and notification builder.
```

`core/` has no Android import, which is why its tests are plain JVM
JUnit and run in CI in seconds. If a decision needs a database row, it
does not belong in `core/`: load the row in `data/`, pass a plain
model, get a decision back. The UI never decides these things itself.

Modules are **independent but interconnected**: each works alone, and
optional links live in one `relations` table keyed by stable UUIDs —
never as foreign keys or per-module link lists, so a missing target is
an unresolved badge, not a crash or a hard dependency.

## The decision points

| Decision | Lives in | Tested by |
|---|---|---|
| Does a rule produce a task on this date / which cycle step | `RecurrenceEngine` | `RecurrenceEngineTest` |
| What happens to an unfinished task at end of day | `RolloverEngine.decide` | `RolloverEngineTest` |
| How long a session was, split across midnight | `TimeMath` | `TimeMathTest` |
| Document block identity, split/merge, derived body | `Blocks`, `BlockIdentity`, `BlockSplit` | `BlocksTest`, `BlockIdentityTest` |
| Editor formatting, delimiters, list continuation | `RichText`, `Delimiters`, `ListFormat` | `RichTextTest`, `DelimitersTest` |
| Sheet cell typing/validation/display | `SheetTypes`, `SheetCodec` | `SheetPhase5Test` |
| Sheet views: sort/filter/group over the same rows | `SheetViews` | `SheetViewsTest` |
| Conditional formatting rules + precedence | `ConditionalRules` | `ConditionalRulesTest` |
| Global model vs local sheet configuration | `SheetConfig`, `SheetModelOps` | `SheetModelOpsTest` |
| BCSV/CSV encode, validate, merge planning | `SheetExchange`, `SheetImport` | `SheetPhase6Test` |
| Stable identity, relation refusal, live vs snapshot | `Relations`, `ReferenceValue` | `RelationsTest` |
| Version-history dedupe, retention, compare | `HistoryCore` | `HistoryTest` |
| Backup/transfer format validation | `BackupFormat`, `TransferEngine` | `BackupFormatTest`, `TransferTest` |
| Cross-module integration matrix | all of the above | `IntegrationPhase9Test` |

## Rules

1. **Rollover runs on open and from the worker, and it is idempotent.**
   It only touches tasks dated on or before the day being closed.
2. **A pinned task never moves.** `pinned` is the person overriding
   the automation.
3. **A habit or cycle task is marked missed, not rolled, by default.**
   `MissedPolicy` is stored on the rule, so this is a setting.
4. **Rest steps create nothing.** A cycle step whose label is `Rest`
   (or `راحة`) produces no task.
5. **Recurrence is stored as text** (`weekdays` as `1,3,6`, `steps` as
   `A|B|Rest`) through `RecurrenceCodec`, so the schema stays readable
   and the logic stays Android-free.
6. **Every screen string is in `strings.xml`.** Both `values/` and
   `values-ar/` must have the key (parity is checked every phase).
7. **Theme colours come from the theme/skin layer**, not hardcoded in
   screens — except user-chosen colours (sheet themes, conditional
   rules, ink), which are data, resolved for contrast before drawing.
8. **No destructive migration.** `BlifeMigrations.ALL` is the only
   place migrations are added, the database is built without
   `fallbackToDestructiveMigration`, and every schema version exports
   to `app/schemas/`. Migrations are additive; identity columns are
   backfilled before their unique indexes are created.
9. **Materialised tasks are keyed by (ruleId, date).**
   `materializeRecurring` checks that pair before inserting.
10. **The vault table stores ciphertext only.** No plain secret is
    ever written to the database or to logs.
11. **Stable ids are identity; names are not.** Linkable entities
    carry a UUID `stableId`; renaming never breaks a reference,
    duplicating mints a fresh id, importing a known id goes through
    an explicit conflict choice — never two rows under one id.
12. **Live vs Snapshot is explicit.** A live reference follows its
    source; a snapshot is a frozen copy with its timestamp. Nothing
    converts one into the other silently, and deleting an entity
    removes its relation rows in the same transaction while snapshot
    cells keep their copied label.
13. **Local sheet configuration never leaks.** Creating from a global
    model copies the whole shape; editing a model never changes
    existing sheets; updating a sheet from its model is explicit,
    with a diff preview.
14. **History cleanup can never delete live data, pinned versions,
    or a document's newest version.** Restore captures a safety
    version first. See `docs/notes-ideas-sheets/HISTORY.md`.
15. **Offline is a feature.** No INTERNET permission, no network
    dependencies; import/export/transfer are explicit user actions
    with validation, preview and conflict choices before writing.

## Schema (version 34, 48 tables)

| Tables | Owner |
|---|---|
| `tasks`, `checklist_items`, `habits`, `recurrence_rules`, `cycle_states`, `cycle_step_tasks` | Daily planner |
| `notes`, `note_pages`, `note_blocks`, `document_groups` | Notes/Ideas document engine (groups shared) |
| `ideas`, `goals`, `milestones`, `quick_notes` | Ideas + capture |
| `sheets`, `sheet_rows`, `sheet_models`, `sheet_groups`, `sheet_views` | Sheets |
| `projects`, `project_members`, `project_steps`, `people`, `person_tags`, `relation_tags` | Works + people |
| `roadmaps`, `roadmap_blocks`, `roadmap_items`, `roadmap_people`, `roadmap_edges`, `roadmap_sheets`, `roadmap_sheet_rows` | Roadmap |
| `mem_groups`, `mem_cards`, `rank_groups`, `rank_rows`, `important_cards`, `debts` | Side rooms |
| `sleep_logs`, `expenses`, `pots`, `budgets`, `time_entries`, `achievements` | Life tracking |
| `vault_entries` | Password vault (ciphertext only) |
| `relations` | Shared cross-module links (kind + stableId both ends) |
| `history_blobs`, `history_versions` | Bounded version history |

Exported schemas for versions 1–35 live in `app/schemas/`. The
`identityHash` in 29–35 is a placeholder until Room KSP regenerates it
in CI; the runtime hash is generated from the entities, so the app
itself is unaffected — the first CI run may produce a schema-JSON
regeneration diff to commit.

## Reminders

`ReminderScheduler` enqueues a one-shot `ReminderWorker` per task (and
per idea reminder) at its time, plus a 15-minute periodic sweep as a
safety net for anything lost to a reboot. Workers mark `reminderFired`
so nothing is announced twice; idea reminders cancel on
done/delete/move and re-arm on edit and after backup restore.

## Adding a screen later

1. Put the decision logic in `core/` with a JVM test.
2. Add the DAO method in `data/dao/` and the repository call in
   `data/repository/`.
3. Add the route in `ui/BlifeApp.kt` and the screen in `ui/<module>/`.
4. Add strings to both `values/` and `values-ar/`.
5. If it is linkable, give it a `stableId` and reuse Related Items;
   if it stores user data, cover it in Backup v2 in the same change.
