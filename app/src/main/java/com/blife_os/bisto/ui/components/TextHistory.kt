package com.blife_os.bisto.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.blife_os.bisto.core.UndoStack

/**
 * Undo and redo for any text field, wrapped around [UndoStack] so a screen only has to say what
 * the field held before each change. The flags are Compose state, so the two buttons light up and
 * grey out on their own.
 *
 * A step also carries the page's block data (table colours/widths/merges, image
 * size/alignment/crop, block alignment) keyed by stable block id, so data-only style
 * changes undo and redo in order with text changes. Callers that record without block
 * data mark it unrecorded: undoing into such a step leaves block data untouched.
 */
@Stable
class TextHistory {

    private val stack = UndoStack()

    var canUndo by mutableStateOf(false)
        private set

    var canRedo by mutableStateOf(false)
        private set

    /** Called when a page opens: whatever was there before is not something to undo into. */
    fun start(text: String) {
        stack.reset(text)
        sync()
    }

    /** One history state: the page text/selection and its block data. */
    data class Step(
        val value: TextFieldValue,
        val blockData: Map<String, String> = emptyMap()
    )

    fun record(
        value: TextFieldValue,
        blockData: Map<String, String> = emptyMap(),
        force: Boolean = false
    ) {
        stack.record(snapshot(value, blockData), force = force)
        sync()
    }

    fun undo(
        current: TextFieldValue,
        currentBlockData: Map<String, String> = emptyMap()
    ): Step? = stack.undo(snapshot(current, currentBlockData))
        ?.toStep()?.also { sync() }

    fun redo(
        current: TextFieldValue,
        currentBlockData: Map<String, String> = emptyMap()
    ): Step? = stack.redo(snapshot(current, currentBlockData))
        ?.toStep()?.also { sync() }

    /** Texts undo/redo could bring back; see [UndoStack.snapshotTexts]. */
    fun snapshotTexts(): List<String> = stack.snapshotTexts()

    private fun snapshot(
        value: TextFieldValue,
        blockData: Map<String, String>
    ) = UndoStack.Snapshot(
        value.text,
        value.selection.min.coerceIn(0, value.text.length),
        value.selection.max.coerceIn(0, value.text.length),
        blockData
    )

    private fun UndoStack.Snapshot.toStep(): Step = Step(
        TextFieldValue(
            text,
            TextRange(
                start.coerceIn(0, text.length),
                end.coerceIn(0, text.length)
            )
        ),
        blockData
    )

    private fun sync() {
        canUndo = stack.canUndo
        canRedo = stack.canRedo
    }
}

@Composable
fun rememberTextHistory(): TextHistory = remember { TextHistory() }
