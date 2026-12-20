package com.blife_os.bisto.core

/**
 * How a sheet's columns, cells and colour bands are stored. Small enough to read in a backup file
 * by eye, and forgiving enough that a hand-edited or half-written row does not crash a screen.
 */
object SheetCodec {

    fun defaultColumns(type: SheetType, subject: String, exam: String, score: String, max: String): List<String> =
        when (type) {
            SheetType.SIMPLE -> listOf(subject, exam, score)
            SheetType.EXAMES -> listOf(subject, exam, score, max)
            SheetType.BER -> listOf(exam, score)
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
