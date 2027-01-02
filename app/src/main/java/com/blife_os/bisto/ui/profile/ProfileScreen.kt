package com.blife_os.bisto.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Ages
import com.blife_os.bisto.core.Clouds
import com.blife_os.bisto.core.DayInput
import com.blife_os.bisto.core.PetChoice
import com.blife_os.bisto.core.PetCorner
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.DeviceHijri
import com.blife_os.bisto.ui.components.EmojiPickDialog
import com.blife_os.bisto.ui.components.rememberImagePicker
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * His own profile, as a full page: the date and its Hijri line at the top, the clouds, the picture,
 * the name with the nickname beside it, the birthday, the description, his numbers and links, and
 * the pets at the very end.
 *
 * Each of the three lines at the top is a switch in settings, and turning one off leaves the other
 * two exactly as they were.
 */
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val preferences = (context.applicationContext as BlifeApplication).preferences
    val profile by preferences.profile.collectAsStateWithLifecycle()
    val display by preferences.profileDisplay.collectAsStateWithLifecycle()
    val pet by preferences.pet.collectAsStateWithLifecycle()
    val petCorner by preferences.petCorner.collectAsStateWithLifecycle()

    var draft by remember(profile) { mutableStateOf(profile.toDraft()) }
    var cloudDialog by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { uri -> draft = draft.copy(photo = uri) }

    val today = LocalDate.now()
    val birth = DayInput.parseIso(draft.birthday)
    val gregorian = today.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault()))
    val hijriToday = DeviceHijri.today()
    val months = stringArrayResource(R.array.hijri_months)
    val hijriLine = hijriToday?.let { h ->
        stringResource(R.string.hijri_format, h.safeDay, months.getOrNull(h.safeMonth - 1) ?: "", h.year)
    }
    val birthHijri = birth?.let { DeviceHijri.of(it) }
    val ageText = birth?.let { b ->
        val gregorianAge = Ages.years(b, today)
        val hijriAge = if (birthHijri != null && hijriToday != null) Ages.hijriYears(birthHijri, hijriToday) else null
        if (hijriAge != null) stringResource(R.string.age_both, gregorianAge, hijriAge)
        else stringResource(R.string.age_years, gregorianAge)
    }
    val birthLine = birth?.let { b ->
        val gregorianBirth = b.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
        val hijriBirth = birthHijri?.let { h ->
            stringResource(R.string.hijri_format, h.safeDay, months.getOrNull(h.safeMonth - 1) ?: "", h.year)
        }
        if (hijriBirth != null) stringResource(R.string.profile_birthday_line, gregorianBirth, hijriBirth)
        else stringResource(R.string.profile_birthday_line_short, gregorianBirth)
    }
    val top = buildList {
        if (display.showDate) add(gregorian)
        if (display.showHijri && hijriLine != null) add(hijriLine)
        if (display.showBirthday && birthLine != null) add(birthLine)
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.side_profile),
                subtitle = profile.nickname.ifBlank { profile.tagline }.ifBlank { null },
                onBack = onBack,
                extraActions = {
                    TextButton(onClick = {
                        preferences.updateProfile(draft.toProfile(profile))
                    }) { Text(stringResource(R.string.common_save)) }
                    TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
                }
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
        ) {
            ProfilePage(
                topText = top,
                draft = draft,
                onDraft = { draft = it },
                emoji = profile.emoji,
                ageText = if (display.showBirthday) ageText else null,
                onPickPhoto = pick,
                onAddCloud = { cloudDialog = true },
                onRemoveCloud = { index -> draft = draft.copy(clouds = Clouds.removeAt(draft.clouds, index)) },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp)
            ) {
                // the very end of his own page: the pets
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Text(
                        text = stringResource(R.string.pet_title).uppercase(),
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PetChoice.entries.forEach { choice ->
                            FilterChip(
                                selected = pet == choice,
                                onClick = { preferences.setPet(choice) },
                                label = { Text(petLabel(choice)) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PetCorner.entries.forEach { corner ->
                            FilterChip(
                                selected = petCorner == corner,
                                onClick = { preferences.setPetCorner(corner) },
                                label = { Text(cornerLabel(corner)) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (cloudDialog) {
        EmojiPickDialog(
            onPick = { emoji ->
                draft = draft.copy(clouds = Clouds.add(draft.clouds, emoji))
                cloudDialog = false
            },
            onDismiss = { cloudDialog = false }
        )
    }
}

/** His saved profile as the page's draft. */
fun Preferences.Profile.toDraft(): ProfileDraft = ProfileDraft(
    name = name,
    photo = avatarUri,
    nickname = nickname,
    birthday = birthday,
    description = tagline,
    clouds = clouds,
    phones = phones,
    emails = emails,
    links = links
)

/** The draft written back over the profile, keeping the emoji he already chose. */
fun ProfileDraft.toProfile(existing: Preferences.Profile): Preferences.Profile = existing.copy(
    name = name.trim(),
    nickname = nickname.trim(),
    birthday = birthday.trim(),
    tagline = description.trim(),
    clouds = Clouds.format(Clouds.parse(clouds)),
    phones = phones.trim(),
    emails = emails.trim(),
    links = links.trim(),
    avatarUri = photo
)

@Composable
fun petLabel(choice: PetChoice): String = when (choice) {
    PetChoice.NONE -> stringResource(R.string.pet_none)
    PetChoice.BEAR -> stringResource(R.string.pet_bear)
    PetChoice.DUCK -> stringResource(R.string.pet_duck)
}

@Composable
fun cornerLabel(corner: PetCorner): String = when (corner) {
    PetCorner.BOTTOM_END -> stringResource(R.string.pet_corner_bottom_end)
    PetCorner.BOTTOM_START -> stringResource(R.string.pet_corner_bottom_start)
    PetCorner.TOP_END -> stringResource(R.string.pet_corner_top_end)
    PetCorner.TOP_START -> stringResource(R.string.pet_corner_top_start)
}
