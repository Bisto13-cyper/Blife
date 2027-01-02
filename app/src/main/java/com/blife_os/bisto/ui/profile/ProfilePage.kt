package com.blife_os.bisto.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Clouds
import com.blife_os.bisto.core.Looks
import com.blife_os.bisto.ui.components.ContactListEditor
import com.blife_os.bisto.ui.components.EmojiClouds
import com.blife_os.bisto.ui.components.UriImage
import com.blife_os.bisto.ui.theme.LocalLook

/** Everything a profile page edits, whether it is his own or somebody else's. */
data class ProfileDraft(
    val name: String = "",
    val photo: String? = null,
    val nickname: String = "",
    val birthday: String = "",
    val description: String = "",
    val clouds: String = "",
    val phones: String = "",
    val emails: String = "",
    val links: String = ""
)

/**
 * The profile page, top to bottom, exactly in the order he asked for: the text at the top, then the
 * clouds, then the picture as a large block, then the name with the nickname beside it, then the
 * birthday under the name on its own block, then the description, then the numbers, the emails and
 * the links. Whatever belongs at the very end - the pets on his own page, the tags on a person's -
 * is passed in as [tail] so the order cannot drift apart between the two.
 */
@Composable
fun ProfilePage(
    topText: List<String>,
    draft: ProfileDraft,
    onDraft: (ProfileDraft) -> Unit,
    emoji: String,
    ageText: String?,
    onPickPhoto: () -> Unit,
    onAddCloud: () -> Unit,
    onRemoveCloud: (Int) -> Unit,
    editable: Boolean = true,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
    tail: @Composable ColumnScope.() -> Unit = {}
) {
    val look = LocalLook.current
    val corner = Looks.cornerDp(look).dp
    val clouds = Clouds.parse(draft.clouds)

    Column(modifier = Modifier.fillMaxWidth().padding(contentPadding)) {
        // 1. the text at the top
        topText.forEachIndexed { index, line ->
            Text(
                text = line,
                style = if (index == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
                color = if (index == 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(2.dp))
        }
        Spacer(Modifier.size(8.dp))

        // 2. his thoughts, one at a time, changing on their own above the picture. The picture
        //    itself is untouched; only the way his emoji are shown has changed.
        if (clouds.isNotEmpty()) {
            com.blife_os.bisto.ui.components.ThoughtRow(
                thoughts = clouds,
                bubbleSize = 40,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        if (editable) {
            // Editing still needs the bubbles themselves, so they stay behind an explicit edit.
            EmojiClouds(
                clouds = clouds,
                editable = true,
                onRemove = onRemoveCloud,
                onAdd = onAddCloud,
                bubbleSize = 38
            )
        }

        // 3. the picture, a large block
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = editable, onClick = onPickPhoto),
            contentAlignment = Alignment.Center
        ) {
            if (draft.photo != null) {
                UriImage(
                    uri = draft.photo,
                    contentDescription = stringResource(R.string.profile_photo),
                    modifier = Modifier.fillMaxWidth().height(210.dp)
                )
            } else {
                Text(text = emoji.ifBlank { "\uD83D\uDE3C" }, fontSize = 64.sp)
            }
        }
        if (editable) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onPickPhoto) { Text(stringResource(R.string.profile_pick_photo)) }
                if (draft.photo != null) {
                    TextButton(onClick = { onDraft(draft.copy(photo = null)) }) {
                        Text(stringResource(R.string.profile_remove_photo))
                    }
                }
            }
        } else {
            Spacer(Modifier.size(6.dp))
        }

        // 4. the name, with the nickname in its own block beside it
        Row(verticalAlignment = Alignment.Top) {
            Field(
                value = draft.name,
                onValue = { onDraft(draft.copy(name = it)) },
                label = stringResource(R.string.profile_name),
                editable = editable,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(8.dp))
            Field(
                value = draft.nickname,
                onValue = { onDraft(draft.copy(nickname = it)) },
                label = stringResource(R.string.profile_nickname),
                editable = editable,
                modifier = Modifier.width(120.dp)
            )
        }

        // 5. the birthday, under the name, on the left, in a block as tall as the nickname's
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.width(180.dp)) {
                Field(
                    value = draft.birthday,
                    onValue = { onDraft(draft.copy(birthday = it)) },
                    label = stringResource(R.string.profile_birthday),
                    editable = editable,
                    placeholder = "2005-06-15"
                )
            }
            Spacer(Modifier.size(8.dp))
            if (!ageText.isNullOrBlank()) {
                Text(
                    text = ageText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 6. the description
        Field(
            value = draft.description,
            onValue = { onDraft(draft.copy(description = it)) },
            label = stringResource(R.string.person_description),
            editable = editable,
            singleLine = false
        )

        // 7. the numbers, the emails and the links, any number of each
        if (editable) {
            ContactListEditor(
                title = stringResource(R.string.person_phones),
                raw = draft.phones,
                labelHint = stringResource(R.string.person_phone_label),
                valueHint = stringResource(R.string.person_phone),
                onChange = { onDraft(draft.copy(phones = it)) }
            )
            ContactListEditor(
                title = stringResource(R.string.person_emails),
                raw = draft.emails,
                labelHint = stringResource(R.string.person_phone_label),
                valueHint = stringResource(R.string.person_email),
                onChange = { onDraft(draft.copy(emails = it)) }
            )
            ContactListEditor(
                title = stringResource(R.string.person_links),
                raw = draft.links,
                labelHint = stringResource(R.string.person_phone_label),
                valueHint = stringResource(R.string.person_link),
                onChange = { onDraft(draft.copy(links = it)) }
            )
        } else {
            ContactLines(stringResource(R.string.person_phones), draft.phones)
            ContactLines(stringResource(R.string.person_emails), draft.emails)
            ContactLines(stringResource(R.string.person_links), draft.links)
        }

        // 8. whatever ends the page: the pets here, the tags on a person
        tail()
        Spacer(Modifier.size(24.dp))
    }
}

@Composable
private fun Field(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    editable: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth(),
    singleLine: Boolean = true,
    placeholder: String? = null
) {
    if (editable) {
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            placeholder = placeholder?.let { { Text(it, style = MaterialTheme.typography.labelSmall) } },
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 4,
            modifier = modifier.padding(top = 6.dp)
        )
    } else if (value.isNotBlank()) {
        Column(modifier = modifier.padding(top = 6.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ContactLines(title: String, raw: String) {
    val entries = com.blife_os.bisto.core.ContactBook.parse(raw)
    if (entries.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        entries.forEach { entry ->
            Text(
                text = if (entry.label.isBlank()) entry.value else entry.label + ": " + entry.value,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
