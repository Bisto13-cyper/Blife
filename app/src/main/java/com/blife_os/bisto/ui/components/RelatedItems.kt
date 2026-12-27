package com.blife_os.bisto.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.core.RelationCandidate
import com.blife_os.bisto.core.RelatedItemsSource
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.relation.RelationRepository
import kotlinx.coroutines.launch

/**
 * Related Items, one shared section for every module (Phase 7). It reads the
 * shared relations table through [RelatedItemsSource] and observes it, so a
 * link made from the other side — or a rename of the linked thing — shows
 * here without reopening. Linking is optional and symmetric: the picker
 * searches notes, ideas, sheets, people and projects, and tapping a linked
 * row unlinks it. A target that is not in this database yet stays visible as
 * unresolved instead of vanishing.
 */
@Composable
fun RelatedItemsSection(
    ref: EntityRef,
    source: RelatedItemsSource,
    modifier: Modifier = Modifier,
    onOpen: ((EntityRef) -> Unit)? = null
) {
    val items by remember(ref, source) { source.observeRelated(ref) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var picking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.idea_related),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { picking = true }) {
                Text(stringResource(R.string.related_add))
            }
        }
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.idea_related_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            items.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .clickable(enabled = onOpen != null && !item.unresolved) {
                            onOpen?.invoke(item.ref)
                        }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                ) {
                    Avatar(
                        name = item.title,
                        photo = item.imageUri.ifBlank { null },
                        size = 36
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (item.unresolved) {
                                stringResource(R.string.related_unresolved)
                            } else {
                                item.subtitle
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.unresolved) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    TextButton(onClick = {
                        scope.launch { source.unlink(ref, item.ref) }
                    }) {
                        Text(stringResource(R.string.related_remove))
                    }
                }
            }
        }
    }

    if (picking) {
        RelationPickerDialog(
            from = ref,
            source = source,
            onDismiss = { picking = false }
        )
    }
}

/** Convenience for screens that hold only the entity: builds the repository. */
@Composable
fun RelatedItemsSection(
    ref: EntityRef,
    modifier: Modifier = Modifier,
    onOpen: ((EntityRef) -> Unit)? = null
) {
    val context = LocalContext.current
    val source = remember(context) {
        RelationRepository(BlifeDatabase.get(context))
    }
    RelatedItemsSection(ref = ref, source = source, modifier = modifier, onOpen = onOpen)
}

@Composable
private fun kindLabel(kind: EntityKind): String = stringResource(
    when (kind) {
        EntityKind.NOTE -> R.string.related_kind_note
        EntityKind.IDEA -> R.string.related_kind_idea
        EntityKind.SHEET -> R.string.related_kind_sheet
        EntityKind.PERSON -> R.string.related_kind_person
        EntityKind.PROJECT -> R.string.related_kind_project
        else -> R.string.idea_related
    }
)

@Composable
private fun RelationPickerDialog(
    from: EntityRef,
    source: RelatedItemsSource,
    onDismiss: () -> Unit
) {
    var kind by remember { mutableStateOf(EntityKind.PERSON) }
    var query by remember { mutableStateOf("") }
    var candidates by remember { mutableStateOf<List<RelationCandidate>>(emptyList()) }
    var refresh by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(kind, query, refresh) {
        candidates = runCatching { source.candidates(from, kind, query) }
            .getOrDefault(emptyList())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.related_add)) },
        text = {
            Column {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    EntityKind.linkable.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(kindLabel(option)) },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.related_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    if (candidates.isEmpty()) {
                        Text(
                            text = stringResource(R.string.related_none_found),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    candidates.forEach { candidate ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(
                                    value = candidate.alreadyLinked,
                                    role = Role.Checkbox
                                ) {
                                    scope.launch {
                                        if (candidate.alreadyLinked) {
                                            source.unlink(from, candidate.ref)
                                        } else {
                                            source.link(from, candidate.ref)
                                        }
                                        refresh++
                                    }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = candidate.alreadyLinked,
                                onCheckedChange = null
                            )
                            Avatar(
                                name = candidate.title,
                                photo = candidate.imageUri.ifBlank { null },
                                size = 32
                            )
                            Spacer(Modifier.size(8.dp))
                            Column {
                                Text(
                                    candidate.title,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (candidate.subtitle.isNotBlank()) {
                                    Text(
                                        candidate.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_done))
            }
        }
    )
}
