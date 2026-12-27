# Blife roadmap

Where Blife actually stands, and what is deliberately next or not.
Current: debug **0.47.0** (versionCode 49), release line 0.1/1, Room
schema **v34** (48 tables, migrations 1→34, no destructive fallback),
no INTERNET permission. The build-by-build history is in `README.md`;
the Notes/Ideas/Sheets upgrade record is in
`docs/notes-ideas-sheets/PLAN.md`.

## Done

### Foundation and daily life (0.1–0.21)

Kotlin + Compose + Room + Material 3, English/Arabic strings, search,
themes/accents/gradients. Today/tasks/habits with recurrence, cycles,
auto-rollover, reminders and daily/weekly review; sleep, expenses with
budget pots, time tracking, achievements, pomodoro, insights; projects
and people; roadmap maps; memorization, ranking, debts, important
cards; encrypted password vault; Connect Bluetooth transfer.

### Notes, Ideas, Sheets upgrade (0.39–0.47, Phases 0–9)

| Phase | State |
|---|---|
| 0 Audit + baseline | done, `docs/notes-ideas-sheets/AUDIT.md` |
| 1 Notes editor stabilization | done (0.39.0) |
| 2 Notes pages/groups/settings/export | done (0.40.0, schema v29) |
| 3 Ideas on the shared document engine | done (0.41.0, schema v30) |
| 4 Sheets global vs local models | done (0.42.0, schema v31) |
| 5 Typed cells, views, conditional rules | done (0.43.0, schema v32) |
| 6 Native `.bcsv` v3 + hardened CSV | done (0.44.0) |
| 7 Stable ids, relations, live vs snapshot | done (0.45.0, schema v33) |
| 8 Bounded local version history | done (0.46.0, schema v34) |
| 9 Integration + release hardening | done locally (0.47.0); owner's device pass next |

Acceptance per spec item, with evidence and honest partials, is the
matrix in `docs/notes-ideas-sheets/PLAN.md`. Nothing in this upgrade
has been device-tested yet; `docs/notes-ideas-sheets/PHONE-TEST.md` is
the ordered checklist, starting with a backup before installing.

## Next, in sensible order

1. **Owner device pass** on 0.47.0 (backup first; migration v28→34),
   then push and watch CI. First CI run regenerates the Room schema
   identity hashes for 29–34 (placeholders until KSP runs there).
2. Fix whatever the device pass finds, in small verified slices.
3. **Sheets version history**, once document history is proven on a
   device (the storage design in `docs/notes-ideas-sheets/HISTORY.md`
   extends; do not promise branching/merging).
4. **Sheet file-attachment cells** (type already reserved in the codec),
   copied into app storage like image cells.
5. Tasks/Roadmap deeper integration with the shared relations system
   (kinds already reserved) when those modules are revisited.

## Deliberately not built

- Online sync, cloud accounts, collaboration; any INTERNET permission.
- A code editor / code blocks as a Notes feature.
- Home-screen widgets (Today and quick capture) — still backlog.
- Subscriptions and renewal reminders, shopping lists.
- Energy-based planning, which the plan rules out for good.
- Git-style branching/merging in version history.
- Rust native components without benchmark evidence (evaluated and
  rejected for history storage; see HISTORY.md).

## Historical phases (pre-0.22 summary)

The original plan shipped in order: Phase 0 foundation, Phase 1 daily
planner, Phase 2 smart habits, Phase 3 capture and notes, Phase 4 sleep
and expenses, Phase 5 ideas/goals/insights, plus vault (0.4.0) and time
tracking/achievements (0.6.0). Weekly review, note→idea conversion and
device-to-device transfer, once listed as missing here, have since
shipped. Details per build are in the README changelog.
