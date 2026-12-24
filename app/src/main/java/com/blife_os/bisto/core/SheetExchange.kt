package com.blife_os.bisto.core

/**
 * Moving a sheet out of the app and back in.
 *
 * Two shapes, because they answer two different needs:
 *
 * CSV  - the plain spreadsheet file. One header line of column names, then a line per row. It
 *        carries the table and nothing else: the kinds, the colour bands and the rules have no
 *        place in a plain CSV, and pretending otherwise would break the file for every other app.
 *
 * BCSV - this app's own file: a magic first line, a version number, and the whole sheet as JSON
 *        underneath - title, type, columns with their kinds, bands, rules and rows. Opening one
 *        brings the sheet back exactly as it left, and an older or newer version is refused by
 *        name instead of being half-read.
 */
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
    val theme: SheetTheme = SheetTheme()
)

object SheetExchange {

    const val MAGIC = "#BLIFE-BCSV"
    const val VERSION = 2
    /** Files from before version 2 are still read: they simply carry less. */
    val READABLE = 1..VERSION
    const val KIND_SHEET = "sheet"
    const val KIND_MODEL = "model"

    /** Which file to write when he exports. */
    enum class Kind { CSV, BCSV }

    /** What went wrong, in a form the screen can say in words. */
    enum class Problem { NOT_A_SHEET, UNSUPPORTED_VERSION, UNREADABLE, EMPTY, NO_COLUMNS }

    sealed interface Result {
        data class Ok(val payload: SheetPayload) : Result
        data class Refused(val problem: Problem, val version: Int? = null) : Result
    }

    // ---------- plain CSV ----------

    fun toCsv(payload: SheetPayload): String = buildString {
        append(csvLine(payload.columns.map { it.name }))
        payload.rows.forEach { row ->
            append('\n')
            append(csvLine(row))
        }
    }

    fun fromCsv(text: String): Result {
        val lines = readCsv(text)
        if (lines.isEmpty()) return Result.Refused(Problem.EMPTY)
        val header = lines.first()
        if (header.isEmpty()) return Result.Refused(Problem.NO_COLUMNS)
        val width = header.size
        return Result.Ok(
            SheetPayload(
                title = "",
                type = SheetType.SIMPLE,
                // A plain CSV has no kinds, so every column is a text column: nothing is claimed
                // about the numbers that a plain file cannot back up.
                columns = header.map { SheetColumn(it, ColumnKind.TEXT) },
                bands = SheetMath.defaultBands(),
                restrictScores = false,
                rows = lines.drop(1).map { SheetGrid.fit(it, width) }
            )
        )
    }

    private fun csvLine(cells: List<String>): String =
        cells.joinToString(",") { cell ->
            if (cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
                "\"" + cell.replace("\"", "\"\"") + "\""
            } else {
                cell
            }
        }

    /** RFC 4180 reading: quotes hold commas and newlines, and a doubled quote is one quote. */
    fun readCsv(text: String): List<List<String>> {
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
                !quoted && ch == ',' -> {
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

    // ---------- BCSV ----------

    fun toBcsv(payload: SheetPayload): String {
        // The columns are written with everything they carry - kind, rule, choices, formula, word
        // rules - because a model that loses its conditions is not a model.
        val columns = runCatching {
            MiniJson.parse(SheetCodec.encodeColumns(payload.columns))
        }.getOrDefault(JsonValue.Arr(emptyList()))
        val body = MiniJson.obj(
            "schemaVersion" to MiniJson.num(VERSION),
            "title" to MiniJson.str(payload.title),
            "description" to MiniJson.str(payload.description),
            "note" to MiniJson.str(payload.note),
            "kind" to MiniJson.str(payload.kind),
            "type" to MiniJson.str(payload.type.name),
            "restrict" to JsonValue.Bool(payload.restrictScores),
            "columns" to columns,
            "bands" to MiniJson.arr(
                payload.bands.map { band ->
                    MiniJson.obj(
                        "min" to MiniJson.num(band.minPercent),
                        "color" to MiniJson.str(band.color.name)
                    )
                }
            ),
            "specialRows" to runCatching {
                MiniJson.parse(SpecialRows.encode(payload.specialRows))
            }.getOrDefault(JsonValue.Arr(emptyList())),
            "theme" to MiniJson.obj(
                "name" to MiniJson.str(payload.theme.name),
                "ground" to MiniJson.str(payload.theme.ground),
                "ink" to MiniJson.str(payload.theme.ink),
                "header" to MiniJson.str(payload.theme.header),
                "computed" to MiniJson.str(payload.theme.computed)
            ),
            "rows" to MiniJson.arr(payload.rows.map { row -> MiniJson.arr(row.map { MiniJson.str(it) }) })
        )
        return "$MAGIC $VERSION\n" + MiniJson.write(body)
    }

    fun fromBcsv(text: String): Result {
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

        val type = (parsed.values["type"] as? JsonValue.Str)?.value
            ?.let { name -> SheetType.entries.firstOrNull { it.name == name } }
            ?: SheetType.SIMPLE
        val columns = SheetCodec.decodeColumns(MiniJson.write(parsed.values["columns"] ?: JsonValue.Arr(emptyList())))
        if (columns.isEmpty()) return Result.Refused(Problem.NO_COLUMNS)

        val rows = (parsed.values["rows"] as? JsonValue.Arr)?.values.orEmpty().map { row ->
            val cells = (row as? JsonValue.Arr)?.values.orEmpty().mapNotNull { (it as? JsonValue.Str)?.value }
            SheetGrid.fit(cells, columns.size)
        }

        return Result.Ok(
            SheetPayload(
                title = (parsed.values["title"] as? JsonValue.Str)?.value.orEmpty(),
                type = type,
                columns = columns,
                bands = SheetCodec.decodeBands(MiniJson.write(parsed.values["bands"] ?: JsonValue.Arr(emptyList()))),
                restrictScores = (parsed.values["restrict"] as? JsonValue.Bool)?.value ?: false,
                rows = rows,
                note = (parsed.values["note"] as? JsonValue.Str)?.value.orEmpty(),
                // Both keys are accepted: a file written elsewhere may say "type" where this app
                // writes "kind", and refusing it over a word would be silly.
                kind = ((parsed.values["kind"] ?: parsed.values["type"]) as? JsonValue.Str)?.value
                    ?.takeIf { it == KIND_MODEL || it == KIND_SHEET } ?: KIND_SHEET,
                description = (parsed.values["description"] as? JsonValue.Str)?.value.orEmpty(),
                specialRows = SpecialRows.decode(
                    MiniJson.write(parsed.values["specialRows"] ?: JsonValue.Arr(emptyList()))
                ),
                theme = (parsed.values["theme"] as? JsonValue.Obj)?.let { theme ->
                    SheetTheme(
                        name = (theme.values["name"] as? JsonValue.Str)?.value.orEmpty(),
                        ground = (theme.values["ground"] as? JsonValue.Str)?.value.orEmpty(),
                        ink = (theme.values["ink"] as? JsonValue.Str)?.value.orEmpty(),
                        header = (theme.values["header"] as? JsonValue.Str)?.value.orEmpty(),
                        computed = (theme.values["computed"] as? JsonValue.Str)?.value.orEmpty()
                    )
                } ?: SheetTheme()
            )
        )
    }
}
