package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BlockAlign
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.ui.components.SettingsColorRow
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsLabelledContent
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection
import kotlin.math.roundToInt

/**
 * General section settings (§1.2/§1.3/§4): the defaults and shared
 * behaviour for ALL pages in Notes or Ideas, opened from the section tab
 * itself — never from inside an individual page. A page that never
 * overrode a field follows these defaults; a page's own override is
 * never rewritten when a default changes here, and the page settings
 * offer "Use section default" to return to inheriting.
 *
 * Done settings live here for Ideas ([doneContent]); To-do settings do
 * not — they belong to the To-do interface.
 */
@Composable
fun SectionSettingsDialog(
    title: String,
    scopeLabel: String,
    defaults: PageDefaults.Document,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    topToolbarColor: String?,
    onTopToolbarColor: (String?) -> Unit,
    toolbarColor: String?,
    onToolbarColor: (String?) -> Unit,
    externalColor: String?,
    onExternalColor: (String?) -> Unit,
    doneContent: (@Composable () -> Unit)? = null,
    onClose: () -> Unit
) {
    val look = defaults.look
    fun updateLook(block: (com.blife_os.bisto.core.PageLook) -> com.blife_os.bisto.core.PageLook) =
        onDefaults { it.copy(look = block(it.look)) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout)
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.a11y_close)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = scopeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            SettingsSection(
                stringResource(R.string.settings_cat_appearance),
                scopeLabel
            ) {
                SettingsNote(stringResource(R.string.settings_section_appearance_note))
                Spacer(Modifier.size(6.dp))
                SettingsColorRow(
                    title = stringResource(R.string.page_background),
                    value = look.background,
                    valueLabel = look.background
                        ?: stringResource(R.string.page_background_none),
                    allowClear = true,
                    clearLabel = stringResource(R.string.page_background_none),
                    onValueChange = { updateLook { l -> l.copy(background = it) } }
                )
                SettingsDivider()
                SettingsColorRow(
                    title = stringResource(R.string.settings_margin_color),
                    value = look.marginColor,
                    valueLabel = look.marginColor
                        ?: stringResource(R.string.page_background_none),
                    allowClear = true,
                    clearLabel = stringResource(R.string.page_background_none),
                    onValueChange = { updateLook { l -> l.copy(marginColor = it) } }
                )
                SettingsDivider()
                SettingsColorRow(
                    title = stringResource(R.string.settings_text_color),
                    value = look.ink.takeIf { it != "auto" },
                    valueLabel = look.ink.takeIf { it != "auto" }
                        ?: stringResource(R.string.settings_value_auto),
                    allowClear = true,
                    clearLabel = stringResource(R.string.settings_value_auto),
                    onValueChange = { updateLook { l -> l.copy(ink = it ?: "auto") } }
                )
                SettingsDivider()
                SettingsColorRow(
                    title = stringResource(R.string.settings_external_color),
                    value = externalColor,
                    valueLabel = externalColor
                        ?: stringResource(R.string.page_background_none),
                    allowClear = true,
                    clearLabel = stringResource(R.string.page_background_none),
                    onValueChange = onExternalColor
                )
                SettingsDivider()
                SettingsLabelledContent(
                    title = stringResource(R.string.settings_paper)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaperStyle.entries.forEach { paper ->
                            FilterChip(
                                selected = look.paper == paper.key,
                                onClick = { updateLook { it.copy(paper = paper.key) } },
                                label = { Text(paper.key.replace('_', ' ')) }
                            )
                        }
                    }
                }
                SettingsDivider()
                SettingsLabelledContent(
                    title = stringResource(R.string.settings_alignment)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BlockAlign.entries.forEach { align ->
                            FilterChip(
                                selected = look.alignment == align.name,
                                onClick = { updateLook { it.copy(alignment = align.name) } },
                                label = { Text(align.name.lowercase()) }
                            )
                        }
                    }
                }
                SettingsDivider()
                SettingsLabelledContent(
                    title = stringResource(
                        R.string.settings_text_size_value,
                        look.fontSp.roundToInt()
                    )
                ) {
                    Slider(
                        value = look.fontSp.coerceIn(12f, 20f),
                        onValueChange = { size ->
                            updateLook { it.copy(fontSp = size.roundToInt().toFloat()) }
                        },
                        valueRange = 12f..20f,
                        steps = 7,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            SettingsSection(
                stringResource(R.string.notes_cat_toolbar),
                scopeLabel
            ) {
                SettingsColorRow(
                    title = stringResource(R.string.settings_top_toolbar_color),
                    body = stringResource(R.string.settings_top_toolbar_body),
                    value = topToolbarColor,
                    valueLabel = topToolbarColor
                        ?: stringResource(R.string.page_background_none),
                    allowClear = true,
                    clearLabel = stringResource(R.string.page_background_none),
                    onValueChange = onTopToolbarColor
                )
                SettingsDivider()
                SettingsColorRow(
                    title = stringResource(R.string.settings_bottom_toolbar_color),
                    body = stringResource(R.string.settings_bottom_toolbar_body),
                    value = toolbarColor,
                    valueLabel = toolbarColor
                        ?: stringResource(R.string.page_background_none),
                    allowClear = true,
                    clearLabel = stringResource(R.string.page_background_none),
                    onValueChange = onToolbarColor
                )
            }

            // Done belongs to general Ideas settings (§1.2), not to a page.
            doneContent?.invoke()
        }
    }
}
