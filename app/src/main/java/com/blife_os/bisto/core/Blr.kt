package com.blife_os.bisto.core

import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * The BLR file: a real binary container, not JSON under a new extension.
 *
 * ```
 * offset  size  what
 * 0       4     magic "BLR1"
 * 4       1     format version (1)
 * 5       1     flags: bit0 = the file carries progress data
 * 6       2     reserved, zero
 * 8       4     payload length, big endian
 * 12      n     payload: the sections below, deflated
 * 12+n    4     CRC32 of everything from byte 0 to the last payload byte
 * ```
 *
 * The payload is a count of sections, then each section as `id (1) | length (4) | body`. A reader
 * that meets a section it does not know skips it by its length, which is what lets an older app
 * read a newer file without guessing, and a newer app read an older one.
 *
 * Pictures and any other file a roadmap refers to are carried in the ASSETS section: the archive
 * holds the bytes, so an imported roadmap never points at a file the other phone does not have.
 */
object Blr {

    val MAGIC = byteArrayOf('B'.code.toByte(), 'L'.code.toByte(), 'R'.code.toByte(), '1'.code.toByte())
    const val FORMAT_VERSION = 1
    const val FLAG_PROGRESS = 1

    const val SECTION_ROADMAP = 1
    const val SECTION_BLOCKS = 2
    const val SECTION_ITEMS = 3
    const val SECTION_EDGES = 4
    const val SECTION_SHEETS = 5
    const val SECTION_ROWS = 6
    const val SECTION_ASSETS = 7

    /** A roadmap as a file sees it: everything but the database's own ids. */
    data class Blueprint(
        val name: String,
        val tag: String = "",
        val note: String = "",
        val workMode: Boolean = false,
        val outerColor: Long? = null,
        val innerColor: Long? = null,
        /** The asset name of the inner picture, or empty. */
        val innerImage: String = "",
        val blocks: List<Block> = emptyList(),
        val items: List<Item> = emptyList(),
        val edges: List<Edge> = emptyList(),
        val sheets: List<Sheet> = emptyList(),
        val rows: List<SheetRow> = emptyList(),
        /** name -> bytes. Every file the roadmap refers to is in here. */
        val assets: Map<String, ByteArray> = emptyMap()
    )

    data class Block(
        val localId: Long,
        val kind: String,
        val title: String,
        val description: String = "",
        val colorArgb: Long = 0xFF7AA2FF,
        val placement: String = "CENTER",
        val size: String = "BIG",
        val fillStyle: String = "PLAIN",
        val arrowShape: String = "STRAIGHT",
        val medal: String = "NONE",
        val heightPercent: Double = 40.0,
        val imageName: String? = null,
        val xPercent: Double = -1.0,
        val yPercent: Double = -1.0,
        val position: Int = 0
    )

    data class Item(
        val localId: Long,
        val blockLocalId: Long,
        val title: String,
        val kind: String = "TODO",
        val weight: Double = 1.0,
        val numberValue: Double? = null,
        val percent: Double? = null,
        val target: Double = 0.0,
        val body: String = "",
        val imageName: String? = null,
        val sheetLocalId: Long? = null,
        val parentLocalId: Long? = null,
        val position: Int = 0,
        // Progress, only meaningful when the file carries it.
        val done: Boolean = false,
        val doneAt: Long? = null,
        val current: Double = 0.0,
        val confirmed: Boolean = false,
        val resultValue: Double? = null
    )

    data class Edge(val fromLocalId: Long, val toLocalId: Long, val shape: String, val dependency: String)

    data class Sheet(val localId: Long, val title: String, val columnsJson: String)

    data class SheetRow(val sheetLocalId: Long, val position: Int, val cellsJson: String)

    data class File(val withProgress: Boolean, val blueprint: Blueprint)

    sealed class Error(val message: String) {
        class NotBlr : Error("not a BLR file")
        class UnsupportedVersion(val version: Int) : Error("BLR version $version is newer than this app")
        class Corrupt(val why: String) : Error("the BLR file is damaged: $why")
    }

    class Result private constructor(val file: File?, val error: Error?) {
        val ok: Boolean get() = file != null
        companion object {
            fun of(file: File) = Result(file, null)
            fun failed(error: Error) = Result(null, error)
        }
    }

    // ---------------------------------------------------------------- writing

    fun encode(file: File): ByteArray {
        val sections = ByteArrayOutputStream()
        val count = SectionWriter()
        count.int(
            listOf(
                SECTION_ROADMAP, SECTION_BLOCKS, SECTION_ITEMS, SECTION_EDGES,
                SECTION_SHEETS, SECTION_ROWS, SECTION_ASSETS
            ).size
        )
        sections.write(count.bytes())

        fun section(id: Int, body: ByteArray) {
            sections.write(id)
            val head = Writer().int(body.size)
            sections.write(head.bytes())
            sections.write(body)
        }

        section(SECTION_ROADMAP, roadmapSection(file.blueprint))
        section(SECTION_BLOCKS, blocksSection(file.blueprint.blocks))
        section(SECTION_ITEMS, itemsSection(file.blueprint.items, file.withProgress))
        section(SECTION_EDGES, edgesSection(file.blueprint.edges))
        section(SECTION_SHEETS, sheetsSection(file.blueprint.sheets))
        section(SECTION_ROWS, rowsSection(file.blueprint.rows))
        section(SECTION_ASSETS, assetsSection(file.blueprint.assets))

        val payload = deflate(sections.toByteArray())
        val out = ByteArrayOutputStream()
        out.write(MAGIC)
        out.write(FORMAT_VERSION)
        out.write(if (file.withProgress) FLAG_PROGRESS else 0)
        out.write(0)
        out.write(0)
        out.write(Writer().int(payload.size).bytes())
        out.write(payload)
        val crc = CRC32().apply { update(out.toByteArray()) }.value.toInt()
        out.write(Writer().int(crc).bytes())
        return out.toByteArray()
    }

    private fun roadmapSection(b: Blueprint) = Writer().apply {
        string(b.name); string(b.tag); string(b.note)
        bool(b.workMode)
        nullableLong(b.outerColor); nullableLong(b.innerColor)
        string(b.innerImage)
    }.bytes()

    private fun blocksSection(blocks: List<Block>) = Writer().apply {
        int(blocks.size)
        blocks.forEach { block ->
            long(block.localId); string(block.kind); string(block.title); string(block.description)
            long(block.colorArgb); string(block.placement); string(block.size)
            string(block.fillStyle); string(block.arrowShape); string(block.medal)
            double(block.heightPercent)
            nullableString(block.imageName)
            double(block.xPercent); double(block.yPercent)
            int(block.position)
        }
    }.bytes()

    private fun itemsSection(items: List<Item>, withProgress: Boolean) = Writer().apply {
        int(items.size)
        items.forEach { item ->
            long(item.localId); long(item.blockLocalId); string(item.title); string(item.kind)
            double(item.weight)
            nullableDouble(item.numberValue); nullableDouble(item.percent)
            double(item.target)
            string(item.body)
            nullableString(item.imageName)
            nullableLong(item.sheetLocalId); nullableLong(item.parentLocalId)
            int(item.position)
            bool(withProgress && item.done)
            nullableLong(if (withProgress) item.doneAt else null)
            double(if (withProgress) item.current else 0.0)
            bool(withProgress && item.confirmed)
            nullableDouble(if (withProgress) item.resultValue else null)
        }
    }.bytes()

    private fun edgesSection(edges: List<Edge>) = Writer().apply {
        int(edges.size)
        edges.forEach { edge ->
            long(edge.fromLocalId); long(edge.toLocalId)
            string(edge.shape); string(edge.dependency)
        }
    }.bytes()

    private fun sheetsSection(sheets: List<Sheet>) = Writer().apply {
        int(sheets.size)
        sheets.forEach { sheet ->
            long(sheet.localId); string(sheet.title); string(sheet.columnsJson)
        }
    }.bytes()

    private fun rowsSection(rows: List<SheetRow>) = Writer().apply {
        int(rows.size)
        rows.forEach { row ->
            long(row.sheetLocalId); int(row.position); string(row.cellsJson)
        }
    }.bytes()

    private fun assetsSection(assets: Map<String, ByteArray>) = Writer().apply {
        int(assets.size)
        assets.forEach { (name, data) ->
            string(name)
            int(data.size)
            bytes(data)
        }
    }.bytes()

    // ---------------------------------------------------------------- reading

    fun decode(bytes: ByteArray): Result {
        if (bytes.size < 16) return Result.failed(Error.NotBlr())
        if (!bytes.copyOfRange(0, 4).contentEquals(MAGIC)) return Result.failed(Error.NotBlr())
        val version = bytes[4].toInt() and 0xFF
        if (version > FORMAT_VERSION) return Result.failed(Error.UnsupportedVersion(version))
        val flags = bytes[5].toInt() and 0xFF
        val payloadLength = readInt(bytes, 8)
        if (payloadLength < 0 || 12 + payloadLength + 4 > bytes.size) {
            return Result.failed(Error.Corrupt("the length in the header does not match the file"))
        }
        val payload = bytes.copyOfRange(12, 12 + payloadLength)
        val storedCrc = readInt(bytes, 12 + payloadLength)
        val actual = CRC32().apply { update(bytes, 0, 12 + payloadLength) }.value.toInt()
        if (storedCrc != actual) return Result.failed(Error.Corrupt("the checksum does not match"))

        val raw = inflate(payload) ?: return Result.failed(Error.Corrupt("the contents could not be read"))
        val reader = Reader(raw)
        val sectionCount = runCatching { reader.int() }.getOrElse {
            return Result.failed(Error.Corrupt("the section list is missing"))
        }
        var blueprint = Blueprint(name = "")
        var withProgress = flags and FLAG_PROGRESS != 0
        repeat(sectionCount) {
            val id = runCatching { reader.u8() }.getOrElse {
                return Result.failed(Error.Corrupt("a section header is cut short"))
            }
            val length = runCatching { reader.int() }.getOrElse {
                return Result.failed(Error.Corrupt("a section header is cut short"))
            }
            if (length < 0 || length > reader.remaining()) {
                return Result.failed(Error.Corrupt("a section runs past the end of the file"))
            }
            val body = reader.take(length)
            val sectionReader = Reader(body)
            runCatching {
                when (id) {
                    SECTION_ROADMAP -> {
                        blueprint = blueprint.copy(
                            name = sectionReader.string(),
                            tag = sectionReader.string(),
                            note = sectionReader.string(),
                            workMode = sectionReader.bool(),
                            outerColor = sectionReader.nullableLong(),
                            innerColor = sectionReader.nullableLong(),
                            innerImage = sectionReader.string()
                        )
                    }
                    SECTION_BLOCKS -> {
                        val count = sectionReader.int()
                        val blocks = ArrayList<Block>(count)
                        repeat(count) {
                            blocks.add(
                                Block(
                                    localId = sectionReader.long(),
                                    kind = sectionReader.string(),
                                    title = sectionReader.string(),
                                    description = sectionReader.string(),
                                    colorArgb = sectionReader.long(),
                                    placement = sectionReader.string(),
                                    size = sectionReader.string(),
                                    fillStyle = sectionReader.string(),
                                    arrowShape = sectionReader.string(),
                                    medal = sectionReader.string(),
                                    heightPercent = sectionReader.double(),
                                    imageName = sectionReader.nullableString(),
                                    xPercent = sectionReader.double(),
                                    yPercent = sectionReader.double(),
                                    position = sectionReader.int()
                                )
                            )
                        }
                        blueprint = blueprint.copy(blocks = blocks)
                    }
                    SECTION_ITEMS -> {
                        val count = sectionReader.int()
                        val items = ArrayList<Item>(count)
                        repeat(count) {
                            items.add(
                                Item(
                                    localId = sectionReader.long(),
                                    blockLocalId = sectionReader.long(),
                                    title = sectionReader.string(),
                                    kind = sectionReader.string(),
                                    weight = sectionReader.double(),
                                    numberValue = sectionReader.nullableDouble(),
                                    percent = sectionReader.nullableDouble(),
                                    target = sectionReader.double(),
                                    body = sectionReader.string(),
                                    imageName = sectionReader.nullableString(),
                                    sheetLocalId = sectionReader.nullableLong(),
                                    parentLocalId = sectionReader.nullableLong(),
                                    position = sectionReader.int(),
                                    done = sectionReader.bool(),
                                    doneAt = sectionReader.nullableLong(),
                                    current = sectionReader.double(),
                                    confirmed = sectionReader.bool(),
                                    resultValue = sectionReader.nullableDouble()
                                )
                            )
                        }
                        blueprint = blueprint.copy(items = items)
                    }
                    SECTION_EDGES -> {
                        val count = sectionReader.int()
                        val edges = ArrayList<Edge>(count)
                        repeat(count) {
                            edges.add(
                                Edge(
                                    fromLocalId = sectionReader.long(),
                                    toLocalId = sectionReader.long(),
                                    shape = sectionReader.string(),
                                    dependency = sectionReader.string()
                                )
                            )
                        }
                        blueprint = blueprint.copy(edges = edges)
                    }
                    SECTION_SHEETS -> {
                        val count = sectionReader.int()
                        val sheets = ArrayList<Sheet>(count)
                        repeat(count) {
                            sheets.add(
                                Sheet(
                                    localId = sectionReader.long(),
                                    title = sectionReader.string(),
                                    columnsJson = sectionReader.string()
                                )
                            )
                        }
                        blueprint = blueprint.copy(sheets = sheets)
                    }
                    SECTION_ROWS -> {
                        val count = sectionReader.int()
                        val rows = ArrayList<SheetRow>(count)
                        repeat(count) {
                            rows.add(
                                SheetRow(
                                    sheetLocalId = sectionReader.long(),
                                    position = sectionReader.int(),
                                    cellsJson = sectionReader.string()
                                )
                            )
                        }
                        blueprint = blueprint.copy(rows = rows)
                    }
                    SECTION_ASSETS -> {
                        val count = sectionReader.int()
                        val assets = LinkedHashMap<String, ByteArray>()
                        repeat(count) {
                            val name = sectionReader.string()
                            val size = sectionReader.int()
                            assets[name] = sectionReader.take(size)
                        }
                        blueprint = blueprint.copy(assets = assets)
                    }
                    else -> Unit // A section this version does not know: its length already skipped it.
                }
            }.onFailure {
                return Result.failed(Error.Corrupt("a section could not be read"))
            }
        }
        if (blueprint.name.isBlank()) return Result.failed(Error.Corrupt("the roadmap has no name"))
        return Result.of(File(withProgress, blueprint))
    }

    /** The file is what it says it is, before anything is written anywhere. */
    fun looksLikeBlr(head: ByteArray): Boolean =
        head.size >= 4 && head.copyOfRange(0, 4).contentEquals(MAGIC)

    // ---------------------------------------------------------------- bytes

    private fun deflate(bytes: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(bytes)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (!deflater.finished()) {
            val read = deflater.deflate(buffer)
            out.write(buffer, 0, read)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun inflate(bytes: ByteArray): ByteArray? = runCatching {
        val inflater = Inflater()
        inflater.setInput(bytes)
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (!inflater.finished()) {
            val read = inflater.inflate(buffer)
            if (read == 0 && inflater.needsInput()) break
            out.write(buffer, 0, read)
        }
        inflater.end()
        out.toByteArray()
    }.getOrNull()

    private fun readInt(bytes: ByteArray, at: Int): Int =
        ((bytes[at].toInt() and 0xFF) shl 24) or
            ((bytes[at + 1].toInt() and 0xFF) shl 16) or
            ((bytes[at + 2].toInt() and 0xFF) shl 8) or
            (bytes[at + 3].toInt() and 0xFF)

    /** Writes the primitives, in one order, so a reader can follow without guessing. */
    class Writer {
        private val out = ByteArrayOutputStream()
        fun bytes(value: ByteArray) = apply { out.write(value) }
        fun int(value: Int) = apply {
            out.write((value ushr 24) and 0xFF)
            out.write((value ushr 16) and 0xFF)
            out.write((value ushr 8) and 0xFF)
            out.write(value and 0xFF)
        }
        fun long(value: Long) = apply { int((value ushr 32).toInt()); int(value.toInt()) }
        fun double(value: Double) = apply { long(value.toRawBits()) }
        fun bool(value: Boolean) = apply { out.write(if (value) 1 else 0) }
        fun string(value: String) = apply {
            val data = value.toByteArray(Charsets.UTF_8)
            int(data.size)
            out.write(data)
        }
        fun nullableString(value: String?) = apply {
            bool(value != null)
            if (value != null) string(value)
        }
        fun nullableLong(value: Long?) = apply {
            bool(value != null)
            if (value != null) long(value)
        }
        fun nullableDouble(value: Double?) = apply {
            bool(value != null)
            if (value != null) double(value)
        }
        fun bytes() = out.toByteArray()
    }

    /** Reads what [Writer] wrote, and refuses to read past the end. */
    class Reader(private val data: ByteArray) {
        private var at = 0
        fun remaining(): Int = data.size - at
        fun u8(): Int {
            require(at < data.size) { "end of data" }
            return data[at++].toInt() and 0xFF
        }
        fun int(): Int {
            require(remaining() >= 4) { "end of data" }
            val value = readInt(data, at)
            at += 4
            return value
        }
        fun long(): Long = (int().toLong() shl 32) or (int().toLong() and 0xFFFFFFFFL)
        fun double(): Double = Double.fromBits(long())
        fun bool(): Boolean = u8() != 0
        fun string(): String {
            val size = int()
            require(size >= 0 && size <= remaining()) { "bad string length" }
            val value = String(data, at, size, Charsets.UTF_8)
            at += size
            return value
        }
        fun nullableString(): String? = if (bool()) string() else null
        fun nullableLong(): Long? = if (bool()) long() else null
        fun nullableDouble(): Double? = if (bool()) double() else null
        fun take(size: Int): ByteArray {
            require(size >= 0 && size <= remaining()) { "bad block length" }
            val value = data.copyOfRange(at, at + size)
            at += size
            return value
        }
    }

    /** Only used for the section count, which is written before the sections are known. */
    private class SectionWriter {
        private val out = ByteArrayOutputStream()
        fun int(value: Int) = out.write(Writer().int(value).bytes())
        fun bytes() = out.toByteArray()
    }
}
