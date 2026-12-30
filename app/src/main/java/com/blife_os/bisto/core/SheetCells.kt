package com.blife_os.bisto.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/**
 * Typed sheet cells (Phase 5, codec v2).
 *
 * Storage stays in `sheet_rows.cellsJson`. A plain JSON string is a text cell,
 * exactly as before codec v2, so old rows read unchanged. Any other type is an
 * envelope `{"t":<type>,"v":<canonical value>,"label":<snapshot label>}`.
 * A type this build does not know keeps its whole envelope verbatim in
 * [TypedCell.rawJson] and round-trips untouched — never downgraded, never
 * dropped, and its slot never shifts the cells after it.
 */
enum class CellType(val wire: String) {
    TEXT("text"), NUMBER("number"), BOOLEAN("boolean"), CHECKBOX("checkbox"),
    DATE("date"), TIME("time"), DATETIME("datetime"), SELECT("select"),
    MULTI_SELECT("multi-select"), STATUS("status"), PROGRESS("progress"),
    RATING("rating"), URL("url"), EMAIL("email"), PHONE("phone"),
    IMAGE("image"), PERSON("person"), RELATION("relation"), FORMULA("formula"),
    CREATED_TIME("created-time"), LAST_MODIFIED("last-modified"),
    /**
     * An attached file: [TypedCell.value] is the stored copy
     * (`attachments/…`, copied in through SAF like note attachments),
     * [TypedCell.label] the original file name shown in the grid.
     */
    FILE("file");

    companion object {
        fun fromWire(wire: String): CellType? =
            entries.firstOrNull { it.wire == wire || it.name == wire }
    }
}

data class TypedCell(
    val type: CellType = CellType.TEXT,
    /** Canonical value: ISO date/time, plain number text, choice text, id for refs. */
    val value: String = "",
    /** Snapshot label for person/relation refs, so a missing target still reads. */
    val label: String = "",
    /** A type name this build does not know; [rawJson] is its verbatim envelope. */
    val unknownType: String = "",
    val rawJson: String = "",
    /**
     * Person/relation references (Phase 7): [value] is the target's stable id,
     * [label] its last-known (live) or copied (snapshot) label, [refMode] is
     * "live" or "snapshot" (empty reads as live, as pre-Phase-7 cells were),
     * [targetKind] the EntityKind wire for relation cells, [snapshotAt] when a
     * snapshot was taken, [imageUri] the snapshot/last-known image.
     */
    val refMode: String = "",
    val targetKind: String = "",
    val snapshotAt: Long = 0L,
    val imageUri: String = ""
) {
    val isReference: Boolean get() = type == CellType.PERSON || type == CellType.RELATION
    val referenceMode: ReferenceMode get() = ReferenceMode.fromWire(refMode)

    /** This cell as a Phase 7 reference value; null for non-reference cells. */
    fun referenceValue(): ReferenceValue? {
        if (!isReference || value.isBlank()) return null
        val kind = if (type == CellType.PERSON) EntityKind.PERSON
            else EntityKind.fromWire(targetKind) ?: EntityKind.PERSON
        return ReferenceValue(
            target = EntityRef(kind, value),
            mode = referenceMode,
            label = label,
            imageUri = imageUri,
            snapshotAt = snapshotAt
        )
    }

    val unknown: Boolean get() = unknownType.isNotBlank()
    val empty: Boolean get() = !unknown && value.isBlank() && label.isBlank()

    fun toJson(): JsonValue = when {
        unknown && rawJson.isNotBlank() ->
            runCatching { MiniJson.parse(rawJson) }.getOrNull() ?: MiniJson.str(value)
        type == CellType.TEXT -> MiniJson.str(value)
        else -> {
            val fields = linkedMapOf<String, JsonValue>(
                "t" to MiniJson.str(type.wire),
                "v" to MiniJson.str(value),
                "label" to MiniJson.str(label)
            )
            if (refMode.isNotBlank()) fields["mode"] = MiniJson.str(refMode)
            if (targetKind.isNotBlank()) fields["kind"] = MiniJson.str(targetKind)
            if (snapshotAt > 0L) fields["snapshotAt"] = MiniJson.num(snapshotAt)
            if (imageUri.isNotBlank()) fields["image"] = MiniJson.str(imageUri)
            JsonValue.Obj(fields)
        }
    }

    companion object {
        fun text(value: String) = TypedCell(CellType.TEXT, value)

        fun fromJson(item: JsonValue): TypedCell = when (item) {
            is JsonValue.Str -> text(item.value)
            is JsonValue.Obj -> {
                val wire = (item.values["t"] as? JsonValue.Str)?.value.orEmpty()
                val value = when (val v = item.values["v"]) {
                    is JsonValue.Str -> v.value
                    is JsonValue.Num -> SheetMath.formatNumber(v.value)
                    is JsonValue.Bool -> v.value.toString()
                    is JsonValue.Arr -> v.values.joinToString(",") {
                        (it as? JsonValue.Str)?.value.orEmpty()
                    }
                    else -> ""
                }
                val label = (item.values["label"] as? JsonValue.Str)?.value.orEmpty()
                val refMode = (item.values["mode"] as? JsonValue.Str)?.value.orEmpty()
                val targetKind = (item.values["kind"] as? JsonValue.Str)?.value.orEmpty()
                val snapshotAt = (item.values["snapshotAt"] as? JsonValue.Num)
                    ?.value?.toLong() ?: 0L
                val imageUri = (item.values["image"] as? JsonValue.Str)?.value.orEmpty()
                val type = CellType.fromWire(wire)
                if (type == null) {
                    // Unknown type: keep the envelope exactly as written.
                    TypedCell(
                        type = CellType.TEXT, value = value, label = label,
                        unknownType = wire.ifBlank { "unknown" },
                        rawJson = MiniJson.write(item)
                    )
                } else {
                    TypedCell(
                        type, value, label,
                        refMode = refMode, targetKind = targetKind,
                        snapshotAt = snapshotAt, imageUri = imageUri
                    )
                }
            }
            // A number/bool/null in a cell slot keeps its slot as an unknown cell
            // rather than vanishing and shifting the row left.
            else -> TypedCell(
                value = when (item) {
                    is JsonValue.Num -> SheetMath.formatNumber(item.value)
                    is JsonValue.Bool -> item.value.toString()
                    else -> ""
                },
                unknownType = "raw",
                rawJson = MiniJson.write(item)
            )
        }
    }
}

/** Per-type parsing, validation, display, sort keys and filter matching. Pure and tested. */
object SheetTypes {

    /** Why a typed value was refused, in a form the UI can localise. */
    enum class Problem {
        NOT_A_NUMBER, NOT_A_DATE, NOT_A_TIME, NOT_A_DATETIME, NOT_A_CHOICE,
        OUT_OF_RANGE, BAD_URL, BAD_EMAIL, BAD_PHONE, BAD_BOOLEAN, READ_ONLY
    }

    sealed interface Parsed {
        data class Ok(val cell: TypedCell) : Parsed
        data class Refused(val problem: Problem) : Parsed
    }

    val STATUS_CHOICES = listOf("Not started", "In progress", "Done", "Delayed", "Parked")

    fun choicesFor(column: SheetColumn): List<String> = when (column.effectiveType) {
        CellType.STATUS -> column.choices.ifEmpty { STATUS_CHOICES }
        else -> column.choices
    }

    /**
     * Turns what was typed/picked into a canonical typed cell, or refuses it.
     * Empty is always a valid (cleared) cell. SELECT/STATUS/MULTI_SELECT are
     * enforced against the column's choices — a value outside them is refused,
     * never silently kept (the audit's unenforced-CHOICES fix).
     */
    fun parse(
        column: SheetColumn,
        raw: String,
        label: String = "",
        refMode: String = "",
        targetKind: String = "",
        snapshotAt: Long = 0L,
        imageUri: String = ""
    ): Parsed {
        val type = column.effectiveType
        val text = raw.trim()
        if (text.isEmpty()) return Parsed.Ok(TypedCell(type, ""))
        fun ok(value: String, cellLabel: String = label) =
            Parsed.Ok(
                TypedCell(
                    type, value, cellLabel,
                    refMode = refMode, targetKind = targetKind,
                    snapshotAt = snapshotAt, imageUri = imageUri
                )
            )
        fun no(problem: Problem) = Parsed.Refused(problem)
        return when (type) {
            CellType.TEXT, CellType.IMAGE, CellType.FILE -> ok(raw)
            CellType.NUMBER -> SheetMath.parseNumber(text)
                ?.let { ok(canonicalNumber(it)) } ?: no(Problem.NOT_A_NUMBER)
            CellType.BOOLEAN, CellType.CHECKBOX -> when (text.lowercase()) {
                "true", "yes", "1", "✓", "☑" -> ok("true")
                "false", "no", "0", "☐" -> ok("false")
                else -> no(Problem.BAD_BOOLEAN)
            }
            CellType.DATE -> parseDate(text)?.let { ok(it.toString()) }
                ?: no(Problem.NOT_A_DATE)
            CellType.TIME -> parseTime(text)?.let { ok(it.format(TIME_FMT)) }
                ?: no(Problem.NOT_A_TIME)
            CellType.DATETIME -> parseDateTime(text)
                ?.let { ok(it.format(DATETIME_FMT)) } ?: no(Problem.NOT_A_DATETIME)
            CellType.SELECT, CellType.STATUS -> {
                val choices = choicesFor(column)
                val match = choices.firstOrNull { it.equals(text, ignoreCase = true) }
                when {
                    match != null -> ok(match)
                    choices.isEmpty() -> ok(text)
                    else -> no(Problem.NOT_A_CHOICE)
                }
            }
            CellType.MULTI_SELECT -> {
                val parts = text.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val choices = choicesFor(column)
                val canonical = parts.map { part ->
                    choices.firstOrNull { it.equals(part, ignoreCase = true) } ?: part
                }
                if (choices.isNotEmpty() && canonical.any { it !in choices }) {
                    no(Problem.NOT_A_CHOICE)
                } else {
                    ok(canonical.distinct().joinToString(","))
                }
            }
            CellType.PROGRESS -> {
                val value = SheetMath.parseNumber(text.removeSuffix("%"))
                when {
                    value == null -> no(Problem.NOT_A_NUMBER)
                    value < 0.0 || value > 100.0 -> no(Problem.OUT_OF_RANGE)
                    else -> ok(canonicalNumber(value))
                }
            }
            CellType.RATING -> {
                val value = SheetMath.parseNumber(text.removeSuffix("★").trim())
                when {
                    value == null -> no(Problem.NOT_A_NUMBER)
                    value < 0.0 || value > 5.0 -> no(Problem.OUT_OF_RANGE)
                    else -> ok(canonicalNumber(value))
                }
            }
            CellType.URL -> {
                val withScheme = if ("://" in text) text else "https://$text"
                val host = withScheme.substringAfter("://").substringBefore("/")
                if (host.contains(".") && host.none { it.isWhitespace() }) ok(withScheme)
                else no(Problem.BAD_URL)
            }
            CellType.EMAIL ->
                if (EMAIL_REGEX.matches(text)) ok(text) else no(Problem.BAD_EMAIL)
            CellType.PHONE -> {
                val digits = text.count { it.isDigit() }
                if (digits in 5..15 && text.all { it.isDigit() || it in "+-() " }) ok(text)
                else no(Problem.BAD_PHONE)
            }
            CellType.PERSON, CellType.RELATION -> ok(text, label.ifBlank { text })
            CellType.FORMULA, CellType.CREATED_TIME, CellType.LAST_MODIFIED ->
                no(Problem.READ_ONLY)
        }
    }

    /** True when [cell] is a valid value for [column] (empty always is). */
    fun isValid(column: SheetColumn, cell: TypedCell): Boolean =
        cell.unknown || cell.empty || parse(
            column, cell.value, cell.label,
            cell.refMode, cell.targetKind, cell.snapshotAt, cell.imageUri
        ) is Parsed.Ok

    /** What the grid shows. Derived from the canonical value, never stored. */
    fun display(cell: TypedCell): String {
        if (cell.unknown) return cell.label.ifBlank { cell.value }
        return when (cell.type) {
            CellType.BOOLEAN -> when (cell.value) {
                "true" -> "Yes"; "false" -> "No"; else -> ""
            }
            CellType.CHECKBOX -> when (cell.value) {
                "true" -> "☑"; "false" -> "☐"; else -> "☐"
            }
            CellType.MULTI_SELECT ->
                cell.value.split(",").filter { it.isNotBlank() }.joinToString(", ")
            CellType.PROGRESS ->
                if (cell.value.isBlank()) "" else SheetMath.formatPercent(
                    SheetMath.parseNumber(cell.value)
                )
            CellType.RATING -> {
                val value = SheetMath.parseNumber(cell.value) ?: return ""
                val full = value.toInt().coerceIn(0, 5)
                "★".repeat(full) + "☆".repeat(5 - full)
            }
            CellType.DATETIME -> cell.value.replace('T', ' ')
            // A file cell shows its name, never the stored-copy path.
            CellType.FILE -> cell.label.ifBlank {
                cell.value.substringAfterLast('/')
            }
            CellType.PERSON, CellType.RELATION -> cell.label.ifBlank { cell.value }
            else -> cell.value
        }
    }

    /**
     * What a person/relation cell shows (Phase 7): a live reference displays
     * the source's current label (renames follow), a snapshot displays its
     * copied label badged as a snapshot, and a live reference whose source
     * is missing displays its last-known label badged unresolved. The badges
     * are passed in so the core stays free of UI strings.
     */
    fun displayReference(
        cell: TypedCell,
        currentLabel: String?,
        snapshotBadge: String,
        unresolvedBadge: String
    ): String {
        val reference = cell.referenceValue() ?: return display(cell)
        val resolved = reference.resolve(currentLabel)
        return when {
            resolved.unresolved -> resolved.label + " (" + unresolvedBadge + ")"
            resolved.mode == ReferenceMode.SNAPSHOT ->
                resolved.label + " (" + snapshotBadge + ")"
            else -> resolved.label
        }
    }

    /** Numeric reading of a cell, for formulas, footers and conditional rules. */
    fun numeric(cell: TypedCell): Double? = when {
        cell.type == CellType.FILE || cell.type == CellType.IMAGE -> null
        cell.unknown -> SheetMath.parseNumber(cell.value)
        cell.type == CellType.BOOLEAN || cell.type == CellType.CHECKBOX ->
            when (cell.value) { "true" -> 1.0; "false" -> 0.0; else -> null }
        else -> SheetMath.parseNumber(cell.value)
    }

    /**
     * Sort key: numbers/dates/times sort by value, everything else by display
     * text. Empty cells sort last in both directions (handled by the caller
     * through [isEmptyForSort]).
     */
    fun sortKey(cell: TypedCell): Comparable<*> = when (cell.type) {
        CellType.NUMBER, CellType.PROGRESS, CellType.RATING,
        CellType.BOOLEAN, CellType.CHECKBOX -> numeric(cell) ?: Double.NaN
        CellType.DATE, CellType.TIME, CellType.DATETIME,
        CellType.CREATED_TIME, CellType.LAST_MODIFIED -> cell.value
        else -> display(cell).lowercase()
    }

    fun isEmptyForSort(cell: TypedCell): Boolean = cell.empty

    /** Filter predicate: substring over display, plus exact choice matching. */
    fun matchesFilter(cell: TypedCell, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return display(cell).contains(needle, ignoreCase = true) ||
            cell.value.contains(needle, ignoreCase = true)
    }

    fun canonicalNumber(value: Double): String =
        if (!value.isFinite()) ""
        else if (value == value.toLong().toDouble() && kotlin.math.abs(value) < 1e15) {
            value.toLong().toString()
        } else {
            value.toString()
        }

    private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val DATE_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val DATETIME_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")

    fun parseDate(text: String): LocalDate? {
        val cleaned = text.trim().replace('/', '-')
        return runCatching { LocalDate.parse(cleaned, DATE_FMT) }.getOrNull()
            ?: runCatching {
                val parts = cleaned.split("-")
                if (parts.size != 3) return null
                // d-M-uuuu as a person may type it.
                LocalDate.of(parts[2].toInt(), parts[1].toInt(), parts[0].toInt())
            }.getOrNull()
    }

    fun parseTime(text: String): LocalTime? {
        val cleaned = text.trim()
        val parts = cleaned.split(":")
        if (parts.size !in 2..3) return null
        return runCatching {
            LocalTime.of(parts[0].toInt(), parts[1].toInt(), parts.getOrNull(2)?.toInt() ?: 0)
        }.getOrNull()
    }

    fun parseDateTime(text: String): LocalDateTime? {
        val cleaned = text.trim().replace(' ', 'T')
        return runCatching { LocalDateTime.parse(cleaned, DATETIME_FMT) }.getOrNull()
            ?: runCatching {
                val date = parseDate(cleaned.substringBefore('T')) ?: return null
                val time = parseTime(cleaned.substringAfter('T', "")) ?: return null
                LocalDateTime.of(date, time)
            }.getOrNull()
    }

    /** Epoch millis as a created/modified display value. */
    fun timestampDisplay(millis: Long): String =
        if (millis <= 0L) "" else java.time.Instant.ofEpochMilli(millis)
            .atZone(java.time.ZoneId.systemDefault()).format(
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            )
}
