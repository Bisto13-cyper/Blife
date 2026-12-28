package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.HistoryCore
import com.blife_os.bisto.ui.notes.historySizeText
import com.blife_os.bisto.ui.components.SettingsActionRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow

/**
 * Version history settings (Phase 8, spec §8.1): enable/disable, capture
 * interval, versions-per-page and storage caps, retention age, storage
 * usage with near-limit and pinned-over-limit warnings, and a cleanup
 * action that explains exactly what it will remove before removing it.
 * Pinned versions and current pages are never cleanup targets.
 */
@Composable
fun VersionHistorySection(viewModel: SettingsViewModel) {
    val policy by viewModel.historySettings.collectAsStateWithLifecycle()
    val usage by viewModel.historyUsage.collectAsStateWithLifecycle()
    var cleanupPlan by remember { mutableStateOf<HistoryCore.CleanupPlan?>(null) }
    var cleanupMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshHistoryUsage() }

    SettingsSection(title = stringResource(R.string.history_settings_title)) {
        SettingsSwitchRow(
            title = stringResource(R.string.history_enabled),
            body = stringResource(R.string.history_enabled_sub),
            checked = policy.enabled,
            onCheckedChange = { on ->
                viewModel.updateHistorySettings { it.copy(enabled = on) }
            }
        )
        SettingsDivider()

        ChoiceRow(
            title = stringResource(R.string.history_interval),
            options = listOf(0, 5, 10, 30),
            selected = policy.intervalMinutes,
            label = { minutes ->
                if (minutes == 0) stringResource(R.string.history_interval_off)
                else stringResource(R.string.history_interval_minutes, minutes)
            },
            onSelect = { minutes ->
                viewModel.updateHistorySettings { it.copy(intervalMinutes = minutes) }
            }
        )
        ChoiceRow(
            title = stringResource(R.string.history_max_versions),
            options = listOf(10, 30, 50, 100),
            selected = policy.maxVersionsPerDocument,
            label = { it.toString() },
            onSelect = { count ->
                viewModel.updateHistorySettings { it.copy(maxVersionsPerDocument = count) }
            }
        )
        ChoiceRow(
            title = stringResource(R.string.history_max_storage),
            options = listOf(5, 25, 50),
            selected = (policy.maxTotalBytes / (1024 * 1024)).toInt(),
            label = { mb -> stringResource(R.string.history_mb, mb) },
            onSelect = { mb ->
                viewModel.updateHistorySettings {
                    it.copy(maxTotalBytes = mb.toLong() * 1024 * 1024)
                }
            }
        )
        ChoiceRow(
            title = stringResource(R.string.history_retention),
            options = listOf(30, 90, 180, 0),
            selected = policy.retentionDays,
            label = { days ->
                if (days == 0) stringResource(R.string.history_retention_forever)
                else stringResource(R.string.history_retention_days, days)
            },
            onSelect = { days ->
                viewModel.updateHistorySettings { it.copy(retentionDays = days) }
            }
        )

        Spacer(Modifier.height(16.dp))
        usage?.let { current ->
            Text(
                stringResource(
                    R.string.history_usage,
                    historySizeText(current.totalBytes),
                    current.versionCount
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            if (current.pinnedBytes > 0) {
                Text(
                    stringResource(
                        R.string.history_usage_pinned,
                        historySizeText(current.pinnedBytes)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            when {
                policy.maxTotalBytes > 0 && current.pinnedBytes > policy.maxTotalBytes -> Text(
                    stringResource(R.string.history_pinned_over_limit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
                HistoryCore.nearLimit(current.totalBytes, policy) -> Text(
                    stringResource(R.string.history_near_limit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        SettingsDivider()
        SettingsActionRow(
            title = stringResource(R.string.history_cleanup),
            onClick = {
                viewModel.previewHistoryCleanup { plan -> cleanupPlan = plan }
            }
        )
        cleanupMessage?.let { message ->
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    cleanupPlan?.let { plan ->
        val noneText = stringResource(R.string.history_cleanup_none)
        AlertDialog(
            onDismissRequest = { cleanupPlan = null },
            title = { Text(stringResource(R.string.history_cleanup)) },
            text = {
                Text(
                    if (plan.deleteVersionIds.isEmpty()) {
                        noneText
                    } else {
                        stringResource(
                            R.string.history_cleanup_body,
                            plan.deleteVersionIds.size,
                            historySizeText(plan.freedBytes)
                        )
                    }
                )
            },
            confirmButton = {
                if (plan.deleteVersionIds.isNotEmpty()) {
                    TextButton(onClick = {
                        cleanupPlan = null
                        viewModel.runHistoryCleanup { applied ->
                            cleanupMessage = applied?.let {
                                // Filled by the formatted string in the VM callback
                                // through the same template the dialog used.
                                it
                            }
                        }
                    }) { Text(stringResource(R.string.history_cleanup)) }
                } else {
                    TextButton(onClick = { cleanupPlan = null }) {
                        Text(stringResource(R.string.common_done))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { cleanupPlan = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    options: List<Int>,
    selected: Int,
    label: @Composable (Int) -> String,
    onSelect: (Int) -> Unit
) {
    SettingsLabelledContent(title = title) {
        Row {
            options.forEach { option ->
                TextButton(onClick = { onSelect(option) }) {
                    Text(
                        label(option),
                        color = if (option == selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}
