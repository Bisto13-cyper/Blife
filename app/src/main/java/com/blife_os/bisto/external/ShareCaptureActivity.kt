package com.blife_os.bisto.external

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.engines.external.ShareCapture
import com.blife_os.bisto.core.engines.external.ShareCaptureParser
import com.blife_os.bisto.data.entity.IdeaEntity
import com.blife_os.bisto.data.entity.NoteEntity
import com.blife_os.bisto.data.entity.TaskEntity
import com.blife_os.bisto.ui.theme.BlifeTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Share target (G13): text shared from any app lands in Blife as a
 * capture-inbox quick note, or directly as a note / idea / task —
 * the user chooses, nothing is filed silently. Local only; the
 * whole surface can be removed from the share sheet in
 * Settings → Surfaces (component disabled, not just ignored).
 */
class ShareCaptureActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val capture = ShareCaptureParser.parse(
            subject = intent?.getStringExtra(Intent.EXTRA_SUBJECT),
            text = intent?.getStringExtra(Intent.EXTRA_TEXT)
        )
        if (capture.isEmpty) {
            Toast.makeText(
                this, R.string.share_empty, Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }
        setContent {
            BlifeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShareChooser(
                        capture = capture,
                        onPick = { kind -> save(capture, kind) },
                        onCancel = { finish() }
                    )
                }
            }
        }
    }

    private enum class Kind { INBOX, NOTE, IDEA, TASK }

    private fun save(capture: ShareCapture, kind: Kind) {
        val app = application as BlifeApplication
        lifecycleScope.launch {
            val saved = runCatching {
                when (kind) {
                    Kind.INBOX -> app.notesRepository.capture(capture.fullText)
                    Kind.NOTE -> app.database.noteDao().insert(
                        NoteEntity(
                            title = capture.title,
                            bodyMarkdown = capture.body
                        )
                    )
                    Kind.IDEA -> app.database.ideaDao().insert(
                        IdeaEntity(title = capture.title, notes = capture.body)
                    )
                    Kind.TASK -> app.database.taskDao().insert(
                        TaskEntity(
                            title = capture.title,
                            notes = capture.body,
                            date = LocalDate.now()
                        )
                    )
                }
            }.isSuccess
            Toast.makeText(
                this@ShareCaptureActivity,
                if (saved) R.string.share_saved else R.string.share_failed,
                Toast.LENGTH_SHORT
            ).show()
            finish()
        }
    }

    @Composable
    private fun ShareChooser(
        capture: ShareCapture,
        onPick: (Kind) -> Unit,
        onCancel: () -> Unit
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.share_title),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = capture.fullText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.size(16.dp))
            Button(
                onClick = { onPick(Kind.INBOX) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.share_to_inbox))
            }
            Spacer(Modifier.size(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onPick(Kind.NOTE) },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.share_to_note)) }
                OutlinedButton(
                    onClick = { onPick(Kind.IDEA) },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.share_to_idea)) }
                OutlinedButton(
                    onClick = { onPick(Kind.TASK) },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(R.string.share_to_task)) }
            }
            Spacer(Modifier.size(8.dp))
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    }
}
