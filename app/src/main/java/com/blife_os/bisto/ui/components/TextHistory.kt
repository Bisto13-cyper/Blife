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

    fun record(value: TextFieldValue, force: Boolean = false) {
        stack.record(snapshot(value), force = force)
        sync()
    }

    fun undo(current: TextFieldValue): TextFieldValue? = stack.undo(snapshot(current))?.toValue()?.also { sync() }

    fun redo(current: TextFieldValue): TextFieldValue? = stack.redo(snapshot(current))?.toValue()?.also { sync() }

    private fun snapshot(value: TextFieldValue) = UndoStack.Snapshot(
        value.text,
        value.selection.min.coerceIn(0, value.text.length),
        value.selection.max.coerceIn(0, value.text.length)
    )

    private fun UndoStack.Snapshot.toValue(): TextFieldValue =
        TextFieldValue(text, TextRange(start.coerceIn(0, text.length), end.coerceIn(0, text.length)))

    private fun sync() {
        canUndo = stack.canUndo
        canRedo = stack.canRedo
    }
}

@Composable
fun rememberTextHistory(): TextHistory = remember { TextHistory() }
