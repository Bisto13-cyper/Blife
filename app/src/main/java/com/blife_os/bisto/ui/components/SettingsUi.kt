package com.blife_os.bisto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PageSettingScope
import com.blife_os.bisto.core.SettingsFilter

/**
 * The one settings design system (Round 15, item 13). Every settings
 * surface — app settings, Notes/Ideas settings, tab style, Sheets
 * settings, idea details — builds from these pieces so sections, card
 * groups, rows, spacing and typography cannot drift apart again:
 *
 *  - [SettingsSection]: a titled section (title + optional scope/subtitle)
 *    whose related settings sit together in one card group.
 *  - [SettingsCardGroup]: the card itself, for content that brings its
 *    own heading.
 *  - Rows: [SettingsSwitchRow], [SettingsNavRow], [SettingsActionRow],
 *    [SettingsRow] (custom trailing), [SettingsLabelledContent]
 *    (label over chips/swatches), separated by [SettingsDivider].
 *  - [SettingsNote]: the small explanatory line under a group.
 *
 * Controls stay wired to their real stored values by the caller; nothing
 * here invents a setting or changes a scope.
 */

/** Vertical rhythm between sections, shared by every settings screen. */
val SettingsSectionSpacing = 22.dp

@Composable
fun SettingsSection(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(Modifier.size(SettingsSectionSpacing))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.size(8.dp))
        SettingsCardGroup(content = content)
    }
}

@Composable
fun SettingsCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) { content() }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
fun SettingsNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp)
    )
}

/** A row of title (+ optional body) with a custom trailing control. */
@Composable
fun SettingsRow(
    title: String,
    body: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (body != null) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        trailing()
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    body: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (body != null) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

/** A hub row that opens its own settings page. */
@Composable
fun SettingsNavRow(
    title: String,
    body: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (body != null) {
                Spacer(Modifier.size(3.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** A tappable action row (export, reset, clear…), optionally destructive. */
@Composable
fun SettingsActionRow(
    title: String,
    body: String? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    destructive -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
            )
            if (body != null) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Label over a control group: chips, swatches, pickers. */
@Composable
fun SettingsLabelledContent(
    title: String,
    body: String? = null,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(text = title, style = MaterialTheme.typography.labelLarge)
        if (body != null) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(4.dp))
        content()
    }
}

/** A row of choices laid out with the shared spacing. */
@Composable
fun SettingsChoiceRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}


/**
 * The funnel for the Filter button. Material's FilterList lives in
 * icons-extended, which this app does not depend on (core icons only),
 * so the silhouette is drawn as a tiny vector, as in DocumentGroupsUi.
 */
private val settingsFilterIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SettingsFilter",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 5f)
            lineTo(21f, 5f)
            lineTo(14f, 13f)
            lineTo(14f, 19f)
            lineTo(10f, 21f)
            lineTo(10f, 13f)
            close()
        }
    }.build()
}

/**
 * Search + Filter, kept distinct on every settings level: Search matches
 * setting text at the current level; Filter (the funnel) narrows by
 * criteria — changed from default, colours only, behaviour only. The
 * active filter is tinted and named under the field.
 */
@Composable
fun SettingsSearchFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: SettingsFilter,
    onFilterChange: (SettingsFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsSearchFilterBarOptions(
        query = query,
        onQueryChange = onQueryChange,
        filter = filter,
        onFilterChange = onFilterChange,
        options = listOf(
            SettingsFilter.ALL to R.string.settings_filter_all,
            SettingsFilter.CHANGED to R.string.settings_filter_changed,
            SettingsFilter.COLORS to R.string.settings_filter_colors,
            SettingsFilter.BEHAVIOUR to R.string.settings_filter_behaviour
        ),
        allValue = SettingsFilter.ALL,
        modifier = modifier
    )
}

/** The same bar with caller-chosen filter criteria (e.g. by scope). */
@Composable
fun <T> SettingsSearchFilterBarOptions(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: T,
    onFilterChange: (T) -> Unit,
    options: List<Pair<T, Int>>,
    allValue: T,
    modifier: Modifier = Modifier
) {
    var filterMenu by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text(stringResource(R.string.settings_search_hint)) },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = stringResource(
                            R.string.settings_search_hint
                        )
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(
                                    R.string.a11y_close
                                )
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(4.dp))
            Box {
                IconButton(onClick = { filterMenu = true }) {
                    Icon(
                        settingsFilterIcon,
                        contentDescription = stringResource(R.string.settings_filter),
                        tint = if (filter != allValue) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                DropdownMenu(
                    expanded = filterMenu,
                    onDismissRequest = { filterMenu = false }
                ) {
                    options.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            leadingIcon = {
                                RadioButton(
                                    selected = filter == value,
                                    onClick = null
                                )
                            },
                            onClick = {
                                filterMenu = false
                                onFilterChange(value)
                            }
                        )
                    }
                }
            }
        }
        if (filter != allValue) {
            val activeLabel = options.firstOrNull { it.first == filter }?.second
            if (activeLabel != null) {
                SettingsNote(
                    stringResource(R.string.settings_filter) + ": " +
                        stringResource(activeLabel)
                )
            }
        }
    }
}

/**
 * The small centred scope popup for one page-changing setting: three
 * choices, the current selection shown, Apply confirms and Cancel
 * applies nothing. Only the edited setting is affected.
 */
@Composable
fun SettingsScopeDialog(
    settingTitle: String,
    initial: PageSettingScope = PageSettingScope.THIS_PAGE,
    onConfirm: (PageSettingScope) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(settingTitle) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.settings_scope_apply_title, settingTitle))
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.settings_scope_apply_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                listOf(
                    PageSettingScope.THIS_PAGE to
                        R.string.settings_scope_this_page_only,
                    PageSettingScope.ALL_PAGES_IN_DOCUMENT to
                        R.string.settings_scope_all_pages_document,
                    PageSettingScope.NEW_PAGES to
                        R.string.settings_scope_new_pages
                ).forEach { (scope, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.RadioButton) { selected = scope }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = selected == scope,
                            onClick = { selected = scope }
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = stringResource(label),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) {
                Text(
                    stringResource(R.string.settings_scope_apply_confirm),
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
