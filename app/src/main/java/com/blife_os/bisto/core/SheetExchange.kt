package com.blife_os.bisto.core

import java.security.MessageDigest
import java.util.Base64

/**
 * Moving a sheet out of the app and back in (Phase 6; format documented in
 * docs/notes-ideas-sheets/BCSV.md).
 *
 * Two shapes, because they answer two different needs:
 *
 * CSV  - the plain spreadsheet file. One header line of column names, then a line per row,
 *        carrying displayed/computed values only. Types, formulas, rules, views, images and
 *        references have no place in it, and the export warning says so before writing.
 *
 * BCSV - Blife's native file: a magic first line with the format version, then the whole
 *        sheet as one JSON document. Version 3 carries the sheet/model identity fields
 *        (stable ids designed now, filled by Phase 7), columns by stable UUID with types and
 *        formulas, bands, conditional rules, special rows, views (sort/filter/group config),
 *        rows keyed by column id with row ids and timestamps, embedded image assets
 *        (base64 + SHA-256, size-capped), person/relation references with snapshot labels,
 *        appearance (theme/tint/cover/group path) and model configuration. Readers for
 *        versions 1 and 2 keep working; a future version is refused by number, never
 *        half-read. Unknown top-level/sheet fields from a newer minor writer are preserved
 *        verbatim and re-exported, and named in the import warnings.
 *
 * Import is validate-then-preview-then-commit: [fromBcsv]/[fromCsv] only parse and
 * validate, [SheetImport.preview] summarises, and the caller commits in one transaction
 * under an explicit conflict choice (create new / merge / replace).
 */

/** One embedded file inside a BCSV: an image-cell or cover image, content-hashed. */
data class BcsvAsset(
    /** Logical app-relative path the cells reference, e.g. `images/abc.jpg`. */
    val path: String,
    val bytes: ByteArray,
    /** Lowercase hex SHA-256 of [bytes]; computed on write, verified on read. */
    val sha256: String = "",
    val mime: String = ""
) {
    override fun equals(other: Any?): Boolean =
        other is BcsvAsset && path == other.path && sha256 == other.sha256 &&
            mime == other.mime && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int =
        31 * (31 * path.hashCode() + sha256.hashCode()) + bytes.contentHashCode()

    fun computedHash(): String = SheetExchange.sha256Hex(bytes)
}

/**
 * A person/relation reference carried explicitly, beside the typed cell itself, so an
 * importer can resolve it against the local data or keep it visibly unresolved with its
 * snapshot label. [targetStableId] is the Phase 7 identity; pre-Phase-7 person
 * references resolve by the local numeric [targetId] in the same data environment.
 */
data class BcsvReference(
    val rowIndex: Int,
    val rowId: String = "",
    val columnId: String = "",
    /** Entity kind wire ("person", "note", …); legacy files say "relation". */
    val targetKind: String,
    val targetId: String = "",
    val targetStableId: String = "",
    val snapshotLabel: String = "",
    /** "live" or "snapshot" (Phase 7); blank in pre-Phase-7 files. */
    val mode: String = "",
    val snapshotAt: Long = 0L,
    val snapshotImage: String = ""
)

data class SheetPayload(
    val title: String,
    val type: SheetType,
    val columns: List<SheetColumn>,
    val bands: List<ColorBand>,
    val restrictScores: Boolean,
    val rows: List<List<String>>,
    val note: String = "",
    /** "sheet" for a table, "model" for a shape that belongs in the model list. */
    val kind: String = SheetExchange.KIND_SHEET,
    /** A model's own description, so a shape says what it is for. */
    val description: String = "",
    val specialRows: List<SpecialRow> = emptyList(),
    val theme: SheetTheme = SheetTheme(),
    /** Typed cells, parallel to [rows] display strings. Empty = derive from rows. */
    val typedRows: List<List<TypedCell>> = emptyList(),
    val rules: List<ConditionalRule> = emptyList(),
    val views: List<SheetViewDef> = emptyList(),
    // ---- BCSV v3 identity / appearance / assets (ids filled since Phase 7) ----
    /** Stable sheet/model identity (Phase 7); blank in pre-Phase-7 files. */
    val stableId: String = "",
    /** Stable id of the global model this sheet came from, when known. */
    val sourceModelStableId: String = "",
    val tint: String = "auto",
    /** Group names from the shelf down to this sheet's group; empty = no group. */
    val groupPath: List<String> = emptyList(),
    /** Cover image: an `images/…` app path (embedded as an asset) or an external URI. */
    val coverUri: String = "",
    /** Stable row ids parallel to the rows; blank entries in pre-Phase-7 files. */
    val rowIds: List<String> = emptyList(),
    val rowCreatedAt: List<Long> = emptyList(),
    val rowUpdatedAt: List<Long> = emptyList(),
    val assets: List<BcsvAsset> = emptyList(),
    val references: List<BcsvReference> = emptyList(),
    val exportedAt: Long = 0L,
    /** Format version this payload was read from; 0 for a payload built in-app / CSV. */
    val sourceVersion: Int = 0,
    /** Unknown fields preserved verbatim for re-export (top level and inside `sheet`). */
    val unknownFields: Map<String, JsonValue> = emptyMap(),
    val unknownSheetFields: Map<String, JsonValue> = emptyMap(),
    /** Non-fatal import findings: unknown fields, unresolved refs, inferred CSV types… */
    val importWarnings: List<String> = emptyList()
) {
    /** Typed rows, deriving plain text cells from [rows] when not carried. */
    fun typed(): List<List<TypedCell>> =
        if (typedRows.isNotEmpty()) typedRows
        else rows.map { row -> row.map { TypedCell.text(it) } }
}

object SheetExchange {

    const val MAGIC = "#BLIFE-BCSV"
    const val VERSION = 3
    /** Files from before version 3 are still read: they simply carry less. */
    val READABLE = 1..VERSION
    const val KIND_SHEET = "sheet"
    const val KIND_MODEL = "model"

    // Validation caps. Generous for a personal sheet, small enough that a hostile or
    // corrupted file is refused before it can exhaust memory or storage.
    const val MAX_TEXT_CHARS = 64 * 1024 * 1024
    const val MAX_ROWS = 100_000
    const val MAX_CELLS = 2_000_000
    const val MAX_VIEWS = 100
    const val MAX_RULES = 500
    const val MAX_SPECIAL_ROWS = 100
    const val MAX_ASSETS = 512
    const val MAX_ASSET_BYTES = 16 * 1024 * 1024
    const val MAX_TOTAL_ASSET_BYTES = 64L * 1024 * 1024
    const val MAX_CELL_CHARS = 1_000_000

    /**
     * The oversize gate, as a predicate on length so it can be boundary-tested
     * without allocating a cap-sized string (which OOMs small test heaps).
     */
    internal fun textTooLarge(length: Int): Boolean = length > MAX_TEXT_CHARS

    /** Which file to write when he exports. */
    enum class Kind { CSV, BCSV }

    /** What went wrong, in a form the screen can say in words. */
    enum class Problem {
        NOT_A_SHEET, UNSUPPORTED_VERSION, UNREADABLE, EMPTY, NO_COLUMNS,
        TOO_MANY_COLUMNS, UNKNOWN_TYPE, TOO_LARGE, TOO_MANY_ROWS,
        UNSAFE_ASSET, BAD_ASSET, DUPLICATE_ID, BAD_REFERENCE
    }

    sealed interface Result {
        data class Ok(val payload: SheetPayload) : Result
        data class Refused(val problem: Problem, val version: Int? = null) : Result
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    /**
     * Asset paths name somewhere on disk at import time, so they are held to the app's
     * image/attachment folders (or the logical `assets/` folder): no absolute paths, no `..`, no
     * backslashes, no empty segments. The importer additionally remaps every asset to a
     * content-addressed name before writing, so a crafted path can never overwrite an
     * existing file.
     */
    fun isSafeAssetPath(path: String): Boolean =
        path.length in 1..512 &&
            (path.startsWith("images/") || path.startsWith("assets/") ||
                path.startsWith("attachments/")) &&
            !path.contains('\\') && !path.contains(':') &&
            path.split('/').none { it.isEmpty() || it == "." || it == ".." }

    // ---------- export warnings ----------

    /**
     * What an export cannot preserve, said out loud before the file is written.
     * CSV carries displayed values only. BCSV v3 carries everything supported,
     * including embedded image assets; what remains outside is an external cover
     * URI, an image cell whose file is missing, and references whose target is
     * not in the file (they travel with their snapshot label, unresolved).
     */
    fun exportWarnings(payload: SheetPayload, kind: Kind): List<String> {
        val warnings = mutableListOf<String>()
        val typed = payload.typed().flatten()
        when (kind) {
            Kind.CSV -> {
                warnings += "CSV keeps only the shown values in a plain table. " +
                    "Use BCSV to keep the whole Blife sheet."
                if (payload.columns.any { it.effectiveType != CellType.TEXT }) {
                    warnings += "Column types and formulas are not in a CSV file; " +
                        "computed cells export their displayed result."
                }
                if (payload.rules.isNotEmpty() || payload.views.isNotEmpty() ||
                    payload.specialRows.isNotEmpty()
                ) {
                    warnings += "Conditional rules, saved views (sort/filter) and " +
                        "special rows are not in a CSV file."
                }
                if (typed.any { it.type == CellType.IMAGE && it.value.isNotBlank() }) {
                    warnings += "Image cells export as their file path text; " +
                        "the images themselves are not in a CSV file."
                }
                if (typed.any { it.type == CellType.FILE && it.value.isNotBlank() }) {
                    warnings += "File cells export as the file name only; " +
                        "the attached files themselves are not in a CSV file. " +
                        "Use BCSV to carry them."
                }
                if (typed.any {
                        (it.type == CellType.PERSON || it.type == CellType.RELATION) &&
                            it.value.isNotBlank()
                    }
                ) {
                    warnings += "Person/relation cells export as their shown label; " +
                        "the link itself is not in a CSV file."
                }
                if (typed.any { it.unknown }) {
                    warnings += "Cells of a type this build does not know export " +
                        "as their shown text in CSV."
                }
                if (payload.coverUri.isNotBlank() || payload.groupPath.isNotEmpty() ||
                    !payload.theme.blank || payload.tint != "auto"
                ) {
                    warnings += "Cover, group, theme and tint are not in a CSV file."
                }
            }
            Kind.BCSV -> {
                val embedded = payload.assets.map { it.path }.toSet()
                val missingImages = typed.count {
                    it.type == CellType.IMAGE && it.value.isNotBlank() &&
                        it.value !in embedded
                }
                if (missingImages > 0) {
                    warnings += "$missingImages image cell(s) keep their path, but " +
                        "the image file itself is missing (or over the " +
                        "${MAX_ASSET_BYTES / (1024 * 1024)} MB per-file limit) " +
                        "and is not inside this BCSV."
                }
                val missingFiles = typed.count {
                    it.type == CellType.FILE && it.value.isNotBlank() &&
                        it.value !in embedded
                }
                if (missingFiles > 0) {
                    warnings += "$missingFiles file cell(s) keep their name, but " +
                        "the attached file itself is missing (or over the " +
                        "${MAX_ASSET_BYTES / (1024 * 1024)} MB per-file limit) " +
                        "and is not inside this BCSV."
                }
                if (payload.coverUri.isNotBlank() && payload.coverUri !in embedded) {
                    warnings += "The cover is an external reference, not an embedded " +
                        "image; it may not open on another device."
                }
                if (typed.any { it.type == CellType.RELATION && it.value.isNotBlank() }) {
                    warnings += "Relation references travel with their label and " +
                        "stay unresolved until shared relations land (Phase 7)."
                }
                if (typed.any { it.unknown }) {
                    warnings += "Cells of a type this build does not know are kept " +
                        "verbatim in the file."
                }
                if (payload.unknownFields.isNotEmpty() ||
                    payload.unknownSheetFields.isNotEmpty()
                ) {
                    warnings += "Fields from a newer Blife are preserved verbatim " +
                        "in this file."
                }
            }
        }
        return warnings
    }

    // ---------- plain CSV ----------

    fun toCsv(payload: SheetPayload): String = buildString {
        append(csvLine(payload.columns.map { it.name }))
        val typed = payload.typed()
        typed.forEachIndexed { rowIndex, row ->
            append('\n')
            append(
                csvLine(
                    payload.columns.mapIndexed { columnIndex, _ ->
                        SheetCompute.display(payload.columns, typed, rowIndex, columnIndex)
                    }.ifEmpty { payload.rows.getOrElse(rowIndex) { emptyList() } }
                )
            )
        }
        if (typed.isEmpty()) {
            payload.rows.forEach { row ->
                append('\n')
                append(csvLine(row))
            }
        }
    }

    private fun csvLine(cells: List<String>): String =
        cells.joinToString(",") { raw ->
            // Formula-injection guard: a cell whose first meaningful character is
            // = + - @ (or a tab/CR smuggling one past a spreadsheet) is text, not a
            // formula, when another spreadsheet opens the file.
            val trimmed = raw.trimStart(' ', '\t', '\r')
            val cell = if (trimmed.firstOrNull() in listOf('=', '+', '-', '@')) {
                "'$raw"
            } else {
                raw
            }
            if (cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' } ||
                cell != cell.trim()
            ) {
                "\"" + cell.replace("\"", "\"\"") + "\""
            } else {
                cell
            }
        }

    /** The delimiter a CSV file most plausibly uses: comma, semicolon or tab. */
    fun sniffDelimiter(text: String): Char {
        val sample = text.removePrefix("\uFEFF").lineSequence()
            .filter { it.isNotBlank() }.take(10).toList()
        if (sample.isEmpty()) return ','
        fun score(delimiter: Char): Int {
            val counts = sample.map { line ->
                var quoted = false
                var count = 0
                var i = 0
                while (i < line.length) {
                    val ch = line[i]
                    when {
                        ch == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> i++
                        ch == '"' -> quoted = !quoted
                        !quoted && ch == delimiter -> count++
                    }
                    i++
                }
                count
            }
            // A real delimiter appears on most lines with a consistent count.
            val present = counts.count { it > 0 }
            val consistent = counts.filter { it > 0 }.distinct().size <= 2
            return present * 10 + counts.sum() + if (consistent) 5 else 0
        }
        return listOf(',', ';', '\t').maxByOrNull { score(it) } ?: ','
    }

    /**
     * Reads a plain CSV. The delimiter is sniffed (`,`/`;`/tab), quoted fields hold
     * delimiters and newlines, Arabic-Indic digits are understood by number
     * inference, and column types are inferred honestly: a column becomes number /
     * date / boolean only when every non-empty value parses as that type (leading-
     * zero identifiers stay text). Inferred types and the delimiter are reported
     * in the payload's import warnings for the preview — nothing is claimed that
     * the file cannot back up, and the original text of non-inferred cells is kept.
     */
    fun fromCsv(text: String): Result {
        if (textTooLarge(text.length)) return Result.Refused(Problem.TOO_LARGE)
        val delimiter = sniffDelimiter(text)
        val lines = readCsv(text, delimiter)
            .filter { row -> row.any { it.isNotBlank() } }
        if (lines.isEmpty()) return Result.Refused(Problem.EMPTY)
        val header = lines.first()
        if (header.isEmpty() || header.all { it.isBlank() }) {
            return Result.Refused(Problem.NO_COLUMNS)
        }
        if (header.size > SheetModels.MAX_COLUMNS) {
            return Result.Refused(Problem.TOO_MANY_COLUMNS)
        }
        val body = lines.drop(1)
        if (body.size > MAX_ROWS) return Result.Refused(Problem.TOO_MANY_ROWS)
        val width = header.size
        val fitted = body.map { row ->
            SheetGrid.fit(row.map { unguardCsvCell(it) }, width)
        }
        val warnings = mutableListOf<String>()
        if (delimiter != ',') {
            warnings += "CSV delimiter detected as " +
                if (delimiter == '\t') "tab." else "'$delimiter'."
        }
        val columns = header.mapIndexed { index, name ->
            val values = fitted.map { it[index] }.filter { it.isNotBlank() }
            val inferred = inferCsvType(values)
            if (inferred != null) {
                warnings += "Column \"${name.ifBlank { index + 1 }}\" read as " +
                    "${inferred.wire} (every value fits); check it in the preview."
            }
            SheetColumn(
                name = name,
                kind = ColumnKind.TEXT,
                type = inferred
            )
        }
        val typedRows = fitted.map { row ->
            row.mapIndexed { index, value ->
                val type = columns[index].type
                when {
                    value.isBlank() -> TypedCell(type ?: CellType.TEXT, "")
                    type == CellType.NUMBER -> TypedCell(
                        CellType.NUMBER,
                        SheetMath.parseNumber(value)?.let { SheetTypes.canonicalNumber(it) }
                            ?: value
                    )
                    type == CellType.BOOLEAN -> TypedCell(
                        CellType.BOOLEAN,
                        if (value.trim().lowercase() in listOf("true", "yes")) "true" else "false"
                    )
                    type == CellType.DATE -> TypedCell(
                        CellType.DATE,
                        SheetTypes.parseDate(value.trim())?.toString() ?: value
                    )
                    else -> TypedCell.text(value)
                }
            }
        }
        return Result.Ok(
            SheetPayload(
                title = "",
                type = SheetType.SIMPLE,
                columns = SheetCodec.ensureIds(columns),
                bands = SheetMath.defaultBands(),
                restrictScores = false,
                rows = fitted,
                typedRows = typedRows,
                importWarnings = warnings
            )
        )
    }

    /** Undo the formula-injection guard apostrophe our own export writes. */
    private fun unguardCsvCell(cell: String): String =
        if (cell.length > 1 && cell[0] == '\'' &&
            cell.trimStart('\'', ' ', '\t').firstOrNull() in listOf('=', '+', '-', '@')
        ) {
            cell.substring(1)
        } else {
            cell
        }

    private fun inferCsvType(values: List<String>): CellType? {
        if (values.isEmpty()) return null
        val trimmed = values.map { it.trim() }
        // Identifiers with leading zeros (007, 0123) are text, not numbers.
        val leadingZero = trimmed.any {
            it.length > 1 && it[0] == '0' && it[1].isDigit()
        }
        if (!leadingZero && trimmed.all { SheetMath.parseNumber(it) != null }) {
            return CellType.NUMBER
        }
        if (trimmed.all { it.lowercase() in listOf("true", "false", "yes", "no") }) {
            return CellType.BOOLEAN
        }
        if (trimmed.all { SheetTypes.parseDate(it) != null }) return CellType.DATE
        return null
    }

    /** RFC 4180 reading: quotes hold delimiters and newlines; a doubled quote is one quote. */
    fun readCsv(text: String, delimiter: Char = ','): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0
        val clean = text.removePrefix("\uFEFF")
        while (index < clean.length) {
            val ch = clean[index]
            when {
                quoted && ch == '"' && index + 1 < clean.length && clean[index + 1] == '"' -> {
                    cell.append('"')
                    index += 2
                }
                ch == '"' -> {
                    quoted = !quoted
                    index++
                }
                !quoted && ch == delimiter -> {
                    row.add(cell.toString())
                    cell.setLength(0)
                    index++
                }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    row.add(cell.toString())
                    cell.setLength(0)
                    rows.add(row)
                    row = mutableListOf()
                    index += if (ch == '\r' && index + 1 < clean.length && clean[index + 1] == '\n') 2 else 1
                }
                else -> {
                    cell.append(ch)
                    index++
                }
            }
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            rows.add(row)
        }
        return rows.filter { it.isNotEmpty() }
    }

    // ---------- BCSV v3 writer ----------

    /**
     * Writes BCSV v3. Column ids are ensured (blank/duplicate ids get fresh UUIDs) so
     * rows can key cells by column id; special rows gain their stable column ids from
     * their positional form. Assets are validated and hashed; an unsafe or oversize
     * asset throws instead of writing a file this build would refuse to read back.
     */
    fun toBcsv(payload: SheetPayload): String {
        require(payload.columns.isNotEmpty()) { "a sheet file needs columns" }
        require(payload.columns.size <= SheetModels.MAX_COLUMNS) { "too many columns" }
        val typed = payload.typed()
        require(typed.size <= MAX_ROWS) { "too many rows" }
        require(payload.assets.size <= MAX_ASSETS) { "too many assets" }
        var assetBytes = 0L
        payload.assets.forEach { asset ->
            require(isSafeAssetPath(asset.path)) { "unsafe asset path: ${asset.path}" }
            require(asset.bytes.size <= MAX_ASSET_BYTES) { "asset too large: ${asset.path}" }
            assetBytes += asset.bytes.size
        }
        require(assetBytes <= MAX_TOTAL_ASSET_BYTES) { "assets too large in total" }
        require(payload.assets.map { it.path }.distinct().size == payload.assets.size) {
            "duplicate asset path"
        }

        val columns = SheetCodec.ensureIds(payload.columns)
        val columnsJson = (MiniJson.parse(SheetCodec.encodeColumns(columns))
            as JsonValue.Obj).values["columns"] ?: JsonValue.Arr(emptyList())
        val specialRows = payload.specialRows.map { row ->
            if (row.columnIds.isNotEmpty()) row
            else row.copy(
                columnIds = row.columns.mapNotNull { columns.getOrNull(it)?.id }
            )
        }
        val references = payload.references.ifEmpty {
            deriveReferences(columns, typed, payload.rowIds)
        }
        val coverAsset = payload.coverUri.takeIf { uri ->
            payload.assets.any { it.path == uri }
        }
        val sheetFields = linkedMapOf<String, JsonValue>()
        sheetFields.putAll(payload.unknownSheetFields)
        sheetFields["stableId"] = MiniJson.str(payload.stableId)
        sheetFields["sourceModelStableId"] = MiniJson.str(payload.sourceModelStableId)
        sheetFields["title"] = MiniJson.str(payload.title)
        sheetFields["description"] = MiniJson.str(payload.description)
        sheetFields["note"] = MiniJson.str(payload.note)
        sheetFields["type"] = MiniJson.str(payload.type.name)
        sheetFields["restrictScores"] = JsonValue.Bool(payload.restrictScores)
        sheetFields["tint"] = MiniJson.str(payload.tint)
        sheetFields["groupPath"] = MiniJson.arr(payload.groupPath.map { MiniJson.str(it) })
        sheetFields["cover"] = when {
            coverAsset != null -> MiniJson.obj("asset" to MiniJson.str(coverAsset))
            payload.coverUri.isNotBlank() ->
                MiniJson.obj("uri" to MiniJson.str(payload.coverUri))
            else -> JsonValue.Null
        }
        sheetFields["theme"] = MiniJson.obj(
            "name" to MiniJson.str(payload.theme.name),
            "ground" to MiniJson.str(payload.theme.ground),
            "ink" to MiniJson.str(payload.theme.ink),
            "header" to MiniJson.str(payload.theme.header),
            "computed" to MiniJson.str(payload.theme.computed)
        )

        val fields = linkedMapOf<String, JsonValue>()
        fields.putAll(payload.unknownFields)
        fields["schemaVersion"] = MiniJson.num(VERSION)
        fields["app"] = MiniJson.str("Blife")
        fields["kind"] = MiniJson.str(payload.kind)
        fields["exportedAt"] = MiniJson.num(
            if (payload.exportedAt > 0) payload.exportedAt else System.currentTimeMillis()
        )
        fields["sheet"] = JsonValue.Obj(sheetFields)
        fields["columns"] = columnsJson
        fields["bands"] = MiniJson.arr(
            payload.bands.map { band ->
                MiniJson.obj(
                    "min" to MiniJson.num(band.minPercent),
                    "color" to MiniJson.str(band.color.name),
                    "hex" to MiniJson.str(band.custom.orEmpty())
                )
            }
        )
        fields["specialRows"] = runCatching {
            MiniJson.parse(SpecialRows.encode(specialRows))
        }.getOrDefault(JsonValue.Arr(emptyList()))
        fields["conditionalRules"] = runCatching {
            MiniJson.parse(ConditionalRules.encode(payload.rules))
        }.getOrDefault(JsonValue.Arr(emptyList()))
        fields["views"] = MiniJson.arr(
            payload.views.map { view ->
                MiniJson.obj(
                    "id" to MiniJson.str(view.id),
                    "name" to MiniJson.str(view.name),
                    "kind" to MiniJson.str(view.unknownKind.ifBlank { view.kind.name }),
                    "config" to runCatching {
                        MiniJson.parse(SheetViews.encodeConfig(view.config))
                    }.getOrDefault(JsonValue.Obj(emptyMap()))
                )
            }
        )
        fields["rows"] = MiniJson.arr(
            typed.mapIndexed { rowIndex, row ->
                val cells = linkedMapOf<String, JsonValue>()
                columns.forEachIndexed { columnIndex, column ->
                    cells[column.id] = row.getOrNull(columnIndex)?.toJson()
                        ?: MiniJson.str("")
                }
                MiniJson.obj(
                    "id" to MiniJson.str(payload.rowIds.getOrElse(rowIndex) { "" }),
                    "createdAt" to MiniJson.num(payload.rowCreatedAt.getOrElse(rowIndex) { 0L }),
                    "updatedAt" to MiniJson.num(payload.rowUpdatedAt.getOrElse(rowIndex) { 0L }),
                    "cells" to JsonValue.Obj(cells)
                )
            }
        )
        fields["references"] = MiniJson.arr(
            references.map { reference ->
                MiniJson.obj(
                    "row" to MiniJson.num(reference.rowIndex),
                    "rowId" to MiniJson.str(reference.rowId),
                    "columnId" to MiniJson.str(reference.columnId),
                    "targetKind" to MiniJson.str(reference.targetKind),
                    "targetId" to MiniJson.str(reference.targetId),
                    "targetStableId" to MiniJson.str(reference.targetStableId),
                    "snapshotLabel" to MiniJson.str(reference.snapshotLabel),
                    "mode" to MiniJson.str(reference.mode),
                    "snapshotAt" to MiniJson.num(reference.snapshotAt),
                    "snapshotImage" to MiniJson.str(reference.snapshotImage)
                )
            }
        )
        fields["assets"] = MiniJson.arr(
            payload.assets.map { asset ->
                MiniJson.obj(
                    "path" to MiniJson.str(asset.path),
                    "mime" to MiniJson.str(asset.mime),
                    "size" to MiniJson.num(asset.bytes.size),
                    "sha256" to MiniJson.str(asset.computedHash()),
                    "base64" to MiniJson.str(
                        Base64.getEncoder().encodeToString(asset.bytes)
                    )
                )
            }
        )
        return "$MAGIC $VERSION\n" + MiniJson.write(JsonValue.Obj(fields))
    }

    /** Person/relation cells, listed explicitly so import can resolve or report them. */
    fun deriveReferences(
        columns: List<SheetColumn>,
        typedRows: List<List<TypedCell>>,
        rowIds: List<String> = emptyList()
    ): List<BcsvReference> = buildList {
        typedRows.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { columnIndex, cell ->
                if ((cell.type == CellType.PERSON || cell.type == CellType.RELATION) &&
                    cell.value.isNotBlank()
                ) {
                    add(
                        BcsvReference(
                            rowIndex = rowIndex,
                            rowId = rowIds.getOrElse(rowIndex) { "" },
                            columnId = columns.getOrNull(columnIndex)?.id.orEmpty(),
                            targetKind = if (cell.type == CellType.PERSON) {
                                "person"
                            } else {
                                cell.targetKind.ifBlank { "relation" }
                            },
                            targetId = cell.value,
                            targetStableId = cell.value
                                .takeIf { StableIds.isValid(it) }.orEmpty(),
                            snapshotLabel = cell.label,
                            mode = cell.refMode,
                            snapshotAt = cell.snapshotAt,
                            snapshotImage = cell.imageUri
                        )
                    )
                }
            }
        }
    }

    // ---------- BCSV reader (v1, v2, v3) ----------

    private val KNOWN_TOP_FIELDS = setOf(
        "schemaVersion", "app", "kind", "exportedAt", "sheet", "title", "description",
        "note", "type", "restrict", "columns", "bands", "specialRows", "theme",
        "rules", "conditionalRules", "views", "rows", "references", "assets"
    )
    private val KNOWN_SHEET_FIELDS = setOf(
        "stableId", "sourceModelStableId", "title", "description", "note", "type",
        "restrictScores", "restrict", "tint", "groupPath", "cover", "theme"
    )

    /**
     * Parses and validates a BCSV file of any readable version. Nothing is written
     * anywhere here: a refused file changes no data, and an accepted payload still
     * goes through preview + explicit conflict choice before commit.
     */
    fun fromBcsv(text: String): Result {
        if (textTooLarge(text.length)) return Result.Refused(Problem.TOO_LARGE)
        val trimmed = text.removePrefix("\uFEFF").trimStart()
        if (!trimmed.startsWith(MAGIC)) return Result.Refused(Problem.NOT_A_SHEET)
        val firstBreak = trimmed.indexOf('\n')
        if (firstBreak < 0) return Result.Refused(Problem.UNREADABLE)
        val header = trimmed.substring(0, firstBreak).trim()
        val version = header.removePrefix(MAGIC).trim().toIntOrNull()
            ?: return Result.Refused(Problem.UNREADABLE)
        if (version !in READABLE) return Result.Refused(Problem.UNSUPPORTED_VERSION, version)

        val body = trimmed.substring(firstBreak + 1)
        val parsed = runCatching { MiniJson.parse(body) }.getOrNull() as? JsonValue.Obj
            ?: return Result.Refused(Problem.UNREADABLE)
        val schemaVersion = (parsed.values["schemaVersion"] as? JsonValue.Num)
            ?.value?.toInt()
        if (schemaVersion != null && schemaVersion > VERSION) {
            return Result.Refused(Problem.UNSUPPORTED_VERSION, schemaVersion)
        }
        if (version == 3 && schemaVersion != null && schemaVersion != 3) {
            return Result.Refused(Problem.UNREADABLE)
        }

        val warnings = mutableListOf<String>()
        val unknownFields = parsed.values.filterKeys { it !in KNOWN_TOP_FIELDS }
        if (unknownFields.isNotEmpty()) {
            warnings += "Fields this build does not know are preserved verbatim: " +
                unknownFields.keys.sorted().joinToString(", ") + "."
        }
        val sheet = parsed.values["sheet"] as? JsonValue.Obj
        val unknownSheetFields = sheet?.values.orEmpty()
            .filterKeys { it !in KNOWN_SHEET_FIELDS }
        if (unknownSheetFields.isNotEmpty()) {
            warnings += "Sheet fields this build does not know are preserved " +
                "verbatim: " + unknownSheetFields.keys.sorted().joinToString(", ") + "."
        }
        fun sheetText(field: String): String? =
            (sheet?.values?.get(field) as? JsonValue.Str)?.value
                ?: (parsed.values[field] as? JsonValue.Str)?.value

        val typeName = sheetText("type")
        val type = typeName?.let { name -> SheetType.entries.firstOrNull { it.name == name } }
        // An unknown type is refused by name, never silently read as SIMPLE.
        if (typeName != null && type == null) return Result.Refused(Problem.UNKNOWN_TYPE)

        val kindName = (parsed.values["kind"] as? JsonValue.Str)?.value
        val kind = when {
            kindName == KIND_MODEL || kindName == KIND_SHEET -> kindName
            kindName.isNullOrBlank() -> KIND_SHEET
            version >= 3 -> return Result.Refused(Problem.UNKNOWN_TYPE)
            else -> KIND_SHEET
        }

        val columnsRaw = parsed.values["columns"]
        val columns = SheetCodec.decodeColumns(
            MiniJson.write(columnsRaw ?: JsonValue.Arr(emptyList()))
        )
        if (columns.isEmpty()) return Result.Refused(Problem.NO_COLUMNS)
        if (columns.size > SheetModels.MAX_COLUMNS) {
            return Result.Refused(Problem.TOO_MANY_COLUMNS)
        }
        val columnIds = columns.map { it.id }.filter { it.isNotBlank() }
        if (columnIds.distinct().size != columnIds.size) {
            return Result.Refused(Problem.DUPLICATE_ID)
        }
        // Positional references must point inside the table they arrived with.
        val badFormula = columns.any { column -> column.formula.any { it !in columns.indices } }
        val specialRows = SpecialRows.decode(
            MiniJson.write(parsed.values["specialRows"] ?: JsonValue.Arr(emptyList()))
        )
        if (specialRows.size > MAX_SPECIAL_ROWS) return Result.Refused(Problem.TOO_LARGE)
        val badSpecial = specialRows.any { row ->
            row.columns.any { it !in columns.indices } ||
                row.columnIds.any { it.isNotBlank() && it !in columnIds }
        }
        if (badFormula || badSpecial) return Result.Refused(Problem.UNREADABLE)

        // ---- rows: v3 objects keyed by column id; v1/v2 arrays of cells ----
        val rowsRaw = (parsed.values["rows"] as? JsonValue.Arr)?.values.orEmpty()
        if (rowsRaw.size > MAX_ROWS) return Result.Refused(Problem.TOO_MANY_ROWS)
        if (rowsRaw.size.toLong() * columns.size > MAX_CELLS) {
            return Result.Refused(Problem.TOO_LARGE)
        }
        val rowIds = mutableListOf<String>()
        val rowCreatedAt = mutableListOf<Long>()
        val rowUpdatedAt = mutableListOf<Long>()
        var unknownColumnCells = 0
        val typedRows = rowsRaw.map { row ->
            when (row) {
                is JsonValue.Arr -> {
                    rowIds += ""
                    rowCreatedAt += 0L
                    rowUpdatedAt += 0L
                    val cells = row.values.map { TypedCell.fromJson(it) }
                    if (cells.size >= columns.size) cells.take(columns.size)
                    else cells + List(columns.size - cells.size) { TypedCell() }
                }
                is JsonValue.Obj -> {
                    rowIds += (row.values["id"] as? JsonValue.Str)?.value.orEmpty()
                    rowCreatedAt += (row.values["createdAt"] as? JsonValue.Num)
                        ?.value?.toLong() ?: 0L
                    rowUpdatedAt += (row.values["updatedAt"] as? JsonValue.Num)
                        ?.value?.toLong() ?: 0L
                    when (val cells = row.values["cells"]) {
                        is JsonValue.Obj -> {
                            unknownColumnCells += cells.values.keys
                                .count { it !in columnIds }
                            columns.map { column ->
                                cells.values[column.id]
                                    ?.let { TypedCell.fromJson(it) } ?: TypedCell()
                            }
                        }
                        is JsonValue.Arr -> {
                            val list = cells.values.map { TypedCell.fromJson(it) }
                            if (list.size >= columns.size) list.take(columns.size)
                            else list + List(columns.size - list.size) { TypedCell() }
                        }
                        else -> List(columns.size) { TypedCell() }
                    }
                }
                else -> {
                    rowIds += ""
                    rowCreatedAt += 0L
                    rowUpdatedAt += 0L
                    List(columns.size) { TypedCell() }
                }
            }
        }
        if (unknownColumnCells > 0) {
            warnings += "$unknownColumnCells cell(s) belong to columns this file " +
                "does not define and were not imported."
        }
        val presentRowIds = rowIds.filter { it.isNotBlank() }
        if (presentRowIds.distinct().size != presentRowIds.size) {
            return Result.Refused(Problem.DUPLICATE_ID)
        }
        if (typedRows.flatten().any {
                it.value.length > MAX_CELL_CHARS || it.label.length > MAX_CELL_CHARS
            }
        ) {
            return Result.Refused(Problem.TOO_LARGE)
        }
        val rows = typedRows.map { row -> row.map { SheetTypes.display(it) } }
        val unknownCells = typedRows.flatten().count { it.unknown }
        if (unknownCells > 0) {
            warnings += "$unknownCells cell(s) of a type this build does not know " +
                "are kept verbatim."
        }

        val rules = ConditionalRules.decode(
            MiniJson.write(
                parsed.values["conditionalRules"] ?: parsed.values["rules"]
                ?: JsonValue.Arr(emptyList())
            )
        )
        if (rules.size > MAX_RULES) return Result.Refused(Problem.TOO_LARGE)
        val viewsRaw = (parsed.values["views"] as? JsonValue.Arr)?.values.orEmpty()
        if (viewsRaw.size > MAX_VIEWS) return Result.Refused(Problem.TOO_LARGE)
        val views = viewsRaw.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val viewKindName = (obj.values["kind"] as? JsonValue.Str)?.value.orEmpty()
            val viewKind = SheetViews.kindFromWire(viewKindName)
            SheetViewDef(
                id = (obj.values["id"] as? JsonValue.Str)?.value.orEmpty(),
                name = (obj.values["name"] as? JsonValue.Str)?.value.orEmpty(),
                kind = viewKind ?: ViewKind.GRID,
                config = SheetViews.decodeConfig(
                    MiniJson.write(obj.values["config"] ?: JsonValue.Obj(emptyMap()))
                ),
                unknownKind = if (viewKind == null) viewKindName else ""
            )
        }

        // ---- references ----
        val referencesRaw = (parsed.values["references"] as? JsonValue.Arr)
            ?.values.orEmpty()
        val references = mutableListOf<BcsvReference>()
        for (item in referencesRaw) {
            val obj = item as? JsonValue.Obj
                ?: return Result.Refused(Problem.BAD_REFERENCE)
            val reference = BcsvReference(
                rowIndex = (obj.values["row"] as? JsonValue.Num)?.value?.toInt() ?: -1,
                rowId = (obj.values["rowId"] as? JsonValue.Str)?.value.orEmpty(),
                columnId = (obj.values["columnId"] as? JsonValue.Str)?.value.orEmpty(),
                targetKind = (obj.values["targetKind"] as? JsonValue.Str)?.value.orEmpty(),
                targetId = (obj.values["targetId"] as? JsonValue.Str)?.value.orEmpty(),
                targetStableId = (obj.values["targetStableId"] as? JsonValue.Str)
                    ?.value.orEmpty(),
                snapshotLabel = (obj.values["snapshotLabel"] as? JsonValue.Str)
                    ?.value.orEmpty(),
                mode = (obj.values["mode"] as? JsonValue.Str)?.value.orEmpty(),
                snapshotAt = (obj.values["snapshotAt"] as? JsonValue.Num)
                    ?.value?.toLong() ?: 0L,
                snapshotImage = (obj.values["snapshotImage"] as? JsonValue.Str)
                    ?.value.orEmpty()
            )
            val rowOk = reference.rowIndex in typedRows.indices &&
                (reference.rowId.isBlank() ||
                    rowIds.getOrElse(reference.rowIndex) { "" } == reference.rowId ||
                    reference.rowId in presentRowIds &&
                    rowIds.getOrElse(reference.rowIndex) { "" }.isBlank())
            val columnOk = reference.columnId.isBlank() ||
                reference.columnId in columnIds
            if (!rowOk || !columnOk ||
                (reference.targetKind != "relation" &&
                    EntityKind.fromWire(reference.targetKind) == null)
            ) {
                return Result.Refused(Problem.BAD_REFERENCE)
            }
            references += reference
        }
        val effectiveReferences = references.ifEmpty {
            deriveReferences(columns, typedRows, rowIds)
        }

        // ---- assets ----
        val assetsRaw = (parsed.values["assets"] as? JsonValue.Arr)?.values.orEmpty()
        if (assetsRaw.size > MAX_ASSETS) return Result.Refused(Problem.TOO_LARGE)
        val assets = mutableListOf<BcsvAsset>()
        var totalAssetBytes = 0L
        for (item in assetsRaw) {
            val obj = item as? JsonValue.Obj ?: return Result.Refused(Problem.BAD_ASSET)
            val path = (obj.values["path"] as? JsonValue.Str)?.value.orEmpty()
            if (!isSafeAssetPath(path)) return Result.Refused(Problem.UNSAFE_ASSET)
            val encoded = (obj.values["base64"] as? JsonValue.Str)?.value
                ?: return Result.Refused(Problem.BAD_ASSET)
            // Reject before decoding anything huge: base64 expands by 4/3.
            if (encoded.length > (MAX_ASSET_BYTES / 3 + 1) * 4) {
                return Result.Refused(Problem.TOO_LARGE)
            }
            val bytes = try {
                Base64.getDecoder().decode(encoded)
            } catch (failure: IllegalArgumentException) {
                return Result.Refused(Problem.BAD_ASSET)
            }
            if (bytes.size > MAX_ASSET_BYTES) return Result.Refused(Problem.TOO_LARGE)
            totalAssetBytes += bytes.size
            if (totalAssetBytes > MAX_TOTAL_ASSET_BYTES) {
                return Result.Refused(Problem.TOO_LARGE)
            }
            val declaredSize = (obj.values["size"] as? JsonValue.Num)?.value?.toLong()
            if (declaredSize != null && declaredSize != bytes.size.toLong()) {
                return Result.Refused(Problem.BAD_ASSET)
            }
            val hash = sha256Hex(bytes)
            val declaredHash = (obj.values["sha256"] as? JsonValue.Str)?.value.orEmpty()
            if (declaredHash.isNotBlank() && !declaredHash.equals(hash, ignoreCase = true)) {
                return Result.Refused(Problem.BAD_ASSET)
            }
            assets += BcsvAsset(
                path = path,
                bytes = bytes,
                sha256 = hash,
                mime = (obj.values["mime"] as? JsonValue.Str)?.value.orEmpty()
            )
        }
        if (assets.map { it.path }.distinct().size != assets.size) {
            return Result.Refused(Problem.DUPLICATE_ID)
        }
        val embeddedPaths = assets.map { it.path }.toSet()
        val missingImages = typedRows.flatten().count {
            it.type == CellType.IMAGE && it.value.isNotBlank() &&
                it.value !in embeddedPaths
        }
        if (missingImages > 0) {
            warnings += "$missingImages image cell(s) point at a file that is not " +
                "inside this BCSV; the path is kept and the picture will be missing."
        }
        val missingFiles = typedRows.flatten().count {
            it.type == CellType.FILE && it.value.isNotBlank() &&
                it.value !in embeddedPaths
        }
        if (missingFiles > 0) {
            warnings += "$missingFiles file cell(s) point at a file that is not " +
                "inside this BCSV; the name is kept and the file will be missing."
        }

        val cover = sheet?.values?.get("cover") as? JsonValue.Obj
        val coverUri = (cover?.values?.get("asset") as? JsonValue.Str)?.value
            ?: (cover?.values?.get("uri") as? JsonValue.Str)?.value
            ?: sheetText("coverUri").orEmpty()
        val themeObj = (sheet?.values?.get("theme") as? JsonValue.Obj)
            ?: (parsed.values["theme"] as? JsonValue.Obj)

        return Result.Ok(
            SheetPayload(
                title = sheetText("title").orEmpty(),
                type = type ?: SheetType.SIMPLE,
                columns = columns,
                bands = SheetCodec.decodeBands(
                    MiniJson.write(parsed.values["bands"] ?: JsonValue.Arr(emptyList()))
                ),
                restrictScores = (sheet?.values?.get("restrictScores") as? JsonValue.Bool)
                    ?.value
                    ?: (parsed.values["restrict"] as? JsonValue.Bool)?.value ?: false,
                rows = rows,
                note = sheetText("note").orEmpty(),
                kind = kind,
                description = sheetText("description").orEmpty(),
                specialRows = specialRows,
                typedRows = typedRows,
                rules = rules,
                views = views,
                theme = themeObj?.let { theme ->
                    SheetTheme(
                        name = (theme.values["name"] as? JsonValue.Str)?.value.orEmpty(),
                        ground = (theme.values["ground"] as? JsonValue.Str)?.value.orEmpty(),
                        ink = (theme.values["ink"] as? JsonValue.Str)?.value.orEmpty(),
                        header = (theme.values["header"] as? JsonValue.Str)?.value.orEmpty(),
                        computed = (theme.values["computed"] as? JsonValue.Str)
                            ?.value.orEmpty()
                    )
                } ?: SheetTheme(),
                stableId = sheetText("stableId").orEmpty(),
                sourceModelStableId = sheetText("sourceModelStableId").orEmpty(),
                tint = sheetText("tint")?.ifBlank { "auto" } ?: "auto",
                groupPath = ((sheet?.values?.get("groupPath") as? JsonValue.Arr)
                    ?.values.orEmpty())
                    .mapNotNull { (it as? JsonValue.Str)?.value }
                    .filter { it.isNotBlank() }
                    .take(16),
                coverUri = coverUri,
                rowIds = rowIds,
                rowCreatedAt = rowCreatedAt,
                rowUpdatedAt = rowUpdatedAt,
                assets = assets,
                references = effectiveReferences,
                exportedAt = (parsed.values["exportedAt"] as? JsonValue.Num)
                    ?.value?.toLong() ?: 0L,
                sourceVersion = version,
                unknownFields = unknownFields,
                unknownSheetFields = unknownSheetFields,
                importWarnings = warnings
            )
        )
    }
}
