package com.blife_os.bisto.ui.ideas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ListFormat
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.ui.components.InkPaletteRow
import com.blife_os.bisto.ui.components.NoteTopBar
import com.blife_os.bisto.ui.components.PageStyleDialog
import com.blife_os.bisto.ui.components.rememberTextHistory
import com.blife_os.bisto.ui.notes.InkVisualTransformation

/**
 * An idea is written on the same page a note is: full screen, it scrolls under the finger, the
 * numbers and the bullets take care of themselves, and words can be coloured. The only difference
 * is where it is filed.
 */
@Composable
fun IdeaEditorScreen(
    ideaId: Long,
    onBack: () -> Unit,
    viewModel: IdeasTabViewModel = viewModel()
) {
    val idea by viewModel.editing.collectAsStateWithLifecycle()
    val pageStyle by viewModel.pageStyle.collectAsStateWithLifecycle()
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    val history = rememberTextHistory()
    val scroll = rememberScrollState()
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL
    val current = idea

    LaunchedEffect(ideaId) { viewModel.load(ideaId) }
    LaunchedEffect(current?.id) {
        val opened = current ?: return@LaunchedEffect
        if (loaded) return@LaunchedEffect
        body = TextFieldValue(opened.notes, TextRange(opened.notes.length))
        history.start(opened.notes)
        loaded = true
    }

    val inkKey = current?.ink?.takeIf { it.isNotEmpty() } ?: pageStyle.ink
    val textColor = Color(TextInk.fromKey(inkKey).resolve(ground))
    val fontSp = current?.fontSp?.takeIf { it > 0f } ?: pageStyle.fontSp
    val palette = pageStyle.palette.mapNotNull { key -> NoteInk.entries.firstOrNull { it.key == key } }
    val hasSelection = body.selection.min != body.selection.max

    fun write(next: TextFieldValue) {
        body = next
        if (next.text != current?.notes) viewModel.edit { it.copy(notes = next.text) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteTopBar(
                title = current?.title.orEmpty(),
                placeholder = stringResource(R.string.ideas_untitled),
                onTitleChange = { text -> viewModel.edit { it.copy(title = text) } },
                onBack = onBack
            ) {
                TextButton(onClick = { styling = true }) {
                    Text("Aa", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = { confirmingDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.common_delete))
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 18.dp)
        ) {
            if (current == null) {
                Box(Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)) {
                    BasicTextField(
                        value = body,
                        onValueChange = { value ->
                            history.record(body)
                            val edit = ListFormat.autoFormat(body.text, value.text, value.selection.start)
                            write(
                                if (edit != null) TextFieldValue(edit.text, TextRange(edit.selectionStart))
                                else value
                            )
                        },
                        textStyle = TextStyle(
                            color = textColor,
                            fontSize = fontSp.sp,
                            lineHeight = (fontSp * 1.5f).sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = InkVisualTransformation(ground),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Default
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { history.undo(body)?.let { back -> write(back) } },
                        enabled = history.canUndo
                    ) {
                        Text("\u21b6", fontSize = 22.sp)
                    }
                    IconButton(
                        onClick = { history.redo(body)?.let { forward -> write(forward) } },
                        enabled = history.canRedo
                    ) {
                        Text("\u21b7", fontSize = 22.sp)
                    }
                    AnimatedVisibility(visible = hasSelection) {
                        InkPaletteRow(
                            inks = palette,
                            ground = ground,
                            onPick = { ink ->
                                val edit = NoteInkMarkup.paint(
                                    body.text,
                                    body.selection.min,
                                    body.selection.max,
                                    ink
                                )
                                if (edit != null) {
                                    history.record(body, force = true)
                                    write(
                                        TextFieldValue(
                                            edit.text,
                                            TextRange(edit.selectionStart, edit.selectionEnd)
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (styling) {
        PageStyleDialog(
            title = stringResource(R.string.note_style_title),
            ink = inkKey,
            fontSp = fontSp,
            ground = ground,
            onInk = { key -> viewModel.edit { it.copy(ink = key) } },
            onFont = { size -> viewModel.edit { it.copy(fontSp = size) } },
            onDismiss = { styling = false },
            onFollowDefault = {
                viewModel.edit { it.copy(ink = "", fontSp = 0f) }
                styling = false
            }
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.common_delete)) },
            text = { Text(stringResource(R.string.ideas_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    viewModel.delete(onDone = onBack)
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
