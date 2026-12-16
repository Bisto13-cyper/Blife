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

## Phase 4 — Sleep and expenses

- Sleep tracker (`sleep_logs`), charts.
- Expenses with percentage pots and the real-vs-planned breakdown (`expenses`, `pots`, `budgets`).

## Phase 5 — Future and insights

- Ideas and goals with milestones (`ideas`, `goals`, `milestones`).
- Pomodoro on top of `time_entries`.
- Stats, heatmap, weekly review, export.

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

## His additions, and where they stand

| Addition | State |
|---|---|
| Time tracking | `time_entries` table, `core/TimeMath.kt` tested; screen in a later phase |
| Cycles with a day and repetition | done in Phase 1 (cycle rules, rest steps) |
| Achievements with notes | `achievements` table with a `note` column; screen later |
| Password vault | done in 0.4.0, see the vault table above |

## Deliberately not built yet

Nothing from the backlog: no sync, no subscriptions, no shopping lists, no energy-based planning.
