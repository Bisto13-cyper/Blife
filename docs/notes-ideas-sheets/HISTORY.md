# Version history (Phase 8) — design, benchmark, Rust decision

Scope per PLAN §5: Notes/Ideas documents only. Sheets history waits until
document history is proven on a device.

## Storage design

- **Blobs** (`history_blobs`): a block's canonical bytes
  (`kind␀data␀content`) hashed with SHA-256, stored once, deflate-compressed
  (raw when incompressible, prefix-marked). Content-addressed: unchanged
  blocks are shared by every version and document that contains them, so a
  small edit stores only the blocks that changed. Blob integrity is verified
  on read (decompressed bytes must hash to the key).
- **Versions** (`history_versions`): a complete manifest per version —
  document metadata plus, per page, ordered (block id, blob hash) pairs.
  Every manifest is a checkpoint by construction; restore never walks a
  delta chain, and deleting any other version cannot break it. Identical
  consecutive states dedupe by manifest hash.
- **Keying**: owner kind + stable UUID (Phase 7), never Long id or title.
  Renaming a document keeps its history; idea→note move rekeys versions to
  the note; plain delete removes versions in the same transaction (delete
  dialogs warn with the count first).
- **Restore**: captures the current state first as a labelled safety
  version (restore is reversible), then reconstructs pages/blocks/metadata
  in one transaction, preserving document stableId/relations and page/block
  identities where still free. Missing image/attachment files are reported,
  never a crash; damaged blocks restore empty and are counted.
- **Cleanup**: pure planner (`HistoryCore.planCleanup`) over version
  metadata only — live data is not in its input, so cleanup cannot delete
  it. Order: age limit → per-document count → global byte cap, oldest
  unpinned first, pinned always exempt, newest version per document always
  kept. Applied as manifests-first, then orphaned blobs, one transaction
  (crash-safe: worst case is orphaned blobs the next cleanup reclaims).
  Pinned-alone-over-cap warns instead of deleting.
- **Triggers**: on editor close (top-bar back or dispose, deduped,
  non-cancellable), every N minutes while editing (default 10), manual
  "Save version" with optional label. No per-keystroke capture; hashing and
  compression run off the main thread. Retention cleanup runs after a
  capture that actually stored something, not on its own timer.
- **Defaults**: enabled, 10-minute interval, 30 versions per document,
  25 MB total cap (choices 5/25/50 MB — kept well under the backup format's
  128 Mi-char file cap, since blobs travel base64 inside backup JSON),
  90-day retention for unpinned versions.
- **Backup**: history tables and `history_*` preferences round-trip through
  generic Backup v2 with no special code; restoring a pre-history backup
  clears local history with a warning (mirroring relations), and damaged
  manifests/orphaned blobs are pruned after restore. Auto Backup already
  covers the database and preferences.

## Benchmark (VM, Kotlin implementation, 2026-12-27)

Representative large document: 200 blocks / 5 pages, 73,252 raw bytes.
50 versions, 2 blocks edited per version:

- Blobs stored: 298 (200 initial + 98 changed), 48,554 bytes compressed.
- Manifests: 783,850 bytes total (~15.7 KB/version at 200 blocks — the
  manifest, not the blobs, dominates for very large documents).
- History total: 832,404 bytes vs 3,662,600 for full copies — **4.4× smaller**.
- Capture pipeline (hash + compress new blobs + manifest encode):
  ~57 ms/version on this throttled VM (1.5 shared CPUs); a typical
  10-block document: ~0.64 ms. Decompressing 200 blocks: ~4.8 ms.

## Rust decision: not adopted

Capture is tens of milliseconds for an unusually large document on a
throttled VM, sub-millisecond for typical documents, and runs off the main
thread on close/interval/manual triggers — there is no measured bottleneck
for Rust to remove, and it would add NDK build/binary-size/integration cost
to every build. Revisit only if device profiling shows history capture
janking or draining battery; the storage format does not depend on the
implementation language.
