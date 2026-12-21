package com.blife_os.bisto.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.TextInk
import com.blife_os.bisto.data.prefs.Preferences
import com.blife_os.bisto.ui.components.TextInkDot

/**
 * The defaults a tab's pages open with: the colour of the writing, the size of it, and the colours
 * offered once words are selected. A single page can override all of it from its own "Aa" button.
 */
@Composable
fun PageStyleSection(
    title: String,
    style: Preferences.PageStyle,
    ground: Long,
    onUpdate: ((Preferences.PageStyle) -> Preferences.PageStyle) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.settings_page_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
        )
        Text(
            text = stringResource(R.string.note_style_ink),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextInk.entries.forEach { option ->
                TextInkDot(
                    ink = option,
                    ground = ground,
                    selected = option.key == style.ink,
                    onClick = { onUpdate { it.copy(ink = option.key) } }
                )
            }
        }
        Text(
            text = stringResource(R.string.note_style_size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onUpdate { it.copy(fontSp = (it.fontSp - 1f).coerceIn(12f, 28f)) } }) {
                Text("\u2212", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = "${style.fontSp.toInt()}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            TextButton(onClick = { onUpdate { it.copy(fontSp = (it.fontSp + 1f).coerceIn(12f, 28f)) } }) {
                Text("+", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            text = stringResource(R.string.settings_page_colours),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NoteInk.entries.forEach { ink ->
                val on = ink.key in style.palette
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(30.dp)
                        .alpha(if (on) 1f else 0.3f)
                        .clip(CircleShape)
                        .background(Color(Contrast.adjust(ink.argb, ground)))
                        .border(
                            width = if (on) 2.dp else 1.dp,
                            color = if (on) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable {
                            onUpdate { current ->
                                val next = if (on) current.palette - ink.key else current.palette + ink.key
                                current.copy(palette = next)
                            }
                        }
                )
            }
        }
    }
}
