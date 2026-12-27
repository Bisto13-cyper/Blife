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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Look
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.settings.SettingsViewModel

/**
 * Looks: a full screen, not a section buried in settings (spec aside, it is what he asked for).
 *
 * The saved tab lists the looks that ship with the app and the ones he made, each openable for
 * editing, with "Make new" as a button you cannot miss. Each colour is its own row: its name, the
 * hex he can type into, a chevron that opens the recent colours, and a dot showing it. At the end,
 * Save with a name, and Test: the look is applied to the app behind a popup, and if he says no the
 * previous look comes back exactly as it was.
 */
@Composable
fun LooksScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val look by viewModel.look.collectAsStateWithLifecycle()
    val saved by viewModel.savedLooks.collectAsStateWithLifecycle()

    // What he is editing, and the look that was in force before he started testing.
    var draft by remember(look.name) { mutableStateOf(look) }
    var savedBeforeTest by remember { mutableStateOf<Look?>(null) }
    var askingTest by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var openRecentFor by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.looks_title),
                subtitle = stringResource(R.string.looks_subtitle),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Button(
                    onClick = { naming = true; nameDraft = Looks.freeName("Look", Looks.presets + saved) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.looks_make_new)) }
            }
            item {
                Text(
                    text = stringResource(R.string.looks_saved).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(Looks.presets + saved, key = { it.name }) { entry ->
                LookListRow(
                    look = entry,
                    current = entry.name == look.name,
                    onOpen = { draft = entry },
                    onDelete = if (Looks.presets.any { it.name == entry.name }) null else ({ viewModel.deleteLook(entry.name) })
                )
            }

            item {
                Text(
                    text = stringResource(R.string.looks_edit).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = draft.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { draft = draft.copy(dark = !draft.dark) }) {
                        Text(
                            stringResource(
                                if (draft.dark) R.string.appearance_dark else R.string.appearance_light
                            )
                        )
                    }
                }
            }
            item {
                LookColourRow(
                    label = stringResource(R.string.appearance_ground),
                    hex = draft.background,
                    onHex = { draft = draft.copy(background = it) },
                    onRecent = { openRecentFor = "background" }
                )
            }
            item {
                LookColourRow(
                    label = stringResource(R.string.appearance_cards),
                    hex = draft.surface,
                    onHex = { draft = draft.copy(surface = it) },
                    onRecent = { openRecentFor = "surface" }
                )
            }
            item {
                LookColourRow(
                    label = stringResource(R.string.appearance_accent),
                    hex = draft.accent,
                    onHex = { draft = draft.copy(accent = it) },
                    onRecent = { openRecentFor = "accent" }
                )
            }
            item {
                LookColourRow(
                    label = stringResource(R.string.appearance_text),
                    hex = draft.ink,
                    onHex = { draft = draft.copy(ink = it) },
                    onRecent = { openRecentFor = "ink" }
                )
            }
            if (!Looks.readable(draft)) {
                item {
                    Text(
                        text = stringResource(R.string.appearance_ink_fixed),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            // Testing applies the draft to the live app, and remembers exactly
                            // what was in force so "no" can put it back untouched.
                            savedBeforeTest = look
                            viewModel.setLook(draft)
                            askingTest = true
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.looks_test)) }
                    OutlinedButton(
                        onClick = {
                            viewModel.setLook(draft)
                            onBack()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.looks_apply)) }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }

    // The recent colours for one row: a half-screen list, not a cramped strip.
    openRecentFor?.let { slot ->
        val recent = remember(saved) {
            val fromSaved = saved.flatMap { listOf(it.background, it.surface, it.accent, it.ink) }
            val fromPresets = Looks.presets.flatMap { listOf(it.background, it.surface, it.accent, it.ink) }
            (fromSaved + fromPresets).distinct().take(24)
        }
        AlertDialog(
            onDismissRequest = { openRecentFor = null },
            title = { Text(stringResource(R.string.looks_recent)) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(recent) { hex ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    draft = when (slot) {
                                        "background" -> draft.copy(background = hex)
                                        "surface" -> draft.copy(surface = hex)
                                        "accent" -> draft.copy(accent = hex)
                                        else -> draft.copy(ink = hex)
                                    }
                                    openRecentFor = null
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Looks.argb(hex)?.let { Color(it) } ?: Color.Gray)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(hex.uppercase(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { openRecentFor = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (askingTest) {
        AlertDialog(
            onDismissRequest = {
                // Closing the popup is a "no": the look before the test comes back exactly.
                savedBeforeTest?.let { viewModel.setLook(it) }
                askingTest = false
                savedBeforeTest = null
            },
            title = { Text(stringResource(R.string.looks_test_question)) },
            text = { Text(stringResource(R.string.looks_test_explain)) },
            confirmButton = {
                TextButton(onClick = {
                    naming = true
                    nameDraft = Looks.freeName(draft.name.ifBlank { "Look" }, Looks.presets + saved)
                    askingTest = false
                }) { Text(stringResource(R.string.looks_keep)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    savedBeforeTest?.let { viewModel.setLook(it) }
                    askingTest = false
                    savedBeforeTest = null
                }) { Text(stringResource(R.string.looks_revert)) }
            }
        )
    }

    if (naming) {
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.looks_save)) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text(stringResource(R.string.looks_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = nameDraft.trim().ifBlank { "Look" }
                    val finished = draft.copy(name = name)
                    viewModel.saveLook(finished)
                    viewModel.setLook(finished)
                    draft = finished
                    naming = false
                    savedBeforeTest = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { naming = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

/** One look in the list: its four colours as dots, its name, and whether it is the one in force. */
@Composable
private fun LookListRow(
    look: Look,
    current: Boolean,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onOpen() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf(look.background, look.surface, look.accent, look.ink).forEach { hex ->
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Looks.argb(hex)?.let { Color(it) } ?: Color.Gray)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(text = look.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (current) {
            Text(
                text = stringResource(R.string.looks_in_use),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (onDelete != null) {
            TextButton(onClick = onDelete) { Text("×", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** A colour row: name, a hex he types into, a chevron for the recent colours, and the dot. */
@Composable
private fun LookColourRow(
    label: String,
    hex: String,
    onHex: (String) -> Unit,
    onRecent: () -> Unit
) {
    var text by remember(hex) { mutableStateOf(hex.uppercase()) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Looks.argb(hex)?.let { Color(it) } ?: Color.Gray)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = text,
                onValueChange = { typed ->
                    text = typed.take(7)
                    val candidate = if (text.startsWith("#")) text else "#$text"
                    if (Looks.argb(candidate) != null) onHex(candidate)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth()
            )
        }
        androidx.compose.material3.IconButton(onClick = onRecent) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.looks_recent)
            )
        }
    }
}
