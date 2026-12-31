package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.blife_os.bisto.core.engines.settings.SettingsProfiles
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsSection
import java.util.Locale
import java.util.UUID

/**
 * Settings profiles (G10 idea, landed in G4) + settings search over
 * the full inventory. Applying a profile writes only app/section
 * values; per-page overrides are never touched.
 */
@Composable
fun ProfilesSection() {
    val context = LocalContext.current
    val preferences = (context.applicationContext as BlifeApplication).preferences
    val profiles by preferences.settingsProfiles.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val arabic = Locale.getDefault().language == "ar"

    SettingsSection(title = stringResource(R.string.profiles_title)) {
        if (profiles.isEmpty()) {
            Text(
                stringResource(R.string.profiles_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        profiles.forEachIndexed { index, profile ->
            if (index > 0) SettingsDivider()
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    profile.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge
                )
                TextButton(onClick = {
                    preferences.applySettingsPartial(
                        SettingsProfiles.applyValues(BlifeSettingsRegistry, profile)
                    )
                }) {
                    Text(stringResource(R.string.profiles_apply))
                }
                TextButton(onClick = { preferences.deleteSettingsProfile(profile.id) }) {
                    Text(stringResource(R.string.profiles_delete))
                }
            }
        }
        SettingsDivider()
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.profiles_name)) },
                singleLine = true
            )
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        preferences.saveSettingsProfile(
                            SettingsProfiles.snapshot(
                                BlifeSettingsRegistry,
                                UUID.randomUUID().toString(),
                                name.trim(),
                                preferences.exportAll()
                            )
                        )
                        name = ""
                    }
                }
            ) {
                Text(stringResource(R.string.profiles_save))
            }
        }
    }
    Spacer(Modifier.size(12.dp))
    SettingsSection(title = stringResource(R.string.settings_search)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.settings_search_hint)) },
            singleLine = true
        )
        if (query.isNotBlank()) {
            BlifeSettingsRegistry.search(query).take(30).forEach { def ->
                SettingsDivider()
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (arabic) def.labelAr else def.labelEn,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        def.category + " · " + def.level.name.lowercase(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
