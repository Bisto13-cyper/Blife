package com.blife_os.bisto.ui.ideas

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.blife_os.bisto.core.IdeaInterfaces

/**
 * One idea, three faces (Round 15, item 14): a one-line idea opens as a
 * compact entry, a to-do idea as a task list, and a full idea on the same
 * document page a note uses. The face is decided from the stored kind
 * (plus the legacy checklist-only guess for pre-TODO to-do lists) by
 * [IdeaInterfaces.face]; promoting from Details switches the face in
 * place, same row throughout. Details are edited only here, inside the
 * idea (item 12) — every other surface only views and opens.
 */
@Composable
fun IdeaEditorScreen(
    ideaId: Long,
    onBack: () -> Unit,
    onOpenRelated: ((EntityRef) -> Unit)? = null,
    viewModel: IdeasTabViewModel = viewModel()
) {
    val idea by viewModel.editing.collectAsStateWithLifecycle()
    val allIdeas by viewModel.ideas.collectAsStateWithLifecycle()
    var archiveOpen by remember { mutableStateOf(false) }
    val fullOverrides by viewModel.fullOverrides.collectAsStateWithLifecycle()
    var details by remember { mutableStateOf(false) }
    LaunchedEffect(ideaId) { viewModel.load(ideaId) }

    val current = idea?.takeIf { it.id == ideaId }
    if (current == null) {
        // Row still loading: nothing editable is shown for the wrong idea.
        return
    }

    // The face is chosen when the idea opens and then sticks: editing a
    // full idea down to checklist lines must not flip it into the to-do
    // face mid-write. Only promoting (kind becomes FULL from a compact
    // face) switches it, in place.
    var face by remember(ideaId) { mutableStateOf<IdeaInterfaces.Face?>(null) }
    val computed = IdeaInterfaces.face(
        kind = current.kind,
        body = current.notes,
        fullOverride = current.stableId in fullOverrides
    )
    LaunchedEffect(computed, current.kind) {
        val sticky = face
        face = when {
            sticky == null -> computed
            sticky != IdeaInterfaces.Face.FULL &&
                current.kind == com.blife_os.bisto.core.model.IdeaKind.FULL &&
                computed == IdeaInterfaces.Face.FULL -> IdeaInterfaces.Face.FULL
            else -> sticky
        }
    }
    val shownFace = face ?: return

    when (shownFace) {
        IdeaInterfaces.Face.ONE_LINE -> OneLineIdeaScreen(
            idea = current,
            viewModel = viewModel,
            onBack = onBack,
            onOpenRelated = onOpenRelated
        )
        IdeaInterfaces.Face.TODO -> TodoIdeaScreen(
            idea = current,
            viewModel = viewModel,
            onBack = onBack,
            onOpenRelated = onOpenRelated
        )
        IdeaInterfaces.Face.FULL -> {
            LaunchedEffect(ideaId) { viewModel.openFullDocument(ideaId) }
            com.blife_os.bisto.ui.notes.DocumentEditorScreen(
                documentId = ideaId,
                viewModel = viewModel,
                loaded = true,
                title = current.title,
                placeholderRes = R.string.ideas_untitled,
                tags = current.tags,
                documentInk = current.ink,
                documentFontSp = current.fontSp,
                pinned = null,
                showMarkdown = true,
                deleteBodyRes = R.string.ideas_delete_body,
                onTitleChange = { viewModel.setTitle(it) },
                onTagsChange = { viewModel.setTags(it) },
                onInkFontChange = { ink, size -> viewModel.setInkFont(ink, size) },
                onPinToggle = null,
                onDelete = { viewModel.delete(onDone = onBack) },
                onBack = onBack,
                coverUri = current.coverUri,
                icon = current.icon,
                documentGroupId = current.groupId,
                onCoverIconChange = { cover, icon -> viewModel.setCoverIcon(ideaId, cover, icon) },
                relatedRef = EntityRef(EntityKind.IDEA, current.stableId),
                onOpenRelated = onOpenRelated,
                ideasSettingsContent = {
                    IdeasDoneSettingsContent(
                        archivedCount = allIdeas.count {
                            it.status ==
                                com.blife_os.bisto.core.model.IdeaStatus.DONE
                        },
                        onOpenArchive = { archiveOpen = true }
                    )
                },
                extraTopActions = {
                    TextButton(onClick = { details = true }) {
                        Text(stringResource(R.string.idea_details))
                    }
                }
            )
            if (archiveOpen) {
                DoneArchiveDialog(
                    ideas = allIdeas,
                    onOpen = { id ->
                        archiveOpen = false
                        if (id != ideaId) onBack()
                    },
                    onRestore = { id -> viewModel.restoreFromDone(id) },
                    onDelete = { id ->
                        viewModel.deleteIdea(id) {
                            if (id == ideaId) onBack()
                        }
                    },
                    onClose = { archiveOpen = false }
                )
            }
            if (details) {
                IdeaDetailsHost(
                    idea = current,
                    viewModel = viewModel,
                    onDismiss = { details = false },
                    onBack = onBack,
                    onOpenRelated = onOpenRelated
                )
            }
        }
    }
}
