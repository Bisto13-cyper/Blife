package com.blife_os.bisto.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ContactBook

/**
 * One list of contacts on a profile or a person: a number, an email or a link, each with a word
 * saying what it is. Rows can be added, edited in place and taken away, and there is no limit on
 * how many.
 */
@Composable
fun ContactListEditor(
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
