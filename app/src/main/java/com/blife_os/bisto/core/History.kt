package com.blife_os.bisto.core

import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Bounded local version history for Notes/Ideas documents (Phase 8, spec §8,
 * PLAN §5). Pure logic only: no Android, no Room.
 *
 * Storage model — content-addressable block blobs + manifests:
 * - A block's canonical bytes (kind, data, content) are hashed with SHA-256
 *   and stored once, deflate-compressed, under that hash. Unchanged blocks
 *   are shared by every version that contains them, so a small edit stores
 *   only the blocks that actually changed. That is the incremental story;
 *   there is no diff engine to get wrong.
 * - A version is a manifest: document metadata plus, per page, the ordered
 *   list of (block id, blob hash). Every manifest is complete on its own
 *   (a checkpoint by construction), so restore never walks a delta chain
 *   and deleting any other version cannot break it.
 * - Identical consecutive versions dedupe by manifest hash.
 * - Retention cleanup is planned here as a pure function over version
 *   metadata. It can only ever name history version ids — live document
 *   data is not in its input, so cleanup cannot delete it. Pinned versions
 *   are never planned for deletion, and the newest version of each
 *   document is always kept.
 *
 * Sheets reuse this same store (ownerKind "sheet", rows as blobs);
 * see SheetHistory for the mapping.
 */
object HistoryCore {

    const val MANIFEST_VERSION = 1

    // ---- Blocks and blobs -------------------------------------------------

    /** One block as history sees it: identity, kind, child data, content. */
    data class BlockSnapshot(
        val id: String,
        val kind: String,
        val data: String,
        val content: String
    ) {
        /** Canonical bytes the blob hash is taken over. */
        fun canonical(): ByteArray =
            "$kind\u0000$data\u0000$content".toByteArray(Charsets.UTF_8)

        val hash: String get() = sha256Hex(canonical())
    }

    fun blockFromCanonical(id: String, bytes: ByteArray): BlockSnapshot? {
        val text = bytes.toString(Charsets.UTF_8)
        val first = text.indexOf('\u0000')
        if (first < 0) return null
        val second = text.indexOf('\u0000', first + 1)
        if (second < 0) return null
        return BlockSnapshot(
            id = id,
            kind = text.substring(0, first),
            data = text.substring(first + 1, second),
            content = text.substring(second + 1)
        )
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun compress(bytes: ByteArray): ByteArray {
        if (bytes.isEmpty()) return bytes
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(bytes)
        deflater.finish()
        val out = ByteArrayOutputStream(bytes.size)
        val buffer = ByteArray(8192)
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            if (count <= 0) break
            out.write(buffer, 0, count)
        }
        deflater.end()
        val compressed = out.toByteArray()
        // Never store more than the raw bytes: incompressible blocks stay raw,
        // marked by [RAW_PREFIX] so decode is unambiguous.
        return if (compressed.size + 1 < bytes.size) {
            byteArrayOf(DEFLATED_PREFIX) + compressed
        } else {
            byteArrayOf(RAW_PREFIX) + bytes
        }
    }

    /** Null when the stored bytes are damaged — callers label, never crash. */
    fun decompress(stored: ByteArray): ByteArray? {
        if (stored.isEmpty()) return ByteArray(0)
        return when (stored[0]) {
            RAW_PREFIX -> stored.copyOfRange(1, stored.size)
            DEFLATED_PREFIX -> runCatching {
                val inflater = Inflater()
                inflater.setInput(stored, 1, stored.size - 1)
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (!inflater.finished()) {
                    val count = inflater.inflate(buffer)
                    if (count <= 0) {
                        if (inflater.needsInput() || inflater.needsDictionary()) break
                        error("inflate stalled")
                    }
                    out.write(buffer, 0, count)
                    require(out.size() <= MAX_BLOB_BYTES) { "blob too large" }
                }
                inflater.end()
                out.toByteArray()
            }.getOrNull()
            else -> null
        }
    }

    private const val RAW_PREFIX: Byte = 0
    private const val DEFLATED_PREFIX: Byte = 1

    /** A single block larger than this is treated as damaged, not expanded. */
    const val MAX_BLOB_BYTES = 16 * 1024 * 1024

    // ---- Manifest ---------------------------------------------------------

    data class PageSnapshot(
        val stableId: String,
        val paper: String?,
        val background: String?,
        val ink: String?,
        val fontSp: Float?,
        val font: String?,
        /** Ordered (block id, blob hash) pairs. */
        val blocks: List<Pair<String, String>>,
        /** The page's own title (schema v35); blank in manifests written before it. */
        val title: String = "",
        // Appearance overrides added after the first manifests; absent
        // (null = inherit) in older ones, exactly as the page stored them.
        val marginColor: String? = null,
        val backgroundImage: String? = null,
        val alignment: String? = null,
        val lineSpacing: Float? = null,
        val headingScale: Float? = null,
        val accentColor: String? = null
    )

    /**
     * Everything restore needs besides the blobs themselves. [extra] carries
     * kind-specific metadata (idea status/priority/kind, note projectId…)
     * as strings so the manifest format does not fork per module.
     */
    data class Manifest(
        val title: String,
        val tags: String,
        val ink: String,
        val fontSp: Float,
        val coverUri: String?,
        val icon: String,
        val extra: Map<String, String>,
        val pages: List<PageSnapshot>
    ) {
        val blobHashes: Set<String>
            get() = pages.flatMap { page -> page.blocks.map { it.second } }.toSet()

        fun encode(): String = MiniJson.write(
            MiniJson.obj(
                "v" to MiniJson.num(MANIFEST_VERSION),
                "title" to MiniJson.str(title),
                "tags" to MiniJson.str(tags),
                "ink" to MiniJson.str(ink),
                "fontSp" to MiniJson.num(fontSp.toDouble()),
                "coverUri" to MiniJson.str(coverUri),
                "icon" to MiniJson.str(icon),
                "extra" to MiniJson.obj(
                    *extra.entries.sortedBy { it.key }
                        .map { it.key to MiniJson.str(it.value) }.toTypedArray()
                ),
                "pages" to MiniJson.arr(pages.map { page ->
                    MiniJson.obj(
                        "stableId" to MiniJson.str(page.stableId),
                        "paper" to MiniJson.str(page.paper),
                        "background" to MiniJson.str(page.background),
                        "ink" to MiniJson.str(page.ink),
                        "fontSp" to MiniJson.num(page.fontSp?.toDouble()),
                        "font" to MiniJson.str(page.font),
                        "blocks" to MiniJson.arr(page.blocks.map { (id, hash) ->
                            MiniJson.arr(listOf(MiniJson.str(id), MiniJson.str(hash)))
                        }),
                        "title" to MiniJson.str(page.title),
                        "marginColor" to MiniJson.str(page.marginColor),
                        "backgroundImage" to MiniJson.str(page.backgroundImage),
                        "alignment" to MiniJson.str(page.alignment),
                        "lineSpacing" to MiniJson.num(page.lineSpacing?.toDouble()),
                        "headingScale" to MiniJson.num(page.headingScale?.toDouble()),
                        "accentColor" to MiniJson.str(page.accentColor)
                    )
                })
            )
        )

        /** Identity of this exact document state; equal states dedupe. */
        fun hash(): String = sha256Hex(encode().toByteArray(Charsets.UTF_8))
    }

    /** Null on damaged or future-version manifests; unknown fields ignored. */
    fun decodeManifest(json: String): Manifest? = runCatching {
        val root = MiniJson.parse(json) as? JsonValue.Obj ?: return null
        val version = (root.values["v"] as? JsonValue.Num)?.value?.toInt() ?: return null
        if (version > MANIFEST_VERSION) return null
        fun str(key: String): String? = (root.values[key] as? JsonValue.Str)?.value
        val extra = (root.values["extra"] as? JsonValue.Obj)?.values
            ?.mapValues { (_, value) -> (value as? JsonValue.Str)?.value ?: "" }
            ?: emptyMap()
        val pages = ((root.values["pages"] as? JsonValue.Arr)?.values ?: emptyList())
            .map { pageValue ->
                val page = pageValue as JsonValue.Obj
                fun pStr(key: String): String? = (page.values[key] as? JsonValue.Str)?.value
                val blocks = ((page.values["blocks"] as? JsonValue.Arr)?.values ?: emptyList())
                    .map { blockValue ->
                        val pair = (blockValue as JsonValue.Arr).values
                        (pair[0] as JsonValue.Str).value to (pair[1] as JsonValue.Str).value
                    }
                PageSnapshot(
                    stableId = pStr("stableId") ?: "",
                    paper = pStr("paper"),
                    background = pStr("background"),
                    ink = pStr("ink"),
                    fontSp = (page.values["fontSp"] as? JsonValue.Num)?.value?.toFloat(),
                    font = pStr("font"),
                    blocks = blocks,
                    // Absent in manifests written before page titles: untitled.
                    title = pStr("title") ?: "",
                    marginColor = pStr("marginColor"),
                    backgroundImage = pStr("backgroundImage"),
                    alignment = pStr("alignment"),
                    lineSpacing = (page.values["lineSpacing"] as? JsonValue.Num)
                        ?.value?.toFloat(),
                    headingScale = (page.values["headingScale"] as? JsonValue.Num)
                        ?.value?.toFloat(),
                    accentColor = pStr("accentColor")
                )
            }
        Manifest(
            title = str("title") ?: "",
            tags = str("tags") ?: "",
            ink = str("ink") ?: "",
            fontSp = (root.values["fontSp"] as? JsonValue.Num)?.value?.toFloat() ?: 0f,
            coverUri = str("coverUri"),
            icon = str("icon") ?: "",
            extra = extra,
            pages = pages
        )
    }.getOrNull()

    // ---- Policy -----------------------------------------------------------

    data class Policy(
        val enabled: Boolean = true,
        /** Minutes of editing between automatic captures; 0 = close/manual only. */
        val intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
        val maxVersionsPerDocument: Int = DEFAULT_MAX_VERSIONS,
        val maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES,
        /** Days unpinned versions are kept; 0 = no age limit. */
        val retentionDays: Int = DEFAULT_RETENTION_DAYS
    ) {
        companion object {
            const val DEFAULT_INTERVAL_MINUTES = 10
            const val DEFAULT_MAX_VERSIONS = 30
            const val DEFAULT_MAX_TOTAL_BYTES = 25L * 1024 * 1024
            const val DEFAULT_RETENTION_DAYS = 90
        }
    }

    enum class Trigger { CLOSE, INTERVAL, MANUAL, RESTORE_SAFETY, DELETE_SAFETY }

    /**
     * Whether a capture should happen now. Content equality (manifest hash)
     * is checked by the caller; this is only the timing/consent gate, so no
     * keystroke can ever spam history: interval captures are minutes apart,
     * close captures once per editing session.
     */
    fun shouldCapture(
        policy: Policy,
        trigger: Trigger,
        lastCaptureAt: Long,
        now: Long
    ): Boolean {
        if (trigger == Trigger.MANUAL || trigger == Trigger.RESTORE_SAFETY) return true
        if (!policy.enabled) return false
        return when (trigger) {
            Trigger.CLOSE, Trigger.DELETE_SAFETY -> true
            Trigger.INTERVAL -> policy.intervalMinutes > 0 &&
                now - lastCaptureAt >= policy.intervalMinutes * 60_000L
            Trigger.MANUAL, Trigger.RESTORE_SAFETY -> true
        }
    }

    // ---- Retention --------------------------------------------------------

    /** The metadata cleanup planning needs. No live data, by construction. */
    data class VersionMeta(
        val id: Long,
        val ownerKind: String,
        val ownerStableId: String,
        val createdAt: Long,
        val pinned: Boolean,
        /** Incremental bytes this version added (manifest + new blobs). */
        val sizeBytes: Long,
        val blobHashes: Set<String>
    )

    data class CleanupPlan(
        /** Version ids to delete, oldest first. Never pinned, never newest-per-document. */
        val deleteVersionIds: List<Long>,
        /** Blob hashes that become unreferenced once those versions go. */
        val deleteBlobHashes: Set<String>,
        /** Bytes actually freed (deleted manifests + orphaned blobs). */
        val freedBytes: Long,
        /** True when pinned versions alone exceed the cap — warn, never delete. */
        val pinnedExceedsCap: Boolean,
        val usageBeforeBytes: Long,
        val usageAfterBytes: Long
    )

    /**
     * Plan retention cleanup. Order: age limit, then per-document count,
     * then the global byte cap — always oldest unpinned first, always
     * keeping each document's newest version. [blobSizes] maps hash to
     * stored (compressed) size; [manifestSizes] maps version id to its
     * manifest byte size. Usage = all blobs + all manifests.
     */
    fun planCleanup(
        versions: List<VersionMeta>,
        blobSizes: Map<String, Long>,
        manifestSizes: Map<Long, Long>,
        policy: Policy,
        now: Long
    ): CleanupPlan {
        val usageBefore = blobSizes.values.sum() + manifestSizes.values.sum()
        val newestPerDocument = versions
            .groupBy { it.ownerKind to it.ownerStableId }
            .values.mapNotNull { group -> group.maxByOrNull { it.createdAt }?.id }
            .toSet()
        fun eligible(version: VersionMeta): Boolean =
            !version.pinned && version.id !in newestPerDocument

        val doomed = linkedSetOf<Long>()
        val byAge = versions.filter { eligible(it) }.sortedBy { it.createdAt }

        // 1. Age limit.
        if (policy.retentionDays > 0) {
            val cutoff = now - policy.retentionDays * 86_400_000L
            byAge.filter { it.createdAt < cutoff }.forEach { doomed += it.id }
        }
        // 2. Per-document count (pinned and newest already exempt).
        if (policy.maxVersionsPerDocument > 0) {
            versions.groupBy { it.ownerKind to it.ownerStableId }.values.forEach { group ->
                val kept = group.filter { it.id !in doomed }.sortedByDescending { it.createdAt }
                kept.drop(policy.maxVersionsPerDocument)
                    .filter { eligible(it) }
                    .forEach { doomed += it.id }
            }
        }
        // 3. Global byte cap, oldest eligible first, until under the cap
        //    or only pinned/newest versions remain.
        fun usageAfterDoomed(): Long {
            val survivingHashes = versions.filter { it.id !in doomed }
                .flatMap { it.blobHashes }.toSet()
            val blobBytes = blobSizes.entries
                .filter { it.key in survivingHashes }.sumOf { it.value }
            val manifestBytes = manifestSizes.entries
                .filter { it.key !in doomed }.sumOf { it.value }
            return blobBytes + manifestBytes
        }
        if (policy.maxTotalBytes > 0) {
            for (candidate in byAge) {
                if (usageAfterDoomed() <= policy.maxTotalBytes) break
                if (candidate.id !in doomed) doomed += candidate.id
            }
        }

        val survivingHashes = versions.filter { it.id !in doomed }
            .flatMap { it.blobHashes }.toSet()
        val orphanedBlobs = blobSizes.keys - survivingHashes
        val usageAfter = usageAfterDoomed()
        val pinnedBytes = run {
            val pinnedHashes = versions.filter { it.pinned }
                .flatMap { it.blobHashes }.toSet()
            blobSizes.entries.filter { it.key in pinnedHashes }.sumOf { it.value } +
                manifestSizes.entries
                    .filter { entry -> versions.any { it.id == entry.key && it.pinned } }
                    .sumOf { it.value }
        }
        return CleanupPlan(
            deleteVersionIds = versions.filter { it.id in doomed }
                .sortedBy { it.createdAt }.map { it.id },
            deleteBlobHashes = orphanedBlobs,
            freedBytes = usageBefore - usageAfter,
            pinnedExceedsCap = policy.maxTotalBytes > 0 && pinnedBytes > policy.maxTotalBytes,
            usageBeforeBytes = usageBefore,
            usageAfterBytes = usageAfter
        )
    }

    /** Near-limit warning threshold: at or above 85% of the cap. */
    fun nearLimit(usageBytes: Long, policy: Policy): Boolean =
        policy.maxTotalBytes > 0 && usageBytes * 100 >= policy.maxTotalBytes * 85

    // ---- Compare ----------------------------------------------------------

    enum class ChangeKind { ADDED, REMOVED, CHANGED }

    data class BlockChange(
        val blockId: String,
        val kind: ChangeKind,
        val pageIndex: Int,
        val before: String?,
        val after: String?
    )

    data class Comparison(
        val titleBefore: String,
        val titleAfter: String,
        val changes: List<BlockChange>
    ) {
        val identical: Boolean get() = changes.isEmpty() && titleBefore == titleAfter
    }

    /**
     * Block-level comparison of two manifests. [textOf] resolves a blob hash
     * to its block content (null = blob missing/damaged, shown as such).
     * Blocks are matched by identity, so a moved block is not a change.
     */
    fun compare(
        before: Manifest,
        after: Manifest,
        textOf: (String) -> String?
    ): Comparison {
        fun index(manifest: Manifest): Map<String, Pair<Int, String>> {
            val map = linkedMapOf<String, Pair<Int, String>>()
            manifest.pages.forEachIndexed { pageIndex, page ->
                page.blocks.forEach { (id, hash) -> map[id] = pageIndex to hash }
            }
            return map
        }
        val beforeIndex = index(before)
        val afterIndex = index(after)
        val changes = mutableListOf<BlockChange>()
        afterIndex.forEach { (id, pageAndHash) ->
            val (pageIndex, hash) = pageAndHash
            val old = beforeIndex[id]
            when {
                old == null -> changes += BlockChange(
                    id, ChangeKind.ADDED, pageIndex, null, textOf(hash)
                )
                old.second != hash -> changes += BlockChange(
                    id, ChangeKind.CHANGED, pageIndex, textOf(old.second), textOf(hash)
                )
            }
        }
        beforeIndex.forEach { (id, pageAndHash) ->
            if (id !in afterIndex) {
                changes += BlockChange(
                    id, ChangeKind.REMOVED, pageAndHash.first, textOf(pageAndHash.second), null
                )
            }
        }
        return Comparison(before.title, after.title, changes)
    }

    /** Simple line diff for one changed block: lines only in before/after. */
    fun lineDiff(before: String, after: String): Pair<List<String>, List<String>> {
        val beforeLines = before.lines()
        val afterLines = after.lines()
        // Longest-common-subsequence on lines; blocks are small.
        val table = Array(beforeLines.size + 1) { IntArray(afterLines.size + 1) }
        for (i in beforeLines.indices.reversed()) {
            for (j in afterLines.indices.reversed()) {
                table[i][j] = if (beforeLines[i] == afterLines[j]) {
                    table[i + 1][j + 1] + 1
                } else {
                    maxOf(table[i + 1][j], table[i][j + 1])
                }
            }
        }
        val removed = mutableListOf<String>()
        val added = mutableListOf<String>()
        var i = 0
        var j = 0
        while (i < beforeLines.size && j < afterLines.size) {
            when {
                beforeLines[i] == afterLines[j] -> { i++; j++ }
                table[i + 1][j] >= table[i][j + 1] -> removed += beforeLines[i++]
                else -> added += afterLines[j++]
            }
        }
        while (i < beforeLines.size) removed += beforeLines[i++]
        while (j < afterLines.size) added += afterLines[j++]
        return removed to added
    }
}
