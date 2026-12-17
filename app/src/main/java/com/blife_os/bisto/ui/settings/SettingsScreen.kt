package com.blife_os.bisto.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.Column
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
import com.blife_os.bisto.ui.components.BlifeTopBar

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = (application as BlifeApplication).preferences
    val features = prefs.features

    fun toggle(feature: Feature, on: Boolean) = prefs.set(feature, on)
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

    val rows = listOf(
        FeatureCopy(Feature.QUICK_CAPTURE, R.string.feature_quick_capture_title, R.string.feature_quick_capture_body),
        FeatureCopy(Feature.ONE_THING, R.string.feature_one_thing_title, R.string.feature_one_thing_body),
        FeatureCopy(Feature.SMART_SEARCH, R.string.feature_smart_search_title, R.string.feature_smart_search_body),
        FeatureCopy(Feature.DAY_COPY, R.string.feature_day_copy_title, R.string.feature_day_copy_body)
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
