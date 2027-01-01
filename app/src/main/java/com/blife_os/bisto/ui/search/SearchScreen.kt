package com.blife_os.bisto.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.commands.CommandDef
import com.blife_os.bisto.core.engines.search.filterSearchHits
import com.blife_os.bisto.core.engines.search.groupSearchHits
import com.blife_os.bisto.data.repository.SearchHit
import com.blife_os.bisto.data.repository.SearchKind
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.shell.BlifeSectionRegistry
import com.blife_os.bisto.ui.shell.sectionIcon
import com.blife_os.bisto.ui.shell.sectionLabelRes
import java.util.Locale

/**
 * Global search + `/` commands (G3). Normal text searches every
 * section's objects, grouped and filterable by kind, and opens the
 * original. Typing `/` switches to the registered command list;
 * commands run only on tap, never while typing.
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenHit: (SearchHit) -> Unit = { hit ->
        if (hit.kind == SearchKind.TASK) onOpenTask(hit.id)
    },
    onRunCommand: (CommandDef, String) -> Unit = { _, _ -> },
    onOpenSection: (String) -> Unit = {},
    initialQuery: String = "",
    onInitialQueryConsumed: () -> Unit = {},
    viewModel: SearchViewModel = viewModel()
) {
    // Query typed in the shell top bar's expanding search field.
    // Consumed once and cleared by the caller, or every later
    // plain entry to Search re-seeded the old query (0.70.1).
    androidx.compose.runtime.LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            viewModel.onQueryChange(initialQuery)
            onInitialQueryConsumed()
        }
    }
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    var selectedKinds by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    val arabic = Locale.getDefault().language == "ar"
    val commandMode = query.trimStart().startsWith("/")

    Scaffold(
        topBar = { BlifeTopBar(title = stringResource(R.string.nav_search), onBack = onBack) },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.nav_search_entry)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true
            )
            Spacer(Modifier.size(8.dp))
            if (commandMode) {
                val commands = BlifeCommandRegistry.filter(query.trim())
                if (commands.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.search_empty_title),
                        body = stringResource(R.string.search_commands_hint)
                    )
                } else {
                    Text(
                        stringResource(R.string.search_commands),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(commands, key = { it.id }) { command ->
                            CommandRow(command, arabic) {
                                val parsed = BlifeCommandRegistry.parse(query.trim())
                                onRunCommand(
                                    command,
                                    if (parsed?.command?.id == command.id) {
                                        parsed.argument
                                    } else ""
                                )
                            }
                        }
                    }
                }
            } else {
                val sectionHits = remember(query) {
                    if (query.trim().length < 2) emptyList()
                    else BlifeSectionRegistry.all().filter { def ->
                        def.titleEn.contains(query.trim(), ignoreCase = true) ||
                            def.titleAr.contains(query.trim())
                    }
                }
                val kinds = results.map { it.kind }.distinct()
                if (kinds.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = selectedKinds.isEmpty(),
                            onClick = { selectedKinds = emptySet() },
                            label = { Text(stringResource(R.string.search_all)) },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        kinds.forEach { kind ->
                            FilterChip(
                                selected = kind.name in selectedKinds,
                                onClick = {
                                    selectedKinds = if (kind.name in selectedKinds) {
                                        selectedKinds - kind.name
                                    } else selectedKinds + kind.name
                                },
                                label = { Text(kindLabel(kind)) },
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                }
                when {
                    query.trim().length < 2 -> EmptyState(
                        title = stringResource(R.string.search_prompt_title),
                        body = stringResource(R.string.search_prompt_body)
                    )
                    results.isEmpty() && sectionHits.isEmpty() -> EmptyState(
                        title = stringResource(R.string.search_empty_title),
                        body = stringResource(R.string.search_empty_body)
                    )
                    else -> {
                        val visible = filterSearchHits(
                            results,
                            selectedKinds.mapNotNull { name ->
                                SearchKind.entries.firstOrNull { it.name == name }
                            }.toSet()
                        ) { it.kind }
                        val groups = groupSearchHits(visible) { it.kind }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 8.dp,
                                bottom = padding.calculateBottomPadding() + 16.dp
                            )
                        ) {
                            if (sectionHits.isNotEmpty() && selectedKinds.isEmpty()) {
                                item {
                                    Text(
                                        stringResource(R.string.search_sections),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                                items(sectionHits, key = { "section-${it.id}" }) { def ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable { onOpenSection(def.route) }
                                            .padding(vertical = 10.dp)
                                    ) {
                                        Icon(
                                            sectionIcon(def),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.size(14.dp))
                                        Text(
                                            stringResource(sectionLabelRes(def)),
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                }
                            }
                            groups.forEach { group ->
                                item(key = "head-${group.kind}") {
                                    Text(
                                        kindLabel(group.kind),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                                items(
                                    items = group.items,
                                    key = { "${it.kind}-${it.id}" }
                                ) { hit ->
                                    SearchResultRow(hit = hit, onClick = { onOpenHit(hit) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandRow(command: CommandDef, arabic: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(
            "/" + command.aliases.first() + "  ·  " +
                if (arabic) command.titleAr else command.titleEn,
            style = MaterialTheme.typography.bodyLarge
        )
        val description = if (arabic) command.descriptionAr else command.descriptionEn
        if (description.isNotBlank()) {
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SearchResultRow(hit: SearchHit, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = hit.title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (hit.snippet.isNotBlank() && hit.kind != SearchKind.GROUP) {
            Text(
                text = hit.snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun kindLabel(kind: SearchKind): String = when (kind) {
    SearchKind.TASK -> stringResource(R.string.search_kind_task)
    SearchKind.NOTE -> stringResource(R.string.search_kind_note)
    SearchKind.QUICK_NOTE -> stringResource(R.string.search_kind_quick_note)
    SearchKind.IDEA -> stringResource(R.string.search_kind_idea)
    SearchKind.PROJECT -> stringResource(R.string.search_kind_project)
    SearchKind.ACHIEVEMENT -> stringResource(R.string.search_kind_achievement)
    SearchKind.SHEET -> stringResource(R.string.search_kind_sheet)
    SearchKind.PERSON -> stringResource(R.string.search_kind_person)
    SearchKind.ROADMAP -> stringResource(R.string.search_kind_roadmap)
    SearchKind.GROUP -> stringResource(R.string.search_kind_group)
    SearchKind.SECTION -> stringResource(R.string.search_kind_section)
}
