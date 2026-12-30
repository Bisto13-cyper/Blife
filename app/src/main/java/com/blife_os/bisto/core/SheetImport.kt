package com.blife_os.bisto.core

/**
 * Import planning for sheet files (Phase 6): preview, conflict modes, merge safety,
 * asset remapping and reference resolution — all pure, so the commit step in the
 * ViewModel is a thin transaction over a plan that was already validated.
 *
 * Conflict choices, exactly as the spec names them:
 * - [ConflictMode.CREATE_NEW] (default): a new sheet/model; nothing existing changes.
 * - [ConflictMode.MERGE]: rows merge into an existing sheet by stable row id where
 *   ids exist, otherwise appended; only offered when the column identity matches,
 *   so a merge can never silently drop or misalign a column.
 * - [ConflictMode.REPLACE]: the existing sheet/model is replaced, only after the
 *   user explicitly confirms; the commit is one transaction, never a partial
 *   overwrite.
 */
enum class ConflictMode { CREATE_NEW, MERGE, REPLACE }

/** What an import file contains, shown before anything is written. */
data class SheetImportPreview(
    val title: String,
    val kind: String,
    val sourceVersion: Int,
    val columnCount: Int,
    val columnNames: List<String>,
    val rowCount: Int,
    val viewCount: Int,
    val ruleCount: Int,
    val specialRowCount: Int,
    val assetCount: Int,
    val assetBytes: Long,
    val referenceCount: Int,
    val unresolvedReferenceCount: Int,
    val groupPath: List<String>,
    val warnings: List<String>
)

object SheetImport {

    fun preview(
        payload: SheetPayload,
        unresolvedReferences: Int = payload.references.size,
        extraWarnings: List<String> = emptyList()
    ): SheetImportPreview = SheetImportPreview(
        title = payload.title,
        kind = payload.kind,
        sourceVersion = payload.sourceVersion,
        columnCount = payload.columns.size,
        columnNames = payload.columns.map { it.name },
        rowCount = payload.typed().size,
        viewCount = payload.views.size,
        ruleCount = payload.rules.size,
        specialRowCount = payload.specialRows.size,
        assetCount = payload.assets.size,
        assetBytes = payload.assets.sumOf { it.bytes.size.toLong() },
        referenceCount = payload.references.size,
        unresolvedReferenceCount = unresolvedReferences,
        groupPath = payload.groupPath,
        warnings = payload.importWarnings + extraWarnings
    )

    /**
     * References that do not resolve in this data environment (Phase 7).
     * [knownIds] holds "kind:stableId" for every local entity plus legacy
     * "person:<longId>" for pre-Phase-7 files. A snapshot reference is never
     * unresolved — its copied label is the value. Unresolved live references
     * keep their last-known label in the cell; they are never repointed at a
     * guessed target.
     */
    fun unresolvedReferences(
        payload: SheetPayload,
        knownIds: Set<String>
    ): List<BcsvReference> = payload.references.filter { reference ->
        if (reference.mode == ReferenceMode.SNAPSHOT.wire) {
            false
        } else {
            val stable = reference.targetStableId.ifBlank { reference.targetId }
            "${reference.targetKind}:$stable" !in knownIds &&
                "person:${reference.targetId}" !in knownIds
        }
    }

    fun referenceWarnings(
        payload: SheetPayload,
        knownIds: Set<String>
    ): List<String> {
        val unresolved = unresolvedReferences(payload, knownIds)
        if (unresolved.isEmpty()) return emptyList()
        val labels = unresolved.map { it.snapshotLabel.ifBlank { it.targetId } }
            .distinct().take(5)
        return listOf(
            "${unresolved.size} reference(s) do not resolve here and will stay " +
                "unresolved with their label: ${labels.joinToString(", ")}."
        )
    }

    // ---------- merge ----------

    sealed interface MergeOutcome {
        data class Ok(
            val rows: List<List<TypedCell>>,
            val rowIds: List<String>,
            val rowCreatedAt: List<Long>,
            val rowUpdatedAt: List<Long>,
            val added: Int,
            val updated: Int,
            val warnings: List<String>
        ) : MergeOutcome

        data class Refused(val reason: String) : MergeOutcome
    }

    /**
     * Merges [payload] rows into an existing sheet's rows. Safe means: the column
     * id sets are identical (order may differ — cells are remapped by id) and the
     * column types agree, so no value lands in a column of another type. Rows with
     * a stable id that already exists update that row; every other incoming row is
     * appended. Existing rows are never deleted by a merge.
     */
    fun planMerge(
        existingColumns: List<SheetColumn>,
        existingRows: List<List<TypedCell>>,
        existingRowIds: List<String>,
        existingCreatedAt: List<Long>,
        existingUpdatedAt: List<Long>,
        payload: SheetPayload
    ): MergeOutcome {
        val existingIds = existingColumns.map { it.id }
        val incomingIds = payload.columns.map { it.id }
        if (existingIds.any { it.isBlank() } || incomingIds.any { it.isBlank() }) {
            return MergeOutcome.Refused(
                "Merge needs stable column ids on both sheets; import as a new sheet instead."
            )
        }
        if (existingIds.toSet() != incomingIds.toSet()) {
            return MergeOutcome.Refused(
                "The columns do not match this sheet, so merging could misalign " +
                    "values. Import as a new sheet, or replace after confirmation."
            )
        }
        val warnings = mutableListOf<String>()
        val existingById = existingColumns.associateBy { it.id }
        for (incoming in payload.columns) {
            val existing = existingById.getValue(incoming.id)
            if (existing.effectiveType != incoming.effectiveType ||
                existing.unknownType != incoming.unknownType
            ) {
                return MergeOutcome.Refused(
                    "Column \"${incoming.name}\" has a different type in the file, " +
                        "so merging is not safe. Import as a new sheet instead."
                )
            }
            if (existing.name != incoming.name) {
                warnings += "Column \"${incoming.name}\" keeps this sheet's name " +
                    "\"${existing.name}\" after merge."
            }
        }
        val remap = incomingIds.map { existingIds.indexOf(it) }
        val rows = existingRows.map { it.toMutableList() }.toMutableList()
        val rowIds = existingRowIds.toMutableList()
        val created = existingCreatedAt.toMutableList()
        val updated = existingUpdatedAt.toMutableList()
        while (rowIds.size < rows.size) rowIds += ""
        while (created.size < rows.size) created += 0L
        while (updated.size < rows.size) updated += 0L
        var added = 0
        var updatedCount = 0
        payload.typed().forEachIndexed { index, incomingRow ->
            val cells = MutableList(existingColumns.size) { TypedCell() }
            incomingRow.forEachIndexed { columnIndex, cell ->
                remap.getOrNull(columnIndex)?.let { target -> cells[target] = cell }
            }
            val incomingId = payload.rowIds.getOrElse(index) { "" }
            val match = if (incomingId.isBlank()) -1 else rowIds.indexOf(incomingId)
            if (match >= 0) {
                rows[match] = cells
                updated[match] = maxOf(
                    updated[match],
                    payload.rowUpdatedAt.getOrElse(index) { 0L }
                )
                updatedCount++
            } else {
                rows += cells
                rowIds += incomingId
                created += payload.rowCreatedAt.getOrElse(index) { 0L }
                updated += payload.rowUpdatedAt.getOrElse(index) { 0L }
                added++
            }
        }
        if (payload.rowIds.none { it.isNotBlank() }) {
            warnings += "Rows carry no stable ids yet, so merge appended every " +
                "incoming row instead of matching existing ones."
        }
        return MergeOutcome.Ok(
            rows = rows.map { it.toList() },
            rowIds = rowIds,
            rowCreatedAt = created,
            rowUpdatedAt = updated,
            added = added,
            updated = updatedCount,
            warnings = warnings
        )
    }

    // ---------- assets ----------

    /**
     * Remaps every embedded asset to a content-addressed app path
     * (`images/<sha256>.<ext>`, or `attachments/<sha256>.<ext>` for file
     * cells) and rewrites the image/file cells and cover that pointed
     * at the file's logical paths. Identical content already on disk is reused, a
     * crafted path can never overwrite an existing file, and two different images
     * that shared a name in the file stay two different images here.
     */
    fun remapAssets(payload: SheetPayload): SheetPayload {
        if (payload.assets.isEmpty()) return payload
        val pathMap = payload.assets.associate { asset ->
            val hash = asset.sha256.ifBlank { asset.computedHash() }
            val extension = asset.path.substringAfterLast('.', "")
                .lowercase()
                .filter { it.isLetterOrDigit() }
                .take(8)
                .ifBlank { "img" }
            val folder = if (asset.path.startsWith("attachments/")) {
                "attachments"
            } else {
                "images"
            }
            asset.path to "$folder/$hash.$extension"
        }
        fun rewrite(cell: TypedCell): TypedCell =
            if ((cell.type == CellType.IMAGE ||
                    cell.type == CellType.FILE) && cell.value in pathMap
            ) {
                cell.copy(value = pathMap.getValue(cell.value))
            } else {
                cell
            }
        return payload.copy(
            typedRows = payload.typed().map { row -> row.map { rewrite(it) } },
            rows = payload.rows,
            coverUri = pathMap[payload.coverUri] ?: payload.coverUri,
            assets = payload.assets.map { asset ->
                asset.copy(
                    path = pathMap.getValue(asset.path),
                    sha256 = asset.sha256.ifBlank { asset.computedHash() }
                )
            }.distinctBy { it.path }
        )
    }
}
