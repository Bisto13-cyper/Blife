package com.blife_os.bisto.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Look
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.settings.SettingsViewModel

/**
 * Themes, as the design draws it: the identity cards first, then Customize, then Periods.
 *
 * Centaurus A is the default and is marked as such. Customize writes changes on top of whatever is
 * in force, and "Back to Centaurus A" puts the identity back exactly as it shipped — the whole look,
 * not just its accent. The cards are the palettes that come with the app; his own saved looks sit
 * beside them, and an identity that has not been written yet is shown as a card marked "soon"
 * rather than as a button that does nothing.
 */
@Composable
fun ThemesIdentityScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    periodsContent: @Composable () -> Unit = {}
) {
    val look by viewModel.look.collectAsStateWithLifecycle()
    val saved by viewModel.savedLooks.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        R.string.themes_tab_themes,
        R.string.themes_tab_customize,
        R.string.themes_tab_periods
    )

    // The shared settings shape: the title, the tabs under it, then the tab's own screen.
    com.blife_os.bisto.ui.components.SettingsScaffold(
        title = stringResource(R.string.themes_title),
        subtitle = stringResource(R.string.themes_subtitle),
        tabs = tabs,
        selectedTab = tab,
        onSelectTab = { tab = it },
        onBack = onBack
    ) {
            when (tab) {
                0 -> IdentityTab(
                    look = look,
                    saved = saved,
                    onPick = { viewModel.setLook(it) },
                    onCustomize = { tab = 1 },
                    onBackToDefault = { viewModel.setLook(Look.CENTAURUS_A) }
                )
                1 -> CustomizeTab(
                    look = look,
                    onChange = { viewModel.setLook(it) },
                    onBackToDefault = { viewModel.setLook(Look.CENTAURUS_A) }
                )
                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) { periodsContent() }
            }
    }
}

/** The identity cards: what comes with the app, what he saved, and the way back to the default. */
@Composable
private fun IdentityTab(
    look: Look,
    saved: List<Look>,
    onPick: (Look) -> Unit,
    onCustomize: () -> Unit,
    onBackToDefault: () -> Unit
) {
    val cards = remember(saved) { Looks.presets + saved }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.themes_cards).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.themes_room_for_more, cards.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(cards.size) { index ->
            val card = cards[index]
            val isDefault = card.name == Look.CENTAURUS_A.name
            IdentityCard(
                look = card,
                inUse = card.name.equals(look.name, ignoreCase = true),
                isDefault = isDefault,
                onPick = { onPick(card) }
            )
        }
        item {
            OutlinedButton(
                onClick = onCustomize,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.themes_customize)) }
        }
        item {
            OutlinedButton(
                onClick = onBackToDefault,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.themes_back_to_default)) }
        }
        item {
            Text(
                text = stringResource(R.string.themes_default_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
            )
        }
    }
}

/** One identity card: its four colours as dots, its name, and whether it is the default or in use. */
@Composable
private fun IdentityCard(
    look: Look,
    inUse: Boolean,
    isDefault: Boolean,
    onPick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (inUse) 1.5.dp else 1.dp,
                color = if (inUse) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onPick() }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(look.background, look.surface, look.paper, look.accent).forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Looks.argb(hex)?.let { Color(it) } ?: Color.Gray)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (isDefault) {
                Text(
                    text = stringResource(R.string.themes_default_badge).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (inUse) {
                Text(
                    text = stringResource(R.string.looks_in_use),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = look.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = if (look.dark) stringResource(R.string.themes_dark) else stringResource(R.string.themes_light),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The eight colour roles, each its own row: the name, a hex he can type, and the colour itself. */
@Composable
private fun CustomizeTab(
    look: Look,
    onChange: (Look) -> Unit,
    onBackToDefault: () -> Unit
) {
    val roles: List<Triple<Int, String, (String) -> Look>> = listOf(
        Triple(R.string.themes_role_background, look.background, { value -> look.copy(background = value) }),
        Triple(R.string.themes_role_surface, look.surface, { value -> look.copy(surface = value) }),
        Triple(R.string.themes_role_paper, look.paper, { value -> look.copy(paper = value) }),
        Triple(R.string.themes_role_outline, look.outline, { value -> look.copy(outline = value) }),
        Triple(R.string.themes_role_accent, look.accent, { value -> look.copy(accent = value) }),
        Triple(R.string.themes_role_text, look.ink, { value -> look.copy(ink = value) }),
        Triple(R.string.themes_role_muted, look.muted, { value -> look.copy(muted = value) }),
        Triple(R.string.themes_role_success, look.success, { value -> look.copy(success = value) })
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.themes_customize_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        roles.forEach { (labelRes, hex, apply) ->
            ColourRoleRow(
                label = stringResource(labelRes),
                hex = hex,
                onHex = { typed -> onChange(apply(typed)) }
            )
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onBackToDefault, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.themes_back_to_default))
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ColourRoleRow(label: String, hex: String, onHex: (String) -> Unit) {
    var text by remember(hex) { mutableStateOf(hex.uppercase()) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Looks.argb(hex)?.let { Color(it) } ?: Color.Gray)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
        Spacer(Modifier.width(10.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(120.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { typed ->
                text = typed.take(7)
                val candidate = if (text.startsWith("#")) text else "#$text"
                if (Looks.argb(candidate) != null) onHex(candidate)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.weight(1f)
        )
        if (hex.uppercase() != text.uppercase()) {
            TextButton(onClick = { text = hex.uppercase() }) { Text("↺") }
        }
    }
}
