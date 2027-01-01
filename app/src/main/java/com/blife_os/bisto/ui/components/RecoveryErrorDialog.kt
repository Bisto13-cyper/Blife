package com.blife_os.bisto.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.design.RecoveryAction
import com.blife_os.bisto.core.engines.design.RecoveryError

/**
 * Error with Recovery (G12): what was saved, what was lost, and the
 * way out (fix / undo / export) — never a bare failure message.
 * The model is pure (core/engines/design/Recovery); callers build it
 * from their real result and handle the actions they offered.
 */
@Composable
fun RecoveryErrorDialog(
    error: RecoveryError,
    onAction: (RecoveryAction) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onAction(RecoveryAction.DISMISS) },
        title = { Text(error.title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.recovery_saved),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = error.saved,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (error.lost.isNotBlank()) {
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.recovery_lost),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = error.lost,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (error.detail.isNotBlank()) {
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = error.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Row {
                error.actions
                    .filter { it != RecoveryAction.DISMISS }
                    .forEach { action ->
                        TextButton(onClick = { onAction(action) }) {
                            Text(
                                stringResource(
                                    when (action) {
                                        RecoveryAction.FIX ->
                                            R.string.recovery_fix
                                        RecoveryAction.UNDO ->
                                            R.string.recovery_undo
                                        RecoveryAction.EXPORT ->
                                            R.string.recovery_export
                                        RecoveryAction.DISMISS ->
                                            R.string.common_cancel
                                    }
                                )
                            )
                        }
                    }
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(RecoveryAction.DISMISS) }) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
