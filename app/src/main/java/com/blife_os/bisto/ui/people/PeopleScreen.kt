package com.blife_os.bisto.ui.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.ui.text.input.KeyboardType
import com.blife_os.bisto.core.DebtDirection
import com.blife_os.bisto.core.DebtLedger
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.data.entity.DebtEntity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ContactBook
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.data.entity.ProjectEntity
import com.blife_os.bisto.data.entity.ProjectMemberEntity
import com.blife_os.bisto.ui.components.Avatar
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.components.rememberImagePicker
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.IconButton

/** The people book: everyone he knows, with the details that matter, and a way into any project. */
@Composable
fun PeopleScreen(
    onBack: () -> Unit,
    viewModel: PeopleViewModel = viewModel()
) {
    val people by viewModel.people.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<PersonEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.people_title),
                subtitle = stringResource(R.string.people_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.person_add)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            if (people.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.people_empty),
                        body = stringResource(R.string.people_empty_body)
                    )
                }
            }
            items(items = people, key = { it.id }) { person ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { editing = person }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(name = person.name, photo = person.photoUri, size = 46)
                    Spacer(Modifier.size(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (person.tag.isNotBlank()) {
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    text = person.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (person.description.isNotBlank()) {
                            Text(
                                text = person.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val numbers = listOfNotNull(person.phone.takeIf { it.isNotBlank() }) +
                            ContactBook.parse(person.phones).map { it.value }
                        if (numbers.isNotEmpty()) {
                            Text(
                                text = numbers.joinToString("  ·  "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (person.emails.isNotBlank() || person.links.isNotBlank()) {
                            Text(
                                text = stringResource(
                                    R.string.person_more_contacts,
                                    ContactBook.parse(person.emails).size + ContactBook.parse(person.links).size
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        PersonDialog(
            person = editing,
            projects = projects,
            memberships = members,
            debts = debts,
            onDismiss = { creating = false; editing = null },
            onSave = { draft ->
                viewModel.save(editing, draft)
                creating = false
                editing = null
            },
            onDelete = editing?.let { person ->
                { viewModel.delete(person); editing = null }
            },
            onAddToProject = { person, projectId -> viewModel.addToProject(person, projectId) },
            onAddDebt = { person, amountMinor, direction -> viewModel.addDebt(person, amountMinor, direction) }
        )
    }
}

@Composable
private fun PersonDialog(
    person: PersonEntity?,
    projects: List<ProjectEntity>,
    memberships: List<ProjectMemberEntity>,
    debts: List<DebtEntity>,
    onDismiss: () -> Unit,
    onSave: (PersonEntity) -> Unit,
    onDelete: (() -> Unit)?,
    onAddToProject: (PersonEntity, Long) -> Unit,
    onAddDebt: (PersonEntity, Long, DebtDirection) -> Unit
) {
    var name by remember { mutableStateOf(person?.name.orEmpty()) }
    var description by remember { mutableStateOf(person?.description.orEmpty()) }
    var photo by remember { mutableStateOf(person?.photoUri) }
    var phone by remember { mutableStateOf(person?.phone.orEmpty()) }
    var note by remember { mutableStateOf(person?.note.orEmpty()) }
    var tag by remember { mutableStateOf(person?.tag.orEmpty()) }
    var phones by remember { mutableStateOf(person?.phones.orEmpty()) }
    var emails by remember { mutableStateOf(person?.emails.orEmpty()) }
    var links by remember { mutableStateOf(person?.links.orEmpty()) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var debtAmount by remember { mutableStateOf("") }
    var debtDirection by remember { mutableStateOf(DebtDirection.OWED_TO_ME) }
    val pick = rememberImagePicker { uri -> photo = uri }
    val mine = person?.let { p -> debts.filter { it.personId == p.id } }.orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (person == null) stringResource(R.string.person_add) else person.name) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (photo != null) {
                        UriImage(
                            uri = photo,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp).clip(CircleShape)
                        )
                    } else {
                        Avatar(name = name.ifBlank { "?" }, photo = null, size = 56)
                    }
                    Spacer(Modifier.size(10.dp))
                    TextButton(onClick = pick) { Text(stringResource(R.string.member_photo)) }
                    if (photo != null) {
                        TextButton(onClick = { photo = null }) { Text(stringResource(R.string.profile_remove_photo)) }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.member_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(6.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.person_description)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(6.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.person_phone)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(6.dp))
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text(stringResource(R.string.person_tag)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(6.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.person_note)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                ContactListEditor(
                    title = stringResource(R.string.person_phones),
                    raw = phones,
                    labelHint = stringResource(R.string.person_phone_label),
                    valueHint = stringResource(R.string.person_phone),
                    onChange = { phones = it }
                )
                ContactListEditor(
                    title = stringResource(R.string.person_emails),
                    raw = emails,
                    labelHint = stringResource(R.string.person_phone_label),
                    valueHint = stringResource(R.string.person_email),
                    onChange = { emails = it }
                )
                ContactListEditor(
                    title = stringResource(R.string.person_links),
                    raw = links,
                    labelHint = stringResource(R.string.person_phone_label),
                    valueHint = stringResource(R.string.person_link),
                    onChange = { links = it }
                )
                if (person != null && projects.isNotEmpty()) {
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.person_add_to_project).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    projects.forEach { project ->
                        val already = memberships.any { it.personId == person.id && it.projectId == project.id }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !already) { onAddToProject(person, project.id) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (already) stringResource(R.string.person_on_project)
                                else stringResource(R.string.common_add),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (person != null) {
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.side_debts).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    mine.forEach { debt ->
                        val direction = if (debt.direction == DebtDirection.I_OWE.name) DebtDirection.I_OWE
                        else DebtDirection.OWED_TO_ME
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DebtLedger.format(debt.amountMinor, debt.currency),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(
                                    if (direction == DebtDirection.I_OWE) R.string.debt_i_owe_them
                                    else R.string.debt_they_owe_me
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (direction == DebtDirection.I_OWE) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = debtAmount,
                            onValueChange = { debtAmount = it },
                            label = { Text(stringResource(R.string.debt_amount), style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.size(6.dp))
                        TextButton(onClick = {
                            val minor = Math.round((SheetMath.parseNumber(debtAmount) ?: 0.0) * 100.0)
                            if (minor > 0) {
                                onAddDebt(person, minor, debtDirection)
                                debtAmount = ""
                            }
                        }) { Text(stringResource(R.string.common_add)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = debtDirection == DebtDirection.OWED_TO_ME,
                            onClick = { debtDirection = DebtDirection.OWED_TO_ME },
                            label = { Text(stringResource(R.string.debt_they_owe_me)) }
                        )
                        FilterChip(
                            selected = debtDirection == DebtDirection.I_OWE,
                            onClick = { debtDirection = DebtDirection.I_OWE },
                            label = { Text(stringResource(R.string.debt_i_owe_them)) }
                        )
                    }
                }
                if (onDelete != null) {
                    Spacer(Modifier.size(10.dp))
                    if (confirmingDelete) {
                        TextButton(onClick = onDelete) {
                            Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        TextButton(onClick = { confirmingDelete = true }) {
                            Text(stringResource(R.string.person_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        PersonEntity(
                            id = person?.id ?: 0L,
                            name = name,
                            description = description,
                            photoUri = photo,
                            phone = phone,
                            note = note,
                            tag = tag,
                            phones = phones,
                            emails = emails,
                            links = links,
                            createdAt = person?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/**
 * One list of contacts on a person: a number, an email or a link, each with a word saying what it
 * is. Rows can be added, edited in place and taken away.
 */
@Composable
private fun ContactListEditor(
    title: String,
    raw: String,
    labelHint: String,
    valueHint: String,
    onChange: (String) -> Unit
) {
    val entries = ContactBook.parse(raw)
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onChange(ContactBook.add(raw, "", "")) }) {
                Text(stringResource(R.string.common_add))
            }
        }
        entries.forEachIndexed { index, entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = entry.label,
                    onValueChange = { onChange(ContactBook.replace(raw, index, entry.copy(label = it))) },
                    placeholder = { Text(labelHint, style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    modifier = Modifier.width(96.dp)
                )
                Spacer(Modifier.size(6.dp))
                OutlinedTextField(
                    value = entry.value,
                    onValueChange = { onChange(ContactBook.replace(raw, index, entry.copy(value = it))) },
                    placeholder = { Text(valueHint, style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onChange(ContactBook.remove(raw, index)) }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.common_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.size(4.dp))
        }
    }
}
