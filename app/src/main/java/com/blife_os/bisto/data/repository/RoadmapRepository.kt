package com.blife_os.bisto.data.repository

import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.core.Blr
import com.blife_os.bisto.data.entity.RoadmapBlockEntity
import com.blife_os.bisto.core.ItemKind
import com.blife_os.bisto.data.entity.RoadmapEntity
import com.blife_os.bisto.data.entity.RoadmapEdgeEntity
import com.blife_os.bisto.data.entity.RoadmapPersonEntity
import com.blife_os.bisto.data.entity.RoadmapItemEntity
import com.blife_os.bisto.data.entity.RoadmapSheetEntity
import com.blife_os.bisto.data.entity.RoadmapSheetRowEntity
import kotlinx.coroutines.flow.Flow

/** The maps, the blocks on them and the lines inside a block. */
class RoadmapRepository(private val db: BlifeDatabase) {

    fun observeRoadmaps(): Flow<List<RoadmapEntity>> = db.roadmapDao().observeAll()
    fun observeBlocks(): Flow<List<RoadmapBlockEntity>> = db.roadmapBlockDao().observeAll()
    fun observeItems(): Flow<List<RoadmapItemEntity>> = db.roadmapItemDao().observeAll()

    suspend fun roadmap(id: Long): RoadmapEntity? = db.roadmapDao().byId(id)

    suspend fun addRoadmap(name: String): Long {
        if (name.isBlank()) return 0L
        return db.roadmapDao().insert(RoadmapEntity(name = name.trim()))
    }

    suspend fun updateRoadmap(roadmap: RoadmapEntity) =
        db.roadmapDao().update(roadmap.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteRoadmap(roadmap: RoadmapEntity) {
        db.roadmapBlockDao().forRoadmap(roadmap.id).forEach { block ->
            db.roadmapItemDao().deleteForBlock(block.id)
        }
        // The roadmap's own sheets go with it: nothing of a deleted roadmap is left behind.
        db.roadmapSheetDao().deleteRowsForRoadmap(roadmap.id)
        db.roadmapSheetDao().deleteForRoadmap(roadmap.id)
        db.roadmapBlockDao().deleteForRoadmap(roadmap.id)
        db.roadmapDao().delete(roadmap)
    }

    // ---- BLR: the roadmap as a file, and a file as a roadmap ----

    /**
     * The roadmap packed for export.
     *
     * Every picture the roadmap shows is read from the app's storage and carried inside the file
     * under its own name, so the other phone needs nothing from this one. [readAsset] returns the
     * bytes for a stored picture, or null when it is gone - a missing picture is reported rather
     * than written as a path that will not resolve anywhere else.
     */
    suspend fun exportBlueprint(
        roadmap: RoadmapEntity,
        withProgress: Boolean,
        readAsset: (String) -> ByteArray?
    ): Pair<Blr.File, List<String>> {
        val blocks = db.roadmapBlockDao().forRoadmap(roadmap.id)
        val items = blocks.flatMap { block -> db.roadmapItemDao().forBlock(block.id) }
        val edges = db.roadmapEdgeDao().forRoadmap(roadmap.id)
        val sheets = db.roadmapSheetDao().sheetsForRoadmap(roadmap.id)
        val rows = sheets.flatMap { sheet -> db.roadmapSheetDao().rows(sheet.id) }
        val missing = mutableListOf<String>()
        val assets = LinkedHashMap<String, ByteArray>()

        fun carry(stored: String?): String? {
            if (stored.isNullOrBlank()) return null
            val name = stored.substringAfterLast('/')
            if (assets.containsKey(name)) return name
            val bytes = readAsset(stored)
            if (bytes == null) {
                missing.add(name)
                return null
            }
            assets[name] = bytes
            return name
        }

        val innerName = carry(roadmap.innerImage) ?: ""
        val blocksOut = blocks.map { block ->
            Blr.Block(
                localId = block.id,
                kind = block.kind,
                title = block.title,
                description = block.description,
                colorArgb = block.colorArgb,
                placement = block.placement,
                size = block.size,
                fillStyle = block.fillStyle,
                arrowShape = block.arrowShape,
                medal = block.medal,
                heightPercent = block.heightPercent,
                imageName = carry(block.imageUri),
                xPercent = block.xPercent,
                yPercent = block.yPercent,
                position = block.position
            )
        }
        val itemsOut = items.map { item ->
            Blr.Item(
                localId = item.id,
                blockLocalId = item.blockId,
                title = item.title,
                kind = item.kind,
                weight = item.weight,
                numberValue = item.numberValue,
                percent = item.percent,
                target = item.target,
                body = item.body,
                imageName = carry(item.imageUri),
                sheetLocalId = item.sheetId,
                parentLocalId = item.parentItemId,
                position = item.position,
                done = item.done,
                doneAt = item.doneAt,
                current = item.current,
                confirmed = item.confirmed,
                resultValue = item.resultValue
            )
        }
        val blueprint = Blr.Blueprint(
            name = roadmap.name,
            tag = roadmap.tag,
            note = roadmap.note,
            workMode = roadmap.workMode,
            outerColor = roadmap.outerColor,
            innerColor = roadmap.innerColor,
            innerImage = innerName,
            blocks = blocksOut,
            items = itemsOut,
            edges = edges.map { Blr.Edge(it.fromId, it.toId, it.shape, it.dependency) },
            sheets = sheets.map { Blr.Sheet(it.id, it.title, it.columnsJson) },
            rows = rows.map { Blr.SheetRow(it.sheetId, it.position, it.cellsJson) },
            assets = assets
        )
        return Blr.File(withProgress, blueprint) to missing
    }

    /**
     * A file as a new roadmap of his own.
     *
     * Nothing existing is replaced or merged: the import always makes a new roadmap. The file's own
     * ids are mapped to the new rows, so a parent line, a container and an edge all keep pointing
     * at the right thing after the ids change. [storeAsset] writes a carried picture into the app
     * and returns where it now lives.
     */
    suspend fun importBlueprint(
        file: Blr.File,
        restricted: Boolean,
        storeAsset: (String, ByteArray) -> String?
    ): Long {
        val blueprint = file.blueprint
        val roadmapId = db.roadmapDao().insert(
            RoadmapEntity(
                name = blueprint.name,
                tag = blueprint.tag,
                note = blueprint.note,
                workMode = false,
                outerColor = blueprint.outerColor,
                innerColor = blueprint.innerColor,
                restricted = restricted
            )
        )
        val storedAssets = blueprint.assets.mapValues { (name, bytes) ->
            storeAsset(name, bytes) ?: name
        }
        db.roadmapDao().byId(roadmapId)?.let { saved ->
            db.roadmapDao().update(saved.copy(innerImage = storedAssets[blueprint.innerImage] ?: ""))
        }

        val blockMap = HashMap<Long, Long>()
        blueprint.blocks.sortedBy { it.position }.forEach { block ->
            val newId = db.roadmapBlockDao().insert(
                RoadmapBlockEntity(
                    roadmapId = roadmapId,
                    kind = block.kind,
                    title = block.title,
                    description = block.description,
                    colorArgb = block.colorArgb,
                    placement = block.placement,
                    size = block.size,
                    fillStyle = block.fillStyle,
                    arrowShape = block.arrowShape,
                    medal = block.medal,
                    heightPercent = block.heightPercent,
                    imageUri = block.imageName?.let { storedAssets[it] },
                    xPercent = block.xPercent,
                    yPercent = block.yPercent,
                    position = block.position
                )
            )
            blockMap[block.localId] = newId
        }

        val sheetMap = HashMap<Long, Long>()
        blueprint.sheets.forEach { sheet ->
            val newId = db.roadmapSheetDao().insertSheet(
                RoadmapSheetEntity(
                    roadmapId = roadmapId,
                    title = sheet.title,
                    columnsJson = sheet.columnsJson
                )
            )
            sheetMap[sheet.localId] = newId
        }
        blueprint.rows.forEach { row ->
            val sheetId = sheetMap[row.sheetLocalId] ?: return@forEach
            db.roadmapSheetDao().insertRow(
                RoadmapSheetRowEntity(sheetId = sheetId, position = row.position, cellsJson = row.cellsJson)
            )
        }

        // Two passes: the lines first, then their parents, so a container can hold a line that
        // was written after it.
        val itemMap = HashMap<Long, Long>()
        blueprint.items.forEach { item ->
            val blockId = blockMap[item.blockLocalId] ?: return@forEach
            val newId = db.roadmapItemDao().insert(
                RoadmapItemEntity(
                    blockId = blockId,
                    title = item.title,
                    kind = item.kind,
                    weight = item.weight,
                    numberValue = item.numberValue,
                    percent = item.percent,
                    target = item.target,
                    body = item.body,
                    imageUri = item.imageName?.let { storedAssets[it] },
                    sheetId = item.sheetLocalId?.let { sheetMap[it] },
                    position = item.position,
                    done = item.done,
                    doneAt = item.doneAt,
                    current = item.current,
                    confirmed = item.confirmed,
                    resultValue = item.resultValue
                )
            )
            itemMap[item.localId] = newId
        }
        blueprint.items.forEach { item ->
            val parent = item.parentLocalId?.let { itemMap[it] } ?: return@forEach
            val newId = itemMap[item.localId] ?: return@forEach
            val line = db.roadmapItemDao().byId(newId) ?: return@forEach
            db.roadmapItemDao().update(line.copy(parentItemId = parent))
        }

        blueprint.edges.forEach { edge ->
            val from = blockMap[edge.fromLocalId] ?: return@forEach
            val to = blockMap[edge.toLocalId] ?: return@forEach
            db.roadmapEdgeDao().insert(
                RoadmapEdgeEntity(
                    roadmapId = roadmapId,
                    fromId = from,
                    toId = to,
                    shape = edge.shape,
                    dependency = edge.dependency
                )
            )
        }
        return roadmapId
    }

    suspend fun addBlock(
        roadmapId: Long,
        title: String,
        placement: String = "CENTER",
        size: String = "BIG",
        colorArgb: Long = 0xFF7AA2FF,
        kind: String = "BLOCK"
    ): Long {
        val position = db.roadmapBlockDao().forRoadmap(roadmapId).size
        return db.roadmapBlockDao().insert(
            RoadmapBlockEntity(
                roadmapId = roadmapId,
                kind = kind,
                title = title.ifBlank {
                    if (kind == "CHECKPOINT") "Checkpoint" else "Step ${position + 1}"
                },
                placement = placement,
                size = size,
                colorArgb = colorArgb,
                position = position
            )
        )
    }

    suspend fun updateBlock(block: RoadmapBlockEntity) =
        db.roadmapBlockDao().update(block.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteBlock(block: RoadmapBlockEntity) {
        db.roadmapItemDao().deleteForBlock(block.id)
        db.roadmapBlockDao().delete(block)
    }

    suspend fun moveBlock(roadmapId: Long, from: Int, to: Int) {
        val blocks = db.roadmapBlockDao().forRoadmap(roadmapId).toMutableList()
        if (from !in blocks.indices || to !in blocks.indices || from == to) return
        val moved = blocks.removeAt(from)
        blocks.add(to, moved)
        blocks.forEachIndexed { index, block -> db.roadmapBlockDao().update(block.copy(position = index)) }
    }

    suspend fun addItem(blockId: Long, title: String, weight: Double, number: Double?): Long {
        if (title.isBlank()) return 0L
        val position = db.roadmapItemDao().forBlock(blockId).size
        return db.roadmapItemDao().insert(
            RoadmapItemEntity(blockId = blockId, title = title.trim(), weight = weight, numberValue = number, position = position)
        )
    }

    suspend fun updateItem(item: RoadmapItemEntity) = db.roadmapItemDao().update(item)

    /** Ticking a line records the day it happened and stamps the block's last-done date. */
    suspend fun toggleItem(item: RoadmapItemEntity, block: RoadmapBlockEntity?) {
        val now = System.currentTimeMillis()
        val done = !item.done
        db.roadmapItemDao().update(item.copy(done = done, doneAt = if (done) now else null))
        if (done && block != null) {
            db.roadmapBlockDao().update(block.copy(lastDoneAt = now, updatedAt = now))
        }
    }

    suspend fun deleteItem(item: RoadmapItemEntity) = db.roadmapItemDao().delete(item)

    // --- work mode ---

    /** Work mode is a property of the roadmap, not of the screen: it survives leaving the map. */
    suspend fun setWorkMode(roadmap: RoadmapEntity, on: Boolean) =
        updateRoadmap(roadmap.copy(workMode = on))

    // --- pinned notes and pictures ---

    /** Pins a note or a picture at a place on the map, as a share of its width and height. */
    suspend fun pinBlock(block: RoadmapBlockEntity, xPercent: Double, yPercent: Double) =
        updateBlock(block.copy(xPercent = xPercent.coerceIn(0.0, 1.0), yPercent = yPercent.coerceIn(0.0, 1.0)))

    suspend fun unpinBlock(block: RoadmapBlockEntity) =
        updateBlock(block.copy(xPercent = -1.0, yPercent = -1.0))

    // --- who did it ---

    /** Records whether he did this block or someone linked to the roadmap did. */
    suspend fun setBlockOwner(block: RoadmapBlockEntity, personId: Long?) =
        updateBlock(block.copy(byPersonId = personId?.takeIf { it > 0L }))

    // --- the people on this roadmap ---

    // --- the arrows ---

    fun observeEdges(): Flow<List<RoadmapEdgeEntity>> = db.roadmapEdgeDao().observeAll()

    suspend fun addEdge(roadmapId: Long, fromId: Long, toId: Long, shape: String = "STRAIGHT", dependency: String = "NONE") {
        if (fromId == toId) return
        val existing = db.roadmapEdgeDao().forRoadmap(roadmapId)
        if (existing.any { it.fromId == fromId && it.toId == toId }) return
        db.roadmapEdgeDao().insert(
            RoadmapEdgeEntity(roadmapId = roadmapId, fromId = fromId, toId = toId, shape = shape, dependency = dependency)
        )
    }

    suspend fun updateEdge(id: Long, shape: String, dependency: String) =
        db.roadmapEdgeDao().update(id, shape, dependency)

    suspend fun deleteEdge(id: Long) = db.roadmapEdgeDao().delete(id)

    fun observeLinks(): Flow<List<RoadmapPersonEntity>> = db.roadmapPersonDao().observeAll()

    fun observeLinksOf(roadmapId: Long): Flow<List<RoadmapPersonEntity>> =
        db.roadmapPersonDao().observeForRoadmap(roadmapId)

    fun observeLinksForPerson(personId: Long): Flow<List<RoadmapPersonEntity>> =
        db.roadmapPersonDao().observeForPerson(personId)

    suspend fun linkPerson(roadmapId: Long, personId: Long) =
        db.roadmapPersonDao().insert(RoadmapPersonEntity(roadmapId = roadmapId, personId = personId))

    suspend fun unlinkPerson(roadmapId: Long, personId: Long) =
        db.roadmapPersonDao().remove(roadmapId, personId)

    /** The roadmaps one person is part of, for their profile. */
    suspend fun roadmapsOfPerson(personId: Long): List<RoadmapEntity> =
        db.roadmapPersonDao().roadmapIdsOf(personId).mapNotNull { id -> db.roadmapDao().byId(id) }

    // --- the new line kinds ---

    suspend fun addItem(
        blockId: Long,
        title: String,
        kind: ItemKind,
        weight: Double,
        number: Double?,
        target: Double = 0.0,
        result: Double? = null,
        parentItemId: Long? = null
    ): Long =
        db.roadmapItemDao().insert(
            RoadmapItemEntity(
                blockId = blockId,
                title = title.trim(),
                kind = kind.name,
                weight = if (weight > 0.0) weight else 1.0,
                numberValue = number,
                percent = if (kind == ItemKind.PERCENT) number else null,
                target = if (kind == ItemKind.COUNTER) target.coerceAtLeast(0.0) else 0.0,
                resultValue = if (kind == ItemKind.REQUIRED_RESULT) result else null,
                parentItemId = parentItemId
            )
        )

    /** He pressed the confirm button on a Required line: it is finished now. */
    suspend fun confirmRequired(item: RoadmapItemEntity) =
        updateItem(item.copy(confirmed = true, done = true, doneAt = System.currentTimeMillis()))

    /** A recorded result. Saving one is what completes the line. */
    suspend fun recordResult(item: RoadmapItemEntity, result: Double?) =
        updateItem(
            item.copy(
                resultValue = result,
                done = result != null,
                doneAt = if (result != null) System.currentTimeMillis() else null
            )
        )

    // ---- the roadmap's own sheet, note body and picture ----

    /** The sheet a line shows, made the first time the line is opened. */
    suspend fun ensureSheet(item: RoadmapItemEntity, roadmapId: Long): Long {
        val existing = item.sheetId
        if (existing != null && db.roadmapSheetDao().sheet(existing) != null) return existing
        val id = db.roadmapSheetDao().insertSheet(
            RoadmapSheetEntity(
                roadmapId = roadmapId,
                title = item.title.ifBlank { "Sheet" },
                columnsJson = "[]"
            )
        )
        updateItem(item.copy(sheetId = id))
        // Two empty rows to start from, so the grid is a grid and not an empty page.
        repeat(2) { index ->
            db.roadmapSheetDao().insertRow(RoadmapSheetRowEntity(sheetId = id, position = index))
        }
        return id
    }

    fun observeSheet(id: Long) = db.roadmapSheetDao().observeSheet(id)

    fun observeSheetRows(id: Long) = db.roadmapSheetDao().observeRows(id)

    suspend fun setSheetTitle(sheet: RoadmapSheetEntity, title: String) =
        db.roadmapSheetDao().updateSheet(sheet.copy(title = title, updatedAt = System.currentTimeMillis()))

    /** A cell's text. A row grows to fit the columns it is written against. */
    suspend fun setCell(row: RoadmapSheetRowEntity, index: Int, value: String) {
        val cells = com.blife_os.bisto.core.SheetCodec.decodeStrings(row.cellsJson).toMutableList()
        while (cells.size <= index) cells.add("")
        cells[index] = value
        db.roadmapSheetDao().updateRow(row.copy(cellsJson = com.blife_os.bisto.core.SheetCodec.encodeStrings(cells)))
    }

    suspend fun addSheetRow(sheetId: Long) {
        val rows = db.roadmapSheetDao().rows(sheetId)
        db.roadmapSheetDao().insertRow(RoadmapSheetRowEntity(sheetId = sheetId, position = rows.size))
    }

    suspend fun deleteSheetRow(row: RoadmapSheetRowEntity) = db.roadmapSheetDao().deleteRow(row.id)

    /** A new column is a name, and every row gets an empty cell for it. */
    suspend fun addSheetColumn(sheet: RoadmapSheetEntity, name: String) {
        val columns = com.blife_os.bisto.core.SheetCodec.decodeStrings(sheet.columnsJson).toMutableList()
        columns.add(name)
        db.roadmapSheetDao().updateSheet(
            sheet.copy(columnsJson = com.blife_os.bisto.core.SheetCodec.encodeStrings(columns), updatedAt = System.currentTimeMillis())
        )
        val rows = db.roadmapSheetDao().rows(sheet.id)
        rows.forEach { row ->
            val cells = com.blife_os.bisto.core.SheetCodec.decodeStrings(row.cellsJson).toMutableList()
            while (cells.size < columns.size) cells.add("")
            db.roadmapSheetDao().updateRow(row.copy(cellsJson = com.blife_os.bisto.core.SheetCodec.encodeStrings(cells)))
        }
    }

    /** A NOTE line's own words. */
    suspend fun setNoteBody(item: RoadmapItemEntity, body: String) =
        updateItem(item.copy(body = body))

    /** Hanging a sheet or note line on the map, or taking it down again with -1. */
    suspend fun pinItem(item: RoadmapItemEntity, xPercent: Double, yPercent: Double) =
        updateItem(item.copy(xPercent = xPercent, yPercent = yPercent))

    /** A PHOTO line's picture, already copied into the app's own storage. */
    suspend fun setPicture(item: RoadmapItemEntity, storedPath: String) =
        updateItem(item.copy(imageUri = storedPath))

    /** Moving the counter; the line stays unfinished until he confirms it. */
    suspend fun moveCounter(item: RoadmapItemEntity, by: Double) =
        updateItem(item.copy(current = (item.current + by).coerceAtLeast(0.0)))

    /** A counter goes up (or down) by one, and never below zero. */
    suspend fun bumpCounter(item: RoadmapItemEntity, by: Double) =
        updateItem(item.copy(numberValue = ((item.numberValue ?: 0.0) + by).coerceAtLeast(0.0)))

    /** A percentage he types himself, kept inside 0..100 but free to stop anywhere. */
    suspend fun setPercent(item: RoadmapItemEntity, percent: Double) =
        updateItem(item.copy(percent = percent.coerceIn(0.0, 100.0)))
}
