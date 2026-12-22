package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The strip under the page, where the writing tools live: undo and redo, the page's colours, a
 * heading, a bullet, a number, a checkbox, a quote, code, a highlight, bold, italic, a link and a
 * divider. It scrolls sideways rather than growing a second row.
 */
@Composable
fun EditorToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onColour: () -> Unit,
    onHeading: () -> Unit,
    onBullet: () -> Unit,
    onNumber: () -> Unit,
    onCheck: () -> Unit,
    onQuote: () -> Unit,
    onCode: () -> Unit,
    onHighlight: () -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onLink: () -> Unit,
    onDivider: () -> Unit,
    onTable: () -> Unit,
    pageLabel: String,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    modifier: Modifier = Modifier
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        ToolButton("Aa", onColour, MaterialTheme.colorScheme.primary)
        ToolButton("H", onHeading)
        ToolButton("\u2022", onBullet)
        ToolButton("1.", onNumber)
        ToolButton("\u2610", onCheck)
        ToolButton("\u201C", onQuote)
        ToolButton("</>", onCode)
        ToolButton("\u25A8", onHighlight)
        ToolButton("B", onBold, weight = FontWeight.Bold)
        ToolButton("I", onItalic, weight = FontWeight.Normal)
        ToolButton("\u21B5\u2197", onLink)
        ToolButton("\u2014", onDivider)
        ToolButton("\u25A6", onTable)
        ToolButton("\u2039", onPrevPage)
        Text(
            text = pageLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        ToolButton("\u203A", onNextPage)
        ToolButton("+\u25AD", onAddPage)
        ToolButton("\u21B6", onUndo, enabled = canUndo)
        ToolButton("\u21B7", onRedo, enabled = canRedo)
    }
}

@Composable
private fun ToolButton(
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    weight: FontWeight = FontWeight.SemiBold,
    enabled: Boolean = true
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            text = label,
            color = if (enabled) tint else tint.copy(alpha = 0.35f),
            fontSize = 15.sp,
            fontWeight = weight
        )
    }
}
