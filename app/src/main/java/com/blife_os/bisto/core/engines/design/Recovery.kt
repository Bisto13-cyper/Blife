package com.blife_os.bisto.core.engines.design

/**
 * Error with Recovery (G12, blue): every failure that touches user
 * data says three things — what was saved, what was lost (or "nothing
 * was changed"), and what the user can do next (fix / undo / export).
 * Pure model; ui/components/RecoveryErrorDialog renders it, and the
 * import/restore paths build it from their real results so the words
 * can never claim more than what actually happened.
 */
enum class RecoveryAction { FIX, UNDO, EXPORT, DISMISS }

data class RecoveryError(
    val title: String,
    /** What is safely stored after the failure. */
    val saved: String,
    /** What did not survive / was not applied. Empty = nothing lost. */
    val lost: String = "",
    /** Technical detail, shown small; never the whole message. */
    val detail: String = "",
    val actions: List<RecoveryAction> = listOf(RecoveryAction.DISMISS)
) {
    init {
        require(title.isNotBlank()) { "recovery error needs a title" }
        require(saved.isNotBlank()) { "recovery error must say what was saved" }
        require(actions.isNotEmpty()) { "recovery error needs an action" }
    }
}

/**
 * Builders for the backup import/restore/export paths. The caller
 * passes already-localized strings for the fixed sentences plus the
 * real numbers; this object only decides which facts belong where,
 * so a skipped table can never be reported as saved.
 */
object RecoveryReports {

    /**
     * Import/restore failed before or during applying. The restore is
     * transactional for tables, so the honest saved/lost split is:
     * saved = the data that was already in the app, lost = nothing
     * from the file was applied. Export is offered so the user can
     * snapshot the current state before retrying (fix).
     */
    fun importFailed(
        title: String,
        savedSentence: String,
        lostSentence: String,
        detail: String
    ): RecoveryError = RecoveryError(
        title = title,
        saved = savedSentence,
        lost = lostSentence,
        detail = detail,
        actions = listOf(
            RecoveryAction.FIX, RecoveryAction.EXPORT, RecoveryAction.DISMISS
        )
    )

    /**
     * Import finished but with skipped tables or warnings: what landed
     * is saved, what was skipped is named as lost-from-this-file (the
     * file itself is untouched, so re-import after an update can
     * still recover it — that is the fix action).
     */
    fun importPartial(
        title: String,
        savedSentence: String,
        skippedTables: List<String>,
        warnings: List<String>,
        lostPrefix: String
    ): RecoveryError {
        val lostLines = skippedTables.map { "$lostPrefix $it" } + warnings
        return RecoveryError(
            title = title,
            saved = savedSentence,
            lost = lostLines.joinToString("\n"),
            actions = listOf(RecoveryAction.EXPORT, RecoveryAction.DISMISS)
        )
    }

    /** Export failed: nothing was written, nothing in the app changed. */
    fun exportFailed(
        title: String,
        savedSentence: String,
        lostSentence: String,
        detail: String
    ): RecoveryError = RecoveryError(
        title = title,
        saved = savedSentence,
        lost = lostSentence,
        detail = detail,
        actions = listOf(RecoveryAction.FIX, RecoveryAction.DISMISS)
    )

    /**
     * A destructive step is about to run (wipe/replace): the recovery
     * offer is made *before*, with export first. Undo is only offered
     * when the caller really kept a snapshot.
     */
    fun beforeDestructive(
        title: String,
        savedSentence: String,
        lostSentence: String,
        undoAvailable: Boolean
    ): RecoveryError = RecoveryError(
        title = title,
        saved = savedSentence,
        lost = lostSentence,
        actions = buildList {
            add(RecoveryAction.EXPORT)
            if (undoAvailable) add(RecoveryAction.UNDO)
            add(RecoveryAction.DISMISS)
        }
    )
}
