package com.blife_os.bisto.ui.ranking

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AssistChip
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
import com.blife_os.bisto.core.Ranking
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.data.entity.RankGroupEntity
import com.blife_os.bisto.data.entity.RankRowEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RankingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).sideRepository

    val groups: StateFlow<List<RankGroupEntity>> = repository.observeRankGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rows: StateFlow<List<RankRowEntity>> = repository.observeRankRows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addGroup(name: String) {
        viewModelScope.launch { repository.addRankGroup(name) }
    }

    fun deleteGroup(group: RankGroupEntity) {
        viewModelScope.launch { repository.deleteRankGroup(group) }
    }

    fun addRow(groupId: Long, title: String, score: Double) {
        viewModelScope.launch { repository.addRankRow(groupId, title, score) }
    }

    fun updateRow(row: RankRowEntity) {
        viewModelScope.launch { repository.updateRankRow(row) }
    }

    fun deleteRow(row: RankRowEntity) {
        viewModelScope.launch { repository.deleteRankRow(row) }
    }
}

@Composable
fun RankingScreen(
    onBack: () -> Unit,
    onOpenGroup: (Long) -> Unit,
    viewModel: RankingViewModel = viewModel()
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    val byGroup = remember(rows) { rows.groupBy { it.groupId } }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.side_ranking),
                subtitle = stringResource(R.string.ranking_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.ranking_group_add)) }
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
                        title = stringResource(R.string.ranking_empty),
                        body = stringResource(R.string.ranking_empty_body)
                    )
                }
            }
            items(items = groups, key = { it.id }) { group ->
                val count = byGroup[group.id].orEmpty().size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpenGroup(group.id) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = group.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.ranking_group_summary, count),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(text = "→", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.ranking_group_add)) },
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
fun RankGroupScreen(
    groupId: Long,
    onBack: () -> Unit,
    viewModel: RankingViewModel = viewModel()
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val group = groups.firstOrNull { it.id == groupId }
    val mine = remember(rows, groupId) { rows.filter { it.groupId == groupId } }
    val ranked = remember(mine) { Ranking.rank(mine) { it.score } }
    var adding by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = group?.name ?: stringResource(R.string.side_ranking),
                subtitle = stringResource(R.string.ranking_subtitle),
                onBack = onBack
            )
            // The path back up, the way a file browser shows it: the list he came from is a tap.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.side_ranking),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { onBack() }
                        .padding(4.dp)
                )
                Text(
                    text = "/",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = group?.name ?: stringResource(R.string.ranking_group),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(4.dp)
                )
            }
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.ranking_row_add)) }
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
            if (ranked.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.ranking_rows_empty),
                        body = stringResource(R.string.ranking_rows_empty_body)
                    )
                }
            }
            items(items = ranked, key = { it.item.id }) { entry ->
                RankRowCard(
                    place = entry.place,
                    row = entry.item,
                    onChange = { viewModel.updateRow(it) },
                    onDelete = { viewModel.deleteRow(entry.item) }
                )
            }
        }
    }

    if (adding) {
        var title by remember { mutableStateOf("") }
        var score by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.ranking_row_add)) },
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
                        value = score,
                        onValueChange = { score = it },
                        label = { Text(stringResource(R.string.ranking_score)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addRow(groupId, title, SheetMath.parseNumber(score) ?: 0.0)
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
private fun RankRowCard(
    place: Int,
    row: RankRowEntity,
    onChange: (RankRowEntity) -> Unit,
    onDelete: () -> Unit
) {
    var showPros by remember { mutableStateOf(false) }
    var showCons by remember { mutableStateOf(false) }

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
                text = "#$place",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(width = 40.dp, height = 20.dp)
            )
            Text(
                text = row.title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = SheetMath.formatNumber(row.score),
                onValueChange = { text -> onChange(row.copy(score = SheetMath.parseNumber(text) ?: 0.0)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.size(width = 84.dp, height = 52.dp)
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            AssistChip(
                onClick = { showPros = !showPros },
                label = { Text(stringResource(R.string.ranking_pros)) }
            )
            Spacer(Modifier.size(8.dp))
            AssistChip(
                onClick = { showCons = !showCons },
                label = { Text(stringResource(R.string.ranking_cons)) }
            )
        }
        if (showPros) {
            OutlinedTextField(
                value = row.pros,
                onValueChange = { onChange(row.copy(pros = it)) },
                label = { Text(stringResource(R.string.ranking_pros)) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
        if (showCons) {
            OutlinedTextField(
                value = row.cons,
                onValueChange = { onChange(row.copy(cons = it)) },
                label = { Text(stringResource(R.string.ranking_cons)) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}
