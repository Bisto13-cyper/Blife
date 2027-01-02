package com.blife_os.bisto.core

/**
 * A shape a new sheet can start from: the columns and what each one does, the colour bands, and
 * whether a mark is held to its maximum.
 *
 * The app ships with three shapes and always offers them. Anything he saves himself is a row in
 * the database and sits beside them, marked as his, so he can remove it again without touching
 * the three the app is built on.
 */
data class SheetModel(
    val key: String,
    val name: String,
    val type: SheetType,
    val columns: List<SheetColumn>,
    val bands: List<ColorBand>,
    val restrictScores: Boolean = false,
    /** True for the three the app ships with; those cannot be deleted. */
    val builtIn: Boolean = false,
    /** The database row, when this model is one he saved. */
    val id: Long = 0L,
    /** What the model is for, in his words. */
    val description: String = "",
    /** The special rows the model carries. */
    val specialRows: List<SpecialRow> = emptyList(),
    /** The four colours a table built from this model starts with. */
    val theme: SheetTheme = SheetTheme(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** Conditional rules carried into sheets made from this model. */
    val rules: List<ConditionalRule> = emptyList(),
    /** Stable UUID identity (Phase 7); blank for built-ins and unsaved candidates. */
    val stableId: String = ""
)

object SheetModels {

    /**
     * How many columns a shape can carry.
     *
     * Wide enough that a real timetable or a marks sheet fits, and still a limit: the grid scrolls
     * sideways, so a table wider than the screen is usable rather than squeezed.
     */
    const val MAX_COLUMNS = 20

    fun builtIns(
        subject: String,
        exam: String,
        score: String,
        max: String,
        percent: String,
        weight: String = "Weight"
    ): List<SheetModel> = listOf(
        SheetModel(
            key = "simple",
            name = subject.ifBlank { "Simple" },
            type = SheetType.SIMPLE,
            columns = SheetCodec.defaultColumns(SheetType.SIMPLE, subject, exam, score, max, percent),
            bands = SheetMath.defaultBands(),
            builtIn = true
        ),
        SheetModel(
            key = "exames",
            name = exam.ifBlank { "Exames" },
            type = SheetType.EXAMES,
            columns = SheetCodec.defaultColumns(SheetType.EXAMES, subject, exam, score, max, percent),
            bands = SheetMath.defaultBands(),
            builtIn = true
        ),
        SheetModel(
            key = "weighted",
            name = weight.ifBlank { "Weighted" },
            type = SheetType.WEIGHTED,
            columns = SheetCodec.defaultColumns(SheetType.WEIGHTED, subject, exam, score, max, percent, weight),
            bands = SheetMath.defaultBands(),
            builtIn = true
        ),
        SheetModel(
            key = "ber",
            name = percent.ifBlank { "Ber" },
            type = SheetType.BER,
            columns = SheetCodec.defaultColumns(SheetType.BER, subject, exam, score, max, percent),
            bands = SheetMath.defaultBands(),
            builtIn = true
        )
    )

    /**
     * The shapes on offer: the three the app ships with, then his own in the order he saved them.
     * A saved model that no longer decodes to any column is dropped rather than offered as an
     * empty table.
     */
    fun offered(builtIns: List<SheetModel>, saved: List<SheetModel>): List<SheetModel> =
        builtIns + saved.filter { it.columns.isNotEmpty() }

    /** A name is worth saving when it is not blank and not already taken by another shape. */
    fun nameProblem(name: String, existing: List<SheetModel>, selfId: Long = 0L): ModelNameProblem? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ModelNameProblem.EMPTY
            trimmed.length > 40 -> ModelNameProblem.TOO_LONG
            existing.any { !(selfId != 0L && it.id == selfId) && it.name.equals(trimmed, ignoreCase = true) } ->
                ModelNameProblem.DUPLICATE
            else -> null
        }
    }

    /**
     * True when two shapes are the same configuration in full: type, every column field,
     * bands (custom hex included), restrict, description, special rows and theme. The
     * name and ids are not part of the shape. Comparing less than this refused models
     * that genuinely differed in rules, bands or theme.
     */
    fun sameShape(a: SheetModel, b: SheetModel): Boolean =
        a.type == b.type &&
            a.restrictScores == b.restrictScores &&
            a.columns.map { it.copy(id = "") } == b.columns.map { it.copy(id = "") } &&
            a.rules == b.rules &&
            a.bands == b.bands &&
            a.description.trim() == b.description.trim() &&
            a.specialRows == b.specialRows &&
            a.theme == b.theme

    /**
     * The one validation every save path uses — model editor, save-as, import, duplicate.
     * [existing] must include the built-ins, so a saved model cannot shadow a built-in
     * name. Returns the refusal, or null when the model may be saved.
     */
    fun validate(model: SheetModel, existing: List<SheetModel>): Refusal? {
        when (nameProblem(model.name, existing, selfId = model.id)) {
            ModelNameProblem.EMPTY -> return Refusal.EMPTY
            ModelNameProblem.TOO_LONG -> return Refusal.TOO_LONG
            ModelNameProblem.DUPLICATE -> return Refusal.DUPLICATE
            null -> Unit
        }
        if (model.columns.isEmpty()) return Refusal.NO_COLUMNS
        if (model.columns.size > MAX_COLUMNS) return Refusal.TOO_MANY_COLUMNS
        return null
    }

    /** "Marks" becomes "Marks copy", then "Marks copy 2" — always within the name limit. */
    fun duplicateName(name: String, existing: List<SheetModel>): String {
        val taken = existing.map { it.name.lowercase() }.toSet()
        fun fit(base: String): String = base.take(40).trim()
        var candidate = fit(name.trim() + " copy")
        var index = 2
        while (candidate.lowercase() in taken) {
            candidate = fit(name.trim() + " copy " + index)
            index++
        }
        return candidate
    }

    /** Why a shape was or was not saved, so the screen can say it in words instead of guessing. */
    sealed interface SaveResult {
        data class Saved(val name: String) : SaveResult
        data class Refused(val reason: Refusal) : SaveResult
        /** The name belongs to a saved model; overwriting it needs explicit confirmation. */
        data class NeedsOverwrite(val name: String, val existingId: Long) : SaveResult
    }

    enum class Refusal { EMPTY, TOO_LONG, DUPLICATE, EMPTY_SHEET, SAME_SHAPE, NO_COLUMNS, TOO_MANY_COLUMNS }
}

enum class ModelNameProblem { EMPTY, TOO_LONG, DUPLICATE }
