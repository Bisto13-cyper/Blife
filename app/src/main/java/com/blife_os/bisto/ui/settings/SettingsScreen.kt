package com.blife_os.bisto.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
        containerColor = MaterialTheme.colorScheme.background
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
