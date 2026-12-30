package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.EditorAction
import com.blife_os.bisto.core.EditorToolbarModel
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.components.SettingsDivider
import com.blife_os.bisto.ui.components.SettingsNote
import com.blife_os.bisto.ui.components.SettingsSection

/**
 * What the gear inside the Notes or Ideas tab opens: that tab's own text colour, page colour,
 * lettering and size, and which buttons its strip under the page shows. Everything here belongs
 * to this one tab, so the two tabs can look and work differently.
 */
@Composable
fun TabStyleSheetContent(
    style: Preferences.PageStyle,
    ground: Long,
    bar: List<EditorAction>,
    onUpdateStyle: ((Preferences.PageStyle) -> Preferences.PageStyle) -> Unit,
    onToggleAction: (EditorAction) -> Unit,
    modifier: Modifier = Modifier,
    /** Global default page look + swipe behaviour, when the tab provides them. */
    defaults: com.blife_os.bisto.core.PageDefaults.Document? = null,
    onDefaults: (((com.blife_os.bisto.core.PageDefaults.Document) ->
        com.blife_os.bisto.core.PageDefaults.Document) -> Unit)? = null,
    swipeEnabled: Boolean? = null,
    onSwipeEnabled: ((Boolean) -> Unit)? = null,
    /** Ideas only: the Done archive entry in Ideas settings (spec §4). */
    onOpenDoneArchive: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
    ) {
        PageStyleSection(
            title = stringResource(R.string.tab_style_title),
            style = style,
            ground = ground,
            onUpdate = onUpdateStyle
        )
        if (defaults != null && onDefaults != null) {
            Spacer(Modifier.size(14.dp))
            com.blife_os.bisto.ui.notes.DefaultsLookContent(
                defaults = defaults,
                onDefaults = onDefaults
            )
            if (swipeEnabled != null && onSwipeEnabled != null) {
                Spacer(Modifier.size(14.dp))
                com.blife_os.bisto.ui.notes.SwipeSettingsContent(
                    defaults = defaults,
                    onDefaults = onDefaults,
                    swipeEnabled = swipeEnabled,
                    onSwipeEnabled = onSwipeEnabled
                )
            }
        }
        SettingsSection(title = stringResource(R.string.tab_bar_title)) {
        SettingsNote(stringResource(R.string.tab_bar_body))
        Spacer(Modifier.size(8.dp))
        // Only editing tools are configurable for the bottom toolbar; page navigation and
        // the settings gear are fixed top-bar controls.
        EditorAction.values()
            .filter { it !in EditorToolbarModel.notInBottomToolbar }
            .forEach { action ->
            val on = action in bar
            val locked = action in EditorToolbarModel.alwaysOn
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !locked) { onToggleAction(action) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = EditorToolbarModel.shortcutText(action),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(46.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(actionLabel(action)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (locked) {
                        Text(
                            text = stringResource(R.string.tab_bar_locked),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Checkbox(checked = on, onCheckedChange = { if (!locked) onToggleAction(action) })
            }
        }
        }
        if (onOpenDoneArchive != null) {
            Spacer(Modifier.size(14.dp))
            SettingsSection(title = stringResource(R.string.settings_cat_ideas)) {
                com.blife_os.bisto.ui.components.SettingsNavRow(
                    title = stringResource(R.string.settings_ideas_done_archive),
                    body = stringResource(R.string.settings_ideas_done_body),
                    onClick = onOpenDoneArchive
                )
            }
        }
    }
}

internal fun actionLabel(action: EditorAction): Int = when (action) {
    EditorAction.COLOUR -> R.string.action_colour
    EditorAction.HEADING -> R.string.action_heading
    EditorAction.BULLET -> R.string.action_bullet
    EditorAction.NUMBER -> R.string.action_number
    EditorAction.CHECK -> R.string.action_check
    EditorAction.QUOTE -> R.string.action_quote
    EditorAction.ALIGN -> R.string.action_align
    EditorAction.CODE -> R.string.action_code
    EditorAction.HIGHLIGHT -> R.string.action_highlight
    EditorAction.BOLD -> R.string.action_bold
    EditorAction.ITALIC -> R.string.action_italic
    EditorAction.UNDERLINE -> R.string.action_underline
    EditorAction.STRIKE -> R.string.action_strike
    EditorAction.LINK -> R.string.action_link
    EditorAction.DIVIDER -> R.string.action_divider
    EditorAction.TABLE -> R.string.action_table
    EditorAction.TOGGLE -> R.string.action_toggle
    EditorAction.INDENT -> R.string.action_indent
    EditorAction.OUTDENT -> R.string.action_outdent
    EditorAction.BLOCK -> R.string.action_block
    EditorAction.IMAGE -> R.string.action_image
    EditorAction.PREV -> R.string.action_prev
    EditorAction.NEXT -> R.string.action_next
    EditorAction.ADD -> R.string.action_add
    EditorAction.UNDO -> R.string.action_undo
    EditorAction.REDO -> R.string.action_redo
    EditorAction.STYLE -> R.string.action_style
}
