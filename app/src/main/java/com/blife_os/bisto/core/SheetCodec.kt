package com.blife_os.bisto.core

/**
 * How a sheet's columns, cells and colour bands are stored.
 *
 * A column carries a kind, because a grid needs to know which cells the writer types in and which
 * ones the app works out: the percentage in an Exames sheet is a column like any other on screen,
 * but it has no cell to edit. Old sheets stored a bare list of names; those decode as editable
 * columns, so a sheet made in 0.11.1 opens unchanged.
 */
enum class ColumnKind { TEXT, NUMBER, PERCENT, SHARE }

data class SheetColumn(val name: String, val kind: ColumnKind = ColumnKind.TEXT) {
    val computed: Boolean get() = kind == ColumnKind.PERCENT || kind == ColumnKind.SHARE
}

object SheetCodec {

    fun defaultColumns(
        type: SheetType,
        subject: String,
        exam: String,
        score: String,
        max: String,
        percent: String
    ): List<SheetColumn> = when (type) {
        // No header row and three plain columns, the way he asked for it.
        SheetType.SIMPLE -> listOf(
            SheetColumn("A", ColumnKind.TEXT),
            SheetColumn("B", ColumnKind.NUMBER),
            SheetColumn("C", ColumnKind.TEXT)
        )
        SheetType.EXAMES -> listOf(
            SheetColumn(subject, ColumnKind.TEXT),
            SheetColumn(exam, ColumnKind.TEXT),
            SheetColumn(score, ColumnKind.NUMBER),
            SheetColumn(max, ColumnKind.NUMBER),
            SheetColumn(percent, ColumnKind.PERCENT)
        )
        SheetType.BER -> listOf(
            SheetColumn(exam, ColumnKind.TEXT),
            SheetColumn(score, ColumnKind.NUMBER),
            SheetColumn(percent, ColumnKind.SHARE)
        )
    }

    fun encodeColumns(columns: List<SheetColumn>): String = MiniJson.write(
        MiniJson.arr(
            columns.map { column ->
                MiniJson.obj(
                    "name" to MiniJson.str(column.name),
                    "kind" to MiniJson.str(column.kind.name)
                )
            }
        )
    )

    fun decodeColumns(json: String?): List<SheetColumn> {
        if (json.isNullOrBlank()) return emptyList()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Arr ?: return emptyList()
        return parsed.values.mapNotNull { item ->
            when (item) {
                // A column saved before kinds existed.
                is JsonValue.Str -> SheetColumn(item.value, ColumnKind.TEXT)
                is JsonValue.Obj -> {
                    val name = (item.values["name"] as? JsonValue.Str)?.value ?: return@mapNotNull null
                    val kind = (item.values["kind"] as? JsonValue.Str)?.value
                        ?.let { value -> ColumnKind.entries.firstOrNull { it.name == value } }
                        ?: ColumnKind.TEXT
                    SheetColumn(name, kind)
                }
                else -> null
            }
        }
    }

    fun encodeStrings(values: List<String>): String =
        MiniJson.write(MiniJson.arr(values.map { MiniJson.str(it) }))

    fun decodeStrings(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Arr ?: return emptyList()
        return parsed.values.mapNotNull { (it as? JsonValue.Str)?.value }
    }

    fun encodeBands(bands: List<ColorBand>): String = MiniJson.write(
        MiniJson.arr(
            bands.map { band ->
                MiniJson.obj(
                    "min" to MiniJson.num(band.minPercent),
                    "color" to MiniJson.str(band.color.name)
                )
            }
        )
    )

    fun decodeBands(json: String?): List<ColorBand> {
        if (json.isNullOrBlank()) return SheetMath.defaultBands()
        val parsed = runCatching { MiniJson.parse(json) }.getOrNull() as? JsonValue.Arr
            ?: return SheetMath.defaultBands()
        val bands = parsed.values.mapNotNull { item ->
            val obj = item as? JsonValue.Obj ?: return@mapNotNull null
            val min = (obj.values["min"] as? JsonValue.Num)?.value ?: return@mapNotNull null
            val color = (obj.values["color"] as? JsonValue.Str)?.value
                ?.let { name -> BandColor.entries.firstOrNull { it.name == name } }
                ?: return@mapNotNull null
            ColorBand(min, color)
        }
        return bands.ifEmpty { SheetMath.defaultBands() }
    }
}
