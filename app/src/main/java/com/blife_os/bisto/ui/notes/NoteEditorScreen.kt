package com.blife_os.bisto.ui.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef

/** A note, written in the shared document editor. Pin and Markdown are the note-only actions. */
@Composable
fun NoteEditorScreen(
    noteId: Long,
    onBack: () -> Unit,
    onOpenRelated: ((EntityRef) -> Unit)? = null,
    viewModel: NotesTabViewModel = viewModel()
) {
    val note by viewModel.editing.collectAsStateWithLifecycle()
    LaunchedEffect(noteId) { viewModel.load(noteId) }
    DocumentEditorScreen(
        documentId = noteId,
        viewModel = viewModel,
        loaded = note != null,
        title = note?.title.orEmpty(),
        placeholderRes = R.string.notes_untitled,
        tags = note?.tags.orEmpty(),
        documentInk = note?.ink.orEmpty(),
        documentFontSp = note?.fontSp ?: 0f,
        pinned = note?.pinned,
        showMarkdown = true,
        deleteBodyRes = R.string.notes_delete_body,
        onTitleChange = { viewModel.setTitle(it) },
        onTagsChange = { viewModel.setTags(it) },
        onInkFontChange = { ink, size -> viewModel.setInkFont(ink, size) },
        onPinToggle = { note?.let { viewModel.setPinned(!it.pinned) } },
        onDelete = { viewModel.delete(onDone = onBack) },
        onBack = onBack,
        coverUri = note?.coverUri,
        icon = note?.icon.orEmpty(),
        documentGroupId = note?.groupId ?: 0L,
        onCoverIconChange = { cover, icon -> viewModel.setCoverIcon(noteId, cover, icon) },
        relatedRef = note?.let { EntityRef(EntityKind.NOTE, it.stableId) },
        onOpenRelated = onOpenRelated
    )
}
