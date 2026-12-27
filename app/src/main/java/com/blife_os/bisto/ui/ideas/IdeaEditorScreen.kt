package com.blife_os.bisto.ui.ideas

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.ui.notes.DocumentEditorScreen

/**
 * An idea is written on the same page a note is — the exact same editor engine. The only
 * difference is where it is filed and its workflow metadata (status, priority, reminder,
 * related items), which lives in the details sheet beside the shared editor.
 * Markdown import/export is shared too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaEditorScreen(
    ideaId: Long,
    onBack: () -> Unit,
    onOpenRelated: ((EntityRef) -> Unit)? = null,
    viewModel: IdeasTabViewModel = viewModel()
) {
    val idea by viewModel.editing.collectAsStateWithLifecycle()
    var details by remember { mutableStateOf(false) }
    LaunchedEffect(ideaId) { viewModel.load(ideaId) }
    DocumentEditorScreen(
        documentId = ideaId,
        viewModel = viewModel,
        loaded = idea != null,
        title = idea?.title.orEmpty(),
        placeholderRes = R.string.ideas_untitled,
        tags = idea?.tags.orEmpty(),
        documentInk = idea?.ink.orEmpty(),
        documentFontSp = idea?.fontSp ?: 0f,
        pinned = null,
        showMarkdown = true,
        deleteBodyRes = R.string.ideas_delete_body,
        onTitleChange = { viewModel.setTitle(it) },
        onTagsChange = { viewModel.setTags(it) },
        onInkFontChange = { ink, size -> viewModel.setInkFont(ink, size) },
        onPinToggle = null,
        onDelete = { viewModel.delete(onDone = onBack) },
        onBack = onBack,
        coverUri = idea?.coverUri,
        icon = idea?.icon.orEmpty(),
        documentGroupId = idea?.groupId ?: 0L,
        onCoverIconChange = { cover, icon -> viewModel.setCoverIcon(ideaId, cover, icon) },
        relatedRef = idea?.let { EntityRef(EntityKind.IDEA, it.stableId) },
        onOpenRelated = onOpenRelated,
        extraTopActions = {
            TextButton(onClick = { details = true }) {
                Text(stringResource(R.string.idea_details))
            }
        }
    )

    val current = idea
    if (details && current != null) {
        ModalBottomSheet(
            onDismissRequest = { details = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            IdeaDetailsSheet(
                idea = current,
                relatedSource = viewModel.relatedSource,
                onStatus = { viewModel.setStatus(ideaId, it) },
                onPriority = { viewModel.setPriority(ideaId, it) },
                onReminder = { viewModel.setReminder(ideaId, it) },
                onPromote = { viewModel.promote(ideaId) { details = false } },
                onConvert = { mode ->
                    details = false
                    viewModel.convertToNote(ideaId, mode) { noteId ->
                        if (noteId != null && mode == IdeaWorkflows.ConvertMode.MOVE) onBack()
                    }
                },
                onDismiss = { details = false },
                onOpenRelated = onOpenRelated?.let { open ->
                    { ref -> details = false; open(ref) }
                }
            )
        }
    }
}
