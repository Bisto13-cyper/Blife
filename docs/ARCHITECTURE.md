# Blife architecture

The rules a change has to keep, and where each thing lives.

## Layers

```
core/      pure Kotlin. No android.*, no androidx.*, no Room, no Compose.
data/      Room entities, DAOs, database, mappers, repositories. Knows core, not UI.
ui/        Compose screens and view models. Knows data through repositories.
work/      WorkManager jobs that call the same repository methods the UI calls.
```

`core/` has no Android import, which is why its tests are plain JVM JUnit and run in CI in seconds.
If a decision needs a database row, it does not belong in `core/`: load the row in `data/`, pass a
`TaskLike`, get a decision back.

## The decision points

| Decision | Lives in | Tested by |
|---|---|---|
| Does a rule produce a task on this date | `RecurrenceEngine.occursOn` | `RecurrenceEngineTest` |
| Which cycle step is today | `RecurrenceEngine.cycleStepFor` | `RecurrenceEngineTest` |
| What happens to an unfinished task at end of day | `RolloverEngine.decide` | `RolloverEngineTest` |
| What "why not today?" does to the task | `RolloverEngine.applyWhyNotToday` | `RolloverEngineTest` |
| How long a session was, split across midnight | `TimeMath` | `TimeMathTest` |

The UI never decides any of these. `TodayViewModel` calls the repository, the repository asks the
engine and writes the answer back.

## Rules

1. **Rollover runs on open and from the worker, and it is idempotent.** It only touches tasks dated
   on or before the day being closed, so running it twice does nothing the second time.
2. **A pinned task never moves.** `pinned` is the person overriding the automation.
3. **A habit or cycle task is marked missed, not rolled, by default.** `MissedPolicy` is stored on the
   rule, so this is a setting, not a hidden behaviour.
4. **Rest steps create nothing.** A cycle step whose label is `Rest` (or `راحة`) produces no task.
5. **Recurrence is stored as text** (`weekdays` as `1,3,6`, `steps` as `A|B|Rest`) through
   `RecurrenceCodec`, so the schema stays readable and the logic stays Android-free.
6. **Every screen string is in `strings.xml`.** Both `values/` and `values-ar/` must have the key.
7. **The theme is one file.** `ui/theme/Theme.kt` owns every colour; no screen hardcodes a colour
   except the priority dots, which go through `priorityColor`.
8. **No destructive migration.** `BlifeMigrations.ALL` is the only place migrations are added, and the
   database is built without `fallbackToDestructiveMigration`.
9. **Materialised tasks are keyed by (ruleId, date).** `materializeRecurring` checks that pair before
   inserting, so opening the app ten times in a day creates one task.
10. **The vault table stores ciphertext only.** `secretCipher` and `iv` are byte arrays; no plain
    secret is ever written to the database or to logs.

## Schema (version 1)

| Table | Owner | Notes |
|---|---|---|
| `tasks` | Daily planner | date, priority, status, kind, rolloverCount, pinned, ruleId, projectId, reminderAt |
| `checklist_items` | tasks | ordered by `position` |
| `habits` | habits (Phase 2) | streak, bestStreak, lastCompletedDate |
| `recurrence_rules` | tasks | type, weekdays, steps, anchorDate, missedPolicy, askWhyNotTodayAfter |
| `cycle_states` | recurrence rules | ruleId is the primary key |
| `projects`, `notes` | Projects block | notes hold Markdown |
| `quick_notes` | Quick notes block | `convertedTo` records what it became |
| `ideas`, `goals`, `milestones` | Ideas block | milestones belong to a goal |
| `sleep_logs`, `expenses`, `pots`, `budgets` | Sleep and Expenses | amounts are minor units |
| `time_entries` | time tracking | startedAt, endedAt, taskId or projectId |
| `achievements` | achievements | title, note, category, date |
| `vault_entries` | password vault | ciphertext columns only |

## Reminders

`ReminderScheduler` enqueues a one-shot `ReminderWorker` per task at its reminder time, and a 15
minute periodic sweep as a safety net for anything lost to a reboot. The worker marks
`reminderFired` so a task is not announced twice.

## Adding a screen later

1. Add the DAO method in `data/dao/`.
2. Add the repository call in `data/repository/`.
3. Add the route in `ui/BlifeApp.kt` and the screen in `ui/<block>/`.
4. Replace the block's `enabled = false` in `ui/blocks/BlocksScreen.kt` with a real destination.
