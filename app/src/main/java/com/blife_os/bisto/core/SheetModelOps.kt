package com.blife_os.bisto.core

/**
 * The configuration a sheet and a model share, as one value.
 *
 * A global model and a sheet's local configuration are the same shape; the sheet owns
 * its copy outright (creating from a model copies, never links), and the only way a
 * model later changes a sheet is the explicit update action, which previews [diff]
 * first. [description] is the model's words for itself; on a sheet it lives in the
 * sheet's note, so create/save-as thread it through instead of dropping it.
 */
data class SheetConfig(
    val type: SheetType,
    val columns: List<SheetColumn>,
    val bands: List<ColorBand>,
    val restrictScores: Boolean,
    val specialRows: List<SpecialRow>,
    val theme: SheetTheme,
    val description: String = "",
    val rules: List<ConditionalRule> = emptyList()
) {
    fun toModel(name: String, id: Long = 0L): SheetModel = SheetModel(
        key = if (id == 0L) "candidate" else "saved-$id",
        name = name,
        type = type,
        columns = columns,
        bands = bands,
        restrictScores = restrictScores,
        id = id,
        description = description,
        specialRows = specialRows,
        theme = theme,
        rules = rules
    )

    companion object {
        fun of(model: SheetModel): SheetConfig = SheetConfig(
            type = model.type,
            columns = model.columns,
            bands = model.bands,
            restrictScores = model.restrictScores,
            specialRows = model.specialRows,
            theme = model.theme,
            description = model.description,
            rules = model.rules
        )
    }
}

/** One part of a sheet configuration that an update from its source model would change. */
enum class SheetConfigChange { TYPE, COLUMNS, BANDS, RESTRICT, SPECIAL_ROWS, THEME, RULES }

object SheetModelOps {

    /**
     * What applying [source] to a sheet holding [current] would change, for the preview
     * the owner confirms. Description/note is deliberately not applied by an update:
     * the sheet's note is the owner's writing, not configuration.
     */
    fun diff(current: SheetConfig, source: SheetModel): List<SheetConfigChange> {
        val incoming = SheetConfig.of(source)
        return buildList {
            if (current.type != incoming.type) add(SheetConfigChange.TYPE)
            if (current.columns != incoming.columns) add(SheetConfigChange.COLUMNS)
            if (current.bands != incoming.bands) add(SheetConfigChange.BANDS)
            if (current.restrictScores != incoming.restrictScores) add(SheetConfigChange.RESTRICT)
            if (current.specialRows != incoming.specialRows) add(SheetConfigChange.SPECIAL_ROWS)
            if (current.theme != incoming.theme) add(SheetConfigChange.THEME)
            if (current.rules != incoming.rules) add(SheetConfigChange.RULES)
        }
    }

    /** The configuration after an update: the model's shape, the sheet's own note kept. */
    fun applied(current: SheetConfig, source: SheetModel): SheetConfig =
        SheetConfig.of(source).copy(description = current.description)

    /**
     * Deleting a column: the column, its cell in every row, and every positional
     * reference to it (formula sources, special-row columns) go together, and refs
     * after it shift down. Refuses to delete the last column.
     */
    fun deleteColumn(
        columns: List<SheetColumn>,
        rows: List<List<String>>,
        specialRows: List<SpecialRow>,
        index: Int
    ): Triple<List<SheetColumn>, List<List<String>>, List<SpecialRow>>? {
        if (index !in columns.indices || columns.size <= 1) return null
        fun remap(ref: Int): Int? = when {
            ref == index -> null
            ref > index -> ref - 1
            else -> ref
        }
        val deletedId = columns[index].id
        val nextColumns = columns.filterIndexed { at, _ -> at != index }
            .map { column -> column.copy(formula = column.formula.mapNotNull { remap(it) }) }
        val nextRows = rows.map { cells ->
            SheetGrid.fit(cells, columns.size).filterIndexed { at, _ -> at != index }
        }
        val nextSpecials = specialRows.map { row ->
            row.copy(
                columns = row.columns.mapNotNull { remap(it) }.distinct().sorted(),
                columnIds = row.columnIds.filter { it != deletedId }
            )
        }
        return Triple(nextColumns, nextRows, nextSpecials)
    }

    /** Moving a column remaps positional formula/special refs to follow their column. */
    fun moveColumnRefs(
        columns: List<SheetColumn>,
        specialRows: List<SpecialRow>,
        from: Int,
        to: Int
    ): Pair<List<SheetColumn>, List<SpecialRow>> {
        if (from !in columns.indices || to !in columns.indices || from == to) {
            return columns to specialRows
        }
        // Where the column now at position p ends up after the move.
        fun remap(p: Int): Int = when {
            p == from -> to
            from < to && p in (from + 1)..to -> p - 1
            to < from && p in to until from -> p + 1
            else -> p
        }
        val moved = SheetGrid.moved(columns, from, to)
            .map { column -> column.copy(formula = column.formula.map { remap(it) }) }
        val specials = specialRows.map { row ->
            row.copy(columns = row.columns.map { remap(it) }.distinct().sorted())
        }
        return moved to specials
    }

    /**
     * Undo/redo reconciliation: which row ids must be deleted from the database so it
     * matches [target] exactly. Restoring the target alone resurrects added rows and
     * cannot re-delete; deleting the difference first makes both directions exact.
     */
    fun rowIdsToDelete(currentIds: List<Long>, targetIds: List<Long>): List<Long> {
        val target = targetIds.toSet()
        return currentIds.filter { it !in target }
    }
}
