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

## Phase 2 — Smart habits (done, 0.3.0)

| Item | State |
|---|---|
| Habits as their own row, created from the Habits screen | done |
| Streaks and adherence computed from real history | `core/HabitStreak.kt`, tested |
| Cycle steps with their own task lists | `cycle_step_tasks` table, schema v2 with a migration |
| Rotating templates driven by CycleState | done |
| "Why not today?" for habits = missed, not rolled | `MissedPolicy`, tested |
| Daily review: done, missed, open, rolled, tomorrow | `core/DailyReview.kt`, tested |

## Phase 2b — Weekly review

- The same review aggregated over seven days, once the daily one has been used.

## Phase 3 — Capture and notes (done, 0.5.0)

| Item | State |
|---|---|
| Capture in the inbox screen: type, send, done | done |
| Inbox in time order | done |
| Convert a note into a task or a project | done, the note records what it became |
| Projects with status and description | done |
| Markdown notes inside a project | done, with a small renderer (`core/MarkdownLite.kt`, tested) |
| Search across notes, quick notes, projects | already in the global search from 0.2.0 |

Still missing from this block: the home-screen widget, and converting a note into an idea (the ideas
screen arrives with Phase 5).

## Phase 4 — Sleep and expenses (done, 0.7.0)

| Item | State |
|---|---|
| One tap to sleep, one tap to wake | done |
| Manual correction of either time | done, with a note field |
| Seven and thirty day chart | done, drawn with Compose Canvas, no chart library |
| Average and recent nights | done, `core/SleepStats.kt`, tested |
| Monthly budget | done |
| Pots by percentage with allocated / spent / left and a progress bar | done, `core/BudgetMath.kt`, tested to the piastre |
| Planned versus actual by category | done |
| Expense entry with amount, category, pot, date | done |

Not done: subscriptions and renewal reminders (still backlog), and a month-over-month comparison.

## Phase 5 — Future and insights (done, 0.8.0)

| Item | State |
|---|---|
| Ideas with a status you cycle by tapping | done |
| Goals cut into milestones with a done count | done |
| Pomodoro tied to a project, recorded as real time | done, it writes a time entry so it survives a kill |
| Twelve week heatmap of finished tasks | done, Compose Canvas |
| Weekly review: done, rolled, tracked, sleep, spend, achievements | done, `core/WeeklyReview.kt`, tested |
| Export JSON and Markdown | done |
| Import the JSON back | done, adds rows, never overwrites |

Not done: the home-screen widgets, cross-device sync (both still backlog), and editing an existing
goal's title.

## Vault (0.4.0, done)

| Item | State |
|---|---|
| AES-GCM encryption under an Android Keystore key | done, `core/vault/` + `data/vault/` |
| Biometric unlock with device credential fallback | done, `ui/vault/VaultUnlock.kt` |
| Auto-lock: 3 idle minutes, and on leaving the app | done |
| Clipboard cleared 30 seconds after a copy | done |
| Password generator with entropy estimate | done, tested |
| Folders and search inside the vault | done |
| Encrypted export under its own passphrase | done, PBKDF2 210k + AES-GCM, tested |
| Screenshot blocking on vault screens | done, `FLAG_SECURE` |

Threat model, stated plainly: this protects the ciphertext in the database and the person holding an
unlocked phone. It does not defend against a rooted device with the app running, because the Keystore
will decrypt for that process too.

## Time tracking and achievements (0.6.0, done)

| Item | State |
|---|---|
| Start and stop a session | done |
| The open session lives in the database, so it survives the app being killed | done |
| Time today, per project for the week, and the last seven days | done, `core/TimeAggregator`, tested |
| Sessions that cross midnight split between the days | done, tested |
| The cycle-aware view: which step today is, and whether it repeats | done, `core/CycleToday`, tested |
| Achievements with title, note, date and an optional project link | done, shown as a timeline |

## His additions, and where they stand

| Addition | State |
|---|---|
| Time tracking | done in 0.6.0 |
| Cycles with a day and repetition | done in Phase 1 (cycle rules, rest steps) |
| Achievements with notes | done in 0.6.0, with an optional link to the project that earned it |
| Password vault | done in 0.4.0, see the vault table above |

## Deliberately not built yet

- Widgets (Today and quick capture).
- Cross-device sync.
- Subscriptions and renewal reminders, shopping lists.
- Energy-based planning, which the plan rules out for good.
