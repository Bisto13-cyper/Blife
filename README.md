# Blife

## What is in this build (0.11.1: five rooms, notes and works)

The home screen is now five tabs, with a profile strip above them. Nothing from earlier releases
was removed: every screen that used to live in the blocks list is still there, one tap away from
the list icon on the first tab.

- **Tasks** (tab 1): exactly the Today screen, unchanged: today's tasks, habits and everything
  rolled over, the one thing, quick capture, review and settings.
- **Ideas** (tab 2): a notebook. Each idea has a title and a body, and the editor toolbar puts a
  marker at the front of every selected line: `•`, `°`, `٭`, `1.` numbering that starts at any
  number the writer types, and Roman numerals `I. II. III.`. Tapping a style again replaces the
  marker instead of stacking it, and Return inside a list continues the numbering.
- **Sheets** (tab 3): a shelf of tables, each with a title and an optional cover picture.
  - `Simple` is a plain table.
  - `Exames` is an exam tracker: subject, exam name, mark, out of, and a percentage the app works
    out itself, coloured by the bands set in that sheet's own settings (85+ green, 70+ blue,
    50+ amber, below that red, all editable).
  - `Ber` is a running sheet: rows of values, a total at the bottom, and each row's share of that
    total beside it.
  - Columns can be added to any sheet. Numbers are read the way a person types them, including
    Arabic-Indic digits and a comma decimal separator.
- **Notes** (tab 4): full notes, not the inbox. Title, Markdown body, pin, search as you type,
  a preview that renders headings, lists, quotes and code, and the same marker toolbar as Ideas.
- **Works** (tab 5): the projects list, and each project now has a cover picture, a **People**
  section (name, what they do on it, their photo, tap to edit), and a **Work** section listing the
  tasks on that project with a picture per job - tap the square to add or remove one.
- **Profile**: a picture in a circle at the top left, an emoji, a name and one line about you.
  Tap it to change any of the four. Stored in preferences, never sent anywhere.
- **Four more pinned accents**: navy, crimson (#B60C26), emerald (#006A4E) and rose (#CD9575),
  alongside silver, blue, green, amber and red. The accent row scrolls now that there are nine.

Schema: version 4, with a written migration from 3 that only adds the two sheet tables. No existing
table is touched, so everything already in the app opens exactly as it did.

### Ideas I added on top of the spec

Each one has its own switch in Settings, and with it off the feature is exactly as specified.

- **Exam average** (`SHEET_EXAM_AVERAGE`, on): the average of every exam percentage at the top of an
  Exames sheet.
- **Biggest row on Ber** (`SHEET_BER_TOP`, on): the row with the highest value is tinted.

### Honest state of this build

Everything above is compiled and unit tested (157 tests). No device and no emulator ran it, so no
screen in this release has been seen running; the things most likely to look wrong on a real phone
are the sheet rows on a narrow screen, the marker toolbar spacing, and the five-tab bar with the
profile strip above it. A task that is not on a project has no picture field yet: pictures are
attached from a project's Work list.


A personal life OS for Android: one dark, quiet app that tells you what today is, and moves
what you did not finish to tomorrow by itself.

Kotlin, Jetpack Compose, Room, Material 3, WorkManager. Package `com.blife_os.bisto`.

## What was in 0.8.0: every block of the plan

- **Today**: today's tasks, habits and everything rolled over, in one screen.
- **Tasks**: add, edit, complete, skip, delete. Title, notes, date, priority, status, checklist.
- **Recurrence**: once, daily, weekly (pick the days), and cycle (`Workout A, Workout B, Workout C, Rest`).
  A cycle walks one step per day and a step named `Rest` produces no task.
- **Auto-rollover**: anything unfinished when a day closes moves to tomorrow and its counter goes up.
  Habits and cycle tasks follow their own rule instead: by default they are marked *missed* rather
  than dragged along, because pushing leg day to tomorrow is not always what you meant.
- **Why not today?**: at three rollovers the app asks, and offers cancel, pin or split.
- **Reminders**: WorkManager plus notifications, with the Android 13 permission flow.
- **Habits**: their own screen with a streak, best streak and a 30 day adherence figure, all
  computed from what you actually completed. Daily or chosen weekdays.
- **Cycle days with their own lists**: write `Push: bench, ohp; Pull: rows; Legs: squat; Rest`
  and each day arrives with its own tasks; a Rest day creates nothing.
- **Daily review**: what got done, what was missed, what is still open, what moved, and what
  tomorrow already holds.
- **Password vault**: unlocked with fingerprint or the device PIN, entries encrypted with AES-GCM
  under a key held in the Android Keystore, auto-lock after three idle minutes and on leaving the
  app, clipboard cleared 30 seconds after a copy, a generator, folders, search inside the vault, and
  an export file encrypted under its own passphrase. Screenshots and the recents thumbnail are
  blocked while the vault is open.
- **Quick capture**: one field at the top of the inbox. Type, send, done; the note lands in time order
  and can be turned into a task or a project with one tap.
- **Projects and notes**: a project has a status and a description, and holds Markdown notes.
  Headings, lists, quotes, code fences and rules render when you read them back.
- **Time tracking**: start and stop a session on a label or a project. The open session is a database
  row, so it keeps counting across an app kill or a reboot. Totals for today, per project this week,
  and the last seven days, plus a card showing which cycle step today is and what comes next.
- **Achievements**: a timeline of what you finished, with a note on how it went and an optional link
  to the project it came from.
- **Sleep**: one tap to sleep, one tap to wake, a correction dialog for either time, a seven or
  thirty day chart drawn by hand, and the average.
- **Expenses**: a monthly budget split into pots by percentage, each showing allocated, spent and
  left, plus the actual breakdown by category and the month's entries.
- **Ideas and goals**: ideas with a status you move by tapping, goals cut into milestones.
- **Focus**: a 25 or 50 minute pomodoro that records real time against a project.
- **Insights**: a twelve week heatmap, this week's numbers, and export to JSON or Markdown with a
  JSON import that adds rows back without overwriting anything.
- **Search**: one box in the top bar on the main screens, across every block that has rows.
- **Blocks**: every block from the plan is listed with its phase. The password vault is listed and
  deliberately not clickable: its table exists, the screen does not, and it does not pretend to.

## Build it

Requirements: JDK 17, Android SDK with platform 35 and build-tools 35.

```bash
./gradlew assembleDebug          # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # unit tests for the logic
./gradlew lintDebug              # Android lint
```

Or open the folder in Android Studio (Ladybug or newer), let it sync, and press Run.
`local.properties` is not in the package; Android Studio writes it with your SDK path, and CI
uses the SDK that the runner already has.

## Put it on GitHub

1. Create an empty repository (no README, no .gitignore).
2. From the unzipped folder:

```bash
git init
git add .
git commit -m "Blife Phase 0 + Phase 1"
git branch -M main
git remote add origin https://github.com/<you>/blife.git
git push -u origin main
```

3. Open the **Actions** tab. `Build debug APK` runs on the push.
4. Open the run, scroll to **Artifacts**, download `blife-debug-<short sha>`.
   Inside it is `app-debug.apk`, which you can install on the phone directly.

### Workflows

| File | When | What it does |
|---|---|---|
| `.github/workflows/build.yml` | every push, every pull request, manual | JDK 17, cached Gradle, `assembleDebug`, uploads the APK (and `mapping.txt` when it exists) as `blife-debug-<short sha>` |
| `.github/workflows/check.yml` | every push, every pull request, manual | `testDebugUnitTest` and `lintDebug` as two jobs; both reports are uploaded even when the job fails |
| `.github/workflows/release.yml` | tag `v*` or manual | signed release APK when the four secrets exist, otherwise an unsigned release APK plus a warning in the run summary |

All three pin their actions, set `permissions: contents: read`, and use a `concurrency` group that
cancels superseded runs.

### Signing secrets (only for the release workflow)

Add these under **Settings → Secrets and variables → Actions**:

| Secret | What it is |
|---|---|
| `BLIFE_KEYSTORE_BASE64` | `base64 -w 0 blife-release.jks` |
| `BLIFE_KEYSTORE_PASSWORD` | the keystore password |
| `BLIFE_KEY_ALIAS` | the key alias inside the keystore |
| `BLIFE_KEY_PASSWORD` | the key password |

No keystore is committed. Without these four, the release job still builds, unsigned, and says so.
The Gradle side reads them as `-Pblife.storeFile`, `-Pblife.storePassword`, `-Pblife.keyAlias`,
`-Pblife.keyPassword` or the matching `BLIFE_*` environment variables.

## Troubleshooting

**The Actions run fails at "Check out" with `couldn't find remote ref <sha>:refs/remotes/origin/main`.**

Look at the commit id in that message. If it is 64 characters long, the repository uses the SHA-256
object format (GitHub creates these when the repo is made with `git init --object-format=sha256`).
`actions/checkout` before v6.0.3 initialises a plain SHA-1 repository and then tries to fetch a
SHA-256 commit, which git refuses. The fix is already in the workflows here: `actions/checkout@v7`
with `fetch-depth: 0`, plus `GIT_DEFAULT_HASH: sha256` in the job environment. GitHub also does not
serve fetch-by-commit-SHA for SHA-256 repositories, which is why the full fetch by branch ref is
required rather than a shallow checkout.

If you copied these workflows into an older project, make the same three changes: bump the checkout
action to v7, set `fetch-depth: 0`, and set `GIT_DEFAULT_HASH: sha256` on the job.

**The run is red but the log has no error.** Open the failing job, not the summary. `check.yml` runs
two independent jobs (tests, lint) and a red run usually means one of them; the reports are uploaded
as artifacts even when a job fails.

## Where things live

```
app/src/main/java/com/blife_os/bisto/
  core/            pure Kotlin: recurrence, rollover, time math. No Android imports at all.
  data/            Room entities, DAOs, database, mappers, repositories.
  ui/              Compose: theme, today, blocks, search, task editor, shared components.
  work/            WorkManager jobs: daily maintenance, reminders.
  notifications/   channel and notification builder.
app/src/test/      46 unit tests for core/ (no device, no Robolectric).
docs/ARCHITECTURE.md  why the code is split this way, and the rules a change must keep.
ROADMAP.md         his phases, what exists, what is next.
```

## Notes

- `docs/` and `ROADMAP.md` are the map for the next phase; read them before changing the schema.
- The database schema of version 1 is exported to `app/schemas/` by Room. Commit it with any schema
  change, and write the migration next to it. Destructive fallback is not enabled.
