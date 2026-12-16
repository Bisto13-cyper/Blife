# Blife roadmap

His plan, mapped to what is actually in this package. Phase 0 and Phase 1 are here; everything
else is listed with what already exists underneath it.

## Phase 0 — Foundation (done)

| Item | State |
|---|---|
| Kotlin + Compose + Room + Material 3, Gradle version catalog | in place |
| minSdk 26, compileSdk 35, targetSdk 35, package `com.blife_os.bisto` | in place |
| Complete schema for every block, not only the ones in use | 18 tables, `app/schemas/` |
| Migrations wired, no destructive fallback | `data/Migrations.kt` |
| Navigation: Today + Blocks, one Activity | `ui/BlifeApp.kt` |
| Dark theme in one file | `ui/theme/Theme.kt` |
| Search entry point on the main screens | `ui/search/` |
| BL logo: vector drawable + adaptive icon | `res/drawable/ic_bl_logo.xml`, `res/mipmap-anydpi-v26/` |
| All UI text in `strings.xml` | English default, Arabic in `values-ar/` |

## Phase 1 — Daily planner (done)

| Item | State |
|---|---|
| Tasks: add, complete, edit, delete | done |
| Title, date, priority, status, notes, checklist | done |
| Today view: tasks, habits, rolled over | done |
| Recurrence: daily, weekly | done |
| Cycle steps and rotating template | model + engine done, editor exposes cycle steps |
| Auto-rollover with a per-kind decision | `core/RolloverEngine.kt`, tested |
| "Why not today?" at three rollovers | cancel / pin / split |
| Reminders with WorkManager and the permission flow | done |
| Logic separated from Compose and Room | `core/`, 30 unit tests |

## Phase 2 — Smart habits (next)

- Habit streaks on top of `HabitEntity` (table exists, nothing writes it yet; habits today are
  tasks with `kind = HABIT` and a rule).
- Cycle editor that lets each step hold its own task list, not only a label.
- Daily review screen and a weekly summary.

## Phase 3 — Capture and notes

- Quick notes inbox (`quick_notes` table is ready), home-screen widget.
- Projects and Markdown notes (`projects`, `notes` ready).
- Convert a quick note into a task, project or idea.

## Phase 4 — Sleep and expenses

- Sleep tracker (`sleep_logs`), charts.
- Expenses with percentage pots and the real-vs-planned breakdown (`expenses`, `pots`, `budgets`).

## Phase 5 — Future and insights

- Ideas and goals with milestones (`ideas`, `goals`, `milestones`).
- Pomodoro on top of `time_entries`.
- Stats, heatmap, weekly review, export.

## His additions, and where they stand

| Addition | State |
|---|---|
| Time tracking | `time_entries` table, `core/TimeMath.kt` tested; screen in a later phase |
| Cycles with a day and repetition | done in Phase 1 (cycle rules, rest steps) |
| Achievements with notes | `achievements` table with a `note` column; screen later |
| Password vault | `vault_entries` table with ciphertext columns; screen deliberately disabled until the encryption layer exists |

## Deliberately not built yet

Nothing from the backlog: no sync, no subscriptions, no shopping lists, no energy-based planning.
