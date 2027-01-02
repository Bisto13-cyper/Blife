# Blife — Open Questions (owner approval needed)

> Each question: context, options, recommendation. Nothing here is
> decided by the design documents; phases in `ROADMAP.md` name their
> gate. The owner's request for this package was truncated at
> "How conditional setting…" — Q7 covers that interpretation, and any
> remaining part of the original message should be folded in when sent.

## Q1. Main Tab customization rules
Context: today 5 fixed tabs (Tasks/Ideas/Sheets/Notes/Works).
Options: (a) choose 3–6 tabs + order + start tab, rest in sidebar/
Blocks; (b) fixed 5 slots, choose which sections fill them;
(c) order/start only, set fixed.
**Recommendation:** (a) — real customization, shell already renders a
list; minimum 3 prevents a dead-end UI, maximum 6 keeps targets usable.

## Q2. Search index (FTS) or LIKE providers?
Context: global search is SQL LIKE over 6 kinds; proposal completes
coverage with per-section providers first.
Options: (a) providers only, measure on device; (b) FTS4 index table
now (migration + backfill + index maintenance on every write).
**Recommendation:** (a) — no migration until performance proves need;
Arabic folding/ranking matter more than raw speed at personal scale.

## Q3. Notifications: actions and exact alarms?
Context: reminders are WorkManager one-shots + sweep; no snooze, no
actions, tap opens Home.
Options: (a) tap-to-item + reliability fixes only; (b) + snooze/done
actions; (c) + exact alarms (new permission, Play-policy surface).
**Recommendation:** (a) now, (b) if wanted after phone round, (c) only
if reminder precision is a real complaint.

## Q4. Scheduled local backup?
Context: backup is manual (Insights) + Android Auto Backup.
Options: (a) none; (b) scheduled backup v2 to user-chosen SAF folder
(daily/weekly, keep N); (c) also on app close.
**Recommendation:** (b) — offline, user-owned folder, closes the
"forgot to back up before phone round" risk. No cloud involved.

## Q5. Adaptive layout breakpoints and defaults
Context: phone-first UI; proposal adds width classes + rail shell +
per-section two-pane policies.
Options: (a) Material window-size classes (compact <600dp, medium
600–840, expanded >840); (b) custom breakpoints.
**Recommendation:** (a) standard classes; editor keeps three regions
at all widths; Sheets/Roadmap opt into two-pane first.

## Q6. Vault and app lock
Context: vault gate is UI-level (key not auth-bound), no import UI,
no app-wide lock; backup carries ciphertext without key.
Options: (a) import UI + backup warning only; (b) + optional app lock;
(c) + auth-bound Keystore key (stronger, but unlock friction and
recovery risk if biometrics change).
**Recommendation:** (a) immediately, (b) as opt-in setting, (c) only
with a recovery-passphrase flow designed first.

## Q7. Conditional settings interpretation
Context: request truncated at "How conditional setting…".
Proposal (SETTINGS-SYSTEM §7): declarative conditions in definitions;
HIDE for irrelevant rows, DISABLE_WITH_REASON for dependencies;
hidden keeps stored value; master-toggle-off sub-rows stay visible
but inert (current behaviour).
**Recommendation:** approve as written, or state where hide-vs-disable
should differ. Also: send the rest of the original message if more
sections followed.

## Q8. Backup UI placement
Context: whole-app backup lives inside Insights; settings hub has
history policy but not backup.
Options: (a) leave in Insights; (b) move to Settings → Data & Storage;
(c) both doors, one screen.
**Recommendation:** (c) — discoverable in Settings, muscle memory in
Insights preserved.

## Q9. Transfer (Connect) scope honesty
Context: catalog checkboxes mostly do nothing; vault selectable but
never sent; notes/ideas payloads are legacy-body subsets.
Options: (a) implement selections + full payloads; (b) remove
unimplemented choices, label partial payloads, ship honesty first;
(c) retire Connect in favour of backup files.
**Recommendation:** (b) immediately (misleading UI is a bug), then (a)
per kind by value; vault over Bluetooth only with encrypted send +
explicit approval.

## Q10. Feature toggles policy
Context: 6 toggles hide UI features; rule: hiding ≠ disabling.
Options: (a) toggles only for optional surfaces; (b) toggle per
section (hide whole sections from tabs/sidebar/Blocks).
**Recommendation:** (a) plus Main Tab config covers section hiding;
section toggles would duplicate navigation customization.

## Q11. Widgets / share target / deep links
Context: backlog since 0.47; all change manifest surface.
Options: (a) stay excluded; (b) Today + quick-capture widgets;
(c) share-target into Inbox.
**Recommendation:** (a) until architecture phases land; then (c)
first — smallest surface, feeds existing Inbox conversion.

## Q12. Release line
Context: release is 0.1/vc1, unminified, untouched through all debug
rounds.
Options: (a) keep debug-only development; (b) define a release
milestone (minify, signing, store listing) after a full phone pass.
**Recommendation:** (a) until the owner calls a release; architecture
work must not silently become release work.
