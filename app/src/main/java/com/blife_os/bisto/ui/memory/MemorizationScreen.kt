package com.blife_os.bisto.ui.memory

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Progress
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.data.entity.MemCardEntity
import com.blife_os.bisto.data.entity.MemGroupEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemorizationViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).sideRepository

    val groups: StateFlow<List<MemGroupEntity>> = repository.observeMemGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cards: StateFlow<List<MemCardEntity>> = repository.observeMemCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addGroup(name: String) {
        viewModelScope.launch { repository.addMemGroup(name) }
    }

    fun deleteGroup(group: MemGroupEntity) {
        viewModelScope.launch { repository.deleteMemGroup(group) }
    }

    fun addCard(groupId: Long, title: String, required: Double, done: Double) {
        viewModelScope.launch { repository.addMemCard(groupId, title, required, done) }
    }

    fun updateCard(card: MemCardEntity) {
        viewModelScope.launch { repository.updateMemCard(card) }
    }

    fun deleteCard(card: MemCardEntity) {
        viewModelScope.launch { repository.deleteMemCard(card) }
    }
}

@Composable
fun MemorizationScreen(
    onBack: () -> Unit,
    onOpenGroup: (Long) -> Unit,
    viewModel: MemorizationViewModel = viewModel()
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    val byGroup = remember(cards) { cards.groupBy { it.groupId } }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.side_memorization),
                subtitle = stringResource(R.string.memory_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.memory_group_add)) }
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
            if (groups.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.memory_empty),
                        body = stringResource(R.string.memory_empty_body)
                    )
                }
            }
            items(items = groups, key = { it.id }) { group ->
                val crew = byGroup[group.id].orEmpty()
                val percent = Progress.groupPercent(
                    crew.map { it.required },
                    crew.map { it.done }
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpenGroup(group.id) }
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Progress.format(percent),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.memory_group_summary, crew.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(8.dp))
                    ProgressBar(percent = percent)
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.memory_group_add)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.memory_group_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.addGroup(name); adding = false }, enabled = name.isNotBlank()) {
                    Text(stringResource(R.string.common_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
fun MemGroupScreen(
    groupId: Long,
    onBack: () -> Unit,
    viewModel: MemorizationViewModel = viewModel()
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val group = groups.firstOrNull { it.id == groupId }
    val mine = remember(cards, groupId) { cards.filter { it.groupId == groupId } }
    var adding by remember { mutableStateOf(false) }
    val percent = Progress.groupPercent(mine.map { it.required }, mine.map { it.done })

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = group?.name ?: stringResource(R.string.side_memorization),
                subtitle = Progress.format(percent),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.memory_card_add)) }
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
            if (mine.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.memory_cards_empty),
                        body = stringResource(R.string.memory_cards_empty_body)
                    )
                }
            }
            items(items = mine, key = { it.id }) { card ->
                MemCardRow(
                    card = card,
                    onChange = { viewModel.updateCard(it) },
                    onDelete = { viewModel.deleteCard(card) }
                )
            }
        }
    }

    if (adding) {
        var title by remember { mutableStateOf("") }
        var required by remember { mutableStateOf("") }
        var done by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.memory_card_add)) },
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
                    Row {
                        OutlinedTextField(
                            value = required,
                            onValueChange = { required = it },
                            label = { Text(stringResource(R.string.memory_required)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        )
                        OutlinedTextField(
                            value = done,
                            onValueChange = { done = it },
                            label = { Text(stringResource(R.string.memory_done)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addCard(
                            groupId,
                            title,
                            SheetMath.parseNumber(required) ?: 0.0,
                            SheetMath.parseNumber(done) ?: 0.0
                        )
                        adding = false
                    },
                    enabled = title.isNotBlank()
                ) { Text(stringResource(R.string.common_add)) }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
private fun MemCardRow(
    card: MemCardEntity,
    onChange: (MemCardEntity) -> Unit,
    onDelete: () -> Unit
) {
    val percent = Progress.percent(card.required, card.done)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = Progress.format(percent),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.common_delete),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.size(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = SheetMath.formatNumber(card.done),
                onValueChange = { text ->
                    val value = SheetMath.parseNumber(text) ?: 0.0
                    onChange(card.copy(done = value))
                },
                label = { Text(stringResource(R.string.memory_done), style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).padding(end = 6.dp)
            )
            Text(text = "/", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = SheetMath.formatNumber(card.required),
                onValueChange = { text ->
                    val value = SheetMath.parseNumber(text) ?: 0.0
                    onChange(card.copy(required = value))
                },
                label = { Text(stringResource(R.string.memory_required), style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).padding(start = 6.dp)
            )
        }
        Spacer(Modifier.size(8.dp))
        ProgressBar(percent = percent)
    }
}

@Composable
fun ProgressBar(percent: Double?) {
    val fraction = ((percent ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat()
    Column {
        androidx.compose.material3.LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}
