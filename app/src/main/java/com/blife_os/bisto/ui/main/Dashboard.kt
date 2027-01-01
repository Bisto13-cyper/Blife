package com.blife_os.bisto.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.main.DashboardWidgets
import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainReturnState
import com.blife_os.bisto.core.engines.main.SlotKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Dashboard mode (G7): a professional, truly scrollable page.
 * Sticky context header (page + date + today's open count),
 * widget catalog rendering with S/M/L sizes (small widgets pair),
 * groups that collapse, quick actions row, scroll memory and
 * pull-to-refresh that only re-queries locally — offline, always.
 * Dashboard pages are the Main workspaces themselves; there is no
 * second page model.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardView(
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: MainReturnState,
    editing: Boolean,
    onTap: (MainPlacement) -> Unit,
    onLongPress: (MainPlacement) -> Unit,
    onToggleGroup: (MainGroup) -> Unit,
    onQuickAction: (String) -> Unit,
    onRefresh: suspend () -> Unit,
    onScrollChanged: (Int, Int) -> Unit
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = mainState.scrollIndex,
        initialFirstVisibleItemScrollOffset = mainState.scrollOffset
    )
    LaunchedEffect(listState, layout.workspace.id) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().collect { (index, offset) ->
            onScrollChanged(index, offset)
        }
    }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val catalog = remember { DashboardWidgets.catalog() }

    val referencedGroups = layout.placements
        .filter { it.kind == SlotKind.GROUP }
        .mapNotNull { it.config["groupId"] ?: it.groupId }.toSet()
    val topRows = DashboardWidgets.rows(layout.topLevel())
    val orphanGroups = layout.sortedGroups().filter { it.id !in referencedGroups }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            scope.launch {
                onRefresh()
                delay(350)
                refreshing = false
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            stickyHeader(key = "dashboard-header") {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                layout.workspace.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1
                            )
                            Text(
                                LocalDate.now().format(
                                    DateTimeFormatter.ofPattern("EEEE, d MMMM")
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        counts["tasks"]?.let { open ->
                            Text(
                                stringResource(R.string.main_today_open, open),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            items(topRows, key = { row -> row.joinToString("+") { it.id } }) { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { placement ->
                        Box(Modifier.weight(1f)) {
                            DashboardWidget(
                                placement = placement, layout = layout,
                                counts = counts, mainState = mainState,
                                editing = editing,
                                widgetKnown = catalog.forPlacement(placement) != null,
                                onTap = onTap, onLongPress = onLongPress,
                                onToggleGroup = onToggleGroup,
                                onQuickAction = onQuickAction
                            )
                        }
                    }
                    if (row.size == 1 &&
                        row.single().size == com.blife_os.bisto.core.engines.main.SlotSize.S
                    ) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            orphanGroups.forEach { group ->
                item(key = "orphan-group-${group.id}") {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            group.name,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onToggleGroup(group) }) {
                            Icon(
                                if (group.collapsed) Icons.Filled.KeyboardArrowDown
                                else Icons.Filled.KeyboardArrowUp,
                                contentDescription = stringResource(
                                    if (group.collapsed) R.string.main_expand
                                    else R.string.main_collapse
                                )
                            )
                        }
                    }
                }
                if (!group.collapsed) {
                    items(
                        DashboardWidgets.rows(layout.inGroup(group.id)),
                        key = { row -> "g-${group.id}-" + row.joinToString("+") { it.id } }
                    ) { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { member ->
                                Box(Modifier.weight(1f)) {
                                    SlotCard(
                                        placement = member, layout = layout,
                                        counts = counts,
                                        settings = resolvedSettings(
                                            mainState, layout, member
                                        ),
                                        editing = editing, wide = row.size == 1,
                                        onTap = { onTap(member) },
                                        onLongPress = { onLongPress(member) },
                                        onToggleGroup = onToggleGroup,
                                        onQuickAction = onQuickAction
                                    )
                                }
                            }
                            if (row.size == 1 &&
                                row.single().size ==
                                com.blife_os.bisto.core.engines.main.SlotSize.S
                            ) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item(key = "dashboard-footer") {
                Spacer(Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun DashboardWidget(
    placement: MainPlacement,
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: MainReturnState,
    editing: Boolean,
    widgetKnown: Boolean,
    onTap: (MainPlacement) -> Unit,
    onLongPress: (MainPlacement) -> Unit,
    onToggleGroup: (MainGroup) -> Unit,
    onQuickAction: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SlotCard(
            placement = placement, layout = layout, counts = counts,
            settings = resolvedSettings(mainState, layout, placement),
            editing = editing,
            wide = placement.size != com.blife_os.bisto.core.engines.main.SlotSize.S,
            onTap = { onTap(placement) },
            onLongPress = { onLongPress(placement) },
            onToggleGroup = onToggleGroup,
            onQuickAction = onQuickAction
        )
        // Group container: members render under it, collapse hides
        // them without touching their placements.
        if (placement.kind == SlotKind.GROUP) {
            val group = layout.groups.firstOrNull {
                it.id == (placement.config["groupId"] ?: placement.groupId)
            }
            if (group != null && !group.collapsed) {
                DashboardWidgets.rows(layout.inGroup(group.id)).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { member ->
                            Box(Modifier.weight(1f)) {
                                SlotCard(
                                    placement = member, layout = layout,
                                    counts = counts,
                                    settings = resolvedSettings(
                                        mainState, layout, member
                                    ),
                                    editing = editing, wide = row.size == 1,
                                    onTap = { onTap(member) },
                                    onLongPress = { onLongPress(member) },
                                    onToggleGroup = onToggleGroup,
                                    onQuickAction = onQuickAction
                                )
                            }
                        }
                        if (row.size == 1 &&
                            row.single().size ==
                            com.blife_os.bisto.core.engines.main.SlotSize.S
                        ) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
