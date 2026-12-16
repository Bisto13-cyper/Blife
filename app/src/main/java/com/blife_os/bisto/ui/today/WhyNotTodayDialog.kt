package com.blife_os.bisto.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.WhyNotTodayAction
import com.blife_os.bisto.data.entity.TaskEntity

/**
 * The plan's "why not today?": after a task has been deferred three times the app stops
 * quietly moving it and asks what to do with it.
 */
@Composable
fun WhyNotTodayDialog(
    task: TaskEntity,
    onAnswer: (WhyNotTodayAction, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var splitMode by remember { mutableStateOf(false) }
    var splitTitle by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.why_not_today_title)) },
        text = {
            Column {
                Text(stringResource(R.string.why_not_today_body, task.rolloverCount))
                Text(
                    text = task.title,
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.size(16.dp))
                if (splitMode) {
                    OutlinedTextField(
                        value = splitTitle,
                        onValueChange = { splitTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.split_hint)) },
                        singleLine = true
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(
                        onClick = { onAnswer(WhyNotTodayAction.SPLIT, splitTitle) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.why_not_today_split_confirm))
                    }
                } else {
                    OutlinedButton(
                        onClick = { onAnswer(WhyNotTodayAction.CANCEL, null) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.why_not_today_cancel))
                    }
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(
                        onClick = { onAnswer(WhyNotTodayAction.PIN, null) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.why_not_today_pin))
                    }
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(
                        onClick = { splitMode = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.why_not_today_split))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.later))
            }
        }
    )
}
