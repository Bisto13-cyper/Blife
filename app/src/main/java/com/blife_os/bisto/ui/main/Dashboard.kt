package com.blife_os.bisto.ui.main

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.main.DashboardWidgets
import com.blife_os.bisto.core.engines.main.MainGroup
import com.blife_os.bisto.core.engines.main.MainLayout
import com.blife_os.bisto.core.engines.main.MainPlacement
import com.blife_os.bisto.core.engines.main.MainReturnState
import com.blife_os.bisto.core.engines.main.MainShape
import com.blife_os.bisto.core.engines.main.SlotKind
import com.blife_os.bisto.core.engines.main.SlotSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Dashboard mode (G7 + phone-feedback shapes): a professional,
 * truly scrollable page rendering the page's placements in the
 * chosen dashboard shape's organization (Bento, Today Focus, Life
 * Areas, Minimal List, Masonry, Command Center, Weekly Planner,
 * Calm, Split Duo, Timeline Feed — the 10 prototype designs).
 * Same placements in every shape; only arrangement changes.
 *
 * No sticky header and no toolbar: the shell's one top bar is the
 * only chrome (item 8). Page name/date/open count are content at
 * the top of the scroll in the shapes that carry them, and scroll
 * away with everything else. Pull-to-refresh only re-queries
 * locally — offline, always.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardView(
    layout: MainLayout,
    counts: Map<String, Int>,
    mainState: MainReturnState,
    editing: Boolean,
    shape: MainShape,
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
    val orphanGroups = layout.sortedGroups().filter { it.id !in referencedGroups }
    val top = layout.topLevel()

    @Composable
    fun widget(placement: MainPlacement, wide: Boolean) {
        DashboardWidget(
            placement = placement, layout = layout,
            counts = counts, mainState = mainState,
            editing = editing,
            widgetKnown = catalog.forPlacement(placement) != null,
            wide = wide,
            onTap = onTap, onLongPress = onLongPress,
            onToggleGroup = onToggleGroup,
            onQuickAction = onQuickAction
        )
    }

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
        val spacing = when (shape.id) {
            "dash-calm-column" -> 18.dp
            "dash-minimal-list" -> 6.dp
            "dash-command-center" -> 8.dp
            else -> 10.dp
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            // Shape header as scrolling content, never a second bar.
            when (shape.id) {
                "dash-command-center" -> item(key = "kpi-strip") {
                    KpiStrip(layout = layout, counts = counts)
                }
                "dash-weekly-planner" -> item(key = "week-strip") {
                    WeekStrip()
                }
                "dash-today-focus", "dash-bento" -> item(key = "page-head") {
                    PageHead(layout = layout, counts = counts)
                }
                else -> Unit
            }

            when (shape.id) {
                // Two staggered columns packed by estimated height.
                "dash-masonry" -> item(key = "masonry") {
                    val columns = masonryColumns(top)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        columns.forEach { column ->
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                column.forEach { widget(it, wide = false) }
                            }
                        }
                    }
                }
                // Life areas / split duo: two half columns. Life
                // areas keeps groups together as areas when the
                // page has them; split duo halves the page.
                "dash-life-areas", "dash-split-duo" -> item(key = "duo") {
                    val half = (top.size + 1) / 2
                    val columns = listOf(top.take(half), top.drop(half))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        columns.forEach { column ->
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                column.forEach { widget(it, wide = false) }
                            }
                        }
                    }
                }
                // Hero first (clock / tasks), then one column.
                "dash-today-focus" -> {
                    val hero = top.firstOrNull { it.kind == SlotKind.CLOCK }
                        ?: top.firstOrNull { it.sectionId == "tasks" }
                        ?: top.firstOrNull()
                    val rest = top.filter { it.id != hero?.id }
                    if (hero != null) {
                        item(key = "hero-${hero.id}") { widget(hero, wide = true) }
                    }
                    items(rest, key = { it.id }) { widget(it, wide = true) }
                }
                // Timeline rail with a dot per card.
                "dash-timeline-feed" -> items(top, key = { it.id }) { placement ->
                    Row(Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 18.dp)
                        ) {
                            Box(
                                Modifier.size(10.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        Spacer(Modifier.size(10.dp))
                        Box(Modifier.weight(1f)) { widget(placement, wide = true) }
                    }
                }
                // One column: minimal list, calm, weekly planner.
                "dash-minimal-list", "dash-calm-column",
                "dash-weekly-planner" ->
                    items(top, key = { it.id }) { widget(it, wide = true) }
                // Bento / Command Center: paired grid rows, large
                // widgets span the full width.
                else -> {
                    val rows = bentoRows(top)
                    items(rows, key = { row -> row.joinToString("+") { it.id } }) { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { placement ->
                                Box(Modifier.weight(1f)) {
                                    widget(placement, wide = row.size == 1)
                                }
                            }
                            if (row.size == 1 && row.single().size != SlotSize.L) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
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
                                row.single().size == SlotSize.S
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

/** Bento pairing: L spans wide; S/M pair up two to a row. */
private fun bentoRows(
    placements: List<MainPlacement>
): List<List<MainPlacement>> {
    val out = mutableListOf<List<MainPlacement>>()
    var i = 0
    while (i < placements.size) {
        val current = placements[i]
        val next = placements.getOrNull(i + 1)
        if (current.size != SlotSize.L && next != null &&
            next.size != SlotSize.L
        ) {
            out += listOf(current, next)
            i += 2
        } else {
            out += listOf(current)
            i += 1
        }
    }
    return out
}

/** Masonry: each card joins the currently shorter column. */
private fun masonryColumns(
    placements: List<MainPlacement>
): List<List<MainPlacement>> {
    val columns = listOf(mutableListOf<MainPlacement>(), mutableListOf())
    val heights = intArrayOf(0, 0)
    placements.forEach { placement ->
        val target = if (heights[0] <= heights[1]) 0 else 1
        columns[target] += placement
        heights[target] += when (placement.size) {
            SlotSize.S -> 1
            SlotSize.M -> 2
            SlotSize.L -> 3
        } + if (placement.kind == SlotKind.CLOCK) 2 else 0
    }
    return columns
}

@Composable
private fun PageHead(layout: MainLayout, counts: Map<String, Int>) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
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
                    DateTimeFormatter.ofPattern(
                        "EEEE, d MMMM", Locale.getDefault()
                    )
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

/** Command Center KPI strip: live counts, content not chrome. */
@Composable
private fun KpiStrip(layout: MainLayout, counts: Map<String, Int>) {
    val sections = layout.topLevel()
        .filter { it.kind == SlotKind.SECTION || it.kind == SlotKind.SAVED_VIEW }
        .take(4)
    if (sections.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sections.forEach { placement ->
            val def = com.blife_os.bisto.ui.shell.BlifeSectionRegistry
                .byId(placement.sectionId)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        (counts[placement.sectionId] ?: 0).toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        def?.let {
                            stringResource(
                                com.blife_os.bisto.ui.shell.sectionLabelRes(it)
                            )
                        } ?: placement.sectionId,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Weekly Planner week strip: today highlighted, content. */
@Composable
private fun WeekStrip() {
    val today = LocalDate.now()
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        (0..6).forEach { offset ->
            val day = monday.plusDays(offset.toLong())
            val isToday = day == today
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isToday) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    Modifier.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        day.format(
                            DateTimeFormatter.ofPattern(
                                "EEE", Locale.getDefault()
                            )
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                    Text(
                        day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isToday) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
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
    wide: Boolean,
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
            wide = wide,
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
                            row.single().size == SlotSize.S
                        ) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
