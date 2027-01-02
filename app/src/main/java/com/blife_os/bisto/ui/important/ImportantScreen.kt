package com.blife_os.bisto.ui.important

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Recognize
import com.blife_os.bisto.core.SegmentKind
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.data.entity.ImportantCardEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ImportantViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).sideRepository

    val cards: StateFlow<List<ImportantCardEntity>> = repository.observeImportant()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(title: String, body: String, weight: Double) {
        viewModelScope.launch { repository.addImportant(title, body, weight) }
    }

    fun update(card: ImportantCardEntity) {
        viewModelScope.launch { repository.updateImportant(card) }
    }

    fun delete(card: ImportantCardEntity) {
        viewModelScope.launch { repository.deleteImportant(card) }
    }
}

@Composable
fun ImportantScreen(
    onBack: () -> Unit,
    viewModel: ImportantViewModel = viewModel()
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ImportantCardEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(0L) }
    val clipboard = LocalClipboardManager.current

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.side_important),
                subtitle = stringResource(R.string.important_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.important_add)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            if (cards.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.important_empty),
                        body = stringResource(R.string.important_empty_body)
                    )
                }
            }
            items(items = cards, key = { it.id }) { card ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${Math.round(card.weight)}%",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { viewModel.delete(card) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.common_delete),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (card.body.isNotBlank()) {
                        Spacer(Modifier.size(6.dp))
                        RecognisedText(text = card.body)
                    }
                    Spacer(Modifier.size(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // The whole card goes to the clipboard, name and content together.
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(card.title + if (card.body.isBlank()) "" else "\n" + card.body))
                            copied = card.id
                        }) {
                            Text(text = "\u29C9", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = stringResource(
                                    if (copied == card.id) R.string.important_copied else R.string.important_copy
                                ),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        val card = editing
        var title by remember(card?.id) { mutableStateOf(card?.title.orEmpty()) }
        var body by remember(card?.id) { mutableStateOf(card?.body.orEmpty()) }
        var weight by remember(card?.id) { mutableStateOf(card?.weight ?: 50.0) }

        AlertDialog(
            onDismissRequest = { creating = false; editing = null },
            title = { Text(if (card == null) stringResource(R.string.important_add) else card.title) },
            text = {
                Column {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.memory_card_title)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(stringResource(R.string.important_body)) },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (card == null) {
                        Spacer(Modifier.size(8.dp))
                        OutlinedTextField(
                            value = weight.toInt().toString(),
                            onValueChange = { text -> weight = (SheetMath.parseNumber(text) ?: 0.0).coerceIn(0.0, 100.0) },
                            label = { Text(stringResource(R.string.important_weight)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(R.string.important_weight_once),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.important_weight) + ": " + Math.round(weight),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (card == null) viewModel.add(title, body, weight)
                        else viewModel.update(card.copy(title = title, body = body))
                        creating = false
                        editing = null
                    },
                    enabled = title.isNotBlank()
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { creating = false; editing = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 * The card's content, with the links and the numbers it mentions openable in one tap: a link opens
 * in the browser, a number dials, an email writes. Everything else stays plain words.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun RecognisedText(text: String) {
    val context = LocalContext.current
    val segments = remember(text) { Recognize.segments(text) }
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        segments.forEach { segment ->
            if (segment.kind == SegmentKind.TEXT) {
                Text(
                    text = segment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = segment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                    modifier = Modifier.clickable {
                        val intent = when (segment.kind) {
                            SegmentKind.NUMBER -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + segment.target))
                            SegmentKind.EMAIL -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + segment.target))
                            else -> Intent(Intent.ACTION_VIEW, Uri.parse(segment.target))
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }
    }
}
