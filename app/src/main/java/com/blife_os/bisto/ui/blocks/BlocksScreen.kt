package com.blife_os.bisto.ui.blocks

import androidx.annotation.StringRes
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.model.BlockId
import com.blife_os.bisto.core.model.BlockPhase
import com.blife_os.bisto.ui.components.BlifeTopBar

private data class BlockRow(
    val id: BlockId,
    @StringRes val title: Int,
    @StringRes val description: Int,
    val phase: BlockPhase,
    val enabled: Boolean
)

/**
 * Every block of the plan, with an honest label for what exists today.
 * The password vault appears here but is not clickable yet: no fake screen, no placeholder data.
 */
@Composable
fun BlocksScreen(
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenTime: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenIdeas: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val rows = listOf(
        BlockRow(BlockId.PLANNER, R.string.block_planner_title, R.string.block_planner_desc, BlockPhase.PHASE_1, true),
        BlockRow(BlockId.SLEEP, R.string.block_sleep_title, R.string.block_sleep_desc, BlockPhase.PHASE_4, true),
        BlockRow(BlockId.PROJECTS, R.string.block_projects_title, R.string.block_projects_desc, BlockPhase.PHASE_3, true),
        BlockRow(BlockId.QUICK_NOTES, R.string.block_quick_notes_title, R.string.block_quick_notes_desc, BlockPhase.PHASE_3, true),
        BlockRow(BlockId.IDEAS, R.string.block_ideas_title, R.string.block_ideas_desc, BlockPhase.PHASE_5, true),
        BlockRow(BlockId.EXPENSES, R.string.block_expenses_title, R.string.block_expenses_desc, BlockPhase.PHASE_4, true),
        BlockRow(BlockId.TIME_TRACKING, R.string.block_time_title, R.string.block_time_desc, BlockPhase.PHASE_5, true),
        BlockRow(BlockId.ACHIEVEMENTS, R.string.block_achievements_title, R.string.block_achievements_desc, BlockPhase.PHASE_5, true),
        BlockRow(BlockId.VAULT, R.string.block_vault_title, R.string.block_vault_desc, BlockPhase.PHASE_3, true)
    )

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.blocks_title),
                subtitle = stringResource(R.string.blocks_subtitle),
                onBack = onBack,
                onSearch = onOpenSearch,
                extraActions = {
                    TextButton(onClick = onOpenInsights) {
                        Text(stringResource(R.string.insights_title))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_action))
                    }
                }
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp
            )
        ) {
            items(items = rows, key = { it.id.name }) { row ->
                BlockCard(
                    row = row,
                    onClick = when (row.id) {
                        BlockId.PLANNER -> onOpenPlanner
                        BlockId.VAULT -> onOpenVault
                        BlockId.QUICK_NOTES -> onOpenNotes
                        BlockId.PROJECTS -> onOpenProjects
                        BlockId.TIME_TRACKING -> onOpenTime
                        BlockId.ACHIEVEMENTS -> onOpenAchievements
                        BlockId.SLEEP -> onOpenSleep
                        BlockId.EXPENSES -> onOpenExpenses
                        BlockId.IDEAS -> onOpenIdeas
                        else -> null
                    }
                )
            }
        }
    }
}

@Composable
private fun BlockCard(row: BlockRow, onClick: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .alpha(if (row.enabled) 1f else 0.62f)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(row.title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = phaseLabel(row.phase),
                style = MaterialTheme.typography.labelSmall,
                color = if (row.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(4.dp))
        Text(
            text = stringResource(row.description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!row.enabled) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.coming_later),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun phaseLabel(phase: BlockPhase): String = when (phase) {
    BlockPhase.PHASE_1 -> stringResource(R.string.phase_1)
    BlockPhase.PHASE_2 -> stringResource(R.string.phase_2)
    BlockPhase.PHASE_3 -> stringResource(R.string.phase_3)
    BlockPhase.PHASE_4 -> stringResource(R.string.phase_4)
    BlockPhase.PHASE_5 -> stringResource(R.string.phase_5)
    BlockPhase.LATER -> stringResource(R.string.phase_later)
}
