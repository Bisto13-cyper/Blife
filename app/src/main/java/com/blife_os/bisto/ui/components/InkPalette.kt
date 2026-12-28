package com.blife_os.bisto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.TextInk

/** The word for a paper style, for the little row of buttons. */
fun paperLabel(style: PaperStyle): Int = when (style) {
    PaperStyle.BLANK -> R.string.paper_blank
    PaperStyle.RULED -> R.string.paper_ruled
    PaperStyle.WIDE_RULED -> R.string.paper_wide_ruled
    PaperStyle.GRID -> R.string.paper_grid
    PaperStyle.DOTS -> R.string.paper_dots
}

/** One text colour, shown as a dot with a ring when it is the one in use. */
@Composable
fun TextInkDot(
    ink: TextInk,
    ground: Long,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colour = Color(ink.resolve(ground))
    Box(
        modifier = Modifier
            .padding(end = 10.dp)
            .size(30.dp)
            .clip(CircleShape)
            .background(colour)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}

/**
 * The page's own settings: the colour it is written in and the size of the letters. It opens from
 * the editor and only touches the page it was opened on; the tab's defaults live in Settings.
 */
@Composable
fun PageStyleDialog(
    title: String,
    ink: String,
    fontSp: Float,
    ground: Long,
    onInk: (String) -> Unit,
    onFont: (Float) -> Unit,
    onDismiss: () -> Unit,
    paper: String = "blank",
    onPaper: ((String) -> Unit)? = null,
    lettering: String = "sans",
    onLettering: ((String) -> Unit)? = null,
    onFollowDefault: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    text = stringResource(R.string.note_style_ink),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextInk.entries.forEach { option ->
                        TextInkDot(
                            ink = option,
                            ground = ground,
                            selected = option.key == ink,
                            onClick = { onInk(option.key) }
                        )
                    }
                    var pickingInk by androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf(false)
                    }
                    TextButton(onClick = { pickingInk = true }) {
                        Text(stringResource(R.string.color_custom))
                    }
                    if (pickingInk) {
                        BlifeColorPickerDialog(
                            title = stringResource(R.string.note_style_ink),
                            initial = com.blife_os.bisto.core.BlifeColor.normalize(ink)
                                ?: com.blife_os.bisto.core.BlifeColor.hex(
                                    com.blife_os.bisto.core.TextInk.resolveValue(ink, ground)
                                ),
                            contrastGround = com.blife_os.bisto.core.BlifeColor.hex(ground),
                            onDismiss = { pickingInk = false },
                            onDone = { chosen ->
                                pickingInk = false
                                chosen?.let(onInk)
                            }
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.note_style_size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onFont((fontSp - 1f).coerceIn(12f, 28f)) }) {
                        Text("\u2212", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "${fontSp.toInt()}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    TextButton(onClick = { onFont((fontSp + 1f).coerceIn(12f, 28f)) }) {
                        Text("+", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (onPaper != null) {
                    Text(
                        text = stringResource(R.string.note_paper_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaperStyle.entries.forEach { option ->
                            val selected = option.key == paper
                            TextButton(onClick = { onPaper(option.key) }) {
                                Text(
                                    text = stringResource(paperLabel(option)),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                if (onLettering != null) {
                    Text(
                        text = stringResource(R.string.note_font_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            "sans" to R.string.font_sans,
                            "serif" to R.string.font_serif,
                            "mono" to R.string.font_mono
                        ).forEach { (key, label) ->
                            val selected = key == lettering
                            TextButton(onClick = { onLettering(key) }) {
                                Text(
                                    text = stringResource(label),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                if (onFollowDefault != null) {
                    TextButton(onClick = onFollowDefault) {
                        Text(stringResource(R.string.note_style_follow_default))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) }
        }
    )
}
