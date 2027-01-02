package com.blife_os.bisto.core

/**
 * Sheets version history on the Phase 8 blob/manifest infrastructure.
 *
 * A sheet version is an ordinary [HistoryCore.Manifest] with
 * ownerKind "sheet", so retention, pinning, usage accounting, cleanup
 * and damaged-version pruning — which all decode manifests and walk
 * their blob hashes — work for sheets with no special cases. The one
 * manifest page is the sheet itself; each row is a block whose blob
 * holds the row's cells, and the sheet's own fields ride in the
 * manifest's extra map. Restoring replaces the sheet's fields, rows
 * and saved views with the snapshot's; the sheet keeps its identity.
 */
object SheetHistory {

    const val OWNER_KIND = "sheet"
    const val ROW_KIND = "sheet-row"

    /** One row as captured: identity, order, cells, timestamps. */
    data class RowSnapshot(
        val stableId: String,
        val position: Int,
        val cellsJson: String,
        val createdAt: Long,
        val updatedAt: Long
    )

    /** One saved view as captured (identity is re-created on restore). */
    data class ViewSnapshot(
        val name: String,
        val kind: String,
        val configJson: String,
        val position: Int,
        val createdAt: Long,
        val updatedAt: Long
    )

    /** Everything a sheet version restores. */
    data class SheetSnapshot(
        val stableId: String,
        val title: String,
        val type: String,
        val coverUri: String?,
        val columnsJson: String,
        val bandsJson: String,
        val restrictScores: Boolean,
        val tint: String,
        val groupId: Long,
        val themeJson: String,
        val note: String,
        val specialRowsJson: String,
        val sourceModelId: Long?,
        val rulesJson: String,
        val rows: List<RowSnapshot>,
        val views: List<ViewSnapshot>
    )

    /** What changed between a stored version and the sheet now. */
    data class SheetCompare(
        val titleChanged: Boolean,
        val columnsChanged: Boolean,
        val rowsAdded: Int,
        val rowsRemoved: Int,
        val rowsChanged: Int,
        val rowsBefore: Int,
        val rowsNow: Int
    )

    /**
     * The manifest and row blobs for [snapshot]. Identical sheet
     * states produce identical manifests, so the repository's
     * hash dedupe keeps one version per distinct state.
     */
    fun toManifest(
        snapshot: SheetSnapshot
    ): Pair<HistoryCore.Manifest, List<HistoryCore.BlockSnapshot>> {
        val blobs = snapshot.rows.map { row ->
            HistoryCore.BlockSnapshot(
                id = row.stableId,
                kind = ROW_KIND,
                data = MiniJson.write(
                    MiniJson.obj(
                        "position" to MiniJson.num(row.position),
                        "createdAt" to MiniJson.num(row.createdAt),
                        "updatedAt" to MiniJson.num(row.updatedAt)
                    )
                ),
                content = row.cellsJson
            )
        }
        val manifest = HistoryCore.Manifest(
            title = snapshot.title,
            tags = "",
            ink = "auto",
            fontSp = 0f,
            coverUri = snapshot.coverUri,
            icon = "",
            extra = mapOf(
                "kind" to OWNER_KIND,
                "type" to snapshot.type,
                "columnsJson" to snapshot.columnsJson,
                "bandsJson" to snapshot.bandsJson,
                "restrictScores" to snapshot.restrictScores.toString(),
                "tint" to snapshot.tint,
                "groupId" to snapshot.groupId.toString(),
                "themeJson" to snapshot.themeJson,
                "note" to snapshot.note,
                "specialRowsJson" to snapshot.specialRowsJson,
                "sourceModelId" to (snapshot.sourceModelId?.toString() ?: ""),
                "rulesJson" to snapshot.rulesJson,
                "viewsJson" to encodeViews(snapshot.views)
            ),
            pages = listOf(
                HistoryCore.PageSnapshot(
                    stableId = snapshot.stableId,
                    paper = null,
                    background = null,
                    ink = null,
                    fontSp = null,
                    font = null,
                    blocks = blobs.map { it.id to it.hash }
                )
            )
        )
        return manifest to blobs
    }

    fun isSheetManifest(manifest: HistoryCore.Manifest): Boolean =
        manifest.extra["kind"] == OWNER_KIND

    /**
     * Reads a sheet snapshot back; [blob] resolves a blob hash to its
     * block. Null when the manifest is not a sheet version or a row
     * blob is missing (damaged history is labelled, never half-applied).
     */
    fun fromManifest(
        manifest: HistoryCore.Manifest,
        blob: (String) -> HistoryCore.BlockSnapshot?
    ): SheetSnapshot? {
        if (!isSheetManifest(manifest)) return null
        val page = manifest.pages.firstOrNull() ?: return null
        val rows = ArrayList<RowSnapshot>(page.blocks.size)
        for ((rowId, hash) in page.blocks) {
            val block = blob(hash) ?: return null
            val meta = (runCatching { MiniJson.parse(block.data) }
                .getOrNull() as? JsonValue.Obj)?.values ?: emptyMap()
            rows += RowSnapshot(
                stableId = rowId,
                position = (meta["position"] as? JsonValue.Num)
                    ?.value?.toInt() ?: rows.size,
                cellsJson = block.content,
                createdAt = (meta["createdAt"] as? JsonValue.Num)
                    ?.value?.toLong() ?: 0L,
                updatedAt = (meta["updatedAt"] as? JsonValue.Num)
                    ?.value?.toLong() ?: 0L
            )
        }
        val extra = manifest.extra
        return SheetSnapshot(
            stableId = page.stableId,
            title = manifest.title,
            type = extra["type"] ?: "SIMPLE",
            coverUri = manifest.coverUri,
            columnsJson = extra["columnsJson"] ?: "[]",
            bandsJson = extra["bandsJson"] ?: "[]",
            restrictScores = extra["restrictScores"] == "true",
            tint = extra["tint"] ?: "",
            groupId = extra["groupId"]?.toLongOrNull() ?: 0L,
            themeJson = extra["themeJson"] ?: "",
            note = extra["note"] ?: "",
            specialRowsJson = extra["specialRowsJson"] ?: "[]",
            sourceModelId = extra["sourceModelId"]?.toLongOrNull(),
            rulesJson = extra["rulesJson"] ?: "[]",
            rows = rows.sortedBy { it.position },
            views = decodeViews(extra["viewsJson"])
        )
    }

    /** Row-level summary of [before] (stored) against [now]. */
    fun compare(before: SheetSnapshot, now: SheetSnapshot): SheetCompare {
        val beforeById = before.rows.associateBy { it.stableId }
        val nowById = now.rows.associateBy { it.stableId }
        return SheetCompare(
            titleChanged = before.title != now.title,
            columnsChanged = before.columnsJson != now.columnsJson,
            rowsAdded = nowById.keys.count { it !in beforeById },
            rowsRemoved = beforeById.keys.count { it !in nowById },
            rowsChanged = nowById.count { (id, row) ->
                beforeById[id]?.let { it.cellsJson != row.cellsJson } == true
            },
            rowsBefore = before.rows.size,
            rowsNow = now.rows.size
        )
    }

    private fun encodeViews(views: List<ViewSnapshot>): String =
        MiniJson.write(
            MiniJson.arr(
                views.map { view ->
                    MiniJson.obj(
                        "name" to MiniJson.str(view.name),
                        "kind" to MiniJson.str(view.kind),
                        "configJson" to MiniJson.str(view.configJson),
                        "position" to MiniJson.num(view.position),
                        "createdAt" to MiniJson.num(view.createdAt),
                        "updatedAt" to MiniJson.num(view.updatedAt)
                    )
                }
            )
        )

    private fun decodeViews(text: String?): List<ViewSnapshot> {
        if (text.isNullOrBlank()) return emptyList()
        val parsed = runCatching { MiniJson.parse(text) }.getOrNull()
            as? JsonValue.Arr ?: return emptyList()
        return parsed.values.mapNotNull { entry ->
            val map = (entry as? JsonValue.Obj)?.values
                ?: return@mapNotNull null
            ViewSnapshot(
                name = (map["name"] as? JsonValue.Str)?.value ?: "",
                kind = (map["kind"] as? JsonValue.Str)?.value ?: "grid",
                configJson = (map["configJson"] as? JsonValue.Str)?.value
                    ?: "{}",
                position = (map["position"] as? JsonValue.Num)
                    ?.value?.toInt() ?: 0,
                createdAt = (map["createdAt"] as? JsonValue.Num)
                    ?.value?.toLong() ?: 0L,
                updatedAt = (map["updatedAt"] as? JsonValue.Num)
                    ?.value?.toLong() ?: 0L
            )
        }
    }
}
