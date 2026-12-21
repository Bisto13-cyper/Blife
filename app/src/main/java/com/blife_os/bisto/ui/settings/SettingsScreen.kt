package com.blife_os.bisto.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Feature
import com.blife_os.bisto.core.ThemeResolution
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.components.BlifeTopBar

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = (application as BlifeApplication).preferences
    private val app = application as BlifeApplication

    val features = prefs.features
    val theme = prefs.theme
    val preview = app.themePreview
    val notesPage = prefs.notesPage
    val ideasPage = prefs.ideasPage

    fun updateNotesPage(block: (Preferences.PageStyle) -> Preferences.PageStyle) = prefs.updateNotesPage(block)

    fun updateIdeasPage(block: (Preferences.PageStyle) -> Preferences.PageStyle) = prefs.updateIdeasPage(block)

    fun toggle(feature: Feature, on: Boolean) = prefs.set(feature, on)

    fun updateTheme(block: (Preferences.ThemeSettings) -> Preferences.ThemeSettings) = prefs.updateTheme(block)

    fun preview(resolution: ThemeResolution) { app.themePreview.value = resolution }

    fun clearPreview() { app.themePreview.value = null }
}

private data class FeatureCopy(val feature: Feature, val title: Int, val body: Int)

/**
 * One switch per idea. Nothing here changes data; switching something off only hides its UI,
 * which is what "I can remove what I don't like" has to mean to be true.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val state by viewModel.features.collectAsStateWithLifecycle()
    val themeSettings by viewModel.theme.collectAsStateWithLifecycle()
    val previewing by viewModel.preview.collectAsStateWithLifecycle()
    val notesPage by viewModel.notesPage.collectAsStateWithLifecycle()
    val ideasPage by viewModel.ideasPage.collectAsStateWithLifecycle()
    // The colours on offer are measured against the ground this screen is actually drawn on.
    val ground = MaterialTheme.colorScheme.background.toArgb().toLong() and 0xFFFFFFFFL

    val rows = listOf(
        FeatureCopy(Feature.QUICK_CAPTURE, R.string.feature_quick_capture_title, R.string.feature_quick_capture_body),
        FeatureCopy(Feature.ONE_THING, R.string.feature_one_thing_title, R.string.feature_one_thing_body),
        FeatureCopy(Feature.SMART_SEARCH, R.string.feature_smart_search_title, R.string.feature_smart_search_body),
        FeatureCopy(Feature.DAY_COPY, R.string.feature_day_copy_title, R.string.feature_day_copy_body),
        FeatureCopy(Feature.SHEET_EXAM_AVERAGE, R.string.feature_sheet_exam_average_title, R.string.feature_sheet_exam_average_body),
        FeatureCopy(Feature.SHEET_BER_TOP, R.string.feature_sheet_ber_top_title, R.string.feature_sheet_ber_top_body)
    )

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_subtitle),
                onBack = onBack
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
            item {
                Text(
                    text = stringResource(R.string.settings_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            items(rows.size) { index ->
                val row = rows[index]
                FeatureSwitch(
                    title = stringResource(row.title),
                    body = stringResource(row.body),
                    checked = state[row.feature] ?: row.feature.defaultOn,
                    onChange = { viewModel.toggle(row.feature, it) }
                )
            }
            item {
                PageStyleSection(
                    title = stringResource(R.string.settings_notes_page),
                    style = notesPage,
                    ground = ground,
                    onUpdate = { block -> viewModel.updateNotesPage(block) }
                )
            }
            item {
                PageStyleSection(
                    title = stringResource(R.string.settings_ideas_page),
                    style = ideasPage,
                    ground = ground,
                    onUpdate = { block -> viewModel.updateIdeasPage(block) }
                )
            }
            item {
                WritingShortcutsCard()
            }
            item {
                Column {
                    ThemeSettingsSection(
                        settings = themeSettings,
                        previewing = previewing,
                        onUpdate = { block -> viewModel.updateTheme(block) },
                        onPreview = { resolution -> viewModel.preview(resolution) },
                        onClearPreview = { viewModel.clearPreview() }
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureSwitch(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(3.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

/**
 * The writing shortcuts, listed where he asked for them: in settings, with what each one does.
 * Nothing here needs a button in the editor, so this page is the manual instead.
 */
@Composable
private fun WritingShortcutsCard() {
    var open by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { open = true }
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.shortcuts_title),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = stringResource(R.string.shortcuts_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.shortcuts_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ShortcutRow("1.  ", stringResource(R.string.shortcut_number))
                    ShortcutRow("3.  ", stringResource(R.string.shortcut_number_start))
                    ShortcutRow("I.  ", stringResource(R.string.shortcut_roman))
                    ShortcutRow("•  ", stringResource(R.string.shortcut_dot))
                    ShortcutRow("°  ", stringResource(R.string.shortcut_ring))
                    ShortcutRow("٭  ", stringResource(R.string.shortcut_star))
                    ShortcutRow(stringResource(R.string.shortcut_enter_key), stringResource(R.string.shortcut_enter))
                    ShortcutRow(stringResource(R.string.shortcut_enter_twice_key), stringResource(R.string.shortcut_enter_twice))
                    ShortcutRow("---", stringResource(R.string.shortcut_divider))
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
private fun ShortcutRow(key: String, meaning: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(70.dp)
        )
        Text(
            text = meaning,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}
