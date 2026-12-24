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
    onStrike: () -> Unit,
    onLink: () -> Unit,
    onDivider: () -> Unit,
    onTable: () -> Unit,
    onToggle: () -> Unit,
    onBlock: () -> Unit,
    onImage: () -> Unit,
    pageLabel: String,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    actions: List<com.blife_os.bisto.core.EditorAction> = com.blife_os.bisto.core.EditorToolbarModel.notesDefault,
    onStyle: (() -> Unit)? = null,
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
        com.blife_os.bisto.core.EditorToolbarModel.ordered(actions).forEach { action ->
            when (action) {
                com.blife_os.bisto.core.EditorAction.COLOUR ->
                    ToolButton(action.glyph, onColour, MaterialTheme.colorScheme.primary)
                com.blife_os.bisto.core.EditorAction.HEADING -> ToolButton(action.glyph, onHeading)
                com.blife_os.bisto.core.EditorAction.BULLET -> ToolButton(action.glyph, onBullet)
                com.blife_os.bisto.core.EditorAction.NUMBER -> ToolButton(action.glyph, onNumber)
                com.blife_os.bisto.core.EditorAction.CHECK -> ToolButton(action.glyph, onCheck)
                com.blife_os.bisto.core.EditorAction.QUOTE -> ToolButton(action.glyph, onQuote)
                com.blife_os.bisto.core.EditorAction.CODE -> ToolButton(action.glyph, onCode)
                com.blife_os.bisto.core.EditorAction.HIGHLIGHT -> ToolButton(action.glyph, onHighlight)
                com.blife_os.bisto.core.EditorAction.BOLD -> ToolButton(action.glyph, onBold, weight = FontWeight.Bold)
                com.blife_os.bisto.core.EditorAction.ITALIC -> ToolButton(action.glyph, onItalic, weight = FontWeight.Normal)
                com.blife_os.bisto.core.EditorAction.STRIKE -> ToolButton(
                    action.glyph,
                    onStrike,
                    weight = FontWeight.SemiBold,
                    decoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                )
                com.blife_os.bisto.core.EditorAction.LINK -> ToolButton(action.glyph, onLink)
                com.blife_os.bisto.core.EditorAction.DIVIDER -> ToolButton(action.glyph, onDivider)
                com.blife_os.bisto.core.EditorAction.TABLE -> ToolButton(action.glyph, onTable)
                com.blife_os.bisto.core.EditorAction.TOGGLE -> ToolButton(action.glyph, onToggle)
                com.blife_os.bisto.core.EditorAction.BLOCK -> ToolButton(action.glyph, onBlock)
                com.blife_os.bisto.core.EditorAction.IMAGE -> ToolButton(action.glyph, onImage)
                com.blife_os.bisto.core.EditorAction.PREV -> {
                    ToolButton(action.glyph, onPrevPage)
                    Text(
                        text = pageLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
                com.blife_os.bisto.core.EditorAction.NEXT -> ToolButton(action.glyph, onNextPage)
                com.blife_os.bisto.core.EditorAction.ADD -> ToolButton(action.glyph, onAddPage)
                com.blife_os.bisto.core.EditorAction.UNDO -> ToolButton(action.glyph, onUndo, enabled = canUndo)
                com.blife_os.bisto.core.EditorAction.REDO -> ToolButton(action.glyph, onRedo, enabled = canRedo)
                com.blife_os.bisto.core.EditorAction.STYLE -> {
                    if (onStyle != null) ToolButton(action.glyph, onStyle, MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    weight: FontWeight = FontWeight.SemiBold,
    enabled: Boolean = true,
    decoration: androidx.compose.ui.text.style.TextDecoration? = null
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            text = label,
            color = if (enabled) tint else tint.copy(alpha = 0.35f),
            fontSize = 15.sp,
            fontWeight = weight,
            textDecoration = decoration
        )
    }
}
