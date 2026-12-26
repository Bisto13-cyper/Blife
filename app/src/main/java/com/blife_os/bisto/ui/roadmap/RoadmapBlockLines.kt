package com.blife_os.bisto.ui.roadmap

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ItemKind
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.data.entity.RoadmapItemEntity

/**
 * The lines inside a block, drawn on the map: a line of text, a to-do, a counter and a percentage
 * he types himself. The three interactive ones still answer in work mode, which is the whole point
 * of work mode: everything else on the map is locked, but the work itself is not.
 */
@Composable
fun BlockLines(
    items: List<RoadmapItemEntity>,
    accent: Color,
    workMode: Boolean,
    max: Int = 5,
    onToggle: (RoadmapItemEntity) -> Unit,
    onBump: (RoadmapItemEntity, Double) -> Unit,
    onPercent: (RoadmapItemEntity, Double) -> Unit
) {
    var typing by remember { mutableStateOf<RoadmapItemEntity?>(null) }
    items.take(max).forEach { item ->
        val kind = ItemKind.entries.firstOrNull { it.name == item.kind } ?: ItemKind.TODO
        when (kind) {
            ItemKind.TEXT -> Text(
                text = item.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            ItemKind.TODO, ItemKind.REQUIRED -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(item) }
                    .padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (item.done) "\u2713" else "\u25CB",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.done) accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ItemKind.COUNTER -> Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                StepButton("\u2212") { onBump(item, -1.0) }
                Text(
                    text = "${(item.numberValue ?: 0.0).toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                StepButton("+") { onBump(item, 1.0) }
            }
            ItemKind.PERCENT -> Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { typing = item },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${Math.round(item.percent ?: 0.0)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(((item.percent ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(accent)
                    )
                }
            }
            ItemKind.SHEET -> Text(
                text = "\u25A6 " + item.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ItemKind.PHOTO -> Text(
                text = "\u25A3 " + item.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ItemKind.REQUIRED_RESULT -> Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (item.resultValue == null) "\u2014" else SheetMath.formatNumber(item.resultValue),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.resultValue == null) MaterialTheme.colorScheme.onSurfaceVariant else accent
                )
            }
            ItemKind.CONTAINER -> Text(
                text = "\u25A1 " + item.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ItemKind.NOTE -> Text(
                text = "\u2709 " + item.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (items.size > max) {
        Text(
            text = "+" + (items.size - max),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    typing?.let { item ->
        var text by remember(item.id) { mutableStateOf(((item.percent ?: 0.0)).toInt().toString()) }
        AlertDialog(
            onDismissRequest = { typing = null },
            title = { Text(item.title.ifBlank { stringResource(R.string.roadmap_line_percent) }) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("%") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = SheetMath.parseNumber(text) ?: 0.0
                    onPercent(item, value)
                    typing = null
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { typing = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}
