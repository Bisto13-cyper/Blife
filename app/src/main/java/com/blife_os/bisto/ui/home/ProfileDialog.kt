package com.blife_os.bisto.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.FilterChip
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.PetCorner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.components.rememberImagePicker

@Composable
fun ProfileDialog(
    profile: Preferences.Profile,
    pet: PetChoice = PetChoice.NONE,
    petCorner: PetCorner = PetCorner.BOTTOM_END,
    onPet: (PetChoice) -> Unit = {},
    onPetCorner: (PetCorner) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (Preferences.Profile) -> Unit
) {
    var name by remember { mutableStateOf(profile.name) }
    var emoji by remember { mutableStateOf(profile.emoji) }
    var tagline by remember { mutableStateOf(profile.tagline) }
    var avatar by remember { mutableStateOf(profile.avatarUri) }
    val pick = rememberImagePicker { uri -> avatar = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_edit_title)) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatar != null) {
                            UriImage(
                                uri = avatar,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp).clip(CircleShape)
                            )
                        } else {
                            Text(text = emoji, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                    Spacer(Modifier.size(10.dp))
                    Column {
                        TextButton(onClick = pick) { Text(stringResource(R.string.profile_pick_photo)) }
                        if (avatar != null) {
                            TextButton(onClick = { avatar = null }) {
                                Text(stringResource(R.string.profile_remove_photo))
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.profile_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it.take(4) },
                    label = { Text(stringResource(R.string.profile_emoji)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it.take(80) },
                    label = { Text(stringResource(R.string.profile_tagline)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    text = stringResource(R.string.pet_title).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PetChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = pet == choice,
                            onClick = { onPet(choice) },
                            label = { Text(petLabel(choice)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PetCorner.entries.forEach { corner ->
                        FilterChip(
                            selected = petCorner == corner,
                            onClick = { onPetCorner(corner) },
                            label = { Text(cornerLabel(corner)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(profile.copy(name = name.trim(), emoji = emoji.ifBlank { "\uD83D\uDE3C" }, tagline = tagline.trim(), avatarUri = avatar))
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun petLabel(choice: PetChoice): String = when (choice) {
    PetChoice.NONE -> stringResource(R.string.pet_none)
    PetChoice.BEAR -> stringResource(R.string.pet_bear)
    PetChoice.DUCK -> stringResource(R.string.pet_duck)
}

@Composable
private fun cornerLabel(corner: PetCorner): String = when (corner) {
    PetCorner.BOTTOM_END -> stringResource(R.string.pet_corner_bottom_end)
    PetCorner.BOTTOM_START -> stringResource(R.string.pet_corner_bottom_start)
    PetCorner.TOP_END -> stringResource(R.string.pet_corner_top_end)
    PetCorner.TOP_START -> stringResource(R.string.pet_corner_top_start)
}
