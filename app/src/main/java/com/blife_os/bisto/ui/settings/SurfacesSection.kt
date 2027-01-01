package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.external.ShortcutSelection
import com.blife_os.bisto.core.engines.external.SurfaceSettings
import com.blife_os.bisto.external.ExternalSurfacesManager
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import com.blife_os.bisto.ui.components.SettingsSwitchRow
import com.blife_os.bisto.ui.shell.BlifeSectionRegistry
import com.blife_os.bisto.ui.shell.sectionLabelRes

/**
 * G13 surfaces settings: every switch really disables its surface —
 * share target leaves the share sheet, dynamic shortcuts are
 * removed, the glance notification is cancelled, widgets stop
 * showing content. Static shortcuts ship with the app and cannot be
 * removed at runtime; the note below says so instead of pretending.
 */
@Composable
fun SurfacesSection() {
    val context = LocalContext.current
    val prefs = remember(context) {
        (context.applicationContext as BlifeApplication).preferences
    }
    val settings by prefs.surfaceSettings.collectAsStateWithLifecycle()

    fun update(next: SurfaceSettings) {
        prefs.setSurfaceSettings(next)
        ExternalSurfacesManager.applyAll(context)
    }

    SettingsSection(title = stringResource(R.string.surfaces_widgets_title)) {
        SettingsSwitchRow(
            title = stringResource(R.string.surfaces_widgets_title),
            body = stringResource(R.string.surfaces_widgets_body),
            checked = settings.widgetsEnabled,
            onCheckedChange = { update(settings.copy(widgetsEnabled = it)) }
        )
        SettingsNote(stringResource(R.string.surfaces_widgets_how))
    }

    SettingsSection(title = stringResource(R.string.surfaces_share_title)) {
        SettingsSwitchRow(
            title = stringResource(R.string.surfaces_share_title),
            body = stringResource(R.string.surfaces_share_body),
            checked = settings.shareTargetEnabled,
            onCheckedChange = { update(settings.copy(shareTargetEnabled = it)) }
        )
    }

    SettingsSection(title = stringResource(R.string.surfaces_glance_title)) {
        SettingsSwitchRow(
            title = stringResource(R.string.surfaces_glance_title),
            body = stringResource(R.string.surfaces_glance_body),
            checked = settings.lockGlanceEnabled,
            onCheckedChange = { update(settings.copy(lockGlanceEnabled = it)) }
        )
        SettingsNote(stringResource(R.string.surfaces_glance_note))
    }

    SettingsSection(
        title = stringResource(R.string.surfaces_shortcuts_title),
        subtitle = stringResource(R.string.surfaces_shortcuts_body)
    ) {
        SettingsSwitchRow(
            title = stringResource(R.string.surfaces_shortcuts_dynamic),
            body = stringResource(R.string.surfaces_shortcuts_dynamic_body),
            checked = settings.dynamicShortcutsEnabled,
            onCheckedChange = {
                update(settings.copy(dynamicShortcutsEnabled = it))
            }
        )
        SettingsNote(stringResource(R.string.surfaces_shortcuts_static_note))
        if (settings.dynamicShortcutsEnabled) {
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(
                    R.string.surfaces_shortcuts_chosen,
                    settings.shortcutSectionIds.size,
                    SurfaceSettings.MAX_SHORTCUTS
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            BlifeSectionRegistry.all()
                .filter { !it.isMain }
                .forEach { def ->
                    val chosen = def.id in settings.shortcutSectionIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                update(
                                    settings.copy(
                                        shortcutSectionIds =
                                            ShortcutSelection.toggle(
                                                settings.shortcutSectionIds,
                                                def.id
                                            )
                                    )
                                )
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = chosen,
                            onCheckedChange = {
                                update(
                                    settings.copy(
                                        shortcutSectionIds =
                                            ShortcutSelection.toggle(
                                                settings.shortcutSectionIds,
                                                def.id
                                            )
                                    )
                                )
                            }
                        )
                        Text(
                            text = stringResource(sectionLabelRes(def)),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    SettingsDivider()
                }
        }
    }
}
