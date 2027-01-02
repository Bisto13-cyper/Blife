package com.blife_os.bisto.ui.people

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Ages
import com.blife_os.bisto.core.Clouds
import com.blife_os.bisto.core.DayInput
import com.blife_os.bisto.core.RelationTags
import com.blife_os.bisto.core.TagProblem
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.PersonTagRow
import com.blife_os.bisto.data.entity.RelationTagEntity
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.EntityRef
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.RelatedItemsSection
import com.blife_os.bisto.ui.components.DeviceHijri
import com.blife_os.bisto.ui.components.Dot
import com.blife_os.bisto.ui.components.EmojiPickDialog
import com.blife_os.bisto.ui.components.rememberImagePicker
import com.blife_os.bisto.ui.components.tagColour
import com.blife_os.bisto.ui.profile.ProfileDraft
import com.blife_os.bisto.ui.profile.ProfilePage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One person, as a full page: the same order as his own profile, and the relationship tags at the
 * very end. A person who is not saved yet arrives with an id of 0 and is written on Save.
 */
@Composable
fun PersonScreen(
    personId: Long,
    onBack: () -> Unit,
    onOpenRelated: ((com.blife_os.bisto.core.EntityRef) -> Unit)? = null,
    viewModel: PeopleViewModel = viewModel()
) {
    val person by viewModel.person(personId).collectAsStateWithLifecycle(initialValue = null)
    val onThisPerson by viewModel.tagsOf(personId).collectAsStateWithLifecycle(initialValue = emptyList<PersonTagRow>())
    val allTags by viewModel.tags.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val memberships by viewModel.members.collectAsStateWithLifecycle()
    val roadmapLinks by viewModel.roadmapLinks.collectAsStateWithLifecycle()
    val roadmaps by viewModel.roadmaps.collectAsStateWithLifecycle()

    var draft by remember(person?.id, person?.updatedAt) {
        mutableStateOf(person.toDraft())
    }
    var cloudDialog by remember { mutableStateOf(false) }
    var tagDialog by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { uri -> draft = draft.copy(photo = uri) }

    val today = LocalDate.now()
    val birth = DayInput.parseIso(draft.birthday)
    val hijriToday = DeviceHijri.today()
    val months = stringArrayResourceMonths()
    val ageText = birth?.let { b ->
        val gregorianAge = Ages.years(b, today)
        val birthHijri = DeviceHijri.of(b)
        val hijriAge = if (birthHijri != null && hijriToday != null) Ages.hijriYears(birthHijri, hijriToday) else null
        if (hijriAge != null) stringResource(R.string.age_both, gregorianAge, hijriAge)
        else stringResource(R.string.age_years, gregorianAge)
    }
    val birthLine = birth?.let { b ->
        val gregorianBirth = b.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
        val hijriBirth = DeviceHijri.of(b)?.let { h ->
            stringResource(R.string.hijri_format, h.safeDay, months.getOrNull(h.safeMonth - 1) ?: "", h.year)
        }
        if (hijriBirth != null) stringResource(R.string.profile_birthday_line, gregorianBirth, hijriBirth)
        else stringResource(R.string.profile_birthday_line_short, gregorianBirth)
    }
    val top = listOfNotNull(
        person?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.person_add),
        ageText,
        birthLine
    )

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = person?.name ?: stringResource(R.string.person_add),
                subtitle = person?.nickname?.takeIf { it.isNotBlank() },
                onBack = onBack,
                extraActions = {
                    TextButton(onClick = {
                        viewModel.save(person, draft) { onBack() }
                    }) { Text(stringResource(R.string.common_save)) }
                    if (person != null) {
                        TextButton(onClick = { confirmingDelete = true }) {
                            Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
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
                emoji = "\uD83D\uDC64",
                ageText = ageText,
                onPickPhoto = pick,
                onAddCloud = { cloudDialog = true },
                onRemoveCloud = { index -> draft = draft.copy(clouds = Clouds.removeAt(draft.clouds, index)) },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp)
            ) {
                // what they are part of, filled in by the app rather than typed by him
                if (personId != 0L) {
                    val theirProjects = memberships
                        .filter { it.personId == personId }
                        .mapNotNull { member -> projects.firstOrNull { it.id == member.projectId }?.name }
                    val theirRoadmaps = roadmapLinks
                        .filter { it.personId == personId }
                        .mapNotNull { link -> roadmaps.firstOrNull { it.id == link.roadmapId }?.name }
                    if (theirProjects.isNotEmpty() || theirRoadmaps.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                            Text(
                                text = stringResource(R.string.person_part_of).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            (theirProjects + theirRoadmaps).forEach { name ->
                                Text(text = name, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                // the very end of a person's page: what they are to him
                Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.person_tags_title).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (person != null) {
                            TextButton(onClick = { tagDialog = true }) {
                                Text(stringResource(R.string.person_tag_add))
                            }
                        }
                    }
                    if (person == null) {
                        Text(
                            text = stringResource(R.string.person_tags_after_save),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        TagChips(
                            tags = onThisPerson,
                            onRemove = { tag -> viewModel.setTags(personId, onThisPerson.map { it.tagId } - tag.tagId) }
                        )
                    }
                }
                // Linked ideas/notes/projects/sheets, from the shared relations
                // table: the same links the other side sees (Phase 7).
                if (person != null) {
                    RelatedItemsSection(
                        ref = EntityRef(EntityKind.PERSON, person!!.stableId),
                        modifier = Modifier.padding(top = 16.dp),
                        onOpen = onOpenRelated
                    )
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

    if (tagDialog && person != null) {
        TagPickerDialog(
            all = allTags,
            onPerson = onThisPerson.map { it.tagId },
            onToggle = { tagId ->
                val current = onThisPerson.map { it.tagId }
                viewModel.setTags(personId, if (current.contains(tagId)) current - tagId else current + tagId)
            },
            onCreate = { name, colour -> viewModel.addTag(name, colour) },
            onDismiss = { tagDialog = false }
        )
    }

    if (confirmingDelete && person != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.person_delete)) },
            text = { Text(stringResource(R.string.person_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDelete = false
                    viewModel.delete(person!!)
                    onBack()
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
private fun stringArrayResourceMonths(): List<String> {
    val array = androidx.compose.ui.res.stringArrayResource(R.array.hijri_months)
    return array.toList()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagChips(tags: List<PersonTagRow>, onRemove: (PersonTagRow) -> Unit) {
    if (tags.isEmpty()) {
        Text(
            text = stringResource(R.string.person_tag_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tags.forEach { tag ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onRemove(tag) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Dot(color = tagColour(tag.colour), size = 7)
                Spacer(Modifier.size(6.dp))
                Text(text = tag.name, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.size(6.dp))
                Text(text = "\u00D7", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Puts the tags he already keeps on this person, and makes a new one without leaving the page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagPickerDialog(
    all: List<RelationTagEntity>,
    onPerson: List<Long>,
    onToggle: (Long) -> Unit,
    onCreate: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var colour by remember { mutableStateOf(RelationTags.COLOURS.first()) }
    val problem = RelationTags.problem(name, all.map { it.name })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.person_tags_title)) },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    all.forEach { tag ->
                        val chosen = onPerson.contains(tag.id)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (chosen) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { onToggle(tag.id) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Dot(color = tagColour(tag.colour), size = 7)
                            Spacer(Modifier.size(6.dp))
                            Text(text = tag.name, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (all.isEmpty()) {
                    Text(
                        text = stringResource(R.string.person_tag_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.tags_name)) },
                    isError = name.isNotBlank() && problem != null,
                    supportingText = when (problem) {
                        TagProblem.DUPLICATE -> { { Text(stringResource(R.string.tag_duplicate)) } }
                        TagProblem.EMPTY -> { { Text(stringResource(R.string.tag_empty)) } }
                        null -> null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                    RelationTags.COLOURS.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(tagColour(hex))
                                .clickable { colour = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (hex == colour) {
                                Text(text = "\u2713", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onCreate(name, colour)
                    name = ""
                },
                enabled = problem == null
            ) { Text(stringResource(R.string.common_add)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) }
        }
    )
}

/** The person row as the page's draft; an empty person when nothing is saved yet. */
fun PersonEntity?.toDraft(): ProfileDraft = if (this == null) ProfileDraft() else ProfileDraft(
    name = name,
    photo = photoUri,
    nickname = nickname,
    birthday = birthday,
    description = description,
    clouds = clouds,
    phones = phones,
    emails = emails,
    links = links
)
