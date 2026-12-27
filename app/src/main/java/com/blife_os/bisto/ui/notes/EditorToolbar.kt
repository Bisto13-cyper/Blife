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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.blife_os.bisto.R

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
    onUnderline: () -> Unit = {},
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
            .height(46.dp)
            .background(MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        com.blife_os.bisto.core.EditorToolbarModel.ordered(actions).forEach { action ->
            when (action) {
                com.blife_os.bisto.core.EditorAction.COLOUR ->
                    ToolButton(action.glyph, description = actionDescription(action), onClick = onColour, tint = MaterialTheme.colorScheme.primary)
                com.blife_os.bisto.core.EditorAction.HEADING -> ToolButton(action.glyph, description = actionDescription(action), onClick = onHeading)
                com.blife_os.bisto.core.EditorAction.BULLET -> ToolButton(action.glyph, description = actionDescription(action), onClick = onBullet)
                com.blife_os.bisto.core.EditorAction.NUMBER -> ToolButton(action.glyph, description = actionDescription(action), onClick = onNumber)
                com.blife_os.bisto.core.EditorAction.CHECK -> ToolButton(action.glyph, description = actionDescription(action), onClick = onCheck)
                com.blife_os.bisto.core.EditorAction.QUOTE -> ToolButton(action.glyph, description = actionDescription(action), onClick = onQuote)
                com.blife_os.bisto.core.EditorAction.CODE -> ToolButton(action.glyph, description = actionDescription(action), onClick = onCode)
                com.blife_os.bisto.core.EditorAction.HIGHLIGHT -> ToolButton(action.glyph, description = actionDescription(action), onClick = onHighlight)
                com.blife_os.bisto.core.EditorAction.BOLD -> ToolButton(action.glyph, description = actionDescription(action), onClick = onBold, weight = FontWeight.Bold)
                com.blife_os.bisto.core.EditorAction.ITALIC -> ToolButton(action.glyph, description = actionDescription(action), onClick = onItalic, weight = FontWeight.Normal)
                com.blife_os.bisto.core.EditorAction.UNDERLINE -> ToolButton(
                    action.glyph,
                    description = actionDescription(action),
                    onClick = onUnderline,
                    decoration = androidx.compose.ui.text.style.TextDecoration.Underline
                )
                com.blife_os.bisto.core.EditorAction.STRIKE -> ToolButton(
                    action.glyph,
                    description = actionDescription(action),
                    onClick = onStrike,
                    weight = FontWeight.SemiBold,
                    decoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                )
                com.blife_os.bisto.core.EditorAction.LINK -> ToolButton(action.glyph, description = actionDescription(action), onClick = onLink)
                com.blife_os.bisto.core.EditorAction.DIVIDER -> ToolButton(action.glyph, description = actionDescription(action), onClick = onDivider)
                com.blife_os.bisto.core.EditorAction.TABLE -> ToolButton(action.glyph, description = actionDescription(action), onClick = onTable)
                com.blife_os.bisto.core.EditorAction.TOGGLE -> ToolButton(action.glyph, description = actionDescription(action), onClick = onToggle)
                com.blife_os.bisto.core.EditorAction.BLOCK -> ToolButton(action.glyph, description = actionDescription(action), onClick = onBlock)
                com.blife_os.bisto.core.EditorAction.IMAGE -> ToolButton(action.glyph, description = actionDescription(action), onClick = onImage)
                com.blife_os.bisto.core.EditorAction.PREV -> {
                    ToolButton(action.glyph, description = actionDescription(action), onClick = onPrevPage)
                    Text(
                        text = pageLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
                com.blife_os.bisto.core.EditorAction.NEXT -> ToolButton(action.glyph, description = actionDescription(action), onClick = onNextPage)
                com.blife_os.bisto.core.EditorAction.ADD -> ToolButton(action.glyph, description = actionDescription(action), onClick = onAddPage)
                com.blife_os.bisto.core.EditorAction.UNDO -> ToolButton(action.glyph, description = actionDescription(action), onClick = onUndo, enabled = canUndo)
                com.blife_os.bisto.core.EditorAction.REDO -> ToolButton(action.glyph, description = actionDescription(action), onClick = onRedo, enabled = canRedo)
                com.blife_os.bisto.core.EditorAction.STYLE -> {
                    if (onStyle != null) ToolButton(action.glyph, description = actionDescription(action), onClick = onStyle, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    label: String,
    description: String = label,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    weight: FontWeight = FontWeight.SemiBold,
    enabled: Boolean = true,
    decoration: androidx.compose.ui.text.style.TextDecoration? = null
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Text(
            text = label,
            color = if (enabled) tint else tint.copy(alpha = 0.35f),
            fontSize = 15.sp,
            fontWeight = weight,
            textDecoration = decoration
        )
    }
}

/** TalkBack name for each glyph tool (Phase 9 accessibility pass). */
@Composable
private fun actionDescription(action: com.blife_os.bisto.core.EditorAction): String =
    stringResource(
        when (action) {
            com.blife_os.bisto.core.EditorAction.COLOUR -> R.string.a11y_editor_colour
            com.blife_os.bisto.core.EditorAction.HEADING -> R.string.a11y_editor_heading
            com.blife_os.bisto.core.EditorAction.BULLET -> R.string.a11y_editor_bullet
            com.blife_os.bisto.core.EditorAction.NUMBER -> R.string.a11y_editor_number
            com.blife_os.bisto.core.EditorAction.CHECK -> R.string.a11y_editor_check
            com.blife_os.bisto.core.EditorAction.QUOTE -> R.string.a11y_editor_quote
            com.blife_os.bisto.core.EditorAction.CODE -> R.string.a11y_editor_code
            com.blife_os.bisto.core.EditorAction.HIGHLIGHT -> R.string.a11y_editor_highlight
            com.blife_os.bisto.core.EditorAction.BOLD -> R.string.a11y_editor_bold
            com.blife_os.bisto.core.EditorAction.ITALIC -> R.string.a11y_editor_italic
            com.blife_os.bisto.core.EditorAction.UNDERLINE -> R.string.a11y_editor_underline
            com.blife_os.bisto.core.EditorAction.STRIKE -> R.string.a11y_editor_strike
            com.blife_os.bisto.core.EditorAction.LINK -> R.string.a11y_editor_link
            com.blife_os.bisto.core.EditorAction.DIVIDER -> R.string.a11y_editor_divider
            com.blife_os.bisto.core.EditorAction.TABLE -> R.string.a11y_editor_table
            com.blife_os.bisto.core.EditorAction.TOGGLE -> R.string.a11y_editor_toggle
            com.blife_os.bisto.core.EditorAction.BLOCK -> R.string.a11y_editor_block
            com.blife_os.bisto.core.EditorAction.IMAGE -> R.string.a11y_editor_image
            com.blife_os.bisto.core.EditorAction.PREV -> R.string.a11y_editor_prev
            com.blife_os.bisto.core.EditorAction.NEXT -> R.string.a11y_editor_next
            com.blife_os.bisto.core.EditorAction.ADD -> R.string.a11y_editor_add_page
            com.blife_os.bisto.core.EditorAction.UNDO -> R.string.a11y_undo
            com.blife_os.bisto.core.EditorAction.REDO -> R.string.a11y_redo
            com.blife_os.bisto.core.EditorAction.STYLE -> R.string.a11y_editor_style
        }
    )
