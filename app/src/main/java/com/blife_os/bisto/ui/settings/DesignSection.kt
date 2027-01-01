package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.ThemeMode
import com.blife_os.bisto.core.engines.design.AppTimeLog
import com.blife_os.bisto.core.engines.design.ColorRole
import com.blife_os.bisto.core.engines.design.ColorRoleRules
import com.blife_os.bisto.core.engines.design.DesignMode
import com.blife_os.bisto.ui.components.BlifeColorPickerDialog
import com.blife_os.bisto.ui.components.ColorDot
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import com.blife_os.bisto.ui.theme.BlifeType
import com.blife_os.bisto.ui.theme.isArabicLocale
import java.time.LocalDate

/**
 * G12 design settings: OLED black, user colour rules on the Smart
 * Colors picker + contrast guard, typography preview, and H10
 * in-app time. App-wide level; page/item colours are untouched.
 */
@Composable
fun DesignSection() {
    val context = LocalContext.current
    val prefs = remember(context) {
        (context.applicationContext as BlifeApplication).preferences
    }
    val theme by prefs.theme.collectAsStateWithLifecycle()
    val rules by prefs.colorRoleRules.collectAsStateWithLifecycle()
    val appTime by prefs.appTimeSettings.collectAsStateWithLifecycle()
    val appTimeLog by prefs.appTimeLog.collectAsStateWithLifecycle()
    var pickingRole by remember { mutableStateOf<ColorRole?>(null) }

    val oledOn = !theme.scheduleEnabled && theme.pinnedMode == ThemeMode.AMOLED
    val mode = when {
        theme.pinnedMode == ThemeMode.LIGHT && !theme.scheduleEnabled ->
            DesignMode.LIGHT
        oledOn -> DesignMode.OLED
        else -> DesignMode.DARK
    }
    val resolved = remember(mode, rules) { ColorRoleRules.resolve(mode, rules) }

    SettingsSection(title = stringResource(R.string.design_oled_title)) {
        SettingsSwitchRow(
            title = stringResource(R.string.design_oled_title),
            body = stringResource(R.string.design_oled_body),
            checked = oledOn,
            onCheckedChange = { on ->
                prefs.updateTheme {
                    if (on) {
                        it.copy(scheduleEnabled = false, pinnedMode = ThemeMode.AMOLED)
                    } else {
                        it.copy(pinnedMode = ThemeMode.DARK)
                    }
                }
            }
        )
    }

    SettingsSection(
        title = stringResource(R.string.design_roles_title),
        subtitle = stringResource(R.string.design_roles_body)
    ) {
        ColorRole.entries.forEachIndexed { index, role ->
            if (index > 0) SettingsDivider()
            val hex = resolved.colors[role] ?: "#000000"
            val hasRule = role in rules
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { pickingRole = role }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ColorDot(hex = hex, selected = hasRule, size = 34) {
                    pickingRole = role
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(roleLabelRes(role)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (hasRule) {
                            stringResource(R.string.design_role_rule, hex)
                        } else {
                            stringResource(R.string.design_role_default, hex)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (rules.isNotEmpty()) {
            TextButton(onClick = { prefs.clearColorRoleRules() }) {
                Text(stringResource(R.string.design_roles_reset))
            }
        }
        resolved.warnings.forEach { warning ->
            SettingsNote(
                stringResource(R.string.design_role_adjusted, warning)
            )
        }
    }

    SettingsSection(
        title = stringResource(R.string.design_type_title),
        subtitle = stringResource(R.string.design_type_body)
    ) {
        val arabic = isArabicLocale()
        Text(
            text = stringResource(R.string.design_type_preview_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = stringResource(R.string.design_type_preview_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = "07:30 · 12:45 · 1,234",
            style = BlifeType.numericMedium(arabic),
            color = MaterialTheme.colorScheme.primary
        )
        SettingsNote(stringResource(R.string.design_type_scaling_note))
    }

    SettingsSection(
        title = stringResource(R.string.design_app_time_title),
        subtitle = stringResource(R.string.design_app_time_body)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.design_app_time_recording),
            body = stringResource(R.string.design_app_time_recording_body),
            checked = appTime.recordingEnabled,
            onCheckedChange = {
                prefs.setAppTimeSettings(appTime.copy(recordingEnabled = it))
            }
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = stringResource(R.string.design_app_time_summary),
            body = stringResource(R.string.design_app_time_summary_body),
            checked = appTime.showInSummary,
            onCheckedChange = {
                prefs.setAppTimeSettings(appTime.copy(showInSummary = it))
            }
        )
        val today = LocalDate.now()
        val todaySeconds = AppTimeLog.secondsOn(appTimeLog, today)
        val weekSeconds = AppTimeLog.secondsBetween(
            appTimeLog, today.minusDays(6), today
        )
        SettingsNote(
            stringResource(
                R.string.design_app_time_totals,
                AppTimeLog.format(todaySeconds),
                AppTimeLog.format(weekSeconds)
            )
        )
        if (appTimeLog.isNotEmpty()) {
            TextButton(onClick = { prefs.clearAppTimeLog() }) {
                Text(stringResource(R.string.design_app_time_clear))
            }
        }
    }

    pickingRole?.let { role ->
        BlifeColorPickerDialog(
            title = stringResource(roleLabelRes(role)),
            initial = rules[role] ?: resolved.colors[role],
            allowClear = role in rules,
            clearLabel = stringResource(R.string.design_role_clear),
            contrastGround = resolved.colors[ColorRole.BACKGROUND],
            contrastContext = Contrast.Context.TEXT_ON_BACKGROUND,
            onDismiss = { pickingRole = null },
            onDone = { hex ->
                prefs.setColorRoleRule(role, hex)
                pickingRole = null
            }
        )
    }
}

private fun roleLabelRes(role: ColorRole): Int = when (role) {
    ColorRole.ACCENT -> R.string.design_role_accent
    ColorRole.BACKGROUND -> R.string.design_role_background
    ColorRole.SURFACE -> R.string.design_role_surface
    ColorRole.SURFACE_RAISED -> R.string.design_role_surface_raised
    ColorRole.TEXT -> R.string.design_role_text
    ColorRole.TEXT_SECONDARY -> R.string.design_role_text_secondary
    ColorRole.OUTLINE -> R.string.design_role_outline
    ColorRole.DANGER -> R.string.design_role_danger
    ColorRole.SUCCESS -> R.string.design_role_success
    ColorRole.WARNING -> R.string.design_role_warning
}
